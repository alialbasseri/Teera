"""Item 21: the admin's analytics page with the game centers' rows («مراكز الألعاب»), made-up
numbers, in Chrome at a computer's width and a phone's. Pictures only; nothing is deployed."""
import os, subprocess, sys
from PIL import Image
page = os.path.abspath(sys.argv[1]); out = sys.argv[2]; os.makedirs(out, exist_ok=True)
chrome = next(c for c in ("google-chrome", "google-chrome-stable", "chromium", "chromium-browser") if subprocess.call(["which", c], stdout=subprocess.DEVNULL) == 0)
url = "file://" + page + "#centers"
def run(args): subprocess.call([chrome, "--headless=new", "--no-sandbox", "--disable-gpu", "--hide-scrollbars", "--virtual-time-budget=9000"] + args)
target = os.path.join(out, "item21-admin-game-centers-1440.png")
run(["--window-size=1440,900", "--screenshot=" + target, url])
print(target, os.path.exists(target))
# A phone's width, in a frame on a wider window (Chrome's window can't be that narrow).
wrap = os.path.join(os.path.dirname(page), "item21-phone-390.html")
open(wrap, "w").write("<!doctype html><html><body style='margin:0;background:#000'><iframe src='%s' style='border:0;width:390px;height:1100px;display:block'></iframe></body></html>" % url)
tmp = os.path.join(out, "tmp.png")
run(["--window-size=800,1100", "--screenshot=" + tmp, "file://" + wrap])
Image.open(tmp).crop((0, 0, 390, 1100)).save(os.path.join(out, "item21-admin-game-centers-phone-390.png")); os.remove(tmp)
print("phone done")
