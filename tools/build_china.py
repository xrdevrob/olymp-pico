"""Build the China hike data files (Olymp schema v3) from cached Copernicus DEM + OpenStreetMap data.

Run (after tools/china_fetch.py has filled assets-src/raw/):
    uv run --project tools python tools/build_china.py [--debug]

For each mountain:
  1. Resolve the named waypoints to OSM elements (ids pinned below, so the build is reproducible).
  2. Route through them on the OSM walking network: a graph of highway ways from the Overpass
     extract, shortest weighted path between consecutive waypoints (footways/steps/paths preferred,
     roads penalised, ways flagged closed/no-access excluded). The legs are stitched into one line.
  3. Choose a square tile (azimuthal equidistant projection centred on the tile, x = east,
     z = north) that frames the route and the summit, and resample the DEM to 257 x 257.
  4. Write assets-src/terrain/<hike-id>.json in the same schema as Olymp's Swiss files, so
     build_models.py and build_catalogue.py treat both countries identically.

OSM coordinates in China are WGS-84 (no GCJ-02 offset), the same datum as Copernicus DEM.
"""

from __future__ import annotations

import argparse
import json
import math
import re
import time
from dataclasses import dataclass, field
from pathlib import Path

import numpy as np
import rasterio
from pyproj import Transformer
from scipy.ndimage import map_coordinates
from scipy.sparse import coo_matrix
from scipy.sparse.csgraph import connected_components, dijkstra
from scipy.spatial import cKDTree

from china_fetch import OSM_BBOX, RAW, dem_tiles_for
from hike_data import CHINA_DATA, climb, route_profile, smooth_profile

GRID = 257
DEM_ATTRIBUTION = ("Copernicus DEM GLO-30 © DLR/Airbus, provided under COPERNICUS by the EU and ESA; "
                   "trails © OpenStreetMap contributors")

# Cost multipliers per highway class (metres of walking count as length x factor).
HIGHWAY_COST = {
    "steps": 1.0, "footway": 1.0, "path": 1.0, "pedestrian": 1.0, "bridleway": 1.1,
    "track": 1.4, "living_street": 1.6, "service": 2.0, "residential": 2.0, "unclassified": 2.2,
    "cycleway": 1.5, "road": 2.5, "tertiary": 3.0, "secondary": 4.0, "primary": 5.0, "via_ferrata": 1.2,
}
MAX_GAP_M = 25.0
CLOSED_NAME = re.compile(r"关闭|封闭|通行止|閉鎖|closed", re.I)


@dataclass
class Waypoint:
    kind: str                  # start | place | finish | via (routing only, not a milestone)
    name: str                  # short English / pinyin name shown in the app
    ref: tuple[str, int]       # OSM element resolving the location
    elevation: float | None = None   # published elevation (m) to show instead of the DEM sample
    elevation_note: str = ""


@dataclass
class Mountain:
    id: str
    hike_id: str
    name: str                  # route name "<Mountain> · <hike>"
    region: str
    summary: str
    route_type: str
    summit: tuple[float, float]           # lat, lon of the main summit (frames the tile)
    summit_elevation: float
    waypoints: list[Waypoint]
    tile_size_m: float
    tile_center: tuple[float, float] | None = None   # lat, lon; default: centre of route + summit
    avoid_ways: tuple[int, ...] = ()
    dem_waypoint_elevations: bool = True   # False: GLO-30 is too far off here to label waypoints with it
    published: dict = field(default_factory=dict)    # reference figures for validation only


