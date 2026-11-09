"""Build the cloud material the weather over the terrain is drawn with (WeatherLayer.kt, CloudLayer).

weather-mist(-dark).glb  a small quad carrying the cloud material: a tileable fractal-noise texture of
                         billows and gaps (white, or storm grey), sampled with repeat so the app can
                         drift it. The app takes the material and draws it on a layer mesh it builds
                         over the terrain, whose vertex alpha fades the cloud where the ground rises
                         into it and at the disc's rim (so no flat sheet ever cuts through a slope).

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
WHITE_SHADE = np.array([0.72, 0.75, 0.82])  # thin vapour shows a little blue-grey
GREY = np.array([0.6, 0.63, 0.69])
GREY_SHADE = np.array([0.33, 0.35, 0.4])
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


def mist_texture(seed: int, light: np.ndarray, shade: np.ndarray, cover: float) -> bytes:
    """Billows filling [cover] of the tile, soft-edged; dense cores bright, thin vapour darker and bluer."""
    n = tileable_fbm(SIZE, seed)
    cut = np.quantile(n, 1 - cover)
    body = smoothstep(cut - 0.06, cut + 0.14, n)
    alpha = 0.9 * body
    t = np.clip(0.2 + 0.8 * body, 0, 1)[..., None]
    rgb = shade * (1 - t) + light * t
    img = np.dstack([np.clip(rgb, 0, 1), np.clip(alpha, 0, 1)])
    buf = io.BytesIO()
    Image.fromarray((img * 255).astype(np.uint8), "RGBA").save(buf, "PNG", optimize=True)
    return buf.getvalue()


def write_glb(path: Path, name: str, texture: bytes, emissive: float) -> None:
    p = np.array([[-0.5, 0, -0.5], [0.5, 0, -0.5], [0.5, 0, 0.5], [-0.5, 0, 0.5]], np.float32)
    n = np.tile([0, 1, 0], (4, 1)).astype(np.float32)
    uv = np.array([[0, 0], [1, 0], [1, 1], [0, 1]], np.float32)
    idx = np.array([0, 2, 1, 0, 3, 2], np.uint32)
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
        "samplers": [{"magFilter": 9729, "minFilter": 9987, "wrapS": 10497, "wrapT": 10497}],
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
            {"bufferView": 0, "componentType": 5126, "count": 4, "type": "VEC3", "min": p.min(0).tolist(), "max": p.max(0).tolist()},
            {"bufferView": 1, "componentType": 5126, "count": 4, "type": "VEC3"},
            {"bufferView": 2, "componentType": 5126, "count": 4, "type": "VEC2"},
            {"bufferView": 3, "componentType": 5125, "count": 6, "type": "SCALAR"},
        ],
    }
    js = json.dumps(gltf, separators=(",", ":")).encode()
    js += b" " * (-len(js) % 4)
    glb = struct.pack("<III", 0x46546C67, 2, 12 + 8 + len(js) + 8 + len(buf))
    glb += struct.pack("<II", len(js), 0x4E4F534A) + js + struct.pack("<II", len(buf), 0x004E4942) + buf
    path.write_bytes(glb)
    print(f"{path.name}: {len(glb) / 1024:.0f} KB")


def main() -> None:
    write_glb(OUT / "weather-mist.glb", "weather-mist", mist_texture(11, WHITE, WHITE_SHADE, cover=0.55), 0.4)
    write_glb(OUT / "weather-mist-dark.glb", "weather-mist-dark", mist_texture(23, GREY, GREY_SHADE, cover=0.7), 0.22)


if __name__ == "__main__":
    main()
