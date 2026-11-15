"""Gaussian-splat array operations: PLY/SPZ I/O, pruning, far-field compression, merging to a budget.

Arrays (`Splats`): pos (N,3) float32, cov (N,3,3) float32 world covariances, alpha (N,) opacity in
0..1, dc (N,3) SH degree-0 colour coefficients (sRGB). Covariances instead of scale+rotation keep
transforms and merges simple; they are converted back with an eigen-decomposition on write.
"""

from __future__ import annotations

import gzip
import os
import shutil
import subprocess
import tempfile
from dataclasses import dataclass
from pathlib import Path

import numpy as np

SH_C0 = 0.28209479177387814
# SPZ (v3) is a gzip stream; zopfli writes the same bytes ~4% smaller than spz's own zlib.
ZOPFLI = os.environ.get("ZOPFLI") or shutil.which("zopfli")  # brew install zopfli
ZOPFLI_ITERATIONS = 15


@dataclass
class Splats:
    pos: np.ndarray
    cov: np.ndarray
    alpha: np.ndarray
    dc: np.ndarray

    def __len__(self) -> int:
        return len(self.alpha)

    def subset(self, keep: np.ndarray) -> "Splats":
        return Splats(self.pos[keep], self.cov[keep], self.alpha[keep], self.dc[keep])

    def rgb(self) -> np.ndarray:
        return np.clip(0.5 + SH_C0 * self.dc, 0.0, 1.0)


# ------------------------------------------------------------------------------- quaternion helpers
def quat_to_mat(q: np.ndarray) -> np.ndarray:
    """(N,4) w x y z -> (N,3,3)."""
    q = q / np.linalg.norm(q, axis=1, keepdims=True)
    w, x, y, z = q.T
    return np.stack([
        np.stack([1 - 2 * (y * y + z * z), 2 * (x * y - w * z), 2 * (x * z + w * y)], -1),
        np.stack([2 * (x * y + w * z), 1 - 2 * (x * x + z * z), 2 * (y * z - w * x)], -1),
        np.stack([2 * (x * z - w * y), 2 * (y * z + w * x), 1 - 2 * (x * x + y * y)], -1),
    ], 1)


def mat_to_quat(m: np.ndarray) -> np.ndarray:
    """(N,3,3) proper rotations -> (N,4) w x y z (robust branch per element)."""
    n = len(m)
    q = np.empty((n, 4), dtype=np.float64)
    tr = m[:, 0, 0] + m[:, 1, 1] + m[:, 2, 2]
    c0 = tr > 0
    c1 = ~c0 & (m[:, 0, 0] >= m[:, 1, 1]) & (m[:, 0, 0] >= m[:, 2, 2])
    c2 = ~c0 & ~c1 & (m[:, 1, 1] >= m[:, 2, 2])
    c3 = ~c0 & ~c1 & ~c2
    s = np.sqrt(np.maximum(tr[c0] + 1.0, 1e-12)) * 2
    q[c0] = np.stack([0.25 * s, (m[c0, 2, 1] - m[c0, 1, 2]) / s, (m[c0, 0, 2] - m[c0, 2, 0]) / s,
                      (m[c0, 1, 0] - m[c0, 0, 1]) / s], -1)
    s = np.sqrt(np.maximum(1.0 + m[c1, 0, 0] - m[c1, 1, 1] - m[c1, 2, 2], 1e-12)) * 2
    q[c1] = np.stack([(m[c1, 2, 1] - m[c1, 1, 2]) / s, 0.25 * s, (m[c1, 0, 1] + m[c1, 1, 0]) / s,
                      (m[c1, 0, 2] + m[c1, 2, 0]) / s], -1)
    s = np.sqrt(np.maximum(1.0 + m[c2, 1, 1] - m[c2, 0, 0] - m[c2, 2, 2], 1e-12)) * 2
    q[c2] = np.stack([(m[c2, 0, 2] - m[c2, 2, 0]) / s, (m[c2, 0, 1] + m[c2, 1, 0]) / s, 0.25 * s,
                      (m[c2, 1, 2] + m[c2, 2, 1]) / s], -1)
    s = np.sqrt(np.maximum(1.0 + m[c3, 2, 2] - m[c3, 0, 0] - m[c3, 1, 1], 1e-12)) * 2
    q[c3] = np.stack([(m[c3, 1, 0] - m[c3, 0, 1]) / s, (m[c3, 0, 2] + m[c3, 2, 0]) / s,
                      (m[c3, 1, 2] + m[c3, 2, 1]) / s, 0.25 * s], -1)
    q /= np.linalg.norm(q, axis=1, keepdims=True)
    return q


