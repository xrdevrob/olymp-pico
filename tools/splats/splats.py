"""Destination splats: one Commons photo per hike finish -> raw 3DGS (SHARP or another generator)
-> pruned, re-framed, size-budgeted SPZ in app/src/main/assets/splats/.

Run from the project root (own uv environment, separate from tools/pyproject.toml):
    uv run --project tools/splats python tools/splats/splats.py fetch   [hike-id ...]
    uv run --project tools/splats python tools/splats/splats.py predict [--generator sharp] [hike-id ...]
    uv run --project tools/splats python tools/splats/splats.py process [--budget-kb 1400] [hike-id ...]
    uv run --project tools/splats python tools/splats/splats.py render  [hike-id ...]
    uv run --project tools/splats python tools/splats/splats.py all     [hike-id ...]

Files:
    assets-src/raw/splats/photos/<hike>.jpg|.json   downloaded photo + Commons credit (gitignored)
    assets-src/raw/splats/ply/<hike>.ply|.json      raw generator output (gitignored)
    app/src/main/assets/splats/<hike>-finish.spz    app asset
    assets-src/splats/<hike>-finish.json            transform + stats sidecar (committed)
    assets-src/previews/splats/<hike>-*.png         preview renders
"""

from __future__ import annotations

import argparse
import json
import logging
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import commons  # noqa: E402
from photos import PHOTOS  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
RAW = ROOT / "assets-src/raw/splats"
PHOTO_DIR = RAW / "photos"
PLY_DIR = RAW / "ply"
SIDECAR_DIR = ROOT / "assets-src/splats"
ASSET_DIR = ROOT / "app/src/main/assets/splats"
PREVIEW_DIR = ROOT / "assets-src/previews/splats"
DOWNLOAD_MAX_BYTES = 30_000_000
DOWNLOAD_WIDTH = 3072  # thumbnail width when the original is too large


def asset_name(hike: str) -> str:
    return f"{hike}-finish.spz"


# ----------------------------------------------------------------------------------------- fetch
def fetch(hike: str, force: bool = False) -> dict:
    spec = PHOTOS[hike]
    meta_path = PHOTO_DIR / f"{hike}.json"
    img_path = PHOTO_DIR / f"{hike}.jpg"
    info = commons.file_info(spec["title"], thumb_width=DOWNLOAD_WIDTH)
    if not commons.licence_ok(info):
        raise ValueError(f"{hike}: licence {info['license']!r} not allowed")
    use_original = (info["bytes"] or 0) <= DOWNLOAD_MAX_BYTES and info["mime"] == "image/jpeg"
    url = (info["url"] if use_original else info["thumbUrl"]).split("?")[0]
    if force or not img_path.exists():
        commons.download(url, img_path)
    record = {
        "hike": hike, "place": spec["place"], "title": info["title"], "author": info["author"],
        "license": info["license"], "licenseUrl": info["licenseUrl"], "url": info["pageUrl"],
        "downloadUrl": url, "downloaded": "original" if use_original else f"{DOWNLOAD_WIDTH}px thumbnail",
        "originalSize": [info["width"], info["height"]], "description": info["description"],
        "dateTime": info["dateTime"], "camera": info["camera"],
        "focal35": spec.get("focal35") or info["focalLength35mm"],
    }
    meta_path.write_text(json.dumps(record, ensure_ascii=False, indent=1) + "\n")
    logging.info("%s: %s (%s, %s) -> %s", hike, info["title"], info["author"], info["license"], img_path.name)
    return record


# --------------------------------------------------------------------------------------- predict
def predict(hike: str, generator: str) -> dict:
    from generators import GENERATORS

    photo = json.loads((PHOTO_DIR / f"{hike}.json").read_text())
    out = PLY_DIR / f"{hike}.ply"
    focal35 = photo.get("focal35")
    result = GENERATORS[generator](PHOTO_DIR / f"{hike}.jpg", out, float(focal35) if focal35 else None)
    result["focal35"] = focal35
    (PLY_DIR / f"{hike}.json").write_text(json.dumps(result, indent=1) + "\n")
    return result


