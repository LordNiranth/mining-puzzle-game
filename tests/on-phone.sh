#!/bin/bash
# "game 0" in the log is the copy inside the app.
# Opens the app on a running emulator, checks that it stays open, updates, and starts again.
set -uo pipefail
app=com.lordniranth.miningpuzzle
mkdir -p shots
fail() { echo "FAILED: $1"; adb logcat -d > shots/log.txt; exit 1; }
# Keeps a picture, and puts a small copy in the log.
shot() {
  adb exec-out screencap -p > shots/$1.png
  echo "SHOT $1 $(convert shots/$1.png -resize 360x -quality 70 jpg:- | base64 -w0)"
}
adb install android/build/mining-puzzle.apk || fail install
# Android's own "Viewing full screen" note would cover the game.
adb shell settings put secure immersive_mode_confirmations confirmed
adb logcat -c

sleep 45 # let the phone finish starting up
adb shell am start -W -n $app/.MainActivity; sleep 12
for try in 1 2 3; do
  adb shell am force-stop $app; adb shell pm clear $app
  adb shell am start -W -n $app/.MainActivity
  sleep 9
  shot before$try
  adb shell input swipe 540 1975 540 1100 $((try*500))
  sleep 3
  shot after$try
done
adb shell am force-stop $app; adb shell am start -W -n $app/.MainActivity; sleep 8
shot again
adb logcat -d | grep -E '"PROBE|MiningPuzzle|Uncaught' | cut -c1-300
echo "== kills"; adb logcat -d -b all | grep -iE "$app|lowmemorykiller|webview" | grep -iE "kill|died|crash|finish|stop|lowmem|anr|WIN DEATH|fatal|proc" | cut -c1-260 | tail -60
adb shell getprop ro.build.version.sdk; adb shell cat /proc/meminfo | head -3; adb shell uptime
