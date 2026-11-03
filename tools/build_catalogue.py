"""Build app/src/main/assets/catalogue.json: the mountains shown in the carousel.

Hike data (Olymp schema v3) comes from Olymp's bundled Swiss files (read-only) and from
assets-src/terrain (China and Japan, written by build_china.py and build_japan.py); model files and placement frames from the
manifest written by build_models.py. Each hike lists its map styles (first = default). The finish
milestone gets a "splat" (scene, camera pose and photo credit) when tools/splats/ has built one
(sidecars in assets-src/splats/).

Run from the project root:
    uv run --project tools python tools/build_catalogue.py
"""

from __future__ import annotations

import json
from pathlib import Path

import numpy as np

from hike_data import bilinear, climb, elevation_grid, load_hike_data, lonlat_to_tile, route_profile, route_xz, tile_to_lonlat
from hike_facts import FACTS, FACT_KEYS, FACT_LIMITS
from hike_stories import STORIES
from hike_guides import GUIDES
from hike_timelines import TIMELINES
from hike_sounds import SOUNDSCAPES

ROOT = Path(__file__).resolve().parent.parent
MANIFEST = ROOT / "assets-src/models/manifest.json"
SPLAT_SIDECARS = ROOT / "assets-src/splats"   # written by tools/splats/splats.py (process)
APP_ASSETS = ROOT / "app/src/main/assets"
OUT = ROOT / "app/src/main/assets/catalogue.json"
PROFILE_SAMPLES = 64

# Bilingual copy the Olymp data does not carry.
SWISS = {
    "matterhorn-hoernliweg": {
        "regionZh": "瓦莱州",
        "hikeNameZh": "霍恩利小径",
        "routeTypeZh": "单程 · 山屋步道",
    },
    "eiger-trail": {
        "regionZh": "伯尔尼高地",
        "hikeNameEn": "Eiger Trail",
        "hikeNameZh": "艾格步道",
        "routeTypeZh": "点对点",
    },
    "pilatus-tomlishorn": {
        "regionZh": "瑞士中部",
        "hikeNameZh": "托姆利斯霍恩",
        "routeTypeZh": "单程 · 原路返回",
    },
    "rigi-kulm-kaltbad": {
        "regionZh": "瑞士中部",
        "hikeNameZh": "山顶至卡尔特巴德",
        "routeTypeZh": "点对点",
    },
    "saentis-tierwis": {
        "regionZh": "阿彭策尔阿尔卑斯",
        "hikeNameEn": "Tierwis Route",
        "hikeNameZh": "蒂尔维斯路线",
        "routeTypeZh": "点对点",
    },
}

# Waypoint names: English fixes (keyed by the source name) and Chinese names.
MILESTONE_EN = {
    "Eiger north face trail": "Below the North Face",
    "Eigertrail junction": "Eiger Trail junction",
}
MILESTONE_ZH = {
    "Schwarzsee": "黑湖", "Hörnlihütte": "霍恩利小屋",
    "Eigergletscher": "艾格冰川站", "Below the North Face": "北壁脚下",
    "Eiger Trail junction": "艾格步道岔口", "Alpiglen": "阿尔皮格伦",
    "Pilatus Kulm": "皮拉图斯山顶", "Tomlishorn": "托姆利斯霍恩峰",
    "Rigi Kulm": "瑞吉山顶", "Rigi Staffel": "瑞吉施塔费尔", "Staffelhöhe": "施塔费尔赫厄",
    "Känzeli": "肯策利观景台", "Rigi Kaltbad": "瑞吉卡尔特巴德",
    "Schwägalp": "施韦格阿尔普", "Tierwis": "蒂尔维斯", "Säntis": "森蒂斯峰",
    "Ciguang Pavilion": "慈光阁", "Yuping Tower": "玉屏楼", "Lotus Pavilion": "莲花亭",
    "Bright Summit": "光明顶",
    "Red Gate": "红门", "Zhongtianmen": "中天门", "South Gate to Heaven": "南天门",
    "Jade Emperor Peak": "玉皇顶",
    "North Peak": "北峰", "Green Dragon Ridge": "苍龙岭", "Golden Lock Pass": "金锁关",
    "South Peak": "南峰", "West Peak": "西峰",
    "Leidongping": "雷洞坪", "Jieyin Hall": "接引殿", "Taiziping": "太子坪", "Golden Summit": "金顶",
    "Spruce Meadow ropeway": "云杉坪索道", "Spruce Meadow": "云杉坪",
    "Fifth Station": "五合目", "7th Station": "七合目", "Original 8th Station": "本八合目",
    "Crater rim": "火山口边缘", "Kengamine": "剑峰",
    "Takaosanguchi": "高尾山口", "Kompira viewpoint": "金比罗台", "Yakuōin": "药王院", "Takao summit": "高尾山顶",
    "Murodō": "室堂", "Haraidō shrine": "祓堂", "Ichinokoshi": "一之越", "Oyama shrine": "雄山神社",
    "Daishō-in": "大圣院", "Dainichidō": "大日堂", "Misen summit": "弥山山顶",
    "Sugatami station": "姿见站", "Sugatami pond": "姿见池", "Asahidake summit": "旭岳山顶",
}


