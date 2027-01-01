#!/usr/bin/env python3
"""Before and after, side by side, for a look at what an alignment round changed.

  beforeafter.py <before.jpg> <after.jpg> <title> <out.jpg>

Before: the red-marked picture from an earlier report. After: the clean showcase picture from
the newest one (showcase.txt). Both are scaled to one height; a red bar over the first, green over
the second.
"""
import sys
from PIL import Image, ImageDraw, ImageFont

FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"


def main(before, after, title, out, height=1100):
    a, b = Image.open(before).convert("RGB"), Image.open(after).convert("RGB")
    a = a.resize((int(a.width * height / a.height), height))
    b = b.resize((int(b.width * height / b.height), height))
    gap, bar, top = 24, 56, 70
    w = a.width + b.width + gap * 3
    im = Image.new("RGB", (w, height + bar + top + gap), (24, 16, 10))
    d = ImageDraw.Draw(im)
    f_title = ImageFont.truetype(FONT, 34)
    f_bar = ImageFont.truetype(FONT, 30)
    d.text((w // 2, top // 2 + 4), title, font=f_title, fill=(235, 197, 110), anchor="mm", direction="rtl", language="ar")
    x = gap
    # Right to left: «قبل» on the right, «بعد» on the left, as Ali reads.
    for pic, word, colour in ((b, "بعد", (46, 140, 80)), (a, "قبل", (190, 40, 40))):
        d.rectangle([x, top, x + pic.width, top + bar], fill=colour)
        d.text((x + pic.width // 2, top + bar // 2), word, font=f_bar, fill=(255, 255, 255), anchor="mm", direction="rtl", language="ar")
        im.paste(pic, (x, top + bar))
        x += pic.width + gap
    im.save(out, "JPEG", quality=85)


if __name__ == "__main__":
    main(*sys.argv[1:5])
