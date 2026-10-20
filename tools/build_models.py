"""Convert Olymp's bundled Swiss hike terrain into glTF 2.0 binary (.glb) models.

Run:  uv run --project tools python tools/build_models.py [--olymp-frame]

Olymp conventions (read from the Olymp Swift/Metal sources):
  * Grid: elevationMeters is row-major; column -> local x, row -> local z
    (TerrainMeshFactory.terrainPosition, HeightMapTerrainKernels.metal olympUpdateHeightMapMesh).
    position = ((col/(C-1) - 0.5) * width, h, (row/(R-1) - 0.5) * depth), uv = (col/(C-1), row/(R-1)).
  * Route points and milestone coordinates are normalized (x, z) in 0..1 on the same frame
    (TerrainLayout.position(for:tile:), TerrainTile.interpolatedElevation).
  * Texture row 0 is local z = 0 (TerrainRouteTexture: "terrain UV row zero is the image's top row";
    swissimage json: "Top-left pixel maps to local (x=0,z=0)").
  * Georeference: LV95 = origin + xAxis * lx + zAxis * lz with zAxis = xAxis rotated +90 deg in the
    (east, north) plane (generate_hiking_data.py terrain_frame, TerrainGeoreference.isValid).
    In a right-handed Y-up space (RealityKit and glTF) that frame is a mirror image of the real world.
    By default this pipeline therefore negates local z (model z = -local z) so the model is
    geographically correct; --olymp-frame reproduces Olymp's frame exactly.
"""

from __future__ import annotations

import argparse
import io
import json
import math
import struct
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw
from scipy.ndimage import map_coordinates
from scipy.spatial import Delaunay

SOURCE = Path("/Users/rob/Developer/olymp/Olymp/Data")
ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "assets-src" / "models"

HIKES = {
    "matterhorn-hoernliweg": ("Matterhorn", "马特洪峰", 4478),
    "eiger-trail": ("Eiger", "艾格峰", 3967),
    "pilatus-tomlishorn": ("Pilatus", "皮拉图斯山", 2128),
    "rigi-kulm-kaltbad": ("Rigi", "瑞吉山", 1798),
    "saentis-tierwis": ("Säntis", "森蒂斯山", 2502),
}

LANDSCAPE_SIZE = 0.50      # m, larger horizontal side
LANDSCAPE_BASE = 0.015     # m, flat bottom below the lowest terrain point
LANDSCAPE_GRID = 129
LANDSCAPE_TEX = 2048
PUCK_DIAMETER = 0.16       # m
PUCK_EXAGGERATION = 1.5
PUCK_BASE = 0.008          # m, flat bottom below the lowest terrain point inside the disc
PUCK_GRID = 97
PUCK_RIM_SEGMENTS = 256
PUCK_TEX = 1024

TRAIL_BLUE = (47, 123, 255, 255)
WHITE = (255, 255, 255, 255)
DARK = (28, 28, 30, 255)
START_GREEN = (52, 199, 89, 255)
FINISH_RED = (255, 59, 48, 255)
SIDE_COLOR_LINEAR = [0.030, 0.032, 0.036, 1.0]  # ~#303235 sRGB, dark neutral


# ---------------------------------------------------------------- data

def load_hike(hike_id: str) -> dict:
    data = json.loads((SOURCE / f"{hike_id}.json").read_text())
    assert data["schemaVersion"] == 3
    tile, route = data["tile"], data["route"]
    rows, cols = tile["rows"], tile["columns"]
    elev = np.asarray(tile["elevationMeters"], dtype=np.float64).reshape(rows, cols)
    imagery_meta = json.loads((SOURCE / f"{hike_id}-swissimage.json").read_text())
    assert "Top-left pixel maps to local (x=0,z=0)" in imagery_meta["rasterConvention"]
    assert np.allclose(imagery_meta["xAxis"], tile["georeference"]["xAxis"])
    photo = Image.open(SOURCE / f"{hike_id}-swissimage.jpg").convert("RGB")
    return {
        "id": hike_id,
        "elev": elev,
        "width": float(tile["horizontalMeters"][0]),
        "depth": float(tile["horizontalMeters"][1]),
        "north": tile["localNorth"],
        "route": route,
        "photo": photo,
        "attribution": data["source"]["attribution"],
    }


