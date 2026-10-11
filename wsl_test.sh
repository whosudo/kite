#!/usr/bin/env bash
# 跑 JVM 单元测试（app/src/test/，秒级、不需要设备/模拟器）。
# 覆盖密钥轮换、SSE 解析、baseUrl 归一化、DTO 往返、记忆去重、迁移、导入导出等纯逻辑。
#
# 用法：
#   wsl -d archlinux -- bash /mnt/e/1mycode/Myapp/wsl_test.sh              # 全部单测
#   wsl -d archlinux -- bash /mnt/e/1mycode/Myapp/wsl_test.sh --tests '*KeyRotation*'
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

echo "=== gradle testDebugUnitTest $* ==="
bash ./gradlew testDebugUnitTest --console=plain "$@"