def cov_from_scale_rot(log_scale: np.ndarray, quat_wxyz: np.ndarray) -> np.ndarray:
    r = quat_to_mat(quat_wxyz.astype(np.float64))
    s2 = np.exp(2.0 * log_scale.astype(np.float64))
    return np.einsum("nij,nj,nkj->nik", r, s2, r).astype(np.float32)


def scale_rot_from_cov(cov: np.ndarray, min_scale: float = 1e-7) -> tuple[np.ndarray, np.ndarray]:
    """(N,3,3) -> log scales (N,3) and quaternions (N,4) w x y z."""
    evals, evecs = np.linalg.eigh(cov.astype(np.float64))
    det = np.linalg.det(evecs)
    evecs[det < 0, :, 2] *= -1.0  # make proper rotations
    scales = np.sqrt(np.maximum(evals, min_scale ** 2))
    return np.log(scales).astype(np.float32), mat_to_quat(evecs).astype(np.float32)


# ------------------------------------------------------------------------------------------- I/O
def load_ply(path: Path) -> tuple[Splats, dict]:
    from plyfile import PlyData

    ply = PlyData.read(str(path))
    v = ply["vertex"].data
    pos = np.stack([v["x"], v["y"], v["z"]], -1).astype(np.float32)
    dc = np.stack([v["f_dc_0"], v["f_dc_1"], v["f_dc_2"]], -1).astype(np.float32)
    alpha = (1.0 / (1.0 + np.exp(-v["opacity"].astype(np.float64)))).astype(np.float32)
    log_scale = np.stack([v["scale_0"], v["scale_1"], v["scale_2"]], -1)
    quat = np.stack([v["rot_0"], v["rot_1"], v["rot_2"], v["rot_3"]], -1)
    extra = {}
    names = {e.name for e in ply.elements}
    if "intrinsic" in names:
        extra["intrinsic"] = np.asarray(ply["intrinsic"].data["intrinsic"], dtype=np.float64).reshape(3, 3)
    if "image_size" in names:
        extra["image_size"] = [int(x) for x in ply["image_size"].data["image_size"]]
    ok = np.isfinite(pos).all(1) & np.isfinite(dc).all(1) & np.isfinite(alpha) & np.isfinite(log_scale).all(1)
    s = Splats(pos, cov_from_scale_rot(log_scale, quat), alpha, dc)
    return s.subset(ok), extra


def to_spz_cloud(s: Splats):
    import spz

    log_scale, quat = scale_rot_from_cov(s.cov)
    a = np.clip(s.alpha.astype(np.float64), 1e-6, 1 - 1e-6)
    cloud = spz.GaussianCloud()
    cloud.sh_degree = 0
    cloud.antialiased = False  # SHARP renders with gsplat "classic" mode
    cloud.positions = s.pos.astype(np.float32).reshape(-1)
    cloud.scales = log_scale.reshape(-1)
    cloud.rotations = quat[:, [1, 2, 3, 0]].astype(np.float32).reshape(-1)  # spz: x y z w
    cloud.alphas = np.log(a / (1 - a)).astype(np.float32)
    cloud.colors = s.dc.astype(np.float32).reshape(-1)
    return cloud