def sample_elevation(elev: np.ndarray, u: np.ndarray, v: np.ndarray) -> np.ndarray:
    """Bilinear elevation at normalized (u=x, v=z) tile coordinates."""
    rows, cols = elev.shape
    coords = np.vstack([np.clip(v, 0, 1) * (rows - 1), np.clip(u, 0, 1) * (cols - 1)])
    return map_coordinates(elev, coords, order=1, mode="nearest")


# ---------------------------------------------------------------- texture

def draw_overlay(base: Image.Image, route: dict, crop: tuple[float, float, float, float],
                 outline: float, line: float, marker: float, all_markers: bool) -> Image.Image:
    """Draws the trail and milestone markers on `base`, whose pixels cover tile region `crop`."""
    size = base.width
    ss = 3  # supersampling for smooth edges
    overlay = Image.new("RGBA", (size * ss, size * ss), (0, 0, 0, 0))
    draw = ImageDraw.Draw(overlay)
    u0, v0, u1, v1 = crop

    def px(p: dict) -> tuple[float, float]:
        return ((p["x"] - u0) / (u1 - u0) * size * ss, (p["z"] - v0) / (v1 - v0) * size * ss)

    path = [px(p) for p in route["points"]]

    def stroke(width: float, color: tuple) -> None:
        w = max(1, round(width * ss))
        draw.line(path, fill=color, width=w, joint="curve")
        r = w / 2  # round caps
        for x, y in (path[0], path[-1]):
            draw.ellipse([x - r, y - r, x + r, y + r], fill=color)

    # Whole outline first, then the whole blue line, so overlapping legs stay blue (as in Olymp).
    stroke(outline, WHITE)
    stroke(line, TRAIL_BLUE)

    for m in route["milestones"]:
        kind = m["kind"]
        if not all_markers and kind not in ("start", "finish"):
            continue
        x, y = px(m["coordinate"])
        if kind in ("start", "finish"):
            r, ring, fill, edge = marker, marker * 0.28, (START_GREEN if kind == "start" else FINISH_RED), WHITE
        else:
            r, ring, fill, edge = marker * 0.62, marker * 0.22, WHITE, DARK
        R = r * ss
        draw.ellipse([x - R, y - R, x + R, y + R], fill=edge)
        R = (r - ring) * ss
        draw.ellipse([x - R, y - R, x + R, y + R], fill=fill)

    overlay = overlay.resize((size, size), Image.LANCZOS)
    out = base.convert("RGBA")
    out.alpha_composite(overlay)
    return out.convert("RGB")


def jpeg_bytes(img: Image.Image, quality: int) -> bytes:
    buf = io.BytesIO()
    img.save(buf, format="JPEG", quality=quality, optimize=True, progressive=False, subsampling="4:2:0")
    return buf.getvalue()


# ---------------------------------------------------------------- geometry helpers

def orient(positions: np.ndarray, tris: np.ndarray, desired: np.ndarray) -> np.ndarray:
    """Flips triangles whose winding disagrees with the desired outward direction(s)."""
    a, b, c = positions[tris[:, 0]], positions[tris[:, 1]], positions[tris[:, 2]]
    n = np.cross(b - a, c - a)
    flip = np.einsum("ij,ij->i", n, np.broadcast_to(desired, n.shape)) < 0
    tris = tris.copy()
    tris[flip] = tris[flip][:, [0, 2, 1]]
    return tris


