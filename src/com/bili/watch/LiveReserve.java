package com.bili.watch;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * 直播预约：本地记住要盯的直播间，定时查开播状态，开播时发通知。
 * 数据存在 Prefs 的 live_reserve 里：{ "房间号": {"t":标题, "live":开播状态, "ts":预约时间} }。
 */
public final class LiveReserve {
    private static final String KEY = "live_reserve";
    private static final String CHANNEL = "live_open";
    private static final long PERIOD = 60 * 1000L;   // 一分钟查一轮
    private static Handler timer;
    private static boolean checking;

    private LiveReserve() {}

    public static class Room {
        public long id;
        public String title = "";
        public boolean live;
        public long ts;
        /** 开播时间（毫秒），0 = 还没查到。 */
        public long start;
    }

    private static JSONObject load() {
        try {
            return new JSONObject(Prefs.get(KEY, "{}"));
        } catch (Throwable t) {
            return new JSONObject();
        }
    }

    private static void save(JSONObject o) {
        Prefs.set(KEY, o.toString());
    }

    public static List<Room> list() {
        List<Room> out = new ArrayList<>();
        JSONObject all = load();
        Iterator<String> keys = all.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            JSONObject o = all.optJSONObject(k);
            if (o == null) continue;
            Room r = new Room();
            try {
                r.id = Long.parseLong(k);
            } catch (Throwable t) {
                continue;
            }
            r.title = o.optString("t", "");
            r.live = o.optBoolean("live", false);
            r.ts = o.optLong("ts", 0);
            r.start = o.optLong("s", 0);
            out.add(r);
        }
        return out;
    }

    public static int count() {
        return load().length();
    }

    public static boolean has(long roomId) {
        return load().has(String.valueOf(roomId));
    }

    public static void toggle(long roomId, String title) {
        JSONObject all = load();
        String key = String.valueOf(roomId);
        if (all.has(key)) {
            all.remove(key);
        } else {
            JSONObject o = new JSONObject();
            try {
                o.put("t", title == null ? "" : title);
                o.put("live", false);
                o.put("ts", System.currentTimeMillis());
                all.put(key, o);
            } catch (Throwable ignored) {
            }
        }
        save(all);
        if (count() > 0) start(App.get());
    }

    /** 记住查到的开播时间，列表和日历都用它。 */
    public static void setStart(long roomId, long startMs) {
        if (startMs <= 0) return;
        JSONObject all = load();
        JSONObject o = all.optJSONObject(String.valueOf(roomId));
        if (o == null) return;
        try {
            o.put("s", startMs);
            all.put(String.valueOf(roomId), o);
            save(all);
        } catch (Throwable ignored) {
        }
    }

    public static void remove(long roomId) {
        JSONObject all = load();
        all.remove(String.valueOf(roomId));
        save(all);
    }

    /** 启动轮询（有预约才跑，避免空转耗电）。 */
    public static synchronized void start(Context c) {
        if (c == null || count() == 0) return;
        if (timer != null) return;
        timer = new Handler(Looper.getMainLooper());
        timer.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (count() == 0) {
                    timer = null;
                    return;
                }
                check(c);
                if (timer != null) timer.postDelayed(this, PERIOD);
            }
        }, PERIOD);
    }

    /** 检查一轮，发现刚开播就发通知。 */
    public static void check(Context c) {
        if (checking) return;
        checking = true;
        final Context app = c.getApplicationContext();
        Ui.bg(() -> {
            JSONObject all = load();
            List<Long> opened = new ArrayList<>();
            Iterator<String> keys = all.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                JSONObject o = all.optJSONObject(k);
                if (o == null) continue;
                long id;
                try {
                    id = Long.parseLong(k);
                } catch (Throwable t) {
                    continue;
                }
                boolean before = o.optBoolean("live", false);
                try {
                    Models.Item info = LiveKit.roomInfo(id);
                    boolean now = info.live;
                    if (!info.title.isEmpty()) {
                        try {
                            o.put("t", info.title);
                        } catch (Throwable ignored) {
                        }
                    }
                    if (now && !before) opened.add(id);
                    try {
                        o.put("live", now);
                    } catch (Throwable ignored) {
                    }
                } catch (Throwable ignored) {
                }
            }
            save(all);
            checking = false;
            if (!opened.isEmpty()) Ui.ui(() -> {
                for (Long id : opened) notifyOpen(app, id, all.optJSONObject(String.valueOf(id)) == null
                        ? "" : all.optJSONObject(String.valueOf(id)).optString("t", ""));
            });
        });
    }

    private static void notifyOpen(Context c, long roomId, String title) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(CHANNEL, "直播开播", NotificationManager.IMPORTANCE_HIGH);
                nm.createNotificationChannel(ch);
            }
            PendingIntent pi = PendingIntent.getActivity(c, (int) roomId,
                    LiveRoomActivity.intent(c, roomId, title),
                    PendingIntent.FLAG_UPDATE_CURRENT
                            | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(c, CHANNEL)
                    : new Notification.Builder(c);
            b.setSmallIcon(android.R.drawable.ic_media_play)
                    .setContentTitle("预约的直播开播了")
                    .setContentText(title == null || title.isEmpty() ? "直播间 " + roomId : title)
                    .setAutoCancel(true)
                    .setContentIntent(pi);
            nm.notify((int) roomId, b.build());
        } catch (Throwable ignored) {
        }
    }
}
