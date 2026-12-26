"""Item 30: the admin's «صفحاتنا» page in Chrome with made-up pages and taps, at desktop and phone
widths, dark and light. Builds a page from room/.../admin/index.html with the server's calls answered
by the page itself (nothing is sent anywhere), then screenshots it. Phone widths go in a frame on a
wider window (Chrome's window can't be that narrow) and are cut to the frame.
python3 ci/item30/admin_shots.py room/src/main/resources/admin/index.html <out dir>"""
import json, os, subprocess, sys
from PIL import Image

src, out = sys.argv[1], sys.argv[2]
os.makedirs(out, exist_ok=True)
html = open(src, encoding="utf-8").read()

app = {
    "social": {"on": True, "title": "", "line": "", "live": "https://www.youtube.com/@playteera/live", "links": [
        {"id": "instagram", "url": "https://www.instagram.com/teera.game", "on": True},
        {"id": "tiktok", "url": "https://www.tiktok.com/@teera.game", "on": True},
        {"id": "facebook", "url": "https://www.facebook.com/teera.game", "on": True},
        {"id": "youtube", "url": "https://www.youtube.com/@teera.game", "on": False},
        {"id": "snapchat", "url": "", "on": False},
        {"id": "telegram", "url": "https://t.me/teeragame", "on": True},
        {"id": "whatsapp", "url": "", "on": False},
        {"id": "discord", "url": "", "on": False},
        {"id": "x", "url": "https://twitter.example.com/teera", "on": False},
        {"id": "threads", "url": "", "on": False},
        {"id": "twitch", "url": "", "on": False},
    ]},
}
init = {"live": {"online": 0, "solo": 0, "playing": 0, "rooms": 0, "watchers": 0, "peakToday": 0},
        "stats": None, "settings": {"remindersOn": True, "minAppVersion": 0, "app": app}}
tallies = [
    {"name": "tap", "dim": "social:instagram|click", "times": 142, "people": 97},
    {"name": "tap", "dim": "social:tiktok|click", "times": 88, "people": 61},
    {"name": "tap", "dim": "social:facebook|click", "times": 23, "people": 19},
    {"name": "tap", "dim": "social:telegram|click", "times": 9, "people": 7},
]
stub = """<script>
(function(){
  try { sessionStorage.setItem("teera-admin-page", "social"); localStorage.setItem("teera-admin-theme", THEME); } catch (e) {}
  var TALLIES = %s, INIT = %s;
  window.fetch = function (url) {
    var path = String(url).replace(/^.*\\/admin\\/api/, "").split("?")[0], body = path === "/tallies" ? TALLIES : path === "/overview" ? INIT : path === "/summary" ? {headline: "", lines: [], tips: []} : [];
    return Promise.resolve({ ok: true, status: 200, json: function () { return Promise.resolve(body); } });
  };
  window.setInterval = function () { return 0; };
  document.addEventListener("DOMContentLoaded", function () {
    var b = document.querySelector('.nav[data-page="social"]'); if (b) b.click();
    if (THEME === "light" && document.documentElement.getAttribute("data-theme") !== "light") { var t = document.getElementById("themeBtn"); if (t) t.click(); }
  });
})();
</script>""" % (json.dumps(tallies), json.dumps(init))

chrome = next(c for c in ("google-chrome", "google-chrome-stable", "chromium", "chromium-browser") if subprocess.call(["which", c], stdout=subprocess.DEVNULL) == 0)
for theme in ("dark", "light"):
    page = html.replace("/*INIT*/null", json.dumps(init)).replace("<head>", "<head>" + stub.replace("THEME", json.dumps(theme)), 1)
    path = os.path.abspath(os.path.join(out, "harness-%s.html" % theme))
    open(path, "w", encoding="utf-8").write(page)
    url = "file://" + path
    sizes = [("1440", 1440, 1500), ("1366", 1366, 1500), ("390", 390, 2600), ("360", 360, 2600)] if theme == "dark" else [("1366", 1366, 1500)]
    for tag, w, h in sizes:
        target = os.path.join(out, "admin-social-%s-%s.png" % (theme, tag))
        if w < 600:
            wrap = os.path.join(out, "phone-%s-%d.html" % (theme, w))
            open(wrap, "w").write("<!doctype html><html><body style='margin:0;background:#000'><iframe src='%s' style='border:0;width:%dpx;height:%dpx;display:block'></iframe></body></html>" % (url, w, h))
            tmp = target + ".tmp.png"
            subprocess.call([chrome, "--headless=new", "--no-sandbox", "--disable-gpu", "--hide-scrollbars", "--allow-file-access-from-files",
                             "--window-size=800,%d" % h, "--virtual-time-budget=6000", "--screenshot=" + tmp, "file://" + wrap])
            Image.open(tmp).crop((0, 0, w, h)).save(target); os.remove(tmp)
        else:
            subprocess.call([chrome, "--headless=new", "--no-sandbox", "--disable-gpu", "--hide-scrollbars", "--allow-file-access-from-files",
                             "--window-size=%d,%d" % (w, h), "--virtual-time-budget=6000", "--screenshot=" + target, url])
        print(target, os.path.exists(target))
for f in os.listdir(out):
    if f.endswith(".html"): os.remove(os.path.join(out, f))
