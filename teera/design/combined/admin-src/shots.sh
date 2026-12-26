#!/usr/bin/env bash
# Admin page pictures for the combined test (sample data; preview only, not part of the game).
set -u
cd "$(dirname "$0")"; out=../admin; mkdir -p "$out"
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
ads-1366 1366 1700 1 ?page=ads
ads-390 390 1700 2 ?page=ads
ads-320 320 1400 2 ?page=ads
ads-light-1366 1366 1200 1 ?page=ads&theme=light
settings-1366 1366 1700 1 ?page=settings
settings-390 390 1700 2 ?page=settings
shop-1366 1366 1700 1 ?page=shop
shop-390 390 1700 2 ?page=shop
players-1366 1366 1200 1 ?page=players
players-390 390 1500 2 ?page=players
audit-1366 1366 900 1 ?page=audit
audit-390 390 1200 2 ?page=audit
guide-1366 1366 900 1 ?page=shop&q=متجر
guide-390 390 844 2 ?page=shop&q=متجر
guide-words-390 390 844 2 ?page=messages&q=كلام الإشعارات
guide-words-1366 1366 900 1 ?page=messages&q=كلام الإشعارات
shop-320 320 1700 2 ?page=shop
season-390 390 1700 2 ?page=season
season-1366 1366 1500 1 ?page=season
stores-1366 1366 1200 1 ?page=stores
dash-1366 1366 1200 1 ?page=dash
analytics-1366 1366 1400 1 ?page=analytics
analytics-390 390 1400 2 ?page=analytics
updates-1366 1366 1400 1 ?page=updates
updates-390 390 1400 2 ?page=updates
texts-1366 1366 1400 1 ?page=texts
texts-390 390 1400 2 ?page=texts
LIST
