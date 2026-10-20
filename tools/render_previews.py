"""Reads the built .glb files back and renders verification previews with a small software rasterizer.

Run:  uv run --project tools python tools/render_previews.py [hike-or-style-id ...]

Each PNG shows a 3/4 view (camera above the front-right, +x/+z side) and a top-down view
rotated so geographic north points up (from manifest frame.northXZ). It also prints geometry checks:
closed (watertight) surface after welding, outward-facing winding, and bounding box.
"""

from __future__ import annotations

import io
import json
import math
import struct
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
MODELS = ROOT / "assets-src" / "models"
PREVIEWS = ROOT / "assets-src" / "previews"

COMPONENTS = {"SCALAR": 1, "VEC2": 2, "VEC3": 3}
DTYPES = {5126: np.float32, 5125: np.uint32, 5123: np.uint16}


def read_glb(path: Path) -> list[dict]:
    data = path.read_bytes()
    magic, version, _ = struct.unpack_from("<III", data, 0)
    assert magic == 0x46546C67 and version == 2
    jlen, _ = struct.unpack_from("<II", data, 12)
    gltf = json.loads(data[20:20 + jlen])
    blen, _ = struct.unpack_from("<II", data, 20 + jlen)
    binary = data[28 + jlen:28 + jlen + blen]

    def view_bytes(i: int) -> bytes:
        v = gltf["bufferViews"][i]
        return binary[v.get("byteOffset", 0):v.get("byteOffset", 0) + v["byteLength"]]

    def accessor(i: int) -> np.ndarray:
        a = gltf["accessors"][i]
        arr = np.frombuffer(view_bytes(a["bufferView"]), dtype=DTYPES[a["componentType"]])
        return arr[: a["count"] * COMPONENTS[a["type"]]].reshape(a["count"], -1)

    textures = []
    for t in gltf.get("textures", []):
        img = gltf["images"][t["source"]]
        textures.append(np.asarray(Image.open(io.BytesIO(view_bytes(img["bufferView"]))).convert("RGB"),
                                   dtype=np.float32) / 255)
    prims = []
    for p in gltf["meshes"][0]["primitives"]:
        mat = gltf["materials"][p["material"]]["pbrMetallicRoughness"]
        prim = {
            "pos": accessor(p["attributes"]["POSITION"]).astype(np.float64),
            "nrm": accessor(p["attributes"]["NORMAL"]).astype(np.float64),
            "tri": accessor(p["indices"]).reshape(-1, 3).astype(np.int64),
        }
        if "TEXCOORD_0" in p["attributes"]:
            prim["uv"] = accessor(p["attributes"]["TEXCOORD_0"]).astype(np.float64)
            prim["tex"] = textures[mat["baseColorTexture"]["index"]]
        else:
            lin = np.array(mat["baseColorFactor"][:3])
            prim["color"] = np.where(lin <= 0.0031308, lin * 12.92, 1.055 * lin ** (1 / 2.4) - 0.055)
        prims.append(prim)
    return prims


def geometry_checks(prims: list[dict]) -> dict:
    pos = np.vstack([p["pos"] for p in prims])
    offsets = np.cumsum([0] + [len(p["pos"]) for p in prims])[:-1]
    tris = np.vstack([p["tri"] + o for p, o in zip(prims, offsets)])
    _, weld = np.unique(np.round(pos, 7), axis=0, return_inverse=True)
    t = weld.ravel()[tris]
    edges = np.sort(np.concatenate([t[:, [0, 1]], t[:, [1, 2]], t[:, [2, 0]]]), axis=1)
    _, counts = np.unique(edges, axis=0, return_counts=True)
    a, b, c = pos[tris[:, 0]], pos[tris[:, 1]], pos[tris[:, 2]]
    face_n = np.cross(b - a, c - a)
    vert_n = np.vstack([p["nrm"] for p in prims])[tris].mean(1)
    # Signed volume > 0 means the closed surface's winding faces outward.
    volume = np.einsum("ij,ij->i", a, np.cross(b, c)).sum() / 6
    return {
        "open_edges": int((counts == 1).sum()),
        "nonmanifold_edges": int((counts > 2).sum()),
        "faces_against_normals": int((np.einsum("ij,ij->i", face_n, vert_n) < 0).sum()),
        "signed_volume_m3": float(volume),
        "bbox_min": pos.min(0).round(4).tolist(),
        "bbox_max": pos.max(0).round(4).tolist(),
    }


def look_at(eye: np.ndarray, target: np.ndarray, up=np.array([0.0, 1.0, 0.0])) -> np.ndarray:
    f = target - eye
    f /= np.linalg.norm(f)
    r = np.cross(f, up)
    r /= np.linalg.norm(r)
    u = np.cross(r, f)
    m = np.eye(4)
    m[0, :3], m[1, :3], m[2, :3] = r, u, -f
    m[:3, 3] = -m[:3, :3] @ eye
    return m