def region_en(region: str) -> str:
    """The country is shown by the country toggle beside it: "Valais, Switzerland" -> "Valais"."""
    return region.rsplit(", ", 1)[0] if region.endswith((", Switzerland", ", China", ", Japan")) else region


def milestone_names(name: str) -> dict:
    en = MILESTONE_EN.get(name, name)
    return {"name": en, "nameZh": MILESTONE_ZH[en]}


# China: hike id -> mountain id, bilingual copy and region (hike data from build_china.py).
CHINA = {
    "huangshan-front-mountain": {
        "mountainId": "huangshan", "regionZh": "安徽省",
        "hikeNameZh": "前山步道", "routeTypeZh": "单程 · 石阶步道",
    },
    "taishan-red-gate": {
        "mountainId": "taishan", "regionZh": "山东省",
        "hikeNameZh": "红门登山道", "routeTypeZh": "单程 · 石阶步道",
    },
    "huashan-north-to-west-peak": {
        "mountainId": "huashan", "regionZh": "陕西省",
        "hikeNameZh": "北峰至西峰", "routeTypeZh": "单程 · 山脊石阶",
    },
    "emeishan-golden-summit": {
        "mountainId": "emeishan", "regionZh": "四川省",
        "hikeNameZh": "金顶", "routeTypeZh": "单程 · 石阶步道",
    },
    "yulong-xueshan-spruce-meadow": {
        "mountainId": "yulong-xueshan", "regionZh": "云南省",
        "hikeNameZh": "云杉坪", "routeTypeZh": "往返 · 栈道",
    },
}


# Japan: as China (hike data from build_japan.py).
JAPAN = {
    "fuji-yoshida-trail": {
        "mountainId": "fuji", "regionZh": "山梨县",
        "hikeNameZh": "吉田路线", "routeTypeZh": "单程 · 火山砾石路",
    },
    "takao-trail-1": {
        "mountainId": "takao", "regionZh": "东京都",
        "hikeNameZh": "1号路", "routeTypeZh": "单程 · 铺装路与台阶",
    },
    "tateyama-murodo-oyama": {
        "mountainId": "tateyama", "regionZh": "富山县",
        "hikeNameZh": "室堂至雄山", "routeTypeZh": "单程 · 岩石山路",
    },
    "misen-daishoin-route": {
        "mountainId": "misen", "regionZh": "广岛县",
        "hikeNameZh": "大圣院路线", "routeTypeZh": "单程 · 石阶步道",
    },
    "asahidake-sugatami": {
        "mountainId": "asahidake", "regionZh": "北海道",
        "hikeNameZh": "姿见出发", "routeTypeZh": "单程 · 火山砾石路",
    },
}
TIME_ZONES = {**{h: "Asia/Shanghai" for h in CHINA}, **{h: "Asia/Tokyo" for h in JAPAN}}


def elevation_profile(data: dict) -> list[list[float]]:
    """Distance (km) / elevation (m) pairs, evenly spaced along the route, from the smoothed profile
    (hike_data.route_profile: 5 m samples, ~180 m distance-weighted moving average)."""
    d, e = route_profile(data)
    # Scale to the published route length so the profile and stats agree.
    scale = data["route"]["distanceKilometers"] * 1000.0 / d[-1]
    targets = np.linspace(0.0, d[-1], PROFILE_SAMPLES)
    return [[round(t * scale / 1000.0, 3), round(float(np.interp(t, d, e)))] for t in targets]


