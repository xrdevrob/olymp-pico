"""Turn a 360-degree splat world into an app place scene.

The input is a splat with the viewer at its origin (the panorama's centre). This converts it to the app's frame (RUB: x right, y up, z back), metres,
reduces it to a Gaussian budget (by default keeping the most visible Gaussians untouched), writes SPZ, and a sidecar
in the same shape as tools/splats/splats.py so build_catalogue.py and the app use it unchanged.
No surround dome: the world itself surrounds the viewer.

    uv run --project tools/splats python tools/splats/place_world.py <hike> <input.ply|.spz> \
        [--frame opencv|rub|auto] [--metres-per-unit X] [--gaussians 500000] [--credit-json credit.json] [--variant name] [--activate]

Outputs (staging, always):  assets-src/raw/worlds/<hike>/<variant>.spz and .json
With --activate:            app/src/main/assets/splats/<hike>-<milestone>.spz and assets-src/splats/<hike>-<milestone>.json
                            (--milestone finish, the default, or start)
"""

from __future__ import annotations

import argparse
import json
import math
import shutil
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import splat_ops as so  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
STAGING = ROOT / "assets-src/raw/worlds"
ASSET_DIR = ROOT / "app/src/main/assets/splats"
SIDECAR_DIR = ROOT / "assets-src/splats"
ALPHA_MIN = 0.02
DEPTH_STEP = 0.06      # log-distance slab thickness for merging
NEAR_REF_M = 3.0       # merge cells grow beyond this distance (sqrt), keeping detail near the viewer


def load(path: Path) -> so.Splats:
    if path.suffix == ".ply":
        return so.load_ply(path)[0]
    return so.load_spz(path)


def to_rub(s: so.Splats, frame: str) -> so.Splats:
    """OpenCV (x right, y down, z forward) -> RUB (x right, y up, z back): flip y and z."""
    if frame == "rub":
        return s
    f = np.diag([1.0, -1.0, -1.0])
    pos = s.pos.astype(np.float64) @ f
    cov = np.einsum("ij,njk,kl->nil", f, s.cov.astype(np.float64), f)
    return so.Splats(pos.astype(np.float32), cov.astype(np.float32), s.alpha, s.dc)


def guess_frame(s: so.Splats) -> str:
    """With the viewer at the origin, the ground is near below and the sky far above: whichever side
    of y holds the nearer opaque content is down."""
    d = np.linalg.norm(s.pos, axis=1)
    w = s.alpha
    pos_y, neg_y = s.pos[:, 1] > 0, s.pos[:, 1] < 0
    near_pos = np.average(d[pos_y], weights=w[pos_y]) if pos_y.any() else np.inf
    near_neg = np.average(d[neg_y], weights=w[neg_y]) if neg_y.any() else np.inf
    return "opencv" if near_pos < near_neg else "rub"  # opencv: +y is down (ground)


def scale(s: so.Splats, k: float) -> so.Splats:
    return so.Splats((s.pos * k).astype(np.float32), (s.cov * k * k).astype(np.float32), s.alpha, s.dc)


def spherical_keys(s: so.Splats, cell_rad: float) -> np.ndarray:
    """Bin by direction from the viewer (equal-area-ish) and log distance; cells grow with distance."""
    p = s.pos.astype(np.float64)
    d = np.maximum(np.linalg.norm(p, axis=1), 1e-6)
    az = np.arctan2(p[:, 0], -p[:, 2])
    el = np.arcsin(np.clip(p[:, 1] / d, -1, 1))
    grow = np.sqrt(np.maximum(d / NEAR_REF_M, 1.0))
    level = np.round(np.log2(grow) * 2).astype(np.int64)
    c = cell_rad * 2.0 ** (level / 2.0)
    iaz = np.floor(az * np.cos(el) / c).astype(np.int64) + (1 << 20)
    iel = np.floor(el / c).astype(np.int64) + (1 << 20)
    idep = np.floor(np.log(d) / (DEPTH_STEP * 2.0 ** (level / 2.0))).astype(np.int64) + 4096
    return (((level + 8) * (1 << 13) + idep) * (1 << 21) + iaz) * (1 << 21) + iel


def merge_to(s: so.Splats, target: int) -> so.Splats:
    if len(s) <= target:
        return s
    lo, hi, best = 1e-4, 0.2, None
    for _ in range(20):
        mid = math.sqrt(lo * hi)
        n = len(np.unique(spherical_keys(s, mid)))
        if n > target:
            lo = mid
        else:
            hi, best = mid, mid
        if hi / lo < 1.02:
            break
    return so.merge_bins(s, spherical_keys(s, best or hi), spread_boost=2.0, radial_keep=0.3, alpha_gain=1.3)