def render(prims: list[dict], view: np.ndarray, size: tuple[int, int], fov_deg: float | None,
           ortho_half: float | None = None, light=np.array([-0.4, 0.8, 0.45])) -> Image.Image:
    W, H = size
    color = np.ones((H, W, 3), np.float32) * np.array([0.93, 0.94, 0.95], np.float32)
    zbuf = np.full((H, W), np.inf)
    light = light / np.linalg.norm(light)
    for p in prims:
        cam = (view[:3, :3] @ p["pos"].T).T + view[:3, 3]
        depth = -cam[:, 2]
        if ortho_half is None:
            f = 1 / math.tan(math.radians(fov_deg) / 2)
            sx = (cam[:, 0] / depth * f) * (H / 2) + W / 2
            sy = -(cam[:, 1] / depth * f) * (H / 2) + H / 2
        else:
            sx = cam[:, 0] / ortho_half * (H / 2) + W / 2
            sy = -cam[:, 1] / ortho_half * (H / 2) + H / 2
        nrm = p["nrm"] / np.linalg.norm(p["nrm"], axis=1, keepdims=True)
        shade = 0.35 + 0.75 * np.clip(nrm @ light, 0, 1)
        textured = "tex" in p
        for i0, i1, i2 in p["tri"]:
            x = sx[[i0, i1, i2]]
            y = sy[[i0, i1, i2]]
            xmin, xmax = max(int(x.min()), 0), min(int(x.max()) + 1, W - 1)
            ymin, ymax = max(int(y.min()), 0), min(int(y.max()) + 1, H - 1)
            if xmin > xmax or ymin > ymax:
                continue
            den = (y[1] - y[2]) * (x[0] - x[2]) + (x[2] - x[1]) * (y[0] - y[2])
            if abs(den) < 1e-12:
                continue
            # Back-face culling in screen space (glTF front faces are CCW).
            if den > 0:
                continue
            px, py = np.meshgrid(np.arange(xmin, xmax + 1) + 0.5, np.arange(ymin, ymax + 1) + 0.5)
            w0 = ((y[1] - y[2]) * (px - x[2]) + (x[2] - x[1]) * (py - y[2])) / den
            w1 = ((y[2] - y[0]) * (px - x[2]) + (x[0] - x[2]) * (py - y[2])) / den
            w2 = 1 - w0 - w1
            inside = (w0 >= -1e-6) & (w1 >= -1e-6) & (w2 >= -1e-6)
            if not inside.any():
                continue
            d = depth[[i0, i1, i2]]
            if ortho_half is None:  # perspective-correct weights
                q = np.stack([w0 / d[0], w1 / d[1], w2 / d[2]])
                z = 1 / q.sum(0)
                q *= z
            else:
                q = np.stack([w0, w1, w2])
                z = q[0] * d[0] + q[1] * d[1] + q[2] * d[2]
            sub = zbuf[ymin:ymax + 1, xmin:xmax + 1]
            hit = inside & (z < sub)
            if not hit.any():
                continue
            s = q[0] * shade[i0] + q[1] * shade[i1] + q[2] * shade[i2]
            if textured:
                uv = p["uv"][[i0, i1, i2]]
                u = q[0] * uv[0, 0] + q[1] * uv[1, 0] + q[2] * uv[2, 0]
                v = q[0] * uv[0, 1] + q[1] * uv[1, 1] + q[2] * uv[2, 1]
                th, tw = p["tex"].shape[:2]
                c = p["tex"][np.clip((v * th).astype(int), 0, th - 1), np.clip((u * tw).astype(int), 0, tw - 1)]
            else:
                c = np.broadcast_to(p["color"], s.shape + (3,))
            sub[hit] = z[hit]
            color[ymin:ymax + 1, xmin:xmax + 1][hit] = np.clip(c[hit] * s[hit, None], 0, 1)
    return Image.fromarray((color * 255).astype(np.uint8))


def preview(path: Path, north_xz: list[float]) -> dict:
    prims = read_glb(path)
    checks = geometry_checks(prims)
    lo, hi = np.array(checks["bbox_min"]), np.array(checks["bbox_max"])
    center = (lo + hi) / 2
    radius = np.linalg.norm(hi - lo) / 2
    ss = 2
    size = (900 * ss, 700 * ss)

    # 3/4 view: from the front-right (+x, +z) and above.
    az, el = math.radians(35), math.radians(32)
    eye = center + radius * 3.4 * np.array([math.sin(az) * math.cos(el), math.sin(el), math.cos(az) * math.cos(el)])
    three_quarter = render(prims, look_at(eye, center), size, fov_deg=30).resize((900, 700), Image.LANCZOS)

    # Top-down with north up: camera "up" vector = model north.
    north = np.array([north_xz[0], 0.0, north_xz[1]])
    top_eye = center + np.array([0.0, 2.0, 0.0])
    view = look_at(top_eye, center, up=north)
    half = max(hi[0] - lo[0], hi[2] - lo[2]) * 0.58
    top = render(prims, view, (700 * ss, 700 * ss), None, ortho_half=half).resize((700, 700), Image.LANCZOS)
    d = ImageDraw.Draw(top)
    d.polygon([(660, 20), (648, 52), (672, 52)], fill=(200, 30, 30))
    d.text((655, 56), "N", fill=(20, 20, 20))

    sheet = Image.new("RGB", (1600, 730), (255, 255, 255))
    sheet.paste(three_quarter, (0, 15))
    sheet.paste(top, (900, 15))
    ImageDraw.Draw(sheet).text((10, 2), f"{path.name}   left: 3/4 view from +x/+z   right: top-down, north up", fill=(0, 0, 0))
    out = PREVIEWS / (path.stem + ".png")
    sheet.save(out)
    return checks


def main() -> None:
    import sys
    only = set(sys.argv[1:])  # optional: limit to these hike ids or style ids
    PREVIEWS.mkdir(parents=True, exist_ok=True)
    manifest = json.loads((MODELS / "manifest.json").read_text())
    for entry in manifest:
        for style in entry["styles"]:
            if only and entry["id"] not in only and style["id"] not in only:
                continue
            for key in ("landscapeFile", "puckFile"):
                checks = preview(MODELS / style[key], entry["frame"]["northXZ"])
                print(style[key], checks, flush=True)


if __name__ == "__main__":
    main()
