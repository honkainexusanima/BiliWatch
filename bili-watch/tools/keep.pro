-dontwarn **
-keep class com.bili.watch.App { *; }
-keep class com.bili.watch.*Activity { <init>(); }
-keep class com.bili.watch.ExtFileProvider { *; }
-keep class com.bili.watch.ScanSessionProvider { *; }
-keep class * extends android.content.ContentProvider { *; }
-keep class com.bili.watch.* extends android.app.Activity { <init>(); }
-repackageclasses 'o'
-optimizationpasses 10
-adaptclassstrings
-overloadaggressively
-allowaccessmodification
-mergeinterfacesaggressively
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
    public static *** w(...);
    public static *** e(...);
}
