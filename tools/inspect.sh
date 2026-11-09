#!/usr/bin/env bash
set -u
A=/home/sugar/Android/Sdk/platform-tools/adb
S=emulator-5556
"$A" -s "$S" shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
echo "=== visible text ==="
"$A" -s "$S" shell cat /sdcard/ui.xml | tr '>' '>\n' | grep -o 'text="[^"]\{1,\}"' | head -50
echo "=== logcat tail (errors) ==="
"$A" -s "$S" logcat -d -t 400 | grep -iE "myapp|Exception|FATAL|http|401|400" | tail -30