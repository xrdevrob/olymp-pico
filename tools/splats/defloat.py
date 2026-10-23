"""Remove floaters from a 360-degree SHARP world by checking each Gaussian against the panorama.

A world from sharp360.py is seen from a single point (the origin), so every Gaussian that matters
should have about the colour the panorama shows in its direction. Stray Gaussians (from the views
straight up and down over filled sky and ground, or from depth seams between views) are visible as
specks, e.g. brown dots in the blue sky. Two tests drop them:
  * colour: the Gaussian's colour differs from the panorama's in its direction (distant haze shifts
    are tolerated by comparing against a slightly blurred panorama);
  * depth: it floats far in front of the surface in its direction (well nearer than the median
    distance of that direction bin). From the exact capture point such a Gaussian can match the
    photo, but it drifts across the view as soon as the viewer's head is off that point.

    uv run --project tools/splats python tools/splats/defloat.py <world-folder> [--threshold 0.30]

Reads <world-folder>/pano.jpg and sharp360/world.spz; writes sharp360/world-clean.spz.
"""

from __future__ import annotations

import argparse
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter

sys.path.insert(0, str(Path(__file__).resolve().parent))
import splat_ops as so  # noqa: E402


def pano_colour(pano: np.ndarray, pos: np.ndarray) -> np.ndarray:
    """Panorama colour (0..1) in each Gaussian's direction; same mapping as sharp360.render_view (OpenCV)."""
    h, w, _ = pano.shape
    d = pos / np.maximum(np.linalg.norm(pos, axis=1, keepdims=True), 1e-9)
    lon = np.arctan2(d[:, 0], d[:, 2])
    lat = np.arcsin(np.clip(-d[:, 1], -1, 1))
    u = ((lon / (2 * math.pi) + 0.5) * w).astype(int) % w
    v = np.clip(((0.5 - lat / math.pi) * h).astype(int), 0, h - 1)
    return pano[v, u]


def in_front(pos: np.ndarray, near: float, bin_deg: float = 2.0) -> np.ndarray:
    """True for Gaussians nearer than [near] x the median distance of their direction bin."""
    d = np.linalg.norm(pos, axis=1)
    u = pos / np.maximum(d[:, None], 1e-9)
    lon = np.degrees(np.arctan2(u[:, 0], u[:, 2]))
    lat = np.degrees(np.arcsin(np.clip(-u[:, 1], -1, 1)))
    key = np.floor((lat + 90) / bin_deg).astype(np.int64) * 1000 + np.floor((lon + 180) / bin_deg).astype(np.int64)
    order = np.argsort(key, kind="stable")
    k, dd = key[order], d[order]
    starts = np.flatnonzero(np.r_[True, k[1:] != k[:-1]])
    ends = np.r_[starts[1:], len(k)]
    median = np.empty(len(d))
    for a, b in zip(starts, ends):
        median[order[a:b]] = np.median(dd[a:b])
    return d < near * median


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("folder", type=Path)
    ap.add_argument("--threshold", type=float, default=0.30, help="max RGB distance (0..1 per channel) to keep")
    ap.add_argument("--near", type=float, default=0.35, help="drop Gaussians nearer than this share of their direction's median distance")
    args = ap.parse_args()
    Image.MAX_IMAGE_PIXELS = None
    img = Image.open(args.folder / "pano.jpg").convert("RGB")
    img = img.resize((2048, 1024), Image.LANCZOS).filter(ImageFilter.GaussianBlur(2))
    pano = np.asarray(img, np.float32) / 255.0
    s = so.load_spz(args.folder / "sharp360/world.spz")
    diff = np.linalg.norm(s.rgb() - pano_colour(pano, s.pos.astype(np.float64)), axis=1)
    keep = (diff <= args.threshold) & ~in_front(s.pos.astype(np.float64), args.near)
    out = args.folder / "sharp360/world-clean.spz"
    so.save_spz(s.subset(keep), out)
    print(f"{args.folder.name}: dropped {(~keep).sum()} of {len(s)} Gaussians "
          f"({(~keep).mean() * 100:.1f}%): off-colour (> {args.threshold}) or floating in front (< {args.near} x median depth)")


if __name__ == "__main__":
    main()