def model_point(data: dict, frame: dict, size: list[float], x: float, z: float, elev: float) -> list[float]:
    """Position in the landscape GLB, normalized to its bounding box (0..1 per axis).

    Uses the transform documented in build_models.py: model x = (x-0.5)*tileW*scale,
    y = (elev-minElevation)*scale + baseOffset, z = zSign*(z-0.5)*tileD*scale.
    The landscape is centred on x/z and its bottom face is y = 0.
    """
    land = frame["landscape"]
    tile_w, tile_d = frame["tileMeters"]
    mx = (x - 0.5) * tile_w * land["scale"]
    my = (elev - land["minElevation"]) * land["scale"] + land["baseOffset"]
    mz = frame["zSign"] * (z - 0.5) * tile_d * land["scale"]
    sx, sy, sz = size
    return [round(mx / sx + 0.5, 4), round(my / sy, 4), round(mz / sz + 0.5, 4)]


def route_model_points(data: dict, frame: dict, size: list[float]) -> list[list[float]]:
    """Trail samples at the same evenly spaced distances as elevation_profile()."""
    grid = elevation_grid(data)
    xs, zs, dist = route_xz(data)
    targets = np.linspace(0.0, dist[-1], PROFILE_SAMPLES)
    sx = np.interp(targets, dist, xs)
    sz = np.interp(targets, dist, zs)
    return [model_point(data, frame, size, x, z, bilinear(grid, x, z)) for x, z in zip(sx, sz)]


def hike_entry(entry: dict, data: dict, extra: dict) -> dict:
    route = data["route"]
    grid = elevation_grid(data)
    size = entry["landscapeSizeMeters"]
    milestones = [
        {
            "kind": m["kind"],
            **milestone_names(m["name"]),
            "distanceKm": round(m["distanceKilometers"], 2),
            "elevationM": m.get("elevationMeters"),
            "model": model_point(data, entry["frame"], size, m["coordinate"]["x"], m["coordinate"]["z"],
                                 bilinear(grid, m["coordinate"]["x"], m["coordinate"]["z"])),
        }
        for m in route["milestones"]
        if m["kind"] != "distance"
    ]
    for which, index in (("finish", -1), ("start", 0)):
        splat = milestone_splat(entry["id"], which)
        if splat:
            assert milestones[index]["kind"] == which, entry["id"]
            milestones[index]["splat"] = splat
    return {
        "id": entry["id"],
        "nameEn": extra.get("hikeNameEn") or route["name"].split(" · ", 1)[-1],  # mountain name is shown separately
        "nameZh": extra["hikeNameZh"],
        "summaryEn": route["summary"],
        "routeTypeEn": route["routeType"],
        "routeTypeZh": extra["routeTypeZh"],
        "distanceKm": route["distanceKilometers"],
        "ascentM": route["ascentMeters"],
        "descentM": route["descentMeters"],
        "styles": [
            {"id": st["id"], "puckAsset": f"models/{st['puckFile']}",
             "landscapeAsset": f"models/{st['landscapeFile']}", "attribution": short_attribution(st["attribution"])}
            for st in entry["styles"]
        ],
        "landscapeSizeM": size,
        "puckSizeM": entry["puckSizeMeters"],
        "milestones": milestones,
        # Route start (WGS-84, from the first route point) and local time zone, for sunrise/sunset etc.
        "startLatLon": start_lat_lon(data),
        "timeZone": TIME_ZONES.get(entry["id"], "Europe/Zurich"),
        "facts": hike_facts(entry["id"]),
        "profile": elevation_profile(data),
        "routeModel": route_model_points(data, entry["frame"], size),
        # Geographic north as a unit vector in the landscape model's x/z plane (for the compass).
        "northXZ": entry["frame"]["northXZ"],
        **({"story": timeline_entry(TIMELINES[entry["id"]], data, entry["frame"], size, milestones)} if entry["id"] in TIMELINES
           else {"story": story_entry(STORIES[entry["id"]], data, entry["frame"], size)} if entry["id"] in STORIES else {}),
        **({"ambience": ambience(entry["id"], milestones)} if entry["id"] in SOUNDSCAPES else {}),
        **({"guide": guide_entry(entry["id"])} if entry["id"] in GUIDES else {}),
    }


def guide_entry(hike_id: str) -> dict:
    """The hike's field guide (hike_guides.py); a section's chapter must exist in the hike's story."""
    guide = GUIDES[hike_id]
    chapters = (len(TIMELINES[hike_id]["events"]) if hike_id in TIMELINES
                else len(STORIES[hike_id]["chapters"]) if hike_id in STORIES else 0)
    sections = []
    for s in guide["sections"]:
        assert len(s["titleEn"]) <= 24 and s["titleZh"], (hike_id, s["id"])
        assert 0 < len(s["bodyEn"]) <= 360 and s["bodyZh"], (hike_id, s["id"])
        assert s.get("chapter") is None or 0 <= s["chapter"] < chapters, (hike_id, s["id"])
        sections.append({
            "id": s["id"], "titleEn": s["titleEn"], "titleZh": s["titleZh"],
            **({"chapter": s["chapter"]} if s.get("chapter") is not None else {}),
            "bodyEn": s["bodyEn"], "bodyZh": s["bodyZh"],
            "facts": [{"labelEn": a, "labelZh": b, "valueEn": c, "valueZh": d} for a, b, c, d in s["facts"]],
        })
    assert guide["sources"] and all(u.startswith("https://") for u in guide["sources"]), hike_id
    return {"sections": sections, "sources": guide["sources"]}


