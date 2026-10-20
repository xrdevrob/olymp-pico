"""Wikimedia Commons API helpers: search candidate photos, read licence metadata, download files.

Search (curation aid; prints candidates with size and licence, and saves 640 px thumbnails to look at):
    uv run --project tools/splats python tools/splats/commons.py search "Hörnlihütte Matterhorn" [--limit 20]

The chosen photo per hike is pinned in photos.py and downloaded by `splats.py fetch`.
"""

from __future__ import annotations

import argparse
import html
import json
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

API = "https://commons.wikimedia.org/w/api.php"
USER_AGENT = "OlympForPICO-asset-pipeline/0.1 (offline splat build; contact via project maintainer)"
# Licences that allow commercial use and derivatives.
ALLOWED = re.compile(r"^(cc0|public domain|pd\b|cc by(-sa)? \d|cc by(-sa)? \d\.\d|cc-by(-sa)?-\d)", re.I)

ROOT = Path(__file__).resolve().parents[2]
CANDIDATES = ROOT / "assets-src/raw/splats/candidates"


def get(params: dict, retries: int = 6) -> dict:
    params = {**params, "format": "json", "formatversion": "2"}
    url = API + "?" + urllib.parse.urlencode(params)
    for attempt in range(retries):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
            with urllib.request.urlopen(req, timeout=60) as r:
                return json.load(r)
        except urllib.error.HTTPError as e:
            if attempt == retries - 1:
                raise
            # 429: Wikimedia rate limit; honour Retry-After (default 30 s)
            time.sleep(float(e.headers.get("Retry-After") or 30) if e.code == 429 else 2 * (attempt + 1))
        except Exception:  # noqa: BLE001
            if attempt == retries - 1:
                raise
            time.sleep(2 * (attempt + 1))
    raise RuntimeError("unreachable")


def download(url: str, dest: Path, retries: int = 4) -> Path:
    dest.parent.mkdir(parents=True, exist_ok=True)
    for attempt in range(retries):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
            with urllib.request.urlopen(req, timeout=300) as r:
                dest.write_bytes(r.read())
            return dest
        except Exception:  # noqa: BLE001
            if attempt == retries - 1:
                raise
            time.sleep(5 * (attempt + 1))
    return dest


def strip_html(text: str | None) -> str:
    if not text:
        return ""
    return html.unescape(re.sub(r"<[^>]+>", "", text)).strip()


def file_info(title: str, thumb_width: int | None = None) -> dict:
    """Licence, author, size, URLs (and EXIF focal length if Commons has it) for one File: page."""
    params = {"action": "query", "titles": title, "prop": "imageinfo",
              "iiprop": "url|size|mime|extmetadata|metadata", "iimetadataversion": "latest"}
    if thumb_width:
        params["iiurlwidth"] = str(thumb_width)
    page = get(params)["query"]["pages"][0]
    if "imageinfo" not in page:
        raise KeyError(f"no such file: {title}")
    ii = page["imageinfo"][0]
    meta = ii.get("extmetadata", {})
    exif = {m["name"]: m["value"] for m in (ii.get("metadata") or []) if isinstance(m, dict) and "name" in m}
    return {
        "title": page["title"],
        "width": ii["width"], "height": ii["height"], "bytes": ii.get("size"), "mime": ii.get("mime"),
        "url": ii["url"], "thumbUrl": ii.get("thumburl"), "pageUrl": ii["descriptionurl"],
        "license": strip_html(meta.get("LicenseShortName", {}).get("value")),
        "licenseUrl": strip_html(meta.get("LicenseUrl", {}).get("value")) or None,
        "author": strip_html(meta.get("Artist", {}).get("value")),
        "credit": strip_html(meta.get("Credit", {}).get("value")),
        "attributionRequired": meta.get("AttributionRequired", {}).get("value"),
        "restrictions": strip_html(meta.get("Restrictions", {}).get("value")),
        "description": strip_html(meta.get("ImageDescription", {}).get("value"))[:300],
        "dateTime": strip_html(meta.get("DateTimeOriginal", {}).get("value")),
        "focalLength35mm": exif.get("FocalLengthIn35mmFilm"),
        "focalLength": exif.get("FocalLength"),
        "camera": exif.get("Model"),
    }


