# 只保留清单里声明的入口类名，其余类允许压缩/改名（体积极小化）
-keep class com.bili.watch.youtube.YouTubeActivity { *; }
-keep class com.bili.watch.youtube.YtDetailActivity { *; }
-keepattributes *Annotation*
-dontwarn android.webkit.**
-repackageclasses ''
-allowaccessmodification
-overloadaggressively