def save_spz(s: Splats, path: Path, version: int = 3) -> int:
    """Write SPZ (positions already in SPZ's native RUB frame: x right, y up, z back)."""
    import spz

    opts = spz.PackOptions()
    opts.version = version
    opts.from_coord = spz.CoordinateSystem.RUB
    path.parent.mkdir(parents=True, exist_ok=True)
    if not spz.save_spz(to_spz_cloud(s), opts, str(path)):
        raise RuntimeError(f"spz.save_spz failed for {path}")
    regzip(path)
    return path.stat().st_size


def regzip(path: Path) -> None:
    """Re-deflate an SPZ's gzip stream with zopfli, in place. Lossless: the stream inflates to the
    same bytes (checked), and any gzip reader decodes it."""
    if not ZOPFLI:
        raise SystemExit("zopfli not found (brew install zopfli, or set ZOPFLI)")
    raw = gzip.decompress(path.read_bytes())
    with tempfile.TemporaryDirectory() as tmp:
        src = Path(tmp) / "spz"
        src.write_bytes(raw)
        out = subprocess.run([ZOPFLI, f"--i{ZOPFLI_ITERATIONS}", "-c", str(src)], capture_output=True,
                             check=True).stdout
    if gzip.decompress(out) != raw:
        raise RuntimeError(f"zopfli changed {path}")
    path.write_bytes(out)


def spz_bytes(s: Splats, version: int = 3) -> int:
    import spz

    opts = spz.PackOptions()
    opts.version = version
    opts.from_coord = spz.CoordinateSystem.RUB
    return len(spz.save_spz_to_buffer(to_spz_cloud(s), opts))


def load_spz(path: Path) -> Splats:
    import spz

    opts = spz.UnpackOptions()
    opts.to_coord = spz.CoordinateSystem.RUB
    c = spz.load_spz(str(path), opts)
    n = c.num_points
    pos = np.asarray(c.positions, dtype=np.float32).reshape(n, 3)
    log_scale = np.asarray(c.scales, dtype=np.float32).reshape(n, 3)
    q = np.asarray(c.rotations, dtype=np.float32).reshape(n, 4)[:, [3, 0, 1, 2]]
    alpha = 1.0 / (1.0 + np.exp(-np.asarray(c.alphas, dtype=np.float64)))
    dc = np.asarray(c.colors, dtype=np.float32).reshape(n, 3)
    return Splats(pos, cov_from_scale_rot(log_scale, q), alpha.astype(np.float32), dc)


# ------------------------------------------------------------------------------------ operations
def max_sigma(s: Splats) -> np.ndarray:
    return np.sqrt(np.maximum(np.linalg.eigvalsh(s.cov.astype(np.float64))[:, -1], 0.0)).astype(np.float32)


def compress_far(s: Splats, d0: float, d_max: float) -> Splats:
    """Pull Gaussians beyond distance d0 (from the camera at the origin) radially towards the camera
    so none is further than d_max. Positions move along their camera ray and covariances scale by the
    same factor, so the picture from the original camera is unchanged; bounds stay finite."""
    d = np.linalg.norm(s.pos, axis=1).astype(np.float64)
    far = d > d0
    dn = d.copy()
    span = d_max - d0
    dn[far] = d0 + span * np.tanh((d[far] - d0) / span)  # smooth, monotonic, < d_max
    k = (dn / np.maximum(d, 1e-9)).astype(np.float32)
    return Splats(s.pos * k[:, None], s.cov * (k * k)[:, None, None], s.alpha, s.dc)


