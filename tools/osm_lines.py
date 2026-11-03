"""Railways and cable cars for the timelines, from OpenStreetMap (© OpenStreetMap contributors, ODbL).

Each line is the shortest path through the matching OSM ways between a start and an end point
(sidings and yards are left out), so a line made of many ways comes out as one polyline.

    uv run --project tools python tools/osm_lines.py

Writes assets-src/osm/<hike>.json: {line: [[lat, lon], ...]}, read by build_catalogue.py.
"""

from __future__ import annotations

import heapq
import json
import math
import urllib.parse
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "assets-src/osm"
OVERPASS = "https://overpass-api.de/api/interpreter"
USER_AGENT = "OlympForPICO-asset-pipeline/0.1 (offline line build)"

# hike -> bbox (south, west, north, east) and lines: tag filter, start and end (lat, lon).
LINES = {
    "takao-trail-1": {
        "bbox": (35.62, 139.24, 35.645, 139.29),
        "lines": {
            # The cable car (1927) from Kiyotaki, and the Keio line (1967) into Takaosanguchi.
            "cable-car": {"tags": {"railway": "funicular"}, "from": (35.6311, 139.2669), "to": (35.6311, 139.2561)},
            "keio-line": {"tags": {"name": "京王電鉄高尾線"}, "from": (35.6421, 139.2826), "to": (35.6325, 139.2699)},
        },
    },
    "tateyama-murodo-oyama": {
        "bbox": (36.55, 137.54, 36.59, 137.60),
        "lines": {
            # The Alpine Route's road (1971) up to Murodo, through the snow walls in spring.
            "alpine-road": {"tags": {"name": "立山有料道路"}, "from": (36.5671, 137.5513), "to": (36.5766, 137.5945)},
        },
    },
    "misen-daishoin-route": {
        "bbox": (34.27, 132.31, 34.30, 132.335),
        "lines": {
            # The Miyajima Ropeway (1959): Momijidani to Kayatani, then Kayatani to Shishiiwa.
            "ropeway": {"tags": {"aerialway": "cable_car"}, "from": (34.2932, 132.3268), "to": (34.2838, 132.3283)},
            "ropeway-shishiiwa": {"tags": {"aerialway": "cable_car"}, "from": (34.28347, 132.32827), "to": (34.27958, 132.32519)},
        },
    },
    "asahidake-sugatami": {
        "bbox": (43.645, 142.79, 43.67, 142.83),
        "lines": {
            # The Asahidake Ropeway (1967), up to Sugatami.
            "ropeway": {"tags": {"aerialway": "cable_car"}, "from": (43.6530, 142.7986), "to": (43.6619, 142.8250)},
        },
    },
    "fuji-yoshida-trail": {
        "bbox": (35.38, 138.70, 35.44, 138.76),
        "lines": {
            # The Fuji Subaru Line toll road (1964) up to the Fifth Station.
            "subaru-line": {"tags": {"ref": "707"}, "from": (35.4134, 138.7398), "to": (35.3953, 138.7330)},
        },
    },
    "rigi-kulm-kaltbad": {
        "bbox": (47.02, 8.42, 47.07, 8.56),
        "lines": {
            # The Vitznau–Rigi railway (timetable 603) and the Arth–Rigi railway (602), both to Rigi Kulm.
            "vitznau-rigi": {"tags": {"railway": "rail", "ref": "603"}, "from": (47.0299, 8.4799), "to": (47.0552, 8.4854)},
            "arth-rigi": {"tags": {"railway": "rail", "ref": "602"}, "from": (47.0377, 8.5036), "to": (47.0551, 8.4854)},
        },
    },
    "pilatus-tomlishorn": {
        "bbox": (46.95, 8.23, 47.0, 8.29),
        "lines": {
            # The Pilatus railway from Alpnachstad, and the Dragon Ride cable car from Fräkmüntegg.
            "pilatus-railway": {"tags": {"railway": "narrow_gauge", "ref": "473"}, "from": (46.9598, 8.2774), "to": (46.9792, 8.2554)},
            "dragon-ride": {"tags": {"aerialway": "cable_car"}, "from": (46.9905, 8.2514), "to": (46.9797, 8.2557)},
        },
    },
    "taishan-red-gate": {
        "bbox": (36.22, 117.07, 36.27, 117.14),
        "lines": {
            # The Zhongtianmen–Moon View Peak cableway, up beside the stairway's upper half.
            "zhongtianmen-cableway": {"tags": {"aerialway": "cable_car", "name": "月观峰-中天门索道"},
                                      "from": (36.2383, 117.1067), "to": (36.254, 117.0968)},
        },
    },
    "huangshan-front-mountain": {
        "bbox": (30.09, 118.13, 30.18, 118.20),
        "lines": {
            "yuping-cableway": {"tags": {"name": "玉屏索道"}, "from": (30.104, 118.1654), "to": (30.1257, 118.1678)},
            "yungu-cableway": {"tags": {"name": "云谷索道"}, "from": (30.1238, 118.1888), "to": (30.1398, 118.1706)},
        },
    },
    "huashan-north-to-west-peak": {
        "bbox": (34.46, 110.03, 34.51, 110.11),
        "lines": {
            "north-cableway": {"tags": {"name": "华山北峰索道"}, "from": (34.4956, 110.0954), "to": (34.4927, 110.0815)},
            "west-cableway": {"tags": {"name": "华山西峰索道"}, "from": (34.4761, 110.0359), "to": (34.4794, 110.0767)},
        },
    },
    "emeishan-golden-summit": {
        "bbox": (29.50, 103.30, 29.55, 103.36),
        "lines": {
            "golden-summit-cableway": {"tags": {"name": "金顶索道"}, "from": (29.5349, 103.3338), "to": (29.5254, 103.336)},
        },
    },
    "yulong-xueshan-spruce-meadow": {
        "bbox": (27.08, 100.16, 27.16, 100.25),
        "lines": {
            "glacier-ropeway": {"tags": {"name": "玉龙雪山索道"}, "from": (27.113, 100.2245), "to": (27.1048, 100.1998)},
            "spruce-meadow-ropeway": {"tags": {"name": "云杉坪索道"}, "from": (27.1309, 100.2341), "to": (27.138, 100.2384)},
        },
    },
    "saentis-tierwis": {
        "bbox": (47.24, 9.30, 47.27, 9.36),
        "lines": {
            # The Säntis cable car from Schwägalp to the summit.
            "saentis-cable-car": {"tags": {"aerialway": "cable_car", "name": "Luftseilbahn Schwägalp-Säntis"},
                                  "from": (47.2565, 9.3176), "to": (47.2493, 9.3421)},
        },
    },
}


