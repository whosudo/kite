#!/usr/bin/env bash
# 启动无头模拟器并安装 debug APK（供截图走查）
set -u
ADB=/home/sugar/Android/Sdk/platform-tools/adb
EMU=/home/sugar/Android/Sdk/emulator/emulator
SER=emulator-5556
APK=/mnt/e/1mycode/Myapp/app/build/outputs/apk/debug/app-debug.apk

"$ADB" -s "$SER" emu kill >/dev/null 2>&1
sleep 2
if ! "$ADB" devices | grep -q "$SER"; then
  echo "== launching emulator =="
  setsid nohup "$EMU" -avd std33 -no-window -no-audio -no-boot-anim -no-snapshot -no-metrics -gpu swiftshader_indirect -memory 2048 -port 5556 > /tmp/emulator.log 2>&1 &
fi
echo "== wait boot =="
"$ADB" -s "$SER" wait-for-device
for i in $(seq 1 90); do
  b=$("$ADB" -s "$SER" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')
  if [ "$b" = "1" ]; then echo "BOOTED ~$((i*2))s"; break; fi
  sleep 2
done
echo "== root + install =="
"$ADB" -s "$SER" root >/dev/null 2>&1
sleep 2
"$ADB" -s "$SER" wait-for-device
"$ADB" -s "$SER" uninstall com.example.myapp >/dev/null 2>&1
"$ADB" -s "$SER" install -r -t "$APK" || exit 1
echo SETUP_DONE