#!/bin/bash
set -e
ROOT=$(cd "$(dirname "$0")/../.." && pwd)
EXT=$ROOT/extension/scan
SDK=${SDK:-/home/user/Doubao/chats/38455948808671234/.build/sdk}
JDK=${JDK:-/home/user/Doubao/chats/38455948808671234/.build/jdk-17.0.21.1+2}
BT=$SDK/build-tools/33.0.2
AJ=$SDK/platforms/android-33/android.jar
export JAVA_HOME=$JDK
export PATH=$JDK/bin:$BT:$PATH
OUT=$EXT/build
rm -rf "$OUT"; mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

"$BT/aapt2" compile --dir "$EXT/res" -o "$OUT/res.zip"
"$BT/aapt2" link -o "$OUT/base.apk" -I "$AJ" --manifest "$EXT/AndroidManifest.xml" \
  --java "$OUT/gen" --auto-add-overlay "$OUT/res.zip"

find "$EXT/src" -name '*.java' > "$OUT/sources.txt"
find "$OUT/gen" -name '*.java' >> "$OUT/sources.txt"
javac -source 8 -target 8 -encoding UTF-8 -cp "$ROOT/libs/zxing-core.jar" \
  -bootclasspath "$AJ:$BT/core-lambda-stubs.jar" \
  -d "$OUT/classes" @"$OUT/sources.txt"

find "$OUT/classes" -name '*.class' > "$OUT/classes.txt"
"$JDK/bin/java" -cp "$BT/lib/d8.jar" com.android.tools.r8.R8 \
  --release --min-api 19 --lib "$AJ" --pg-conf "$EXT/proguard-rules.pro" \
  --output "$OUT/dex" @"$OUT/classes.txt" "$ROOT/libs/zxing-core.jar"

cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q -j "$OUT/unsigned.apk" classes.dex)
"$BT/zipalign" -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
"$BT/apksigner" sign --ks "$ROOT/keystore.jks" --ks-pass pass:biliwatch \
  --key-pass pass:biliwatch --out "$OUT/BiliWatch-Scan-ext.apk" "$OUT/aligned.apk"
"$BT/zipalign" -c 4 "$OUT/BiliWatch-Scan-ext.apk"
echo "OK: $OUT/BiliWatch-Scan-ext.apk"
ls -lh "$OUT/BiliWatch-Scan-ext.apk"
