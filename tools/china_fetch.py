"""Download and cache the raw inputs for the China and Japan hikes (used by build_china.py and
build_japan.py).

Run:  uv run --project tools python tools/china_fetch.py [--force]

  * Copernicus DEM GLO-30 1x1 degree COG tiles from the public AWS bucket (new tiles: only the
    window around the area) -> assets-src/raw/dem/<tile>.tif
  * OpenStreetMap extract per mountain from the Overpass API (walkable highways with geometry,
    named features, route=hiking relations) -> assets-src/raw/osm/<mountain>.json

Everything downstream (build_china.py, build_models.py, build_catalogue.py) reads only this cache,
so the pipeline is reproducible offline once this has run. Existing files are kept unless --force.
"""

from __future__ import annotations

import argparse
import json
import math
import time
import urllib.parse
import subprocess
from pathlib import Path

import rasterio
from rasterio.windows import from_bounds

ROOT = Path(__file__).resolve().parent.parent
RAW = ROOT / "assets-src" / "raw"
USER_AGENT = "olymp-pico-asset-pipeline/0.1 (offline asset build; low volume)"
DEM_URL = "https://copernicus-dem-30m.s3.amazonaws.com/{name}/{name}.tif"
# Margin (degrees) read around an area's bounding box when only a window of a DEM tile is fetched.
DEM_MARGIN_DEG = 0.03
OVERPASS = [
    "https://overpass-api.de/api/interpreter",
    "https://maps.mail.ru/osm/tools/overpass/api/interpreter",
]

# OSM extract bounding boxes (south, west, north, east): generous around each featured hike.
OSM_BBOX = {
    "huangshan": (30.06, 118.10, 30.18, 118.23),
    "taishan": (36.18, 117.05, 36.29, 117.17),
    "huashan": (34.44, 110.03, 34.54, 110.13),
    "emeishan": (29.48, 103.28, 29.59, 103.40),
    "yulong-xueshan": (27.03, 100.12, 27.24, 100.30),
    # Japan (build_japan.py)
    "fuji": (35.33, 138.70, 35.42, 138.79),
    "takao": (35.615, 139.225, 35.645, 139.28),
    "tateyama": (36.55, 137.57, 36.60, 137.64),
    "misen": (34.27, 132.30, 34.30, 132.335),
    "asahidake": (43.64, 142.79, 43.68, 142.87),
}

HIGHWAYS = ("path|footway|steps|track|pedestrian|bridleway|service|unclassified|residential|tertiary|"
            "secondary|primary|living_street|road|cycleway|via_ferrata")


def dem_tile_name(lat: int, lon: int) -> str:
    ns = f"N{lat:02d}" if lat >= 0 else f"S{-lat:02d}"
    ew = f"E{lon:03d}" if lon >= 0 else f"W{-lon:03d}"
    return f"Copernicus_DSM_COG_10_{ns}_00_{ew}_00_DEM"


def dem_tiles_for(bbox: tuple[float, float, float, float]) -> list[str]:
    s, w, n, e = bbox
    return [dem_tile_name(lat, lon)
            for lat in range(math.floor(s), math.floor(n) + 1)
            for lon in range(math.floor(w), math.floor(e) + 1)]


def http_get(url: str, data: bytes | None = None, timeout: int = 600) -> bytes:
    """GET (or POST form `data`) via curl, which uses the system trust store."""
    cmd = ["curl", "-sS", "-f", "-L", "--max-time", str(timeout), "-A", USER_AGENT]
    if data is not None:
        cmd += ["--data-binary", "@-"]
    return subprocess.run(cmd + [url], input=data, capture_output=True, check=True).stdout


def fetch_dem(name: str, bbox: tuple[float, float, float, float], force: bool) -> Path:
    """The tile's cached GeoTIFF. A new download reads only the window around [bbox] (plus a margin)
    over HTTP ranges, since the tiles are cloud-optimised; the China tiles were cached whole."""
    path = RAW / "dem" / f"{name}.tif"
    if path.exists() and not force:
        return path
    path.parent.mkdir(parents=True, exist_ok=True)
    print(f"reading {name} around {bbox} ...", flush=True)
    s, w, n, e = bbox
    with rasterio.Env(GDAL_DISABLE_READDIR_ON_OPEN="EMPTY_DIR", CPL_VSIL_CURL_ALLOWED_EXTENSIONS=".tif"):
        with rasterio.open("/vsicurl/" + DEM_URL.format(name=name)) as src:
            b = src.bounds
            win = from_bounds(max(w - DEM_MARGIN_DEG, b.left), max(s - DEM_MARGIN_DEG, b.bottom),
                              min(e + DEM_MARGIN_DEG, b.right), min(n + DEM_MARGIN_DEG, b.top),
                              src.transform).round_offsets().round_lengths()
            arr = src.read(1, window=win)
            profile = {**src.profile, "driver": "GTiff", "width": arr.shape[1], "height": arr.shape[0],
                       "transform": src.window_transform(win), "tiled": False, "compress": "deflate"}
            profile.pop("blockxsize", None)
            profile.pop("blockysize", None)
    with rasterio.open(path, "w", **profile) as dst:
        dst.write(arr, 1)
    return path


def overpass_query(bbox: tuple[float, float, float, float]) -> str:
    b = ",".join(f"{v:.5f}" for v in bbox)
    return f"""[out:json][timeout:300][bbox:{b}];
way["highway"~"^({HIGHWAYS})$"];
out body geom;
(
  node["name"];
  way["name"][!"highway"];
);
out center tags;
relation["route"~"^(hiking|foot)$"];
out tags;
"""


def fetch_osm(mountain: str, force: bool) -> Path:
    path = RAW / "osm" / f"{mountain}.json"
    if path.exists() and not force:
        return path
    path.parent.mkdir(parents=True, exist_ok=True)
    body = urllib.parse.urlencode({"data": overpass_query(OSM_BBOX[mountain])}).encode()
    last = None
    for attempt in range(8):
        url = OVERPASS[attempt % len(OVERPASS)]
        try:
            print(f"overpass {mountain} via {url} ...", flush=True)
            raw = http_get(url, body)
            data = json.loads(raw)
            if data.get("remark", "").startswith("runtime error"):
                raise RuntimeError(data["remark"])
            data["olympQuery"] = {"bbox": OSM_BBOX[mountain], "endpoint": url,
                                  "retrievedAt": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime())}
            path.write_text(json.dumps(data, ensure_ascii=False))
            return path
        except Exception as exc:  # noqa: BLE001 - network retries
            last = getattr(exc, "stderr", None) or exc
            wait = 10 * 2 ** attempt
            print(f"  failed ({exc}); retry in {wait}s", flush=True)
            time.sleep(wait)
    raise RuntimeError(f"Overpass failed for {mountain}: {last}")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--force", action="store_true", help="re-download even if cached")
    parser.add_argument("mountains", nargs="*", default=list(OSM_BBOX))
    args = parser.parse_args()
    for m in args.mountains:
        for name in dem_tiles_for(OSM_BBOX[m]):
            print(fetch_dem(name, OSM_BBOX[m], args.force))
        print(fetch_osm(m, args.force))


if __name__ == "__main__":
    main()
