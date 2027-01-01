"""Draws the Windows setup's one window in Teera's café look (point 21, second design).

Run:  python3 make_art.py  (needs Pillow with raqm for the Arabic: the workflows draw on Ubuntu).
Writes art/ beside itself, for every screen scale the setup picks from (100, 125, 150, 200 %):
  welcome@S.bmp   the window on opening: the name, the felt with the bones, «نصّب طيرة»
  install@S.bmp   the same window while the files go in, with an empty progress rail
  fill@S.bmp      the rail full, laid over the empty one as far as the setup has got
  done@S.bmp      the window when it has finished, with «العب هسه»
  go@S.bmp        the install button alone (cut from welcome), so a click on it can be caught
  play@S.bmp      the play button alone (cut from done)
  later@S.bmp     the «بعدين» link alone (cut from done)
  close@S.bmp     the × alone (cut from welcome), the window having no Windows title bar
Everything is drawn at its final size, so nothing is stretched on screen.
"""
import functools
import math
import os
from PIL import Image, ImageDraw, ImageFilter, ImageFont, features

if not features.check("raqm"):
    raise SystemExit("make_art.py needs Pillow with raqm to shape the Arabic (it has it on Linux)")
HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "art")
FONTS = os.path.join(HERE, "..", "..", "app", "src", "main", "res", "font")
RUQAA = os.path.join(FONTS, "aref_ruqaa_bold.ttf")
MESSIRI = os.path.join(FONTS, "el_messiri_medium.ttf")
MESSIRI_BOLD = os.path.join(FONTS, "el_messiri_bold.ttf")

# The window, in points at 100 %; the setup's Pascal uses the same numbers (teera.iss).
W, H = 640, 400
GO = (372, 270, 572, 320)        # the install button
TRACK = (352, 300, 592, 312)     # the progress rail
PLAY = (372, 268, 572, 318)      # the play button
LATER = (432, 330, 512, 356)     # «بعدين»
CLOSE = (10, 10, 40, 40)         # the ×, top left as in a right-to-left window
CORNER = 14                      # the window's rounded corners (teera.iss cuts it to this)
SCALES = [100, 125, 150, 200]

WALNUT_LIT, WALNUT, WALNUT_DEEP = (92, 60, 34), (52, 33, 18), (24, 15, 8)
BRASS, BRASS_LIT, BRASS_DEEP = (214, 172, 96), (244, 218, 158), (150, 108, 40)
IVORY = (250, 244, 230)
FELT_LIT, FELT, FELT_DEEP = (36, 122, 84), (22, 90, 60), (12, 56, 37)
MUTED = (176, 152, 118)


def text_layer(text, font, fill):
    """Arabic words as a picture, shaped by Pillow's raqm (Linux; the workflows draw on Ubuntu)."""
    box = ImageDraw.Draw(Image.new("RGBA", (1, 1))).textbbox((0, 0), text, font=font, anchor="ls", direction="rtl")
    layer = Image.new("RGBA", (box[2] - box[0] + 16, box[3] - box[1] + 16), (0, 0, 0, 0))
    ImageDraw.Draw(layer).text((8 - box[0], 8 - box[1]), text, font=font, fill=fill, anchor="ls", direction="rtl")
    return layer


