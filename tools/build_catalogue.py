"""Build app/src/main/assets/catalogue.json: the mountains shown in the carousel.

Swiss hikes come from Olymp's bundled route data (read-only) plus the model
manifest written by build_models.py. China entries are placeholders until
their terrain is produced (PRD milestone V3).

Run from the project root:
    uv run --project tools python tools/build_catalogue.py
"""

from __future__ import annotations

import json
import math
from pathlib import Path

import numpy as np

ROOT = Path(__file__).resolve().parent.parent
OLYMP_DATA = Path("/Users/rob/Developer/olymp/Olymp/Data")
MANIFEST = ROOT / "assets-src/models/manifest.json"
OUT = ROOT / "app/src/main/assets/catalogue.json"
PROFILE_SAMPLES = 64

# Bilingual copy the Olymp data does not carry.
SWISS = {
    "matterhorn-hoernliweg": {
        "regionZh": "瑞士 · 瓦莱州",
        "hikeNameZh": "霍恩利小径",
        "routeTypeZh": "单程 · 山屋步道",
    },
    "eiger-trail": {
        "regionZh": "瑞士 · 伯尔尼高地",
        "hikeNameZh": "北壁步道",
        "routeTypeZh": "点对点",
    },
    "pilatus-tomlishorn": {
        "regionZh": "瑞士 · 瑞士中部",
        "hikeNameZh": "托姆利斯霍恩",
        "routeTypeZh": "单程 · 原路返回",
    },
    "rigi-kulm-kaltbad": {
        "regionZh": "瑞士 · 瑞士中部",
        "hikeNameZh": "山顶至卡尔特巴德",
        "routeTypeZh": "点对点",
    },
    "saentis-tierwis": {
        "regionZh": "瑞士 · 阿彭策尔阿尔卑斯",
        "hikeNameZh": "经蒂尔维斯",
        "routeTypeZh": "点对点",
    },
}

CHINA = [
    ("huangshan", "Huangshan", "黄山", "Anhui, China", "中国 · 安徽省", 1864,
     "Front-mountain route: Yungu to Bright Summit", "前山线路：云谷寺至光明顶"),
    ("taishan", "Taishan", "泰山", "Shandong, China", "中国 · 山东省", 1545,
     "Red Gate to the Jade Emperor Peak", "红门至玉皇顶"),
    ("huashan", "Huashan", "华山", "Shaanxi, China", "中国 · 陕西省", 2155,
     "North Peak via Green Dragon Ridge to South Peak", "北峰经苍龙岭至南峰"),
    ("emeishan", "Emeishan", "峨眉山", "Sichuan, China", "中国 · 四川省", 3099,
     "Leidongping to the Golden Summit", "雷洞坪至金顶"),
    ("yulong-xueshan", "Yulong Xueshan", "玉龙雪山", "Yunnan, China", "中国 · 云南省", 5596,
     "Yak Meadow trail", "牦牛坪步道"),
]


def bilinear(grid: np.ndarray, x: float, z: float) -> float:
    """Sample a rows x cols grid at normalized (x=column, z=row) coordinates."""
    rows, cols = grid.shape
    c = min(max(x, 0.0), 1.0) * (cols - 1)
    r = min(max(z, 0.0), 1.0) * (rows - 1)
    c0, r0 = int(c), int(r)
    c1, r1 = min(c0 + 1, cols - 1), min(r0 + 1, rows - 1)
    fc, fr = c - c0, r - r0
    top = grid[r0, c0] * (1 - fc) + grid[r0, c1] * fc
    bottom = grid[r1, c0] * (1 - fc) + grid[r1, c1] * fc
    return float(top * (1 - fr) + bottom * fr)


