#!/usr/bin/env bash
set -u
A=/home/sugar/Android/Sdk/platform-tools/adb
S=emulator-5556
"$A" -s "$S" shell input keyevent 4
sleep 1
"$A" -s "$S" shell input swipe 360 1000 360 400 300
sleep 1
"$A" -s "$S" shell input swipe 360 1000 360 400 300
sleep 1
"$A" -s "$S" exec-out screencap -p > /mnt/e/1mycode/Myapp/new-ui/live_01_format.png
echo snapped