"""Item 6: pictures of the admin's «المهام والمواسم» page in Chrome, at desktop and phone widths.
Phone widths go in a frame on a wider window (Chrome's window can't be that narrow) and are cut to it.
Drop this file when item 6 is merged."""
import os, subprocess, sys
from PIL import Image
page = os.path.abspath(sys.argv[1]); out = sys.argv[2]; os.makedirs(out, exist_ok=True)
chrome = next(c for c in ("google-chrome", "google-chrome-stable", "chromium", "chromium-browser") if subprocess.call(["which", c], stdout=subprocess.DEVNULL) == 0)
url = "file://" + page
def shot(name, w, h, light=False):
    target = os.path.join(out, name + ".png")
    src = url
    if light:
        lit = page.replace(".html", "-light.html")
        open(lit, "w").write(open(page).read().replace("<head>", "<head><script>try{localStorage.setItem('teera-admin-theme','light')}catch(e){}</script>", 1))
        src = "file://" + lit
    if w < 600:
        wrap = os.path.join(os.path.dirname(page), "phone-%d.html" % w)
        open(wrap, "w").write("<!doctype html><html><body style='margin:0;background:#000'><iframe src='%s' style='border:0;width:%dpx;height:%dpx;display:block'></iframe></body></html>" % (src, w, h))
        tmp = target + ".tmp.png"
        subprocess.call([chrome, "--headless=new", "--no-sandbox", "--disable-gpu", "--hide-scrollbars", "--allow-file-access-from-files", "--window-size=800,%d" % h, "--virtual-time-budget=9000", "--screenshot=" + tmp, "file://" + wrap])
        Image.open(tmp).crop((0, 0, w, h)).save(target); os.remove(tmp)
    else:
        subprocess.call([chrome, "--headless=new", "--no-sandbox", "--disable-gpu", "--hide-scrollbars", "--window-size=%d,%d" % (w, h), "--virtual-time-budget=9000", "--screenshot=" + target, src])
    print(name, os.path.exists(target))
for v in [("season-admin-1440", 1440, 4600), ("season-admin-1366", 1366, 4600), ("season-admin-390", 390, 9800), ("season-admin-360", 360, 9800), ("season-admin-320", 320, 10400)]:
    shot(*v)
shot("season-admin-light-1366", 1366, 4600, light=True)
