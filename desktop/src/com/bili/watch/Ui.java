package com.bili.watch;

/** 桌面端替身：只保留 Net/BiliApi 用到的后台任务与数字格式化。 */
public final class Ui {
    public static void bg(Runnable r) {
        Thread t = new Thread(r, "bw-bg");
        t.setDaemon(true);
        t.start();
    }

    public static String num(long v) {
        if (v >= 100000000L) return String.format(java.util.Locale.US, "%.1f亿", v / 100000000f);
        if (v >= 10000L) return String.format(java.util.Locale.US, "%.1f万", v / 10000f);
        return String.valueOf(v);
    }

    private Ui() {
    }
}
