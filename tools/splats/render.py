"""Small CPU EWA splat renderer (numpy) for previews: 3DGS "classic" mode, SH degree 0.

Camera convention: positions in RUB (x right, y up, z back); the camera looks along -Z of its own
frame. Gaussians are depth-sorted and composited front to back in depth-ordered chunks, so the
result is exact alpha blending (like gsplat/3DGS, without tile-level approximations).
"""

from __future__ import annotations

import numpy as np

from splat_ops import Splats


def yaw_matrix(deg: float) -> np.ndarray:
    a = np.radians(deg)
    return np.array([[np.cos(a), 0, np.sin(a)], [0, 1, 0], [-np.sin(a), 0, np.cos(a)]])


def render(s: Splats, cam_pos, cam_rot: np.ndarray, focal_px: float, width: int, height: int,
           background=(0.12, 0.13, 0.15), chunk: int = 40000, max_radius: int = 200,
           eps2d: float = 0.3, visibility: np.ndarray | None = None) -> np.ndarray:
    """cam_rot: 3x3 camera-to-world rotation (columns = camera right, up, back in world).
    Returns (H, W, 3) float image in 0..1. If `visibility` (len N array) is given, it receives each
    Gaussian's mean transmittance over its footprint (sum T*a / sum a; 1 = unoccluded, 0 = hidden)."""
    w2c = cam_rot.T
    p = (s.pos.astype(np.float64) - np.asarray(cam_pos, dtype=np.float64)) @ w2c.T
    # to OpenCV-style camera: x right, y down, z forward
    x, y, z = p[:, 0], -p[:, 1], -p[:, 2]
    vis = z > 1e-3
    flip = np.diag([1.0, -1.0, -1.0])
    rc = flip @ w2c
    idx = np.nonzero(vis)[0]
    x, y, z = x[idx], y[idx], z[idx]
    cov = np.einsum("ij,njk,lk->nil", rc, s.cov[idx].astype(np.float64), rc)
    cx, cy = (width - 1) / 2.0, (height - 1) / 2.0
    u = focal_px * x / z + cx
    v = focal_px * y / z + cy
    # Jacobian of the perspective projection
    j = np.zeros((len(idx), 2, 3))
    j[:, 0, 0] = focal_px / z
    j[:, 0, 2] = -focal_px * x / (z * z)
    j[:, 1, 1] = focal_px / z
    j[:, 1, 2] = -focal_px * y / (z * z)
    c2 = np.einsum("nij,njk,nlk->nil", j, cov, j)
    c2[:, 0, 0] += eps2d
    c2[:, 1, 1] += eps2d
    det = c2[:, 0, 0] * c2[:, 1, 1] - c2[:, 0, 1] ** 2
    ok = det > 1e-12
    mid = 0.5 * (c2[:, 0, 0] + c2[:, 1, 1])
    lam = mid + np.sqrt(np.maximum(mid * mid - det, 0.0))
    rad = np.ceil(3.0 * np.sqrt(lam))
    ok &= (u + rad >= 0) & (u - rad < width) & (v + rad >= 0) & (v - rad < height)
    alpha0 = s.alpha[idx].astype(np.float64)
    ok &= alpha0 > 1.0 / 255
    sel = np.nonzero(ok)[0]
    order = sel[np.argsort(z[sel], kind="stable")]
    inv = np.stack([c2[:, 1, 1], -c2[:, 0, 1], c2[:, 0, 0]], -1) / det[:, None]
    rgb = s.rgb()[idx].astype(np.float64)
    rad = np.minimum(rad, max_radius).astype(np.int64)

    img = np.zeros((height * width, 3))
    vis_sum = np.zeros(len(idx))
    vis_den = np.zeros(len(idx))
    trans = np.ones(height * width)
    for start in range(0, len(order), chunk):
        g = order[start:start + chunk]
        # expand each Gaussian to its pixel footprint, grouped by radius to vectorise
        pix_l, gid_l, a_l = [], [], []
        for r in np.unique(rad[g]):
            gr = g[rad[g] == r]
            off = np.arange(-r, r + 1)
            ox, oy = np.meshgrid(off, off)
            ox, oy = ox.ravel(), oy.ravel()
            px = np.round(u[gr])[:, None] + ox[None]
            py = np.round(v[gr])[:, None] + oy[None]
            dx = px - u[gr][:, None]
            dy = py - v[gr][:, None]
            pw = inv[gr]
            power = -0.5 * (pw[:, 0:1] * dx * dx + 2 * pw[:, 1:2] * dx * dy + pw[:, 2:3] * dy * dy)
            a = np.minimum(0.99, alpha0[gr][:, None] * np.exp(np.minimum(power, 0.0)))
            m = (a >= 1.0 / 255) & (px >= 0) & (px < width) & (py >= 0) & (py < height)
            pix_l.append((py[m] * width + px[m]).astype(np.int64))
            gid_l.append(np.broadcast_to(gr[:, None], m.shape)[m])
            a_l.append(a[m])
        if not pix_l:
            continue
        pix = np.concatenate(pix_l)
        if len(pix) == 0:  # every footprint in this chunk fell off-screen or below 1/255
            continue
        gid = np.concatenate(gid_l)
        a = np.concatenate(a_l)
        o = np.lexsort((z[gid], pix))  # by pixel, then depth
        pix, gid, a = pix[o], gid[o], a[o]
        la = np.log1p(-a)
        cs = np.cumsum(la)
        first = np.r_[True, pix[1:] != pix[:-1]]
        seg_start = np.maximum.accumulate(np.where(first, np.arange(len(pix)), 0))
        before = cs - la - np.where(seg_start > 0, cs[seg_start - 1], 0.0)  # exclusive log-T within chunk
        t = trans[pix] * np.exp(before)
        contrib = (t * a)[:, None] * rgb[gid]
        if visibility is not None:
            n = len(idx)
            num = np.bincount(gid, t * a, n)
            den = np.bincount(gid, a, n)
            touched = den > 0
            vis_sum[touched] += num[touched]
            vis_den[touched] += den[touched]
        _add_rows(img, pix, contrib)
        last = np.r_[pix[1:] != pix[:-1], True]
        seg_total = cs[last] - np.where(seg_start[last] > 0, cs[seg_start[last] - 1], 0.0)
        trans[pix[last]] *= np.exp(seg_total)
    if visibility is not None:
        visibility[:] = 0.0
        visibility[idx] = np.where(vis_den > 0, vis_sum / np.maximum(vis_den, 1e-12), 0.0)
    img += trans[:, None] * np.asarray(background)[None]
    return np.clip(img.reshape(height, width, 3), 0, 1)


def _add_rows(img: np.ndarray, pix: np.ndarray, vals: np.ndarray) -> None:
    n = img.shape[0]
    for c in range(3):
        img[:, c] += np.bincount(pix, vals[:, c], n)
