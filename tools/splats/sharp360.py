"""SHARP 360: a 360-degree panorama -> one splat world around the viewer, with Apple SHARP locally.

The panorama is cut into overlapping 90-degree perspective views (8 around the horizon, one up, one
down). SHARP predicts Gaussians for each view; each view's depth scale is then matched to its
neighbours where they overlap (least squares on log ratios), every view keeps only the directions
it is closest to, and all are rotated into one frame with the viewer at the origin
(OpenCV: x right, y down, z forward). Convert the result with place_world.py.

    uv run --project tools/splats python tools/splats/sharp360.py <hike> [--size 1536]

Reads    assets-src/raw/worlds/<hike>/pano.jpg (prepare_pano.py)
Writes   assets-src/raw/worlds/<hike>/sharp360/view-XX.jpg|.ply (resumable) and world.ply
SHARP's model licence is research-only (cleared for prototyping); see the licence note above it.
"""

from __future__ import annotations

import argparse
import json
import logging
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import splat_ops as so  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
WORLDS = ROOT / "assets-src/raw/worlds"
FOV_DEG = 90.0
# (yaw, pitch) in degrees: pitch positive looks up.
VIEWS = [(yaw, 0.0) for yaw in range(0, 360, 45)] + [(0.0, 90.0), (0.0, -90.0)]
ALPHA_MIN = 0.03
BIN_DEG = 3.0          # direction bins for the overlap depth comparison
SEAM_MARGIN_DEG = 1.5  # keep a little beyond each view's own directions, so seams don't crack


def rotation(yaw_deg: float, pitch_deg: float) -> np.ndarray:
    """View -> world rotation (OpenCV axes): turn about -y (yaw to the right), then pitch up."""
    y, p = math.radians(yaw_deg), math.radians(pitch_deg)
    ry = np.array([[math.cos(y), 0, math.sin(y)], [0, 1, 0], [-math.sin(y), 0, math.cos(y)]])
    rx = np.array([[1, 0, 0], [0, math.cos(p), -math.sin(p)], [0, math.sin(p), math.cos(p)]])
    return ry @ rx


def render_view(pano: np.ndarray, rot: np.ndarray, size: int) -> Image.Image:
    h, w, _ = pano.shape
    f = (size / 2) / math.tan(math.radians(FOV_DEG) / 2)
    xs = (np.arange(size) + 0.5 - size / 2) / f
    xx, yy = np.meshgrid(xs, xs)
    d = np.stack([xx, yy, np.ones_like(xx)], -1) @ rot.T
    d /= np.linalg.norm(d, axis=-1, keepdims=True)
    lon = np.arctan2(d[..., 0], d[..., 2])
    lat = np.arcsin(np.clip(-d[..., 1], -1, 1))
    u = (lon / (2 * math.pi) + 0.5) * w - 0.5
    v = (0.5 - lat / math.pi) * h - 0.5
    x0 = np.floor(u).astype(int)
    y0 = np.clip(np.floor(v).astype(int), 0, h - 2)
    fx, fy = (u - x0)[..., None], np.clip(v - y0, 0, 1)[..., None]
    x0, x1 = x0 % w, (x0 + 1) % w
    img = (pano[y0, x0] * (1 - fx) * (1 - fy) + pano[y0, x1] * fx * (1 - fy)
           + pano[y0 + 1, x0] * (1 - fx) * fy + pano[y0 + 1, x1] * fx * fy)
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8))


def view_dirs() -> np.ndarray:
    return np.stack([rotation(y, p)[:, 2] for y, p in VIEWS])  # each view's forward axis in world


def direction_bins(pos: np.ndarray) -> np.ndarray:
    d = pos / np.maximum(np.linalg.norm(pos, axis=1, keepdims=True), 1e-9)
    lon = np.degrees(np.arctan2(d[:, 0], d[:, 2]))
    lat = np.degrees(np.arcsin(np.clip(-d[:, 1], -1, 1)))
    return (np.floor((lat + 90) / BIN_DEG).astype(np.int64) * 1000 + np.floor((lon + 180) / BIN_DEG).astype(np.int64))


def binned_depth(s: so.Splats) -> dict[int, float]:
    """Opacity-weighted median distance per direction bin (the visible surface, roughly)."""
    keys = direction_bins(s.pos)
    dist = np.linalg.norm(s.pos, axis=1)
    order = np.lexsort((dist, keys))
    keys, dist, w = keys[order], dist[order], s.alpha[order]
    out: dict[int, float] = {}
    starts = np.flatnonzero(np.r_[True, keys[1:] != keys[:-1]])
    ends = np.r_[starts[1:], len(keys)]
    for a, b in zip(starts, ends):
        if b - a < 8:
            continue
        cw = np.cumsum(w[a:b])
        out[int(keys[a])] = float(dist[a:b][np.searchsorted(cw, cw[-1] / 2)])
    return out


