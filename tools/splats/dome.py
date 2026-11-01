"""Build the surround dome for each destination: a sphere around the photo's camera that shows the
photo where it was taken and continues it smoothly into sky and ground everywhere else.

In the place Stage the dome fades in around the viewer and replaces their room; the splat stands
inside it. The texture is an equirectangular panorama in the splat's asset frame (y up), centred
on the photo's camera: inside the photo's field of view it is the photo, outside it is filled by
pull-push inpainting, so colours and light continue without a seam.

Run from the project root, after `splats.py process`:
    uv run --project tools/splats python tools/splats/dome.py [hike-id ...]

Writes   app/src/main/assets/models/<hike>-dome.glb  (inward-facing sphere, emissive panorama)
Updates  assets-src/splats/<hike>-finish.json with "dome" (asset, radius in metres)
"""

from __future__ import annotations

import io
import json
import math
import struct
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter

ROOT = Path(__file__).resolve().parents[2]
PHOTO_DIR = ROOT / "assets-src/raw/splats/photos"
SIDECAR_DIR = ROOT / "assets-src/splats"
MODEL_DIR = ROOT / "app/src/main/assets/models"
PANO_W, PANO_H = 4096, 2048
FEATHER = 0.06          # photo edge feather, as a fraction of the photo's shorter side
RADIUS_M = 600.0        # at least; always beyond the splat's farthest content
SEGMENTS_LON, SEGMENTS_LAT = 96, 48
JPEG_QUALITY = 88
# PICO ignores KHR_materials_unlit, so the app gives the dome an unlit material when it loads
# (PlaceStage's drawUnlit) and the panorama keeps the photo's own colours, those of the splat in
# front of it. (Brightening it 1.4x for PICO's lighting instead clipped pale skies to white, a grey
# band around the splat.)
# Even unlit, the dome goes through a tone curve the splat in front of it skips (it crushes dark
# tones and tops out at 207): what a texture value 0, 17, ..., 255 shows on screen, measured on a
# grey test chart in the emulator. The splat shows the photo nearly as it is, so the panorama is
# stored through the inverse curve, every tone landing where the splat has it (up to 207).
CHART_STEPS = np.linspace(0, 255, 16)
CHART_SHOWN = np.array([0, 3, 11, 23, 38, 54, 73, 92, 112, 131, 149, 165, 178, 190, 199, 207], float)


def match_splat(pano: np.ndarray) -> np.ndarray:
    """Texture values (0..1) that show `pano`'s colours (0..1) on screen as the splat shows them."""
    return np.interp(np.clip(pano, 0, 1) * 255, CHART_SHOWN, CHART_STEPS) / 255


def directions(w: int, h: int) -> np.ndarray:
    """Unit direction per panorama pixel: longitude 0 looks along -z, latitude +90 is +y."""
    lon = (np.arange(w) + 0.5) / w * 2 * math.pi - math.pi
    lat = math.pi / 2 - (np.arange(h) + 0.5) / h * math.pi
    lon, lat = np.meshgrid(lon, lat)
    return np.stack([np.cos(lat) * np.sin(lon), np.sin(lat), -np.cos(lat) * np.cos(lon)], -1)


def project_photo(photo: Image.Image, cam: dict) -> tuple[np.ndarray, np.ndarray]:
    """Photo colours and feathered coverage (0..1) on the panorama."""
    fwd = np.asarray(cam["forward"], float)
    up = np.asarray(cam["up"], float)
    right = np.cross(fwd, up)
    w, h = photo.size
    f = (h / 2) / math.tan(math.radians(cam["verticalFovDeg"]) / 2)
    d = directions(PANO_W, PANO_H)
    cz = d @ fwd
    ahead = cz > 1e-3
    cz = np.where(ahead, cz, 1.0)
    px = f * (d @ right) / cz + w / 2
    py = h / 2 - f * (d @ up) / cz
    inside = ahead & (px >= 0) & (px < w - 1) & (py >= 0) & (py < h - 1)
    img = np.asarray(photo.convert("RGB"), np.float32) / 255.0
    x0 = np.clip(px.astype(int), 0, w - 2)
    y0 = np.clip(py.astype(int), 0, h - 2)
    fx, fy = np.clip(px - x0, 0, 1)[..., None], np.clip(py - y0, 0, 1)[..., None]
    col = (img[y0, x0] * (1 - fx) * (1 - fy) + img[y0, x0 + 1] * fx * (1 - fy)
           + img[y0 + 1, x0] * (1 - fx) * fy + img[y0 + 1, x0 + 1] * fx * fy)
    edge = np.minimum.reduce([px, w - 1 - px, py, h - 1 - py]) / (FEATHER * min(w, h))
    alpha = np.where(inside, np.clip(edge, 0, 1), 0.0)
    alpha = alpha * alpha * (3 - 2 * alpha)
    return col, alpha


