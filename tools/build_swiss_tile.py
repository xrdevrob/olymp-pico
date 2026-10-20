"""Re-tile a Swiss hike from Olymp's data onto a new square terrain tile (swisstopo DTM2 + SWISSIMAGE).

Run:  uv run --project tools python tools/build_swiss_tile.py [hike-id ...]

Why: Olymp frames each Swiss tile tightly around the route (route bounding box + 260 m). For the
Matterhorn that cuts the summit at the tile edge, so the round map shows a big flat cut face. This
tool keeps Olymp's route, milestones, published figures and frame orientation (xAxis/zAxis, hence
localNorth and the app's northXZ) and only moves/enlarges the tile, re-sampling it with the same
services Olymp's scripts/generate_hiking_data.py and generate_terrain_imagery.swift use:

  * elevation: api3.geo.admin.ch/rest/services/profile.json (DTM2, fallback COMB/DTM25), one
    257-point profile per grid row along local x, rows along local z  (= Olymp's sample_grid)
  * imagery:   wms.geo.admin.ch, layer ch.swisstopo.swissimage, EPSG:2056 GetMap of the tile's
    axis-aligned LV95 bounds, then rotated into the tile frame (row 0 = local z = 0, Olymp's
    "Top-left pixel maps to local (x=0,z=0)" convention)

Raw responses are cached in assets-src/raw/swiss/<hike-id>/ (gitignored), so re-runs are offline.
Output: assets-src/terrain/<hike-id>.json (+ -swissimage.jpg/.json), which hike_data.hike_path()
prefers over Olymp's file, so build_models.py and build_catalogue.py pick it up for both styles.

Frame (unchanged Olymp schema v3): LV95 = origin + xAxis * (x - 0.5) * width + zAxis * (z - 0.5) * depth,
origin = tile centre, x/z normalized 0..1.
"""

from __future__ import annotations

import argparse
import hashlib
import io
import json
import math
import time
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import numpy as np
from PIL import Image

from hike_data import CHINA_DATA, OLYMP_DATA

ROOT = Path(__file__).resolve().parent.parent
RAW = ROOT / "assets-src" / "raw" / "swiss"
API_BASE = "https://api3.geo.admin.ch/rest/services"
WMS = "https://wms.geo.admin.ch/"
GRID = 257
WMS_PIXELS = 4096          # source request (long side); the stored image is ~2 px per texture px
IMAGE_METERS_PER_PX = 3.0  # stored aerial resolution (Olymp's Matterhorn image: 3.09 m/px)
USER_AGENT = "olymp-pico-asset-pipeline/0.1 (offline asset build; low volume)"

# hike id -> new tile. `centre` is chosen from the route start along Olymp's own route axis
# (`along` metres towards the finish, `across` metres along zAxis); `side` is the square's side.
# Matterhorn: Schwarzsee sits ~400 m inside the disc edge, the summit (swissNAMES3D
# 2617049 / 1091673, DTM2 4477 m) ~1.6 km past the centre, leaving ~1.5 km of its pyramid
# beyond the summit inside the disc.
TILES = {
    "matterhorn-hoernliweg": {
        "along": 2900.0, "across": 30.0, "side": 6500.0,
        "summit": {"name": "Matterhorn", "elevationMeters": 4478, "lv95": [2617049.0, 1091673.0]},
    },
}


# ---------------------------------------------------------------- network (cached)

def cached(path: Path, fetch) -> bytes:
    if path.exists():
        return path.read_bytes()
    path.parent.mkdir(parents=True, exist_ok=True)
    for attempt in range(5):
        try:
            data = fetch()
            break
        except OSError:
            if attempt == 4:
                raise
            time.sleep(2 ** attempt)
    path.write_bytes(data)
    return data


def http(url: str, form: dict | None = None) -> bytes:
    body = urllib.parse.urlencode(form).encode() if form is not None else None
    req = urllib.request.Request(url, data=body, headers={"User-Agent": USER_AGENT})
    if body:
        req.add_header("Content-Type", "application/x-www-form-urlencoded")
    with urllib.request.urlopen(req, timeout=120) as r:
        if r.status != 200:
            raise OSError(f"HTTP {r.status} for {url}")
        return r.read()


