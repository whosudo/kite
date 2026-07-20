#!/usr/bin/env bash
set -e
export JAVA_HOME=/home/sugar/jdk17
export PATH="$JAVA_HOME/bin:$PATH"
cd /mnt/e/1mycode/Myapp/app
if [ -f release.keystore ]; then
  echo "KEYSTORE EXISTS"
else
  keytool -genkeypair -v -keystore release.keystore -alias myapp \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass ***REMOVED*** -keypass ***REMOVED*** \
    -dname "CN=MyApp, OU=Personal, O=Personal, L=City, ST=State, C=CN"
  echo "KEYSTORE CREATED"
fi
ls -la release.keystore
