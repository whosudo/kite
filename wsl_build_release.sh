#!/usr/bin/env bash
set -e
export JAVA_HOME=/home/sugar/jdk17
export PATH="$JAVA_HOME/bin:$PATH"
export ANDROID_SDK_ROOT=/home/sugar/Android/Sdk
export ANDROID_HOME=/home/sugar/Android/Sdk
cd /mnt/e/1mycode/Myapp

# Preserve the Windows sdk.dir; point Gradle at the WSL SDK for this build only.
cp -f local.properties local.properties.winbak
printf 'sdk.dir=/home/sugar/Android/Sdk\n' > local.properties
restore() { mv -f local.properties.winbak local.properties; }
trap restore EXIT

echo "=== gradle assembleRelease (R8) ==="
bash ./gradlew assembleRelease --console=plain --stacktrace
echo "=== DONE ==="
ls -la app/build/outputs/apk/release/
