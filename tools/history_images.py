"""Historic pictures for the timelines: public-domain and freely licensed images from Wikimedia Commons.

Each picture is fetched as a Commons thumbnail (up to WIDTH px across, which also turns TIFF scans
into JPEG), fitted within MAX_SIDE px, and written to the app's assets with its credit, which
build_catalogue.py attaches to the timeline events (hike_timelines.py names pictures by key).

    uv run --project tools python tools/history_images.py

Writes app/src/main/assets/images/history/<key>.jpg and assets-src/images/history/credits.json.
"""

from __future__ import annotations

import io
import json
import re
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "app/src/main/assets/images/history"
CREDITS = ROOT / "assets-src/images/history/credits.json"
CACHE = ROOT / "assets-src/raw/images"
API = "https://commons.wikimedia.org/w/api.php"
USER_AGENT = "OlympForPICO-asset-pipeline/0.1 (offline image build)"
WIDTH = 2000
MAX_SIDE = 1600
JPEG_QUALITY = 85

# key -> Commons file and an author to show when the file's own is missing or unhelpful.
PICTURES = {
    "matterhorn-whymper-theodul": {"title": "File:Page 117 - Scrambles amongst the Alps - Whymper.jpg", "author": "Edward Whymper"},
    "matterhorn-dore-summit": {"title": "File:Ascension du mont Cervin, 14 juillet 1865, arrivée au sommet - estampe - Gustave Doré pinx. ; Eugène Cicéri lith. - btv1b53100091n.jpg", "author": "Gustave Doré, Eugène Cicéri"},
    "matterhorn-dore-fall": {"title": "File:Ascension du mont Cervin, 14 juillet 1865, La chute - estampe - Gustave Doré pinx. ; Eugène Cicéri lith. - btv1b531000906.jpg", "author": "Gustave Doré, Eugène Cicéri"},
    "matterhorn-italian-1886": {"title": "File:Phot. du Mont-Cervin du côté italien, don E. Reclus en 1886 - btv1b8528926p.jpg", "author": "Unknown photographer"},
    "matterhorn-breuil-now": {"title": "File:Cervin Breuil.JPG"},
    "matterhorn-mummery": {"title": "File:MumeryOK.jpg", "author": "Maurice Paillon"},
    "matterhorn-zmutt-now": {"title": "File:The Matterhorn's Zmutt Ridge (27049392841).jpg"},
    "matterhorn-hoernli-hut": {"title": "File:Hörnli Hut 2019.jpg"},
    "matterhorn-furggen": {"title": "File:Matterhorn south and east face.jpg"},
    "matterhorn-solvay-1964": {"title": "File:CH-KBAR - Die Solvay-Schutzhütte am Hörnligrat des Matterhorns - KB-019453.tif", "author": "Herbert Maeder"},
    "matterhorn-solvay-now": {"title": "File:Solvayhütte von Hörnlihütte.jpg"},
    "matterhorn-north-face": {"title": "File:Matterhorn - North face (2).jpg"},
    "matterhorn-2015": {"title": "File:Cervino con le frecce tricolori per il 150° anniversario della prima ascesa.jpg"},
    "matterhorn-photochrom": {"title": "File:Gornergrat Railway and Matterhorn, Valais, Alps of, Switzerland-LCCN2001703299.jpg", "author": "Photoglob Co."},
    "matterhorn-riffelberg-now": {"title": "File:3818 - Riffelberg - Matterhorn viewed from Gornergratbahn.JPG"},
    "eiger-wengernalp": {"title": "File:Wengern Alp, Monch and Eiger, Bernese Oberland, Switzerland-LCCN2001701270.jpg", "author": "Photoglob Co."},
    "eiger-station-gletscher": {"title": "File:SBB Historic - F VARIA 00002 052 Jungfraubahn Station Eigergletscher.tiff", "author": "SBB Historic"},
    "eiger-station-wand": {"title": "File:SBB Historic - F VARIA 00002 061 Jungfraubahn Station Eigerwand.tiff", "author": "SBB Historic"},
    "eiger-mittellegi-1921": {"title": "File:Erstbesteiger Mittellegigrat Brawand Maki Steuri Amatter 1921.jpg", "author": "Unknown photographer"},
    "eiger-mittellegi-now": {"title": "File:Arête de Mittellegi - img 35668.jpg"},
    "eiger-maki-1925": {"title": "File:Aritsune Maki & other Jap(anese) alpinists LCCN2014718564.jpg", "author": "Bain News Service"},
    "eiger-nordwand-1919": {"title": "File:ETH-BIB-Eiger, Eiger Nordwand, Schreckhorn v. N. W. aus 3800 m-Inlandflüge-LBS MH01-000288.tif", "author": "Walter Mittelholzer"},
    "eiger-heckmair-route": {"title": "File:Heckmair-Route.jpg", "author": "Kauk0r, after Terra3"},
    "eiger-rockfall-2006": {"title": "File:Eiger Felsabbruch20060721.JPG", "author": "Hadi"},
    "eiger-express": {"title": "File:Eiger Express neben Eiger.jpg"},
    "eiger-scheidegg-photochrom": {"title": "File:Scheidegg, Mount Eiger and Mönch, Bernese Oberland, Switzerland-LCCN2001702407.jpg", "author": "Photoglob Co."},
    "eiger-scheidegg-now": {"title": "File:Eiger und Mönch IMG 9989.jpg"},

}