def profile_row(cache_dir: Path, start, end) -> list[float]:
    """Olymp's profile_line + elevation_from_profile: GRID equidistant points start..end."""
    form = {
        "geom": json.dumps({"type": "LineString", "coordinates": [list(start), list(end)]}),
        "sr": "2056", "nb_points": str(GRID), "distinct_points": "False",
    }
    key = hashlib.sha256(json.dumps(form, sort_keys=True).encode()).hexdigest()[:16]
    payload = json.loads(cached(cache_dir / "profile" / f"{key}.json",
                                lambda: http(f"{API_BASE}/profile.json", form)))
    out = []
    for p in payload[:GRID]:
        alts = p.get("alts", {})
        for k in ("DTM2", "COMB", "DTM25"):
            v = alts.get(k)
            if v is not None and math.isfinite(float(v)) and float(v) > -500:
                out.append(float(v))
                break
        else:
            raise RuntimeError(f"no elevation in profile point {p!r}")
    if len(out) != GRID:
        raise RuntimeError(f"expected {GRID} profile points, got {len(out)}")
    return out


# ---------------------------------------------------------------- geometry

def lv95(origin, xa, za, w, d, x, z):
    x, z = np.asarray(x, float), np.asarray(z, float)
    return (origin[0] + xa[0] * (x - 0.5) * w + za[0] * (z - 0.5) * d,
            origin[1] + xa[1] * (x - 0.5) * w + za[1] * (z - 0.5) * d)


def local(origin, xa, za, w, d, e, n):
    de, dn = np.asarray(e, float) - origin[0], np.asarray(n, float) - origin[1]
    return (de * xa[0] + dn * xa[1]) / w + 0.5, (de * za[0] + dn * za[1]) / d + 0.5


def path_length(xs, zs, w, d) -> float:
    return float(np.hypot(np.diff(xs) * w, np.diff(zs) * d).sum())


# ---------------------------------------------------------------- build

