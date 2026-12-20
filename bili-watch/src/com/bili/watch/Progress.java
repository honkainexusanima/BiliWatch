package com.bili.watch;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

/**
 * 长任务进度：在通知栏显示百分比/第几个账号，结束后变成完成或失败提示并自动消失。
 * 所有方法都可以在后台线程调用，内部只做通知更新。
 */
public final class Progress {

    private static final String CH = "bw_progress";

    private Progress() {}

    /** 一次任务的通知句柄。 */
    public static final class Ticket {
        private final Context c;
        private final int id;
        private final String name;
        private boolean closed;

        private Ticket(Context c, int id, String name) {
            this.c = c;
            this.id = id;
            this.name = name;
        }

        /** pct < 0 表示不确定进度（转圈）。 */
        public void update(String text, int pct) {
            if (closed) return;
            post(c, id, name, text, pct, true);
        }

        public void done(String text) {
            if (closed) return;
            closed = true;
            post(c, id, name, text == null ? "已完成" : text, -1, false);
        }

        public void fail(String text) {
            if (closed) return;
            closed = true;
            post(c, id, name, text == null ? "失败" : text, -1, false);
        }
    }

    public static Ticket begin(Context c, String name) {
        askPermission(c);
        ensureChannel(c);
        Ticket t = new Ticket(c.getApplicationContext(), nextId(),
                name == null || name.isEmpty() ? "任务" : name);
        post(t.c, t.id, t.name, "准备中…", -1, true);
        return t;
    }

    private static final java.util.concurrent.atomic.AtomicInteger SEQ =
            new java.util.concurrent.atomic.AtomicInteger(3000);

    private static int nextId() {
        return SEQ.incrementAndGet();
    }

    /** 通知被系统关掉时不打扰，只在能弹时请求一次权限（Android 13+）。 */
    private static void askPermission(Context c) {
        if (Build.VERSION.SDK_INT < 33) return;
        try {
            if (c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    == PackageManager.PERMISSION_GRANTED) return;
            if (c instanceof android.app.Activity) {
                ((android.app.Activity) c).requestPermissions(
                        new String[]{"android.permission.POST_NOTIFICATIONS"}, 88);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void ensureChannel(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        try {
            NotificationManager nm = nm(c);
            if (nm == null) return;
            NotificationChannel ch = new NotificationChannel(CH, "任务进度",
                    NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            ch.setSound(null, null);
            nm.createNotificationChannel(ch);
        } catch (Throwable ignored) {
        }
    }

    private static NotificationManager nm(Context c) {
        return (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    private static void post(Context c, int id, String name, String text, int pct,
                             boolean ongoing) {
        NotificationManager nm = nm(c);
        if (nm == null) return;
        try {
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(c, CH) : new Notification.Builder(c);
            b.setSmallIcon(android.R.drawable.stat_sys_download)
                    .setContentTitle(name)
                    .setContentText(text)
                    .setOngoing(ongoing)
                    .setOnlyAlertOnce(true)
                    .setAutoCancel(!ongoing);
            if (pct >= 0) b.setProgress(100, Math.max(0, Math.min(100, pct)), false);
            else if (ongoing) b.setProgress(0, 0, true);
            Intent it = new Intent(c, MainActivity.class);
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent pi = PendingIntent.getActivity(c, 0, it,
                    Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
            b.setContentIntent(pi);
            nm.notify(id, b.build());
        } catch (Throwable ignored) {
        }
    }
}
