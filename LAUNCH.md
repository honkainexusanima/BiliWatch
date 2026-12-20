# 桌面版启动脚本（低内存参数）

BiliWatch 桌面版默认内存参数写在 `run.sh`、`BiliWatch.bat`、deb 的 `biliwatch`、macOS 的 `BiliWatch.app/Contents/MacOS/BiliWatch` 里：

```
-Xms16m -Xmx192m -Xss512k -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ReservedCodeCacheSize=32m -XX:MaxMetaspaceSize=96m -XX:CompressedClassSpaceSize=32m
```

直接 `java -jar BiliWatch.jar` 不会带上这些参数。