def prune_to(s: so.Splats, target: int) -> so.Splats:
    """Keep the Gaussians that cover the most of the viewer's view: opacity x apparent area
    (size^2 / distance^2). Unlike merging, the kept ones stay untouched, so fine detail stays sharp."""
    if len(s) <= target:
        return s
    d2 = np.maximum((s.pos.astype(np.float64) ** 2).sum(1), 1e-6)
    size2 = np.cbrt(np.maximum(np.linalg.det(s.cov.astype(np.float64)), 1e-30)) ** 1  # ~ sigma^2
    score = s.alpha * size2 / d2
    keep = np.argpartition(-score, target - 1)[:target]
    return s.subset(np.sort(keep))


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("hike")
    ap.add_argument("input", type=Path)
    ap.add_argument("--frame", choices=["opencv", "rub", "auto"], default=None)
    ap.add_argument("--metres-per-unit", type=float, default=None)
    ap.add_argument("--gaussians", type=int, default=500_000)
    ap.add_argument("--reduce", choices=["prune", "merge"], default="merge",
                    help="merge combines neighbours (smooth; best from ~1.5M up); prune keeps the most visible ones untouched (sharp edges, spotty surfaces)")
    ap.add_argument("--credit-json", type=Path, help="photo/panorama credit {title, author, license, url}")
    ap.add_argument("--place", default=None)
    ap.add_argument("--variant", default=None)
    ap.add_argument("--milestone", choices=["finish", "start"], default="finish", help="which waypoint the scene belongs to")
    ap.add_argument("--activate", action="store_true")
    args = ap.parse_args()

    variant = args.variant or "sharp360"
    frame = args.frame or "auto"
    k = args.metres_per_unit or 1.0

    s = load(args.input)
    n_in = len(s)
    if n_in == 0:
        sys.exit(f"{args.input}: no Gaussians")
    if frame == "auto":
        frame = guess_frame(s)
        print(f"frame guessed: {frame}")
    s = s.subset(s.alpha >= ALPHA_MIN)
    s = scale(to_rub(s, frame), k)
    s = prune_to(s, args.gaussians) if args.reduce == "prune" else merge_to(s, args.gaussians)
    d = np.linalg.norm(s.pos, axis=1)
    farthest = float(np.percentile(d, 99.5))

    STAGING.joinpath(args.hike).mkdir(parents=True, exist_ok=True)
    out = STAGING / args.hike / f"{variant}.spz"
    nbytes = so.save_spz(s, out)
    credit = json.loads(args.credit_json.read_text()) if args.credit_json else None
    scene = f"{args.hike}-{args.milestone}"
    old = SIDECAR_DIR / f"{scene}.json"
    old_side = json.loads(old.read_text()) if old.exists() else {}
    side = {
        "hike": args.hike, "place": args.place or old_side.get("place"),
        # Scene name, when the photo shows another place than the milestone (shown in the place view).
        **({k: old_side[k] for k in ("sceneName", "sceneNameZh") if k in old_side}),
        "asset": f"splats/{scene}.spz", "format": "spz", "bytes": nbytes,
        "gaussians": {"input": n_in, "final": len(s)},
        "frame": "RUB (x right, y up, z back), metres; the viewer stands at the origin",
        "source": {"file": args.input.name, "inputFrame": frame, "metresPerUnit": k, "variant": variant},
        # Same keys as splats.py sidecars: scale 1 (already metres), camera at the origin. A world
        # surrounds the viewer, so its opening heading is a choice; a sidecar's chosen one is kept.
        "transform": {"scale": 1.0, "depthRemap": {"farthestAfterM": round(farthest, 1)}},
        "camera": {"position": [0.0, 0.0, 0.0],
                   "forward": old_side.get("camera", {}).get("forward", [0.0, 0.0, -1.0]),
                   "up": [0.0, 1.0, 0.0]},
        "credit": credit or old_side.get("credit"),
    }
    (STAGING / args.hike / f"{variant}.json").write_text(json.dumps(side, indent=2, ensure_ascii=False) + "\n")
    print(f"{args.hike}/{variant}: {n_in} -> {len(s)} Gaussians, {nbytes / 1024:.0f} KB, farthest {farthest:.0f} m")

    if args.activate:
        shutil.copy(out, ASSET_DIR / f"{scene}.spz")
        old.write_text(json.dumps(side, indent=2, ensure_ascii=False) + "\n")
        if args.milestone == "finish":  # finish scenes' domes are named after the hike
            dome = ROOT / f"app/src/main/assets/models/{args.hike}-dome.glb"
            dome.unlink(missing_ok=True)  # the world surrounds the viewer
        print("activated; now run tools/build_catalogue.py")


if __name__ == "__main__":
    main()
