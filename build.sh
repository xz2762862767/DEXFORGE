#!/usr/bin/env bash
# DEXFORGE · 手动打包脚本 (Termux / aarch64, 无 Gradle)
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT"

BUILD="$ROOT/build"
JAR="$BUILD/android.jar"
XZ="$ROOT/libs/xz-1.10.jar"
OUT="$BUILD/out"
APK_NAME="dexforge.apk"

if [ ! -f "$JAR" ]; then
  echo "!! 缺少 $JAR"
  exit 1
fi
if [ ! -f "$XZ" ]; then
  echo "!! 缺少 $XZ（XZ for Java，用于解压 frida-server）"
  exit 1
fi

echo "==> 清理"
rm -rf "$BUILD/classes" "$BUILD/dex" "$BUILD/gen" "$BUILD/res.zip" "$OUT"
mkdir -p "$BUILD/classes" "$BUILD/dex" "$BUILD/gen" "$OUT"

echo "==> 1/6 编译资源"
aapt2 compile --dir res -o "$BUILD/res.zip"

echo "==> 2/6 链接资源 + 生成 R.java"
aapt2 link \
  -o "$OUT/base.apk" \
  -I "$JAR" \
  --manifest AndroidManifest.xml \
  -A assets \
  --java "$BUILD/gen" \
  --min-sdk-version 23 \
  --target-sdk-version 34 \
  "$BUILD/res.zip"

echo "==> 3/6 编译 Java"
find java "$BUILD/gen" -name '*.java' > "$BUILD/sources.txt"
if ! javac -d "$BUILD/classes" \
  -source 8 -target 8 \
  -classpath "$JAR:$XZ" \
  @"$BUILD/sources.txt" 2> "$BUILD/javac.log"; then
  echo "!! javac 编译失败:"; cat "$BUILD/javac.log"; exit 1
fi
grep -v -e "bootstrap class path" -e "source value 8" -e "target value 8" "$BUILD/javac.log" || true

echo "==> 4/6 转 Dex"
find "$BUILD/classes" -name '*.class' > "$BUILD/classes.txt"
d8 --lib "$JAR" --min-api 23 --release \
  --output "$BUILD/dex" \
  @"$BUILD/classes.txt" "$XZ"

echo "==> 5/6 组装 APK"
cp "$OUT/base.apk" "$OUT/unsigned.apk"
( cd "$BUILD/dex" && zip -q -j "$OUT/unsigned.apk" classes.dex )

echo "==> 6/6 签名"
KS="$BUILD/dexforge.keystore"
if [ ! -f "$KS" ]; then
  keytool -genkeypair -keystore "$KS" -alias dexforge \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass forgeforge -keypass forgeforge \
    -dname "CN=DEXFORGE, OU=Lab, O=Antigem, L=CN, C=CN" >/dev/null 2>&1
fi

apksigner sign \
  --ks "$KS" --ks-pass pass:forgeforge --key-pass pass:forgeforge \
  --min-sdk-version 23 \
  --out "$ROOT/$APK_NAME" \
  "$OUT/unsigned.apk"

apksigner verify --min-sdk-version 23 "$ROOT/$APK_NAME"
echo "==> 完成: $ROOT/$APK_NAME"
ls -lh "$ROOT/$APK_NAME"
