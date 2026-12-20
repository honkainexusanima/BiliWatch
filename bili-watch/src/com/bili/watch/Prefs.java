package com.bili.watch;

import android.content.Context;
import android.content.SharedPreferences;

/** 轻量偏好存储，键值都按字符串存，避免类型分散。 */
public final class Prefs {
    private static SharedPreferences sp;

    /** 线程级会话覆盖：多账号批量操作时让本条线程用某个账号的 cookie，读写互不影响。 */
    private static final ThreadLocal<java.util.Map<String, String>> SES = new ThreadLocal<>();

    private Prefs() {}

    public static void begin(java.util.Map<String, String> m) {
        SES.set(m);
    }

    public static void end() {
        SES.remove();
    }

    /** 当前网络的默认清晰度：Wi-Fi / 移动网络可分别设（0 = 跟随统一默认）。 */
    public static int qn(Context c) {
        int base = getInt("quality", 32);
        int v = 0;
        try {
            android.net.ConnectivityManager cm =
                    (android.net.ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            android.net.NetworkInfo ni = cm == null ? null : cm.getActiveNetworkInfo();
            if (ni != null && ni.isConnected()) {
                v = ni.getType() == android.net.ConnectivityManager.TYPE_WIFI
                        ? getInt("quality_wifi", 0) : getInt("quality_mobile", 0);
            }
        } catch (Throwable ignored) {
        }
        return v > 0 ? v : base;
    }

    public static void init(Context c) {
        sp = c.getSharedPreferences("bili_watch", Context.MODE_PRIVATE);
    }

    public static String get(String key, String def) {
        try {
            java.util.Map<String, String> m = SES.get();
            if (m != null && m.containsKey(key)) {
                String v = m.get(key);
                return v == null ? "" : v;
            }
            return sp.getString(key, def);
        } catch (Throwable t) {
            return def;
        }
    }

    public static String get(String key) {
        return get(key, "");
    }

    public static void set(String key, String value) {
        try {
            sp.edit().putString(key, value).apply();
        } catch (Throwable ignored) {
        }
    }

    public static int getInt(String key, int def) {
        return Integer.parseInt(get(key, String.valueOf(def)));
    }

    public static void setInt(String key, int value) {
        set(key, String.valueOf(value));
    }

    public static long getLong(String key, long def) {
        java.util.Map<String, String> m = SES.get();
        if (m != null && m.containsKey(key)) {
            try {
                return Long.parseLong(String.valueOf(m.get(key)).trim());
            } catch (Throwable t) {
                return def;
            }
        }
        try {
            return sp.getLong(key, def);
        } catch (Throwable t) {
            return def;
        }
    }

    public static void setLong(String key, long value) {
        try {
            sp.edit().putLong(key, value).apply();
        } catch (Throwable ignored) {
        }
    }

    public static boolean getBool(String key, boolean def) {
        return "1".equals(get(key, def ? "1" : "0"));
    }

    public static void setBool(String key, boolean value) {
        set(key, value ? "1" : "0");
    }

    public static void remove(String key) {
        try {
            sp.edit().remove(key).apply();
        } catch (Throwable ignored) {
        }
    }

    /** 播放进度记忆：按最近使用时间只留 keep 条，多余的连同时间戳一起删。 */
    public static void prunePositions(int keep) {
        try {
            java.util.Map<String, ?> all = sp.getAll();
            java.util.List<String> keys = new java.util.ArrayList<>();
            for (String k : all.keySet()) {
                if (k.startsWith("pos_") && !k.startsWith("pos_t_")) keys.add(k);
            }
            if (keys.size() <= keep) return;
            java.util.Collections.sort(keys, (a, b) -> Long.compare(stampOf(all, b), stampOf(all, a)));
            SharedPreferences.Editor ed = sp.edit();
            for (int i = keep; i < keys.size(); i++) {
                ed.remove(keys.get(i));
                ed.remove("pos_t_" + keys.get(i));
            }
            ed.apply();
        } catch (Throwable ignored) {
        }
    }

    private static long stampOf(java.util.Map<String, ?> all, String key) {
        Object v = all.get("pos_t_" + key);
        try {
            return v == null ? 0 : Long.parseLong(String.valueOf(v));
        } catch (Throwable t) {
            return 0;
        }
    }

    /** 备份用：导出全部键值。 */
    public static java.util.Map<String, String> all() {
        java.util.Map<String, String> m = new java.util.LinkedHashMap<>();
        try {
            for (java.util.Map.Entry<String, ?> e : sp.getAll().entrySet()) {
                Object v = e.getValue();
                if (v != null) m.put(e.getKey(), String.valueOf(v));
            }
        } catch (Throwable ignored) {
        }
        return m;
    }

    /** 设备指纹这类"本地身份"不参与恢复，其余键严格对齐快照。 */
    private static final java.util.Set<String> KEEP = new java.util.HashSet<>(java.util.Arrays.asList(
            "buvid3", "buvid4", "b_nut", "b_lsid", "bili_ticket"));

    public static void restoreAll(java.util.Map<String, String> m) {
        try {
            SharedPreferences.Editor ed = sp.edit();
            for (String k : new java.util.ArrayList<>(sp.getAll().keySet())) {
                if (!m.containsKey(k) && !KEEP.contains(k)) ed.remove(k);
            }
            for (java.util.Map.Entry<String, String> e : m.entrySet()) {
                ed.putString(e.getKey(), e.getValue());
            }
            ed.apply();
        } catch (Throwable ignored) {
        }
    }
}