def build(hike_id: str, cfg: dict) -> None:
    src = json.loads((OLYMP_DATA / f"{hike_id}.json").read_text())
    tile, route = src["tile"], src["route"]
    o_old = tile["georeference"]["origin"]
    xa, za = tile["georeference"]["xAxis"], tile["georeference"]["zAxis"]
    w_old, d_old = tile["horizontalMeters"]
    cache_dir = RAW / hike_id

    # Route and milestones back to LV95 through Olymp's georeference.
    pts = route["points"]
    pe, pn = lv95(o_old, xa, za, w_old, d_old, [p["x"] for p in pts], [p["z"] for p in pts])
    start = (pe[0], pn[0])

    side = cfg["side"]
    centre = (round(float(start[0] + xa[0] * cfg["along"] + za[0] * cfg["across"]), 3),
              round(float(start[1] + xa[1] * cfg["along"] + za[1] * cfg["across"]), 3))
    W = D = side
    nx, nz = local(centre, xa, za, W, D, pe, pn)

    # Elevation grid: one profile per row (row -> local z, column -> local x), as in Olymp.
    def row(r: int) -> list[float]:
        z = r / (GRID - 1)
        a = lv95(centre, xa, za, W, D, 0.0, z)
        b = lv95(centre, xa, za, W, D, 1.0, z)
        return profile_row(cache_dir, (float(a[0]), float(a[1])), (float(b[0]), float(b[1])))

    with ThreadPoolExecutor(max_workers=6) as ex:
        rows = list(ex.map(row, range(GRID)))
    elev = np.array(rows)
    print(f"{hike_id}: grid {elev.shape}, {elev.min():.0f}..{elev.max():.0f} m")

    def grid_elevation(x: float, z: float) -> float:  # Olymp's triangle interpolation
        gx, gz = min(max(x, 0), 1) * (GRID - 1), min(max(z, 0), 1) * (GRID - 1)
        x0, z0 = math.floor(gx), math.floor(gz)
        x1, z1 = min(x0 + 1, GRID - 1), min(z0 + 1, GRID - 1)
        tx, tz = gx - x0, gz - z0
        v = lambda r, c: elev[r, c]
        if tx + tz <= 1:
            return v(z0, x0) + tx * (v(z0, x1) - v(z0, x0)) + tz * (v(z1, x0) - v(z0, x0))
        return v(z1, x1) + (1 - tx) * (v(z1, x0) - v(z1, x1)) + (1 - tz) * (v(z0, x1) - v(z1, x1))

    milestones = []
    for m in route["milestones"]:
        e, n = lv95(o_old, xa, za, w_old, d_old, m["coordinate"]["x"], m["coordinate"]["z"])
        x, z = local(centre, xa, za, W, D, e, n)
        m2 = dict(m)
        m2["coordinate"] = {"x": float(x), "z": float(z)}
        # Keep Olymp's published (DTM2) elevation; record the new grid's value for comparison.
        m2["tileElevationMeters"] = round(grid_elevation(float(x), float(z)))
        milestones.append(m2)

    sm = cfg["summit"]
    sx, sz = local(centre, xa, za, W, D, *sm["lv95"])

    # Checks: everything inside the inscribed disc with margin; route length preserved.
    r_pts = np.hypot((nx - 0.5) * W, (nz - 0.5) * D)
    r_sum = math.hypot((sx - 0.5) * W, (sz - 0.5) * D)
    R = min(W, D) / 2
    length = path_length(nx, nz, W, D)
    print(f"  centre LV95 {centre}, side {side:.0f} m; route max radius {r_pts.max():.0f} m "
          f"(margin {R - r_pts.max():.0f} m), summit radius {r_sum:.0f} m (margin {R - r_sum:.0f} m)")
    print(f"  route length {length / 1000:.3f} km (published {route['distanceKilometers']})")
    assert R - r_pts.max() > 250 and R - r_sum > 1000, "route or summit too close to the disc edge"
    assert abs(length / 1000 - route["distanceKilometers"]) < 0.00501
    assert abs(length - path_length(np.array([p["x"] for p in pts]), np.array([p["z"] for p in pts]),
                                    w_old, d_old)) < 0.01
    s_grid = grid_elevation(float(sx), float(sz))
    print(f"  summit grid elevation {s_grid:.0f} m (DTM2 at the point 4477 m; grid is "
          f"{side / (GRID - 1):.1f} m)")

    imagery = build_imagery(hike_id, centre, xa, za, W, D, cache_dir)

    out = {
        "schemaVersion": 3,
        "source": {
            **src["source"],
            "elevation": "geo.admin.ch profile service: DTM2 (re-sampled on a recentred tile)",
            "tileRecentredBy": "tools/build_swiss_tile.py",
            "olympSource": f"Olymp/Data/{hike_id}.json (route, milestones, published figures unchanged)",
            "olympTile": {"origin": o_old, "horizontalMeters": [w_old, d_old]},
            "profileService": f"{API_BASE}/profile.json",
            "tileGeneratedAt": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()),
        },
        "tile": {
            "columns": GRID, "rows": GRID,
            "horizontalMeters": [W, D],
            "localNorth": tile["localNorth"],
            "georeference": {"origin": list(centre), "xAxis": xa, "zAxis": za},
            "elevationMeters": [round(float(v), 2) for v in elev.ravel()],
            "descriptor": {**tile["descriptor"], "resolutionMeters": round(side / (GRID - 1), 2)},
        },
        "route": {
            **{k: v for k, v in route.items() if k not in ("points", "milestones")},
            "points": [{"x": float(x), "z": float(z)} for x, z in zip(nx, nz)],
            "milestones": milestones,
        },
        "summit": {"name": sm["name"], "elevationMeters": sm["elevationMeters"],
                   "coordinate": {"x": float(sx), "z": float(sz)}, "demElevationMeters": round(s_grid),
                   "lv95": sm["lv95"]},
        "additionalRoutes": [],
    }
    CHINA_DATA.mkdir(parents=True, exist_ok=True)
    path = CHINA_DATA / f"{hike_id}.json"
    path.write_text(json.dumps(out, ensure_ascii=False, indent=1) + "\n")
    (CHINA_DATA / f"{hike_id}-swissimage.json").write_text(json.dumps(imagery, ensure_ascii=False, indent=2) + "\n")
    print(f"  wrote {path.relative_to(ROOT)} and {hike_id}-swissimage.jpg/.json")
    for m in milestones:
        print(f"  {m['kind']:<8} {m['name']:<12} x={m['coordinate']['x']:.4f} z={m['coordinate']['z']:.4f} "
              f"elev {m['elevationMeters']} (new grid {m['tileElevationMeters']})")


