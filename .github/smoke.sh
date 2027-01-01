#!/usr/bin/env bash
# Installs the APK on a running emulator, plays a move and makes ten wishes, and fails if the game crashed.
set -euo pipefail
pkg=com.lexianne.wafuchess
mkdir -p shots

shot() { adb exec-out screencap -p > "shots/$1.png"; }

# Reading the save file needs root, which the emulator image allows. Switching drops the connection,
# so adb may report an error here even though it worked; the check is whether the shell is root.
adb root || true
for _ in $(seq 20); do
  adb wait-for-device
  [ "$(adb shell id -u 2> /dev/null | tr -d '\r')" = 0 ] && break
  sleep 1
done
[ "$(adb shell id -u | tr -d '\r')" = 0 ] || { echo "The emulator did not switch to root"; exit 1; }

adb install "$1"
adb logcat -c
# Android explains full screen mode once per device, in a dialog that would take the taps.
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell am start -W -n "$pkg/.MainActivity"
sleep 4
shot home

# Screen size in the landscape orientation the game runs in
read -r a b < <(adb shell wm size | tail -1 | grep -oE '[0-9]+x[0-9]+' | tr x ' ')
W=$((a > b ? a : b)); H=$((a > b ? b : a))
tap() { adb shell input tap "$1" "$2"; sleep "${3:-1}"; }
square() { # file 0-7, rank 1-8
  local cell=$((H * 348 / 360 / 8))
  tap $(((W + CUT) / 2 + cell * (2 * $1 - 7) / 2)) $((H / 2 + cell * (9 - 2 * $2) / 2)) "${3:-1}"
}
CUT=$(adb shell dumpsys display | grep -oE 'DisplayCutout\{insets=Rect\([0-9]+' | head -1 | grep -oE '[0-9]+$' || echo 0)

tap $((W * 3 / 4)) $((H / 4)) 2   # Battle
shot campaign
tap $((W / 3)) $((H / 4)) 2       # Stage 1
shot battle
square 4 2
shot battle-selected
square 4 4 4
shot battle-moved
adb shell input keyevent BACK; sleep 1
adb shell input keyevent BACK; sleep 1
tap $((W * 3 / 4)) $((H / 2)) 2   # Wish
shot wish
tap $((W * 9 / 10)) $((H * 92 / 100)) 1
shot wish-star
sleep 3
shot wish-result

# Check what the taps did, from the save file.
save=$(adb shell cat "/data/data/$pkg/shared_prefs/game.xml")
echo "$save"
grep -qE 'match.moves=[0-9]+,[0-9]+' <<< "$save" || { echo "No move and reply were saved"; exit 1; }
wishes=$(grep -oE 'log=[^&]*' <<< "$save" | grep -oE '[0-9]+:[a-z]+' | wc -l)
[ "$wishes" -eq 10 ] || { echo "Expected 10 wishes, saved $wishes"; exit 1; }

# The save must survive the app being closed.
adb shell am force-stop "$pkg"
adb shell am start -W -n "$pkg/.MainActivity"
sleep 3
shot restarted

if adb logcat -d | grep -E "FATAL EXCEPTION|ANR in $pkg"; then
  adb logcat -d | grep -A 30 "FATAL EXCEPTION"
  exit 1
fi
adb shell pidof "$pkg"
