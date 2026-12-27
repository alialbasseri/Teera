#!/usr/bin/env python3
"""Contact sheets for Teera's render pictures, the way the Ali-ROG scripts made them.

    python3 sheets.py <folder-with-pngs> [<out-folder>]

A picture named <name>-<size>-<rest>.png (size one of the sweep sizes below) joins the
sheet sheet-<name>-<rest>.jpg, one tile per size in sweep order, each labelled. Pictures
without a known size go on sheet-other.jpg.
"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

SIZES = [
    "realme-ali", "realme-ali-text115", "realme-ali-text130", "fold4-folded", "fold4-folded-text115",
    "fold4-open", "fold4-open-land", "ali-realme", "realme-1080x2400", "samsung-s24", "xiaomi-redmi", "fold-folded", "fold-unfolded",
    "iphone-se", "iphone-15", "iphone-pro-max", "ipad", "windows-1366x768", "small-320x568",
]
TILE_H = 900
PAD = 24
LABEL = 44


def split(stem):
    for size in sorted(SIZES, key=len, reverse=True):
        token = f"-{size}-"
        if token in f"-{stem}-":
            i = f"-{stem}-".index(token)
            left = f"-{stem}-"[:i].strip("-")
            right = f"-{stem}-"[i + len(token):].strip("-")
            return size, "-".join(p for p in (left, right) if p)
    return None, stem


def font():
    for f in ("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
              "/usr/share/fonts/truetype/noto/NotoSans-Bold.ttf"):
        if Path(f).exists():
            return ImageFont.truetype(f, 30)
    return ImageFont.load_default()


def sheet(items, out):
    tiles = []
    for label, path in items:
        im = Image.open(path).convert("RGB")
        w = max(1, round(im.width * TILE_H / im.height))
        tiles.append((label, im.resize((w, TILE_H), Image.LANCZOS)))
    width = sum(t.width for _, t in tiles) + PAD * (len(tiles) + 1)
    canvas = Image.new("RGB", (width, TILE_H + LABEL + PAD * 2), (24, 24, 24))
    draw, f, x = ImageDraw.Draw(canvas), font(), PAD
    for label, t in tiles:
        canvas.paste(t, (x, PAD))
        draw.text((x, PAD + TILE_H + 6), label, fill=(235, 235, 235), font=f)
        x += t.width + PAD
    canvas.save(out, "JPEG", quality=85)
    print(f"{out.name}: {len(tiles)} pictures")


def main():
    src = Path(sys.argv[1])
    dst = Path(sys.argv[2]) if len(sys.argv) > 2 else src
    dst.mkdir(parents=True, exist_ok=True)
    groups, other = {}, []
    for p in sorted(src.glob("*.png")):
        size, key = split(p.stem)
        if size:
            groups.setdefault(key, []).append((size, p))
        else:
            other.append((p.stem, p))
    for key, items in groups.items():
        items.sort(key=lambda it: SIZES.index(it[0]))
        sheet(items, dst / f"sheet-{key}.jpg")
    for i in range(0, len(other), 6):
        sheet(other[i:i + 6], dst / f"sheet-other-{i // 6 + 1}.jpg")
    if not groups and not other:
        print("no pictures found")


if __name__ == "__main__":
    main()
