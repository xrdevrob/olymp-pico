"""Image -> raw 3D Gaussian splat generators (swappable; pick one with `splats.py predict --generator`).

Contract for every generator: `generate(image_path, out_ply, focal35=None) -> dict`
  * writes a standard 3DGS PLY (`vertex` element with x y z, f_dc_0..2, opacity (logit),
    scale_0..2 (log), rot_0..3 (w x y z)), possibly more properties, which later steps ignore;
  * positions are in the **OpenCV camera frame of the input photo** (x right, y down, z forward,
    camera at the origin, metres if the generator is metric);
  * colours are SH degree-0 coefficients of sRGB (what public 3DGS renderers display as-is);
  * returns a JSON-able dict with at least {"generator", "imageSize": [w, h], "focalPx"}.

To add another generator (e.g. a commercially licensed one, or a multi-view 3DGS trainer), add a
function with this signature and register it in GENERATORS.
"""

from __future__ import annotations

import logging
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SHARP_CHECKPOINT = ROOT / "assets-src/raw/splats/checkpoints/sharp_2572gikvuh.pt"
SHARP_CHECKPOINT_URL = "https://ml-site.cdn-apple.com/models/sharp/sharp_2572gikvuh.pt"

_sharp_model = None


def _sharp_device() -> str:
    import os

    import torch

    if os.environ.get("SPLATS_DEVICE"):
        return os.environ["SPLATS_DEVICE"]

    if torch.cuda.is_available():
        return "cuda"
    if torch.backends.mps.is_available():
        return "mps"
    return "cpu"


def generate_sharp(image_path: Path, out_ply: Path, focal35: float | None = None) -> dict:
    """Apple SHARP (github.com/apple/ml-sharp): single-image feed-forward 3DGS, ~1.2 M Gaussians.

    Model weights are under Apple's research-only LICENSE_MODEL (see docs/DATA.md).
    """
    import torch
    from sharp.cli.predict import predict_image
    from sharp.models import PredictorParams, create_predictor
    from sharp.utils import io
    from sharp.utils.gaussians import save_ply

    global _sharp_model
    device = _sharp_device()
    if _sharp_model is None:
        if not SHARP_CHECKPOINT.exists():
            raise FileNotFoundError(f"{SHARP_CHECKPOINT} missing; download {SHARP_CHECKPOINT_URL}")
        # Build on the meta device and assign mmap-ed weights: no random init and no second
        # 2.8 GB copy of the weights (peak RSS ~0.6 GB on MPS, ~2.7 GB on CPU).
        state = torch.load(SHARP_CHECKPOINT, weights_only=True, map_location="cpu", mmap=True)
        with torch.device("meta"):
            model = create_predictor(PredictorParams())
        model.load_state_dict(state, assign=True, strict=True)
        del state
        model.eval().to(device)
        _sharp_model = model

    image, _, f_px = io.load_rgb(image_path)
    h, w = image.shape[:2]
    if focal35 is not None:
        f_px = io.convert_focallength(w, h, focal35)
    t0 = time.time()
    gaussians = predict_image(_sharp_model, image, f_px, torch.device(device))
    seconds = time.time() - t0
    out_ply.parent.mkdir(parents=True, exist_ok=True)
    save_ply(gaussians, f_px, (h, w), out_ply)
    logging.info("SHARP %s: %.1f s on %s", image_path.name, seconds, device)
    return {"generator": "sharp", "checkpoint": SHARP_CHECKPOINT.name, "device": device,
            "imageSize": [w, h], "focalPx": float(f_px), "seconds": round(seconds, 1),
            "numGaussians": int(gaussians.mean_vectors.shape[1])}


GENERATORS = {
    "sharp": generate_sharp,
}
