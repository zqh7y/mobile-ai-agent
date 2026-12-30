"""Makes the pictures for Google Play from pictures of the real app (docs/play/pictures.md).

    pip install pillow fonttools
    python tools/store-pictures.py <folder with the pictures from the emulator>

Without a folder only the icon and the wide picture are made. The words come from docs/play/pictures.md, the slime
from the app, so nothing can be different here and there.
"""
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

from fontTools.pens.basePen import BasePen
from fontTools.svgLib.path import parse_path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "docs/play/pictures"
FONT = ROOT / "service/src/main/res/font/geologica.ttf"
ICON = ROOT / "app/src/main/res/drawable/icon_line.xml"
WORDS = ROOT / "docs/play/pictures.md"
ANDROID = "{http://schemas.android.com/apk/res/android}"

PAGE, INK, PINK, PAPER, PALE = (255, 230, 237), (43, 13, 27), (255, 157, 184), (255, 255, 255), (242, 185, 200)
ACCENT, SOFT = (232, 72, 112), (243, 145, 170)
# Everything is drawn four times as large and made smaller at the end, so that lines are smooth.
FINE = 4
# So many straight pieces make a curve.
FEW = 160

# Almost round, like the bubbles in the app. In a box of 100 by 100.
DROP = "M 0 48 A 52 48 0 0 1 52 0 A 48 54 0 0 1 100 54 A 46 46 0 0 1 54 100 A 54 52 0 0 1 0 48 Z"


class Points(BasePen):
    """Turns curves into many short straight pieces."""

    def __init__(self):
        super().__init__(None)
        self.lines = []

    def _moveTo(self, p):
        self.lines.append([p])

    def _lineTo(self, p):
        self.lines[-1].append(p)

    def _curveToOne(self, a, b, c):
        s = self.lines[-1][-1]
        for i in range(1, FEW + 1):
            t, u = i / FEW, 1 - i / FEW
            self.lines[-1].append(tuple(u**3 * s[k] + 3 * u * u * t * a[k] + 3 * u * t * t * b[k] + t**3 * c[k] for k in (0, 1)))

    def _closePath(self):
        self.lines[-1].append(self.lines[-1][0])

    def _endPath(self):
        pass


def lines(path):
    pen = Points()
    parse_path(" ".join(path.split()), pen)
    return pen.lines


def stroke(draw, path, width, colour, scale=1.0, dx=0.0, dy=0.0):
    """A pen with a round tip."""
    r = width * scale * FINE / 2
    for line in lines(path):
        dots = [((x * scale + dx) * FINE, (y * scale + dy) * FINE) for x, y in line]
        draw.line(dots, fill=colour, width=round(2 * r), joint="curve")
        for x, y in dots:
            draw.ellipse((x - r, y - r, x + r, y + r), fill=colour)


def font(size, weight):
    f = ImageFont.truetype(str(FONT), round(size * FINE))
    f.set_variation_by_axes([weight])
    return f


def sheet(width, height, colour=PAGE):
    im = Image.new("RGB", (width * FINE, height * FINE), colour)
    return im, ImageDraw.Draw(im)