# --------------------------------------------------------------------------------------- process
DEFAULTS = {
    "alphaMin": 0.04,        # drop near-transparent Gaussians (opacity below this)
    "nearQuantile": 0.05,    # d_near = opacity-weighted distance quantile of the nearest content
    # Life-size (the viewer stands at the photo's camera): true depth, far backdrop well out.
    "depthPower": 1.0,       # distances beyond d_near -> d_near * (d/d_near)^power (1 = true depth)
    "farMaxFactor": 40.0,    # ... soft-capped below d_near * farMaxFactor (sky/far backdrop)
    "nearCropQuantile": 0.0,  # optionally drop this opacity-weighted fraction of the nearest content
    "hiddenVisibility": 0.0, # >0: drop Gaussians beyond the median distance seen less than this in the original view
    "sky": "keep",           # "keep" or "drop" (drop = remove Gaussians beyond skyQuantile distance)
    "skyQuantile": 0.97,
    "pitchDeg": 0.0,         # camera pitch to undo (positive = camera looked up), for a level horizon
    "rollDeg": 0.0,
    "budgetKB": 4000,        # SPZ size budget per splat (about 340k Gaussians)
    "spzVersion": 3,         # 3 = classic gzip SPZ (widest support); 4 = SPZ4 (zstd)
    "nearGamma": 0.5,        # merge-cell growth with distance beyond the median (favours near content)
    "detailPower": 0.5,      # merge-cell shrink where the photo has detail (smooth sky merges more)
    "depthStep": 0.06,       # log-distance slab thickness for merging
    "spreadBoost": 4.0,      # extra across-ray scatter in merged covariances (closes gaps between cells)
    "alphaGain": 1.5,        # merged opacity a -> 1-(1-a)^gain (keeps thin sky/haze from showing a grid)
    "maxCellFactor": 4.0,    # largest merge cell relative to the base cell (sky, far backdrop)
    "radialKeep": 0.3,       # fraction of along-ray scatter kept (thin merged Gaussians, fewer streaks)
    "frameMargin": 0.02,     # drop Gaussians whose centre projects this far (x image width) outside the photo
    "edgeFeather": 0.07,     # fade opacity towards the photo's border (x shorter side), so the scene blends into its dome
}


OVERRIDES: dict = {}  # --set key=value (experiments)


def feather_edges(s, f: float, w: int, h: int, feather: float):
    """Fade opacity towards the photo's border (camera frame: x right, y down, z forward)."""
    import splat_ops as so

    if feather <= 0:
        return s
    z = np.maximum(s.pos[:, 2], 1e-6)
    u, v = f * s.pos[:, 0] / z + w / 2, f * s.pos[:, 1] / z + h / 2
    edge = np.clip(np.minimum.reduce([u, w - u, v, h - v]) / (feather * min(w, h)), 0, 1)
    k = edge * edge * (3 - 2 * edge)
    return so.Splats(s.pos, s.cov, (s.alpha * k).astype(np.float32), s.dc)


def params_for(hike: str) -> dict:
    return {**DEFAULTS, **PHOTOS[hike].get("process", {}), **OVERRIDES}


def rot_x(deg: float) -> np.ndarray:
    a = np.radians(deg)
    return np.array([[1, 0, 0], [0, np.cos(a), -np.sin(a)], [0, np.sin(a), np.cos(a)]])


def rot_z(deg: float) -> np.ndarray:
    a = np.radians(deg)
    return np.array([[np.cos(a), -np.sin(a), 0], [np.sin(a), np.cos(a), 0], [0, 0, 1]])


