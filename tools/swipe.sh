#!/usr/bin/env bash
# 用法: swipe.sh x1 y1 x2 y2 [ms]
A=/home/sugar/Android/Sdk/platform-tools/adb
"$A" -s emulator-5556 shell input swipe "$1" "$2" "$3" "$4" "${5:-300}"
echo swiped