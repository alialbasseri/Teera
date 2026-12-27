#!/bin/bash
# Android smoke check on an emulator (quick fixes, Dec 27): opens the debug APK, picks each
# language on the first-open picker, and keeps the crash log. Builds and checks only.
set -u
APK=$(ls teera/app/build/outputs/apk/debug/*.apk | head -1)
PKG=com.teera.app.debug
OUT=smoke-out; mkdir -p $OUT
adb install -r -g "$APK" > /dev/null
tap_text() { # tap the first node whose text contains $1
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
  adb pull /sdcard/ui.xml $OUT/ui.xml > /dev/null 2>&1
  python3 - "$1" <<'PY'
import re,sys,xml.etree.ElementTree as E
t=sys.argv[1]
try: r=E.parse('smoke-out/ui.xml').getroot()
except Exception: sys.exit(1)
for n in r.iter('node'):
  if t in (n.get('text') or '') or t in (n.get('content-desc') or ''):
    a=list(map(int,re.findall(r'\d+',n.get('bounds'))));print((a[0]+a[2])//2,(a[1]+a[3])//2);sys.exit(0)
sys.exit(1)
PY
}
for L in "English:en" "کوردی سۆرانی:ckb" "کوردی بادینی:bdn"; do
  name=${L%%:*}; code=${L##*:}
  adb shell pm clear $PKG > /dev/null; adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS 2>/dev/null
  adb logcat -c
  adb shell am start -W -n $PKG/com.teera.app.MainActivity > /dev/null
  sleep 25
  xy=$(tap_text "$name") && adb shell input tap $xy && echo "$code: tapped $xy" || echo "$code: picker word not found"
  sleep 20
  adb exec-out screencap -p > $OUT/$code.png
  if adb shell pidof $PKG > /dev/null; then echo "$code: app still running"; else echo "$code: APP CLOSED"; fi
  adb logcat -d > $OUT/logcat-$code.txt
  grep -n -A40 "FATAL EXCEPTION" $OUT/logcat-$code.txt | head -80 || true
done
