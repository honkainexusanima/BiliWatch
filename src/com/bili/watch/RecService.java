package com.bili.watch;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import java.io.File;

/**
 * 录制前台服务：录电台/电视/直播时不至于被系统杀掉，通知栏能看到录了多久、多大，
 * 点「停止」直接收尾，不用回到播放页。
 */
public class RecService extends Service {
    static final String CH = "bw_rec";
    static final int ID = 4323;
    private static final String EXTRA_TITLE = "title";
    private static final String EXTRA_CMD = "cmd";

    private final Handler h = new Handler(Looper.getMainLooper());
    private String title = "";
    private boolean loop;

    public static void start(Context c, String title) {
        try {
            Intent i = new Intent(c, RecService.class);
            i.putExtra(EXTRA_TITLE, title == null ? "" : title);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
        } catch (Throwable ignored) {
        }
    }

    public static void stop(Context c) {
        try {
            c.stopService(new Intent(c, RecService.class));
        } catch (Throwable ignored) {
        }
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }

    @Override
    public int onStartCommand(Intent i, int flags, int startId) {
        if (i == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if ("stop".equals(i.getStringExtra(EXTRA_CMD))) {
            Recorder.stop();
            return START_NOT_STICKY;
        }
        String t = i.getStringExtra(EXTRA_TITLE);
        if (t != null) title = t;
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(ID, build(), android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
            } else {
                startForeground(ID, build());
            }
        } catch (Throwable ignored) {
        }
        if (!loop) {
            loop = true;
            h.post(tick);
        }
        return START_NOT_STICKY;
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!Recorder.running()) {
                loop = false;
                stopSelf();
                return;
            }
            try {
                NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                if (nm != null) nm.notify(ID, build());
            } catch (Throwable ignored) {
            }
            if (loop) h.postDelayed(this, 2000);
        }
    };

    private Notification build() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null && Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CH) == null) {
                NotificationChannel ch = new NotificationChannel(CH, "录制",
                        NotificationManager.IMPORTANCE_LOW);
                ch.setShowBadge(false);
                nm.createNotificationChannel(ch);
            }
        } catch (Throwable ignored) {
        }
        File f = Recorder.current();
        String sub = Recorder.phase() + " · " + Ui.dur(Recorder.secs()) + " · "
                + Ui.sizeText(Recorder.bytes());
        if (f != null) sub += " · " + f.getName();
        Intent open = new Intent(this, FilesActivity.class);
        open.putExtra("tab", 3);
        open.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent content = PendingIntent.getActivity(this, 22, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent stop = new Intent(this, RecService.class);
        stop.putExtra(EXTRA_CMD, "stop");
        PendingIntent stopPi = PendingIntent.getService(this, 23, stop,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CH) : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle("正在录制：" + (title.isEmpty() ? Recorder.title() : title))
                .setContentText(sub)
                .setContentIntent(content)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "停止", stopPi);
        return b.build();
    }

    @Override
    public void onDestroy() {
        loop = false;
        h.removeCallbacksAndMessages(null);
        try {
            stopForeground(true);
        } catch (Throwable ignored) {
        }
        super.onDestroy();
    }
}
