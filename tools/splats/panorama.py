"""Panorama place scenes: a high-resolution image on a sphere around the viewer, no splat.

For places where everything is far away (a summit view, a drone shot), depth adds nothing you can
see when you move your head, so the panorama itself is the sharpest and smallest scene (see
docs/V2.md, "Splat or panorama"). The sphere is the same unlit, inward-facing mesh as the surround
domes (dome.py), at PANO_W x PANO_H, in metres, centred on the viewer.

Three sources:
    world <scene> <world-folder>   a 360-degree panorama prepared by prepare_pano.py (pano.jpg, credit.json)
    photo <scene>                  a photo scene's photo, placed at its field of view and continued
                                   into sky and ground (dome.py), for photos taken from far away
    strip <scene> --strip <File:...> <hfov> <horizon> <longitude> [--strip ...]
                                   partial (cylindrical) Commons panoramas, each spanning hfov degrees
                                   with its horizon at that fraction of its height, centred at the
                                   longitude (0 ahead, 180 behind), continued into the rest of the
                                   sphere like a photo

    uv run --project tools/splats python tools/splats/panorama.py world rigi-kulm-kaltbad-finish assets-src/raw/worlds/rigi-kulm-kaltbad
    uv run --project tools/splats python tools/splats/panorama.py photo huangshan-front-mountain-finish
    uv run --project tools/splats python tools/splats/panorama.py strip fuji-yoshida-trail-finish \
        --strip "File:Mount Fuji crater.jpg" 180 0.25 0 --strip "File:Panorama from top of Fuji.jpg" 180 0.42 180
    uv run --project tools/splats python tools/splats/panorama.py rebuild [scene ...]
                    re-encodes shipped panoramas from their sources, as their sidecars record them
    ... [--debug]   writes the sphere into the debug build only, as an A/B alternative to a splat scene

Writes app/src/main/assets/models/<scene>-pano.glb (or app/src/debug/assets/... with --debug) and,
unless --debug, the scene's sidecar assets-src/splats/<scene>.json with "format": "panorama".
"""

from __future__ import annotations

import argparse
import io
import json
import os
import subprocess
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter

sys.path.insert(0, str(Path(__file__).resolve().parent))
import commons  # noqa: E402
import dome  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
SIDECARS = ROOT / "assets-src/splats"
# 8192 px around: ~23 px per degree, about the headset's resolution (2160 px over ~105 degrees).
PANO_W, PANO_H = 8192, 4096
RADIUS_M = 600.0
# The JPEG is the smallest mozjpeg (baseline, trellis tuned for SSIM) whose SSIM and luma PSNR against
# the panorama are at least those of a standard JPEG at quality 82, the bar the historic pictures were
# matched to (tools/history_images.py). Baseline, not progressive, and full resolution: a smaller
# or WebP panorama slowed the place scene's first frame (docs/v4-notes/apk-size.md).
BAR_QUALITY = 82
MOZJPEG = Path(os.environ.get("MOZJPEG_CJPEG", "/opt/homebrew/opt/mozjpeg/bin/cjpeg"))  # brew install mozjpeg
MOZJPEG_ARGS = ["-baseline", "-tune-ssim"]
# Strips are feathered wider than photos, so neighbouring strips blend where they overlap.
STRIP_FEATHER = 0.14


def from_world(folder: Path, seam_deg: float) -> tuple[Image.Image, dict]:
    Image.MAX_IMAGE_PIXELS = None
    img = Image.open(folder / "pano.jpg").convert("RGB")
    if img.size != (PANO_W, PANO_H):
        img = img.resize((PANO_W, PANO_H), Image.LANCZOS)
    if seam_deg > 0:
        img = soften_seam(img, seam_deg)
    return img, json.loads((folder / "credit.json").read_text())