def remap_depth(s: Splats, d_near: float, power: float, d_max: float | None) -> tuple[Splats, dict]:
    """Bas-relief depth remap around the camera at the origin.

    Distances beyond d_near become d_near * (d / d_near) ** power (power < 1 flattens the
    background towards the foreground), then are soft-capped below d_max (tanh). Positions move
    along their camera ray and covariances scale by the same factor, so the image from the
    original camera is unchanged; parallax from other viewpoints is reduced for far content and
    the bounds stay finite (sky at "infinity" becomes a backdrop)."""
    d = np.linalg.norm(s.pos, axis=1).astype(np.float64)
    dn = d.copy()
    far = d > d_near
    dn[far] = d_near * (d[far] / d_near) ** power
    if d_max is not None:
        knee = d_near + 0.5 * (d_max - d_near)
        over = dn > knee
        span = d_max - knee
        dn[over] = knee + span * np.tanh((dn[over] - knee) / span)
    k = (dn / np.maximum(d, 1e-9)).astype(np.float32)
    info = {"farthestBeforeM": float(d.max()), "farthestAfterM": float(dn.max())}
    return Splats(s.pos * k[:, None], s.cov * (k * k)[:, None, None], s.alpha, s.dc), info


def merge_bins(s: Splats, key: np.ndarray, spread_boost: float = 1.0, radial_keep: float = 0.5,
               alpha_gain: float = 1.0) -> Splats:
    """Moment-matched merge of all Gaussians sharing an integer key (N,) -> one per key.

    Weights are opacity x projected size, so opaque/large Gaussians dominate colour and shape;
    the merged opacity is the weighted mean opacity (coverage-preserving for tiled neighbours)."""
    uniq, inv = np.unique(key, return_inverse=True)
    m = len(uniq)
    size = np.sqrt(np.maximum(np.linalg.det(s.cov.astype(np.float64)), 1e-30)) ** (1 / 3)  # geometric mean sigma
    w = s.alpha.astype(np.float64) * size ** 2 + 1e-30
    sw = np.bincount(inv, w, m)

    def wsum(x):
        x = x.reshape(len(x), -1)
        return np.stack([np.bincount(inv, w * x[:, j], m) for j in range(x.shape[1])], -1) / sw[:, None]

    mu = wsum(s.pos.astype(np.float64))
    d = s.pos.astype(np.float64) - mu[inv]
    # moment matching, with the scatter term weighted (1 + spread_boost): plain moment matching of
    # tiled neighbours gives sigma ~0.29 x cell, which leaves see-through gaps between merged cells
    # The scatter is split into its component along the camera ray (radial, kept at radial_keep)
    # and across it (tangential, boosted): merged Gaussians stay thin along the view direction
    # instead of becoming streaks that show up when the splat is seen from the side.
    ray = mu[inv] / np.maximum(np.linalg.norm(mu[inv], axis=1, keepdims=True), 1e-9)
    d_r = np.sum(d * ray, axis=1, keepdims=True) * ray
    d_t = d - d_r
    second = s.cov.astype(np.float64).reshape(-1, 9) + \
        (1.0 + spread_boost) * np.einsum("ni,nj->nij", d_t, d_t).reshape(-1, 9) + \
        radial_keep * np.einsum("ni,nj->nij", d_r, d_r).reshape(-1, 9)
    cov = wsum(second).reshape(m, 3, 3)
    alpha = wsum(s.alpha.astype(np.float64)[:, None])[:, 0]
    # merged cells of semi-transparent Gaussians (sky, haze) lose coverage between cell centres
    # (visible as a grid); raise their opacity: 1 - (1 - a)^gain
    count = np.bincount(inv, minlength=m)
    multi = count > 1
    alpha[multi] = 1.0 - (1.0 - np.minimum(alpha[multi], 0.999)) ** alpha_gain
    dc = wsum(s.dc.astype(np.float64))
    return Splats(mu.astype(np.float32), cov.astype(np.float32), alpha.astype(np.float32), dc.astype(np.float32))