def latitude_base(col: np.ndarray, alpha: np.ndarray) -> np.ndarray:
    """Sky-to-ground gradient: the photo's mean colour per latitude, held beyond its top and bottom."""
    w = alpha.sum(1)
    mean = (col * alpha[..., None]).sum(1) / np.maximum(w, 1e-6)[:, None]
    rows = np.nonzero(w > 0.05 * w.max())[0]
    prof = np.empty_like(mean)
    for r in range(len(mean)):
        prof[r] = mean[rows[np.argmin(np.abs(rows - r))]]
    prof = np.asarray(Image.fromarray((np.clip(prof[:, None, :], 0, 1) * 255).astype(np.uint8))
                      .filter(ImageFilter.GaussianBlur(40)), np.float32)[:, 0, :] / 255.0
    return np.repeat(prof[:, None, :], col.shape[1], axis=1)


def pull_push(col: np.ndarray, alpha: np.ndarray) -> np.ndarray:
    """Fill where alpha is low from coarser, alpha-weighted averages over a latitude gradient."""
    base = latitude_base(col, alpha)
    levels = [(col * alpha[..., None], alpha)]
    while min(levels[-1][1].shape) > 2:
        c, a = levels[-1]
        h, w = a.shape
        c = c[: h // 2 * 2, : w // 2 * 2].reshape(h // 2, 2, w // 2, 2, 3).sum((1, 3))
        a = a[: h // 2 * 2, : w // 2 * 2].reshape(h // 2, 2, w // 2, 2).sum((1, 3))
        levels.append((c, a))
    def resized(x: np.ndarray, shape: tuple[int, int]) -> np.ndarray:
        img = Image.fromarray((np.clip(x, 0, 1) * 255).astype(np.uint8))
        return np.asarray(img.resize((shape[1], shape[0]), Image.BILINEAR), np.float32) / 255.0

    filled = resized(base, levels[-1][1].shape)
    for c, a in reversed(levels):
        up = resized(filled, a.shape)
        # Coarse levels lean on the gradient, so far from the photo it is sky above and ground below.
        if a.shape[0] < 64:
            up = 0.4 * up + 0.6 * resized(base, a.shape)
        own = c / np.maximum(a, 1e-6)[..., None]
        k = np.clip(a, 0, 1)[..., None]
        filled = own * k + up * (1 - k)
    return filled


def sphere(radius: float) -> tuple[np.ndarray, np.ndarray, np.ndarray]:
    """Inward-facing UV sphere matching `directions` (u = longitude, v = latitude down)."""
    pos, uv = [], []
    for j in range(SEGMENTS_LAT + 1):
        v = j / SEGMENTS_LAT
        lat = math.pi / 2 - v * math.pi
        for i in range(SEGMENTS_LON + 1):
            u = i / SEGMENTS_LON
            lon = u * 2 * math.pi - math.pi
            pos.append((radius * math.cos(lat) * math.sin(lon), radius * math.sin(lat), -radius * math.cos(lat) * math.cos(lon)))
            uv.append((u, v))
    idx = []
    row = SEGMENTS_LON + 1
    for j in range(SEGMENTS_LAT):
        for i in range(SEGMENTS_LON):
            a, b, c, d = j * row + i, j * row + i + 1, (j + 1) * row + i, (j + 1) * row + i + 1
            idx += [a, b, c, b, d, c]  # wound to face the centre
    return np.array(pos, np.float32), np.array(uv, np.float32), np.array(idx, np.uint32)


def write_glb(path: Path, radius: float, jpeg: bytes) -> None:
    p, uv, i = sphere(radius)
    n = -p / np.linalg.norm(p, axis=1, keepdims=True)
    blobs = [p.tobytes(), n.astype(np.float32).tobytes(), uv.tobytes(), i.tobytes(), jpeg]
    offsets, buf = [], b""
    for b in blobs:
        offsets.append(len(buf))
        buf += b + b"\0" * (-len(b) % 4)
    gltf = {
        "asset": {"version": "2.0", "generator": "olymp dome.py"},
        "extensionsUsed": ["KHR_materials_unlit"],
        "scene": 0, "scenes": [{"nodes": [0]}], "nodes": [{"mesh": 0, "name": "dome"}],
        "meshes": [{"primitives": [{"attributes": {"POSITION": 0, "NORMAL": 1, "TEXCOORD_0": 2}, "indices": 3, "material": 0}]}],
        # Unlit panorama, drawn from inside (double-sided, so winding can't cull it).
        "materials": [{"name": "dome", "doubleSided": True, "extensions": {"KHR_materials_unlit": {}},
                       "pbrMetallicRoughness": {"baseColorTexture": {"index": 0}, "metallicFactor": 0, "roughnessFactor": 1}}],
        "textures": [{"source": 0, "sampler": 0}],
        "samplers": [{"magFilter": 9729, "minFilter": 9987, "wrapS": 10497, "wrapT": 33071}],
        "images": [{"bufferView": 4, "mimeType": "image/jpeg"}],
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
            {"bufferView": 1, "componentType": 5126, "count": len(p), "type": "VEC3"},
            {"bufferView": 2, "componentType": 5126, "count": len(uv), "type": "VEC2"},
            {"bufferView": 3, "componentType": 5125, "count": len(i), "type": "SCALAR"},
        ],
    }
    js = json.dumps(gltf, separators=(",", ":")).encode()
    js += b" " * (-len(js) % 4)
    glb = struct.pack("<III", 0x46546C67, 2, 12 + 8 + len(js) + 8 + len(buf))
    glb += struct.pack("<II", len(js), 0x4E4F534A) + js + struct.pack("<II", len(buf), 0x004E4942) + buf
    path.write_bytes(glb)


def build(hike: str) -> dict:
    side_path = SIDECAR_DIR / f"{hike}-finish.json"
    side = json.loads(side_path.read_text())
    photo = Image.open(PHOTO_DIR / f"{hike}.jpg")
    col, alpha = project_photo(photo, side["camera"])
    pano = pull_push(col, alpha)
    # Soften what was invented, keep the photo sharp.
    soft = np.asarray(Image.fromarray((np.clip(pano, 0, 1) * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(6)), np.float32) / 255
    pano = pano * alpha[..., None] + soft * (1 - alpha[..., None])
    img = Image.fromarray((match_splat(pano) * 255).astype(np.uint8))
    jbuf = io.BytesIO()
    img.save(jbuf, "JPEG", quality=JPEG_QUALITY, optimize=True)
    img.resize((1024, 512)).save(ROOT / f"assets-src/previews/splats/{hike}-dome.jpg", quality=85)
    scale = side["transform"]["scale"]  # asset units per metre
    out = MODEL_DIR / f"{hike}-dome.glb"
    farthest = side["transform"].get("depthRemap", {}).get("farthestAfterM", 0.0)
    radius = max(RADIUS_M, 1.5 * farthest)
    write_glb(out, radius * scale, jbuf.getvalue())
    side["dome"] = {"asset": f"models/{out.name}", "radiusM": round(radius, 1)}
    side_path.write_text(json.dumps(side, indent=2, ensure_ascii=False) + "\n")
    return {"hike": hike, "kb": round(out.stat().st_size / 1024)}


def main() -> None:
    hikes = sys.argv[1:] or sorted(p.name.removesuffix("-finish.json") for p in SIDECAR_DIR.glob("*-finish.json"))
    for hike in hikes:
        print(build(hike))


if __name__ == "__main__":
    main()
