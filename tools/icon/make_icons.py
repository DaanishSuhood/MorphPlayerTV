"""Draws MorphPlayerTV's launcher icons and its Android TV banner.

The icon is desktop MorphPlayer's: a saffron-orange disc holding a white play triangle. The banner, which the
Android TV home screen shows, puts that disc beside the name on a dark background.

Writes app/src/main/res/mipmap-*/ic_launcher.png and app/src/main/res/drawable-xhdpi/banner.png.

    python -I tools/icon/make_icons.py      (needs Pillow)
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "app" / "src" / "main" / "res"
SUPERSAMPLE = 8

TOP_COLOR = (255, 176, 0)     # amber, top-left
BOTTOM_COLOR = (232, 84, 0)   # deep saffron, bottom-right
WHITE = (255, 255, 255, 255)
ACCENT = (255, 136, 0, 255)

LAUNCHER_SIZES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
BANNER_SIZE = (320, 180)      # Android TV's banner size, at xhdpi


def disc(size: int) -> Image.Image:
    """The icon at size x size pixels, drawn at 8x and downsampled."""
    s = size * SUPERSAMPLE
    gradient = Image.new("RGBA", (s, s))
    pixels = gradient.load()
    for y in range(0, s, SUPERSAMPLE):
        for x in range(0, s, SUPERSAMPLE):
            t = (x + y) / (2 * s)
            color = tuple(round(a + (b - a) * t) for a, b in zip(TOP_COLOR, BOTTOM_COLOR)) + (255,)
            for dy in range(SUPERSAMPLE):
                for dx in range(SUPERSAMPLE):
                    pixels[x + dx, y + dy] = color
    mask = Image.new("L", (s, s), 0)
    margin = 0.03 * s
    ImageDraw.Draw(mask).ellipse((margin, margin, s - margin, s - margin), fill=255)
    image = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    image.paste(gradient, (0, 0), mask)

    # A rounded triangle, its centroid on the disc's centre: the core polygon, its edges stroked at twice the
    # rounding radius, and a disc on each vertex.
    half_height, length = 0.17 * s, 0.29 * s
    left = 0.5 * s - length / 3
    core = [(left, 0.5 * s - half_height), (left, 0.5 * s + half_height), (left + length, 0.5 * s)]
    radius = 0.045 * s
    draw = ImageDraw.Draw(image)
    draw.polygon(core, fill=WHITE)
    draw.line(core + [core[0]], fill=WHITE, width=round(2 * radius), joint="curve")
    for x, y in core:
        draw.ellipse((x - radius, y - radius, x + radius, y + radius), fill=WHITE)
    return image.resize((size, size), Image.LANCZOS)


def font(size: int) -> ImageFont.ImageFont:
    for name in ("segoeuib.ttf", "arialbd.ttf", "DejaVuSans-Bold.ttf"):
        try:
            return ImageFont.truetype(name, size)
        except OSError:
            continue
    return ImageFont.load_default(size)


def banner() -> Image.Image:
    w, h = BANNER_SIZE
    image = Image.new("RGBA", (w, h), (20, 20, 20, 255))
    icon_size = 84
    icon = disc(icon_size)
    image.paste(icon, (20, (h - icon_size) // 2), icon)

    # The name on one line and "TV" in orange below it, as large as fits beside the disc.
    draw = ImageDraw.Draw(image)
    x = 20 + icon_size + 14
    size = 44
    while size > 12 and draw.textlength("MorphPlayer", font=font(size)) > w - x - 14:
        size -= 1
    text = font(size)
    draw.text((x, h // 2 - 2), "MorphPlayer", font=text, fill=WHITE, anchor="ls")
    draw.text((x, h // 2 + 4), "TV", font=text, fill=ACCENT, anchor="lt")
    return image


def main() -> None:
    for density, size in LAUNCHER_SIZES.items():
        folder = RES / f"mipmap-{density}"
        folder.mkdir(parents=True, exist_ok=True)
        disc(size).save(folder / "ic_launcher.png")
    folder = RES / "drawable-xhdpi"
    folder.mkdir(parents=True, exist_ok=True)
    banner().save(folder / "banner.png")
    print(f"Wrote launcher icons and {(folder / 'banner.png').relative_to(ROOT)}")


if __name__ == "__main__":
    main()
