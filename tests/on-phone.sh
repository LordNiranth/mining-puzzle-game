#!/bin/bash
# Opens the app on a running emulator, checks that it stays open, updates, and starts again.
set -uo pipefail
app=com.lordniranth.miningpuzzle
mkdir -p shots
fail() { echo "FAILED: $1"; adb logcat -d > shots/log.txt; exit 1; }
adb install android/build/mining-puzzle.apk || fail install
adb logcat -c
for turn in 1 2; do
  adb shell am start -W -n $app/.MainActivity || fail start
  sleep 25
  adb exec-out screencap -p > shots/start$turn.png
  adb shell pidof $app > /dev/null || fail "the app closed on start $turn"
  adb shell am force-stop $app
done
adb logcat -d > shots/log.txt
grep -E "MiningPuzzle|chromium.*(Error|Uncaught)" shots/log.txt
grep -q "FATAL EXCEPTION" shots/log.txt && grep -A8 "FATAL EXCEPTION" shots/log.txt | grep -q $app && fail crash
grep -q "game 1 in use, newest [2-9]" shots/log.txt || fail "no update arrived"
grep -Eq "game ([2-9]|[1-9][0-9]+) in use" shots/log.txt || fail "the update was not used"
echo passed
