package com.bili.watch;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.os.Build;
import android.os.IBinder;

/**
 * 后台播放：播放器退出前台后，由前台服务拿着 MediaSession 继续放，
 * 熄屏、切到别的应用、锁屏都不停；下拉通知和锁屏上的播放/暂停/上一集/下一集
 * 通过 MediaController 直接打到播放器的会话上，不会把播放器拽回前台。
 */
public class PlayService extends Service {
    static final String CH = "bw_play_bg";
    static final int ID = 4322;
    private static final String EXTRA_TOKEN = "session_token";
    private static final String EXTRA_TITLE = "title";
    private static final String EXTRA_PLAYING = "playing";
    private static final String EXTRA_CMD = "cmd";

    private MediaController ctrl;

    /** 播放器每次进出后台、切歌时调一次，重复调只是刷新通知内容。 */
    public static void start(Context c, String title, MediaSession.Token token, boolean playing) {
        try {
            Intent i = new Intent(c, PlayService.class);
            i.putExtra(EXTRA_TITLE, title == null ? "" : title);
            i.putExtra(EXTRA_PLAYING, playing);
            if (token != null) i.putExtra(EXTRA_TOKEN, token);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
        } catch (Throwable ignored) {
        }
    }

    public static void stop(Context c) {
        try {
            c.stopService(new Intent(c, PlayService.class));
        } catch (Throwable ignored) {
        }
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }

    @Override
    public int onStartCommand(Intent i, int flags, int startId) {
        if (i == null) return START_NOT_STICKY;
        MediaSession.Token tok = null;
        try {
            if (Build.VERSION.SDK_INT >= 21) tok = i.getParcelableExtra(EXTRA_TOKEN);
        } catch (Throwable ignored) {
        }
        if (tok != null) {
            try {
                if (ctrl == null) ctrl = new MediaController(this, tok);
                ctrl.getTransportControls();
            } catch (Throwable t) {
                ctrl = null;
            }
        }
        String cmd = i.getStringExtra(EXTRA_CMD);
        if (cmd != null && ctrl != null) {
            try {
                android.media.session.MediaController.TransportControls t = ctrl.getTransportControls();
                if ("pause".equals(cmd)) t.pause();
                else if ("play".equals(cmd)) t.play();
                else if ("next".equals(cmd)) t.skipToNext();
                else if ("prev".equals(cmd)) t.skipToPrevious();
                else if ("stop".equals(cmd)) {
                    t.stop();
                    // 只暂停会留下“声音没了但缓冲还在、界面又被回收”的僵尸状态，
                    // 这里直接让播放器暂停并释放、关掉自己
                    PlayerActivity.hardStop();
                    stopSelf();
                    return START_NOT_STICKY;
                }
            } catch (Throwable ignored) {
            }
            // 控制指令不重建通知，等播放器把新状态发回来（下次 start() 时刷新）
            if (cmd != null) return START_NOT_STICKY;
        }
        String title = i.getStringExtra(EXTRA_TITLE);
        boolean playing = i.getBooleanExtra(EXTRA_PLAYING, true);
        Notification n = build(title, playing, tok);
        try {
            startForeground(ID, n);
        } catch (Throwable ignored) {
        }
        running = true;
        return START_NOT_STICKY;
    }

    private static volatile boolean running;

    private Notification build(String title, boolean playing, MediaSession.Token tok) {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null && Build.VERSION.SDK_INT >= 26
                    && nm.getNotificationChannel(CH) == null) {
                NotificationChannel ch = new NotificationChannel(CH, "后台播放",
                        NotificationManager.IMPORTANCE_LOW);
                ch.setShowBadge(false);
                nm.createNotificationChannel(ch);
            }
        } catch (Throwable ignored) {
        }

        Intent open = new Intent(this, PlayerActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent content = PendingIntent.getActivity(this, 21, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String t = title == null || title.isEmpty() ? "BiliWatch" : title;
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CH) : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(t)
                .setContentText(playing ? "后台播放中 · 点一下回到播放器" : "已暂停 · 点一下回到播放器")
                .setContentIntent(content)
                .setOngoing(playing)
                .setOnlyAlertOnce(true)
                .addAction(android.R.drawable.ic_media_previous, "上一集", cmd("prev", 31))
                .addAction(playing ? android.R.drawable.ic_media_pause
                        : android.R.drawable.ic_media_play, playing ? "暂停" : "继续",
                        cmd(playing ? "pause" : "play", 32))
                .addAction(android.R.drawable.ic_media_next, "下一集", cmd("next", 33))
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "关闭", cmd("stop", 34));
        if (Build.VERSION.SDK_INT >= 21) {
            Notification.MediaStyle st = new Notification.MediaStyle()
                    .setShowActionsInCompactView(0, 1, 2);
            if (tok != null) st.setMediaSession(tok);
            b.setStyle(st);
        }
        return b.build();
    }

    /** 指令走服务自己处理，不经过 Activity，因此不会把播放器拉到前台。 */
    private PendingIntent cmd(String c, int rc) {
        Intent i = new Intent(this, PlayService.class);
        i.putExtra(EXTRA_CMD, c);
        return PendingIntent.getService(this, rc, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @Override
    public void onDestroy() {
        running = false;
        try {
            stopForeground(true);
        } catch (Throwable ignored) {
        }
        if (ctrl != null) {
            ctrl = null;
        }
        super.onDestroy();
    }
}