def fetch(req: urllib.request.Request) -> bytes:
    """GET with backoff: Commons answers 429 when asked too often."""
    for attempt in range(6):
        try:
            return urllib.request.urlopen(req).read()
        except urllib.error.HTTPError as e:
            if e.code != 429 or attempt == 5:
                raise
            time.sleep(10 * (attempt + 1))
        except urllib.error.URLError:
            if attempt == 5:
                raise
            time.sleep(5 * (attempt + 1))
    raise RuntimeError("unreachable")


def info(title: str, key: str) -> dict:
    cached = CACHE / f"{key}.json"
    if cached.exists():
        return json.loads(cached.read_text())
    q = urllib.parse.urlencode({"action": "query", "format": "json", "titles": title, "prop": "imageinfo",
                                "iiprop": "url|extmetadata", "iiurlwidth": WIDTH,
                                "iiextmetadatafilter": "LicenseShortName|Artist"})
    req = urllib.request.Request(f"{API}?{q}", headers={"User-Agent": USER_AGENT})
    page = next(iter(json.loads(fetch(req))["query"]["pages"].values()))
    ii = page["imageinfo"][0]
    meta = ii["extmetadata"]
    artist = re.sub(r"<[^>]+>", "", meta.get("Artist", {}).get("value", "")).strip()
    out = {"thumb": ii.get("thumburl") or ii["url"], "page": ii["descriptionurl"],
           "license": meta["LicenseShortName"]["value"], "author": " ".join(artist.split())}
    CACHE.mkdir(parents=True, exist_ok=True)
    cached.write_text(json.dumps(out, ensure_ascii=False))
    return out


def build(key: str, spec: dict) -> dict:
    meta = info(spec["title"], key)
    raw = CACHE / f"{key}.img"
    if not raw.exists():
        raw.write_bytes(fetch(urllib.request.Request(meta["thumb"], headers={"User-Agent": USER_AGENT})))
        time.sleep(1)
    img = Image.open(io.BytesIO(raw.read_bytes())).convert("RGB")
    img.thumbnail((MAX_SIDE, MAX_SIDE), Image.LANCZOS)
    OUT.mkdir(parents=True, exist_ok=True)
    out = OUT / f"{key}.jpg"
    img.save(out, "JPEG", quality=JPEG_QUALITY, optimize=True, progressive=True)
    author = spec.get("author") or meta["author"] or "Unknown"
    print(f"{key}: {img.width}x{img.height}, {out.stat().st_size // 1024} KB  {meta['license']}, {author}")
    return {"asset": f"images/history/{out.name}", "author": author, "license": meta["license"], "url": meta["page"]}


def main() -> None:
    credits = {key: build(key, spec) for key, spec in PICTURES.items()}
    CREDITS.parent.mkdir(parents=True, exist_ok=True)
    CREDITS.write_text(json.dumps(credits, indent=2, ensure_ascii=False) + "\n")


if __name__ == "__main__":
    main()
