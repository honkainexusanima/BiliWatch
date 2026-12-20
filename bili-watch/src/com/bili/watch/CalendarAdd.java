package com.bili.watch;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.CalendarContract;

/**
 * 把预约的直播写进系统日程：用系统日历的「新建事件」界面预填标题/说明/时间，
 * 时间与提醒都还能在日历里改，本应用不直接写日历库，因此不需要日历读写权限。
 */
public final class CalendarAdd {

    private CalendarAdd() {}

    /**
     * @param title 直播间标题
     * @param roomId 房间号，用来拼直播间地址
     * @param startMs 建议开始时间（毫秒）；<=0 时取当前时间
     * @param minutes 事件时长（分钟）
     */
    public static void add(Activity a, String title, long roomId, long startMs, int minutes) {
        long begin = startMs > 0 ? startMs : System.currentTimeMillis();
        long end = begin + Math.max(15, minutes) * 60_000L;
        String name = title == null || title.trim().isEmpty() ? "B站直播 " + roomId : title.trim();
        Intent i = new Intent(Intent.ACTION_INSERT);
        i.setData(CalendarContract.Events.CONTENT_URI);
        i.putExtra(CalendarContract.Events.TITLE, "直播：" + name);
        i.putExtra(CalendarContract.Events.DESCRIPTION,
                "BiliWatch 预约的直播\nhttps://live.bilibili.com/" + roomId);
        i.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin);
        i.putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end);
        i.putExtra(CalendarContract.Events.EVENT_LOCATION, "https://live.bilibili.com/" + roomId);
        i.putExtra(CalendarContract.Events.HAS_ALARM, 1);
        i.putExtra(CalendarContract.Reminders.MINUTES, 10);
        i.putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, false);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            a.startActivity(i);
        } catch (ActivityNotFoundException e) {
            try {
                a.startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://live.bilibili.com/" + roomId)));
                Ui.toast(a, "没找到日历应用，已打开直播间");
            } catch (Throwable t) {
                Ui.toast(a, "这台设备没有可用的日历应用");
            }
        } catch (Throwable t) {
            Ui.toast(a, "打开日历失败");
        }
    }

    /** 直接问一句再进日历：预约成功后调用。 */
    public static void ask(Activity a, String title, long roomId) {
        ask(a, title, roomId, 0);
    }

    /** 已经知道开播时间时用这个，问句里会带上具体时间。 */
    public static void ask(Activity a, String title, long roomId, long startMs) {
        String when = startMs > 0 ? "开播时间 " + LiveTime.label(startMs) : "没查到开播时间，按当前时间预填";
        Sheet.confirm(a, "加进系统日程？",
                "直播：" + (title == null || title.isEmpty() ? ("房间 " + roomId) : title)
                        + "\n\n" + when + "\n会打开系统日历并预填，进场后还能改时间与提醒。",
                "加日程", () -> add(a, title, roomId, startMs, 60));
    }

    /** 先联网查开播时间，再进日历；查不到就用当前时间。 */
    public static void addResolved(Activity a, String title, long roomId, int minutes) {
        Ui.toast(a, "正在查开播时间…");
        Ui.bg(() -> {
            long t = 0;
            String src = "";
            try {
                LiveTime.Info info = LiveTime.resolve(roomId);
                t = info.start;
                src = info.source;
            } catch (Throwable ignored) {
            }
            final long start = t;
            final String from = src;
            Ui.ui(() -> {
                if (start > 0) Ui.toast(a, "开播时间 " + LiveTime.label(start) + "（" + from + "）");
                add(a, title, roomId, start, minutes);
            });
        });
    }

    /** 设备上是否存在能新建日程的应用（部分精简 ROM 没有日历）。 */
    static boolean available(Context c) {
        try {
            Intent i = new Intent(Intent.ACTION_INSERT);
            i.setData(CalendarContract.Events.CONTENT_URI);
            return c.getPackageManager().resolveActivity(i, 0) != null;
        } catch (Throwable t) {
            return false;
        }
    }
}
