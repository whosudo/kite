#!/usr/bin/env bash
set -u
A=/home/sugar/Android/Sdk/platform-tools/adb
S=emulator-5556
N="${1:-4}"
for i in $(seq 1 "$N"); do
  "$A" -s "$S" shell input swipe 360 900 360 250 250
  sleep 0.6
done
sleep 1
"$A" -s "$S" exec-out screencap -p > /mnt/e/1mycode/Myapp/new-ui/live_01_format.png
echo snapped