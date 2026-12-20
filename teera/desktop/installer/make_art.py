"""Draws the Windows setup's pictures in Teera's café look (point 21).

Run:  python3 make_art.py  (needs Pillow with raqm for the Arabic). Writes, beside itself:
  wizard.bmp         the big picture on the welcome and finish pages (328x628, shown at 164x314)
  small.bmp          the small mark at the top of the other pages (110x110)
  frames/fNN.bmp     the welcome picture's animation: dominoes laid one by one, then a teera
  strip/sNN.bmp      a short strip for the installing page, a tile sliding along the felt
"""
import math
import os
from PIL import Image, ImageDraw, ImageFilter, ImageFont, features

# Arabic needs shaping: Pillow's raqm where it has it (Linux), else arabic_reshaper and
# python-bidi (pip install arabic-reshaper python-bidi), as on the Windows build machine.
RAQM = features.check("raqm")


TEXT_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "text")


def rtl(img, xy, text, font, fill):
    """Arabic words, centred on [xy]. Where Pillow cannot shape Arabic (Windows' Pillow has
    no raqm), the words drawn on a machine that can, kept in text/, are laid in their place."""
    import hashlib
    key = hashlib.sha1(f"{text}|{os.path.basename(font.path)}|{font.size}|{fill}".encode()).hexdigest()[:12]
    path = os.path.join(TEXT_DIR, key + ".png")
    if RAQM:
        box = ImageDraw.Draw(img).textbbox((0, 0), text, font=font, anchor="lt", direction="rtl")
        layer = Image.new("RGBA", (box[2] - box[0] + 8, box[3] - box[1] + 8), (0, 0, 0, 0))
        ImageDraw.Draw(layer).text((4 - box[0], 4 - box[1]), text, font=font, fill=fill, anchor="lt", direction="rtl")
        os.makedirs(TEXT_DIR, exist_ok=True)
        if not os.path.exists(path):
            layer.save(path)
    else:
        layer = Image.open(path)
    img.paste(layer, (int(xy[0] - layer.width / 2), int(xy[1] - layer.height / 2)), layer)

HERE = os.path.dirname(os.path.abspath(__file__))
FONT = os.path.join(HERE, "..", "..", "app", "src", "main", "res", "font", "aref_ruqaa_bold.ttf")
FONT2 = os.path.join(HERE, "..", "..", "app", "src", "main", "res", "font", "el_messiri_medium.ttf")
W, H = 328, 628
WALNUT_TOP, WALNUT, WALNUT_FOOT = (85, 55, 31), (58, 38, 22), (30, 19, 9)
BRASS, BRASS_LIT, BRASS_DEEP = (217, 177, 102), (240, 215, 154), (166, 124, 46)
IVORY, IVORY_EDGE, PIP = (248, 241, 226), (216, 205, 182), (47, 42, 36)
FELT = (23, 92, 62)


def gradient(w, h, stops):
    img = Image.new("RGB", (w, h))
    d = ImageDraw.Draw(img)
    for y in range(h):
        t = y / max(1, h - 1)
        seg = min(int(t * (len(stops) - 1)), len(stops) - 2)
        lt = t * (len(stops) - 1) - seg
        a, b = stops[seg], stops[seg + 1]
        d.line([(0, y), (w, y)], fill=tuple(int(a[i] + (b[i] - a[i]) * lt) for i in range(3)))
    return img


def grain(img):
    """A little wood grain, so the walnut is not flat."""
    d = ImageDraw.Draw(img, "RGBA")
    for i in range(0, img.width, 7):
        wave = [(i + 3 * math.sin(y / 37 + i), y) for y in range(0, img.height, 6)]
        d.line(wave, fill=(0, 0, 0, 22), width=1)
    return img


PIPS = {
    0: [], 1: [(0.5, 0.5)], 2: [(0.25, 0.25), (0.75, 0.75)], 3: [(0.25, 0.25), (0.5, 0.5), (0.75, 0.75)],
    4: [(0.25, 0.25), (0.75, 0.25), (0.25, 0.75), (0.75, 0.75)],
    5: [(0.25, 0.25), (0.75, 0.25), (0.5, 0.5), (0.25, 0.75), (0.75, 0.75)],
    6: [(0.25, 0.2), (0.75, 0.2), (0.25, 0.5), (0.75, 0.5), (0.25, 0.8), (0.75, 0.8)],
}


