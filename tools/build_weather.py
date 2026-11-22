"""Build the billows the cloud over the terrain is heaped from (WeatherLayer.kt, CloudBank).

weather-puff(-dark)(-low)-N.glb  an upright quad carrying one billow of cumulus (white, or storm grey), lit from
                           above with its own shadow below; the app turns each to the viewer and heaps
                           them into banks, so cloud has depth from every side; -low
                           is the shaded underside of a heap.
weather-wind.glb           one segment of a wind ribbon: a flat and an upright strip crossed along +x, soft at
                           both edges and fading at both ends, so segments laid end to end along a curved
                           path read as one smooth, tapered streak from any side.
weather-spray.glb          a plume of spindrift on the same crossed strips: blown snow dense at its head (-x)
                           and fraying into strands downwind (+x); the app points it along the wind.

    uv run --project tools python tools/build_weather.py
"""

from __future__ import annotations

import io
import json
import struct
from pathlib import Path

import numpy as np
from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "app/src/main/assets/models"
WHITE = np.array([1.0, 1.0, 1.0])
# Shades stay light: on a headset the room lights the volume dimly, so cloud drawn as grey as it would be
# in a photograph read as dark grey whatever the weather (PICO feedback, V4).
WHITE_SHADE = np.array([0.82, 0.85, 0.9])  # thin vapour shows a little blue-grey
GREY = np.array([0.7, 0.72, 0.77])
GREY_SHADE = np.array([0.45, 0.47, 0.52])
SIZE = 512


def tileable_fbm(size: int, seed: int, slope: float = 3.4, lowest: int = 2) -> np.ndarray:
    """Fractal noise in 0..1 that tiles: white noise shaped to a 1/f^slope spectrum (periodic by construction)."""
    rng = np.random.default_rng(seed)
    spectrum = np.fft.fft2(rng.standard_normal((size, size)))
    fy = np.fft.fftfreq(size)[:, None] * size
    fx = np.fft.fftfreq(size)[None, :] * size
    f = np.hypot(fx, fy)
    f[0, 0] = 1
    shaped = spectrum / f ** (slope / 2)
    shaped[f < lowest] = 0  # no blobs bigger than half the tile
    n = np.real(np.fft.ifft2(shaped))
    return (n - n.min()) / (n.max() - n.min())


def smoothstep(e0: float, e1: float, x: np.ndarray) -> np.ndarray:
    t = np.clip((x - e0) / (e1 - e0), 0, 1)
    return t * t * (3 - 2 * t)


# A billow is drawn over the full square at PUFF px, then cropped to where it has any cloud (about the
# middle 80% x 50%): the quad the app draws is cut to the same box, so a billow looks the same but
# blends about 60% fewer empty fragments (it covered only ~18% of its square), and the same file
# carries about twice the texels across the cloud.
PUFF = 384


def puff_texture(seed: int, light: np.ndarray, shade: np.ndarray) -> np.ndarray:
    """One billow of cumulus, seen from the side: a few soft lobes eroded by noise, lit from above (white
    crowns, a blue-grey underside flattened like a cloud base), so a bank of them reads as a volume."""
    rng = np.random.default_rng(seed)
    y, x = np.mgrid[0:PUFF, 0:PUFF] / (PUFF - 1) * 2 - 1  # y down
    # A smooth union of soft lobes (summed gaussians), crowned higher in the middle.
    density = np.zeros((PUFF, PUFF))
    for _ in range(9):
        cx = rng.uniform(-0.42, 0.42)
        cy = rng.uniform(-0.05, 0.25) - 0.35 * (1 - abs(cx) / 0.42) * rng.uniform(0.3, 1)
        r = rng.uniform(0.18, 0.3)
        density += np.exp(-((x - cx) ** 2 + ((y - cy) * 1.15) ** 2) / (2 * r * r))
    density /= density.max()
    # Billows within billows: broad noise erodes the outline, finer noise the fringe.
    broad = tileable_fbm(PUFF, seed + 100, slope=3.2, lowest=2)
    fine = tileable_fbm(PUFF, seed + 200, slope=2.2, lowest=6)
    density = density + 0.32 * (broad - 0.5) + 0.06 * (fine - 0.5)
    density *= smoothstep(0.98, 0.7, np.hypot(x, y * 1.1))  # nothing reaches the quad's edge
    density *= smoothstep(0.55, 0.3, y)  # a flat base
    alpha = smoothstep(0.12, 0.78, density) ** 1.3 * 0.9
    # Self-shadow: light from above, so cloud with more cloud above it is darker (a march up the column).
    above = np.zeros_like(density)
    for k in range(1, 24):
        above += np.clip(np.roll(density, k * 3, axis=0), 0, None) * (np.arange(PUFF)[:, None] >= k * 3)
    t = np.clip(1.2 - 0.055 * above - 0.2 * (y + 0.2), 0, 1) ** 1.1
    t = t[..., None]
    rgb = shade * (1 - t) + light * t
    return np.dstack([np.clip(rgb, 0, 1), np.clip(alpha, 0, 1)])