def grid_triangles(rows: int, cols: int) -> np.ndarray:
    r, c = np.meshgrid(np.arange(rows - 1), np.arange(cols - 1), indexing="ij")
    tl = (r * cols + c).ravel()
    tr, bl = tl + 1, tl + cols
    br = bl + 1
    return np.concatenate([np.stack([tl, bl, tr], 1), np.stack([tr, bl, br], 1)])


def area_weighted_normals(positions: np.ndarray, tris: np.ndarray) -> np.ndarray:
    a, b, c = positions[tris[:, 0]], positions[tris[:, 1]], positions[tris[:, 2]]
    fn = np.cross(b - a, c - a)
    n = np.zeros_like(positions)
    for k in range(3):
        np.add.at(n, tris[:, k], fn)
    return n / np.linalg.norm(n, axis=1, keepdims=True)


def wall_strip(top: np.ndarray, outward: np.ndarray) -> dict:
    """Vertical quad strip from a polyline of top points down to y = 0."""
    bottom = top.copy()
    bottom[:, 1] = 0.0
    n = len(top)
    pos = np.empty((2 * n, 3))
    pos[0::2], pos[1::2] = top, bottom
    i = np.arange(n - 1) * 2
    tris = np.concatenate([np.stack([i, i + 1, i + 2], 1), np.stack([i + 2, i + 1, i + 3], 1)])
    normals = np.broadcast_to(outward, pos.shape).copy() if outward.ndim == 1 else np.repeat(outward, 2, 0)
    tris = orient(pos, tris, outward if outward.ndim == 1 else normals[tris[:, 0]])
    return {"POSITION": pos, "NORMAL": normals, "indices": tris}


def bottom_fan(loop: np.ndarray) -> dict:
    """Downward-facing fan from the origin over a closed convex loop of points at y = 0."""
    pos = np.vstack([[0.0, 0.0, 0.0], loop])
    k = np.arange(1, len(pos))
    tris = np.stack([np.zeros_like(k), k, np.where(k + 1 < len(pos), k + 1, 1)], 1)
    down = np.array([0.0, -1.0, 0.0])
    return {"POSITION": pos, "NORMAL": np.tile(down, (len(pos), 1)), "indices": orient(pos, tris, down)}


def merge(parts: list[dict]) -> dict:
    out = {"POSITION": [], "NORMAL": [], "indices": []}
    offset = 0
    for p in parts:
        out["POSITION"].append(p["POSITION"])
        out["NORMAL"].append(p["NORMAL"])
        out["indices"].append(p["indices"] + offset)
        offset += len(p["POSITION"])
    return {k: np.concatenate(v) for k, v in out.items()}


# ---------------------------------------------------------------- models