STORY_SAMPLES = 160
RIDGE_SEARCH_M = 120.0  # half-width searched either side of the straight line for the crest
RIDGE_PULL_M = 90.0     # how strongly the trace prefers the straight line over a higher point off it


def trace_ridge(data: dict, start, end, steps: int = 60) -> np.ndarray:
    """Crest between two tile points: at each step along the straight line, the highest point across
    it (within RIDGE_SEARCH_M, mildly pulled towards the line), then lightly smoothed."""
    grid = elevation_grid(data)
    tile_w, tile_d = data["tile"]["horizontalMeters"]
    a, b = np.asarray(start, float), np.asarray(end, float)
    v = b - a
    along = v * [tile_w, tile_d]
    across = np.array([-along[1], along[0]]) / np.hypot(*along)
    offsets = np.linspace(-RIDGE_SEARCH_M, RIDGE_SEARCH_M, 49)
    pts = []
    for t in np.linspace(0.0, 1.0, steps):
        p = a + v * t
        cand = p + np.outer(offsets, across / [tile_w, tile_d])
        score = bilinear(grid, cand[:, 0], cand[:, 1]) + 5.0 * np.exp(-(offsets / RIDGE_PULL_M) ** 2)
        # Ends stay exactly on the given points.
        pts.append(a if t == 0.0 else b if t == 1.0 else cand[int(np.argmax(score))])
    pts = np.array(pts)
    smooth = pts.copy()
    smooth[1:-1] = (pts[:-2] + 2 * pts[1:-1] + pts[2:]) / 4.0
    return smooth


RIDGE_STEP_M = 20.0
RIDGE_CONE_DEG = 20.0


def compass(data: dict) -> tuple[np.ndarray, np.ndarray]:
    """Unit north and east in tile metres (x, z)."""
    north = np.asarray(data["tile"]["localNorth"], float)
    north /= np.hypot(*north)
    return north, np.array([north[1], -north[0]])


def summit_xz(data: dict, timeline: dict | None = None) -> np.ndarray:
    """The summit in tile coordinates: the tile's own, or a timeline's (lat, lon) where the tile has none."""
    if timeline and "summit" in timeline:
        lat, lon = timeline["summit"]
        return np.array(lonlat_to_tile(data, lon, lat))
    return np.array([data["summit"]["coordinate"]["x"], data["summit"]["coordinate"]["z"]], float)


def ridge_from_summit(data: dict, bearing: float, to_elevation: float, summit: np.ndarray | None = None) -> np.ndarray:
    """A ridge from the summit, in tile coordinates: each step goes where the terrain drops least,
    heading within RIDGE_CONE_DEG of [bearing], until it is down to [to_elevation]."""
    grid = elevation_grid(data)
    tile_w, tile_d = data["tile"]["horizontalMeters"]
    north, east = compass(data)
    p = summit_xz(data) if summit is None else summit
    line, heading = [p], float(bearing)
    for _ in range(400):
        best = None
        for turn in np.linspace(-25.0, 25.0, 11):
            h = heading + turn
            if abs((h - bearing + 180.0) % 360.0 - 180.0) > RIDGE_CONE_DEG:
                continue
            r = np.radians(h)
            q = p + (north * np.cos(r) + east * np.sin(r)) * RIDGE_STEP_M / [tile_w, tile_d]
            e = float(bilinear(grid, q[0], q[1]))
            if best is None or e > best[0]:
                best = (e, q, h)
        elev, p, heading = best
        line.append(p)
        if elev <= to_elevation:
            return np.array(line)
        assert 0.0 < p[0] < 1.0 and 0.0 < p[1] < 1.0, ("ridge leaves the tile", bearing)
    raise AssertionError(("ridge never reaches", to_elevation))


