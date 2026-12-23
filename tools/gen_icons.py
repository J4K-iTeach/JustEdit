#!/usr/bin/env python3
"""Generate JustEdit 'Code Slash' icons (logo 2, picked by Jodey).

Design: white < > chevrons, violet pencil-slash with cyan tip and line,
on ink indigo. Same geometry as justedit-brand/make_choices_v2.py icon2.
Outputs adaptive foreground/monochrome, legacy mipmaps, notification glyph.
"""
import os
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app/src/main/res")
INK = (20, 16, 46, 255)
CORNER = (43, 32, 92, 255)
VIOLET = (124, 58, 237, 255)
CYAN = (34, 211, 238, 255)
WHITE = (255, 255, 255, 255)


def line(d, x, y, s, pts, fill, w):
    d.line([(x + p[0] * s, y + p[1] * s) for p in pts],
           fill=fill, width=max(1, int(w * s)), joint="curve")
    for p in (pts[0], pts[-1]):
        r = w * s / 2
        d.ellipse([x + p[0] * s - r, y + p[1] * s - r,
                   x + p[0] * s + r, y + p[1] * s + r], fill=fill)


def poly(d, x, y, s, pts, fill):
    d.polygon([(x + p[0] * s, y + p[1] * s) for p in pts], fill=fill)


def glyph(d, x, y, s, mono=False):
    chev = WHITE
    slash = WHITE if mono else VIOLET
    tip = WHITE if mono else CYAN
    line(d, x, y, s, [(.34, .28), (.15, .50), (.34, .72)], chev, .085)
    line(d, x, y, s, [(.66, .28), (.85, .50), (.66, .72)], chev, .085)
    poly(d, x, y, s, [(.58, .18), (.70, .27), (.47, .72), (.35, .80), (.37, .63)], slash)
    poly(d, x, y, s, [(.47, .72), (.35, .80), (.37, .63)], tip)
    if not mono:
        line(d, x, y, s, [(.55, .30), (.43, .62)], CYAN, .035)


def render(size, mode):
    """mode: full (legacy), foreground, mono, stat. Supersampled 4x."""
    ss = 4
    img = Image.new("RGBA", (size * ss, size * ss), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    s = size * ss
    if mode == "full":
        d.rounded_rectangle([0, 0, s, s], int(s * .23), fill=INK)
        poly(d, 0, 0, s, [(.62, 0), (1, 0), (1, .38)], CORNER)
        # Legacy icon: glyph inset ~12% so it does not look zoomed.
        glyph(d, s * .12, s * .12, s * .76)
    elif mode == "foreground":
        # Glyph well inside the adaptive-icon safe zone (center ~48%).
        # V0.1.0 at 64% looked zoomed/too big on the phone.
        glyph(d, s * .26, s * .26, s * .48)
    elif mode == "mono":
        glyph(d, s * .26, s * .26, s * .48, mono=True)
    elif mode == "stat":
        glyph(d, s * .08, s * .08, s * .84, mono=True)
    return img.resize((size, size), Image.LANCZOS)


def save(img, *parts):
    path = os.path.join(RES, *parts)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)
    print("wrote", os.path.relpath(path, ROOT), img.size)


def main():
    save(render(432, "foreground"), "drawable-nodpi", "ic_launcher_foreground.png")
    save(render(432, "mono"), "drawable-nodpi", "ic_launcher_monochrome.png")
    save(render(72, "stat"), "drawable-xxhdpi", "ic_stat_justedit.png")
    for folder, size in [("mipmap-mdpi", 48), ("mipmap-hdpi", 72),
                         ("mipmap-xhdpi", 96), ("mipmap-xxhdpi", 144),
                         ("mipmap-xxxhdpi", 192)]:
        save(render(size, "full"), folder, "ic_launcher.png")
        save(render(size, "full"), folder, "ic_launcher_round.png")
    # Brand sheet copy for docs
    docs = os.path.join(ROOT, "docs")
    os.makedirs(docs, exist_ok=True)
    render(512, "full").save(os.path.join(docs, "justedit-logo.png"))
    print("wrote docs/justedit-logo.png")


if __name__ == "__main__":
    main()
