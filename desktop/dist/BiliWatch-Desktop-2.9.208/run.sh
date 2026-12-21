#!/bin/sh
DIR=$(cd "$(dirname "$0")" && pwd)
JAVA=""
if [ -x "$DIR/runtime/bin/java" ]; then JAVA="$DIR/runtime/bin/java"
elif command -v java >/dev/null 2>&1; then JAVA="java"
else echo "找不到 Java。请安装 JRE 11+，或使用自带运行时的安装包。" >&2; exit 1; fi
exec "$JAVA" -Dbw.home="$HOME/.biliwatch" -Dfile.encoding=UTF-8 -jar "$DIR/BiliWatch.jar" "$@"
