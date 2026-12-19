package com.bili.watch;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/** 桌面端键值存储：与手机同名的键，落盘到 data/prefs.properties。 */
public final class Prefs {
    private static final Properties P = new Properties();
    private static File file;

    private Prefs() {
    }

    public static synchronized void init(File dir) {
        file = new File(dir, "prefs.properties");
        if (file.isFile()) {
            try (InputStreamReader r = new InputStreamReader(
                    new FileInputStream(file), StandardCharsets.UTF_8)) {
                P.load(r);
            } catch (Throwable ignored) {
            }
        }
    }

    public static synchronized String get(String key, String def) {
        String v = P.getProperty(key);
        return v == null ? def : v;
    }

    public static String get(String key) {
        return get(key, "");
    }

    public static synchronized void set(String key, String value) {
        if (value == null) P.remove(key);
        else P.setProperty(key, value);
        flush();
    }

    public static int getInt(String key, int def) {
        try {
            String v = P.getProperty(key);
            return v == null || v.isEmpty() ? def : Integer.parseInt(v.trim());
        } catch (Throwable t) {
            return def;
        }
    }

    public static void setInt(String key, int value) {
        set(key, String.valueOf(value));
    }

    public static long getLong(String key, long def) {
        try {
            String v = P.getProperty(key);
            return v == null || v.isEmpty() ? def : Long.parseLong(v.trim());
        } catch (Throwable t) {
            return def;
        }
    }

    public static void setLong(String key, long value) {
        set(key, String.valueOf(value));
    }

    public static boolean getBool(String key, boolean def) {
        String v = P.getProperty(key);
        if (v == null || v.isEmpty()) return def;
        return "1".equals(v) || "true".equalsIgnoreCase(v);
    }

    public static void setBool(String key, boolean value) {
        set(key, value ? "1" : "0");
    }

    public static synchronized void remove(String key) {
        P.remove(key);
        flush();
    }

    public static synchronized Map<String, String> all() {
        Map<String, String> out = new LinkedHashMap<>();
        for (String k : P.stringPropertyNames()) out.put(k, P.getProperty(k));
        return out;
    }

    public static synchronized void restoreAll(Map<String, String> m) {
        P.clear();
        for (Map.Entry<String, String> e : m.entrySet()) P.setProperty(e.getKey(), e.getValue());
        flush();
    }

    private static void flush() {
        if (file == null) return;
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.isDirectory()) parent.mkdirs();
            try (OutputStreamWriter w = new OutputStreamWriter(
                    new FileOutputStream(file), StandardCharsets.UTF_8)) {
                P.store(w, "BiliWatch desktop");
            }
        } catch (Throwable ignored) {
        }
    }
}
