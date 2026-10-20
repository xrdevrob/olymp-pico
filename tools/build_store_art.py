"""Build PICO Store cover art from the launcher icon and an emulator capture of the Matterhorn map.

    uv run --project tools python tools/build_store_art.py <capture.png>

Writes design/store/pico/cover-16x9.jpg (1920x1080), cover-1x1.jpg (1080x1080) and icon-760.jpg.
"""

import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "design/store/pico"
FONT = "/System/Library/Fonts/HelveticaNeue.ttc"
BOLD, MEDIUM = 1, 10
GREEN = (24, 34, 28)  # the icon's background
TITLE, TAGLINE = "Olymp", "Mountain hikes in 3D"


def font(size: int, face: int) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(FONT, size, index=face)


def fade(hero: Image.Image, ramp: np.ndarray) -> Image.Image:
    mask = Image.fromarray((np.clip(ramp, 0, 1) * 255).astype("uint8"))
    return Image.composite(hero, Image.new("RGB", hero.size, GREEN), mask)


def main() -> None:
    src = Image.open(sys.argv[1]).convert("RGB")
    w, h = src.size
    logo = Image.open(ROOT / "app/src/main/res/mipmap-xxxhdpi/ic_spatial_launcher.png").convert("RGBA")
    OUT.mkdir(parents=True, exist_ok=True)

    # 16:9: the map on the right, fading into the icon green under the title on the left.
    box_w = int(w * 0.56)
    box_h = box_w * 9 // 16
    x0, y0 = int(w * 0.22), int(h * 0.575) - box_h // 2
    hero = src.crop((x0, y0, x0 + box_w, y0 + box_h)).resize((1920, 1080), Image.LANCZOS)
    ramp = ((np.linspace(0, 1, 1920) - 0.22) / 0.30)[None, :].repeat(1080, 0)
    wide = fade(hero, ramp)
    d = ImageDraw.Draw(wide)
    lx, ly, ls = 140, 250, 300
    wide.paste(logo.resize((ls, ls), Image.LANCZOS), (lx, ly), logo.resize((ls, ls), Image.LANCZOS))
    d.text((lx, ly + ls + 40), TITLE, font=font(132, BOLD), fill="white")
    d.text((lx + 4, ly + ls + 40 + 150), TAGLINE, font=font(50, MEDIUM), fill=(222, 230, 224))
    wide.save(OUT / "cover-16x9.jpg", quality=92)

    # 1:1: title above, the map below.
    side = int(w * 0.40)
    x0, y0 = int(w * 0.51) - side // 2, int(h * 0.53) - side // 2
    hero = src.crop((x0, y0, x0 + side, y0 + side)).resize((1080, 1080), Image.LANCZOS)
    ramp = ((np.linspace(0, 1, 1080) - 0.30) / 0.25)[:, None].repeat(1080, 1)
    sq = fade(hero, ramp)
    d = ImageDraw.Draw(sq)
    ls = 220
    sq.paste(logo.resize((ls, ls), Image.LANCZOS), ((1080 - ls) // 2, 60), logo.resize((ls, ls), Image.LANCZOS))
    for text, f, y, fill in [(TITLE, font(104, BOLD), 300, "white"), (TAGLINE, font(42, MEDIUM), 420, (222, 230, 224))]:
        d.text(((1080 - d.textlength(text, font=f)) / 2, y), text, font=f, fill=fill)
    sq.save(OUT / "cover-1x1.jpg", quality=92)

    # Store icon: opaque, full-bleed square at the 760 px maximum (the store rounds it); Olymp's terrain and route layers.
    stack = Path("/Users/rob/Developer/olymp/Olymp/Assets.xcassets/AppIcon.solidimagestack")
    terrain = Image.open(stack / "Back.solidimagestacklayer/Content.imageset/terrain.png").convert("RGBA")
    route = Image.open(stack / "Front.solidimagestacklayer/Content.imageset/route.png").convert("RGBA")
    icon = Image.alpha_composite(terrain.resize((760, 760), Image.LANCZOS), route.resize((760, 760), Image.LANCZOS))
    icon.convert("RGB").save(OUT / "icon-760.jpg", quality=92)


if __name__ == "__main__":
    main()
