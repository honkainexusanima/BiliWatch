package com.bili.watch;

import android.app.Application;

public class App extends Application {
    private static App inst;

    @Override
    public void onCreate() {
        super.onCreate();
        inst = this;
        Prefs.init(this);
        Lang.init(this);
        Ui.applyMetrics(this);
        Icons.init(this);
        Net.init();
        Backup.bootstrap(this);
        ImageLoader.trimLater();
        Store.boot(this);
        CacheClean.auto(this);
        LiveReserve.start(this);
        Crash.install(this);
        if (Prefs.getBool("lang_need_dl", false)) {
            Prefs.setBool("lang_need_dl", false);
            android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
            h.postDelayed(() -> Ui.toast(this, "语言包需要重新下载：设置 → 界面 → 字体上面那条"), 900);
        }
        // 每个页面回到前台时补一遍自定义字体，换字体不用重进应用
        registerActivityLifecycleCallbacks(new android.app.Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(android.app.Activity a, android.os.Bundle b) {}
            @Override public void onActivityStarted(android.app.Activity a) {}
            @Override public void onActivityResumed(android.app.Activity a) { Font.attach(a); }
            @Override public void onActivityPaused(android.app.Activity a) {}
            @Override public void onActivityStopped(android.app.Activity a) {}
            @Override public void onActivitySaveInstanceState(android.app.Activity a, android.os.Bundle b) {}
            @Override public void onActivityDestroyed(android.app.Activity a) {}
        });
    }

    public static App get() {
        return inst;
    }
}
