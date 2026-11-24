"""Shrink the shipped place scenes by dropping the Gaussians that contribute least to what the viewer sees.

Each Gaussian is scored by opacity x its on-screen area seen from the scene's viewpoint (the photo's
camera, or the origin for 360 worlds) on a headset (~20 px per degree), and the lowest-scoring share
is removed; the kept ones stay untouched. Side-by-side emulator renders showed no visible change at
25% for photo scenes and up to 55% for the Säntis world (its Gaussians are larger and more
redundant); Taishan's world, with foliage close to the viewer, only takes 25% (see OVERRIDES).

Photo scenes are also trimmed at the photo's frame: the outer EDGE_CROP of the photo's shorter side
is left to the dome behind, which shows the same photo there and fades it softly into its sky and
ground (dome.py). The splat's own fade at the frame (splats.py) read as a hard edge (PICO's
review, Oct 30): several Gaussians lie one behind another along each ray, so fading them shows
only where they are nearly transparent, and fading them unevenly shows their shapes. Seen from the
viewpoint, the trimmed splat meets an identical image, so its edge does not show.
Always works from the full-size original, kept in assets-src/raw/slim-originals/ on first run, so it
can be re-run with other shares without compounding.

    uv run --project tools/splats python tools/splats/slim.py [--photo 0.25] [--world 0.5] [scene ...]
"""

from __future__ import annotations

import argparse
import json
import shutil
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import splat_ops as so  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "app/src/main/assets/splats"
SIDECARS = ROOT / "assets-src/splats"
ORIGINALS = ROOT / "assets-src/raw/slim-originals"
PX_PER_RAD = 2160 / np.radians(105)
# Scenes that show a loss at the default share. Taishan's world has dense foliage right in front of
# the viewer, which went soft and dark at 50% (Säntis, bare rock, was unchanged even at 55%).
# Pilatus Kulm's far flatlands are tiled by tiny Gaussians; at 50% they left holes (dark specks).
# The PICO 6.2 runtime refuses splats over 1,000,000 points (BIG_RESOURCE): Taishan is merged to 1.27M
# before this 25% (SplatBudgetTest checks every shipped scene).
OVERRIDES = {"taishan-red-gate": 0.25, "pilatus-tomlishorn-start": 0.25}
# Photo scenes: the band at the photo's frame left to the dome, as a fraction of its shorter side.
# Wider than splats.py's 7% fade, so none of it is left.
EDGE_CROP = 0.10


def inside_frame(s: so.Splats, side: dict, margin: float) -> np.ndarray:
    """Gaussians that project at least `margin` x the photo's shorter side inside its frame.

    Inverts process()'s p_asset = scale * (R @ p_cam) + t; its depth remap moves points along camera
    rays, so they project where they did in the photo."""
    tf = side["transform"]
    p = (s.pos.astype(np.float64) - np.array(tf["translation"])) / tf["scale"] @ np.array(tf["rotation"])
    w, h = side["generator"]["imageSize"]
    f = side["generator"]["focalPx"]
    z = np.maximum(p[:, 2], 1e-6)
    u, v = f * p[:, 0] / z + w / 2, f * p[:, 1] / z + h / 2
    return np.minimum.reduce([u, w - u, v, h - v]) >= margin * min(w, h)



def slim(scene: str, photo_drop: float, world_drop: float) -> None:
    """[scene] is the asset's name: <hike>-finish or <hike>-start."""
    hike = scene.rsplit("-", 1)[0]
    asset = ASSETS / f"{scene}.spz"
    side_path = SIDECARS / f"{scene}.json"
    side = json.loads(side_path.read_text())
    original = ORIGINALS / asset.name
    if not original.exists():
        ORIGINALS.mkdir(parents=True, exist_ok=True)
        shutil.copy(asset, original)
    s = so.load_spz(original)
    eye = np.array(side["camera"]["position"], dtype=np.float64)
    world = not np.any(eye)  # 360 worlds put the viewer at the origin
    drop = OVERRIDES.get(scene, OVERRIDES.get(hike, world_drop if world else photo_drop))
    photo = not world and "transform" in side
    if photo:
        s = s.subset(inside_frame(s, side, EDGE_CROP))
    d = np.linalg.norm(s.pos - eye, axis=1)
    px = so.max_sigma(s) / np.maximum(d, 1e-4) * PX_PER_RAD
    score = s.alpha * np.maximum(px, 0.5) ** 2
    keep = np.sort(np.argsort(-score)[: int(round(len(s) * (1 - drop)))])
    nbytes = so.save_spz(s.subset(keep), asset)
    side["bytes"] = nbytes
    side["gaussians"]["final"] = int(len(keep))
    side["slim"] = {"dropShare": drop, "from": len(s), "metric": "opacity x on-screen area from the viewpoint"}
    if photo:
        side["slim"]["edgeCrop"] = EDGE_CROP
    side_path.write_text(json.dumps(side, indent=2, ensure_ascii=False) + "\n")
    print(f"{scene}: {'world' if world else 'photo'}, {len(s)} -> {len(keep)} Gaussians, "
          f"{original.stat().st_size / 1e6:.1f} -> {nbytes / 1e6:.1f} MB")


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("scenes", nargs="*", help="e.g. rigi-kulm-kaltbad-finish (default: all)")
    ap.add_argument("--photo", type=float, default=0.25, help="share dropped from photo scenes")
    ap.add_argument("--world", type=float, default=0.5, help="share dropped from 360 worlds")
    args = ap.parse_args()
    scenes = args.scenes or sorted(p.stem for p in ASSETS.glob("*.spz"))
    for scene in scenes:
        slim(scene, args.photo, args.world)


if __name__ == "__main__":
    main()
