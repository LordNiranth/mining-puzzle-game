#!/bin/bash
# "game 0" in the log is the copy inside the app.
# Opens the app on a running emulator, checks that it stays open, updates, and starts again.
set -uo pipefail
app=com.lordniranth.miningpuzzle
mkdir -p shots
fail() { echo "FAILED: $1"; adb logcat -d > shots/log.txt; adb logcat -b crash -d | tail -60
  grep -E "$app|am_kill|am_proc_died|lowmemorykiller|DEBUG  |chromium" shots/log.txt | tail -80; exit 1; }
# Keeps a picture, and puts a small copy in the log.
shot() {
  adb exec-out screencap -p > shots/$1.png
  echo "SHOT $1 $(convert shots/$1.png -resize 360x -quality 70 jpg:- | base64 -w0)"
}
adb install android/build/mining-puzzle.apk || fail install
# Android's own "Viewing full screen" note would cover the game.
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell settings put global hide_error_dialogs 1
# On a phone that is still starting up, touches reach the page late and scroll it instead.
sleep 45
adb logcat -c
for turn in 1 2; do
  adb shell am start -W -n $app/.MainActivity || fail start
  sleep 25
  shot start$turn
  adb shell pidof $app > /dev/null || fail "the app closed on start $turn"
  # The big button on the main menu: Start digging, then Continue.
  # A slow emulator can put its own "isn't responding" note on top first: press Wait.
  if adb shell dumpsys window | grep -q "Application Not Responding"; then adb shell input tap 290 1340; sleep 4; fi
  adb shell input tap 430 1450; sleep 3
  shot playing$turn
  cmp -s shots/start$turn.png shots/playing$turn.png && fail "the main menu did not open the game on start $turn"
  if [ $turn = 1 ]; then
    # Drags the pieces onto the board. The next start must still show them there.
    adb shell input swipe 540 1975 540 1100 1200; sleep 3
    adb shell input swipe 200 1975 300 1450 1200; sleep 3
    adb shell input swipe 880 1975 800 1500 1200; sleep 3
    shot dragged
  fi
  adb shell am force-stop $app
done
adb logcat -d > shots/log.txt
grep -E "MiningPuzzle|chromium.*(Error|Uncaught)" shots/log.txt
grep -q "Uncaught" shots/log.txt && fail "an error in the page"
grep -q "FATAL EXCEPTION" shots/log.txt && grep -A8 "FATAL EXCEPTION" shots/log.txt | grep -q $app && fail crash
grep -q "game 0 in use, newest [1-9]" shots/log.txt || fail "no update arrived"
grep -Eq "game [1-9][0-9]* in use" shots/log.txt || fail "the update was not used"
echo passed