def build_landscape(h: dict, zsign: float) -> tuple[dict, dict, bytes, dict]:
    elev = h["elev"]
    rows, cols = elev.shape
    step = max(1, (cols - 1) // (LANDSCAPE_GRID - 1))
    assert (rows - 1) % step == 0 and (cols - 1) % step == 0
    H = elev[::step, ::step]
    r, c = H.shape
    scale = LANDSCAPE_SIZE / max(h["width"], h["depth"])
    min_elev = float(elev.min())

    u = np.linspace(0, 1, c)
    v = np.linspace(0, 1, r)
    xs = (u - 0.5) * h["width"] * scale
    zs = zsign * (v - 0.5) * h["depth"] * scale
    Y = (H - min_elev) * scale + LANDSCAPE_BASE
    X, Z = np.meshgrid(xs, zs)
    U, V = np.meshgrid(u, v)

    dYdz, dYdx = np.gradient(Y, zs, xs)  # central differences in model space
    N = np.stack([-dYdx, np.ones_like(Y), -dYdz], -1)
    N /= np.linalg.norm(N, axis=-1, keepdims=True)

    pos = np.stack([X, Y, Z], -1).reshape(-1, 3)
    terrain = {
        "POSITION": pos,
        "NORMAL": N.reshape(-1, 3),
        "TEXCOORD_0": np.stack([U, V], -1).reshape(-1, 2),
        "indices": orient(pos, grid_triangles(r, c), np.array([0.0, 1.0, 0.0])),
    }

    grid = pos.reshape(r, c, 3)
    edges = [
        (grid[0, :], np.array([0, 0, -zsign])),   # row 0  (local z = 0)
        (grid[-1, :], np.array([0, 0, zsign])),   # last row
        (grid[:, 0], np.array([-1.0, 0, 0])),     # column 0 (local x = 0)
        (grid[:, -1], np.array([1.0, 0, 0])),
    ]
    walls = [wall_strip(top, n.astype(float)) for top, n in edges]
    # Bottom: fan over the full perimeter so its edges match the wall bottoms (no T-junctions).
    loop = np.vstack([grid[0, :], grid[1:, -1], grid[-1, -2::-1], grid[-2:0:-1, 0]]) * np.array([1, 0, 1])
    skirt = merge(walls + [bottom_fan(loop)])

    base = h["photo"].resize((LANDSCAPE_TEX, LANDSCAPE_TEX), Image.LANCZOS)
    tex = draw_overlay(base, h["route"], (0, 0, 1, 1), outline=13, line=8, marker=15, all_markers=True)
    info = {"scale": scale, "minElevation": min_elev, "baseOffset": LANDSCAPE_BASE, "grid": [r, c]}
    return terrain, skirt, jpeg_bytes(tex, 86), info


def build_puck(h: dict, zsign: float) -> tuple[dict, dict, bytes, dict]:
    elev = h["elev"]
    W, D = h["width"], h["depth"]
    side = min(W, D)                     # disc inscribed in the tile, centred on the tile centre
    R = side / 2
    scale = PUCK_DIAMETER / side
    vscale = scale * PUCK_EXAGGERATION

    # Interior grid points (kept clear of the rim) plus exact rim points on the circle.
    g = np.linspace(-R, R, PUCK_GRID)
    cell = g[1] - g[0]
    gx, gz = np.meshgrid(g, g)
    keep = np.hypot(gx, gz) < R - 0.6 * cell
    theta = np.linspace(0, 2 * np.pi, PUCK_RIM_SEGMENTS, endpoint=False)
    lx = np.concatenate([gx[keep], R * np.cos(theta)])  # local metres from the tile centre
    lz = np.concatenate([gz[keep], R * np.sin(theta)])
    n_inner = int(keep.sum())

    u = lx / W + 0.5
    v = lz / D + 0.5
    E = sample_elevation(elev, u, v)
    min_elev = float(E.min())
    Y = (E - min_elev) * vscale + PUCK_BASE
    pos = np.stack([lx * scale, Y, zsign * lz * scale], 1)

    tris = Delaunay(np.stack([lx, lz], 1)).simplices.astype(np.int64)
    tris = orient(pos, tris, np.array([0.0, 1.0, 0.0]))
    normals = area_weighted_normals(pos, tris)

    # Texture covers the disc's bounding square of the tile.
    u0, u1 = 0.5 - R / W, 0.5 + R / W
    v0, v1 = 0.5 - R / D, 0.5 + R / D
    uv = np.stack([(u - u0) / (u1 - u0), (v - v0) / (v1 - v0)], 1)
    terrain = {"POSITION": pos, "NORMAL": normals, "TEXCOORD_0": uv, "indices": tris}

    rim = pos[n_inner:]
    rim_loop = np.vstack([rim, rim[:1]])
    radial = rim_loop * np.array([1, 0, 1])
    radial /= np.linalg.norm(radial, axis=1, keepdims=True)
    wall = wall_strip(rim_loop, radial)
    skirt = merge([wall, bottom_fan(rim * np.array([1, 0, 1]))])

    pw, ph = h["photo"].size
    box = (round(u0 * pw), round(v0 * ph), round(u1 * pw), round(v1 * ph))
    base = h["photo"].crop(box).resize((PUCK_TEX, PUCK_TEX), Image.LANCZOS)
    tex = draw_overlay(base, h["route"], (u0, v0, u1, v1), outline=9, line=5.5, marker=11, all_markers=False)
    # Pixels well outside the disc are never sampled; flatten them so the JPEG stays small.
    yy, xx = np.mgrid[0:PUCK_TEX, 0:PUCK_TEX]
    c = (PUCK_TEX - 1) / 2
    outside = np.hypot(xx - c, yy - c) > PUCK_TEX / 2 * 1.03
    arr = np.asarray(tex).copy()
    arr[outside] = (48, 50, 53)
    info = {"scale": scale, "verticalScale": vscale, "minElevation": min_elev, "baseOffset": PUCK_BASE,
            "vertices": len(pos)}
    return terrain, skirt, jpeg_bytes(Image.fromarray(arr), 85), info


# ---------------------------------------------------------------- glTF writer

def write_glb(path: Path, name: str, terrain: dict, skirt: dict, jpeg: bytes) -> tuple[list[float], list[float]]:
    bin_chunk = bytearray()
    buffer_views, accessors = [], []

    def add_view(data: bytes, target: int | None) -> int:
        while len(bin_chunk) % 4:
            bin_chunk.append(0)
        view = {"buffer": 0, "byteOffset": len(bin_chunk), "byteLength": len(data)}
        if target:
            view["target"] = target
        bin_chunk.extend(data)
        buffer_views.append(view)
        return len(buffer_views) - 1

    def add_accessor(arr: np.ndarray, kind: str, minmax: bool = False) -> int:
        if kind == "SCALAR":
            ctype = 5123 if arr.max() < 65535 else 5125
            data = arr.astype(np.uint16 if ctype == 5123 else np.uint32).ravel()
            acc = {"componentType": ctype, "count": int(data.size), "type": "SCALAR"}
            acc["bufferView"] = add_view(data.tobytes(), 34963)
        else:
            data = np.ascontiguousarray(arr, dtype=np.float32)
            acc = {"componentType": 5126, "count": int(len(data)), "type": kind}
            acc["bufferView"] = add_view(data.tobytes(), 34962)
            if minmax:
                acc["min"] = data.min(0).tolist()
                acc["max"] = data.max(0).tolist()
        accessors.append(acc)
        return len(accessors) - 1

    def primitive(p: dict, material: int) -> dict:
        attrs = {"POSITION": add_accessor(p["POSITION"], "VEC3", True),
                 "NORMAL": add_accessor(p["NORMAL"], "VEC3")}
        if "TEXCOORD_0" in p:
            attrs["TEXCOORD_0"] = add_accessor(p["TEXCOORD_0"], "VEC2")
        return {"attributes": attrs, "indices": add_accessor(p["indices"], "SCALAR"), "material": material, "mode": 4}

    prims = [primitive(terrain, 0), primitive(skirt, 1)]
    image_view = add_view(jpeg, None)
    while len(bin_chunk) % 4:
        bin_chunk.append(0)

    gltf = {
        "asset": {"version": "2.0", "generator": "olymp-pico tools/build_models.py",
                  "copyright": "Terrain and imagery © swisstopo"},
        "scene": 0,
        "scenes": [{"name": name, "nodes": [0]}],
        "nodes": [{"name": name, "mesh": 0}],
        "meshes": [{"name": name, "primitives": prims}],
        "materials": [
            {"name": "terrain", "pbrMetallicRoughness": {
                "baseColorTexture": {"index": 0}, "metallicFactor": 0.0, "roughnessFactor": 0.9}},
            {"name": "side", "pbrMetallicRoughness": {
                "baseColorFactor": SIDE_COLOR_LINEAR, "metallicFactor": 0.0, "roughnessFactor": 0.9}},
        ],
        "textures": [{"sampler": 0, "source": 0}],
        "samplers": [{"magFilter": 9729, "minFilter": 9987, "wrapS": 33071, "wrapT": 33071}],
        "images": [{"bufferView": image_view, "mimeType": "image/jpeg", "name": f"{name}-color"}],
        "accessors": accessors,
        "bufferViews": buffer_views,
        "buffers": [{"byteLength": len(bin_chunk)}],
    }
    js = json.dumps(gltf, separators=(",", ":"), ensure_ascii=False).encode("utf-8")
    js += b" " * (-len(js) % 4)
    total = 12 + 8 + len(js) + 8 + len(bin_chunk)
    with open(path, "wb") as f:
        f.write(struct.pack("<III", 0x46546C67, 2, total))
        f.write(struct.pack("<II", len(js), 0x4E4F534A) + js)
        f.write(struct.pack("<II", len(bin_chunk), 0x004E4942) + bytes(bin_chunk))

    allpos = np.vstack([terrain["POSITION"], skirt["POSITION"]])
    return allpos.min(0).tolist(), allpos.max(0).tolist()


# ---------------------------------------------------------------- main

def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--olymp-frame", action="store_true",
                        help="keep Olymp's local frame (model z = local z); mirrors real-world geography")
    args = parser.parse_args()
    zsign = 1.0 if args.olymp_frame else -1.0
    OUT.mkdir(parents=True, exist_ok=True)

    manifest = []
    for hike_id, (mountain, mountain_zh, summit) in HIKES.items():
        h = load_hike(hike_id)
        route = h["route"]
        land_file, puck_file = f"{hike_id}-landscape.glb", f"{hike_id}-puck.glb"

        terrain, skirt, jpeg, land = build_landscape(h, zsign)
        lmin, lmax = write_glb(OUT / land_file, f"{hike_id}-landscape", terrain, skirt, jpeg)
        terrain, skirt, jpeg, puck = build_puck(h, zsign)
        pmin, pmax = write_glb(OUT / puck_file, f"{hike_id}-puck", terrain, skirt, jpeg)

        north = np.array([h["north"][0], zsign * h["north"][1]])
        manifest.append({
            "id": hike_id,
            "mountain": mountain,
            "mountainZh": mountain_zh,
            "hikeName": route["name"],
            "region": route["region"],
            "summitMeters": summit,
            "distanceKm": route["distanceKilometers"],
            "ascentM": route["ascentMeters"],
            "descentM": route["descentMeters"],
            "attribution": h["attribution"],
            "landscapeFile": land_file,
            "puckFile": puck_file,
            "landscapeSizeMeters": [round(b - a, 5) for a, b in zip(lmin, lmax)],
            "puckSizeMeters": [round(b - a, 5) for a, b in zip(pmin, pmax)],
            # Placement helpers for runtime overlays. Route point (x, z) in 0..1 maps to the
            # landscape at ((x-0.5)*tileMeters[0]*scale, (elev-minElevation)*scale+baseOffset,
            # zSign*(z-0.5)*tileMeters[1]*scale).
            "frame": {
                "zSign": zsign,
                "northXZ": [round(float(north[0]), 6), round(float(north[1]), 6)],
                "tileMeters": [h["width"], h["depth"]],
                "landscape": {k: round(v, 9) for k, v in land.items() if k != "grid"},
                "puck": {k: round(v, 9) for k, v in puck.items() if k != "vertices"},
            },
        })
        sizes = [(OUT / f).stat().st_size / 1e6 for f in (land_file, puck_file)]
        print(f"{hike_id}: landscape {sizes[0]:.2f} MB, puck {sizes[1]:.2f} MB ({puck['vertices']} puck verts)")

    (OUT / "manifest.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n")
    print(f"wrote {OUT / 'manifest.json'}")


if __name__ == "__main__":
    main()
