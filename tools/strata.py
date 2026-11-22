"""Side-wall texture for terrain models: a cut through layered sandstone, in the spirit of a
geological block diagram. Pale strata bands of varying thickness and tone with fine grain, a faint
survey grid, and a soft darkening toward the base.

The image covers STRATA_WIDTH_M across (it repeats around the wall) by STRATA_HEIGHT_M up from the
model's base (row 0 is the top), so strata keep the same real size on every model.
"""

from __future__ import annotations

import io

import numpy as np
from PIL import Image

STRATA_WIDTH_M = 0.12
STRATA_HEIGHT_M = 0.30
STRATA_PX = (512, 1280)          # (width, height)
GRID_M = 0.03                    # survey grid spacing
GRID_HALF_WIDTH_PX = 2.5         # soft line half-width (~0.6 mm): visible on a landscape, delicate on a puck
GRID_STRENGTH = 0.04             # how much a line darkens the stone
SEED = 7

# sRGB palette from cream to warm tan, with a hint of rose (like sandstone in daylight).
PALETTE = np.array([
    (236, 228, 214), (226, 214, 196), (214, 198, 176), (203, 184, 162),
    (222, 206, 190), (240, 234, 224), (196, 176, 156), (230, 220, 204),
], dtype=np.float64)


def _periodic_noise(rng: np.random.Generator, w: int, h: int, cells_x: int, cells_y: int) -> np.ndarray:
    """Smooth value noise that tiles horizontally (wraps in x), in 0..1."""
    grid = rng.random((cells_y + 1, cells_x))
    xs = np.arange(w) / w * cells_x
    ys = np.arange(h) / (h - 1) * cells_y
    x0 = np.floor(xs).astype(int)
    y0 = np.minimum(np.floor(ys).astype(int), cells_y - 1)
    fx = xs - x0
    fy = ys - y0
    fx = fx * fx * (3 - 2 * fx)
    fy = fy * fy * (3 - 2 * fy)
    x1 = (x0 + 1) % cells_x
    a = grid[y0][:, x0] * (1 - fx) + grid[y0][:, x1] * fx
    b = grid[y0 + 1][:, x0] * (1 - fx) + grid[y0 + 1][:, x1] * fx
    return a * (1 - fy)[:, None] + b * fy[:, None]


def strata_image() -> Image.Image:
    w, h = STRATA_PX
    rng = np.random.default_rng(SEED)
    px_per_m = h / STRATA_HEIGHT_M

    # Bands: random thicknesses (1.5-9 mm), each a palette tone, with soft transitions.
    tone = np.empty((h, 3))
    y = 0
    prev = PALETTE[0]
    while y < h:
        t = int(rng.uniform(0.0015, 0.009) * px_per_m)
        col = PALETTE[rng.integers(len(PALETTE))] + rng.normal(0, 3, 3)
        tone[y:y + t] = col
        y += t
    # Soften band edges a little.
    k = np.ones(5) / 5
    tone = np.stack([np.convolve(np.pad(tone[:, c], 2, mode="edge"), k, mode="valid") for c in range(3)], 1)

    img = np.repeat(tone[:, None, :], w, axis=1)
    # Bands wander slightly: shift each row's tone by low-frequency noise (sampled per column).
    wander = (_periodic_noise(rng, w, h, 6, 4) - 0.5) * 0.0025 * px_per_m
    rows = np.clip(np.arange(h)[:, None] + wander, 0, h - 1).astype(int)
    img = tone[rows]
    # Grain: fine noise, stretched horizontally like sediment.
    grain = _periodic_noise(rng, w, h, 128, 600) - 0.5
    img += grain[..., None] * 14
    # Faint survey grid.
    gx = (np.arange(w) / w * STRATA_WIDTH_M / GRID_M) % 1
    gy = (np.arange(h) / px_per_m / GRID_M) % 1
    # Antialiased lines: coverage falls off linearly with distance (in pixels) from the line centre.
    line = lambda f, n: np.clip(1 - np.minimum(f, 1 - f) * n / GRID_HALF_WIDTH_PX, 0, 1)
    grid = np.maximum(line(gx[None, :], w * GRID_M / STRATA_WIDTH_M), line(gy[:, None], GRID_M * px_per_m))
    img *= 1 - GRID_STRENGTH * grid[..., None]
    # Darker toward the base (row h-1 is the model's base), like a block shadowing itself.
    depth = np.linspace(0, 1, h)[:, None, None]
    img *= 1 - 0.18 * depth ** 1.5
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8))


def strata_jpeg(quality: int = 82) -> bytes:
    buf = io.BytesIO()
    strata_image().save(buf, "JPEG", quality=quality, optimize=True, progressive=False)
    return buf.getvalue()


if __name__ == "__main__":
    import sys
    strata_image().save(sys.argv[1] if len(sys.argv) > 1 else "strata.png")