MOUNTAINS = [
    Mountain(
        id="huangshan", hike_id="huangshan-front-mountain",
        name="Huangshan · Front Mountain Trail", region="Anhui, China",
        summary=("The classic front-mountain stairway from Ciguang Pavilion up to Yuping Tower and the "
                 "Welcoming Pine, then along the summit plateau below Lotus Peak to Bright Summit."),
        route_type="One way · stone steps",
        summit=(30.1271128, 118.1652327), summit_elevation=1864,
        waypoints=[
            Waypoint("start", "Ciguang Pavilion", ("way", 137223201)),
            Waypoint("place", "Yuping Tower", ("way", 214338195)),
            Waypoint("place", "Lotus Pavilion", ("node", 793825528)),
            Waypoint("finish", "Bright Summit", ("node", 793824924), 1860, "published summit elevation"),
        ],
        tile_size_m=5600,
        avoid_ways=(60095487,),   # Lotus Peak summit steps, tagged closed since Dec 2023
        published={"distanceKm": 4.4, "note": "Ciguang Pavilion to Bright Summit measured at ~4.4 km with a map app (china.com news, 2024-11)"},
    ),
    Mountain(
        id="taishan", hike_id="taishan-red-gate",
        name="Taishan · Red Gate Stairway", region="Shandong, China",
        summary=("The imperial pilgrims' stairway from the Red Gate past Zhongtianmen and up the Eighteen "
                 "Bends to the South Gate to Heaven, finishing at the Jade Emperor summit."),
        route_type="One way · stone steps",
        summit=(36.2570035, 117.1032653), summit_elevation=1545,
        waypoints=[
            Waypoint("start", "Red Gate", ("way", 225403836)),
            Waypoint("place", "Zhongtianmen", ("node", 13298430819), 847, "published elevation"),
            Waypoint("place", "South Gate to Heaven", ("way", 169049697), 1460, "published elevation"),
            Waypoint("finish", "Jade Emperor Peak", ("node", 2338427466), 1545, "published summit elevation"),
        ],
        tile_size_m=7000,
        published={"distanceKm": 9.5, "note": "foot of the mountain (Daizongfang) to the summit is usually quoted as ~9.5 km and 6,600-7,800 steps; Red Gate is ~1 km above Daizongfang"},
    ),
    Mountain(
        id="huashan", hike_id="huashan-north-to-west-peak",
        name="Huashan · North to West Peak", region="Shaanxi, China",
        summary=("From North Peak along the knife-edge Green Dragon Ridge to Golden Lock Pass, up to the "
                 "South Peak, the highest of Huashan's five summits, and across to West Peak and its "
                 "cable car."),
        route_type="One way · ridge steps",
        summit=(34.4777908, 110.0781083), summit_elevation=2155,
        waypoints=[
            Waypoint("start", "North Peak", ("node", 991111430), 1615, "published summit elevation"),
            Waypoint("place", "Green Dragon Ridge", ("node", 11428033383)),
            Waypoint("place", "Golden Lock Pass", ("node", 4266497911)),
            Waypoint("place", "South Peak", ("node", 2260053296), 2155, "published summit elevation"),
            Waypoint("finish", "West Peak", ("node", 2260053392), 2083, "published summit elevation"),
        ],
        tile_size_m=5000,
        dem_waypoint_elevations=False,   # GLO-30 is 150-270 m low on Huashan's granite peaks
        published={"distanceKm": None, "note": "North Peak to South Peak is commonly given as ~3 km"},
    ),
    Mountain(
        id="emeishan", hike_id="emeishan-golden-summit",
        name="Emeishan · Golden Summit", region="Sichuan, China",
        summary=("From the Leidongping bus terminus up the stone path past Jieyin Hall and Taiziping "
                 "Monastery to the Golden Summit and its gilded Samantabhadra statue."),
        route_type="One way · stone steps",
        summit=(29.5103461, 103.3322029), summit_elevation=3099,
        waypoints=[
            Waypoint("start", "Leidongping", ("node", 11639368414), 2430, "published elevation"),
            Waypoint("place", "Jieyin Hall", ("node", 2902204705), 2540, "published elevation"),
            Waypoint("place", "Taiziping", ("node", 2902204709)),
            Waypoint("finish", "Golden Summit", ("node", 2902204708), 3079, "published summit elevation"),
        ],
        tile_size_m=5000,
        published={"distanceKm": None, "note": "travel guides give Leidongping to Jieyin Hall as ~1.5 km and Leidongping to the Golden Summit as anything from ~4 to 7.5 km"},
    ),
    Mountain(
        id="yulong-xueshan", hike_id="yulong-xueshan-spruce-meadow",
        name="Yulong Xueshan · Spruce Meadow", region="Yunnan, China",
        summary=("From the top of the Spruce Meadow ropeway along the boardwalk through old spruce forest "
                 "to the alpine meadow beneath the east face of Jade Dragon Snow Mountain, with a loop "
                 "around the meadow. The 5,596 m summit is closed to climbing."),
        route_type="Round trip · boardwalk",
        summit=(27.0984141, 100.1767026), summit_elevation=5596,
        waypoints=[
            Waypoint("start", "Spruce Meadow ropeway", ("way", 1000090592)),
            Waypoint("place", "Spruce Meadow", ("way", 1000080171)),
            Waypoint("via", "meadow loop (west end)", ("node", 5709137291)),
            Waypoint("finish", "Spruce Meadow ropeway", ("way", 1000090592)),
        ],
        tile_size_m=8000,
        published={"distanceKm": None, "note": ""},
    ),
]