def cell_multiplier(s: Splats, near_ref: float, far_gamma: float, detail: np.ndarray | None = None,
                    detail_power: float = 0.5, max_mult: float = 8.0) -> np.ndarray:
    """Per-Gaussian merge-cell size factor: grows with distance beyond near_ref
    ((d/near_ref)^far_gamma) and shrinks where the photo has detail (detail = local contrast at the
    Gaussian's pixel, normalised to median 1: factor detail^-detail_power). Clipped to 0.5..8."""
    d = np.linalg.norm(s.pos.astype(np.float64), axis=1)
    mult = np.clip((d / near_ref) ** far_gamma, 1.0, 8.0)
    if detail is not None:
        mult = mult * np.clip(detail, 0.1, 10.0) ** (-detail_power)
    return np.clip(mult, 0.5, max_mult)


def screen_bin_keys(s: Splats, cell_rad: float, depth_step: float, mult: np.ndarray) -> np.ndarray:
    """Bin key per Gaussian in camera-ray space: angular cell (tan units) x log-depth slab, with the
    cell size scaled per Gaussian by `mult`, quantised to half octaves so neighbours share a grid.
    Positions must be in the camera frame (camera at the origin; |z| is used)."""
    p = s.pos.astype(np.float64)
    z = np.maximum(np.abs(p[:, 2]), 1e-6)
    u, v = p[:, 0] / z, p[:, 1] / z
    d = np.linalg.norm(p, axis=1)
    level = np.round(np.log2(mult) * 2).astype(np.int64)
    f = 2.0 ** (level / 2.0)
    cell = cell_rad * f
    iu = np.floor(u / cell).astype(np.int64) + (1 << 20)
    iv = np.floor(v / cell).astype(np.int64) + (1 << 20)
    idep = np.floor(np.log(d) / (depth_step * f)).astype(np.int64) + 4096
    return ((((level + 8) * (1 << 13) + idep) * (1 << 21) + iu) * (1 << 21) + iv)


def merge_to_count(s: Splats, target: int, depth_step: float, mult: np.ndarray, cell0: float,
                   spread_boost: float = 1.0, radial_keep: float = 0.5, alpha_gain: float = 1.0) -> tuple[Splats, float]:
    """Binary-search the base angular cell size so the merged count is just below target."""
    if len(s) <= target:
        return s, 0.0
    lo, hi = cell0 * 0.25, cell0 * 64
    best = None
    for _ in range(18):
        mid = np.sqrt(lo * hi)
        n = len(np.unique(screen_bin_keys(s, mid, depth_step, mult)))
        if n > target:
            lo = mid
        else:
            hi, best = mid, mid
        if hi / lo < 1.02:
            break
    cell = best if best is not None else hi
    return merge_bins(s, screen_bin_keys(s, cell, depth_step, mult), spread_boost, radial_keep, alpha_gain), cell


def detail_at(photo_path: Path, u: np.ndarray, v: np.ndarray, image_size, scale_px: float) -> np.ndarray:
    """Local contrast of the photo (gradient magnitude of luminance, smoothed over ~scale_px
    original pixels) sampled at pixel coords (u, v); normalised to median 1."""
    from PIL import Image
    from scipy import ndimage

    w0, h0 = image_size
    im = Image.open(photo_path).convert("L")
    work_w = 1024
    k = work_w / w0
    im = im.resize((work_w, int(round(h0 * k))), Image.BILINEAR)
    lum = np.asarray(im, dtype=np.float64) / 255.0
    g = np.hypot(ndimage.sobel(lum, 1), ndimage.sobel(lum, 0))
    g = ndimage.gaussian_filter(g, max(scale_px * k, 1.0))
    ui = np.clip(np.round(u * k).astype(int), 0, g.shape[1] - 1)
    vi = np.clip(np.round(v * k).astype(int), 0, g.shape[0] - 1)
    val = g[vi, ui]
    return val / max(np.median(val), 1e-9)


def weighted_quantile(x: np.ndarray, w: np.ndarray, qs) -> np.ndarray:
    o = np.argsort(x)
    cw = np.cumsum(w[o])
    cw /= cw[-1]
    return np.interp(qs, cw, x[o])
