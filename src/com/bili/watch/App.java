package com.bili.watch;

import android.app.Application;

public class App extends Application {
    private static App inst;

    @Override
    public void onCreate() {
        super.onCreate();
        inst = this;
        Prefs.init(this);
        Ui.applyMetrics(this);
        Net.init();
        Backup.bootstrap(this);
        ImageLoader.trimLater();
        CacheClean.auto(this);
        LiveReserve.start(this);
    }

    public static App get() {
        return inst;
    }
}
