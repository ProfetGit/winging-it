#!/usr/bin/env python3
"""Composes the Winging It banner from the Blockbench renders (frames/banner, see banner_render.sh) and the Aseprite
sprites (draw_sprites.lua). Everything is scaled by whole numbers, nearest neighbour.

    python3 dev/icon/banner.py            still
    python3 dev/icon/banner.py --webp     also the 60 fps lossless WebP (slow: run as a job)

Writes release-art/banner/ and docs/banner.webp + .png. The icon has its own script, icon.py."""
import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter

ICON = Path(__file__).resolve().parent
ROOT = ICON.parent.parent
SPRITES = ICON / "sprites"
FPS, N, STILL = 60, 180, 78
SKY = (0x4E, 0x9B, 0xDB, 255)
INK = (0x1B, 0x1D, 0x36)
STROKE_FRAMES = 24

# cells of the 192 x 64 banner grid: (sheet, x, y, start, length, mirrored)
BANNER_STROKES = [
    ("stroke_long", 110, 29, 36, 72, False),
    ("stroke_short", 115, 43, 54, 60, False),
    ("stroke_long", 160, 27, 46, 72, True),
    ("stroke_short", 155, 41, 70, 60, True),
    ("stroke_short", 106, 39, 116, 66, False),
    ("stroke_short", 165, 14, 134, 66, True),
    ("stroke_short", 121, 44, 152, 66, False),
    ("stroke_long", 156, 29, 164, 72, True),
]
ART_AT = (880, 2)          # where the 512 render lands on the 1536 x 512 banner


def sprite(name):
    return Image.open(SPRITES / f"{name}.png").convert("RGBA")


SHEETS = {n: sprite(n) for n in ("stroke_long", "stroke_short")}


def strokes(size, table, f):
    """One transparent layer in grid cells with every stroke that is alive on frame f."""
    layer = Image.new("RGBA", size)
    for name, x, y, start, length, flip in table:
        age = (f - start) % N
        if age >= length:
            continue
        sheet = SHEETS[name]
        w = sheet.width // STROKE_FRAMES
        k = age * STROKE_FRAMES // length
        cell = sheet.crop((k * w, 0, (k + 1) * w, sheet.height))
        layer.alpha_composite(cell.transpose(Image.FLIP_LEFT_RIGHT) if flip else cell, (x, y))
    return layer


def times(im, k):
    return im.resize((im.width * k, im.height * k), Image.NEAREST)


def outline(art, radius):
    """A square-cornered dark rim round the art, `radius` pixels wide."""
    a = art.getchannel("A").point(lambda v: 255 if v > 127 else 0)
    ring = Image.new("RGBA", art.size, INK + (0,))
    ring.putalpha(a.filter(ImageFilter.MaxFilter(radius * 2 + 1)))
    return ring


TEXT = [("banner_title", 9, (64, 160)), ("banner_tagline", 6, (68, 310))]


def banner_base():
    return times(sprite("banner_bg"), 8)


def banner(f, base, text):
    out = base.copy()
    out.alpha_composite(times(strokes((192, 64), BANNER_STROKES, f), 8))
    art = Image.new("RGBA", out.size)
    art.paste(Image.open(ICON / "frames/banner" / f"frame_{f:03d}.png").convert("RGBA"), ART_AT)
    out.alpha_composite(outline(art, 8))
    out.alpha_composite(art)
    for im, pos in text:
        out.alpha_composite(im, pos)
    return out


def corners(size):
    """Pixel-stepped rounded corners on the 8 px grid, as on the other banners."""
    mask = Image.new("L", (size[0] // 8, size[1] // 8), 255)
    w, h = mask.size
    for row, cut in enumerate((4, 2, 1, 1)):
        for x in range(cut):
            for p in ((x, row), (w - 1 - x, row), (x, h - 1 - row), (w - 1 - x, h - 1 - row)):
                mask.putpixel(p, 0)
    return mask.resize(size, Image.NEAREST)


def durations(n):
    return [round((i + 1) * 1000 / FPS) - round(i * 1000 / FPS) for i in range(n)]


def save_webp(frames, path):
    """60 fps lossless, starting on the still frame so a player that shows one picture shows the good one."""
    frames = frames[STILL:] + frames[:STILL]
    frames[0].save(path, save_all=True, append_images=frames[1:], duration=durations(len(frames)), loop=0,
                   lossless=True, quality=70, method=4, exact=True)
    back = Image.open(path)
    for i in (0, N - STILL, N - 1):
        back.seek(i)
        got, want = back.convert("RGBA"), frames[i].convert("RGBA")
        solid = want.getchannel("A")
        black = Image.new("RGBA", want.size, (0, 0, 0, 255))
        a, b = (Image.composite(im, black, solid) for im in (got, want))
        if ImageChops.difference(a.convert("RGB"), b.convert("RGB")).getbbox() or ImageChops.difference(got.getchannel("A"), solid).getbbox():
            sys.exit(f"{path.name}: frame {i} decodes differently")
    print(f"{path.relative_to(ROOT)}: {back.n_frames} frames, {path.stat().st_size / 1024:.0f} KiB")


def main():
    rel, docs = ROOT / "release-art/banner", ROOT / "docs"
    for p in (rel, docs):
        p.mkdir(parents=True, exist_ok=True)
    base = banner_base()
    text = [(times(sprite(n), k), pos) for n, k, pos in TEXT]
    mask = corners(base.size)

    def rounded(f):
        im = banner(f, base, text)
        im.putalpha(mask)
        return im

    still = rounded(STILL)
    still.save(rel / "banner.png", optimize=True)
    still.save(docs / "banner.png", optimize=True)
    if "--webp" not in sys.argv:
        return
    anim = rel / "banner-animated-60fps.webp"
    save_webp([rounded(f) for f in range(N)], anim)
    (docs / "banner.webp").write_bytes(anim.read_bytes())


main()
