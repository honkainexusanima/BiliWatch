#!/bin/bash
set -e
ROOT=$(cd "$(dirname "$0")" && pwd)
SDK=${SDK:-/home/user/Doubao/chats/38455948808671234/.build/sdk}
JDK=${JDK:-/home/user/Doubao/chats/38455948808671234/.build/jdk-17.0.21.1+2}
BT=$SDK/build-tools/33.0.2
AJ=$SDK/platforms/android-33/android.jar
export JAVA_HOME=$JDK
export PATH=$JDK/bin:$BT:$PATH
OUT=$ROOT/build
rm -rf "$OUT"; mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"
echo "[1/6] aapt2 compile"
"$BT/aapt2" compile --dir "$ROOT/res" -o "$OUT/res.zip"
[ -d "$ROOT/assets" ] || mkdir -p "$ROOT/assets"
echo "[2/6] aapt2 link"
"$BT/aapt2" link -o "$OUT/base.apk" -I "$AJ" --manifest "$ROOT/AndroidManifest.xml" \
  --java "$OUT/gen" --auto-add-overlay -A "$ROOT/assets" "$OUT/res.zip"
echo "[3/6] javac"
find "$ROOT/src" -name '*.java' > "$OUT/sources.txt"
find "$OUT/gen" -name '*.java' >> "$OUT/sources.txt"
if ! javac -g:none -source 8 -target 8 -encoding UTF-8 -bootclasspath "$AJ:$BT/core-lambda-stubs.jar" -d "$OUT/classes" @"$OUT/sources.txt" > "$OUT/javac.log" 2>&1; then
  cat "$OUT/javac.log"; echo "COMPILE FAILED"; exit 1
fi
cat "$OUT/javac.log"
echo "[4/6] d8"
find "$OUT/classes" -name '*.class' > "$OUT/classes.txt"
"$JAVA_HOME/bin/java" -cp "$BT/lib/d8.jar" com.android.tools.r8.R8 \
  --release --min-api 24 --lib "$AJ" --pg-conf "$ROOT/tools/keep.pro" \
  --output "$OUT/dex" @"$OUT/classes.txt" 
echo "[4.5/6] slim dex (drop debug info)"
bash "$ROOT/tools/slimdex.sh" "$OUT/dex/classes.dex" || echo "WARN: slimdex failed, keep original dex"
echo "[5/6] package"
cp "$OUT/base.apk" "$OUT/unsigned.apk"
python3 "$ROOT/tools/zipzopfli.py" "$OUT/base.apk" "$OUT/dex/classes.dex" "$OUT/unsigned.apk"
echo "[6/6] align + sign"
"$BT/zipalign" -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
KS=$ROOT/keystore.jks
if [ ! -f "$KS" ]; then
  keytool -genkeypair -keystore "$KS" -storepass biliwatch -keypass biliwatch \
    -alias biliwatch -keyalg RSA -keysize 2048 -validity 36500 \
    -dname "CN=Bili Watch, OU=ThirdParty, O=Unofficial, L=Baoji, ST=Shaanxi, C=CN" >/dev/null 2>&1
fi
"$BT/apksigner" sign --v1-signing-enabled=false --v3-signing-enabled=false --ks "$KS" --ks-pass pass:biliwatch --key-pass pass:biliwatch \
  --out "$OUT/BiliWatch.apk" "$OUT/aligned.apk"
"$BT/zipalign" -c 4 "$OUT/BiliWatch.apk"
echo "[7/7] trim sig padding"
python3 "$ROOT/tools/strip_sigpad.py" "$OUT/BiliWatch.apk" "$OUT/slim.apk" >/dev/null
mv "$OUT/slim.apk" "$OUT/BiliWatch.apk"
"$BT/apksigner" verify --min-sdk-version 24 "$OUT/BiliWatch.apk"
"$BT/zipalign" -c 4 "$OUT/BiliWatch.apk"
echo "OK: $OUT/BiliWatch.apk"
ls -lh "$OUT/BiliWatch.apk"
