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

for way in swipe steps; do
  adb shell pm clear $app
  adb shell am start -W -n $app/.MainActivity
  sleep 14
  shot $way-before
  if [ $way = swipe ]; then adb shell input swipe 540 1975 540 1100 1200
  else adb shell 'input motionevent DOWN 540 1975; for y in 1950 1900 1800 1700 1600 1500 1400 1300 1200 1100; do input motionevent MOVE 540 $y; done; input motionevent UP 540 1100'; fi
  sleep 3
  shot $way-after
  adb shell am force-stop $app; sleep 2
done
adb logcat -d | grep -E "PROBE|MiningPuzzle|Uncaught" | cut -c1-420
echo "== crash"; adb logcat -b crash -d | tail -40
