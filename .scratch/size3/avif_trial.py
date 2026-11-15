import io, sys, time, json
sys.path.insert(0, 'tools')
import numpy as np
from PIL import Image
from pathlib import Path
import history_images as hi
from scipy.ndimage import gaussian_filter

def planes(img):
    a = np.asarray(img.convert("YCbCr"), np.float32); return a[...,0], a[...,1], a[...,2]
def ssim(x, y):
    c1, c2 = (0.01*255)**2, (0.03*255)**2; f = lambda a: gaussian_filter(a, 1.5)
    mx, my = f(x), f(y); sxx, syy, sxy = f(x*x)-mx*mx, f(y*y)-my*my, f(x*y)-mx*my
    return float(np.mean(((2*mx*my+c1)*(2*sxy+c2))/((mx*mx+my*my+c1)*(sxx+syy+c2))))
def psnr(x, y): return float(10*np.log10(255**2/max(np.mean((x-y)**2),1e-12)))
def score(ref, img):
    r, d = planes(ref), planes(img)
    return ssim(r[0], d[0]), psnr(r[0], d[0]), min(psnr(r[1], d[1]), psnr(r[2], d[2]))

def source(key, spec):
    img = Image.open(io.BytesIO((hi.CACHE / f"{key}.img").read_bytes())).convert("RGB")
    if "crop" in spec:
        l, t, r, b = spec["crop"]; img = img.crop((round(l*img.width), round(t*img.height), round(r*img.width), round(b*img.height)))
    return img

import os
speed = int(sys.argv[1]); keys = sys.argv[2:] or list(hi.PICTURES)
ADV = json.loads(os.environ.get("ADV","{}")); NB = int(os.environ.get("NBAR","3"))
tot_old = tot_new = 0; rows = []
for key in keys:
    if not (hi.CACHE / f"{key}.img").exists(): continue
    spec = hi.PICTURES[key]; src = source(key, spec)
    shipped_path = hi.OUT / f"{key}.webp"; shipped = Image.open(shipped_path).convert("RGB")
    bar = score(src.resize(shipped.size, Image.LANCZOS), shipped)
    ref = src.copy(); ref.thumbnail((hi.MAX_W, hi.MAX_H), Image.LANCZOS)
    def enc(q):
        b = io.BytesIO()
        if os.environ.get("FMT") == "webp":
            ref.save(b, "WEBP", quality=q, method=6); out = b.getvalue()
            return out, score(ref, Image.open(io.BytesIO(out)).convert("RGB"))
        ref.save(b, "AVIF", quality=q, speed=speed, subsampling=os.environ.get("SUB","4:2:0"), advanced=ADV or None); out = b.getvalue()
        return out, score(ref, Image.open(io.BytesIO(out)).convert("RGB"))
    lo, hi_, best = 30, 98, None
    while lo <= hi_:
        q = (lo+hi_)//2; out, s = enc(q)
        if all(a >= b for a, b in list(zip(s, bar))[:NB]): best, hi_ = (q, out, s), q-1
        else: lo = q+1
    old = shipped_path.stat().st_size
    if best is None: print(key, "no quality passes"); new = old; continue
    q, out, s = best; new = len(out)
    tot_old += old; tot_new += new
    rows.append({"key": key, "q": q, "old": old, "new": new, "bar": bar, "got": s})
    print(f"{key:34s} q{q} {old/1e3:7.1f} -> {new/1e3:7.1f} KB  bar {bar[0]:.4f}/{bar[1]:.2f}/{bar[2]:.2f}  got {s[0]:.4f}/{s[1]:.2f}/{s[2]:.2f}", flush=True)
print(f"total {tot_old/1e6:.2f} -> {tot_new/1e6:.2f} MB")
json.dump(rows, open(f'.scratch/size3/avif-trial-s{speed}.json', 'w'), indent=1)
