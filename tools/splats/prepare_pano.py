"""Prepare a place panorama for the 360-degree SHARP pipeline: a 2:1 equirectangular JPEG, filled to a full sphere.

A full sphere (2:1) is resized as is. A 360-degree strip (wider than 2:1) covers the whole horizon
but only a band of latitudes (--horizon says where the horizon is in it); the sky above and the ground below it are
continued with the same pull-push fill as the surround domes (dome.py), so the depth model sees a
plausible full sphere.

    uv run --project tools/splats python tools/splats/prepare_pano.py <hike> <commons-title> [--width 6144] [--horizon 0.5]

Downloads the file from Wikimedia Commons, writes assets-src/raw/worlds/<hike>/pano.jpg and
credit.json ({title, author, license, url}) for place_world.py.
"""

from __future__ import annotations

import argparse
import json
import sys
import urllib.parse
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter

sys.path.insert(0, str(Path(__file__).resolve().parent))
import commons  # noqa: E402
from dome import pull_push  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "assets-src/raw/worlds"
Image.MAX_IMAGE_PIXELS = None


def to_sphere(img: Image.Image, width: int, horizon: float) -> Image.Image:
    w, h = img.size
    height = width // 2
    if abs(w / h - 2.0) < 0.06:
        return img.convert("RGB").resize((width, height), Image.LANCZOS)
    # A strip spans 360 degrees across, so its rows span 360 * h / w degrees of latitude.
    band = round(width * h / w)
    strip = np.asarray(img.convert("RGB").resize((width, band), Image.LANCZOS), np.float32) / 255
    col = np.zeros((height, width, 3), np.float32)
    alpha = np.zeros((height, width), np.float32)
    top = int(round(height / 2 - band * horizon))  # the strip's horizon row lands on the equator
    col[top:top + band] = strip
    feather = max(8, band // 40)
    ramp = np.clip(np.minimum(np.arange(band), band - 1 - np.arange(band)) / feather, 0, 1)
    alpha[top:top + band] = ramp[:, None]
    filled = pull_push(col, alpha)
    soft = np.asarray(Image.fromarray((np.clip(filled, 0, 1) * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(8)), np.float32) / 255
    out = filled * alpha[..., None] + soft * (1 - alpha[..., None])
    return Image.fromarray((np.clip(out, 0, 1) * 255).astype(np.uint8))


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("hike")
    ap.add_argument("title", help='Commons file title, e.g. "File:Säntis panosphere 20210812.jpg"')
    ap.add_argument("--width", type=int, default=6144)
    ap.add_argument("--horizon", type=float, default=0.5, help="strip only: where the horizon sits in the strip (0 top .. 1 bottom)")
    args = ap.parse_args()

    info = commons.file_info(args.title)
    if not commons.licence_ok(info):
        sys.exit(f"licence not usable: {info['license']}")
    folder = OUT / args.hike
    raw = folder / ("source" + Path(urllib.parse.urlparse(info["url"]).path).suffix.lower())
    if not raw.exists():
        commons.download(info["url"], raw)
    pano = to_sphere(Image.open(raw), args.width, args.horizon)
    pano.save(folder / "pano.jpg", quality=92)
    pano.resize((1024, 512)).save(folder / "pano-preview.jpg", quality=85)
    credit = {"title": info["title"], "author": info["author"], "license": info["license"], "url": info["pageUrl"]}
    (folder / "credit.json").write_text(json.dumps(credit, indent=1, ensure_ascii=False) + "\n")
    print(f"{args.hike}: {info['width']}x{info['height']} -> {pano.size[0]}x{pano.size[1]}  {credit['license']}, {credit['author']}")


if __name__ == "__main__":
    main()