def elevation_profile(data: dict) -> list[list[float]]:
    """Distance (km) / elevation (m) pairs, resampled evenly along the route."""
    tile = data["tile"]
    grid = np.asarray(tile["elevationMeters"], dtype=float).reshape(tile["rows"], tile["columns"])
    width_m, depth_m = tile["horizontalMeters"]
    pts = data["route"]["points"]
    xs = np.array([p["x"] for p in pts])
    zs = np.array([p["z"] for p in pts])
    seg = np.hypot(np.diff(xs) * width_m, np.diff(zs) * depth_m)
    dist = np.concatenate([[0.0], np.cumsum(seg)])
    # Scale to the published route length so the profile and stats agree.
    dist *= data["route"]["distanceKilometers"] * 1000.0 / dist[-1]
    targets = np.linspace(0.0, dist[-1], PROFILE_SAMPLES)
    sx = np.interp(targets, dist, xs)
    sz = np.interp(targets, dist, zs)
    return [[round(t / 1000.0, 3), round(bilinear(grid, x, z))] for t, x, z in zip(targets, sx, sz)]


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
    tile = data["tile"]
    grid = np.asarray(tile["elevationMeters"], dtype=float).reshape(tile["rows"], tile["columns"])
    width_m, depth_m = tile["horizontalMeters"]
    pts = data["route"]["points"]
    xs = np.array([p["x"] for p in pts])
    zs = np.array([p["z"] for p in pts])
    dist = np.concatenate([[0.0], np.cumsum(np.hypot(np.diff(xs) * width_m, np.diff(zs) * depth_m))])
    targets = np.linspace(0.0, dist[-1], PROFILE_SAMPLES)
    sx = np.interp(targets, dist, xs)
    sz = np.interp(targets, dist, zs)
    return [model_point(data, frame, size, x, z, bilinear(grid, x, z)) for x, z in zip(sx, sz)]


def swiss_mountains(manifest: list[dict]) -> list[dict]:
    mountains = []
    for entry in manifest:
        hike_id = entry["id"]
        data = json.loads((OLYMP_DATA / f"{hike_id}.json").read_text())
        route = data["route"]
        extra = SWISS[hike_id]
        tile = data["tile"]
        grid = np.asarray(tile["elevationMeters"], dtype=float).reshape(tile["rows"], tile["columns"])
        size = entry["landscapeSizeMeters"]
        milestones = [
            {
                "kind": m["kind"],
                "name": m["name"],
                "distanceKm": round(m["distanceKilometers"], 2),
                "elevationM": m.get("elevationMeters"),
                "model": model_point(data, entry["frame"], size, m["coordinate"]["x"], m["coordinate"]["z"],
                                     bilinear(grid, m["coordinate"]["x"], m["coordinate"]["z"])),
            }
            for m in route["milestones"]
            if m["kind"] != "distance"
        ]
        mountains.append({
            "id": hike_id.split("-")[0],
            "nameEn": entry["mountain"],
            "nameZh": entry["mountainZh"],
            "regionEn": route["region"],
            "regionZh": extra["regionZh"],
            "summitM": entry["summitMeters"],
            "hike": {
                "id": hike_id,
                "nameEn": route["name"].split(" · ", 1)[-1],  # mountain name is shown separately
                "nameZh": extra["hikeNameZh"],
                "summaryEn": route["summary"],
                "routeTypeEn": route["routeType"],
                "routeTypeZh": extra["routeTypeZh"],
                "distanceKm": entry["distanceKm"],
                "ascentM": entry["ascentM"],
                "descentM": entry["descentM"],
                "attribution": entry["attribution"],
                "puckAsset": f"models/{entry['puckFile']}",
                "landscapeAsset": f"models/{entry['landscapeFile']}",
                "landscapeSizeM": entry["landscapeSizeMeters"],
                "milestones": milestones,
                "profile": elevation_profile(data),
                "routeModel": route_model_points(data, entry["frame"], size),
            },
        })
    return mountains


def china_mountains() -> list[dict]:
    return [
        {
            "id": mid,
            "nameEn": en,
            "nameZh": zh,
            "regionEn": region_en,
            "regionZh": region_zh,
            "summitM": summit,
            "plannedHikeEn": hike_en,
            "plannedHikeZh": hike_zh,
            "hike": None,
        }
        for mid, en, zh, region_en, region_zh, summit, hike_en, hike_zh in CHINA
    ]


def main() -> None:
    manifest = json.loads(MANIFEST.read_text())
    catalogue = {
        "schemaVersion": 1,
        "countries": [
            {"id": "switzerland", "nameEn": "Switzerland", "nameZh": "瑞士", "mountains": swiss_mountains(manifest)},
            {"id": "china", "nameEn": "China", "nameZh": "中国", "mountains": china_mountains()},
        ],
    }
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(catalogue, ensure_ascii=False, indent=1) + "\n")
    for country in catalogue["countries"]:
        for m in country["mountains"]:
            hike = m["hike"]
            if hike:
                prof = hike["profile"]
                print(f"{m['nameEn']:<15} {hike['distanceKm']:>5} km  profile {prof[0][1]}→{prof[-1][1]} m"
                      f"  min {min(p[1] for p in prof)} max {max(p[1] for p in prof)}  waypoints {len(hike['milestones'])}")
            else:
                print(f"{m['nameEn']:<15} placeholder")
    print(f"wrote {OUT.relative_to(ROOT)} ({OUT.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
