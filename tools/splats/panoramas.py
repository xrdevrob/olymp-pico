"""Find 360-degree equirectangular panoramas on Wikimedia Commons for each destination.

    uv run --project tools/splats python tools/splats/panoramas.py

Searches several phrasings per place, keeps files that are ~2:1 (equirectangular), at least
4000 px wide and licensed for commercial use and derivatives, and writes
assets-src/raw/splats/panoramas/candidates.json plus 800 px thumbnails.
"""

from __future__ import annotations

import json
import re
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from commons import ROOT, download, get, licence_ok, strip_html  # noqa: E402

OUT = ROOT / "assets-src/raw/splats/panoramas"
MIN_WIDTH = 4000
# A candidate must mention one of these (title or description), so loose matches drop out.
KEYWORDS = {
    "matterhorn-hoernliweg": ["matterhorn", "hörnli", "hornli", "hoernli", "zermatt", "schwarzsee"],
    "eiger-trail": ["eiger", "alpiglen", "kleine scheidegg", "grindelwald"],
    "pilatus-tomlishorn": ["pilatus", "tomlishorn"],
    "rigi-kulm-kaltbad": ["rigi"],
    "saentis-tierwis": ["säntis", "saentis", "santis", "tierwis"],
    "huangshan-front-mountain": ["huangshan", "黄山", "guangming", "光明顶", "yellow mountain"],
    "taishan-red-gate": ["taishan", "mount tai", "泰山", "玉皇顶", "jade emperor"],
    "huashan-north-to-west-peak": ["huashan", "mount hua", "华山", "hua shan"],
    "emeishan-golden-summit": ["emei", "峨眉", "golden summit", "jinding", "金顶"],
    "yulong-xueshan-spruce-meadow": ["jade dragon", "yulong", "玉龙", "spruce meadow", "云杉坪"],
}
QUERIES = {
    "matterhorn-hoernliweg": ["Hörnlihütte 360", "Hörnlihütte panorama", "Hornli hut panorama", "Matterhorn spherical panorama", "Matterhorn 360 panorama", "Matterhorn equirectangular", "Zermatt 360 panorama", "Matterhorn photosphere", "Schwarzsee Zermatt panorama"],
    "eiger-trail": ["Alpiglen panorama", "Eiger trail 360", "Eiger Nordwand 360 panorama", "Kleine Scheidegg 360 panorama", "Eiger photosphere", "Grindelwald 360 panorama", "Eiger equirectangular"],
    "pilatus-tomlishorn": ["Tomlishorn panorama", "Pilatus 360 panorama", "Pilatus Kulm spherical panorama", "Pilatus photosphere", "Pilatus Kulm 360", "Pilatus equirectangular"],
    "rigi-kulm-kaltbad": ["Rigi Kaltbad panorama", "Rigi Kulm 360 panorama", "Rigi spherical panorama", "Rigi photosphere", "Rigi 360", "Rigi equirectangular"],
    "saentis-tierwis": ["Säntis 360 panorama", "Säntis Gipfel Panorama", "Säntis spherical panorama", "Säntis photosphere", "Säntis panosphere", "Saentis 360"],
    "huangshan-front-mountain": ["Huangshan 360 panorama", "Guangmingding panorama", "黄山 全景", "Huangshan spherical panorama"],
    "taishan-red-gate": ["Mount Tai 360 panorama", "Taishan panorama", "泰山 全景", "Jade Emperor Peak panorama"],
    "huashan-north-to-west-peak": ["Huashan 360 panorama", "Mount Hua panorama", "华山 全景", "Huashan West Peak panorama"],
    "emeishan-golden-summit": ["Emeishan Golden Summit panorama", "Mount Emei 360 panorama", "峨眉山 金顶 全景"],
    "yulong-xueshan-spruce-meadow": ["Jade Dragon Snow Mountain 360 panorama", "Yulong Xueshan panorama", "玉龙雪山 全景"],
}


def search(query: str, limit: int = 50) -> list[dict]:
    data = get({"action": "query", "generator": "search", "gsrsearch": f"filetype:bitmap {query}",
                "gsrnamespace": "6", "gsrlimit": str(limit), "prop": "imageinfo",
                "iiprop": "url|size|extmetadata", "iiurlwidth": "800"})
    out = []
    for page in data.get("query", {}).get("pages", []):
        ii = page["imageinfo"][0]
        meta = ii.get("extmetadata", {})
        out.append({
            "title": page["title"], "width": ii["width"], "height": ii["height"],
            "license": strip_html(meta.get("LicenseShortName", {}).get("value")),
            "author": strip_html(meta.get("Artist", {}).get("value"))[:60],
            "pageUrl": ii.get("descriptionurl"), "thumbUrl": ii.get("thumburl"),
            "description": strip_html(meta.get("ImageDescription", {}).get("value"))[:200],
        })
    return out


def equirect(info: dict) -> bool:
    return info["width"] >= MIN_WIDTH and abs(info["width"] / max(info["height"], 1) - 2.0) < 0.06


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    found: dict[str, list[dict]] = {}
    for hike, queries in QUERIES.items():
        seen, keep = set(), []
        for q in queries:
            for info in search(q):
                if info["title"] in seen:
                    continue
                seen.add(info["title"])
                text = (info["title"] + " " + info["description"]).lower()
                if equirect(info) and licence_ok(info) and any(k in text for k in KEYWORDS[hike]):
                    keep.append(info)
            time.sleep(0.5)
        for i, info in enumerate(keep):
            dest = OUT / hike / f"{i:02d}.jpg"
            if info["thumbUrl"] and not dest.exists():
                download(info["thumbUrl"], dest)
                time.sleep(0.4)
            info["thumb"] = str(dest.relative_to(ROOT))
        found[hike] = keep
        print(f"{hike}: {len(keep)} equirect of {len(seen)} results")
        for info in keep:
            print(f"   {info['width']}x{info['height']}  {info['license']:<14} {info['title']}")
    (OUT / "candidates.json").write_text(json.dumps(found, indent=1, ensure_ascii=False))


if __name__ == "__main__":
    main()
