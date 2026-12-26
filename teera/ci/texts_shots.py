"""Item 4: pictures of the admin's «الكلام» page (server/build/texts-preview.html) in Chrome, at
desktop, tablet and phone widths. Phone widths go in a frame on a wider window (Chrome's window
can't be that narrow) and are cut to the frame. Pictures only: nothing is sent anywhere."""
import os, subprocess, sys
from PIL import Image
page = os.path.abspath(sys.argv[1]); out = sys.argv[2]; os.makedirs(out, exist_ok=True)
chrome = next(c for c in ("google-chrome", "google-chrome-stable", "chromium", "chromium-browser") if subprocess.call(["which", c], stdout=subprocess.DEVNULL) == 0)
url = "file://" + page
FLAGS = ["--headless=new", "--no-sandbox", "--disable-gpu", "--hide-scrollbars", "--virtual-time-budget=12000", "--allow-file-access-from-files"]
def shot(name, w, h, frag):
    target = os.path.join(out, name + ".png")
    if w < 600:
        wrap = os.path.join(os.path.dirname(page), "phone-%d-%s.html" % (w, name))
        open(wrap, "w").write("<!doctype html><html><body style='margin:0;background:#000'><iframe src='%s#%s' style='border:0;width:%dpx;height:%dpx;display:block'></iframe></body></html>" % (url, frag, w, h))
        tmp = target + ".tmp.png"
        subprocess.call(["timeout", "90", chrome] + FLAGS + ["--window-size=800,%d" % h, "--screenshot=" + tmp, "file://" + wrap])
        if os.path.exists(tmp):
            Image.open(tmp).crop((0, 0, w, h)).save(target); os.remove(tmp)
    else:
        subprocess.call(["timeout", "90", chrome] + FLAGS + ["--window-size=%d,%d" % (w, h), "--screenshot=" + target, url + "#" + frag])
    print(name, os.path.exists(target))
for v in [
    ("1-texts-1440", 1440, 1500, "all"), ("1-texts-1366-light", 1366, 1500, "all,light"),
    ("2-gift-1440", 1440, 1300, "n.gift"), ("3-reminders-generate-1440", 1440, 1900, "rem.lines,gen"),
    ("3-reminders-generate-1366", 1366, 1900, "rem.lines,gen"), ("4-push-generate-1440", 1440, 1500, "page.push,gen"),
    ("5-testers-generate-1440", 1440, 1300, "page.testers,gen"),
    ("10-season-1440", 1440, 1500, "rem.lines,season"), ("11-best-lines-1440", 1440, 1700, "rem.lines,sort"),
    ("12-iphone-preview-1440", 1440, 1300, "n.gift,ios"), ("13-schedule-1440", 1440, 1200, "messages,typed"),
    ("14-tablet-768-season", 768, 2200, "rem.lines,season"), ("15-phone-390-season", 390, 3400, "rem.lines,season"),
    ("15-phone-390-schedule", 390, 2200, "messages,typed"), ("15-phone-320-best", 320, 3600, "rem.lines,sort"), ("6-messages-1440", 1440, 1300, "messages"),
    ("6-stores-1440", 1440, 1500, "stores"),
    ("7-tablet-768-generate", 768, 2400, "rem.lines,gen"),
    ("8-phone-390-all", 390, 2600, "all"), ("8-phone-390-gift", 390, 2000, "n.gift"),
    ("8-phone-390-generate", 390, 3400, "rem.lines,gen"), ("8-phone-390-messages", 390, 2000, "messages"),
    ("9-phone-360-generate", 360, 3800, "rem.lines,gen"), ("9-phone-320-generate", 320, 4000, "rem.lines,gen"),
    ("9-phone-320-gift", 320, 2200, "n.gift"),
]:
    shot(*v)