def tile(a, b, scale=1.0, vertical=True):
    """One bone: ivory with a brass rivet, [a] over [b]."""
    tw, th = int(46 * scale), int(92 * scale)
    if not vertical:
        tw, th = th, tw
    pad = 8
    img = Image.new("RGBA", (tw + pad * 2, th + pad * 2), (0, 0, 0, 0))
    shadow = Image.new("RGBA", img.size, (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle([pad + 3, pad + 5, pad + tw + 3, pad + th + 5], radius=int(8 * scale), fill=(0, 0, 0, 120))
    img = Image.alpha_composite(img, shadow.filter(ImageFilter.GaussianBlur(4)))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([pad, pad, pad + tw, pad + th], radius=int(8 * scale), fill=IVORY, outline=IVORY_EDGE, width=2)
    if vertical:
        d.line([(pad + 6, pad + th / 2), (pad + tw - 6, pad + th / 2)], fill=IVORY_EDGE, width=2)
        halves = [(pad, pad, tw, th / 2, a), (pad, pad + th / 2, tw, th / 2, b)]
    else:
        d.line([(pad + tw / 2, pad + 6), (pad + tw / 2, pad + th - 6)], fill=IVORY_EDGE, width=2)
        halves = [(pad, pad, tw / 2, th, a), (pad + tw / 2, pad, tw / 2, th, b)]
    r = max(2, int(4 * scale))
    for x0, y0, hw, hh, n in halves:
        for px, py in PIPS[n]:
            cx, cy = x0 + px * hw, y0 + py * hh
            d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=PIP)
    cx, cy = (pad + tw / 2, pad + th / 2)
    d.ellipse([cx - 3, cy - 3, cx + 3, cy + 3], fill=BRASS)
    return img


def frame_base():
    img = grain(gradient(W, H, [WALNUT_TOP, WALNUT, WALNUT_FOOT]))
    d = ImageDraw.Draw(img, "RGBA")
    # The felt the tiles are laid on, inside a brass rail.
    d.rounded_rectangle([22, 150, W - 22, H - 150], radius=26, fill=FELT, outline=BRASS, width=4)
    d.rounded_rectangle([30, 158, W - 30, H - 158], radius=20, outline=(255, 255, 255, 25), width=2)
    d.rounded_rectangle([6, 6, W - 6, H - 6], radius=18, outline=BRASS_DEEP, width=3)
    title = ImageFont.truetype(FONT, 76)
    sub = ImageFont.truetype(FONT2, 24)
    rtl(img, (W / 2, 78), "طيرة", title, BRASS_LIT)
    rtl(img, (W / 2, 128), "دومينا عراقية", sub, BRASS)
    rtl(img, (W / 2, H - 92), "العب ويا جماعتك", sub, (240, 215, 154, 230))
    rtl(img, (W / 2, H - 56), "على الكمبيوتر", sub, (167, 146, 116))
    return img


# The line of play: where each tile ends, in order, as on the felt.
CHAIN = [
    ((W / 2 - 23, 276), (6, 6), True),
    ((W / 2 - 23, 182), (3, 6), True),
    ((W / 2 - 23, 370), (6, 1), True),
    ((W / 2 - 23 - 94, 182), (5, 3), False),
    ((W / 2 + 25, 416), (1, 4), False),
]


def compose(progress):
    """The picture with the first [progress] tiles laid (a fraction is a tile on its way)."""
    img = frame_base().convert("RGBA")
    if progress >= len(CHAIN):
        # «طيرة!»: the brass glow of a finished teera, under the tiles.
        glow = Image.new("RGBA", img.size, (0, 0, 0, 0))
        g = ImageDraw.Draw(glow)
        k = min(1.0, progress - len(CHAIN))
        g.ellipse([W / 2 - 115 * k, 322 - 150 * k, W / 2 + 115 * k, 322 + 150 * k], fill=(240, 215, 154, int(80 * k)))
        img = Image.alpha_composite(img, glow.filter(ImageFilter.GaussianBlur(22)))
    for i, ((x, y), (a, b), vertical) in enumerate(CHAIN):
        t = progress - i
        if t <= 0:
            break
        t = min(1.0, t)
        ease = 1 - (1 - t) ** 3
        sx, sy = x + (1 - ease) * (-60 if i % 2 else 60), y - (1 - ease) * 180
        piece = tile(a, b, 1.0, vertical)
        if t < 1:
            piece = piece.rotate((1 - ease) * (25 if i % 2 else -25), resample=Image.BICUBIC, expand=True)
        img.alpha_composite(piece, (int(sx - 8), int(sy - 8)))
    return img.convert("RGB")


def strip(t):
    """The installing page's strip: a tile sliding along a short felt, again and again."""
    sw, sh = 480, 70
    img = gradient(sw, sh, [WALNUT, WALNUT_FOOT])
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([6, 12, sw - 6, sh - 12], radius=14, fill=FELT, outline=BRASS, width=2)
    rgba = img.convert("RGBA")
    for k in range(3):
        x = ((t + k / 3.0) % 1.0) * (sw + 80) - 80
        rgba.alpha_composite(tile(k + 2, 6 - k, 0.42, False), (int(x), 12))
    return rgba.convert("RGB")


def main():
    os.makedirs(os.path.join(HERE, "frames"), exist_ok=True)
    os.makedirs(os.path.join(HERE, "strip"), exist_ok=True)
    steps = 24
    for n in range(steps):
        progress = n / (steps - 1) * (len(CHAIN) + 1)
        compose(progress).save(os.path.join(HERE, "frames", f"f{n:02d}.bmp"))
    compose(len(CHAIN) + 1).save(os.path.join(HERE, "wizard.bmp"))
    for n in range(16):
        strip(n / 16).save(os.path.join(HERE, "strip", f"s{n:02d}.bmp"))
    small = Image.new("RGB", (110, 110), WALNUT)
    d = ImageDraw.Draw(small)
    d.rounded_rectangle([2, 2, 107, 107], radius=22, fill=WALNUT_TOP, outline=BRASS, width=3)
    small.paste(tile(6, 6, 0.8).convert("RGB").resize((46, 88)), (32, 11))
    small.save(os.path.join(HERE, "small.bmp"))
    compose(len(CHAIN) + 1).resize((W // 2, H // 2), Image.LANCZOS).save(os.path.join(HERE, "preview.png"))


if __name__ == "__main__":
    main()