# ---------------------------------------------------------------- OSM

def load_osm(mountain: str) -> dict:
    return json.loads((RAW / "osm" / f"{mountain}.json").read_text())


def element_location(osm: dict, ref: tuple[str, int]) -> tuple[float, float, dict]:
    kind, eid = ref
    for e in osm["elements"]:
        if e["type"] == kind and e["id"] == eid:
            if kind == "node":
                return e["lat"], e["lon"], e.get("tags", {})
            if "center" in e:
                return e["center"]["lat"], e["center"]["lon"], e.get("tags", {})
            g = e["geometry"]
            return (float(np.mean([p["lat"] for p in g])), float(np.mean([p["lon"] for p in g])),
                    e.get("tags", {}))
    if kind == "node":  # an untagged node: take its position from a way that contains it
        for e in osm["elements"]:
            if e["type"] == "way" and eid in e.get("nodes", ()):
                g = e["geometry"][e["nodes"].index(eid)]
                return g["lat"], g["lon"], {}
    raise KeyError(f"{kind}/{eid} not in OSM extract")


def walk_graph(osm: dict, avoid: tuple[int, ...]):
    """Nodes (lat, lon), edges with cost and length, and per-edge way id from highway ways."""
    node_index: dict[int, int] = {}
    coords: list[tuple[float, float]] = []
    edges = []
    for e in osm["elements"]:
        if e["type"] != "way" or "geometry" not in e:
            continue
        t = e.get("tags", {})
        hw = t.get("highway")
        if hw not in HIGHWAY_COST or e["id"] in avoid:
            continue
        if t.get("access") in ("no", "private") or t.get("foot") in ("no", "private"):
            continue
        if CLOSED_NAME.search(t.get("name", "")) or t.get("disused") == "yes":
            continue
        ids = e["nodes"]
        geom = e["geometry"]
        for nid, g in zip(ids, geom):
            if nid not in node_index:
                node_index[nid] = len(coords)
                coords.append((g["lat"], g["lon"]))
        for a, b in zip(ids[:-1], ids[1:]):
            edges.append((node_index[a], node_index[b], HIGHWAY_COST[hw], e["id"], hw))
    return np.array(coords), edges


def gap_bridges(coords: np.ndarray, edges: list) -> list:
    """OSM mapping gaps (e.g. a path ending a few metres short of a plaza) split the network into
    components. Join each pair of components at their closest nodes if they are < MAX_GAP_M apart."""
    n = len(coords)
    a = np.array([e[0] for e in edges])
    b = np.array([e[1] for e in edges])
    _, lab = connected_components(coo_matrix((np.ones(len(a)), (a, b)), shape=(n, n)), directed=False)
    xy = np.c_[coords[:, 1] * np.cos(np.radians(coords[:, 0])) * 111320.0, coords[:, 0] * 110540.0]
    best: dict[tuple[int, int], tuple[float, int, int]] = {}
    for i, j in cKDTree(xy).query_pairs(MAX_GAP_M):
        if lab[i] == lab[j]:
            continue
        key = (min(lab[i], lab[j]), max(lab[i], lab[j]))
        d = float(np.hypot(*(xy[i] - xy[j])))
        if key not in best or d < best[key][0]:
            best[key] = (d, i, j)
    return [(i, j, 1.5, -1, "gap") for _, i, j in best.values()]


def haversine(lat1, lon1, lat2, lon2):
    r = 6371008.8
    p1, p2 = np.radians(lat1), np.radians(lat2)
    dp, dl = p2 - p1, np.radians(lon2 - lon1)
    a = np.sin(dp / 2) ** 2 + np.cos(p1) * np.cos(p2) * np.sin(dl / 2) ** 2
    return 2 * r * np.arcsin(np.sqrt(a))


