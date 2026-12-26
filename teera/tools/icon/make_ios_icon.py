#!/usr/bin/env python3
"""
The iPhone (and web / Windows) icon, drawn from the launcher icon's own art.

Android shows the 108dp adaptive canvas through a mask about 72dp across, so the gilt ring
in the background (r 35.2) sits at the edge of what a launcher shows. iOS shows the whole
square, so the same picture rendered edge to edge has the ring floating in the middle and
the tile covering most of the rosette. This script lays the same pieces out for a square:
the lapis brick background, the gold 8-petal rosette and the ivory six-six, from
make_icon.py, with only their size and the ring's place changed.

    python3 tools/icon/make_ios_icon.py preview <out dir>   # the options, side by side
    python3 tools/icon/make_ios_icon.py catalog <option> <dir>  # an asset catalog of one option
    python3 tools/icon/make_ios_icon.py write <option>      # the chosen one into the apps

Needs skia-python (pip install skia-python).
"""
import importlib
import re
import sys
from pathlib import Path

import skia

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import make_icon  # noqa: E402
from vector_skia import draw_vector  # noqa: E402

ROOT = HERE.parents[1]            # teera/
REPO = ROOT.parent

# Ali chose option 2 (26 Dec 2026): it is what ios/ and apple-touch-icon.png now carry.
# Each option: how big the rosette and tile are (1.0 = the launcher art as it is), the
# gilt ring's radius in the 108 viewport (None = no ring), and how much of the 108 canvas
# the square shows (108 = all of it; about 78 = what an Android launcher shows).
OPTIONS = {
    # The icon as it ships today on the iPhone (the whole adaptive canvas).
    "now": dict(mark=1.0, tile=1.0, ring=35.2, view=108),
    # 1. Smaller tile, so the whole rosette shows round it; no stray ring; the mark a
    #    little closer, so it still reads at notification size.
    "1": dict(mark=1.0, tile=0.8, ring=None, view=94),
    # 2. What Android, the web and Windows show: the ring as a frame near the edge, the
    #    rosette filling it, the tile a little smaller so the petals show.
    "2": dict(mark=1.0, tile=0.85, ring=35.2, view=80),
    # 3. Rosette and tile as they are, the whole mark smaller, no stray ring.
    "3": dict(mark=0.86, tile=1.0, ring=None, view=108),
}


def layers(tile):
    """Background without its ring, and the foreground with the tile scaled."""
    importlib.reload(make_icon)
    if tile != 1.0:
        make_icon.TILE_W *= tile
        make_icon.TILE_H *= tile
        make_icon.PIP_R *= tile
    bg = make_icon.background()
    bg = re.sub(r'\s*<path[^>]*android:fillType="evenOdd"[^>]*/>', "", bg)  # the ring
    return bg, make_icon.foreground()


def draw(size, opt, dark=False):
    """One icon, size x size px. Light: opaque (iOS icons must have no alpha). Dark (iOS 18
    and later, the phone in dark mode): the same ring, rosette and tile with no background,
    so the iPhone lays them on its own dark ground, as Apple asks for dark icons."""
    o = OPTIONS[opt]
    bg, fg = layers(o["tile"])
    surface = skia.Surface(size, size)
    c = surface.getCanvas()
    c.clear(skia.ColorTRANSPARENT if dark else skia.ColorBLACK)
    c.save()
    v = o["view"]
    c.scale(size / v, size / v)
    c.translate(-(108 - v) / 2, -(108 - v) / 2)
    if not dark:
        draw_vector(c, bg)
    if o["ring"]:
        r = o["ring"]
        ring = skia.Path()
        ring.addCircle(54, 54, r)
        ring.addCircle(54, 54, r - 0.8)
        ring.setFillType(skia.PathFillType.kEvenOdd)
        c.drawPath(ring, skia.Paint(AntiAlias=True, Color=0x59D9B166))
    c.translate(54, 54)
    c.scale(o["mark"], o["mark"])
    c.translate(-54, -54)
    draw_vector(c, fg)
    c.restore()
    return surface.makeImageSnapshot()


def save(img, path, alpha=False):
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    # Skia writes RGBA; iOS wants no alpha channel in the light 1024 icon.
    from PIL import Image
    tmp = path.with_suffix(".rgba.png")
    img.save(str(tmp))
    Image.open(tmp).convert("RGBA" if alpha else "RGB").save(path, optimize=True)
    tmp.unlink()


CONTENTS = """{
  "images": [
    {
      "filename": "icon-1024.png",
      "idiom": "universal",
      "platform": "ios",
      "size": "1024x1024"
    },
    {
      "appearances": [
        {
          "appearance": "luminosity",
          "value": "dark"
        }
      ],
      "filename": "icon-1024-dark.png",
      "idiom": "universal",
      "platform": "ios",
      "size": "1024x1024"
    }
  ],
  "info": {
    "author": "xcode",
    "version": 1
  }
}
"""


def catalog(opt, out):
    """An asset catalog with this option as AppIcon (the preview app on the iPhone simulator)."""
    d = Path(out) / "Assets.xcassets"
    (d / "AppIcon.appiconset").mkdir(parents=True, exist_ok=True)
    (d / "Contents.json").write_text('{"info": {"author": "xcode", "version": 1}}\n')
    (d / "AppIcon.appiconset/Contents.json").write_text(CONTENTS)
    save(draw(1024, opt), d / "AppIcon.appiconset/icon-1024.png")
    save(draw(1024, opt, dark=True), d / "AppIcon.appiconset/icon-1024-dark.png", alpha=True)


def write(opt):
    icons = REPO / "ios/Teera/Assets.xcassets/AppIcon.appiconset"
    save(draw(1024, opt), icons / "icon-1024.png")
    save(draw(1024, opt, dark=True), icons / "icon-1024-dark.png", alpha=True)
    (icons / "Contents.json").write_text(CONTENTS)
    # Safari's "Add to Home Screen" on the iPhone: opaque, or iOS fills the corners black.
    touch = draw(180, opt)
    for d in (ROOT / "room/src/main/resources/site", ROOT / "room/src/main/resources/play"):
        save(touch, d / "apple-touch-icon.png")
    print("wrote the iPhone icon and the web home-screen icon, option", opt)


if __name__ == "__main__":
    if sys.argv[1] == "preview":
        out = Path(sys.argv[2])
        for k in OPTIONS:
            save(draw(1024, k), out / f"icon-{k}-1024.png")
            save(draw(1024, k, dark=True), out / f"icon-{k}-1024-dark.png", alpha=True)
        print("wrote", out)
    elif sys.argv[1] == "catalog":
        catalog(sys.argv[2], sys.argv[3])
    elif sys.argv[1] == "write":
        write(sys.argv[2])