def save(im, name, alpha=False):
    im = im.resize((im.width // FINE, im.height // FINE), Image.LANCZOS)
    file = OUT / name
    file.parent.mkdir(parents=True, exist_ok=True)
    (im.convert("RGBA") if alpha else im).save(file, optimize=True)
    print(file.relative_to(ROOT), f"{im.width}x{im.height}", f"{file.stat().st_size // 1024} KB")


def fill(draw, path, colour, scale=1.0, dx=0.0, dy=0.0):
    for line in lines(path):
        draw.polygon([((x * scale + dx) * FINE, (y * scale + dy) * FINE) for x, y in line], fill=colour)


def slime(draw, size, dx, dy):
    """The slime of the app icon, [size] wide, from the drawing in the app."""
    for p in ET.parse(ICON).getroot().iter("path"):
        fill(draw, p.get(ANDROID + "pathData"), p.get(ANDROID + "fillColor"), size / 100, dx, dy)


def icon():
    """Google Play rounds the corners itself."""
    im, d = sheet(512, 512, PINK)
    slime(d, 384, 64, 64)
    save(im, "icon-512.png", alpha=True)


def bubble(draw, x, y, size, colour=PAPER):
    fill(draw, DROP, colour, size / 100, x - size / 2, y - size / 2)


def wide(words):
    """The words, and next to them the main page: the slime with its bubbles, and a finger that presses one."""
    for lang, text in words.items():
        im, d = sheet(1024, 500)
        f = font(74, 600)
        for i, line in enumerate(text.split(" / ")):
            d.text((72 * FINE, (238 + 92 * i) * FINE), line, font=f, fill=INK, anchor="ls")
        slime(d, 236, 624, 132)
        bubble(d, 572, 112, 104, SOFT)
        stroke(d, "M 550 112 L 594 112 M 572 90 L 572 134", 6, INK)
        # A clock, a switch, a button and a message.
        bubble(d, 928, 118, 104)
        stroke(d, "M 903 118 A 25 25 0 1 1 953 118 A 25 25 0 1 1 903 118 M 928 103 L 928 119 L 939 126", 5.5, INK)
        bubble(d, 560, 346, 104)
        fill(d, "M 547 328 L 573 328 A 18 18 0 0 1 573 364 L 547 364 A 18 18 0 0 1 547 328 Z", ACCENT)
        fill(d, "M 559 346 A 14 14 0 1 1 587 346 A 14 14 0 1 1 559 346 Z", PAPER)
        bubble(d, 940, 338, 112)
        fill(d, "M 924 322 L 956 322 A 16 16 0 0 1 956 354 L 924 354 A 16 16 0 0 1 924 322 Z", INK)
        fill(d, "M 942 372 A 23 23 0 1 1 988 372 A 23 23 0 1 1 942 372 Z", PAPER)
        fill(d, "M 946.5 372 A 18.5 18.5 0 1 1 983.5 372 A 18.5 18.5 0 1 1 946.5 372 Z", ACCENT)
        bubble(d, 742, 440, 84)
        stroke(d, "M 722 428 A 6 6 0 0 1 728 422 L 756 422 A 6 6 0 0 1 762 428 L 762 443 A 6 6 0 0 1 756 449 L 740 449 L 731 457 L 731 449 L 728 449 A 6 6 0 0 1 722 443 Z", 5, INK)
        save(im, f"{lang}/wide-1024x500.png")


def phone(folder, words):
    """1080x1920: one line of words, below it the real page of the phone with round corners."""
    for n, (name, by_lang) in enumerate(words, 1):
        for lang, text in by_lang.items():
            shot = folder / f"{lang}-{name}.png"
            if not shot.exists():
                print("missing:", shot)
                continue
            im, d = sheet(1080, 1920)
            size = 62
            while font(size, 500).getlength(text) > 936 * FINE:
                size -= 1
            d.text((72 * FINE, 172 * FINE), text, font=font(size, 500), fill=INK, anchor="ls")
            real = Image.open(shot).convert("RGB")
            # All of it, below the words, however long the phone is.
            w = min(936, round(real.width * 1640 / real.height))
            h = round(real.height * w / real.width)
            left, top = (1080 - w) // 2, 1920 - 40 - h
            mask = Image.new("L", (w * FINE, h * FINE), 0)
            ImageDraw.Draw(mask).rounded_rectangle((0, 0, w * FINE, h * FINE), 56 * FINE, fill=255)
            im.paste(real.resize((w * FINE, h * FINE), Image.LANCZOS), (left * FINE, top * FINE), mask)
            save(im, f"{lang}/{n}-{name}.png")


def read():
    """The table in docs/play/pictures.md: | name | English | Russian |"""
    rows = re.findall(r"^\| `([\w-]+)` \| (.+?) \| (.+?) \|", WORDS.read_text(encoding="utf-8"), re.M)
    return [(name, {"en": en, "ru": ru}) for name, en, ru in rows]


if __name__ == "__main__":
    rows = read()
    icon()
    wide(next(w for name, w in rows if name == "wide"))
    if len(sys.argv) > 1:
        phone(Path(sys.argv[1]), [r for r in rows if r[0] != "wide"])
