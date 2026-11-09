#!/usr/bin/env bash
# 用法: snap.sh <name> [wait_sec]
set -u
A=/home/sugar/Android/Sdk/platform-tools/adb
S=emulator-5556
sleep "${2:-1}"
"$A" -s "$S" exec-out screencap -p > "/mnt/e/1mycode/Myapp/new-ui/$1.png"
echo "saved $1.png"