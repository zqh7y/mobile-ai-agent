"""Makes the pictures for Google Play from pictures of the real app (docs/play/pictures.md).

    pip install pillow fonttools
    python tools/store-pictures.py <folder with the pictures from the emulator>

Without a folder only the icon and the wide picture are made. The words come from docs/play/pictures.md, the line of the icon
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

PAGE, INK, YELLOW = (255, 255, 255), (17, 17, 17), (255, 221, 51)
# Everything is drawn four times as large and made smaller at the end, so that lines are smooth.
FINE = 4
# So many straight pieces make a curve.
FEW = 160

# One line from the left edge to the right edge: a hand that points, a phone, a small loop.
LINE = """
M -20 196 C 60 190 118 170 168 176 C 214 181 246 196 292 197 C 330 198 366 196 392 197 C 420 198 421 231 393 233
C 352 236 318 235 284 238 C 312 240 316 268 288 272 C 268 275 252 274 238 274 C 268 277 270 304 244 308 C 226 311 208 310 194 308
C 160 303 128 322 150 352 C 186 402 330 410 474 410 L 606 410 C 632 410 644 398 644 372 L 644 112 C 644 86 632 74 606 74
L 500 74 C 474 74 462 86 462 112 L 462 378 C 462 420 486 450 548 448 C 640 445 700 436 742 412 C 786 386 782 340 750 342
C 716 344 716 402 764 416 C 836 437 950 418 1044 404
"""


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


def icon():
    """Google Play rounds the corners itself. The phone shows only the middle 72 of 108 parts of the drawing."""
    im, d = sheet(512, 512, YELLOW)
    s = 512 / 72
    for p in ET.parse(ICON).getroot().iter("path"):
        path = p.get(ANDROID + "pathData")
        width = p.get(ANDROID + "strokeWidth")
        if width:
            stroke(d, path, float(width), INK, s, -18 * s, -18 * s)
        else:
            for line in lines(path):
                d.polygon([((x - 18) * s * FINE, (y - 18) * s * FINE) for x, y in line], fill=INK)
    save(im, "icon-512.png", alpha=True)


def wide(words):
    for lang, text in words.items():
        im, d = sheet(1024, 500)
        stroke(d, LINE, 7, INK)
        # What the app presses gets a yellow ring, like in the app.
        ring = "M 510 250 C 508 222 540 216 560 217 C 592 218 606 232 604 252 C 602 276 574 282 552 281 C 526 280 510 270 511 246 C 512 236 522 226 532 222"
        stroke(d, ring, 13, INK)
        stroke(d, ring, 8, YELLOW)
        stroke(d, "M 540 250 L 574 250", 8, INK)
        f = font(58, 500)
        for i, line in enumerate(text.split(" / ")):
            d.text((704 * FINE, (150 + 70 * i) * FINE), line, font=f, fill=INK, anchor="ls")
        save(im, f"{lang}/wide-1024x500.png")


def phone(folder, words):
    """1080x1920: one line of words, below it the real page of the phone inside a thin black line."""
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
            w = 936
            h = round(real.height * w / real.width)
            left, top = 72, 1920 - 40 - h
            im.paste(real.resize((w * FINE, h * FINE), Image.LANCZOS), (left * FINE, top * FINE))
            d.rectangle([(left - 3) * FINE, (top - 3) * FINE, (left + w + 3) * FINE, (top + h + 3) * FINE], outline=INK, width=3 * FINE)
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
