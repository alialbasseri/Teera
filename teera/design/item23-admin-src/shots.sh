#!/usr/bin/env bash
# Admin page pictures for the combined test (sample data; preview only, not part of the game).
set -u
cd "$(dirname "$0")"; out=../item23-admin; mkdir -p "$out"
CH=$(command -v google-chrome || command -v chromium || command -v chromium-browser)
base="file://$PWD/frame.html"
while read -r name w h dpr q; do
  [ -z "$name" ] && continue
  src=$(python3 -c "import urllib.parse,sys;print(urllib.parse.quote(sys.argv[1],safe=''))" "$q")
  ww=$(( w + 20 < 600 ? 600 : w + 20 )); wh=$(( h + 20 ))
  "$CH" --headless=new --no-sandbox --disable-gpu --hide-scrollbars --no-first-run --user-data-dir="/tmp/prof-$name" \
    --allow-file-access-from-files --force-device-scale-factor="$dpr" --window-size="$ww,$wh" --virtual-time-budget=8000 \
    --screenshot="$out/$name.png" "$base?w=$w&h=$h&src=$src" >/dev/null 2>&1
  # crop the frame to the page's own width (the window is never under 600 wide)
  python3 - "$out/$name.png" "$w" "$h" "$dpr" <<'PY'
import sys
from PIL import Image
p,w,h,d=sys.argv[1],int(sys.argv[2]),int(sys.argv[3]),float(sys.argv[4])
im=Image.open(p); im.crop((0,0,int(w*d),int(h*d))).save(p)
PY
  [ -f "$out/$name.png" ] && echo "ok $name" || echo "MISSING $name"
done <<'LIST'
features-1366 1366 1500 1 ?page=features
features-390 390 1700 2 ?page=features
features-320 320 1700 2 ?page=features
guide-view-390 390 844 2 ?page=features&q=طريقة عرض الطاولة
LIST