def solve_scales(depths: list[dict[int, float]]) -> np.ndarray:
    """log s_i - log s_j = log(d_j / d_i) over overlapping bins; view 0 keeps scale 1."""
    rows, rhs, wts = [], [], []
    n = len(depths)
    for i in range(n):
        for j in range(i + 1, n):
            common = depths[i].keys() & depths[j].keys()
            if len(common) < 20:
                continue
            r = np.median([math.log(depths[j][k] / depths[i][k]) for k in common])
            row = np.zeros(n)
            row[i], row[j] = 1, -1
            rows.append(row)
            rhs.append(r)
            wts.append(math.sqrt(len(common)))
            logging.info("  overlap %d-%d: %d bins, ratio %.2f", i, j, len(common), math.exp(r))
    gauge = np.zeros(n)
    gauge[0] = 1
    a = np.vstack([np.array(rows) * np.array(wts)[:, None], gauge * 100])
    b = np.r_[np.array(rhs) * np.array(wts), 0]
    return np.exp(np.linalg.lstsq(a, b, rcond=None)[0])


def own_directions(pos: np.ndarray, view: int, dirs: np.ndarray) -> np.ndarray:
    """True where this view is the closest (within a small margin) to the Gaussian's direction."""
    d = pos / np.maximum(np.linalg.norm(pos, axis=1, keepdims=True), 1e-9)
    cos = d @ dirs.T
    best = cos.max(1)
    return cos[:, view] >= best - (1 - math.cos(math.radians(SEAM_MARGIN_DEG)))


def main() -> None:
    logging.basicConfig(level=logging.INFO, format="%(message)s")
    ap = argparse.ArgumentParser()
    ap.add_argument("hike")
    ap.add_argument("--size", type=int, default=1536, help="pixels per view (square)")
    args = ap.parse_args()
    folder = WORLDS / args.hike / "sharp360"
    folder.mkdir(parents=True, exist_ok=True)
    Image.MAX_IMAGE_PIXELS = None
    pano = np.asarray(Image.open(WORLDS / args.hike / "pano.jpg").convert("RGB"), np.float32)

    from generators import GENERATORS
    from sharp.utils import io as sharp_io
    # SHARP takes a 35 mm-equivalent focal length (measured on the diagonal); pick the one that
    # gives exactly the views' focal length in pixels.
    f_px = (args.size / 2) / math.tan(math.radians(FOV_DEG) / 2)
    focal35 = 10.0 * f_px / sharp_io.convert_focallength(args.size, args.size, 10.0)
    views: list[so.Splats] = []
    for i, (yaw, pitch) in enumerate(VIEWS):
        img, ply = folder / f"view-{i:02d}.jpg", folder / f"view-{i:02d}.ply"
        rot = rotation(yaw, pitch)
        if not img.exists():
            render_view(pano, rot, args.size).save(img, quality=95)
        if not ply.exists():
            logging.info("view %d (yaw %g, pitch %g): SHARP", i, yaw, pitch)
            GENERATORS["sharp"](img, ply, focal35)
        s = so.load_ply(ply)[0]
        s = s.subset((s.alpha >= ALPHA_MIN) & (s.pos[:, 2] > 0))
        pos = s.pos.astype(np.float64) @ rot.T
        cov = np.einsum("ij,njk,lk->nil", rot, s.cov.astype(np.float64), rot)
        views.append(so.Splats(pos.astype(np.float32), cov.astype(np.float32), s.alpha, s.dc))

    logging.info("matching depth scales between views")
    scales = solve_scales([binned_depth(v) for v in views])
    dirs = view_dirs()
    parts = []
    for i, (v, k) in enumerate(zip(views, scales)):
        keep = own_directions(v.pos, i, dirs)
        v = v.subset(keep)
        parts.append(so.Splats((v.pos * k).astype(np.float32), (v.cov * k * k).astype(np.float32), v.alpha, v.dc))
        logging.info("view %d: scale %.2f, %d Gaussians kept", i, k, keep.sum())
    world = so.Splats(*(np.concatenate([getattr(p, f) for p in parts]) for f in ("pos", "cov", "alpha", "dc")))
    out = folder / "world.spz"
    so.save_spz(world, out)
    (folder / "world.json").write_text(json.dumps({
        "views": [{"yaw": y, "pitch": p, "scale": round(float(k), 3)} for (y, p), k in zip(VIEWS, scales)],
        "gaussians": len(world), "frame": "OpenCV (x right, y down, z forward), viewer at origin, SHARP metres",
    }, indent=1) + "\n")
    logging.info("%s: %d Gaussians -> %s", args.hike, len(world), out.relative_to(ROOT))


if __name__ == "__main__":
    main()
