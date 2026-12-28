#!/usr/bin/env python3
"""Composes the Winging It icon from the Blockbench renders (frames/var_<v>/<size>, see icon_render.sh) and the Aseprite
sprites (icon_sprites.lua), scaled by whole numbers, nearest neighbour.

    python3 dev/icon/icon.py variants      dev/icon/variants.png: a, b, c side by side at 32/48/64/96/256 px
    python3 dev/icon/icon.py [--webp]      the final icon from PICK: stills, contact sheet, 60 fps WebP"""
import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter

ICON = Path(__file__).resolve().parent
ROOT = ICON.parent.parent
SPRITES = ICON / "sprites"
FPS, N = 60, 180
PICK, STILL = "a", 70
SKY = (0x4E, 0x9B, 0xDB, 255)
INK = (0x1B, 0x1D, 0x36)
HOOK_FRAMES = 36
HOOKS = []     # (first frame, length): the wind is out of the mod (2026-12-26), and its hooks with it


def sprite(name):
    return Image.open(SPRITES / f"{name}.png").convert("RGBA")


HOOK, CLOUD = sprite("hook"), sprite("cloud")


def hooks(f):
    """The wind hooks alive on frame f, mirrored left and right, on the 128 grid."""
    layer = Image.new("RGBA", (128, 128))
    w = HOOK.width // HOOK_FRAMES
    for start, length in HOOKS:
        age = (f - start) % N
        if age >= length:
            continue
        k = age * HOOK_FRAMES // length
        cell = HOOK.crop((k * w, 0, (k + 1) * w, HOOK.height))
        layer.alpha_composite(cell, (0, 0))
        layer.alpha_composite(cell.transpose(Image.FLIP_LEFT_RIGHT), (128 - w, 0))
    return layer


def times(im, size):
    return im.resize((size, size), Image.NEAREST)


def icon(size, f, v=PICK):
    out = Image.new("RGBA", (size, size), SKY)
    out.alpha_composite(times(CLOUD, size))
    art = Image.open(ICON / "frames" / f"var_{v}" / str(size) / f"frame_{f:03d}.png").convert("RGBA")
    ring = Image.new("RGBA", art.size, INK + (0,))
    ring.putalpha(art.getchannel("A").point(lambda a: 255 if a > 127 else 0).filter(ImageFilter.MaxFilter(size // 64 * 2 - 1 if size > 128 else 3)))
    out.alpha_composite(ring)
    out.alpha_composite(art)
    out.alpha_composite(times(hooks(f), size))   # in front: the curls wrap over the wing tips
    return out.convert("RGB")


def row(sheet, y, still128, still512):
    """One picture at 256, 96, 64, 48 and 32 px on a dark and on a light page."""
    d = ImageDraw.Draw(sheet)
    d.rectangle((600, y, 1199, y + 279), fill=(235, 235, 238))
    for half in (0, 600):
        x = half + 16
        for s in (256, 96, 64, 48, 32):
            src = still128 if s <= 64 else still512
            sheet.paste(src.resize((s, s), Image.NEAREST if s == 256 else Image.LANCZOS), (x, y + 12))
            x += s + 14


def variants():
    sheet = Image.new("RGB", (1200, 280 * 3), (36, 36, 40))
    for i, v in enumerate("abc"):
        row(sheet, i * 280, icon(128, STILL, v), icon(512, STILL, v))
        ImageDraw.Draw(sheet).text((290, i * 280 + 190), {"a": "A  from below", "b": "B  level, shallow arc", "c": "C  three-quarter bank"}[v], fill=(255, 255, 255))
    sheet.save(ICON / "variants.png")


def durations(n):
    return [round((i + 1) * 1000 / FPS) - round(i * 1000 / FPS) for i in range(n)]


def main():
    if "variants" in sys.argv:
        return variants()
    rel = ROOT / "release-art/icon"
    stills = {s: icon(s, STILL) for s in (128, 512)}
    stills[512].save(rel / "icon-512.png", optimize=True)
    stills[128].save(rel / "icon-128.png", optimize=True)
    stills[128].save(ROOT / "src/main/resources/assets/wingingit/icon.png", optimize=True)

    sheet = Image.new("RGB", (1200, 280 + 3 * 100 + 8), (36, 36, 40))
    row(sheet, 0, stills[128], stills[512])
    for i, f in enumerate(range(0, N, 5)):
        sheet.paste(icon(128, f).resize((100, 100), Image.LANCZOS), ((i % 12) * 100, 288 + (i // 12) * 100))
    sheet.save(ICON / "contact.png")
    if "--webp" not in sys.argv:
        return

    # the animation starts on the still, so a player that shows one picture shows the good one
    # the in-jar picture times four: one pixel size throughout; CurseForge wants 400 px or more
    frames = [times(icon(128, (STILL + i) % N), 512) for i in range(N)]
    out = rel / "icon-animated-60fps.webp"
    frames[0].save(out, save_all=True, append_images=frames[1:], duration=durations(N), loop=0, lossless=True, quality=100, method=6)
    back = Image.open(out)
    for i in (0, 90, N - 1):
        back.seek(i)
        if ImageChops.difference(back.convert("RGB"), frames[i]).getbbox():
            sys.exit(f"frame {i} decodes differently")
    print(f"{out.name}: {back.n_frames} frames, {out.stat().st_size / 1024:.0f} KiB")


main()
