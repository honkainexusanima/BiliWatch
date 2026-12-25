package com.bili.watch;

import android.content.Context;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 崩溃捕捉：把未捕获异常的栈写进本地，最多留 8 条，供「崩溃记录」页查看。 */
public final class Crash {
    private static final int MAX = 8;

    /**
     * 在 Application 里装一次。主线程崩溃不再弹系统「应用已停止」：先记栈，再提示一句，
     * 然后自己冷启回主界面（页面级故障不再把整个 App 带走）；子线程崩溃照旧交给系统。
     */
    public static void install(final Context c) {
        final Thread.UncaughtExceptionHandler old = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            boolean main = t != null && android.os.Looper.getMainLooper().getThread() == t;
            try {
                save(t, e);
            } catch (Throwable ignored) {
            }
            if (main) {
                try {
                    Ui.toast(c, "页面出错，已记录并自动重启");
                } catch (Throwable ignored) {
                }
                try {
                    Thread.sleep(900);
                } catch (Throwable ignored) {
                }
                try {
                    android.content.Intent i = new android.content.Intent(c, MainActivity.class);
                    i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                            | android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    // 先挂一个 400ms 后的闹钟把主界面拉起来，再杀自己：订单反了会被系统把启动取消掉
                    android.app.PendingIntent pi = android.app.PendingIntent.getActivity(
                            c, 90210, i, android.app.PendingIntent.FLAG_UPDATE_CURRENT
                                    | (android.os.Build.VERSION.SDK_INT >= 23
                                    ? android.app.PendingIntent.FLAG_IMMUTABLE : 0));
                    android.app.AlarmManager am =
                            (android.app.AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
                    if (am != null) {
                        am.set(android.app.AlarmManager.RTC,
                                System.currentTimeMillis() + 400, pi);
                    }
                } catch (Throwable ignored) {
                }
                android.os.Process.killProcess(android.os.Process.myPid());
                return;
            }
            if (old != null) old.uncaughtException(t, e);
        });
    }

    /** 直接写文件并 fsync：崩溃线程里 SharedPreferences.apply 来不及落盘。 */
    public static synchronized void save(Thread t, Throwable e) {
        try {
            StringWriter sw = new StringWriter();
            e.printStackTrace(new PrintWriter(sw));
            String stack = sw.toString();
            if (stack.length() > 3000) stack = stack.substring(0, 3000);
            JSONObject o = new JSONObject();
            o.put("t", System.currentTimeMillis());
            o.put("name", e.getClass().getSimpleName() + ": " + safe(e.getMessage()));
            o.put("thread", t == null ? "main" : t.getName());
            o.put("stack", stack);
            o.put("ver", verName());
            o.put("dev", Build.MANUFACTURER + " " + Build.MODEL + " / API " + Build.VERSION.SDK_INT);

            java.util.List<String> lines = lines();
            lines.add(o.toString());
            while (lines.size() > MAX) lines.remove(0);
            write(lines);
        } catch (Throwable ignored) {
        }
    }

    private static String verName() {
        try {
            return App.get().getPackageManager()
                    .getPackageInfo(App.get().getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "?";
        }
    }

    private static java.io.File file() {
        return new java.io.File(App.get().getFilesDir(), "crash.log");
    }

    private static java.util.List<String> lines() {
        java.util.List<String> out = new java.util.ArrayList<>();
        try {
            java.io.File f = file();
            if (!f.exists()) return out;
            java.io.BufferedReader r = new java.io.BufferedReader(
                    new java.io.InputStreamReader(new java.io.FileInputStream(f), "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) {
                if (!line.trim().isEmpty()) out.add(line);
            }
            r.close();
        } catch (Throwable ignored) {
        }
        return out;
    }

    private static void write(java.util.List<String> lines) throws java.io.IOException {
        java.io.FileOutputStream fo = new java.io.FileOutputStream(file(), false);
        StringBuilder sb = new StringBuilder();
        for (String l : lines) sb.append(l).append('\n');
        fo.write(sb.toString().getBytes("UTF-8"));
        fo.flush();
        fo.getFD().sync();
        fo.close();
    }

    public static synchronized JSONArray list() {
        JSONArray arr = new JSONArray();
        for (String l : lines()) {
            try {
                arr.put(new JSONObject(l));
            } catch (Throwable ignored) {
            }
        }
        return arr;
    }

    public static synchronized void clear() {
        try {
            write(new java.util.ArrayList<>());
        } catch (Throwable ignored) {
        }
    }

    public static String time(long ts) {
        return new SimpleDateFormat("MM-dd HH:mm:ss", Locale.CHINA).format(new Date(ts));
    }

    private static String safe(String s) {
        return s == null ? "" : (s.length() > 80 ? s.substring(0, 80) : s);
    }
}
