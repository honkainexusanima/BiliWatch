#!/bin/sh
# BiliWatch 桌面版启动脚本：默认低内存参数（约 120MB 常驻），大图按目标尺寸解码。
DIR=$(cd "$(dirname "$0")" && pwd)
JAVA=""
if [ -x "$DIR/runtime/bin/java" ]; then JAVA="$DIR/runtime/bin/java"
elif command -v java >/dev/null 2>&1; then JAVA="java"
else echo "找不到 Java。请安装 JRE 11+，或使用自带运行时的安装包。" >&2; exit 1; fi
JVM="-Xms16m -Xmx192m -Xss512k -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ReservedCodeCacheSize=32m -XX:MaxMetaspaceSize=96m -XX:CompressedClassSpaceSize=32m"
exec "$JAVA" $JVM -Dbw.home="$HOME/.biliwatch" -Dfile.encoding=UTF-8 -jar "$DIR/BiliWatch.jar" "$@"