def overpass(bbox) -> list[dict]:
    s, w, n, e = bbox
    q = f'[out:json][timeout:90];(way["railway"]({s},{w},{n},{e});way["aerialway"]({s},{w},{n},{e}););out tags geom;'
    req = urllib.request.Request(OVERPASS, data=urllib.parse.urlencode({"data": q}).encode(), headers={"User-Agent": USER_AGENT})
    return json.loads(urllib.request.urlopen(req, timeout=120).read())["elements"]


def metres(a, b) -> float:
    dy = (a[0] - b[0]) * 111_320.0
    dx = (a[1] - b[1]) * 111_320.0 * math.cos(math.radians(a[0]))
    return math.hypot(dx, dy)


def shortest_line(ways: list[dict], start, end) -> list[list[float]]:
    """Dijkstra over the ways' points, from the point nearest [start] to the one nearest [end]."""
    graph: dict[tuple, list[tuple]] = {}
    for way in ways:
        pts = [(round(p["lat"], 7), round(p["lon"], 7)) for p in way["geometry"]]
        for a, b in zip(pts, pts[1:]):
            d = metres(a, b)
            graph.setdefault(a, []).append((b, d))
            graph.setdefault(b, []).append((a, d))
    src = min(graph, key=lambda p: metres(p, start))
    dst = min(graph, key=lambda p: metres(p, end))
    dist, prev, todo = {src: 0.0}, {}, [(0.0, src)]
    while todo:
        d, p = heapq.heappop(todo)
        if p == dst:
            break
        if d > dist[p]:
            continue
        for q, w in graph[p]:
            if d + w < dist.get(q, math.inf):
                dist[q], prev[q] = d + w, p
                heapq.heappush(todo, (d + w, q))
    assert dst in dist, ("no path", start, end)
    path = [dst]
    while path[-1] != src:
        path.append(prev[path[-1]])
    return [list(p) for p in reversed(path)]


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    for hike, spec in LINES.items():
        # Kept lines are not fetched again (delete the file to refresh it from OpenStreetMap).
        kept = OUT / f"{hike}.json"
        if kept.exists() and set(json.loads(kept.read_text())) == set(spec["lines"]):
            continue
        elements = overpass(spec["bbox"])
        out = {}
        for name, line in spec["lines"].items():
            ways = [el for el in elements
                    if all(el["tags"].get(k) == v for k, v in line["tags"].items()) and "service" not in el["tags"]]
            out[name] = shortest_line(ways, line["from"], line["to"])
            length = sum(metres(a, b) for a, b in zip(out[name], out[name][1:]))
            print(f"{hike} {name}: {len(ways)} ways, {len(out[name])} points, {length / 1000:.1f} km")
        (OUT / f"{hike}.json").write_text(json.dumps(out) + "\n")


if __name__ == "__main__":
    main()
