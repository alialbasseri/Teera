#!/usr/bin/env bash
# Item 29: the admin page's cup ceremony card in Chrome, desktop and phone widths (preview only).
set -u
cd "$(dirname "$0")"; out=../admin; mkdir -p "$out"
# The page as the server serves it, with the preview harness after it.
sed 's#</body>##; s#</html>##' ../../../room/src/main/resources/admin/index.html > admin.html
cat harness.html >> admin.html; echo "</body></html>" >> admin.html
CH=$(command -v google-chrome || command -v chromium || command -v chromium-browser)
base="file://$PWD/frame.html"
while read -r name w h dpr; do
  [ -z "$name" ] && continue
  ww=$(( w + 20 < 600 ? 600 : w + 20 )); wh=$(( h + 20 ))
  "$CH" --headless=new --no-sandbox --disable-gpu --hide-scrollbars --no-first-run --user-data-dir="/tmp/prof-$name" \
    --allow-file-access-from-files --force-device-scale-factor="$dpr" --window-size="$ww,$wh" --virtual-time-budget=8000 \
    --screenshot="$out/$name.png" "$base?w=$w&h=$h" >/dev/null 2>&1
  python3 - "$out/$name.png" "$w" "$h" "$dpr" <<'PY'
import sys
from PIL import Image
p,w,h,d=sys.argv[1],int(sys.argv[2]),int(sys.argv[3]),float(sys.argv[4])
im=Image.open(p); im.crop((0,0,int(w*d),int(h*d))).save(p)
PY
  [ -f "$out/$name.png" ] && echo "ok $name" || echo "MISSING $name"
done <<'LIST'
celebration-1366 1366 1100 1
celebration-390 390 1700 2
celebration-320 320 1700 2
LIST
