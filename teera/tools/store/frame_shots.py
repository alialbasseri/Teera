"""Store screenshots from the real screens (point I of the store table).

The app's Screenshots test (app/src/test/.../Screenshots.kt) draws every screen to
app/build/screenshots. This puts the chosen ones on a walnut background with a caption,
in the sizes the stores ask for:

  python frame_shots.py <app/build/screenshots> <out folder>

Needs Pillow (with raqm for the Arabic). Fonts come from the app's own res/font.
"""
import os
import sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
FONTS = os.path.join(HERE, "..", "..", "app", "src", "main", "res", "font")
TITLE = os.path.join(FONTS, "aref_ruqaa_bold.ttf")
TEXT = os.path.join(FONTS, "el_messiri_bold.ttf")

# (screenshot, caption, smaller line), in the order the store shows them.
SHOTS = [
    ("menu", "الدومينا العراقية ويا جماعتك", "طاولات خاصة برابط واحد"),
    ("table", "نفس قوانين الگهوة", "طيرة، مسكة، وخاوات"),
    ("public-profile", "بروفايلك بإطارك وكؤوسك", "لايك وهدايا بين الأصدقاء"),
    ("lobby", "سوّي طاولة وادعي جماعتك", "دزها بالواتساب وتدخلون بدوسة"),
    ("emote", "احچي ودز وجوه وأصوات", "ستيكرات القهوة الجديدة"),
    ("ranking", "الترتيب والألقاب", "ملك الطيرة، بطل الخاوات، الحديد"),
    ("live-games", "تفرّج على الطاولات", "واتعلّم من اللعيبة"),
]

SIZES = {"play-phone": (1080, 1920), "appstore-6.9": (1290, 2796), "appstore-6.5": (1242, 2688)}


def background(w, h):
    img = Image.new("RGB", (w, h))
    d = ImageDraw.Draw(img)
    top, mid, foot = (85, 55, 31), (58, 38, 22), (30, 19, 9)
    for y in range(h):
        t = y / (h - 1)
        a, b, lt = (top, mid, t * 2) if t < 0.5 else (mid, foot, (t - 0.5) * 2)
        d.line([(0, y), (w, y)], fill=tuple(int(a[i] + (b[i] - a[i]) * lt) for i in range(3)))
    return img


def frame(shot, caption, line, size):
    w, h = size
    img = background(w, h).convert("RGBA")
    d = ImageDraw.Draw(img)
    d.text((w / 2, h * 0.075), caption, font=ImageFont.truetype(TITLE, int(w * 0.075)), fill=(240, 215, 154), anchor="mm", direction="rtl")
    d.text((w / 2, h * 0.128), line, font=ImageFont.truetype(TEXT, int(w * 0.038)), fill=(217, 177, 102), anchor="mm", direction="rtl")
    # The phone's screen, rounded, with a brass edge and a soft shadow.
    sw = int(w * 0.80)
    sh = int(shot.height * sw / shot.width)
    room = int(h * 0.82)
    if sh > room:
        sh = room
        sw = int(shot.width * sh / shot.height)
    screen = shot.convert("RGB").resize((sw, sh), Image.LANCZOS)
    x, y = (w - sw) // 2, int(h * 0.165)
    radius = int(sw * 0.07)
    shadow = Image.new("RGBA", img.size, (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle([x + 10, y + 24, x + sw + 10, y + sh + 24], radius=radius, fill=(0, 0, 0, 150))
    img = Image.alpha_composite(img, shadow.filter(ImageFilter.GaussianBlur(26)))
    mask = Image.new("L", (sw, sh), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, sw - 1, sh - 1], radius=radius, fill=255)
    img.paste(screen, (x, y), mask)
    ImageDraw.Draw(img).rounded_rectangle([x - 3, y - 3, x + sw + 3, y + sh + 3], radius=radius + 3, outline=(217, 177, 102), width=6)
    return img.convert("RGB")


def main(src, out):
    for name, (w, h) in SIZES.items():
        os.makedirs(os.path.join(out, name), exist_ok=True)
    n = 0
    for shot_name, caption, line in SHOTS:
        path = os.path.join(src, shot_name + ".png")
        if not os.path.exists(path):
            print("missing", path)
            continue
        n += 1
        shot = Image.open(path)
        for name, size in SIZES.items():
            frame(shot, caption, line, size).save(os.path.join(out, name, f"{n:02d}-{shot_name}.png"))
    print("framed", n)


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
