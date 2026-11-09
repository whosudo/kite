#!/usr/bin/env bash
set -u
A=/home/sugar/Android/Sdk/platform-tools/adb
S=emulator-5556
"$A" -s "$S" shell am force-stop com.example.myapp
sleep 1
"$A" -s "$S" push /tmp/seed_prefs.xml /data/local/tmp/seed_prefs.xml
"$A" -s "$S" shell "cp /data/local/tmp/seed_prefs.xml /data/data/com.example.myapp/shared_prefs/ai_chat_data.xml; chown 10134:10134 /data/data/com.example.myapp/shared_prefs/ai_chat_data.xml; chmod 600 /data/data/com.example.myapp/shared_prefs/ai_chat_data.xml; wc -c /data/data/com.example.myapp/shared_prefs/ai_chat_data.xml"
"$A" -s "$S" shell monkey -p com.example.myapp -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
sleep 4
"$A" -s "$S" exec-out screencap -p > /mnt/e/1mycode/Myapp/new-ui/_probe2.png
echo SHOT_DONE