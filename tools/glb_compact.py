"""Smaller map GLBs that PICO's loader reads as-is (Spatial SDK 6.1, "Supported model formats";
checked in PICO Emulator 6.1). Used by build_models.py.

* Map textures as WebP (EXT_texture_webp). Each quality is the lowest whose SSIM against the
  uncompressed map is at least that of the JPEG it replaced (docs/v4-notes/apk-size.md); in the APK,
  where GLBs are deflated, the maps take 25-30% less.
* Normals as normalized int8 and texture coordinates as normalized uint16 (KHR_mesh_quantization):
  1/127 of a unit normal and 1/65535 of the texture (a 40th of a pixel at 1536 px) are below what
  shading or sampling can show. Positions stay float32: quantizing them needs a dequantizing node
  transform, which would sit on the entity the app moves and scales.
* Triangles reordered so each starts at its lowest vertex and the list runs in vertex order (winding
  kept). Delaunay lists them in no useful order; sorted, the APK's deflate finds far more repeats.
"""

from __future__ import annotations

import io

import numpy as np
from PIL import Image

WEBP_MIME = "image/webp"
EXT_WEBP = "EXT_texture_webp"
EXT_QUANT = "KHR_mesh_quantization"

# Bytes per quantized normal (x, y, z, pad): its bufferView's byteStride.
NORMAL_STRIDE = 4

# glTF component types
BYTE, UNSIGNED_SHORT = 5120, 5123


def webp_bytes(img: Image.Image, quality: int) -> bytes:
    buf = io.BytesIO()
    img.convert("RGB").save(buf, "WEBP", quality=quality, method=6)
    return buf.getvalue()


def quantized_normals(n: np.ndarray) -> np.ndarray:
    """(N, 4) int8: x, y, z normalized to +-127, padded to 4 bytes (attribute alignment; the
    bufferView needs byteStride NORMAL_STRIDE)."""
    q = np.round(np.clip(np.asarray(n, np.float64), -1.0, 1.0) * 127).astype(np.int8)
    return np.hstack([q, np.zeros((len(q), 1), np.int8)])


def quantized_uv(uv: np.ndarray) -> np.ndarray:
    """(N, 2) uint16 normalized to 0..65535."""
    return np.round(np.clip(np.asarray(uv, np.float64), 0.0, 1.0) * 65535).astype(np.uint16)


def reorder_triangles(tris: np.ndarray) -> np.ndarray:
    """Same triangles, same winding: each rotated to start at its lowest vertex, sorted by vertices."""
    t = np.asarray(tris).reshape(-1, 3)
    k = np.argmin(t, axis=1)
    rows = np.arange(len(t))[:, None]
    t = t[rows, (k[:, None] + np.arange(3)) % 3]
    return t[np.lexsort((t[:, 2], t[:, 1], t[:, 0]))]


def normal_accessor(count: int, view: int) -> dict:
    return {"bufferView": view, "componentType": BYTE, "normalized": True, "count": count, "type": "VEC3"}


def uv_accessor(count: int, view: int) -> dict:
    return {"bufferView": view, "componentType": UNSIGNED_SHORT, "normalized": True, "count": count, "type": "VEC2"}


def webp_texture(source: int, sampler: int) -> dict:
    """A texture whose only image is WebP (the extension is required, so no JPEG fallback is stored)."""
    return {"sampler": sampler, "extensions": {EXT_WEBP: {"source": source}}}