def process(hike: str) -> dict:
    import splat_ops as so

    prm = params_for(hike)
    raw, extra = so.load_ply(PLY_DIR / f"{hike}.ply")
    gen = json.loads((PLY_DIR / f"{hike}.json").read_text())
    photo = json.loads((PHOTO_DIR / f"{hike}.json").read_text())
    n_raw = len(raw)

    # 1. prune near-transparent and degenerate Gaussians
    s = raw.subset(raw.alpha >= prm["alphaMin"])
    # SHARP also predicts Gaussians beyond the photo border (hallucinated, often dark floaters)
    w_img, h_img = gen["imageSize"]
    f = gen["focalPx"]
    z = np.maximum(s.pos[:, 2], 1e-6)
    m = prm["frameMargin"] * w_img
    u = f * s.pos[:, 0] / z + w_img / 2
    v = f * s.pos[:, 1] / z + h_img / 2
    s = s.subset((s.pos[:, 2] > 0) & (u > -m) & (u < w_img + m) & (v > -m) & (v < h_img + m))
    n_pruned = len(s)
    if prm["nearCropQuantile"]:
        # drop the nearest content (e.g. a rock at the frame edge that smears when the view turns)
        dd = np.linalg.norm(s.pos, axis=1)
        cut, = so.weighted_quantile(dd, s.alpha.astype(np.float64), [prm["nearCropQuantile"]])
        s = s.subset(dd >= cut)
        n_pruned = len(s)
    dist = np.linalg.norm(s.pos, axis=1)
    w = s.alpha.astype(np.float64)
    d_near, = so.weighted_quantile(dist, w, [prm["nearQuantile"]])

    # 2. sky / extreme background
    sky_cut = None
    if prm["sky"] == "drop":
        sky_cut, = so.weighted_quantile(dist, w, [prm["skyQuantile"]])
        keep = dist <= sky_cut
        s, dist, w = s.subset(keep), dist[keep], w[keep]

    # 2b. drop far Gaussians that are hidden behind others in the original view (SHARP's second layer
    #     in sky/background): after merging they would show through as a grid of grey blobs
    if prm["hiddenVisibility"] > 0:
        from render import render

        vis = np.zeros(len(s))
        rw = 1024
        rh = int(round(rw * h_img / w_img))
        rr = np.diag([1.0, -1.0, -1.0])
        cam_s = so.Splats(s.pos @ rr.T, np.einsum("ij,njk,lk->nil", rr, s.cov, rr).astype(np.float32), s.alpha, s.dc)
        render(cam_s, np.zeros(3), np.eye(3), f * rw / w_img, rw, rh, visibility=vis)
        median_d, = so.weighted_quantile(dist, w, [0.5])
        hidden = (vis < prm["hiddenVisibility"]) & (dist > median_d)
        s = s.subset(~hidden)
        dist, w = dist[~hidden], w[~hidden]
        n_pruned = len(s)

    # 3. bas-relief depth remap + far cap (invisible from the original camera)
    d_max = d_near * prm["farMaxFactor"]
    s, remap_info = so.remap_depth(s, d_near, prm["depthPower"], d_max)
    near_ref, = so.weighted_quantile(np.linalg.norm(s.pos, axis=1), s.alpha.astype(np.float64), [0.5])

    # 4. OpenCV camera frame -> Y-up, camera looking along -Z (RUB), optional level correction;
    #    centre the visible content and scale it to ~1 unit tall (opacity x area weighted 1-99 %)
    r = rot_z(prm["rollDeg"]) @ rot_x(prm["pitchDeg"]) @ np.diag([1.0, -1.0, -1.0])
    pos = s.pos.astype(np.float64) @ r.T
    wv = s.alpha.astype(np.float64) * np.sqrt(np.maximum(np.linalg.det(s.cov.astype(np.float64)), 1e-30)) ** (2 / 3)
    lo = np.array([so.weighted_quantile(pos[:, i], wv, [0.01])[0] for i in range(3)])
    hi = np.array([so.weighted_quantile(pos[:, i], wv, [0.99])[0] for i in range(3)])
    scale = 1.0 / (hi[1] - lo[1])
    t = -scale * (lo + hi) / 2

    def to_asset(m: so.Splats) -> so.Splats:
        p = m.pos.astype(np.float64) @ r.T * scale + t
        c = np.einsum("ij,njk,lk->nil", r, m.cov.astype(np.float64), r) * scale * scale
        return so.Splats(p.astype(np.float32), c.astype(np.float32), m.alpha, m.dc)

    # 5. merge to the size budget (binning in the camera frame), measured with the real encoder
    budget = prm["budgetKB"] * 1024
    target = int(budget / 14.0)
    cell0 = 1.0 / gen["focalPx"]
    z = np.maximum(s.pos[:, 2], 1e-6)
    detail = so.detail_at(PHOTO_DIR / f"{hike}.jpg", f * s.pos[:, 0] / z + w_img / 2,
                          f * s.pos[:, 1] / z + h_img / 2, (w_img, h_img), w_img / 300)
    mult = so.cell_multiplier(s, near_ref, prm["nearGamma"], detail, prm["detailPower"], prm["maxCellFactor"])
    for _ in range(8):
        merged, cell = so.merge_to_count(s, target, prm["depthStep"], mult, cell0,
                                         prm["spreadBoost"], prm["radialKeep"], prm["alphaGain"])
        merged = merged.subset(merged.alpha >= prm["alphaMin"] * 0.5)
        merged = feather_edges(merged, f, w_img, h_img, prm["edgeFeather"])
        final = to_asset(merged)
        size = so.spz_bytes(final, prm["spzVersion"])
        logging.info("  target %d -> %d Gaussians, %.0f KB", target, len(final), size / 1024)
        if 0.95 * budget <= size <= budget or (len(merged) >= len(s) * 0.99 and size <= budget):
            break
        target = int(target * budget / size * 0.975)

    out = ASSET_DIR / asset_name(hike)
    nbytes = so.save_spz(final, out, prm["spzVersion"])
    cam_pos = t  # the generator camera sat at the origin
    w_img, h_img = gen["imageSize"]
    f = gen["focalPx"]
    sidecar = {
        "hike": hike, "place": photo["place"],
        "asset": f"splats/{asset_name(hike)}", "format": "spz", "spzVersion": prm["spzVersion"],
        "bytes": nbytes, "shDegree": 0, "antialiased": False,
        "gaussians": {"raw": n_raw, "afterPrune": n_pruned, "final": len(final)},
        "frame": "RUB (x right, y up, z back = SPZ native); original camera looks along -Z",
        "transform": {
            "from": "generator camera frame (OpenCV: x right, y down, z forward; SHARP metres)",
            "formula": "p_asset = scale * (rotation @ p_cam) + translation",
            "rotation": np.round(r, 6).tolist(), "scale": round(float(scale), 6),
            "translation": np.round(t, 5).tolist(),
            "depthRemap": {"nearM": round(float(d_near), 2), "power": prm["depthPower"],
                           "capM": round(float(d_max), 2),
                           "farthestBeforeM": round(remap_info["farthestBeforeM"], 1),
                           "farthestAfterM": round(remap_info["farthestAfterM"], 1),
                           "note": "beyond nearM: d -> nearM*(d/nearM)^power, soft-capped below capM; "
                                   "points move along camera rays, covariances scale alike"},
            "skyCutM": None if sky_cut is None else round(float(sky_cut), 2),
        },
        "camera": {"position": np.round(cam_pos, 4).tolist(), "forward": np.round(r @ [0, 0, 1], 4).tolist(),
                   "up": np.round(r @ [0, -1, 0], 4).tolist(),
                   "verticalFovDeg": round(float(np.degrees(2 * np.arctan(h_img / 2 / f))), 2),
                   "horizontalFovDeg": round(float(np.degrees(2 * np.arctan(w_img / 2 / f))), 2)},
        "contentBounds": {"min": np.round(lo * scale + t, 4).tolist(), "max": np.round(hi * scale + t, 4).tolist(),
                          "note": "opacity-weighted 1-99 % extent"},
        "fullBounds": {"min": np.round(final.pos.min(0), 4).tolist(), "max": np.round(final.pos.max(0), 4).tolist()},
        "merge": {"cellRad": round(float(cell), 6), "nearRefM": round(float(near_ref), 2)},
        "params": prm,
        "generator": {k: gen[k] for k in ("generator", "checkpoint", "focalPx", "imageSize") if k in gen},
        "credit": {"title": photo["title"], "author": photo["author"], "license": photo["license"],
                   "url": photo["url"]},
    }
    SIDECAR_DIR.mkdir(parents=True, exist_ok=True)
    (SIDECAR_DIR / f"{hike}-finish.json").write_text(json.dumps(sidecar, ensure_ascii=False, indent=1) + "\n")
    logging.info("%s: %d raw -> %d pruned -> %d final, %.0f KB (near %.1f m, cap %.0f m)", hike, n_raw,
                 n_pruned, len(final), nbytes / 1024, d_near, d_max)
    return sidecar


