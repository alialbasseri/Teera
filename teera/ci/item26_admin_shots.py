"""Item 26: pictures of the admin's ads page (Silencer and TechVision, by campaign) in Chrome, at desktop
and phone widths, before and after the ad pack is uploaded. Phone widths go in a frame on a wider window
(Chrome's window can't be that narrow) and are cut to it. Drop this file when item 26 is merged."""
import os, subprocess, sys
from PIL import Image
build = os.path.abspath(sys.argv[1]); out = sys.argv[2]; os.makedirs(out, exist_ok=True)
chrome = next(c for c in ("google-chrome", "google-chrome-stable", "chromium", "chromium-browser") if subprocess.call(["which", c], stdout=subprocess.DEVNULL) == 0)
def shot(page, name, w, h, light=False):
    page = os.path.join(build, page + ".html")
    target = os.path.join(out, name + ".png")
    src = "file://" + page
    if light:
        lit = page.replace(".html", "-light.html")
        open(lit, "w").write(open(page).read().replace("<head>", "<head><script>try{localStorage.setItem('teera-admin-theme','light')}catch(e){}</script>", 1))
        src = "file://" + lit
    if w < 600:
        wrap = os.path.join(build, "phone-%s-%d.html" % (name, w))
        open(wrap, "w").write("<!doctype html><html><body style='margin:0;background:#000'><iframe src='%s' style='border:0;width:%dpx;height:%dpx;display:block'></iframe></body></html>" % (src, w, h))
        tmp = target + ".tmp.png"
        subprocess.call([chrome, "--headless=new", "--no-sandbox", "--disable-gpu", "--hide-scrollbars", "--allow-file-access-from-files", "--window-size=800,%d" % h, "--virtual-time-budget=9000", "--screenshot=" + tmp, "file://" + wrap])
        Image.open(tmp).crop((0, 0, w, h)).save(target); os.remove(tmp)
    else:
        subprocess.call([chrome, "--headless=new", "--no-sandbox", "--disable-gpu", "--hide-scrollbars", "--window-size=%d,%d" % (w, h), "--virtual-time-budget=9000", "--screenshot=" + target, src])
    print(name, os.path.exists(target))
for page, tag in (("admin-house-new", "new"), ("admin-house-uploaded", "uploaded")):
    for w, h in ((1440, 2400), (1366, 2400), (390, 5600), (360, 5800), (320, 6200)):
        shot(page, "house-%s-%d" % (tag, w), w, h)
shot("admin-house-new", "house-new-light-1366", 1366, 2400, light=True)