def fall_line(data: dict, start, bearing: float, to_elevation: float) -> np.ndarray:
    """Straight from [start] along [bearing] (tile coordinates) until the terrain is down to [to_elevation]."""
    grid = elevation_grid(data)
    tile_w, tile_d = data["tile"]["horizontalMeters"]
    north, east = compass(data)
    r = np.radians(bearing)
    step = (north * np.cos(r) + east * np.sin(r)) * RIDGE_STEP_M / [tile_w, tile_d]
    line = [np.asarray(start, float)]
    while bilinear(grid, *line[-1]) > to_elevation:
        line.append(line[-1] + step)
        assert len(line) < 400, ("line never reaches", to_elevation)
    return np.array(line)


OSM_LINES = Path(__file__).resolve().parent.parent / "assets-src/osm"
# Tile margin (fraction) for pins of off-map places and the ends of clipped lines.
EDGE_MARGIN = 0.03
HISTORY_CREDITS = Path(__file__).resolve().parent.parent / "assets-src/images/history/credits.json"


def picture(spec: tuple[str, str, str]) -> dict:
    """A timeline picture (history_images.py) with its caption and credit."""
    key, en, zh = spec
    credit = json.loads(HISTORY_CREDITS.read_text())[key]
    assert (HISTORY_CREDITS.parents[3] / "app/src/main/assets" / credit["asset"]).is_file(), key
    return {"asset": credit["asset"], "captionEn": en, "captionZh": zh,
            "author": credit["author"], "license": credit["license"], "url": credit["url"]}