def build_imagery(hike_id: str, centre, xa, za, W, D, cache_dir: Path) -> dict:
    corners = [lv95(centre, xa, za, W, D, x, z) for x in (0, 1) for z in (0, 1)]
    es, ns = [float(c[0]) for c in corners], [float(c[1]) for c in corners]
    bounds = [math.floor(min(es)) - 5, math.floor(min(ns)) - 5, math.ceil(max(es)) + 5, math.ceil(max(ns)) + 5]
    span_e, span_n = bounds[2] - bounds[0], bounds[3] - bounds[1]
    res = max(span_e, span_n) / WMS_PIXELS
    sw, sh = round(span_e / res), round(span_n / res)
    params = {"SERVICE": "WMS", "REQUEST": "GetMap", "VERSION": "1.3.0", "LAYERS": "ch.swisstopo.swissimage",
              "STYLES": "default", "CRS": "EPSG:2056", "BBOX": ",".join(str(b) for b in bounds),
              "WIDTH": str(sw), "HEIGHT": str(sh), "FORMAT": "image/jpeg"}
    url = WMS + "?" + urllib.parse.urlencode(sorted(params.items()))
    raw = cached(cache_dir / f"swissimage-{'_'.join(map(str, bounds))}-{sw}x{sh}.jpg", lambda: http(url))
    img = Image.open(io.BytesIO(raw)).convert("RGB")
    assert img.size == (sw, sh), f"WMS returned {img.size}, wanted {(sw, sh)}"

    ow = round(W / IMAGE_METERS_PER_PX)
    oh = round(D / IMAGE_METERS_PER_PX)
    # Output pixel (col, row) -> local (x, z) = ((col+0.5)/ow, (row+0.5)/oh) -> LV95 -> source pixel
    # (WMS row 0 = north). The map is affine, so PIL's AFFINE transform (pixel-corner coordinates) is exact.
    # source_col = (E - e0)/res, source_row = (n1 - N)/res, E = c_e + xa_e*(x-0.5)W + za_e*(z-0.5)D, x = col/ow.
    a = xa[0] * W / ow / res
    b = za[0] * D / oh / res
    c = (centre[0] - 0.5 * xa[0] * W - 0.5 * za[0] * D - bounds[0]) / res
    d = -xa[1] * W / ow / res
    e = -za[1] * D / oh / res
    f = (bounds[3] - (centre[1] - 0.5 * xa[1] * W - 0.5 * za[1] * D)) / res
    out = img.transform((ow, oh), Image.AFFINE, (a, b, c, d, e, f), resample=Image.BICUBIC)
    # Verify the corners against the frame (same contract as Olymp's generate_terrain_imagery.swift).
    for x in (0.0, 1.0):
        for z in (0.0, 1.0):
            col, rowp = a * x * ow + b * z * oh + c, d * x * ow + e * z * oh + f
            E, N = bounds[0] + col * res, bounds[3] - rowp * res
            ee, nn = lv95(centre, xa, za, W, D, x, z)
            assert abs(E - ee) < 0.01 and abs(N - nn) < 0.01
            assert 0 <= col <= sw and 0 <= rowp <= sh
    jpg = CHINA_DATA / f"{hike_id}-swissimage.jpg"
    out.save(jpg, format="JPEG", quality=92)
    return {
        "approximateMetersPerPixel": W / ow, "attribution": "© swisstopo",
        "horizontalMeters": [W, D], "origin": list(centre), "outputPixels": [ow, oh],
        "rasterConvention": "Top-left pixel maps to local (x=0,z=0); terrain geometry is unchanged",
        "requestURL": url, "resource": jpg.name, "retrievedAt": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()),
        "source": "SWISSIMAGE", "sourceBoundsLV95": bounds, "sourcePixels": [sw, sh],
        "sourceMetersPerPixel": res, "xAxis": xa, "zAxis": za,
    }


def main() -> None:
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("hikes", nargs="*", help=f"default: {', '.join(TILES)}")
    args = p.parse_args()
    for hike_id in args.hikes or TILES:
        build(hike_id, TILES[hike_id])


if __name__ == "__main__":
    main()
