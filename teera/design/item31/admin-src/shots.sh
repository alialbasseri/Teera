#!/usr/bin/env bash
# Item 31: pictures of the admin page's «ثيمات المدن · قريباً» card (preview only, not part of the game).
# The page is the real admin index.html with a small harness that feeds it settings, at desktop and phone widths.
set -u
cd "$(dirname "$0")"; out=../admin; mkdir -p "$out"
python3 - <<'PY'
src = open("../../../room/src/main/resources/admin/index.html", encoding="utf-8").read()
harness = """<script>
/* preview harness for screenshots only (item 31): ?fill=1 puts the admin's own words in */
(function(){var st=document.createElement("style");st.textContent="*,*:before,*:after{transition:none!important;animation:none!important}";document.head.appendChild(st);
var q=new URLSearchParams(location.search),t=q.get("theme");if(t)document.documentElement.setAttribute("data-theme",t);
var app={features:{},tableView:"row",gifts:{choices:[50,100,250,500],perDay:1000},weeklyCup:{day:5,hour:21,opensHours:48,teams:8,winnerDinars:500,runnerUpDinars:200},
 cityThemes:q.get("fill")?{on:true,title:{en:"Iraq's city themes"},line:{ar:"نينوى · بابل · أربيل · البصرة"}}:(q.get("off")?{on:false}:{})};
setTimeout(function(){window.dispatchEvent(new CustomEvent("teera-overview",{detail:{settings:{app:app}}}));
var n=document.querySelector('.nav[data-page="features"]');if(n)n.click();
setTimeout(function(){var c=document.getElementById("citySoonOn");if(c){var card=c.closest(".card");card.scrollIntoView({block:"start"});}},200);},300);})();
</script>
"""
open("admin.html", "w", encoding="utf-8").write(src.replace("</body>", harness + "</body>"))
PY
CH=$(command -v google-chrome || command -v chromium || command -v chromium-browser)
base="file://$PWD/frame.html"
while read -r name w h dpr q; do
  [ -z "$name" ] && continue
  src=$(python3 -c "import urllib.parse,sys;print(urllib.parse.quote(sys.argv[1],safe=''))" "$q")
  ww=$(( w + 20 < 600 ? 600 : w + 20 )); wh=$(( h + 20 ))
  "$CH" --headless=new --no-sandbox --disable-gpu --hide-scrollbars --no-first-run --user-data-dir="/tmp/prof-$name" \
    --allow-file-access-from-files --force-device-scale-factor="$dpr" --window-size="$ww,$wh" --virtual-time-budget=8000 \
    --screenshot="$out/$name.png" "$base?w=$w&h=$h&src=$src" >/dev/null 2>&1
  python3 - "$out/$name.png" "$w" "$h" "$dpr" <<'PY'
import sys
from PIL import Image
p,w,h,d=sys.argv[1],int(sys.argv[2]),int(sys.argv[3]),float(sys.argv[4])
im=Image.open(p); im.crop((0,0,int(w*d),int(h*d))).save(p)
PY
  [ -f "$out/$name.png" ] && echo "ok $name" || echo "MISSING $name"
done <<'LIST'
cities-1366 1366 900 1 ?x=1
cities-fill-1366 1366 900 1 ?fill=1
cities-light-1366 1366 900 1 ?theme=light
cities-390 390 1000 2 ?x=1
cities-fill-390 390 1000 2 ?fill=1
cities-off-390 390 1000 2 ?off=1
cities-320 320 1000 2 ?x=1
LIST
rm -f admin.html