# ---------------------------------------------------------------------------------------- render
PREVIEW_WIDTH = 768


def render_previews(hike: str, raw_too: bool = False) -> list[Path]:
    from PIL import Image, ImageDraw

    import splat_ops as so
    from render import render, yaw_matrix

    side = json.loads((SIDECAR_DIR / f"{hike}-finish.json").read_text())
    s = so.load_spz(ASSET_DIR / asset_name(hike))  # what the app will load
    w_img, h_img = side["generator"]["imageSize"]
    width = PREVIEW_WIDTH
    height = int(round(width * h_img / w_img))
    f = side["generator"]["focalPx"] * width / w_img
    r = np.array(side["transform"]["rotation"])
    cam_rot = r @ np.diag([1.0, -1.0, -1.0])  # camera axes (right, up, back) in the asset frame
    cam = np.array(side["camera"]["position"])
    # orbit about the asset origin (= centre of the visible content), as when the app turns the model
    pivot = np.zeros(3)
    PREVIEW_DIR.mkdir(parents=True, exist_ok=True)
    tiles = []
    paths = []
    photo = Image.open(PHOTO_DIR / f"{hike}.jpg").convert("RGB").resize((width, height))
    tiles.append(("photo", photo))
    for yaw in (0, -15, 15):
        y = yaw_matrix(yaw)
        pos = pivot + y @ (cam - pivot)
        img = render(s, pos, y @ cam_rot, f, width, height)
        im = Image.fromarray((img * 255).astype(np.uint8))
        p = PREVIEW_DIR / f"{hike}-yaw{yaw:+d}.png"
        im.save(p)
        paths.append(p)
        tiles.append((f"spz yaw {yaw:+d}", im))
    if raw_too:
        raw, _ = so.load_ply(PLY_DIR / f"{hike}.ply")
        rr = np.diag([1.0, -1.0, -1.0])
        rawt = so.Splats((raw.pos @ rr.T).astype(np.float32), np.einsum("ij,njk,lk->nil", rr, raw.cov, rr),
                         raw.alpha, raw.dc)
        img = render(rawt, np.zeros(3), rr @ rr, f, width, height)
        im = Image.fromarray((img * 255).astype(np.uint8))
        im.save(PREVIEW_DIR / f"{hike}-raw.png")
        tiles.append(("raw SHARP", im))
    cols = 2
    rows = (len(tiles) + 1) // 2
    sheet = Image.new("RGB", (cols * width, rows * height), "black")
    d = ImageDraw.Draw(sheet)
    for i, (label, im) in enumerate(tiles):
        x0, y0 = (i % cols) * width, (i // cols) * height
        sheet.paste(im, (x0, y0))
        d.text((x0 + 6, y0 + 4), f"{hike}: {label}", fill="yellow")
    sp = PREVIEW_DIR / f"{hike}-sheet.jpg"
    sheet.save(sp, quality=88)
    paths.append(sp)
    return paths


def main() -> None:
    logging.basicConfig(level=logging.INFO, format="%(message)s")
    ap = argparse.ArgumentParser()
    ap.add_argument("cmd", choices=["fetch", "predict", "process", "render", "all"])
    ap.add_argument("--raw", action="store_true", help="render: also render the raw generator PLY")
    ap.add_argument("--set", action="append", default=[], metavar="KEY=VALUE",
                    help="process: override a DEFAULTS parameter for this run (experiments)")
    ap.add_argument("hikes", nargs="*")
    ap.add_argument("--generator", default="sharp")
    ap.add_argument("--force", action="store_true")
    args = ap.parse_args()
    for kv in args.set:
        k, v = kv.split("=", 1)
        OVERRIDES[k] = json.loads(v) if v[:1] in "0123456789-[{tf\"n" else v
    hikes = args.hikes or list(PHOTOS)
    for hike in hikes:
        if args.cmd in ("fetch", "all"):
            fetch(hike, args.force)
        if args.cmd in ("predict", "all"):
            print(predict(hike, args.generator))
        if args.cmd in ("process", "all"):
            process(hike)
        if args.cmd in ("render", "all"):
            for p in render_previews(hike, args.raw):
                print(p.relative_to(ROOT))


if __name__ == "__main__":
    main()
