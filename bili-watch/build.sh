#!/bin/bash
set -e
ROOT=$(cd "$(dirname "$0")" && pwd)
SDK=${SDK:-/home/user/Doubao/chats/38455948808671234/.build/sdk}
JDK=${JDK:-/home/user/Doubao/chats/38455948808671234/.build/jdk-17.0.21.1+2}
BT=$SDK/build-tools/33.0.2
AJ=$SDK/platforms/android-33/android.jar
export JAVA_HOME=$JDK
export PATH=$JDK/bin:$BT:$PATH
# 两种口味：默认常规版（minSdk 24 / Android 7.0+），--lite 为低安卓兼容版（minSdk 19 / Android 4.4+）
LITE=0
for a in "$@"; do [ "$a" = "--lite" ] && LITE=1; done
if [ "$LITE" = "1" ]; then
  MIN_SDK=19; FLAVOR=lite; APK_NAME=BiliWatch-lite.apk; V1=true
else
  MIN_SDK=24; FLAVOR=regular; APK_NAME=BiliWatch.apk; V1=false
fi
echo "flavor=$FLAVOR minSdk=$MIN_SDK"
OUT=$ROOT/build
[ "$LITE" = "1" ] && OUT=$ROOT/build-lite
rm -rf "$OUT"; mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"
# 用临时清单改 minSdk 与版本名后缀，主清单保持不变
python3 - "$ROOT/AndroidManifest.xml" "$OUT/manifest.xml" "$MIN_SDK" "$FLAVOR" <<'PYEOF'
import re, sys
src, dst, minsdk, flavor = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4]
s = open(src, encoding="utf-8").read()
s = re.sub(r'android:minSdkVersion="[0-9]+"', 'android:minSdkVersion="%s"' % minsdk, s, count=1)
if flavor == "lite":
    s = re.sub(r'android:versionName="([^"]*)"', lambda m: 'android:versionName="%s-lite"' % m.group(1), s, count=1)
open(dst, "w", encoding="utf-8").write(s)
PYEOF
echo "[1/6] aapt2 compile"
"$BT/aapt2" compile --dir "$ROOT/res" -o "$OUT/res.zip"
[ -d "$ROOT/assets" ] || mkdir -p "$ROOT/assets"
echo "[2/6] aapt2 link"
"$BT/aapt2" link -o "$OUT/base.apk" -I "$AJ" --manifest "$OUT/manifest.xml" \
  --java "$OUT/gen" --auto-add-overlay -A "$ROOT/assets" "$OUT/res.zip"
echo "[3/6] javac"
find "$ROOT/src" -name '*.java' > "$OUT/sources.txt"
find "$OUT/gen" -name '*.java' >> "$OUT/sources.txt"
if ! javac -g:none -source 8 -target 8 -encoding UTF-8 -bootclasspath "$AJ:$BT/core-lambda-stubs.jar" -d "$OUT/classes" @"$OUT/sources.txt" > "$OUT/javac.log" 2>&1; then
  cat "$OUT/javac.log"; echo "COMPILE FAILED"; exit 1
fi
cat "$OUT/javac.log"
echo "[4/6] R8"
find "$OUT/classes" -name '*.class' > "$OUT/classes.txt"
# 优先用独立新版 R8（比 build-tools 里那个 3.3 收得更狠：类合并/更彻底的内联），没有就退回 d8.jar 里的
R8JAR=$ROOT/tools/r8-9.6.3.jar
if [ ! -s "$R8JAR" ]; then
  R8JAR=$ROOT/tools/.cache/r8-9.6.3.jar
  if [ ! -s "$R8JAR" ]; then
    mkdir -p "$ROOT/tools/.cache"
    curl -fsSL -m 180 -o "$R8JAR" \
      https://dl.google.com/dl/android/maven2/com/android/tools/r8/9.6.3/r8-9.6.3.jar || rm -f "$R8JAR"
  fi
  [ -s "$R8JAR" ] || R8JAR=$BT/lib/d8.jar
fi
echo "     R8 = $R8JAR"
"$JAVA_HOME/bin/java" -Xmx1g -cp "$R8JAR" com.android.tools.r8.R8 \
  --release --min-api $MIN_SDK --lib "$AJ" --pg-conf "$ROOT/tools/keep.pro" \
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
"$BT/apksigner" sign --v1-signing-enabled=$V1 --v2-signing-enabled=true --v3-signing-enabled=false \
  --ks "$KS" --ks-pass pass:biliwatch --key-pass pass:biliwatch \
  --out "$OUT/$APK_NAME" "$OUT/aligned.apk"
"$BT/zipalign" -c 4 "$OUT/$APK_NAME"
echo "[7/7] trim sig padding"
python3 "$ROOT/tools/strip_sigpad.py" "$OUT/$APK_NAME" "$OUT/slim.apk" >/dev/null
mv "$OUT/slim.apk" "$OUT/$APK_NAME"
"$BT/apksigner" verify --min-sdk-version $MIN_SDK "$OUT/$APK_NAME"
"$BT/zipalign" -c 4 "$OUT/$APK_NAME"
echo "OK: $OUT/$APK_NAME"
ls -lh "$OUT/$APK_NAME"