def soften_seam(img: Image.Image, deg: float) -> Image.Image:
    """Even out colour and brightness across the panorama's ends (behind the viewer) over [deg]
    degrees each side. For strips that fall short of a full circle: the missing wedge cannot be
    recovered, but each side keeps its own detail and the tonal jump at the cut disappears, so it
    reads as terrain meeting terrain rather than a line."""
    a = np.asarray(img, np.float32)
    n = int(round(PANO_W * deg / 360.0))
    edge = max(8, n // 16)
    blur = lambda x: np.asarray(Image.fromarray(np.clip(x, 0, 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(24)), np.float32)
    left_mean = blur(np.repeat(a[:, :edge].mean(1, keepdims=True), 2, 1))[:, :1]
    right_mean = blur(np.repeat(a[:, -edge:].mean(1, keepdims=True), 2, 1))[:, :1]
    offset = (right_mean - left_mean) / 2                       # per row, per channel
    t = (np.arange(n, dtype=np.float32) + 0.5) / n              # 0 at the seam .. 1 inside
    fade = (0.5 * (1 + np.cos(np.pi * t)))[None, :, None]       # 1 at the seam .. 0 inside
    out = a.copy()
    out[:, :n] += offset * fade
    out[:, -n:] -= offset * fade[:, ::-1]
    return Image.fromarray(np.clip(out, 0, 255).astype(np.uint8))

def from_photo(scene: str) -> tuple[Image.Image, dict, dict]:
    side = json.loads((SIDECARS / f"{scene}.json").read_text())
    # Re-runs read the photo's camera from the panorama sidecar written the first time.
    camera = side.get("panorama", {}).get("photoCamera") or side["camera"]
    hike = scene.rsplit("-", 1)[0]
    dome.PANO_W, dome.PANO_H = PANO_W, PANO_H
    photo = Image.open(dome.PHOTO_DIR / f"{hike}.jpg")
    col, alpha = dome.project_photo(photo, camera)
    pano = dome.pull_push(col, alpha)
    soft = np.asarray(Image.fromarray((np.clip(pano, 0, 1) * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(12)), np.float32) / 255
    pano = pano * alpha[..., None] + soft * (1 - alpha[..., None])
    img = Image.fromarray((np.clip(pano, 0, 1) * 255).astype(np.uint8))
    return img, side["credit"], camera


def from_strips(scene: str, strips: list[tuple[str, float, float, float]]) -> tuple[Image.Image, dict]:
    """Partial panoramas (equirectangular across, so rows span hfov * h / w degrees), each centred
    at its longitude (0 ahead, 180 behind) with its horizon on the sphere's, feathered at its edges
    and continued into the rest of the sphere (dome.py). strips: (title, hfov, horizon, longitude)."""
    Image.MAX_IMAGE_PIXELS = None
    # Weighted by each strip's feathered coverage, so overlapping strips cross-fade.
    total = np.zeros((PANO_H, PANO_W, 3), np.float32)
    weight = np.zeros((PANO_H, PANO_W), np.float32)
    credits = []
    for i, (title, hfov, horizon, lon) in enumerate(strips):
        info = commons.file_info(title)
        cache = ROOT / "assets-src/raw/worlds" / scene.rsplit("-", 1)[0] / f"strip{i}.jpg"
        if not cache.exists():
            commons.download(info["url"], cache)
        img = Image.open(cache).convert("RGB")
        sw = round(PANO_W * hfov / 360)
        sh = round(sw * img.height / img.width)
        strip = np.asarray(img.resize((sw, sh), Image.LANCZOS), np.float32) / 255
        yy, xx = np.mgrid[0:sh, 0:sw]
        edge = np.minimum.reduce([xx, sw - 1 - xx, yy, sh - 1 - yy]) / (STRIP_FEATHER * min(sw, sh))
        a = np.clip(edge, 0, 1)
        a = a * a * (3 - 2 * a)
        top = round(PANO_H / 2 - horizon * sh)
        left = round(PANO_W / 2 + lon / 360 * PANO_W - sw / 2)
        y0, y1 = max(top, 0), min(top + sh, PANO_H)
        cols = (np.arange(sw) + left) % PANO_W   # wraps round behind the viewer
        w = a[y0 - top:y1 - top]
        total[y0:y1, cols] += strip[y0 - top:y1 - top] * w[..., None]
        weight[y0:y1, cols] += w
        credits.append({"title": info["title"], "author": info["author"], "license": info["license"], "url": info["pageUrl"]})
    col = total / np.maximum(weight, 1e-6)[..., None]
    alpha = np.clip(weight, 0, 1)
    dome.PANO_W, dome.PANO_H = PANO_W, PANO_H
    pano = dome.pull_push(col, alpha)
    soft = np.asarray(Image.fromarray((np.clip(pano, 0, 1) * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(12)), np.float32) / 255
    pano = pano * alpha[..., None] + soft * (1 - alpha[..., None])
    # One credit line: the panoramas' authors and licences joined, the first one's page.
    credit = {"title": credits[0]["title"], "url": credits[0]["url"],
              "author": "; ".join(c["author"] for c in credits),
              "license": " / ".join(dict.fromkeys(c["license"] for c in credits))}
    return Image.fromarray((np.clip(pano, 0, 1) * 255).astype(np.uint8)), credit


def _luma(img: Image.Image) -> np.ndarray:
    return np.asarray(img.convert("YCbCr"), np.float32)[..., 0]


def ssim(x: np.ndarray, y: np.ndarray) -> float:
    """Mean SSIM of two luma images (Wang et al. 2004: Gaussian window, sigma 1.5)."""
    from scipy.ndimage import gaussian_filter

    c1, c2 = (0.01 * 255) ** 2, (0.03 * 255) ** 2
    f = lambda a: gaussian_filter(a, 1.5)
    mx, my = f(x), f(y)
    sxx, syy, sxy = f(x * x) - mx * mx, f(y * y) - my * my, f(x * y) - mx * my
    return float(np.mean(((2 * mx * my + c1) * (2 * sxy + c2)) / ((mx * mx + my * my + c1) * (sxx + syy + c2))))


def psnr(x: np.ndarray, y: np.ndarray) -> float:
    return float(10 * np.log10(255.0 ** 2 / max(np.mean((x - y) ** 2), 1e-12)))


def encode(img: Image.Image) -> tuple[bytes, dict]:
    """The panorama as the smallest JPEG that keeps as much as a standard JPEG at BAR_QUALITY."""
    if not MOZJPEG.exists():
        raise SystemExit(f"mozjpeg's cjpeg not found at {MOZJPEG} (brew install mozjpeg, or set MOZJPEG_CJPEG)")
    cjpeg = str(MOZJPEG)
    ref = _luma(img)
    buf = io.BytesIO()
    img.save(buf, "JPEG", quality=BAR_QUALITY, optimize=True)
    bar = Image.open(io.BytesIO(buf.getvalue()))
    bar_ssim, bar_psnr = ssim(ref, _luma(bar)), psnr(ref, _luma(bar))
    ppm = io.BytesIO()
    img.save(ppm, "PPM")

    def moz(q: int) -> tuple[bytes, float, float]:
        out = subprocess.run([cjpeg, "-quality", str(q), *MOZJPEG_ARGS], input=ppm.getvalue(),
                             capture_output=True, check=True).stdout
        d = _luma(Image.open(io.BytesIO(out)))
        return out, ssim(ref, d), psnr(ref, d)

    lo, hi, best = 30, 95, None   # SSIM and PSNR rise with quality: binary search the lowest that passes
    while lo <= hi:
        q = (lo + hi) // 2
        out, s, p = moz(q)
        if s >= bar_ssim and p >= bar_psnr:
            best, hi = (q, out, s, p), q - 1
        else:
            lo = q + 1
    if best is None:
        raise SystemExit("no mozjpeg quality reached the bar")
    q, out, s, p = best
    return out, {"encoder": "mozjpeg " + " ".join(MOZJPEG_ARGS), "quality": q, "ssim": round(s, 5),
                 "psnrY": round(p, 2), "bar": {"jpegQuality": BAR_QUALITY, "ssim": round(bar_ssim, 5),
                                               "psnrY": round(bar_psnr, 2)}}


def build_image(source: str, scene: str, folder: Path | None, seam: float, strips) -> tuple[Image.Image, dict, dict | None, list]:
    """The panorama as drawn (through the splats' tone curve), its credit, photo camera and forward."""
    forward, photo_camera = [0.0, 0.0, -1.0], None
    if source == "world":
        img, credit = from_world(folder, seam)
    elif source == "strip":
        img, credit = from_strips(scene, strips)
    else:
        img, credit, photo_camera = from_photo(scene)
        forward = photo_camera["forward"]
    # Drawn unlit like the domes, through the same tone curve (dome.match_splat).
    arr = dome.match_splat(np.asarray(img, np.float32) / 255) * 255
    img = Image.fromarray(np.clip(np.round(arr), 0, 255).astype(np.uint8))
    return img, credit, photo_camera, forward


def rebuild(scene: str) -> None:
    """Re-encodes a shipped panorama from its source, with the arguments its sidecar records."""
    side_path = SIDECARS / f"{scene}.json"
    side = json.loads(side_path.read_text())
    p = side["panorama"]
    strips = [(s["title"], s["hfovDeg"], s["horizon"], s["lonDeg"]) for s in p.get("strips", [])]
    # 360 worlds at a hike's start are kept under the scene's name, those at its finish under the hike's
    folder = ROOT / "assets-src/raw/worlds" / scene
    if not folder.exists():
        folder = folder.with_name(scene.rsplit("-", 1)[0])
    img, _, _, _ = build_image(p["source"], scene, folder, float(p.get("seamDeg", 0.0)), strips)
    jpeg, info = encode(img)
    out = ROOT / side["asset"].replace("models/", "app/src/main/assets/models/", 1)
    dome.write_glb(out, RADIUS_M, jpeg)
    side["bytes"] = out.stat().st_size
    p["jpeg"] = info
    side_path.write_text(json.dumps(side, indent=2, ensure_ascii=False) + "\n")
    print(f"{scene}: {out.stat().st_size / 1e6:.2f} MB, mozjpeg q{info['quality']} "
          f"(SSIM {info['ssim']} / bar {info['bar']['ssim']}, PSNR {info['psnrY']} / {info['bar']['psnrY']})")


def main() -> None:
    ap = argparse.ArgumentParser()
    if len(sys.argv) > 1 and sys.argv[1] == "rebuild":
        for scene in sys.argv[2:] or sorted(p.stem for p in SIDECARS.glob("*.json")
                                            if json.loads(p.read_text()).get("format") == "panorama"):
            rebuild(scene)
        return
    ap.add_argument("source", choices=["world", "photo", "strip"])
    ap.add_argument("scene", help="e.g. rigi-kulm-kaltbad-finish")
    ap.add_argument("folder", nargs="?", type=Path, help="world: the prepared panorama's folder")
    ap.add_argument("--place", default=None)
    ap.add_argument("--debug", action="store_true", help="A/B alternative in the debug build only")
    ap.add_argument("--seam", type=float, default=0.0, help="world: crossfade the panorama's ends over this many degrees")
    ap.add_argument("--strip", nargs=4, action="append", metavar=("TITLE", "HFOV", "HORIZON", "LON"),
                    help="strip: a Commons panorama, the degrees it spans, its horizon (0 top, 1 bottom) and its longitude")
    args = ap.parse_args()

    strips = [(s[0], float(s[1]), float(s[2]), float(s[3])) for s in args.strip or []]
    img, credit, photo_camera, forward = build_image(args.source, args.scene, args.folder, args.seam, strips)
    jpeg, jpeg_info = encode(img)
    base = ROOT / ("app/src/debug/assets/models" if args.debug else "app/src/main/assets/models")
    base.mkdir(parents=True, exist_ok=True)
    out = base / f"{args.scene}-pano.glb"
    dome.write_glb(out, RADIUS_M, jpeg)
    print(f"{args.scene}: {out.relative_to(ROOT)}, {out.stat().st_size / 1e6:.1f} MB")
    if args.debug:
        return

    side_path = SIDECARS / f"{args.scene}.json"
    old = json.loads(side_path.read_text()) if side_path.exists() else {}
    side = {
        "hike": args.scene.rsplit("-", 1)[0], "place": args.place or old.get("place"),
        "asset": f"models/{out.name}", "format": "panorama", "bytes": out.stat().st_size,
        "frame": "RUB (x right, y up, z back), metres; the viewer stands at the origin",
        "transform": {"scale": 1.0},
        "camera": {"position": [0.0, 0.0, 0.0], "forward": forward, "up": [0.0, 1.0, 0.0]},
        "panorama": {"widthPx": PANO_W, "radiusM": RADIUS_M, "source": args.source,
                     **({"seamDeg": args.seam} if args.seam else {}), "jpeg": jpeg_info,
                     **({"photoCamera": photo_camera} if photo_camera else {}),
                     **({"strips": [{"title": s[0], "hfovDeg": float(s[1]), "horizon": float(s[2]), "lonDeg": float(s[3])}
                                    for s in args.strip]} if args.source == "strip" else {})},
        "credit": {k: credit[k] for k in ("title", "author", "license", "url")},
    }
    side_path.write_text(json.dumps(side, indent=2, ensure_ascii=False) + "\n")


if __name__ == "__main__":
    main()