def cloud_box(images: list[np.ndarray], margin: int = 3) -> tuple[int, int, int, int]:
    """The smallest box (x0, y0, x1, y1, pixels) holding every texel with any cloud in all [images]."""
    alpha = np.max([(im[..., 3] * 255).astype(np.uint8) for im in images], axis=0)
    ys, xs = np.nonzero(alpha)
    n = alpha.shape[0]
    return max(0, xs.min() - margin), max(0, ys.min() - margin), min(n, xs.max() + 1 + margin), min(n, ys.max() + 1 + margin)


def cropped_puff(img: np.ndarray, box: tuple[int, int, int, int]) -> tuple[bytes, tuple]:
    """[img] cut to [box] as PNG, and the upright quad (positions in the full square's -0.5..0.5) and
    UVs that show it where it stood in the square."""
    x0, y0, x1, y1 = box
    n = img.shape[0]
    full = (img * 255).astype(np.uint8)
    outside = full[..., 3].copy()
    outside[y0:y1, x0:x1] = 0
    assert not outside.any(), "the box cuts off cloud"
    buf = io.BytesIO()
    Image.fromarray(full[y0:y1, x0:x1], "RGBA").save(buf, "PNG", optimize=True)
    l, r_, t, b = x0 / n - 0.5, x1 / n - 0.5, 0.5 - y0 / n, 0.5 - y1 / n
    p = np.array([[l, t, 0], [r_, t, 0], [r_, b, 0], [l, b, 0]], np.float32)
    nrm = np.tile([0, 0, 1], (4, 1)).astype(np.float32)
    uv = np.array([[0, 0], [1, 0], [1, 1], [0, 1]], np.float32)
    idx = np.array([0, 3, 2, 0, 2, 1], np.uint32)
    return buf.getvalue(), (p, nrm, uv, idx)


def png(rgb: np.ndarray, alpha: np.ndarray) -> bytes:
    img = np.dstack([np.clip(rgb, 0, 1), np.clip(alpha, 0, 1)])
    buf = io.BytesIO()
    Image.fromarray((img * 255).astype(np.uint8), "RGBA").save(buf, "PNG", optimize=True)
    return buf.getvalue()


RIBBON_LONG, RIBBON_WIDE = 128, 32
# Share of a segment at each end that fades out: the app overlaps neighbouring segments by as much.
RIBBON_END = 0.18


def ribbon_texture() -> bytes:
    """A streak of moving air along u: a bright thin core in a soft halo across v, fading at both ends of u."""
    v, u = np.mgrid[0:RIBBON_WIDE, 0:RIBBON_LONG] + 0.5
    u = u / RIBBON_LONG
    v = v / RIBBON_WIDE * 2 - 1
    across = 0.55 * np.exp(-(v / 0.5) ** 2) + 0.45 * np.exp(-(v / 0.16) ** 2)
    across *= smoothstep(1.0, 0.8, np.abs(v))  # nothing at the strip's edge
    along = smoothstep(0, RIBBON_END, u) * smoothstep(1, 1 - RIBBON_END, u)
    alpha = across * along
    # White in the core, a touch of sky blue in the halo.
    core = np.exp(-(v / 0.22) ** 2)[..., None]
    rgb = np.array([0.82, 0.9, 1.0]) * (1 - core) + np.array([1.0, 1.0, 1.0]) * core
    return png(rgb, alpha)