def licence_ok(info: dict) -> bool:
    lic = info["license"].strip()
    return bool(ALLOWED.match(lic)) and "nc" not in lic.lower().split() and "-nc" not in lic.lower() \
        and "nd" not in lic.lower().replace("-", " ").split()


def search(query: str, limit: int, min_width: int = 2000, save_thumbs: bool = True) -> list[dict]:
    data = get({"action": "query", "generator": "search", "gsrsearch": f"filetype:bitmap {query}",
                "gsrnamespace": "6", "gsrlimit": str(limit), "prop": "imageinfo",
                "iiprop": "url|size|extmetadata", "iiurlwidth": "640"})
    out = []
    for page in sorted(data.get("query", {}).get("pages", []), key=lambda p: p.get("index", 0)):
        ii = page["imageinfo"][0]
        meta = ii.get("extmetadata", {})
        info = {"title": page["title"], "width": ii["width"], "height": ii["height"],
                "license": strip_html(meta.get("LicenseShortName", {}).get("value")),
                "author": strip_html(meta.get("Artist", {}).get("value"))[:40],
                "thumbUrl": ii.get("thumburl")}
        ok = licence_ok(info) and info["width"] >= min_width and info["width"] > info["height"]
        out.append({**info, "ok": ok})
    if save_thumbs:
        slug = re.sub(r"[^\w]+", "-", query.lower()).strip("-")
        for i, info in enumerate(out):
            if info["ok"] and info["thumbUrl"]:
                dest = CANDIDATES / slug / f"{i:02d}.jpg"
                if not dest.exists():
                    download(info["thumbUrl"], dest)
                    time.sleep(0.5)
                info["thumb"] = str(dest.relative_to(ROOT))
    return out


def category(cat: str, limit: int = 200, min_width: int = 2000) -> list[dict]:
    """Bitmap files in a Commons category (non-recursive), with size and licence."""
    params = {"action": "query", "generator": "categorymembers", "gcmtitle": cat, "gcmtype": "file",
              "gcmlimit": "50", "prop": "imageinfo", "iiprop": "url|size|extmetadata", "iiurlwidth": "640"}
    pages = {}
    while len(pages) < limit:
        data = get(params)
        for page in data.get("query", {}).get("pages", []):
            if "imageinfo" in page:
                pages.setdefault(page["title"], page)
        if "continue" not in data:
            break
        params.update(data["continue"])
        time.sleep(1)
    out = []
    for page in pages.values():
        ii = page["imageinfo"][0]
        meta = ii.get("extmetadata", {})
        info = {"title": page["title"], "width": ii["width"], "height": ii["height"],
                "license": strip_html(meta.get("LicenseShortName", {}).get("value")),
                "author": strip_html(meta.get("Artist", {}).get("value"))[:40], "thumbUrl": ii.get("thumburl")}
        info["ok"] = licence_ok(info) and info["width"] >= min_width and info["width"] > info["height"]
        out.append(info)
    slug = re.sub(r"[^\w]+", "-", cat.lower()).strip("-")
    for i, info in enumerate(out):
        if info["ok"] and info["thumbUrl"]:
            dest = CANDIDATES / slug / f"{i:02d}.jpg"
            if not dest.exists():
                download(info["thumbUrl"], dest)
                time.sleep(0.5)
            info["thumb"] = str(dest.relative_to(ROOT))
    return out


def main() -> None:
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest="cmd", required=True)
    s = sub.add_parser("search")
    s.add_argument("query")
    s.add_argument("--limit", type=int, default=20)
    s.add_argument("--min-width", type=int, default=2000)
    c = sub.add_parser("category")
    c.add_argument("category")
    c.add_argument("--min-width", type=int, default=2000)
    i = sub.add_parser("info")
    i.add_argument("title")
    args = ap.parse_args()
    if args.cmd in ("search", "category"):
        found = search(args.query, args.limit, args.min_width) if args.cmd == "search" \
            else category(args.category, min_width=args.min_width)
        for n, c in enumerate(found):
            flag = "OK " if c["ok"] else "-- "
            print(f"{flag}{n:02d} {c['width']}x{c['height']} [{c['license']}] {c['author']} | {c['title']}"
                  + (f"  -> {c['thumb']}" if c.get("thumb") else ""))
    else:
        json.dump(file_info(args.title), sys.stdout, indent=1, ensure_ascii=False)
        print()


if __name__ == "__main__":
    main()
