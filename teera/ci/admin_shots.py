"""Item 2: pictures of the admin's analytics page (made-up numbers) in Chrome, at desktop and phone widths.
Phone widths go in a frame on a wider window (Chrome's window can't be that narrow) and are cut to the frame."""
import os, subprocess, sys
from PIL import Image
page = os.path.abspath(sys.argv[1]); out = sys.argv[2]; os.makedirs(out, exist_ok=True)
chrome = next(c for c in ("google-chrome", "google-chrome-stable", "chromium", "chromium-browser") if subprocess.call(["which", c], stdout=subprocess.DEVNULL) == 0)
url = "file://" + page
def shot(name, w, h, frag):
    target = os.path.join(out, name + ".png")
    if w < 600:
        wrap = os.path.join(os.path.dirname(page), "phone-%d.html" % w)
        open(wrap, "w").write("<!doctype html><html><body style='margin:0;background:#000'><iframe src='%s%s' style='border:0;width:%dpx;height:%dpx;display:block'></iframe></body></html>" % (url, frag, w, h))
        tmp = target + ".tmp.png"
        subprocess.call([chrome, "--headless=new", "--no-sandbox", "--disable-gpu", "--hide-scrollbars", "--window-size=800,%d" % h, "--virtual-time-budget=9000", "--screenshot=" + tmp, "file://" + wrap])
        Image.open(tmp).crop((0, 0, w, h)).save(target); os.remove(tmp)
    else:
        subprocess.call([chrome, "--headless=new", "--no-sandbox", "--disable-gpu", "--hide-scrollbars", "--window-size=%d,%d" % (w, h), "--virtual-time-budget=9000", "--screenshot=" + target, url + frag])
    print(name, os.path.exists(target))
for v in [("admin-1440", 1440, 3400, ""), ("admin-1366", 1366, 3400, ""), ("admin-phone-390", 390, 6400, ""), ("admin-phone-360", 360, 6400, ""),
          ("admin-drill-1440", 1440, 1500, "#drill"), ("admin-player-1440", 1440, 1900, "#player"), ("admin-player-phone-390", 390, 3200, "#player")]:
    shot(*v)