def route_osm(m: Mountain, osm: dict, debug: bool) -> tuple[np.ndarray, list[dict], dict]:
    coords, edges = walk_graph(osm, m.avoid_ways)
    edges += gap_bridges(coords, edges)
    a = np.array([e[0] for e in edges])
    b = np.array([e[1] for e in edges])
    length = haversine(coords[a, 0], coords[a, 1], coords[b, 0], coords[b, 1])
    cost = length * np.array([e[2] for e in edges]) + 1e-3
    n = len(coords)
    graph = coo_matrix((np.concatenate([cost, cost]), (np.concatenate([a, b]), np.concatenate([b, a]))),
                       shape=(n, n)).tocsr()
    edge_hw = {}
    for (i, j, _, wid, hw) in edges:
        edge_hw[(i, j)] = edge_hw[(j, i)] = (wid, hw)

    # Snap each waypoint to the nearest graph node (walkable classes preferred).
    walkable = np.zeros(n, bool)
    for (i, j, c, _, _) in edges:
        if c <= 1.4:
            walkable[i] = walkable[j] = True
    snaps, waypoints = [], []
    for wp in m.waypoints:
        lat, lon, tags = element_location(osm, wp.ref)
        d = haversine(lat, lon, coords[:, 0], coords[:, 1])
        d_walk = np.where(walkable, d, np.inf)
        k = int(np.argmin(d_walk)) if d_walk.min() < 120 else int(np.argmin(d))
        snaps.append(k)
        waypoints.append({"wp": wp, "lat": lat, "lon": lon, "tags": tags, "snapM": float(d[k])})

    path: list[int] = []
    leg_info = []
    for s, t in zip(snaps[:-1], snaps[1:]):
        dist, pred = dijkstra(graph, indices=s, return_predecessors=True)
        if not np.isfinite(dist[t]):
            raise RuntimeError(f"{m.id}: no OSM path between waypoints {s} and {t}")
        leg = [t]
        while leg[-1] != s:
            leg.append(int(pred[leg[-1]]))
        leg.reverse()
        path.extend(leg if not path else leg[1:])
        leg_info.append(leg)
    pts = coords[path]

    # Waypoint positions on the route: the snapped node index along the stitched path.
    seg = haversine(pts[:-1, 0], pts[:-1, 1], pts[1:, 0], pts[1:, 1])
    cum = np.concatenate([[0.0], np.cumsum(seg)])
    pos = 0
    for w, s in zip(waypoints, snaps):
        idx = path.index(s, pos)
        w["routeIndex"] = idx
        w["distanceM"] = float(cum[idx])
        pos = idx

    usage: dict[str, float] = {}
    way_ids = []
    for i, j, L in zip(path[:-1], path[1:], seg):
        wid, hw = edge_hw[(i, j)]
        usage[hw] = usage.get(hw, 0.0) + float(L)
        if not way_ids or way_ids[-1] != wid:
            way_ids.append(wid)
    stats = {"lengthM": float(cum[-1]), "highwayM": {k: round(v) for k, v in sorted(usage.items())},
             "wayIDs": way_ids}
    if debug:
        print(f"  {m.id}: {cum[-1]/1000:.2f} km via {stats['highwayM']}")
        for w in waypoints:
            print(f"    {w['wp'].kind:<6} {w['wp'].name:<24} snap {w['snapM']:.0f} m  at {w['distanceM']/1000:.2f} km")
    return pts, waypoints, stats


# ---------------------------------------------------------------- DEM

class Dem:
    def __init__(self, mountain: str):
        self.tiles = []
        for name in dem_tiles_for(OSM_BBOX[mountain]):
            src = rasterio.open(RAW / "dem" / f"{name}.tif")
            self.tiles.append((src.bounds, src.read(1).astype(np.float64), ~src.transform, name))

    def sample(self, lat: np.ndarray, lon: np.ndarray) -> np.ndarray:
        out = np.full(lat.shape, np.nan)
        for bounds, arr, inv, _ in self.tiles:
            inside = (lon >= bounds.left) & (lon <= bounds.right) & (lat >= bounds.bottom) & (lat <= bounds.top)
            if not inside.any():
                continue
            col, row = inv * (lon[inside], lat[inside])
            # Pixel (r, c) covers [c, c+1) x [r, r+1); its value belongs to the pixel centre.
            out[inside] = map_coordinates(arr, [row - 0.5, col - 0.5], order=1, mode="nearest")
        assert not np.isnan(out).any(), "DEM coverage missing"
        return out


# ---------------------------------------------------------------- build

