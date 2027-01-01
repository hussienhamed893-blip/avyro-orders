#!/bin/bash
# Builds one signed APK with the Android SDK tools directly: no Gradle, no network.
set -e
umask 077
JAVA_HOME=${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk-amd64}
if [ -z "$BT" ]; then
  if [ -n "$ANDROID_HOME" ] && [ -d "$ANDROID_HOME/build-tools/35.0.0" ]; then
    BT="$ANDROID_HOME/build-tools/35.0.0"
  elif [ -n "$ANDROID_HOME" ] && [ -d "$ANDROID_HOME/build-tools/34.0.0" ]; then
    BT="$ANDROID_HOME/build-tools/34.0.0"
  else
    BT=/opt/android-sdk/build-tools/35.0.0
  fi
fi
if [ -z "$JAR" ]; then
  if [ -n "$ANDROID_HOME" ] && [ -f "$ANDROID_HOME/platforms/android-34/android.jar" ]; then
    JAR="$ANDROID_HOME/platforms/android-34/android.jar"
  else
    JAR=/opt/android-sdk/platforms/android-34/android.jar
  fi
fi
APP=$(cd "$(dirname "$0")" && pwd)
OUT=$APP/out
NAME=Orders2-v5.2.apk
KS_DIR=/home/antigravity/orders2-release-keys
KS_FILE=${KS_FILE:-$KS_DIR/release.jks}

if [ -z "$KS_PASS" ] && [ -s "$KS_DIR/ks.env" ]; then
  KS_PASS=$(cat "$KS_DIR/ks.env")
fi
if [ -z "$KS_PASS" ]; then
  echo "KS_PASS is not set and $KS_DIR/ks.env is missing." >&2
  exit 2
fi
export KS_PASS

rm -rf "$OUT"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"
export PATH="$JAVA_HOME/bin:$PATH"

"$BT/aapt2" compile --dir "$APP/res" -o "$OUT/res.zip"
"$BT/aapt2" link -o "$OUT/base.apk" -I "$JAR" \
  --manifest "$APP/AndroidManifest.xml" --java "$OUT/gen" \
  --min-sdk-version 29 --target-sdk-version 34 \
  --version-code 43 --version-name 5.2 --auto-add-overlay "$OUT/res.zip"

find "$APP/src" "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
javac -Xlint:all -encoding UTF-8 -source 1.8 -target 1.8 \
  -classpath "$JAR" -d "$OUT/classes" @"$OUT/sources.txt"

"$BT/d8" --release --lib "$JAR" --min-api 29 --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class')
(cd "$OUT/dex" && zip -q "$OUT/base.apk" classes.dex)
"$BT/zipalign" -f -p 4 "$OUT/base.apk" "$OUT/aligned.apk"

"$BT/apksigner" sign --ks "$KS_FILE" \
  --ks-pass env:KS_PASS --key-pass env:KS_PASS \
  --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true \
  --out "$OUT/$NAME" "$OUT/aligned.apk"

"$BT/apksigner" verify --print-certs "$OUT/$NAME" | head -6
"$BT/aapt2" dump badging "$OUT/$NAME" | head -3
ls -l "$OUT/$NAME"
