#!/bin/bash
# 用 baksmali/smali 去掉 dex 调试信息并重新汇编，减小 dex（指令与逻辑完全不变）
set -e
ROOT=$(cd "$(dirname "$0")/.." && pwd)
JDK=${JDK:-/home/user/Doubao/chats/38455948808671234/.build/jdk-17.0.21.1+2}
DEX=$1
LIB=$ROOT/tools/smali
CP="$LIB/baksmali.jar:$LIB/smali.jar:$LIB/dexlib2.jar:$LIB/util.jar:$LIB/guava.jar:$LIB/jc.jar:$LIB/antlr.jar:$LIB/jsr305.jar"
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
"$JDK/bin/java" -Xmx512m -cp "$CP" org.jf.baksmali.Main d --debug-info false "$DEX" -o "$TMP/smali"
"$JDK/bin/java" -Xmx768m -cp "$CP" org.jf.smali.Main assemble "$TMP/smali" -o "$TMP/classes.dex"
if [ -s "$TMP/classes.dex" ]; then
  cp "$TMP/classes.dex" "$DEX"
fi
