#!/bin/bash
# Android smoke check on an emulator (quick fixes, Dec 27): opens the debug APK in each language
# (kept on the phone as the game keeps it), and keeps the crash log. Builds and checks only.
set -u
APK=$(ls teera/app/build/outputs/apk/debug/*.apk | head -1)
PKG=com.teera.app.debug
OUT=smoke-out; mkdir -p $OUT
timeout 120 adb install -r -g "$APK" > /dev/null
for code in ar en ckb bdn; do
  adb shell am force-stop $PKG
  timeout 20 adb shell pm clear $PKG > /dev/null
  printf '<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map>\n    <string name="language">%s</string>\n    <string name="name">Tester</string>\n</map>\n' "$code" > /tmp/dominoes.xml
  adb push /tmp/dominoes.xml /data/local/tmp/dominoes.xml > /dev/null
  adb shell "run-as $PKG mkdir -p /data/data/$PKG/shared_prefs && run-as $PKG cp /data/local/tmp/dominoes.xml /data/data/$PKG/shared_prefs/dominoes.xml"
  adb logcat -c
  adb shell am start -n $PKG/com.teera.app.MainActivity > /dev/null
  sleep 40
  timeout 20 adb exec-out screencap -p > $OUT/$code.png
  if adb shell pidof $PKG > /dev/null; then echo "SMOKE $code: app still running"; else echo "SMOKE $code: APP CLOSED"; fi
  timeout 30 adb logcat -d > $OUT/logcat-$code.txt
  grep -E "FATAL EXCEPTION|AndroidRuntime|ANR in|Process: com.teera" -A30 $OUT/logcat-$code.txt | head -60 | sed "s/^/SMOKE $code | /" || true
done
exit 0
