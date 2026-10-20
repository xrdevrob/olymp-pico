"""Split each destination splat into reveal bands: shells by distance from the scene's ground point.

PICO Spatial SDK 6.1.9 exposes no material or shader on GaussianSplattingComponent, so the app
builds its reveal from these shells instead: each band is its own entity, and their opacities
are staggered so the scene blooms outward and upward from its base, like a dissolve shader.

The SDK sorts and blends each splat entity on its own, so neighbouring shells show faint seams.
The bands are therefore only for the reveal: they are a lighter copy (about a third of the
Gaussians, merged), and the app crossfades to the full, seamless scene as the wave finishes.

Run from the project root, after `splats.py process`:
    uv run --project tools/splats python tools/splats/bands.py [hike-id ...]

Reads    app/src/main/assets/splats/<hike>-finish.spz (the full scene, which also ships)
Writes   app/src/main/assets/splats/<hike>-finish-band<i>.spz, i = 0 (inner) .. BANDS-1 (outer)
Updates  assets-src/splats/<hike>-finish.json with "bands" (asset list, origin, radii)
"""

from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import splat_ops as so  # noqa: E402
from splat_ops import Splats, load_spz, save_spz  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
ASSET_DIR = ROOT / "app/src/main/assets/splats"
SIDECAR_DIR = ROOT / "assets-src/splats"
BANDS = 8
# Share of the full scene's Gaussians kept in the reveal bands.
LITE_FRACTION = 0.33
# The reveal origin: the middle of the scene at ground level (a low percentile, so a few stray
# Gaussians below the ground don't move it).
GROUND_PERCENTILE = 3.0
# Distances are normalised by this percentile, so the outermost band isn't set by outliers.
REACH_PERCENTILE = 98.0


def lite(s: Splats, side: dict) -> Splats:
    """Merge to LITE_FRACTION of the Gaussians, binning along the original camera's rays."""
    cam = side["camera"]
    fwd = np.asarray(cam["forward"], np.float64)
    up = np.asarray(cam["up"], np.float64)
    right = np.cross(up, -fwd)
    rot = np.stack([right, up, -fwd])  # asset -> camera frame (camera looks along -z)
    origin = np.asarray(cam["position"], np.float64)

    def moved(x: Splats, r: np.ndarray, before: np.ndarray, after: np.ndarray) -> Splats:
        p = (x.pos.astype(np.float64) - before) @ r.T + after
        c = np.einsum("ij,njk,lk->nil", r, x.cov.astype(np.float64), r)
        return Splats(p.astype(np.float32), c.astype(np.float32), x.alpha, x.dc)

    in_cam = moved(s, rot, origin, np.zeros(3))
    prm = side["params"]
    merged, _ = so.merge_to_count(
        in_cam, int(len(s) * LITE_FRACTION), prm["depthStep"], np.ones(len(s)), 1.0 / 1000,
        prm["spreadBoost"], prm["radialKeep"], prm["alphaGain"],
    )
    return moved(merged, rot.T, np.zeros(3), origin)


def split(hike: str) -> dict:
    name = f"{hike}-finish"
    side_path = SIDECAR_DIR / f"{name}.json"
    side = json.loads(side_path.read_text())
    full = load_spz(ASSET_DIR / f"{name}.spz")
    s = lite(full, side)

    origin = np.array([
        float(np.median(s.pos[:, 0])),
        float(np.percentile(s.pos[:, 1], GROUND_PERCENTILE)),
        float(np.median(s.pos[:, 2])),
    ], dtype=np.float32)
    d = np.linalg.norm(s.pos - origin, axis=1)
    reach = float(np.percentile(d, REACH_PERCENTILE))
    band = np.minimum((d / reach * BANDS).astype(int), BANDS - 1)

    assets, counts, sizes = [], [], []
    for i in range(BANDS):
        keep = band == i
        out = ASSET_DIR / f"{name}-band{i}.spz"
        if keep.any():
            sizes.append(save_spz(s.subset(keep), out))
            assets.append(f"splats/{out.name}")
            counts.append(int(keep.sum()))
        elif out.exists():
            out.unlink()

    side["bands"] = {
        "assets": assets, "counts": counts, "bytes": sizes,
        "origin": [round(float(v), 4) for v in origin], "reach": round(reach, 4),
    }
    side_path.write_text(json.dumps(side, indent=2, ensure_ascii=False) + "\n")
    return {"hike": hike, "bands": len(assets), "full": len(full), "lite": len(s), "kb": round(sum(sizes) / 1024)}


def main() -> None:
    hikes = sys.argv[1:] or sorted(
        p.name.removesuffix("-finish.json") for p in SIDECAR_DIR.glob("*-finish.json")
    )
    for hike in hikes:
        print(split(hike))


if __name__ == "__main__":
    main()