def timeline_entry(timeline: dict, data: dict, frame: dict, size: list[float], milestones: list[dict]) -> dict:
    """A mountain's history (hike_timelines.py) in the story format: one chapter per dated event, the
    party gliding from place to place, routes as lines and places as pins from their event on."""
    grid = elevation_grid(data)
    tile_w, tile_d = data["tile"]["horizontalMeters"]
    summit = summit_xz(data, timeline)
    xs, zs, _ = route_xz(data)
    trail = np.stack([xs, zs], axis=1)
    ridges = {k: ridge_from_summit(data, r["bearing"], r["to"], summit) for k, r in timeline.get("ridges", {}).items()}

    def on_ridge(line: np.ndarray, elevation: float) -> np.ndarray:
        e = bilinear(grid, line[:, 0], line[:, 1])
        return line[int(np.argmax(e <= elevation))]

    faces = {}
    for name, f in timeline.get("faces", {}).items():
        top = on_ridge(fall_line(data, summit, f["bearing"], f["from"]), f["from"])
        faces[name] = fall_line(data, top, f["bearing"], f["to"])

    def on_tile(p: np.ndarray) -> np.ndarray:
        """A place off the map (a valley station, say) is pinned where the way to it leaves the map."""
        c = np.array([0.5, 0.5])
        reach = np.max(np.abs(p - c)) / (0.5 - EDGE_MARGIN)
        return c + (p - c) / reach if reach > 1.0 else p

    def resolve(where) -> np.ndarray:
        if isinstance(where, str):
            if where == "summit":
                return summit
            if where in ("start", "finish"):
                return trail[0] if where == "start" else trail[-1]
            if where in places:
                return places[where]
            where = timeline["places"][where]
        if where[0] == "milestone":
            # A waypoint of the hike, by its name in the route data.
            m = next(m for m in data["route"]["milestones"] if m["kind"] != "distance" and where[1] in str(m["name"]))
            return np.array([m["coordinate"]["x"], m["coordinate"]["z"]])
        if where[0] == "trail":
            # The first point of the trail at or above an elevation, on the way up.
            e = bilinear(grid, trail[:, 0], trail[:, 1])
            return trail[int(np.argmax(e >= where[1]))]
        if where[0] == "ridge":
            return on_ridge(ridges[where[1]], where[2])
        if where[0] == "face":
            return on_ridge(faces[where[1]], where[2])
        return on_tile(np.array(lonlat_to_tile(data, where[1], where[0])))

    places: dict[str, np.ndarray] = {}
    for name, where in timeline["places"].items():
        places[name] = resolve(where)
    routes = {**ridges, **faces}
    # Railways and cable cars (tools/osm_lines.py), kept to the part on the map.
    if timeline.get("osm"):
        for name, line in json.loads((OSM_LINES / f"{timeline['osm']}.json").read_text()).items():
            pts = np.array([lonlat_to_tile(data, lon, lat) for lat, lon in line])
            inside = np.all((pts > EDGE_MARGIN) & (pts < 1.0 - EDGE_MARGIN), axis=1)
            assert inside.sum() >= 2, (timeline["id"], name, "not on the map")
            routes[name] = pts[inside]
    if "fall" in places:
        # The Matterhorn's 1865 fall: from its place on the Hörnli ridge straight down the north face.
        routes["fall"] = fall_line(data, places["fall"], 0.0, 3150)
        places["glacier"] = routes["fall"][-1]

    def model(p) -> list[float]:
        return model_point(data, frame, size, p[0], p[1], bilinear(grid, p[0], p[1]))

    events = timeline["events"]
    foci = [resolve(e["place"]) for e in events]
    # The party glides from each event's place to the next, over the terrain.
    path, at = [foci[0]], [0]
    for a, b in zip(foci, foci[1:]):
        hop = max(2, int(np.hypot(*((b - a) * [tile_w, tile_d])) / RIDGE_STEP_M))
        path.extend(a + (b - a) * t for t in np.linspace(0.0, 1.0, hop + 1)[1:])
        at.append(len(path) - 1)
    path = np.array(path)
    dist = np.concatenate([[0.0], np.cumsum(np.hypot(np.diff(path[:, 0]) * tile_w, np.diff(path[:, 1]) * tile_d))])
    total = max(dist[-1], 1.0)
    targets = np.linspace(0.0, dist[-1], STORY_SAMPLES)
    route = [model((np.interp(t, dist, path[:, 0]), np.interp(t, dist, path[:, 1]))) for t in targets]

    years = [e["year"] for e in events]
    assert years == sorted(years), timeline["id"]
    chapters, pins, lines = [], [], []
    for i, (e, k) in enumerate(zip(events, at)):
        for key in ("dateEn", "dateZh", "titleEn", "titleZh", "bodyEn", "bodyZh"):
            assert e[key] and len(e[key]) <= (420 if key.startswith("body") else 40), (timeline["id"], i, key)
        chapters.append({
            "at": round(float(dist[k] / total), 4), "year": e["year"], "focus": model(foci[i]),
            "timeEn": e["dateEn"], "timeZh": e["dateZh"],
            "titleEn": e["titleEn"], "titleZh": e["titleZh"],
            "bodyEn": e["bodyEn"], "bodyZh": e["bodyZh"],
            **({"image": picture(e["image"])} if "image" in e else {}),
            **({"now": picture(e["now_image"])} if "now_image" in e else {}),
            # "See it today" only where the finish has a scene to open.
            **({"place": len(milestones) - 1} if e.get("now") and milestones[-1].get("splat") else {}),
            **({"today": True} if e.get("today") else {}),
        })
        for where, kind, en, zh in e.get("pins", []):
            pins.append({"kind": kind, "nameEn": en, "nameZh": zh, "fromChapter": i, "model": model(resolve(where))})
        for name in e.get("routes", []):
            line = routes[name]
            lines.append({"fromChapter": i, "kind": "loss" if name == "fall" else "route",
                          "model": [model(p) for p in line[:: max(1, len(line) // 60)]]})
    return {
        "id": timeline["id"], "timeline": True,
        "titleEn": timeline["titleEn"], "titleZh": timeline["titleZh"],
        "routeModel": route, "chapters": chapters, "pins": pins, "lines": lines,
        "creditEn": timeline["creditEn"], "creditZh": timeline["creditZh"],
        "sources": timeline["sources"],
    }


def story_entry(story: dict, data: dict, frame: dict, size: list[float]) -> dict:
    """Story route, chapters, pins and the fall line for one hike (tools/hike_stories.py)."""
    grid = elevation_grid(data)
    tile_w, tile_d = data["tile"]["horizontalMeters"]
    xs, zs, _ = route_xz(data)
    trail = np.stack([xs, zs], axis=1)
    used = {leg for _, leg, _ in story["stations"]}
    if used <= {"hike"}:
        # A story along the hike itself (e.g. Taishan's stairway): one leg, the trail.
        legs, order = {"hike": trail}, ("hike",)
    else:
        # The Matterhorn kind: the hike in, a ridge traced to the summit and back, the hike out.
        hut, summit = trail[-1], [data["summit"]["coordinate"]["x"], data["summit"]["coordinate"]["z"]]
        up = trace_ridge(data, hut, summit)
        legs = {"approach": trail, "up": up, "down": up[::-1], "out": trail[::-1]}
        order = ("approach", "up", "down", "out")
    # One polyline through all legs, with each leg's index range.
    points, ranges = [], {}
    for name in order:
        start = len(points)
        points.extend(legs[name] if not points else legs[name][1:])
        ranges[name] = (start, len(points) - 1)
    points = np.array(points)
    dist = np.concatenate([[0.0], np.cumsum(np.hypot(np.diff(points[:, 0]) * tile_w, np.diff(points[:, 1]) * tile_d))])
    elev = bilinear(grid, points[:, 0], points[:, 1])

    def station(leg: str, where) -> int:
        lo, hi = ranges[leg]
        if where == "start":
            return lo
        if where == "end":
            return hi
        # First point on the leg at or past the elevation, in the leg's direction of travel.
        rising = elev[hi] > elev[lo]
        for i in range(lo, hi + 1):
            if (elev[i] >= where) if rising else (elev[i] <= where):
                return i
        raise AssertionError((leg, where))

    stations = {name: station(leg, where) for name, leg, where in story["stations"]}
    fraction = {name: round(float(dist[i] / dist[-1]), 4) for name, i in stations.items()}
    assert list(fraction.values()) == sorted(fraction.values()), fraction

    def model(p) -> list[float]:
        return model_point(data, frame, size, p[0], p[1], bilinear(grid, p[0], p[1]))

    targets = np.linspace(0.0, dist[-1], STORY_SAMPLES)
    route = [model((np.interp(t, dist, points[:, 0]), np.interp(t, dist, points[:, 1]))) for t in targets]

    # The fall (Matterhorn): straight down the north face from its station to the glacier's elevation.
    places = {name: points[i] for name, i in stations.items()}
    lines = []
    if "fall" in story:
        fall = story["fall"]
        start = points[stations[fall["from"]]]
        north = np.asarray(data["tile"]["localNorth"], float)
        line = [start]
        while bilinear(grid, *line[-1]) > fall["toElevation"]:
            line.append(line[-1] + north * [20.0 / tile_w, 20.0 / tile_d])
            assert len(line) < 200, "fall line never reaches the glacier"
        places["glacier"] = line[-1]
        lines.append({"fromChapter": fall["fromChapter"], "model": [model(p) for p in line]})

    chapters = story["chapters"]
    for c in chapters:
        for key in ("timeEn", "timeZh", "titleEn", "titleZh", "bodyEn", "bodyZh"):
            assert c[key] and len(c[key]) <= (420 if key.startswith("body") else 40), (story["id"], key)
    return {
        "id": story["id"],
        "titleEn": story["titleEn"],
        "titleZh": story["titleZh"],
        "routeModel": route,
        "chapters": [{**{k: v for k, v in c.items() if k != "at"}, "at": fraction[c["at"]]} for c in chapters],
        "pins": [
            {"kind": kind, "nameEn": en, "nameZh": zh, "fromChapter": chapter, "model": model(places[name])}
            for name, chapter, kind, en, zh in story["pins"]
        ],
        "lines": lines,
        "creditEn": story["creditEn"],
        "creditZh": story["creditZh"],
        "sources": story["sources"],
    }


def milestone_splat(hike_id: str, which: str) -> dict | None:
    """Place splat for the hike's finish or start milestone (tools/splats), if one was built."""
    side_path = SPLAT_SIDECARS / f"{hike_id}-{which}.json"
    if not side_path.exists():
        return None
    side = json.loads(side_path.read_text())
    assert (APP_ASSETS / side["asset"]).exists(), side["asset"]
    credit = side["credit"]
    assert all(credit.get(k) for k in ("title", "author", "license", "url")), hike_id
    assert credit["url"].startswith("https://commons.wikimedia.org/"), hike_id
    # The photo's own place, when it is not the milestone (Taishan's world is at the South Gate).
    name = {"name": side["sceneName"], "nameZh": side["sceneNameZh"]} if "sceneName" in side else {}
    if side["format"] == "panorama":
        # A panorama sphere around the viewer (tools/splats/panorama.py), in metres; no splat.
        return {
            "asset": side["asset"], "format": "panorama",
            "camera": {"position": side["camera"]["position"], "forward": side["camera"]["forward"]},
            "metresPerUnit": 1.0,
            "credit": {k: credit[k] for k in ("title", "author", "license", "url")},
            **name,
        }
    return {
        "asset": side["asset"], "format": side["format"],
        # For the life-size immersive view: where the photo was taken from (scene units) and the
        # scale back to metres, as estimated by the generator.
        "camera": {"position": side["camera"]["position"], "forward": side["camera"]["forward"]},
        "metresPerUnit": round(1.0 / side["transform"]["scale"], 3),
        # Surround dome (tools/splats/dome.py): the photo continued into sky and ground.
        **({"dome": side["dome"]["asset"]} if "dome" in side else {}),
        "credit": {k: credit[k] for k in ("title", "author", "license", "url")},
        **name,
    }


def start_lat_lon(data: dict) -> list[float]:
    p = data["route"]["points"][0]
    lon, lat = tile_to_lonlat(data, p["x"], p["z"])
    return [round(lat, 5), round(lon, 5)]


def hike_facts(hike_id: str) -> dict:
    """Practical facts (tools/hike_facts.py), checked against the catalogue contract."""
    facts = {k: FACTS[hike_id][k] for k in FACT_KEYS}
    assert facts["difficulty"] in {f"T{i}" for i in range(1, 7)}, hike_id
    months = facts["bestMonths"]
    assert months and months == sorted(set(months)) and all(1 <= m <= 12 for m in months), hike_id
    for key, limit in FACT_LIMITS.items():
        value = facts[key]
        assert value is None or (isinstance(value, str) and 0 < len(value) <= limit), (hike_id, key, value)
        pair = key[:-2] + ("Zh" if key.endswith("En") else "En")
        assert (value is None) == (facts[pair] is None), (hike_id, key)
    assert facts["accessEn"] and facts["accessZh"] and facts["noteEn"] and facts["noteZh"], hike_id
    assert facts["sources"] and all(u.startswith("https://") for u in facts["sources"]), hike_id
    return facts


def mountains(manifest: list[dict], table: dict, mountain_id) -> list[dict]:
    out = []
    for entry in manifest:
        if entry["id"] not in table:
            continue
        data = load_hike_data(entry["id"])
        extra = table[entry["id"]]
        out.append({
            "id": mountain_id(entry["id"], extra),
            "nameEn": entry["mountain"],
            "nameZh": entry["mountainZh"],
            "regionEn": region_en(data["route"]["region"]),
            "regionZh": extra["regionZh"],
            "summitM": entry["summitMeters"],
            "hike": hike_entry(entry, data, extra),
        })
    return out


def short_attribution(full: str) -> str:
    """In-app credit line; the full licence wording lives in docs/DATA.md and the store listing."""
    if "Copernicus" in full:
        return "Copernicus DEM · © OpenStreetMap"
    return full


SOUND_CREDITS = ROOT / "assets-src/audio/credits.json"


def ambience(hike_id: str, milestones: list[dict]) -> dict:
    """The hike's soundscape (tools/hike_sounds.py), with accents resolved to milestone indices."""
    spec = SOUNDSCAPES[hike_id]

    def asset(name: str) -> str:
        path = f"audio/{name}.ogg"
        assert (APP_ASSETS / path).exists(), path
        return path

    def index(m) -> int:
        i = {"start": 0, "finish": len(milestones) - 1}.get(m, m)
        assert 0 <= i < len(milestones), (hike_id, m)
        return i

    return {"bed": asset(spec["bed"]),
            "accents": [{"asset": asset(a["sound"]), "milestone": index(a["milestone"])} for a in spec["accents"]]}


def sound_credits() -> list[dict]:
    credits = json.loads(SOUND_CREDITS.read_text())
    return [{"asset": f"audio/{name}.ogg", **{k: c[k] for k in ("what", "author", "license", "url")}} for name, c in credits.items()]


def main() -> None:
    manifest = json.loads(MANIFEST.read_text())
    catalogue = {
        "schemaVersion": 1,
        "countries": [
            {"id": "switzerland", "nameEn": "Switzerland", "nameZh": "瑞士",
             "mountains": mountains(manifest, SWISS, lambda hike_id, _: hike_id.split("-")[0])},
            {"id": "china", "nameEn": "China", "nameZh": "中国",
             "mountains": mountains(manifest, CHINA, lambda _, extra: extra["mountainId"])},
            {"id": "japan", "nameEn": "Japan", "nameZh": "日本",
             "mountains": mountains(manifest, JAPAN, lambda _, extra: extra["mountainId"])},
        ],
        # Field recordings used by the soundscapes, for the in-app credits.
        "sounds": sound_credits(),
    }
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(catalogue, ensure_ascii=False, indent=1) + "\n")
    for country in catalogue["countries"]:
        for m in country["mountains"]:
            hike = m["hike"]
            prof = np.array(hike["profile"])
            up, down = climb(prof[:, 1])
            print(f"{m['nameEn']:<15} {hike['distanceKm']:>5} km  +{hike['ascentM']}/-{hike['descentM']} m"
                  f"  (64-pt profile +{up:.0f}/-{down:.0f})  profile {prof[0][1]:.0f}→{prof[-1][1]:.0f} m"
                  f"  styles {[s['id'] for s in hike['styles']]}  waypoints {len(hike['milestones'])}")
    print(f"wrote {OUT.relative_to(ROOT)} ({OUT.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
