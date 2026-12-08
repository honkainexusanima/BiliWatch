package com.bili.watch;

import android.content.Context;
import android.content.SharedPreferences;

/** 轻量偏好存储，键值都按字符串存，避免类型分散。 */
public final class Prefs {
    private static SharedPreferences sp;

    private Prefs() {}

    public static void init(Context c) {
        sp = c.getSharedPreferences("bili_watch", Context.MODE_PRIVATE);
    }

    public static String get(String key, String def) {
        try {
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
