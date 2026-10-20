"""Scan Commons category trees of each destination for 360-degree panoramas (curation aid).

    uv run --project tools/splats python tools/splats/pano_scan.py

Walks each place's categories (a few levels deep) and keeps files that are 2:1 (full sphere) or
wider than 3.5:1 (360-degree strips), at least 4000 px wide, licensed for reuse. Writes
assets-src/raw/worlds/scan.json and 800 px thumbnails under assets-src/raw/worlds/scan/<hike>/.
"""

from __future__ import annotations

import json
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from commons import ROOT, download, get, licence_ok, strip_html  # noqa: E402

OUT = ROOT / "assets-src/raw/worlds"
CATEGORIES = {
    "eiger-trail": ["Category:Eiger", "Category:Alpiglen", "Category:Eiger Trail", "Category:Kleine Scheidegg"],
    "pilatus-tomlishorn": ["Category:Pilatus (mountain)", "Category:Tomlishorn", "Category:Pilatus Kulm"],
    "rigi-kulm-kaltbad": ["Category:Rigi", "Category:Rigi Kaltbad", "Category:Rigi Kulm"],
    "huangshan-front-mountain": ["Category:Huangshan", "Category:Guangmingding"],
    "taishan-red-gate": ["Category:Mount Tai", "Category:Jade Emperor Peak (Mount Tai)"],
    "huashan-north-to-west-peak": ["Category:Mount Hua", "Category:West Peak (Mount Hua)"],
    "emeishan-golden-summit": ["Category:Mount Emei", "Category:Golden Summit (Mount Emei)"],
    "yulong-xueshan-spruce-meadow": ["Category:Jade Dragon Snow Mountain", "Category:Yunshanping"],
    "matterhorn-hoernliweg": ["Category:Hörnlihütte", "Category:Hörnligrat", "Category:Schwarzsee (Zermatt)"],
}
DEPTH = 3
MIN_WIDTH = 4000


def walk(cat: str, depth: int, seen: set[str]) -> list[dict]:
    if cat in seen or depth < 0:
        return []
    seen.add(cat)
    found, cont = [], {}
    while True:
        d = get({"action": "query", "generator": "categorymembers", "gcmtitle": cat, "gcmlimit": "200",
                 "gcmtype": "file|subcat", "prop": "imageinfo", "iiprop": "size", **cont})
        for p in d.get("query", {}).get("pages", []):
            if p.get("ns") == 14:
                found += walk(p["title"], depth - 1, seen)
            elif p.get("imageinfo"):
                ii = p["imageinfo"][0]
                w, h = ii.get("width", 0), max(ii.get("height", 1), 1)
                ratio = w / h
                if w >= MIN_WIDTH and (abs(ratio - 2) < 0.06 or ratio > 3.5):
                    found.append({"title": p["title"], "width": w, "height": h, "kind": "sphere" if ratio < 2.1 else "strip"})
        if "continue" not in d:
            return found
        cont = {k: v for k, v in d["continue"].items() if k != "continue"}
        time.sleep(0.2)


def details(title: str) -> dict:
    p = get({"action": "query", "titles": title, "prop": "imageinfo", "iiprop": "url|extmetadata", "iiurlwidth": "800"})["query"]["pages"][0]
    ii = p["imageinfo"][0]
    meta = ii.get("extmetadata", {})
    return {"license": strip_html(meta.get("LicenseShortName", {}).get("value")), "author": strip_html(meta.get("Artist", {}).get("value"))[:60],
            "thumbUrl": ii.get("thumburl"), "pageUrl": ii.get("descriptionurl"),
            "description": strip_html(meta.get("ImageDescription", {}).get("value"))[:160]}


def main() -> None:
    result = {}
    for hike, cats in CATEGORIES.items():
        seen: set[str] = set()
        files = {f["title"]: f for c in cats for f in walk(c, DEPTH, seen)}
        keep = []
        for f in sorted(files.values(), key=lambda f: (f["kind"] != "sphere", -f["width"])):
            f.update(details(f["title"]))
            if not licence_ok(f):
                continue
            dest = OUT / "scan" / hike / f"{len(keep):02d}.jpg"
            if f["thumbUrl"] and not dest.exists():
                download(f["thumbUrl"], dest)
            f["thumb"] = str(dest.relative_to(ROOT))
            keep.append(f)
            time.sleep(0.2)
        result[hike] = keep
        print(f"{hike}: {len(seen)} categories, {len(keep)} panoramas")
        for f in keep[:12]:
            print(f"   {f['kind']:<6} {f['width']}x{f['height']}  {f['license']:<13} {f['title'][5:]}")
    (OUT / "scan.json").write_text(json.dumps(result, indent=1, ensure_ascii=False))


if __name__ == "__main__":
    main()
