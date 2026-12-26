"""Item 27 only: the admin settings card with the new «قفل العنوان القديم» switch, in Chrome at desktop
and phone widths, with made-up counts. Reads the preview page AdminPagePreview writes. Drop at merge."""
import os, subprocess, sys
from PIL import Image
src = open(sys.argv[1], encoding="utf-8").read(); out = sys.argv[2]; os.makedirs(out, exist_ok=True)
chrome = next(c for c in ("google-chrome", "google-chrome-stable", "chromium", "chromium-browser") if subprocess.call(["which", c], stdout=subprocess.DEVNULL) == 0)
work = "/tmp/item27-pages"; os.makedirs(work, exist_ok=True)

def page(name, day, week, locked, guide=False):
    stub = """<style>*,*::before,*::after{transition:none!important;animation:none!important}</style><script>(function(){var of=window.fetch;window.fetch=function(u,o){u=String(u);
if(u.indexOf("/admin/api/old-host")===0)return Promise.resolve(new Response(JSON.stringify({host:"teera-xfvr.onrender.com",locked:%s,day:%d,week:%d}),{status:200,headers:{"Content-Type":"application/json"}}));
return Promise.reject(new Error("preview"));};
window.addEventListener("load",function(){setTimeout(function(){var n=document.querySelector('.nav[data-page="settings"]');if(n)n.click();
var c=document.getElementById("oldHostLocked");if(c){c.checked=%s;}
var r=c&&c.closest(".setting");if(r)r.scrollIntoView({block:"center"});
%s},300);});})();</script>""" % ("true" if locked else "false", day, week, "true" if locked else "false",
        'document.dispatchEvent(new KeyboardEvent("keydown",{key:"?"}));setTimeout(function(){var i=document.getElementById("gSearch");if(i){i.value="قفل العنوان";i.dispatchEvent(new Event("input"));}},500);' if guide else "")
    html = src.replace("<head>", "<head>" + stub, 1)
    p = os.path.join(work, name + ".html"); open(p, "w", encoding="utf-8").write(html); return "file://" + p

def shot(name, url, w, h):
    target = os.path.join(out, name + ".png")
    if w < 600:
        wrap = os.path.join(work, "frame-%s.html" % name)
        open(wrap, "w").write("<!doctype html><html><body style='margin:0;background:#000'><iframe src='%s' style='border:0;width:%dpx;height:%dpx;display:block'></iframe></body></html>" % (url, w, h))
        tmp = target + ".tmp.png"
        subprocess.call([chrome, "--headless=new", "--no-sandbox", "--disable-gpu", "--hide-scrollbars", "--allow-file-access-from-files", "--force-device-scale-factor=2", "--window-size=800,%d" % h, "--virtual-time-budget=9000", "--screenshot=" + tmp, "file://" + wrap])
        Image.open(tmp).crop((0, 0, w * 2, h * 2)).save(target); os.remove(tmp)
    else:
        subprocess.call([chrome, "--headless=new", "--no-sandbox", "--disable-gpu", "--hide-scrollbars", "--window-size=%d,%d" % (w, h), "--virtual-time-budget=9000", "--screenshot=" + target, url])
    print(name, os.path.exists(target))

busy = page("busy", 3, 11, False); empty = page("empty", 0, 0, False); locked = page("locked", 0, 2, True); guide = page("guide", 0, 0, False, True)
for name, url, w, h in [("settings-busy-1366", busy, 1366, 900), ("settings-busy-390", busy, 390, 844), ("settings-busy-320", busy, 320, 700),
                        ("settings-empty-1366", empty, 1366, 900), ("settings-empty-390", empty, 390, 844),
                        ("settings-locked-1366", locked, 1366, 900), ("settings-locked-390", locked, 390, 844),
                        ("guide-1366", guide, 1366, 900), ("guide-390", guide, 390, 844)]:
    shot(name, url, w, h)
