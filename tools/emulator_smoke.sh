#!/usr/bin/env bash
# 无头模拟器冒烟测试：等开机 → 装 APK → 启动 MainActivity → 截图
set -u
ADB=/home/sugar/Android/Sdk/platform-tools/adb
EMU=/home/sugar/Android/Sdk/emulator/emulator
APK=/mnt/e/1mycode/Myapp/app-release.apk
SER=emulator-5556

if ! "$ADB" devices | grep -q "$SER"; then
  echo "== launching emulator =="
  setsid nohup "$EMU" -avd std33 -no-window -no-audio -no-boot-anim -no-snapshot -no-metrics -gpu swiftshader_indirect -memory 2048 -port 5556 > /tmp/emulator.log 2>&1 &
fi

echo "== wait-for-device =="
"$ADB" -s "$SER" wait-for-device

echo "== wait boot_completed =="
for i in $(seq 1 60); do
  b=$("$ADB" -s "$SER" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')
  if [ "$b" = "1" ]; then echo "BOOTED after ~$((i*2))s"; break; fi
  sleep 2
done

echo "== install =="
"$ADB" -s "$SER" uninstall com.example.myapp >/dev/null 2>&1
"$ADB" -s "$SER" install -r -t "$APK" || exit 1

echo "== launch =="
"$ADB" -s "$SER" shell am start -W -n com.example.myapp/.MainActivity || exit 1
sleep 4

echo "== focus check =="
"$ADB" -s "$SER" shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'

echo "== screenshot =="
"$ADB" -s "$SER" exec-out screencap -p > /tmp/shot.png
ls -la /tmp/shot.png
cp /tmp/shot.png /mnt/e/1mycode/Myapp/emulator_shot.png
echo DONE