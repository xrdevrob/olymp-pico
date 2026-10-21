"""Shrink the shipped place scenes by dropping the Gaussians that contribute least to what the viewer sees.

Each Gaussian is scored by opacity x its on-screen area seen from the scene's viewpoint (the photo's
camera, or the origin for 360 worlds) on a headset (~20 px per degree), and the lowest-scoring share
is removed; the kept ones stay untouched. Side-by-side emulator renders showed no visible change at
25% for photo scenes and up to 55% for the Säntis world (its Gaussians are larger and more
redundant); Taishan's world, with foliage close to the viewer, only takes 25% (see OVERRIDES).

Always works from the full-size original, kept in assets-src/raw/slim-originals/ on first run, so it
can be re-run with other shares without compounding.

    uv run --project tools/splats python tools/splats/slim.py [--photo 0.25] [--world 0.5] [hike ...]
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
OVERRIDES = {"taishan-red-gate": 0.25}


def slim(hike: str, photo_drop: float, world_drop: float) -> None:
    asset = ASSETS / f"{hike}-finish.spz"
    side_path = SIDECARS / f"{hike}-finish.json"
    side = json.loads(side_path.read_text())
    original = ORIGINALS / asset.name
    if not original.exists():
        ORIGINALS.mkdir(parents=True, exist_ok=True)
        shutil.copy(asset, original)
    s = so.load_spz(original)
    eye = np.array(side["camera"]["position"], dtype=np.float64)
    world = not np.any(eye)  # 360 worlds put the viewer at the origin
    drop = OVERRIDES.get(hike, world_drop if world else photo_drop)
    d = np.linalg.norm(s.pos - eye, axis=1)
    px = so.max_sigma(s) / np.maximum(d, 1e-4) * PX_PER_RAD
    score = s.alpha * np.maximum(px, 0.5) ** 2
    keep = np.sort(np.argsort(-score)[: int(round(len(s) * (1 - drop)))])
    nbytes = so.save_spz(s.subset(keep), asset)
    side["bytes"] = nbytes
    side["gaussians"]["final"] = int(len(keep))
    side["slim"] = {"dropShare": drop, "from": len(s), "metric": "opacity x on-screen area from the viewpoint"}
    side_path.write_text(json.dumps(side, indent=2, ensure_ascii=False) + "\n")
    print(f"{hike}: {'world' if world else 'photo'}, {len(s)} -> {len(keep)} Gaussians, "
          f"{original.stat().st_size / 1e6:.1f} -> {nbytes / 1e6:.1f} MB")


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("hikes", nargs="*")
    ap.add_argument("--photo", type=float, default=0.25, help="share dropped from photo scenes")
    ap.add_argument("--world", type=float, default=0.5, help="share dropped from 360 worlds")
    args = ap.parse_args()
    hikes = args.hikes or sorted(p.name.removesuffix("-finish.spz") for p in ASSETS.glob("*-finish.spz"))
    for hike in hikes:
        slim(hike, args.photo, args.world)


if __name__ == "__main__":
    main()