def spray_texture(seed: int = 3) -> bytes:
    """Blown snow: a soft plume, dense at its head (left, where it leaves the crest), spreading and fraying
    into strands downwind."""
    w, h = 128, 64
    py, px = np.mgrid[0:h, 0:w]
    y = (py + 0.5) / h * 2 - 1
    x = (px + 0.5) / w * 2 - 1
    spread = 0.22 + 0.4 * (x + 1) / 2  # wider downwind (+x), as the plume spreads
    density = np.exp(-(y / spread) ** 2) * smoothstep(-1.0, -0.6, x) * smoothstep(1.0, -0.1, x)
    # Strands along the wind: noise whose features are eight times longer along x than across.
    rng = np.random.default_rng(seed)
    spectrum = np.fft.fft2(rng.standard_normal((h, w)))
    f = np.hypot(np.fft.fftfreq(w)[None, :] * w * 8, np.fft.fftfreq(h)[:, None] * h)
    f[0, 0] = 1
    shaped = spectrum / f ** 1.3
    shaped[f < 3] = 0
    strands = np.real(np.fft.ifft2(shaped))
    strands = (strands - strands.min()) / (strands.max() - strands.min())
    density *= 0.55 + 0.9 * (strands - 0.5) * smoothstep(-0.7, 0.4, x) + 0.45 * smoothstep(0.4, -0.7, x)
    alpha = smoothstep(0.04, 0.8, density) * 0.8
    rgb = np.ones((h, w, 3)) * np.array([0.97, 0.98, 1.0])
    return png(rgb, alpha)


def ribbon_mesh() -> tuple[np.ndarray, np.ndarray, np.ndarray, np.ndarray]:
    """A flat strip (across z) and an upright one (across y), 1 long along x (-0.5..0.5) and 1 wide."""
    p = np.array([[-0.5, 0, -0.5], [0.5, 0, -0.5], [0.5, 0, 0.5], [-0.5, 0, 0.5],
                  [-0.5, -0.5, 0], [0.5, -0.5, 0], [0.5, 0.5, 0], [-0.5, 0.5, 0]], np.float32)
    n = np.array([[0, 1, 0]] * 4 + [[0, 0, 1]] * 4, np.float32)
    uv = np.array([[0, 0], [1, 0], [1, 1], [0, 1]] * 2, np.float32)
    idx = np.array([0, 2, 1, 0, 3, 2, 4, 5, 6, 4, 6, 7], np.uint32)
    return p, n, uv, idx


def quad_mesh(upright: bool) -> tuple[np.ndarray, np.ndarray, np.ndarray, np.ndarray]:
    if upright:  # a quad standing in the XY plane, facing +Z (turned to the viewer by the app)
        p = np.array([[-0.5, 0.5, 0], [0.5, 0.5, 0], [0.5, -0.5, 0], [-0.5, -0.5, 0]], np.float32)
        n = np.tile([0, 0, 1], (4, 1)).astype(np.float32)
    else:
        p = np.array([[-0.5, 0, -0.5], [0.5, 0, -0.5], [0.5, 0, 0.5], [-0.5, 0, 0.5]], np.float32)
        n = np.tile([0, 1, 0], (4, 1)).astype(np.float32)
    uv = np.array([[0, 0], [1, 0], [1, 1], [0, 1]], np.float32)
    idx = np.array([0, 2, 1, 0, 3, 2] if not upright else [0, 3, 2, 0, 2, 1], np.uint32)
    return p, n, uv, idx


