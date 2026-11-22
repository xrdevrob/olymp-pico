"""Convert hike terrain (Olymp schema v3) into glTF 2.0 binary (.glb) models, one pair per map style.

Run:  uv run --project tools python tools/build_models.py [--olymp-frame] [--no-install]

Inputs: Swiss hikes from Olymp's bundled data (read-only), China hikes and re-tiled Swiss hikes
(Matterhorn) from assets-src/terrain (tools/build_china.py, tools/build_swiss_tile.py); a local file
wins over Olymp's (hike_data.hike_path). Styles:
  * aerial  - SWISSIMAGE orthophoto (Swiss hikes only):      <id>-landscape.glb, <id>-puck.glb
  * terrain - relief map baked from the DEM (all hikes):      <id>-landscape-terrain.glb, <id>-puck-terrain.glb
Both styles share identical geometry, so app-side placement (manifest frame, catalogue model points)
is style independent. Geometry is then meshopt-compressed, losslessly (tools/glb_meshopt.mjs).
Output goes to assets-src/models and the GLBs and heights are then copied to
app/src/main/assets/models (unless --no-install).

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
import json
import math
import struct
from pathlib import Path

import shutil
import subprocess

import numpy as np

from strata import STRATA_HEIGHT_M, STRATA_WIDTH_M, strata_jpeg
import glb_compact as gc
from PIL import Image, ImageDraw, ImageFilter
from scipy.ndimage import gaussian_filter, map_coordinates
from scipy.spatial import Delaunay

from hike_data import hike_path, load_hike_data

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "assets-src" / "models"
INSTALL = ROOT / "app" / "src" / "main" / "assets" / "models"

# hike id -> (mountain, mountain zh, summit m, map styles; the first style is the app default)
HIKES = {
    "matterhorn-hoernliweg": ("Matterhorn", "马特洪峰", 4478, ("aerial", "terrain")),
    "eiger-trail": ("Eiger", "艾格峰", 3967, ("aerial", "terrain")),
    "pilatus-tomlishorn": ("Pilatus", "皮拉图斯山", 2128, ("aerial", "terrain")),
    "rigi-kulm-kaltbad": ("Rigi", "瑞吉山", 1798, ("aerial", "terrain")),
    "saentis-tierwis": ("Säntis", "森蒂斯山", 2502, ("aerial", "terrain")),
    "huangshan-front-mountain": ("Huangshan", "黄山", 1864, ("terrain",)),
    "taishan-red-gate": ("Taishan", "泰山", 1545, ("terrain",)),
    "huashan-north-to-west-peak": ("Huashan", "华山", 2155, ("terrain",)),
    "emeishan-golden-summit": ("Emeishan", "峨眉山", 3099, ("terrain",)),
    "yulong-xueshan-spruce-meadow": ("Yulong Xueshan", "玉龙雪山", 5596, ("terrain",)),
    "fuji-yoshida-trail": ("Fuji", "富士山", 3776, ("terrain",)),
    "takao-trail-1": ("Takao", "高尾山", 599, ("terrain",)),
    "tateyama-murodo-oyama": ("Tateyama", "立山", 3003, ("terrain",)),
    "misen-daishoin-route": ("Misen", "弥山", 535, ("terrain",)),
    "asahidake-sugatami": ("Asahidake", "旭岳", 2291, ("terrain",)),
}

LANDSCAPE_SIZE = 0.50      # m, larger horizontal side
LANDSCAPE_BASE = 0.015     # m, flat bottom below the lowest terrain point
LANDSCAPE_GRID = 193         # ~34 m a vertex on the Matterhorn: arêtes keep their line (129 left saw teeth)
LANDSCAPE_RIM_SEGMENTS = 512
LANDSCAPE_TEX = 1536       # aerial
TERRAIN_LANDSCAPE_TEX = 1536
TERRAIN_PUCK_TEX = 1024      # 512 was soft up close in the carousel; about +25 KB a puck
# WebP qualities (glb_compact.py): the lowest with SSIM at least that of the JPEGs they replaced
# (aerial JPEG 84-85: WebP 80; relief JPEG 82: WebP 88, its flat tints and fine contours need more).
AERIAL_WEBP_QUALITY = 80
TERRAIN_WEBP_QUALITY = 88
PUCK_DIAMETER = 0.16       # m
PUCK_EXAGGERATION = 1.5    # default; pucks use PUCK_RELIEF instead
# Every carousel puck gets the same relief height, so steep and gentle mountains read alike.
PUCK_RELIEF = 0.085        # m, lowest to highest terrain point inside the disc
PUCK_BASE = 0.008          # m, flat bottom below the lowest terrain point inside the disc
PUCK_GRID = 97
PUCK_RIM_SEGMENTS = 256
PUCK_TEX = 1024

TRAIL_BLUE = (47, 123, 255, 255)
WHITE = (255, 255, 255, 255)
DARK = (28, 28, 30, 255)
START_GREEN = (52, 199, 89, 255)
FINISH_RED = (255, 59, 48, 255)
ROUTE_HALO = (20.0, 28.0, 44.0)
ROUTE_HALO_ALPHA = 0.45
# The side wall is double-sided: PICO culls these walls from the outside otherwise (seen as a hollow shell).
# It shows a cut through layered sandstone (tools/strata.py), mapped in metres so every model matches.


STRATA_JPEG = strata_jpeg()

# ---------------------------------------------------------------- data

def load_hike(hike_id: str) -> dict:
    data = load_hike_data(hike_id)
    tile, route = data["tile"], data["route"]
    rows, cols = tile["rows"], tile["columns"]
    elev = np.asarray(tile["elevationMeters"], dtype=np.float64).reshape(rows, cols)
    photo = None
    imagery = hike_path(hike_id).with_name(f"{hike_id}-swissimage.json")
    if imagery.exists():
        imagery_meta = json.loads(imagery.read_text())
        assert "Top-left pixel maps to local (x=0,z=0)" in imagery_meta["rasterConvention"]
        assert np.allclose(imagery_meta["xAxis"], tile["georeference"]["xAxis"])
        photo = Image.open(imagery.with_suffix(".jpg")).convert("RGB")
    return {
        "id": hike_id,
        "elev": elev,
        "width": float(tile["horizontalMeters"][0]),
        "depth": float(tile["horizontalMeters"][1]),
        "north": tile["localNorth"],
        "xAxis": tile["georeference"]["xAxis"],
        "zAxis": tile["georeference"]["zAxis"],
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

    # A soft dark halo under the white casing, so the trail separates from snow and pale ground.
    halo = Image.new("L", (size * ss, size * ss), 0)
    ImageDraw.Draw(halo).line(path, fill=255, width=max(1, round(outline * 1.5 * ss)), joint="curve")
    halo = halo.resize((size, size), Image.LANCZOS).filter(ImageFilter.GaussianBlur(outline * 0.35))
    arr = np.asarray(base.convert("RGB")).astype(np.float64)
    a = np.asarray(halo, np.float64)[..., None] / 255 * ROUTE_HALO_ALPHA
    base = Image.fromarray((arr * (1 - a) + np.array(ROUTE_HALO) * a).astype(np.uint8))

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

# ---------------------------------------------------------------- relief map ("terrain" style)

# Hypsometric tint on absolute elevation (m -> sRGB), so low mountains never get snow. The stops are
# Alpine (treeline ~2,200 m, permanent snow ~3,000 m); TINT_SHIFT_M moves them up where the
# vegetation and snow belts sit higher, e.g. Yunnan's Yulong Xueshan (snowline ~4,600 m).
HYPSO_STOPS = [
    (0, (118, 166, 96)),
    (700, (132, 172, 98)),
    (1400, (156, 182, 112)),    # less lime than a printed map: the headset's light saturates it further
    (1900, (188, 190, 138)),
    (2300, (208, 192, 150)),
    (2700, (194, 178, 158)),
    (3000, (182, 180, 180)),
    (3300, (232, 236, 242)),
    (4000, (250, 251, 253)),
]
TINT_SHIFT_M = {"emeishan-golden-summit": 500, "yulong-xueshan-spruce-meadow": 1600}
ROCK = np.array([172, 164, 154], np.float64)
SEA = np.array([150, 182, 204], np.float64)
SEA_LEVEL_M = 1.0
CONTOUR_COLOR = np.array([92, 74, 56], np.float64)
# Light directions: azimuth (deg clockwise from north), altitude (deg), weight. NW key light plus
# softer W and N fills (multi-directional hillshade), so slopes facing away are not crushed to black.
LIGHTS = [(315, 45, 0.60), (270, 50, 0.20), (360, 50, 0.20)]
# How far sunlit slopes brighten towards white. Kept low: the headset's lighting already lifts
# them, and more washes the tint out (PICO's review, Oct 30).
LIT_LIFT = 0.18
# Share of the baked directional shading kept: the headset's light shades the geometry as well, and at
# full strength slopes facing away were darkened twice (the dark smudges on Taishan's flanks).
DIRECTIONAL_SHADE = 0.75
# Valley shading: how far a pixel sits below its surroundings at two scales (m), darkening hollows up
# to VALLEY_DARKEN, so valleys read deep from any side, independent of the light's direction.
VALLEY_SCALES_M = (60.0, 250.0)
VALLEY_DEPTH_M = 40.0
VALLEY_DARKEN = 0.22


def hypsometric(e: np.ndarray) -> np.ndarray:
    xs = [z for z, _ in HYPSO_STOPS]
    return np.stack([np.interp(e, xs, [c[k] for _, c in HYPSO_STOPS]) for k in range(3)], -1)


def relief_image(h: dict, crop: tuple[float, float, float, float], size: int, contour_interval: float,
                 index_interval: float, contour_strength: float = 1.0) -> Image.Image:
    """Shaded-relief texture of tile region `crop` (u0, v0, u1, v1): hillshade x hypsometric tint + contours.

    Pixel (row, col) of the result covers local (x, z) like the aerial textures (row 0 = local z = 0).
    """
    elev = h["elev"]
    rows, cols = elev.shape
    u0, v0, u1, v1 = crop
    t = (np.arange(size) + 0.5) / size
    U = u0 + t * (u1 - u0)
    V = v0 + t * (v1 - v0)
    cc, rr = np.meshgrid(U * (cols - 1), V * (rows - 1))
    E = map_coordinates(elev, [rr, cc], order=3, mode="nearest")
    px_x = (u1 - u0) * h["width"] / size      # metres per pixel along local x / z
    px_z = (v1 - v0) * h["depth"] / size

    # Hillshade from a lightly smoothed surface (DSM canopy noise and 1-cell steps read as grain).
    Es = gaussian_filter(E, sigma=max(0.6, 12.0 / px_x))
    dEz, dEx = np.gradient(Es, px_z, px_x)
    n = np.stack([-dEx, -dEz, np.ones_like(E)], -1)
    n /= np.linalg.norm(n, axis=-1, keepdims=True)
    xa, za = np.asarray(h["xAxis"], float), np.asarray(h["zAxis"], float)
    shade = np.zeros_like(E)
    flat = 0.0
    for az, alt, w in LIGHTS:
        a, b = math.radians(az), math.radians(alt)
        g = np.array([math.sin(a) * math.cos(b), math.cos(a) * math.cos(b)])  # (east, north) towards the light
        L = np.array([g @ xa, g @ za, math.sin(b)])
        shade += w * np.clip(n @ L, 0, 1)
        flat += w * math.sin(b)
    rel = shade / flat                                    # 1.0 on flat ground
    slope = np.degrees(np.arctan(np.hypot(dEx, dEz)))

    tint = hypsometric(Es - TINT_SHIFT_M.get(h["id"], 0))
    rock = np.clip((slope - 30) / 15, 0, 1)[..., None] * 0.55
    tint = tint * (1 - rock) + ROCK * rock
    # Printed-relief compositing (Swiss-style): shadows darken towards a cool blue-grey, lit slopes
    # brighten slightly towards white, flat ground keeps the hypsometric tint.
    dark = (1 - DIRECTIONAL_SHADE) + DIRECTIONAL_SHADE * np.clip(rel, 0, 1)[..., None]
    light = np.clip(rel - 1, 0, 0.6)[..., None]
    shadow = np.array([0.52, 0.55, 0.64])
    col = tint * (shadow + (1 - shadow) * dark)
    col = col + (255 - col) * light * LIT_LIFT
    cavity = sum(0.5 * np.clip((Es - gaussian_filter(Es, sigma=m / px_x)) / VALLEY_DEPTH_M, -1, 1) for m in VALLEY_SCALES_M)
    col = col * np.clip(1 + VALLEY_DARKEN * np.minimum(cavity, 0) + 0.06 * np.maximum(cavity, 0), 0.7, 1.08)[..., None]

    # Contours: anti-aliased lines of constant pixel width (distance to the level / gradient).
    if contour_interval:
        Ec = gaussian_filter(E, sigma=max(0.8, 20.0 / px_x))
        gz, gx = np.gradient(Ec)
        g = np.hypot(gx, gz) + 1e-6                        # metres per pixel
        for interval, width, alpha in ((contour_interval, 0.9, 0.16), (index_interval, 1.3, 0.30)):
            if not interval:
                continue
            d = np.abs((Ec + interval / 2) % interval - interval / 2) / g      # pixels to nearest level
            a = np.clip(1 - (d - width / 2), 0, 1) * alpha * contour_strength
            spacing = interval / g                                             # pixels between lines
            a *= np.clip((spacing - 2.5) / 3.0, 0, 1)                          # fade where lines would merge
            col = col * (1 - a[..., None]) + CONTOUR_COLOR * a[..., None]

    # Sea (GLO-30 has the sea surface at 0 m): water blue, its edge smoothed over about a DEM cell so
    # the shore is not stair-stepped along the 30 m cells.
    cell = h["width"] / (cols - 1)
    wet = gaussian_filter((E < SEA_LEVEL_M).astype(np.float64), sigma=max(1.0, cell / px_x))
    sea = np.clip((wet - 0.35) / 0.3, 0, 1)[..., None]
    col = col * (1 - sea) + SEA * sea

    return Image.fromarray(np.clip(col, 0, 255).astype(np.uint8))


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
    """Vertical quad strip from a closed polyline of top points down to y = 0, with strata UVs:
    u runs around the wall in whole texture repeats, v is height above the base (row 0 = top)."""
    bottom = top.copy()
    bottom[:, 1] = 0.0
    n = len(top)
    pos = np.empty((2 * n, 3))
    pos[0::2], pos[1::2] = top, bottom
    arc = np.concatenate([[0.0], np.cumsum(np.linalg.norm(np.diff(top * np.array([1, 0, 1]), axis=0), axis=1))])
    repeats = max(1, round(arc[-1] / STRATA_WIDTH_M))
    u = arc / arc[-1] * repeats
    uv = np.empty((2 * n, 2))
    uv[0::2, 0], uv[1::2, 0] = u, u
    uv[0::2, 1] = 1 - np.minimum(top[:, 1], STRATA_HEIGHT_M) / STRATA_HEIGHT_M
    uv[1::2, 1] = 1.0
    i = np.arange(n - 1) * 2
    tris = np.concatenate([np.stack([i, i + 1, i + 2], 1), np.stack([i + 2, i + 1, i + 3], 1)])
    normals = np.broadcast_to(outward, pos.shape).copy() if outward.ndim == 1 else np.repeat(outward, 2, 0)
    tris = orient(pos, tris, outward if outward.ndim == 1 else normals[tris[:, 0]])
    return {"POSITION": pos, "NORMAL": normals, "TEXCOORD_0": uv, "indices": tris}


def bottom_fan(loop: np.ndarray) -> dict:
    """Downward-facing fan from the origin over a closed convex loop of points at y = 0."""
    pos = np.vstack([[0.0, 0.0, 0.0], loop])
    k = np.arange(1, len(pos))
    tris = np.stack([np.zeros_like(k), k, np.where(k + 1 < len(pos), k + 1, 1)], 1)
    down = np.array([0.0, -1.0, 0.0])
    return {"POSITION": pos, "NORMAL": np.tile(down, (len(pos), 1)), "TEXCOORD_0": np.tile([0.5, 1.0], (len(pos), 1)),
            "indices": orient(pos, tris, down)}


def merge(parts: list[dict]) -> dict:
    out = {"POSITION": [], "NORMAL": [], "TEXCOORD_0": [], "indices": []}
    offset = 0
    for p in parts:
        out["POSITION"].append(p["POSITION"])
        out["NORMAL"].append(p["NORMAL"])
        out["TEXCOORD_0"].append(p["TEXCOORD_0"])
        out["indices"].append(p["indices"] + offset)
        offset += len(p["POSITION"])
    return {k: np.concatenate(v) for k, v in out.items()}


# ---------------------------------------------------------------- models

def build_landscape(h: dict, zsign: float, style: str) -> tuple[dict, dict, bytes, dict]:
    """Round hike landscape: true-scale disc inscribed in the tile, so it can turn on the base plate."""
    k = LANDSCAPE_TEX / 2048   # trail and marker widths were tuned at 2048 px
    return build_disc(
        h, zsign, style,
        diameter=LANDSCAPE_SIZE, exaggeration=1.0, base=LANDSCAPE_BASE,
        grid=LANDSCAPE_GRID, rim_segments=LANDSCAPE_RIM_SEGMENTS,
        aerial_tex=LANDSCAPE_TEX, aerial_quality=AERIAL_WEBP_QUALITY, terrain_tex=TERRAIN_LANDSCAPE_TEX,
        # Widened a third from the first tuning: the trail is the point of the map, and read thin.
        overlay=(17.5 * k, 11 * k, 16.5 * k), all_markers=True, contours=(100, 500),
    )


def build_puck(h: dict, zsign: float, style: str) -> tuple[dict, dict, bytes, dict]:
    return build_disc(
        h, zsign, style,
        diameter=PUCK_DIAMETER, exaggeration=PUCK_EXAGGERATION, base=PUCK_BASE, relief=PUCK_RELIEF,
        grid=PUCK_GRID, rim_segments=PUCK_RIM_SEGMENTS,
        aerial_tex=PUCK_TEX, aerial_quality=AERIAL_WEBP_QUALITY, terrain_tex=TERRAIN_PUCK_TEX,
        overlay=(9, 5.5, 11), all_markers=False, contours=(0, 0),
    )


def ridge_diagonals(tris: np.ndarray, xy: np.ndarray, elev: np.ndarray) -> np.ndarray:
    """Turns each grid cell's diagonal to the one with the smaller height jump, so triangles follow
    ridges and gullies instead of cutting across them (Delaunay picks either for a square cell, and
    the wrong one leaves saw teeth along an arête). Only cells whose two diagonals are equally long
    (the regular grid's squares) are touched; the rim's triangles stay Delaunay."""
    tris = tris.copy()
    for _ in range(2):
        edges: dict[tuple[int, int], list[int]] = {}
        for ti, t in enumerate(tris):
            for a, b in ((t[0], t[1]), (t[1], t[2]), (t[2], t[0])):
                edges.setdefault((min(a, b), max(a, b)), []).append(ti)
        flipped: set[int] = set()
        for (a, b), ts in edges.items():
            if len(ts) != 2 or ts[0] in flipped or ts[1] in flipped:
                continue
            t0, t1 = tris[ts[0]], tris[ts[1]]
            c = next(v for v in t0 if v != a and v != b)
            d = next(v for v in t1 if v != a and v != b)
            la = np.linalg.norm(xy[a] - xy[b])
            lc = np.linalg.norm(xy[c] - xy[d])
            if abs(la - lc) > 1e-6 * la:
                continue
            if abs(elev[c] - elev[d]) < abs(elev[a] - elev[b]) - 1e-9:
                tris[ts[0]] = [a, c, d]
                tris[ts[1]] = [b, d, c]
                flipped.update(ts)
    return tris


def build_disc(h: dict, zsign: float, style: str, *, diameter: float, exaggeration: float, base: float,
               relief: float | None = None,
               grid: int, rim_segments: int, aerial_tex: int, aerial_quality: int, terrain_tex: int,
               overlay: tuple[float, float, float], all_markers: bool,
               contours: tuple[int, int]) -> tuple[dict, dict, bytes, dict]:
    """Terrain disc inscribed in the tile and centred on it, with a cylindrical skirt and flat base.

    Overlay widths are in pixels at `aerial_tex`; the terrain texture scales them to its own size.
    """
    elev = h["elev"]
    W, D = h["width"], h["depth"]
    side = min(W, D)
    R = side / 2
    scale = diameter / side
    vscale = scale * exaggeration

    # Interior grid points (kept clear of the rim) plus exact rim points on the circle.
    g = np.linspace(-R, R, grid)
    cell = g[1] - g[0]
    gx, gz = np.meshgrid(g, g)
    keep = np.hypot(gx, gz) < R - 0.6 * cell
    theta = np.linspace(0, 2 * np.pi, rim_segments, endpoint=False)
    lx = np.concatenate([gx[keep], R * np.cos(theta)])  # local metres from the tile centre
    lz = np.concatenate([gz[keep], R * np.sin(theta)])
    n_inner = int(keep.sum())

    u = lx / W + 0.5
    v = lz / D + 0.5
    E = sample_elevation(elev, u, v)
    min_elev = float(E.min())
    if relief is not None:  # exaggeration chosen so the terrain spans exactly `relief`
        vscale = relief / max(float(E.max()) - min_elev, 1.0)
    Y = (E - min_elev) * vscale + base
    pos = np.stack([lx * scale, Y, zsign * lz * scale], 1)

    tris = Delaunay(np.stack([lx, lz], 1)).simplices.astype(np.int64)
    tris = ridge_diagonals(tris, np.stack([lx, lz], 1), E)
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

    outline, line, marker = overlay
    if style == "aerial":
        size, quality, k = aerial_tex, aerial_quality, 1.0
        pw, ph = h["photo"].size
        box = (round(u0 * pw), round(v0 * ph), round(u1 * pw), round(v1 * ph))
        texture = h["photo"].crop(box).resize((size, size), Image.LANCZOS)
    else:
        size, quality = terrain_tex, TERRAIN_WEBP_QUALITY
        k = terrain_tex / aerial_tex
        texture = relief_image(h, (u0, v0, u1, v1), size, contour_interval=contours[0], index_interval=contours[1])
    tex = draw_overlay(texture, h["route"], (u0, v0, u1, v1), outline=outline * k, line=line * k,
                       marker=marker * k, all_markers=all_markers)
    # Pixels well outside the disc are never sampled; flatten them so the image stays small.
    yy, xx = np.mgrid[0:size, 0:size]
    c = (size - 1) / 2
    outside = np.hypot(xx - c, yy - c) > size / 2 * 1.03
    arr = np.asarray(tex).copy()
    # Filled with the rim's own mean colour, not dark grey: the small mip levels the carousel samples
    # blend across the edge, and grey bled in as a dark line round the puck.
    ring = (np.hypot(xx - c, yy - c) > size / 2 * 0.96) & ~outside
    arr[outside] = arr[ring].mean(axis=0).astype(np.uint8)
    info = {"scale": scale, "verticalScale": vscale, "minElevation": min_elev, "baseOffset": base,
            "vertices": len(pos)}
    return terrain, skirt, gc.webp_bytes(Image.fromarray(arr), quality), info


# ---------------------------------------------------------------- heights for zooming

HEIGHTS_GRID = 257
HEIGHTS_MAGIC = b"OLHT"


def write_heights(path: Path, h: dict, zsign: float, land: dict) -> None:
    """The landscape's terrain height on a regular grid over its texture square, for zooming into the
    diorama at runtime (TerrainZoom.kt rebuilds the disc from it). Little-endian: magic "OLHT", int32
    grid size G, float32 maximum height (m), float32 disc diameter (m), float32 zSign, then G x G
    uint16 heights scaled to 0..maximum, rows along the texture's v (model z / zSign), columns along u
    (model x). Heights are the model's own: (elevation - minElevation) * verticalScale + baseOffset.
    """
    W, D = h["width"], h["depth"]
    R = min(W, D) / 2
    g = np.linspace(-R, R, HEIGHTS_GRID)
    lx, lz = np.meshgrid(g, g)  # rows: lz (texture v), columns: lx (texture u)
    E = sample_elevation(h["elev"], (lx / W + 0.5).ravel(), (lz / D + 0.5).ravel()).reshape(lx.shape)
    Y = np.maximum(E - land["minElevation"], 0) * land["verticalScale"] + land["baseOffset"]
    y_max = float(Y.max())
    q = np.round(Y / y_max * 65535).astype("<u2")
    header = HEIGHTS_MAGIC + np.array([HEIGHTS_GRID], "<i4").tobytes() + \
        np.array([y_max, 2 * R * land["scale"], zsign], "<f4").tobytes()
    path.write_bytes(header + q.tobytes())


# ---------------------------------------------------------------- glTF writer

def write_glb(path: Path, name: str, terrain: dict, skirt: dict, image: bytes,
              copyright: str) -> tuple[list[float], list[float]]:
    bin_chunk = bytearray()
    buffer_views, accessors = [], []

    def add_view(data: bytes, target: int | None, stride: int | None = None) -> int:
        while len(bin_chunk) % 4:
            bin_chunk.append(0)
        view = {"buffer": 0, "byteOffset": len(bin_chunk), "byteLength": len(data)}
        if target:
            view["target"] = target
        if stride:
            view["byteStride"] = stride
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

    def add_quantized(acc: dict) -> int:
        accessors.append(acc)
        return len(accessors) - 1

    def primitive(p: dict, material: int) -> dict:
        n = len(p["POSITION"])
        attrs = {"POSITION": add_accessor(p["POSITION"], "VEC3", True),
                 "NORMAL": add_quantized(gc.normal_accessor(n, add_view(gc.quantized_normals(p["NORMAL"]).tobytes(), 34962, gc.NORMAL_STRIDE)))}
        if "TEXCOORD_0" in p:
            attrs["TEXCOORD_0"] = add_quantized(gc.uv_accessor(n, add_view(gc.quantized_uv(p["TEXCOORD_0"]).tobytes(), 34962)))
        indices = add_accessor(gc.reorder_triangles(p["indices"]), "SCALAR")
        return {"attributes": attrs, "indices": indices, "material": material, "mode": 4}

    prims = [primitive(terrain, 0), primitive(skirt, 1)]
    image_view = add_view(image, None)
    strata_view = add_view(STRATA_JPEG, None)
    while len(bin_chunk) % 4:
        bin_chunk.append(0)

    gltf = {
        "asset": {"version": "2.0", "generator": "olymp-pico tools/build_models.py",
                  "copyright": copyright},
        "extensionsUsed": [gc.EXT_QUANT, gc.EXT_WEBP],
        "extensionsRequired": [gc.EXT_QUANT, gc.EXT_WEBP],
        "scene": 0,
        "scenes": [{"name": name, "nodes": [0]}],
        "nodes": [{"name": name, "mesh": 0}],
        "meshes": [{"name": name, "primitives": prims}],
        "materials": [
            {"name": "terrain", "pbrMetallicRoughness": {
                "baseColorTexture": {"index": 0}, "metallicFactor": 0.0, "roughnessFactor": 0.9}},
            {"name": "side", "doubleSided": True, "pbrMetallicRoughness": {
                "baseColorTexture": {"index": 1}, "metallicFactor": 0.0, "roughnessFactor": 0.95}},
        ],
        # The map is WebP; the strata stay JPEG (as WebP they need more bytes for the same detail).
        "textures": [gc.webp_texture(0, 0), {"sampler": 1, "source": 1}],
        "samplers": [{"magFilter": 9729, "minFilter": 9987, "wrapS": 33071, "wrapT": 33071},
                     {"magFilter": 9729, "minFilter": 9987, "wrapS": 10497, "wrapT": 33071}],
        "images": [{"bufferView": image_view, "mimeType": gc.WEBP_MIME, "name": f"{name}-color"},
                   {"bufferView": strata_view, "mimeType": "image/jpeg", "name": "strata"}],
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

STYLE_SUFFIX = {"aerial": "", "terrain": "-terrain"}


def style_attribution(h: dict, style: str) -> str:
    return h["attribution"]  # Swiss: "© swisstopo" for both styles; China: Copernicus DEM + OSM


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--olymp-frame", action="store_true",
                        help="keep Olymp's local frame (model z = local z); mirrors real-world geography")
    parser.add_argument("--no-install", action="store_true", help="do not copy into app/src/main/assets/models")
    parser.add_argument("hikes", nargs="*", help="limit to these hike ids (manifest keeps the others)")
    args = parser.parse_args()
    zsign = 1.0 if args.olymp_frame else -1.0
    OUT.mkdir(parents=True, exist_ok=True)

    previous = {}
    if (OUT / "manifest.json").exists():
        previous = {e["id"]: e for e in json.loads((OUT / "manifest.json").read_text())}

    manifest = []
    for hike_id, (mountain, mountain_zh, summit, styles) in HIKES.items():
        if args.hikes and hike_id not in args.hikes:
            if hike_id in previous:
                manifest.append(previous[hike_id])
            continue
        h = load_hike(hike_id)
        route = h["route"]
        style_entries = []
        for style in styles:
            land_file = f"{hike_id}-landscape{STYLE_SUFFIX[style]}.glb"
            puck_file = f"{hike_id}-puck{STYLE_SUFFIX[style]}.glb"
            attribution = style_attribution(h, style)
            terrain, skirt, image, land = build_landscape(h, zsign, style)
            copyright = "Terrain and imagery © swisstopo" if style == "aerial" else attribution
            lmin, lmax = write_glb(OUT / land_file, f"{hike_id}-landscape{STYLE_SUFFIX[style]}", terrain, skirt,
                                   image, copyright)
            land_tris = (len(terrain["indices"]) + len(skirt["indices"]))
            terrain, skirt, image, puck = build_puck(h, zsign, style)
            pmin, pmax = write_glb(OUT / puck_file, f"{hike_id}-puck{STYLE_SUFFIX[style]}", terrain, skirt,
                                   image, copyright)
            puck_tris = (len(terrain["indices"]) + len(skirt["indices"]))
            style_entries.append({"id": style, "landscapeFile": land_file, "puckFile": puck_file,
                                  "attribution": attribution,
                                  "landscapeTriangles": land_tris, "puckTriangles": puck_tris})
            sizes = [(OUT / f).stat().st_size / 1e6 for f in (land_file, puck_file)]
            print(f"{hike_id} [{style}]: landscape {sizes[0]:.2f} MB ({land_tris} tris), "
                  f"puck {sizes[1]:.2f} MB ({puck_tris} tris)")
        write_heights(OUT / f"{hike_id}-heights.bin", h, zsign, land)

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
            "styles": style_entries,
            "landscapeSizeMeters": [round(b - a, 5) for a, b in zip(lmin, lmax)],
            "puckSizeMeters": [round(b - a, 5) for a, b in zip(pmin, pmax)],
            # Placement helpers for runtime overlays (identical for every style). Route point (x, z)
            # in 0..1 maps to the landscape at ((x-0.5)*tileMeters[0]*scale,
            # (elev-minElevation)*scale+baseOffset, zSign*(z-0.5)*tileMeters[1]*scale).
            "frame": {
                "zSign": zsign,
                "northXZ": [round(float(north[0]), 6), round(float(north[1]), 6)],
                "tileMeters": [h["width"], h["depth"]],
                "landscape": {k: round(v, 9) for k, v in land.items() if k != "grid"},
                "puck": {k: round(v, 9) for k, v in puck.items() if k != "vertices"},
            },
        })

    # Geometry as EXT_meshopt_compression (lossless; see tools/glb_meshopt.mjs). Needs `npm install`
    # in tools/.
    written = sorted(OUT / s[k] for e in manifest if not args.hikes or e["id"] in args.hikes
                     for s in e["styles"] for k in ("landscapeFile", "puckFile"))
    subprocess.run(["node", "glb_meshopt.mjs", *map(str, written)], cwd=ROOT / "tools", check=True,
                   stdout=subprocess.DEVNULL)

    (OUT / "manifest.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n")
    print(f"wrote {OUT / 'manifest.json'}")

    if not args.no_install:
        # Mirror assets-src/models' GLBs and heights into the app, dropping stale landscapes and pucks.
        # Other models in the folder (surround domes, carousel stage) belong to other tools: keep them.
        # The manifest stays here: build_catalogue.py reads it, the app does not.
        INSTALL.mkdir(parents=True, exist_ok=True)
        (INSTALL / "manifest.json").unlink(missing_ok=True)
        wanted = {s[k] for e in manifest for s in e["styles"] for k in ("landscapeFile", "puckFile")}
        wanted |= {f"{e['id']}-heights.bin" for e in manifest if (OUT / f"{e['id']}-heights.bin").exists()}
        for f in INSTALL.iterdir():
            ours = (f.name.endswith(".glb") and ("-landscape" in f.name or "-puck" in f.name)) or f.name.endswith("-heights.bin")
            if ours and f.name not in wanted:
                f.unlink()
        for name in sorted(wanted):
            shutil.copy2(OUT / name, INSTALL / name)
        total = sum(f.stat().st_size for f in INSTALL.iterdir() if f.is_file())
        print(f"installed {len(wanted)} files into {INSTALL.relative_to(ROOT)} ({total / 1e6:.2f} MB total)")


if __name__ == "__main__":
    main()
