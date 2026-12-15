#!/usr/bin/env bash
set -e
# 生成签名用 keystore。密码从环境变量读取，绝不写死在仓库里。
: "${KITE_STORE_PASSWORD:?请先设置 KITE_STORE_PASSWORD}"
: "${KITE_KEY_ALIAS:=kite}"
: "${KITE_KEY_PASSWORD:=$KITE_STORE_PASSWORD}"
KEYSTORE_FILE="${KITE_KEYSTORE_FILE:-app/release.keystore}"
if [ -f "$KEYSTORE_FILE" ]; then
  echo "KEYSTORE EXISTS: $KEYSTORE_FILE"
else
  keytool -genkeypair -v -keystore "$KEYSTORE_FILE" -alias "$KITE_KEY_ALIAS" \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$KITE_STORE_PASSWORD" -keypass "$KITE_KEY_PASSWORD" \
    -dname "CN=Kite, OU=Personal, O=Personal, L=City, ST=State, C=CN"
  echo "KEYSTORE CREATED: $KEYSTORE_FILE"
fi
ls -la "$KEYSTORE_FILE"
