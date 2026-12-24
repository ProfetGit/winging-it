"""Puts the renders of the three looks on one sheet (sky behind, labels). Run: python3 -I sheet.py"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

D = Path(__file__).resolve().parents[1]
W, H, PAD, HEAD = 640, 480, 6, 44
ROWS = [["behind", "front", "top", "fp"], ["red", "blue", "black", "far"]]
LABEL = {"behind": "from behind, below (undyed)", "front": "front 3/4", "top": "top", "fp": "first person", "red": "red",
         "blue": "blue", "black": "black", "far": "10 blocks away"}
TITLE = {"a": "A  QUILT", "b": "B  WOOL FEATHERS", "c": "C  PICNIC RUG"}
font = ImageFont.truetype("/usr/share/fonts/TTF/DejaVuSans-Bold.ttf", 22) if Path("/usr/share/fonts/TTF/DejaVuSans-Bold.ttf").exists() else ImageFont.load_default()
big = font.font_variant(size=30) if hasattr(font, "font_variant") else font


def sky():
    im = Image.new("RGB", (W, H))
    d = ImageDraw.Draw(im)
    for y in range(H):
        t = y / H
        d.line([(0, y), (W, y)], fill=tuple(round(a + (b - a) * t) for a, b in zip((122, 165, 245), (190, 214, 252))))
    return im


looks = [k for k in "abc" if (D / "renders" / f"{k}_behind.png").exists()]
sheet = Image.new("RGB", (4 * W + 3 * PAD, len(looks) * (HEAD + 2 * H + 2 * PAD)), (30, 30, 36))
draw = ImageDraw.Draw(sheet)
y = 0
for k in looks:
    draw.text((14, y + 6), TITLE[k], font=big, fill=(255, 255, 255))
    y += HEAD
    for row in ROWS:
        for i, name in enumerate(row):
            cell = sky()
            r = Image.open(D / "renders" / f"{k}_{name}.png").convert("RGBA")
            cell.paste(r, (0, 0), r)
            c = ImageDraw.Draw(cell)
            c.text((10, H - 32), LABEL[name], font=font, fill=(20, 26, 50))
            sheet.paste(cell, (i * (W + PAD), y))
        y += H + PAD
    y -= PAD
    y += PAD
sheet.save(D / "sheet.png")
print(sheet.size)
