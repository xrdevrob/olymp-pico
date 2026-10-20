"""Build the PICO launcher icons from Olymp's two-layer visionOS icon.

PICO's 3D launcher icon (res/values/drawables_3d.xml) stacks layer images with matching
edge maps: layer_0 is the round background (Olymp's terrain relief), layer_1 the foreground
(Olymp's orange route). Each sdf image is white inside its layer's shape and fades to
transparent over ~20 px at the edge, like the template's. Also writes the flat launcher
icon and the adaptive-icon foreground.

    uv run --project tools python tools/build_icons.py
"""

from pathlib import Path

import numpy as np
from PIL import Image
from scipy.ndimage import distance_transform_edt

ROOT = Path(__file__).resolve().parent.parent
OLYMP_ICON = Path("/Users/rob/Developer/olymp/Olymp/Assets.xcassets/AppIcon.solidimagestack")
RES = ROOT / "app/src/main/res"
SIZE = 1024
EDGE_FALLOFF_PX = 20.0


def circle_mask(size: int, supersample: int = 4) -> Image.Image:
    big = size * supersample
    yy, xx = np.mgrid[0:big, 0:big]
    c = (big - 1) / 2
    inside = (np.hypot(xx - c, yy - c) <= big / 2).astype(np.uint8) * 255
    return Image.fromarray(inside).resize((size, size), Image.LANCZOS)


def edge_map(alpha: np.ndarray) -> Image.Image:
    """White inside the shape, fading out over EDGE_FALLOFF_PX towards the edge."""
    inside = alpha > 127
    depth = distance_transform_edt(inside)
    v = np.clip(depth / EDGE_FALLOFF_PX * 255.0, 0, 255).astype(np.uint8)
    return Image.fromarray(np.dstack([v, v, v, v]), "RGBA")


def save_quantized(image: Image.Image, path: Path) -> None:
    """Opaque-ish photographic layers: 256-colour palette keeps them ~140 KB instead of ~1.3 MB."""
    image.quantize(colors=256, method=Image.Quantize.FASTOCTREE, dither=Image.Dither.FLOYDSTEINBERG).save(path, optimize=True)


def main() -> None:
    terrain = Image.open(OLYMP_ICON / "Back.solidimagestacklayer/Content.imageset/terrain.png").convert("RGBA").resize((SIZE, SIZE), Image.LANCZOS)
    route = Image.open(OLYMP_ICON / "Front.solidimagestacklayer/Content.imageset/route.png").convert("RGBA").resize((SIZE, SIZE), Image.LANCZOS)

    background = terrain.copy()
    background.putalpha(circle_mask(SIZE))
    save_quantized(background, RES / "drawable/icon_3d_layer_0.png")
    route.save(RES / "drawable/icon_3d_layer_1.png", optimize=True)
    edge_map(np.asarray(background)[..., 3]).save(RES / "drawable/icon_3d_sdf_0.png", optimize=True)
    edge_map(np.asarray(route)[..., 3]).save(RES / "drawable/icon_3d_sdf_1.png", optimize=True)

    flat = Image.alpha_composite(background, route)
    save_quantized(flat, RES / "mipmap-xxxhdpi/ic_spatial_launcher.png")

    # Adaptive icon foreground: 108 dp canvas with the round icon inside the 72 dp safe zone.
    fg_size = 1424
    fg = Image.new("RGBA", (fg_size, fg_size), (0, 0, 0, 0))
    inner = round(fg_size * 72 / 108)
    fg.alpha_composite(flat.resize((inner, inner), Image.LANCZOS), ((fg_size - inner) // 2, (fg_size - inner) // 2))
    save_quantized(fg, RES / "drawable/ic_launcher_foreground.png")
    for f in ["drawable/icon_3d_layer_0.png", "drawable/icon_3d_layer_1.png", "drawable/icon_3d_sdf_0.png",
              "drawable/icon_3d_sdf_1.png", "mipmap-xxxhdpi/ic_spatial_launcher.png", "drawable/ic_launcher_foreground.png"]:
        print(f"{f}: {(RES / f).stat().st_size / 1024:.0f} KB")


if __name__ == "__main__":
    main()