def write_glb(path: Path, name: str, texture: bytes, emissive: float, upright: bool = False, mesh=None,
              clamp: bool = False) -> None:
    p, n, uv, idx = mesh if mesh is not None else quad_mesh(upright)
    blobs = [p.tobytes(), n.tobytes(), uv.tobytes(), idx.tobytes(), texture]
    offsets, buf = [], b""
    for b in blobs:
        offsets.append(len(buf))
        buf += b + b"\0" * (-len(b) % 4)
    gltf = {
        "asset": {"version": "2.0", "generator": "olymp tools/build_weather.py"},
        "scene": 0, "scenes": [{"nodes": [0]}], "nodes": [{"mesh": 0, "name": name}],
        "meshes": [{"name": name, "primitives": [{"attributes": {"POSITION": 0, "NORMAL": 1, "TEXCOORD_0": 2},
                                                   "indices": 3, "material": 0}]}],
        "materials": [{"name": f"{name}-material", "alphaMode": "BLEND", "doubleSided": True,
                       "pbrMetallicRoughness": {"baseColorTexture": {"index": 0}, "metallicFactor": 0.0, "roughnessFactor": 1.0},
                       # Lit from within as well, so cloud stays white on the room's shaded side (the daylight tint dims it).
                       "emissiveTexture": {"index": 0}, "emissiveFactor": [emissive] * 3}],
        "textures": [{"sampler": 0, "source": 0}],
        "samplers": [{"magFilter": 9729, "minFilter": 9987, "wrapS": 33071 if clamp else 10497, "wrapT": 33071 if clamp else 10497}],
        "images": [{"bufferView": 4, "mimeType": "image/png", "name": f"{name}-texture"}],
        "buffers": [{"byteLength": len(buf)}],
        "bufferViews": [
            {"buffer": 0, "byteOffset": offsets[0], "byteLength": len(blobs[0]), "target": 34962},
            {"buffer": 0, "byteOffset": offsets[1], "byteLength": len(blobs[1]), "target": 34962},
            {"buffer": 0, "byteOffset": offsets[2], "byteLength": len(blobs[2]), "target": 34962},
            {"buffer": 0, "byteOffset": offsets[3], "byteLength": len(blobs[3]), "target": 34963},
            {"buffer": 0, "byteOffset": offsets[4], "byteLength": len(blobs[4])},
        ],
        "accessors": [
            {"bufferView": 0, "componentType": 5126, "count": len(p), "type": "VEC3", "min": p.min(0).tolist(), "max": p.max(0).tolist()},
            {"bufferView": 1, "componentType": 5126, "count": len(n), "type": "VEC3"},
            {"bufferView": 2, "componentType": 5126, "count": len(uv), "type": "VEC2"},
            {"bufferView": 3, "componentType": 5125, "count": len(idx), "type": "SCALAR"},
        ],
    }
    js = json.dumps(gltf, separators=(",", ":")).encode()
    js += b" " * (-len(js) % 4)
    glb = struct.pack("<III", 0x46546C67, 2, 12 + 8 + len(js) + 8 + len(buf))
    glb += struct.pack("<II", len(js), 0x4E4F534A) + js + struct.pack("<II", len(buf), 0x004E4942) + buf
    path.write_bytes(glb)
    print(f"{path.name}: {len(glb) / 1024:.0f} KB")


def main() -> None:
    # Crowns (white, lit) and bases (the heap's shaded underside), in white and in storm grey.
    puffs = {}
    for i, seed in enumerate([5, 9, 14]):
        puffs[f"weather-puff-{i}"] = (puff_texture(seed, WHITE, WHITE_SHADE * 0.95), 0.75)
        puffs[f"weather-puff-low-{i}"] = (puff_texture(seed + 20, WHITE_SHADE * 1.08, WHITE_SHADE * 0.8), 0.6)
        puffs[f"weather-puff-dark-{i}"] = (puff_texture(seed + 40, GREY, GREY_SHADE), 0.5)
        puffs[f"weather-puff-dark-low-{i}"] = (puff_texture(seed + 60, GREY_SHADE * 1.25, GREY_SHADE * 0.85), 0.38)
    # One box for all, so every billow keeps the same quad (and the same place in its heap).
    box = cloud_box([img for img, _ in puffs.values()])
    print(f"billow box {box} of {PUFF} px: {(box[2] - box[0]) * (box[3] - box[1]) / PUFF ** 2:.0%} of the square")
    for name, (img, emissive) in puffs.items():
        texture, mesh = cropped_puff(img, box)
        write_glb(OUT / f"{name}.glb", name, texture, emissive, mesh=mesh, clamp=True)
    # Wind: ribbon segments chained along the air's path over the terrain, and spindrift off the crests.
    write_glb(OUT / "weather-wind.glb", "weather-wind", ribbon_texture(), 0.7, mesh=ribbon_mesh(), clamp=True)
    write_glb(OUT / "weather-spray.glb", "weather-spray", spray_texture(), 0.6, mesh=ribbon_mesh(), clamp=True)


if __name__ == "__main__":
    main()
