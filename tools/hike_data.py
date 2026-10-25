"""Shared helpers for hike data files in Olymp's schema v3 (Swiss: Olymp/Data, China: assets-src/terrain).

A hike file has `source`, `tile` (257 x 257 `elevationMeters`, row-major, column -> local x,
row -> local z, `horizontalMeters`, `localNorth`, `georeference`) and `route` (`points` and
milestone `coordinate`s as normalized (x, z) in 0..1 on the tile).
"""

from __future__ import annotations

import json
from pathlib import Path

import numpy as np

ROOT = Path(__file__).resolve().parent.parent
OLYMP_DATA = Path("/Users/rob/Developer/olymp/Olymp/Data")   # read-only Swiss source
# Local hike files, preferred over Olymp's: China (build_china.py) and re-tiled Swiss hikes
# (build_swiss_tile.py, e.g. the Matterhorn tile recentred to include the summit).
CHINA_DATA = ROOT / "assets-src" / "terrain"

PROFILE_SMOOTHING_M = 180.0  # width of the distance-weighted moving average applied to elevation profiles


def hike_path(hike_id: str) -> Path:
    local = CHINA_DATA / f"{hike_id}.json"
    return local if local.exists() else OLYMP_DATA / f"{hike_id}.json"


def load_hike_data(hike_id: str) -> dict:
    data = json.loads(hike_path(hike_id).read_text())
    assert data["schemaVersion"] == 3, hike_id
    return data


def elevation_grid(data: dict) -> np.ndarray:
    tile = data["tile"]
    return np.asarray(tile["elevationMeters"], dtype=np.float64).reshape(tile["rows"], tile["columns"])


def bilinear(grid: np.ndarray, x, z):
    """Sample a rows x cols grid at normalized (x=column, z=row) coordinates (scalars or arrays)."""
    rows, cols = grid.shape
    c = np.clip(np.asarray(x, dtype=float), 0.0, 1.0) * (cols - 1)
    r = np.clip(np.asarray(z, dtype=float), 0.0, 1.0) * (rows - 1)
    c0 = np.minimum(np.floor(c).astype(int), cols - 2)
    r0 = np.minimum(np.floor(r).astype(int), rows - 2)
    fc, fr = c - c0, r - r0
    top = grid[r0, c0] * (1 - fc) + grid[r0, c0 + 1] * fc
    bottom = grid[r0 + 1, c0] * (1 - fc) + grid[r0 + 1, c0 + 1] * fc
    out = top * (1 - fr) + bottom * fr
    return float(out) if out.ndim == 0 else out


def route_xz(data: dict) -> tuple[np.ndarray, np.ndarray, np.ndarray]:
    """Normalized route x, z and cumulative horizontal distance in metres along the route."""
    width_m, depth_m = data["tile"]["horizontalMeters"]
    pts = data["route"]["points"]
    xs = np.array([p["x"] for p in pts])
    zs = np.array([p["z"] for p in pts])
    dist = np.concatenate([[0.0], np.cumsum(np.hypot(np.diff(xs) * width_m, np.diff(zs) * depth_m))])
    return xs, zs, dist


def smooth_profile(dist: np.ndarray, elev: np.ndarray, width_m: float = PROFILE_SMOOTHING_M,
                   step_m: float = 5.0) -> tuple[np.ndarray, np.ndarray]:
    """Distance-weighted moving average: resample evenly every `step_m`, then a centred box filter
    `width_m` wide (shrinking symmetrically at the ends so start and finish keep their elevation)."""
    n = max(2, int(np.ceil(dist[-1] / step_m)) + 1)
    d = np.linspace(0.0, dist[-1], n)
    e = np.interp(d, dist, elev)
    half = max(1, int(round(width_m / 2 / (d[1] - d[0]))))
    csum = np.concatenate([[0.0], np.cumsum(e)])
    i = np.arange(n)
    k = np.minimum(np.minimum(i, n - 1 - i), half)
    smoothed = (csum[i + k + 1] - csum[i - k]) / (2 * k + 1)
    return d, smoothed


def climb(elev: np.ndarray) -> tuple[float, float]:
    """Total ascent and descent (m) of an elevation series."""
    diff = np.diff(elev)
    return float(diff[diff > 0].sum()), float(-diff[diff < 0].sum())


def tile_to_lonlat(data: dict, x, z) -> tuple[float, float]:
    """WGS-84 (lon, lat) of normalized tile coordinates (x, z).

    Swiss (Olymp): LV95 = origin + xAxis*(x-0.5)*W + zAxis*(z-0.5)*D, origin = tile centre.
    China (build_china.py): aeqd metres = origin + xAxis*x*W + zAxis*z*D, origin = south-west corner,
    with the projection in georeference.crs.
    """
    from pyproj import Transformer

    tile = data["tile"]
    ref = tile["georeference"]
    w, d = tile["horizontalMeters"]
    o, xa, za = ref["origin"], ref["xAxis"], ref["zAxis"]
    if "crs" in ref:
        fx, fz, crs = x * w, z * d, ref["crs"]
    else:
        fx, fz, crs = (x - 0.5) * w, (z - 0.5) * d, "EPSG:2056"
    e = o[0] + xa[0] * fx + za[0] * fz
    n = o[1] + xa[1] * fx + za[1] * fz
    lon, lat = Transformer.from_crs(crs, "EPSG:4326", always_xy=True).transform(e, n)
    return float(lon), float(lat)


def lonlat_to_tile(data: dict, lon: float, lat: float) -> tuple[float, float]:
    """Normalized tile coordinates (x, z) of a WGS-84 point; the inverse of [tile_to_lonlat]."""
    from pyproj import Transformer

    tile = data["tile"]
    ref = tile["georeference"]
    w, d = tile["horizontalMeters"]
    o, xa, za = np.asarray(ref["origin"], float), np.asarray(ref["xAxis"], float), np.asarray(ref["zAxis"], float)
    crs = ref.get("crs", "EPSG:2056")
    e, n = Transformer.from_crs("EPSG:4326", crs, always_xy=True).transform(lon, lat)
    fx, fz = np.linalg.solve(np.stack([xa, za], axis=1), np.array([e, n]) - o[:2])
    return (float(fx / w), float(fz / d)) if "crs" in ref else (float(fx / w + 0.5), float(fz / d + 0.5))


def route_profile(data: dict) -> tuple[np.ndarray, np.ndarray]:
    """Smoothed (distance m, elevation m) along the route, sampled every 5 m."""
    grid = elevation_grid(data)
    xs, zs, dist = route_xz(data)
    # Densify before sampling the DEM so long straight OSM segments are not under-sampled.
    dense = np.arange(0.0, dist[-1], 5.0)
    dense = np.append(dense, dist[-1])
    ex = bilinear(grid, np.interp(dense, dist, xs), np.interp(dense, dist, zs))
    return smooth_profile(dense, ex)
