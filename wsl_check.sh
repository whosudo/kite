#!/usr/bin/env bash
# 一键回归：detekt（只报新增问题）+ JVM 单元测试 + debug 构建。
#
# 这是改动后的最低验证线（AGENTS.md 五级回归里的前三级，都不需要设备/模拟器）。
# 涉及 UI 或协议层的改动，请另外跑一次 instrumented 测试。
#
# 用法：
#   wsl -d archlinux -- bash /mnt/e/1mycode/Myapp/wsl_check.sh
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

echo "=== 1/3 detekt（存量问题在 baseline 里，只卡新增）==="
bash ./gradlew detekt --console=plain

echo "=== 2/3 JVM 单元测试 ==="
bash ./gradlew testDebugUnitTest --console=plain

echo "=== 3/3 assembleDebug ==="
bash ./gradlew assembleDebug --console=plain

echo
echo "ALL GREEN"
