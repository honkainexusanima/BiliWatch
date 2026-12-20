package com.bili.watch.scan;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;

import java.util.ArrayList;
import java.util.Map;

/** 外部应用调用扫码助手时的按应用授权记录。 */
final class AuthStore {
    static final int UNKNOWN = 0;
    static final int ALLOW = 1;
    static final int DENY = 2;

    private static final String PREFS = "scan_api_auth";

    private AuthStore() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static int state(Context c, String pkg) {
        if (pkg == null || pkg.trim().isEmpty()) return UNKNOWN;
        return prefs(c).getInt(pkg, UNKNOWN);
    }

    static void set(Context c, String pkg, int state) {
        if (pkg == null || pkg.trim().isEmpty()) return;
        prefs(c).edit().putInt(pkg, state).apply();
    }

    static void clear(Context c, String pkg) {
        if (pkg == null || pkg.trim().isEmpty()) return;
        prefs(c).edit().remove(pkg).apply();
    }

    static void clearAll(Context c) {
        prefs(c).edit().clear().apply();
    }

    static String[] packages(Context c) {
        ArrayList<String> out = new ArrayList<>();
        for (Map.Entry<String, ?> e : prefs(c).getAll().entrySet()) {
            if (e.getValue() instanceof Integer) out.add(e.getKey());
        }
        return out.toArray(new String[0]);
    }

    static String label(Context c, String pkg) {
        try {
            PackageManager pm = c.getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            CharSequence cs = pm.getApplicationLabel(ai);
            if (cs != null && cs.length() > 0) return cs.toString();
        } catch (Throwable ignored) {
        }
        return pkg == null ? "" : pkg;
    }
}
