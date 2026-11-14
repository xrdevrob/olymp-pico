"""Off-device panorama check: .scratch/size2/pano_compare.py <scene> <old.glb>
Decodes the old (q86) and new JPEG from the GLBs, rebuilds the source image with panorama.py, prints
SSIM / PSNR of each against the source and of new against old, and writes 3x crops of the two most
detailed 360 x 240 px regions (source | old | new) to .scratch/size2/pano/<scene>.jpg."""
import io, json, struct, sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw
sys.path.insert(0, "tools/splats")
import panorama as pn

def jpeg_of(path):
    b = Path(path).read_bytes(); jl = struct.unpack("<I", b[12:16])[0]
    g = json.loads(b[20:20 + jl]); bin0 = 20 + jl + 8
    bv = g["bufferViews"][g["images"][0]["bufferView"]]; o = bin0 + bv.get("byteOffset", 0)
    return Image.open(io.BytesIO(b[o:o + bv["byteLength"]])).convert("RGB")

scene, old_glb = sys.argv[1], sys.argv[2]
side = json.loads((pn.SIDECARS / f"{scene}.json").read_text()); p = side["panorama"]
folder = pn.ROOT / "assets-src/raw/worlds" / scene
if not folder.exists(): folder = folder.with_name(scene.rsplit("-", 1)[0])
strips = [(s["title"], s["hfovDeg"], s["horizon"], s["lonDeg"]) for s in p.get("strips", [])]
src, *_ = pn.build_image(p["source"], scene, folder, float(p.get("seamDeg", 0)), strips)
old, new = jpeg_of(old_glb), jpeg_of(f"app/src/main/assets/models/{scene}-pano.glb")
L = pn._luma
r, o, n = L(src), L(old), L(new)
print(f"{scene}: old vs source SSIM {pn.ssim(r, o):.4f} PSNR {pn.psnr(r, o):.2f} | new vs source SSIM {pn.ssim(r, n):.4f} "
      f"PSNR {pn.psnr(r, n):.2f} | new vs old SSIM {pn.ssim(o, n):.4f} PSNR {pn.psnr(o, n):.2f}", flush=True)
# most detailed blocks (luma variance), skipping the poles
H, W = r.shape; bw, bh = 360, 240
var = r[:H - H % bh, :W - W % bw].reshape(H // bh, bh, W // bw, bw).var(axis=(1, 3))
var[: len(var) // 4] = 0; var[-len(var) // 4:] = 0
picks = np.dstack(np.unravel_index(np.argsort(-var, axis=None)[:6:3], var.shape))[0]
rows = []
for by, bx in picks:
    box = (bx * bw, by * bh, bx * bw + bw, by * bh + bh)
    tiles = [im.crop(box).resize((bw * 3, bh * 3), Image.NEAREST) for im in (src, old, new)]
    row = Image.new("RGB", (bw * 9 + 20, bh * 3), "white")
    for i, t in enumerate(tiles): row.paste(t, (i * (bw * 3 + 10), 0))
    rows.append(row)
sheet = Image.new("RGB", (rows[0].width, sum(x.height + 10 for x in rows)), "white")
for i, x in enumerate(rows): sheet.paste(x, (0, i * (x.height + 10)))
Path(".scratch/size2/pano").mkdir(parents=True, exist_ok=True)
sheet.save(f".scratch/size2/pano/{scene}.jpg", quality=92)
