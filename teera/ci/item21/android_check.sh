#!/bin/sh
# Item 21 on an Android emulator: Teera opened the way a game center opens it (the package's
# launcher entry), a game with bots, the phone's screen timeout at 15 seconds, and nobody
# touching it. The screen must stay on at the table, and go off on the home page as usual.
# Then the season's icon: switched when the app goes out of sight, and the app still opens
# from the game center's way afterwards. Nothing here is deployed anywhere.
set -x
OUT=${OUT:-android-shots}; mkdir -p "$OUT"
PKG=com.teera.app.debug
HERE=$(cd "$(dirname "$0")" && pwd)
LOG="$OUT/item21-android-log.txt"
note() { echo "== $*" | tee -a "$LOG"; }
shot() { adb exec-out screencap -p > "$OUT/$1.png"; }
# Tap the first thing on screen that reads one of the words given; returns 1 if none is there.
tap() {
  rm -f /tmp/ui.xml; adb shell rm -f /sdcard/ui.xml; timeout 90 adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
  timeout 15 adb pull /sdcard/ui.xml /tmp/ui.xml > /dev/null 2>&1
  xy=$(python3 "$HERE/tap.py" /tmp/ui.xml "$@")
  [ -z "$xy" ] && return 1
  adb shell input tap $xy
  return 0
}
awake() { adb shell dumpsys power | grep -m1 -oE "mWakefulness=[A-Za-z]+"; }
wake() { adb shell input keyevent KEYCODE_WAKEUP; sleep 1; adb shell wm dismiss-keyguard; sleep 1; }

sleep 60
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS
adb install -r app/build/outputs/apk/debug/*.apk
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
adb shell settings put secure immersive_mode_confirmations confirmed
# Kept on while the check finds its way to the table; the real phone's 15 s comes once there.
adb shell svc power stayon true
adb shell settings put system screen_off_timeout 600000
# A real phone: the screen goes off after 15 seconds, and is not kept on by the charger.
phone_timeout() {
  adb shell settings put global stay_on_while_plugged_in 0
  adb shell svc power stayon false
  adb shell settings put system screen_off_timeout 15000
  note "Phone now turns its screen off after $(adb shell settings get system screen_off_timeout) ms untouched"
}
helper_on() { adb shell svc power stayon true; adb shell settings put system screen_off_timeout 600000; }
texts() { rm -f /tmp/ui.xml; adb shell rm -f /sdcard/ui.xml; timeout 90 adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1; timeout 15 adb pull /sdcard/ui.xml /tmp/ui.xml > /dev/null 2>&1; note "On screen: $(grep -oE 'text="[^"]+"' /tmp/ui.xml | head -12 | tr '\n' ' ')"; }

# A player who has played before keeps their name on the phone: given here, so the check does
# not wait on the test server's name check (that has its own tests, item 16).
cat > /tmp/name.sh <<'X'
mkdir -p shared_prefs
printf '<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map>\n    <string name="playerName">علي فحص</string>\n    <boolean name="askedNotifications" value="true" />\n</map>\n' > shared_prefs/dominoes.xml
cat shared_prefs/dominoes.xml
X
adb push /tmp/name.sh /data/local/tmp/name.sh
adb shell chmod 644 /data/local/tmp/name.sh
adb shell run-as $PKG sh /data/local/tmp/name.sh | tee -a "$LOG"

# 1. Opened as a game center opens it: the package's launcher entry, not a named screen.
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1
sleep 35
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS
# To the table the way a new player gets there, whatever shows first: the first-open tour
# («تخطّى»), the sign-in card («أنا جديد، بعدين»), the day's gift, a first name, then «ويا البوتات» and «متوسط».
seated=0
typed=
gifted=
for i in $(seq 1 20); do
  rm -f /tmp/ui.xml; adb shell rm -f /sdcard/ui.xml; timeout 90 adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1; timeout 15 adb pull /sdcard/ui.xml /tmp/ui.xml > /dev/null 2>&1
  if grep -q 'text="Gmail"' /tmp/ui.xml; then
    note "Teera not on screen (step $i): opened again the game center's way"
    adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1; sleep 12; continue
  fi
  [ $i -eq 1 ] && { texts; shot item21-1-first-open; }
  if grep -q 'text="شنو اسمك؟"' /tmp/ui.xml; then
    if [ -z "$typed" ]; then tap "class:EditText"; sleep 1; adb shell input text "Ci$(date +%H%M%S)"; typed=1; fi
    sleep 6; tap "=يلا"; sleep 4; continue
  fi
  if grep -q 'text="متوسط"' /tmp/ui.xml; then tap "متوسط"; sleep 8; seated=1; break; fi
  tap "تخطّى" && { sleep 3; continue; }
  tap "أنا جديد، بعدين" && { sleep 3; continue; }
  tap "ويا البوتات" && { sleep 3; continue; }
  # The day's gift page (daily login) on a first open: take the gift, or close the page.
  if [ -z "$gifted" ] && tap "هدية اليوم"; then gifted=1; sleep 4; continue; fi
  adb shell input keyevent KEYCODE_BACK
  sleep 3
done
note "Reached the table: $seated"
shot item21-2-table
phone_timeout
note "Teera's window flags (KEEP_SCREEN_ON must be there):"
adb shell dumpsys window windows | grep -A25 "Window{.*$PKG/" | grep -m2 -oE "fl=[A-Z_ ]+" | tee -a "$LOG"
note "At the table, untouched for 45 s (the phone's timeout is 15 s)..."
sleep 45
note "Screen after 45 s at the table: $(awake)  (Awake = kept on)"
shot item21-3-table-after-45s
note "Android's game state and game modes for Teera:"
adb shell dumpsys game 2>&1 | grep -i -A8 "teera" | head -40 >> "$LOG"

# 3. Out of sight (home button): the season's icon switches now.
wake
helper_on
adb shell input keyevent KEYCODE_HOME
sleep 6
note "Launcher entries now (WinterIcon through the winter season):"
adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER 2>/dev/null | grep -i teera | tee -a "$LOG"
note "Enabled and disabled entries:"
adb shell dumpsys package $PKG | grep -A3 -E "enabledComponents|disabledComponents" | tee -a "$LOG"
# The launcher's app list, to see the icon itself.
adb shell input swipe 540 1900 540 400 300
sleep 3
shot item21-4-launcher-apps
adb shell input keyevent KEYCODE_HOME
sleep 2

# 4. Opened again the game center's way after the switch: it must still open, straight to the game.
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1
sleep 8
shot item21-5-opened-again-after-icon-switch
note "Teera on top after the second open: $(adb shell dumpsys activity activities | grep -m1 -E 'ResumedActivity')"
texts

# 5. The home page, untouched: the screen goes off as usual (no battery drawn for nothing).
adb shell am force-stop $PKG
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1
sleep 20
for i in 1 2; do tap "تخطّى" && sleep 3; tap "أنا جديد، بعدين" && sleep 3; done
texts
shot item21-6-home-before-wait
phone_timeout
note "On the home page, untouched for 35 s..."
sleep 35
note "Screen after 35 s on the home page: $(awake)  (Asleep or Dozing = went off as it should)"
wake
# The app's main icon, as Android's settings (and game centers) draw it.
helper_on
wake
adb shell am start -a android.settings.APPLICATION_DETAILS_SETTINGS -d package:$PKG
sleep 6
shot item21-7-app-info-main-icon
note "Crashes, if any:"
adb logcat -d -b crash | tail -40 | tee -a "$LOG"
ls -la "$OUT"
