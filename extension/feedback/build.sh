#!/bin/bash
set -e
HERE=$(cd "$(dirname "$0")" && pwd)
EXT=$HERE
ROOT=$(cd "$HERE/../.." && pwd)
SDK=${SDK:-$ROOT/../.build/sdk}
JDK=${JDK:-$ROOT/../.build/jdk-17.0.21.1+2}
BT=$SDK/build-tools/33.0.2
AJ=$SDK/platforms/android-33/android.jar

"$BT/aapt2" compile --dir "$EXT/res" -o "$OUT/res.zip"