def build(m: Mountain, debug: bool) -> dict:
    osm = load_osm(m.id)
    pts, waypoints, stats = route_osm(m, osm, debug)

    lats = np.concatenate([pts[:, 0], [m.summit[0]]])
    lons = np.concatenate([pts[:, 1], [m.summit[1]]])
    if m.tile_center:
        lat0, lon0 = m.tile_center
    else:
        lat0, lon0 = (lats.min() + lats.max()) / 2, (lons.min() + lons.max()) / 2
    proj = f"+proj=aeqd +lat_0={lat0:.6f} +lon_0={lon0:.6f} +datum=WGS84 +units=m +no_defs"
    fwd = Transformer.from_crs("EPSG:4326", proj, always_xy=True)
    inv = Transformer.from_crs(proj, "EPSG:4326", always_xy=True)
    S = m.tile_size_m
    half = S / 2

    # Tile grid: column -> local x (east), row -> local z (north); origin = south-west corner.
    t = np.linspace(-half, half, GRID)
    E, N = np.meshgrid(t, t)
    glon, glat = inv.transform(E, N)
    dem = Dem(m.id)
    elev = dem.sample(glat, glon)

    def to_local(lat, lon):
        e, n = fwd.transform(lon, lat)
        return (np.asarray(e) + half) / S, (np.asarray(n) + half) / S

    rx, rz = to_local(pts[:, 0], pts[:, 1])
    if rx.min() < 0.02 or rx.max() > 0.98 or rz.min() < 0.02 or rz.max() > 0.98:
        raise RuntimeError(f"{m.id}: route leaves the tile; enlarge tile_size_m")
    sx, sz = to_local(*m.summit)
    if not (0 <= sx <= 1 and 0 <= sz <= 1):
        print(f"  warning: {m.id} summit outside the tile")

    # Route elevation along the line (5 m sampling, then the shared profile smoothing).
    seg = np.hypot(np.diff(rx), np.diff(rz)) * S
    dist = np.concatenate([[0.0], np.cumsum(seg)])
    dense = np.append(np.arange(0.0, dist[-1], 5.0), dist[-1])
    dlat = np.interp(dense, dist, pts[:, 0])
    dlon = np.interp(dense, dist, pts[:, 1])
    raw_e = dem.sample(dlat, dlon)
    d_s, e_s = smooth_profile(dense, raw_e)
    ascent, descent = climb(e_s)
    raw_up, raw_down = climb(raw_e)
    grade = np.degrees(np.arctan(np.abs(np.diff(np.interp(np.arange(0, dist[-1], 30.0), dense, raw_e))) / 30.0))

    total_km = round(dist[-1] / 1000, 2)
    milestones = []
    for w in waypoints:
        wp: Waypoint = w["wp"]
        if wp.kind == "via":
            continue
        i = w["routeIndex"]
        dem_e = float(dem.sample(np.array([pts[i, 0]]), np.array([pts[i, 1]]))[0])
        d_km = round(dist[i] / 1000, 2)
        milestones.append({
            "id": f"{wp.kind}-{round(dist[i])}", "kind": wp.kind, "name": wp.name,
            "distanceKilometers": d_km,
            "coordinate": {"x": float(rx[i]), "z": float(rz[i])},
            "elevationMeters": (round(wp.elevation) if wp.elevation is not None
                                else round(dem_e) if m.dem_waypoint_elevations else None),
            "demElevationMeters": round(dem_e),
            "osm": f"{wp.ref[0]}/{wp.ref[1]}",
            "osmName": w["tags"].get("name"),
            "snapMeters": round(w["snapM"], 1),
        })
    # Distance markers every km, as in the Swiss files.
    for k in range(1, int(dist[-1] // 1000) + 1):
        d = k * 1000.0
        if d >= dist[-1] - 50:
            break
        milestones.append({"id": f"distance-{int(d)}", "kind": "distance", "name": f"{k} km",
                           "distanceKilometers": float(k),
                           "coordinate": {"x": float(np.interp(d, dist, rx)), "z": float(np.interp(d, dist, rz))},
                           "elevationMeters": round(float(np.interp(d, d_s, e_s)))})
    milestones.sort(key=lambda mm: (mm["distanceKilometers"], mm["kind"] != "start"))

    osm_meta = osm.get("olympQuery", {})
    data = {
        "schemaVersion": 3,
        "source": {
            "route": ("OpenStreetMap walking network (Overpass extract), shortest weighted path through "
                      "named OSM waypoints, stitched into one line by tools/build_china.py"),
            "elevation": "Copernicus DEM GLO-30 (DSM, 1 arc-second), bilinear resampling",
            "coordinateSystem": f"WGS-84 -> {proj}",
            "attribution": DEM_ATTRIBUTION,
            "demTiles": [name for _, _, _, name in dem.tiles],
            "osmRetrievedAt": osm_meta.get("retrievedAt"),
            "osmEndpoint": osm_meta.get("endpoint"),
            "controlPoints": [{"name": w["wp"].name, "osm": f"{w['wp'].ref[0]}/{w['wp'].ref[1]}",
                               "coordinate": [w["lon"], w["lat"]]} for w in waypoints],
            "snapDistancesMeters": [round(w["snapM"], 1) for w in waypoints],
            "networkFeatureIDs": [str(i) for i in stats["wayIDs"]],
            "highwayMeters": stats["highwayM"],
            "rawAscentMeters": round(raw_up), "rawDescentMeters": round(raw_down),
            "maxGrade30mDegrees": round(float(grade.max()), 1) if grade.size else 0.0,
            "published": m.published,
            "generatedAt": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()),
        },
        "tile": {
            "columns": GRID, "rows": GRID,
            "horizontalMeters": [S, S],
            "localNorth": [0.0, 1.0],
            "georeference": {"origin": [-half, -half], "xAxis": [1.0, 0.0], "zAxis": [0.0, 1.0],
                             "crs": proj, "center": [lon0, lat0]},
            "elevationMeters": [round(float(v), 1) for v in elev.ravel()],
            "descriptor": {"product": "Copernicus DEM GLO-30", "resolutionMeters": round(S / (GRID - 1), 2),
                           "sourceResolutionMeters": 30.0, "coordinateSystem": proj, "tileIdentifier": m.hike_id},
        },
        "route": {
            "id": m.hike_id, "name": m.name, "region": m.region, "summary": m.summary,
            "sourceURL": "https://www.openstreetmap.org/", "routeType": m.route_type,
            "distanceKilometers": total_km, "ascentMeters": round(ascent), "descentMeters": round(descent),
            "points": [{"x": float(x), "z": float(z)} for x, z in zip(rx, rz)],
            "milestones": milestones,
        },
        "additionalRoutes": [],
        "summit": {"name": m.name.split(" · ")[0], "elevationMeters": m.summit_elevation,
                   "coordinate": {"x": float(sx), "z": float(sz)},
                   "demElevationMeters": round(float(dem.sample(np.array([m.summit[0]]), np.array([m.summit[1]]))[0]))},
    }
    # Published-style ascent/descent from the same smoothed profile the catalogue uses (tile grid,
    # 5 m sampling, ~180 m moving average), so app walking times are not inflated by DEM noise.
    _, prof = route_profile(data)
    ascent, descent = climb(prof)
    data["route"]["ascentMeters"], data["route"]["descentMeters"] = round(ascent), round(descent)
    if debug:
        print(f"  tile {S/1000:.1f} km centred {lat0:.4f},{lon0:.4f}; elev {elev.min():.0f}-{elev.max():.0f} m; "
              f"route {total_km} km, +{ascent:.0f}/-{descent:.0f} m (raw +{raw_up:.0f}/-{raw_down:.0f}); "
              f"max 30 m grade {data['source']['maxGrade30mDegrees']} deg; summit DEM {data['summit']['demElevationMeters']} m")
        for mm in milestones:
            if mm["kind"] != "distance":
                print(f"    {mm['name']:<24} {mm['distanceKilometers']:>5} km  shown {mm['elevationMeters']} m"
                      f"  DEM {mm['demElevationMeters']} m  ({mm['x'] if 'x' in mm else ''}{mm['coordinate']['x']:.2f},{mm['coordinate']['z']:.2f})")
    return data


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--debug", action="store_true")
    parser.add_argument("mountains", nargs="*")
    args = parser.parse_args()
    CHINA_DATA.mkdir(parents=True, exist_ok=True)
    for m in MOUNTAINS:
        if args.mountains and m.id not in args.mountains:
            continue
        print(m.id)
        data = build(m, args.debug)
        out = CHINA_DATA / f"{m.hike_id}.json"
        out.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")) + "\n")
        print(f"  wrote {out.relative_to(CHINA_DATA.parent.parent)} ({out.stat().st_size // 1024} KB)")


if __name__ == "__main__":
    main()
