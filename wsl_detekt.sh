#!/usr/bin/env bash
# 只跑 detekt（秒级）。存量问题登记在 app/detekt-baseline.xml，这里只报新增的。
#
# 刷新 baseline：wsl_detekt_baseline.sh
#   —— 只在主动清理了一批历史问题之后才刷新，日常改动不要跑，
#      否则新引入的坏味道会被顺手洗进 baseline，这道关卡就失效了。
set -e
export JAVA_HOME=/home/sugar/jdk17
export PATH="$JAVA_HOME/bin:$PATH"
export ANDROID_SDK_ROOT=/home/sugar/Android/Sdk
export ANDROID_HOME=/home/sugar/Android/Sdk
cd /mnt/e/1mycode/Myapp

cp -f local.properties local.properties.winbak
printf 'sdk.dir=/home/sugar/Android/Sdk\n' > local.properties
restore() { mv -f local.properties.winbak local.properties; }
trap restore EXIT

bash ./gradlew detekt --console=plain
