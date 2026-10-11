#!/usr/bin/env bash
# 生成 / 刷新 detekt baseline。
#
# baseline 的用途：存量问题全部登记在案，之后 detekt 只报"新增"的问题。
# 因此**只应在主动清理了一批历史问题之后**才重新生成；日常改动不要跑这个脚本，
# 否则新引入的坏味道会被顺手洗进 baseline，detekt 就失效了。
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

echo "=== 生成 detekt baseline（会覆盖 app/detekt-baseline.xml）==="
bash ./gradlew detektBaseline --console=plain
