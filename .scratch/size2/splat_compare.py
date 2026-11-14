"""Off-device splat check: .scratch/size2/splat_compare.py <reference.spz> <outdir> <name=candidate.spz> ...
Renders each splat with tools/splats/render.py from four views at 45 degrees (768 px, ~17 px per
degree, close to the headset's ~20) and prints SSIM / PSNR of each candidate against the reference.
Writes <outdir>/<view>-<name>.png (reference renders cached as <view>-reference.png)."""
import sys
from pathlib import Path
import numpy as np
from PIL import Image
sys.path.insert(0, "tools/splats")
import render as r, splat_ops as so, panorama as pn

N, FOV = 768, 45.0
F = N / 2 / np.tan(np.radians(FOV / 2))
def look(yaw_deg, pitch_deg):
    """Camera-to-world rotation looking along yaw (0 = -z, 90 = -x) and pitch (down negative)."""
    y, p = np.radians(yaw_deg), np.radians(pitch_deg)
    fwd = np.array([-np.sin(y) * np.cos(p), np.sin(p), -np.cos(y) * np.cos(p)])
    right = np.cross(fwd, [0, 1, 0]); right /= np.linalg.norm(right)
    up = np.cross(right, fwd)
    return np.stack([right, up, -fwd], 1)
VIEWS = {"gate": ((0, 0, 0), look(90, 8)), "gate-step": ((0, 0, 0.3), look(90, 8)),
         "foliage-low": ((0, -0.2, 0), look(140, -25)), "right": ((0, 0, 0), look(20, 0))}
ref_path, out = Path(sys.argv[1]), Path(sys.argv[2]); out.mkdir(parents=True, exist_ok=True)
def draw(s, view):
    eye, rot = VIEWS[view]
    return (r.render(s, eye, rot, F, N, N, chunk=4000, max_radius=160) * 255).round().astype(np.uint8)
ref = None
for view in VIEWS:
    p = out / f"{view}-reference.png"
    if not p.exists():
        ref = ref or so.load_spz(ref_path); Image.fromarray(draw(ref, view)).save(p)
for arg in sys.argv[3:]:
    name, path = arg.split("=", 1); s = so.load_spz(Path(path)); line = []
    for view in VIEWS:
        p = out / f"{view}-{name}.png"
        if not p.exists(): Image.fromarray(draw(s, view)).save(p)
        a, b = Image.open(out / f"{view}-reference.png"), Image.open(p)
        line.append(f"{view} {pn.ssim(pn._luma(a), pn._luma(b)):.4f}/{pn.psnr(np.asarray(a, np.float32), np.asarray(b, np.float32)):.1f}")
    print(f"{name:14s} {len(s):>8d}  " + "  ".join(line), flush=True)
