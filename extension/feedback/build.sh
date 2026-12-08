#!/bin/bash
set -e
HERE=$(cd "$(dirname "$0")" && pwd)
EXT=$HERE
ROOT=$(cd "$HERE/../.." && pwd)
SDK=${SDK:-$ROOT/../.build/sdk}
JDK=${JDK:-$ROOT/../.build/jdk-17.0.21.1+2}
BT=$SDK/build-tools/33.0.2
AJ=$SDK/platforms/android-33/android.jar
export JAVA_HOME=$JDK
export PATH=$JDK/bin:$BT:$PATH
OUT=$EXT/build
rm -rf "$OUT"; mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

"$BT/aapt2" compile --dir "$EXT/res" -o "$OUT/res.zip"
"$BT/aapt2" link -o "$OUT/base.apk" -I "$AJ" --manifest "$EXT/AndroidManifest.xml" \
  --java "$OUT/gen" --auto-add-overlay -A "$EXT/assets" "$OUT/res.zip"

find "$EXT/src" -name '*.java' > "$OUT/sources.txt"
find "$OUT/gen" -name '*.java' >> "$OUT/sources.txt"
javac -source 8 -target 8 -encoding UTF-8 -bootclasspath "$AJ:$BT/core-lambda-stubs.jar" \
  -d "$OUT/classes" @"$OUT/sources.txt"

find "$OUT/classes" -name '*.class' > "$OUT/classes.txt"
"$JDK/bin/java" -cp "$BT/lib/d8.jar" com.android.tools.r8.R8 \
  --release --min-api 19 --lib "$AJ" --pg-conf "$EXT/proguard-rules.pro" \
  --output "$OUT/dex" @"$OUT/classes.txt"

cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q -j "$OUT/unsigned.apk" classes.dex)
"$BT/zipalign" -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
"$BT/apksigner" sign --ks "$ROOT/keystore.jks" --ks-pass pass:biliwatch \
  --key-pass pass:biliwatch --out "$OUT/BiliWatch-Feedback-ext-1.0.apk" "$OUT/aligned.apk"
"$BT/zipalign" -c 4 "$OUT/BiliWatch-Feedback-ext-1.0.apk"
echo "OK: $OUT/BiliWatch-Feedback-ext-1.0.apk"
ls -lh "$OUT/BiliWatch-Feedback-ext-1.0.apk"
