#!/usr/bin/env bash
# 用法: tap.sh X Y
A=/home/sugar/Android/Sdk/platform-tools/adb
"$A" -s emulator-5556 shell input tap "$1" "$2"
echo "tapped $1 $2"