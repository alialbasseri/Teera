#!/bin/sh
# Item 22 on an Android emulator: the table in the status bar (Live Update) for each state,
# seen from the home screen: the status bar's chip, then the notifications pulled down.
# Android 16 (API 36) shows Live Updates; API 34 is a phone before them (an ongoing notification).
set -x
OUT=${OUT:-android-shots}; mkdir -p "$OUT"
API=${API:-36}
PKG=com.teera.app.debug
sleep 60
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS
adb install -r app/build/outputs/apk/debug/*.apk
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
adb shell dumpsys package $PKG | grep -iE "POST_PROMOTED|POST_NOTIFICATIONS" > "$OUT/api$API-permissions.txt" || true
adb shell getprop ro.build.version.release_or_codename >> "$OUT/api$API-permissions.txt" || true
adb shell getprop ro.build.version.sdk_full >> "$OUT/api$API-permissions.txt" || true
# Arabic, the game's own language, kept as if picked: the first-open language picker (item 24) stays away.
cat > /tmp/lang.sh <<'X'
mkdir -p shared_prefs
printf '<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map>\n    <string name="language">ar</string>\n</map>\n' > shared_prefs/dominoes.xml
cat shared_prefs/dominoes.xml
X
adb push /tmp/lang.sh /data/local/tmp/lang.sh
adb shell chmod 644 /data/local/tmp/lang.sh
adb shell run-as $PKG sh /data/local/tmp/lang.sh
adb shell am start -n $PKG/com.teera.app.MainActivity
sleep 35
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS
# The first-open sign-in card: «أنا جديد، بعدين».
adb shell input tap 540 1712
sleep 4
for kind in mine wait lobby over streak watch watched; do
  adb shell am start -n $PKG/com.teera.app.MainActivity --es teeraLive $kind
  sleep 4
  adb shell input keyevent KEYCODE_HOME
  sleep 4
  adb exec-out screencap -p > "$OUT/api$API-$kind-1-home.png"
  # The lock screen too (power off and on: the screen locks with no PIN on an emulator).
  if [ "$kind" = "mine" ] || [ "$kind" = "wait" ]; then
    adb shell input keyevent KEYCODE_SLEEP; sleep 2; adb shell input keyevent KEYCODE_WAKEUP; sleep 3
    adb exec-out screencap -p > "$OUT/api$API-$kind-4-lock.png"
    adb shell wm dismiss-keyguard || true; sleep 2
  fi
  adb shell cmd statusbar expand-notifications
  sleep 3
  adb exec-out screencap -p > "$OUT/api$API-$kind-2-shade.png"
  adb shell dumpsys notification --noredact | grep -B2 -A60 "$PKG" | head -120 > "$OUT/api$API-$kind-notification.txt" || true
  adb shell cmd statusbar collapse
  sleep 2
  # Back in the app: it must go.
  adb shell am start -n $PKG/com.teera.app.MainActivity
  sleep 4
  adb shell dumpsys notification --noredact | grep -c "id=4242" > "$OUT/api$API-$kind-3-in-app-count.txt" || true
done
adb logcat -d | grep -iE "TeeraLive|AndroidRuntime|FATAL|com.teera" | tail -300 > "$OUT/api$API-logcat.txt" || true
ls -la "$OUT"
