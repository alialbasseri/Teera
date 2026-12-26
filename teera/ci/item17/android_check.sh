#!/bin/sh
# Item 17 on an Android emulator with a punch-hole camera (as the Realme): the game as it is,
# then with full screen on (bars hidden, still clear of the camera), then a swipe at the edge.
set -x
OUT=${OUT:-android-shots}; mkdir -p "$OUT"
PKG=com.teera.app.debug
# Let the emulator settle (its launcher is slow to wake), so no system notice sits over the game.
sleep 60
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS
adb install -r app/build/outputs/apk/debug/*.apk
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
# Android's own one-time "Viewing full screen" notice, seen once on a real phone: marked as seen here.
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell cmd overlay enable com.android.internal.display.cutout.emulation.hole || true
sleep 5
adb shell am start -n $PKG/com.teera.app.MainActivity
sleep 35
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS
# The first-open sign-in card: «أنا جديد، بعدين».
adb shell input tap 540 1712
sleep 5
adb exec-out screencap -p > "$OUT/android-1-full-screen-off.png"
adb shell am force-stop $PKG
cat > /tmp/on.sh <<'X'
f=shared_prefs/dominoes.xml
if [ -f $f ]; then sed -i 's#</map>#    <boolean name="fullScreen" value="true" />\n</map>#' $f
else mkdir -p shared_prefs; printf '<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map>\n    <boolean name="fullScreen" value="true" />\n</map>\n' > $f; fi
cat $f
X
adb push /tmp/on.sh /data/local/tmp/on.sh
adb shell chmod 644 /data/local/tmp/on.sh
adb shell run-as $PKG sh /data/local/tmp/on.sh
adb shell am start -n $PKG/com.teera.app.MainActivity
sleep 30
adb exec-out screencap -p > "$OUT/android-2-full-screen-on.png"
adb shell input swipe 540 2 540 700 300
sleep 1
adb exec-out screencap -p > "$OUT/android-3-swipe-from-top.png"
sleep 5
adb exec-out screencap -p > "$OUT/android-4-bars-hide-again.png"
adb shell dumpsys window | grep -iE "mInsetsSourceProvider|statusBars|navigationBars|isVisible" | head -40 > "$OUT/android-log.txt" || true
ls -la "$OUT"