def words(img, center, text, font, fill, shadow=True):
    layer = text_layer(text, font, fill)
    x, y = int(center[0] - layer.width / 2), int(center[1] - layer.height / 2)
    if shadow:
        sh = Image.new("RGBA", layer.size, (0, 0, 0, 0))
        sh.putalpha(layer.getchannel("A").point(lambda a: a * 0.55))
        img.alpha_composite(sh.filter(ImageFilter.GaussianBlur(max(1, font.size // 18))), (x, y + max(1, font.size // 24)))
    img.alpha_composite(layer, (x, y))


def radial(w, h, center, radius, inner, outer):
    img = Image.new("RGB", (w, h), outer)
    px = img.load()
    cx, cy = center
    for y in range(h):
        for x in range(w):
            t = min(1.0, math.hypot(x - cx, (y - cy) * 1.15) / radius)
            t = t * t * (3 - 2 * t)
            px[x, y] = tuple(int(inner[i] + (outer[i] - inner[i]) * t) for i in range(3))
    return img


def wood(img, s):
    """Fine walnut grain: long soft waves, barely there."""
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    step = max(3, int(5 * s))
    for i, y0 in enumerate(range(-step, img.height + step, step)):
        amp = (2 + (i * 7) % 5) * s
        pts = [(x, y0 + amp * math.sin(x / (90 * s) + i * 1.7)) for x in range(0, img.width + 8, 8)]
        d.line(pts, fill=(0, 0, 0, 18 if i % 3 else 30), width=max(1, int(s)))
    return Image.alpha_composite(img.convert("RGBA"), layer.filter(ImageFilter.GaussianBlur(0.6 * s)))


# The bones are the game's own (app ui/DominoTile.kt and core TileArt.kt): the ivory set's
# colours, the spots where the game puts them, each number in its own colour.
NEAR, MID, FAR = 0.26, 0.5, 0.74
PIPS = {
    0: [], 1: [(MID, MID)], 2: [(NEAR, NEAR), (FAR, FAR)], 3: [(NEAR, NEAR), (MID, MID), (FAR, FAR)],
    4: [(NEAR, NEAR), (FAR, NEAR), (NEAR, FAR), (FAR, FAR)],
    5: [(NEAR, NEAR), (FAR, NEAR), (MID, MID), (NEAR, FAR), (FAR, FAR)],
    6: [(NEAR, 0.2), (NEAR, MID), (NEAR, 0.8), (FAR, 0.2), (FAR, MID), (FAR, 0.8)],
}
PIP_COLOUR = {1: 0x35A8DE, 2: 0x1F7A3A, 3: 0xC9437F, 4: 0x8C8176, 5: 0x2B4C9B, 6: 0xD9A21B}
FACE_LIT, FACE, FACE_EDGE = (0xFF, 0xFC, 0xF5), (0xFB, 0xF6, 0xEC), (0xD8, 0xCC, 0xB6)
BONE_EDGE = (0x6B, 0x5B, 0x44)
PIP_SHADOW = (0x4A, 0x3B, 0x22, 0x4D)


def rgb(c):
    return ((c >> 16) & 255, (c >> 8) & 255, c & 255)


@functools.lru_cache(maxsize=None)
def bone(a, b, s, angle=0.0):
    """One ivory bone as the game draws it, [a] over [b], [s] times its 100 % size, turned by [angle]."""
    k = 4  # drawn four times larger, then made smaller, for smooth edges
    tw, th = 52 * s * k, 104 * s * k
    pad = int(24 * s * k)
    size = (int(tw) + pad * 2, int(th) + pad * 2)
    corner = min(tw, th) * 0.17
    img = Image.new("RGBA", size, (0, 0, 0, 0))
    sh = Image.new("RGBA", size, (0, 0, 0, 0))
    ImageDraw.Draw(sh).rounded_rectangle([pad + 3 * s * k, pad + 7 * s * k, pad + tw + 3 * s * k, pad + th + 7 * s * k], radius=corner, fill=(0, 0, 0, 150))
    img = Image.alpha_composite(img, sh.filter(ImageFilter.GaussianBlur(7 * s * k)))
    # The face: the game's lit-to-edge ivory gradient, along the top-left to bottom-right.
    grad = Image.new("RGBA", (int(tw), int(th)))
    gd = ImageDraw.Draw(grad)
    ex, ey = tw * 0.25, th
    span = ex * ex + ey * ey
    for y in range(grad.height):
        for x in range(0, grad.width, 2):
            t = max(0.0, min(1.0, (x * ex + y * ey) / span))
            c = [FACE_LIT[i] + (FACE[i] - FACE_LIT[i]) * min(1, t * 2) if t < 0.5 else FACE[i] + (FACE_EDGE[i] - FACE[i]) * (t * 2 - 1) for i in range(3)]
            gd.line([(x, y), (x + 1, y)], fill=tuple(int(v) for v in c) + (255,))
    mask = Image.new("L", grad.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, grad.width - 1, grad.height - 1], radius=corner, fill=255)
    body = Image.new("RGBA", size, (0, 0, 0, 0))
    body.paste(grad, (pad, pad), mask)
    lay = Image.new("RGBA", size, (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    # The bevel: a bright lip inside the edge, then the edge itself.
    d.rounded_rectangle([pad + k, pad + k, pad + tw - k, pad + th - k], radius=corner - k, outline=(255, 255, 255, 153), width=k)
    d.rounded_rectangle([pad, pad, pad + tw, pad + th], radius=corner, outline=BONE_EDGE + (89,), width=k)
    w_div = min(tw, th) * 0.05
    d.line([(pad + tw * 0.14, pad + th / 2), (pad + tw * 0.86, pad + th / 2)], fill=BONE_EDGE + (115,), width=int(w_div))
    for end_ in ((pad + tw * 0.14, pad + th / 2), (pad + tw * 0.86, pad + th / 2)):
        r0 = w_div / 2
        d.ellipse([end_[0] - r0, end_[1] - r0, end_[0] + r0, end_[1] + r0], fill=BONE_EDGE + (115,))
    body = Image.alpha_composite(body, lay)
    lay = Image.new("RGBA", size, (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    for y0, n in ((pad, a), (pad + th / 2, b)):
        fw, fh = tw, th / 2
        r = min(fw, fh) * 0.095
        col = rgb(PIP_COLOUR.get(n, 0x2F2A24))
        for px_, py_ in PIPS[n]:
            cx, cy = pad + px_ * fw, y0 + py_ * fh
            rs = r * 1.1
            d.ellipse([cx - rs, cy + r * 0.22 - rs, cx + rs, cy + r * 0.22 + rs], fill=PIP_SHADOW)
            d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=col + (255,))
            hx, hy, hr = cx - r * 0.28, cy - r * 0.3, r * 0.32
            d.ellipse([hx - hr, hy - hr, hx + hr, hy + hr], fill=(255, 255, 255, 89))
    body = Image.alpha_composite(body, lay)
    img = Image.alpha_composite(img, body)
    img = img.rotate(angle, resample=Image.BICUBIC, expand=True)
    return img.resize((max(1, img.width // k), max(1, img.height // k)), Image.LANCZOS)


def soft(img, draw):
    """Translucent strokes blended onto [img] (Pillow writes, not blends, on RGBA pictures)."""
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    draw(ImageDraw.Draw(layer))
    img.alpha_composite(layer)


def pill(img, box, s, label, font, top, bottom, text_fill):
    x0, y0, x1, y1 = [v * s for v in box]
    rad = (y1 - y0) / 2
    sh = Image.new("RGBA", img.size, (0, 0, 0, 0))
    ImageDraw.Draw(sh).rounded_rectangle([x0, y0 + 4 * s, x1, y1 + 4 * s], radius=rad, fill=(0, 0, 0, 140))
    img.alpha_composite(sh.filter(ImageFilter.GaussianBlur(6 * s)))
    grad = Image.new("RGBA", (int(x1 - x0), int(y1 - y0)))
    gd = ImageDraw.Draw(grad)
    for y in range(grad.height):
        t = y / max(1, grad.height - 1)
        gd.line([(0, y), (grad.width, y)], fill=tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3)) + (255,))
    mask = Image.new("L", grad.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, grad.width - 1, grad.height - 1], radius=rad, fill=255)
    img.paste(grad, (int(x0), int(y0)), mask)
    gloss = Image.new("RGBA", grad.size, (0, 0, 0, 0))
    gd = ImageDraw.Draw(gloss)
    for y in range(int(grad.height * 0.5)):
        gd.line([(0, y), (grad.width, y)], fill=(255, 255, 255, int(55 * (1 - y / (grad.height * 0.5)))))
    glossed = Image.new("RGBA", img.size, (0, 0, 0, 0))
    glossed.paste(gloss, (int(x0), int(y0)), Image.composite(gloss.getchannel("A"), Image.new("L", gloss.size, 0), mask))
    img.alpha_composite(glossed)
    ImageDraw.Draw(img).rounded_rectangle([x0, y0, x1, y1], radius=rad, outline=BRASS_DEEP, width=max(1, int(s)))
    words(img, ((x0 + x1) / 2, (y0 + y1) / 2 + 1 * s), label, font, text_fill, shadow=False)


def base(s, tagline=True):
    w, h = W * s, H * s
    img = radial(int(w), int(h), (w * 0.34, h * 0.48), w * 0.75, WALNUT_LIT, WALNUT_DEEP)
    img = wood(img, s)
    d = ImageDraw.Draw(img, "RGBA")
    # The felt table on the left, inside its brass rail, as at the game's table.
    cx, cy, rx, ry = 172 * s, 200 * s, 138 * s, 150 * s
    glow = Image.new("RGBA", img.size, (0, 0, 0, 0))
    ImageDraw.Draw(glow).ellipse([cx - rx - 30 * s, cy - ry - 30 * s, cx + rx + 30 * s, cy + ry + 30 * s], fill=(0, 0, 0, 120))
    img = Image.alpha_composite(img, glow.filter(ImageFilter.GaussianBlur(26 * s)))
    felt = radial(int(rx * 2), int(ry * 2), (rx * 0.85, ry * 0.7), rx * 1.25, FELT_LIT, FELT_DEEP).convert("RGBA")
    mask = Image.new("L", felt.size, 0)
    ImageDraw.Draw(mask).ellipse([0, 0, felt.width - 1, felt.height - 1], fill=255)
    img.paste(felt, (int(cx - rx), int(cy - ry)), mask)
    ImageDraw.Draw(img).ellipse([cx - rx, cy - ry, cx + rx, cy + ry], outline=BRASS, width=max(2, int(4 * s)))

    def ring(d):
        d.ellipse([cx - rx + 7 * s, cy - ry + 7 * s, cx + rx - 7 * s, cy + ry - 7 * s], outline=(255, 255, 255, 30), width=max(1, int(1.5 * s)))
        # A ring of tiny brass stars on the felt, as on the table's cloth.
        for k in range(18):
            a = k / 18 * math.tau
            x, y = cx + (rx - 20 * s) * math.cos(a), cy + (ry - 20 * s) * math.sin(a)
            d.ellipse([x - 1.3 * s, y - 1.3 * s, x + 1.3 * s, y + 1.3 * s], fill=(214, 172, 96, 110))
    soft(img, ring)
    # Three bones fanned on the felt, a teera's last play.
    for (a, b, ang, dx, dy) in ((5, 3, 24, -58, 10), (6, 6, 0, 0, -6), (2, 6, -24, 58, 10)):
        piece = bone(a, b, s, ang)
        img.alpha_composite(piece, (int(cx + dx * s - piece.width / 2), int(cy + dy * s - piece.height / 2)))
    # A thin brass line round the window's edge.
    soft(img, lambda d: d.rounded_rectangle([0, 0, w - 1, h - 1], radius=CORNER * s, outline=(150, 108, 40, 160), width=max(1, int(s))))
    # The name, on the right.
    words(img, (472 * s, 104 * s), "طيرة", ImageFont.truetype(RUQAA, int(96 * s)), BRASS_LIT)
    words(img, (472 * s, 170 * s), "دومينا عراقية", ImageFont.truetype(MESSIRI, int(25 * s)), BRASS)
    soft(img, lambda d: d.line([(432 * s, 196 * s), (512 * s, 196 * s)], fill=(214, 172, 96, 110), width=max(1, int(s))))
    if tagline:
        words(img, (472 * s, 222 * s), "العب ويا جماعتك أو ويا البوتات", ImageFont.truetype(MESSIRI, int(15 * s)), MUTED, shadow=False)
    return img


def close_x(img, s):
    """A small brass-grey × to close the window (Windows' own title bar is gone)."""
    x0, y0, x1, y1 = [v * s for v in CLOSE]
    cx, cy, a = (x0 + x1) / 2, (y0 + y1) / 2, 5.5 * s
    soft(img, lambda d: d.ellipse([x0 + 2 * s, y0 + 2 * s, x1 - 2 * s, y1 - 2 * s], fill=(0, 0, 0, 70), outline=(150, 108, 40, 120), width=max(1, int(s))))
    soft(img, lambda d: (d.line([(cx - a, cy - a), (cx + a, cy + a)], fill=MUTED + (255,), width=max(2, int(1.8 * s))),
                         d.line([(cx - a, cy + a), (cx + a, cy - a)], fill=MUTED + (255,), width=max(2, int(1.8 * s)))))


def welcome(s):
    img = base(s)
    close_x(img, s)
    pill(img, GO, s, "نصّب طيرة", ImageFont.truetype(MESSIRI_BOLD, int(21 * s)), BRASS_LIT, BRASS_DEEP, WALNUT_DEEP)
    words(img, (472 * s, 345 * s), "يتنصّب لحسابك بس، وما يحتاج صلاحيات", ImageFont.truetype(MESSIRI, int(12.5 * s)), MUTED, shadow=False)
    return img


def rail(img, s, full):
    x0, y0, x1, y1 = [v * s for v in TRACK]
    soft(img, lambda d: d.rounded_rectangle([x0 - 2 * s, y0 - 2 * s, x1 + 2 * s, y1 + 2 * s], radius=(y1 - y0) / 2 + 2 * s, fill=(0, 0, 0, 90)))
    ImageDraw.Draw(img).rounded_rectangle([x0, y0, x1, y1], radius=(y1 - y0) / 2, fill=FELT_DEEP, outline=BRASS_DEEP, width=max(1, int(s)))
    if full:
        grad = Image.new("RGBA", (int(x1 - x0), int(y1 - y0)))
        gd = ImageDraw.Draw(grad)
        for x in range(grad.width):
            t = x / max(1, grad.width - 1)
            gd.line([(x, 0), (x, grad.height)], fill=tuple(int(BRASS_DEEP[i] + (BRASS_LIT[i] - BRASS_DEEP[i]) * t) for i in range(3)) + (255,))
        mask = Image.new("L", grad.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle([0, 0, grad.width - 1, grad.height - 1], radius=grad.height / 2, fill=255)
        img.paste(grad, (int(x0), int(y0)), mask)
        soft(img, lambda d: d.line([(x0 + 4 * s, y0 + 3 * s), (x1 - 4 * s, y0 + 3 * s)], fill=(255, 255, 255, 80), width=max(1, int(s))))


def installing(s, full):
    img = base(s)
    words(img, (472 * s, 272 * s), "دنرتّب الطاولة…", ImageFont.truetype(MESSIRI, int(19 * s)), IVORY)
    rail(img, s, full)
    return img


def done(s):
    img = base(s, tagline=False)
    close_x(img, s)
    pill(img, PLAY, s, "العب هسه", ImageFont.truetype(MESSIRI_BOLD, int(21 * s)), BRASS_LIT, BRASS_DEEP, WALNUT_DEEP)
    words(img, ((LATER[0] + LATER[2]) / 2 * s, (LATER[1] + LATER[3]) / 2 * s), "بعدين", ImageFont.truetype(MESSIRI, int(14 * s)), MUTED, shadow=False)
    words(img, (472 * s, 230 * s), "طيرة جاهزة، وأيقونتها على سطح المكتب", ImageFont.truetype(MESSIRI, int(15 * s)), IVORY, shadow=False)
    return img


def crop(img, box, s):
    return img.crop(tuple(int(round(v * s)) for v in box))


def main():
    os.makedirs(OUT, exist_ok=True)
    for pct in SCALES:
        s = pct / 100
        wel = welcome(s).convert("RGB")
        wel.save(os.path.join(OUT, f"welcome@{pct}.bmp"))
        crop(wel, GO, s).save(os.path.join(OUT, f"go@{pct}.bmp"))
        crop(wel, CLOSE, s).save(os.path.join(OUT, f"close@{pct}.bmp"))
        installing(s, False).convert("RGB").save(os.path.join(OUT, f"install@{pct}.bmp"))
        crop(installing(s, True).convert("RGB"), TRACK, s).save(os.path.join(OUT, f"fill@{pct}.bmp"))
        dn = done(s).convert("RGB")
        dn.save(os.path.join(OUT, f"done@{pct}.bmp"))
        crop(dn, PLAY, s).save(os.path.join(OUT, f"play@{pct}.bmp"))
        crop(dn, LATER, s).save(os.path.join(OUT, f"later@{pct}.bmp"))
        if pct == 200:
            for name, pic in (("preview-welcome", wel), ("preview-done", dn), ("preview-install", installing(s, False).convert("RGB"))):
                pic.save(os.path.join(HERE, name + ".png"))
    # The small icon the uninstaller and Windows' list of apps show stays the game's own icon.


if __name__ == "__main__":
    main()
