package com.bili.watch;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 全应用备份 / 恢复。
 * 一个文件里同时装下：账号表（rebili.accounts v1 兼容）+ 全部设置项 + 收藏夹快捷项等本地数据。
 * 恢复时既吃本应用的 biliwatch.backup，也吃 Re-BiliTerminal 的 rebili.accounts（只导入账号）。
 */
public final class Backup {

    public static final String FORMAT = "biliwatch.backup";

    private Backup() {}

    public static File dir() {
        File d = new File(App.get().getExternalFilesDir(null), "backup");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static String stamp() {
        return new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
    }

    /** 全量备份文本。 */
    public static String snapshot() {
        JSONObject root = new JSONObject();
        try {
            root.put("format", FORMAT);
            root.put("version", 1);
            root.put("exported_at", System.currentTimeMillis() / 1000);
            root.put("app", "BiliWatch");
            root.put("accounts_format", "rebili.accounts");
            JSONArray acc = new JSONArray();
            for (Accounts.Account a : Accounts.list()) acc.put(a.toJson());
            root.put("accounts", acc);
            JSONObject st = new JSONObject();
            for (Map.Entry<String, String> e : Prefs.all().entrySet()) {
                // 会话 cookie 由 accounts 承载，避免两份不同步
                if (isSessionKey(e.getKey())) continue;
                st.put(e.getKey(), e.getValue());
            }
            root.put("settings", st);
            root.put("current_mid", Prefs.get("DedeUserID"));
        } catch (Throwable ignored) {
        }
        return root.toString();
    }

    private static boolean isSessionKey(String k) {
        return "SESSDATA".equals(k) || "bili_jct".equals(k) || "DedeUserID".equals(k)
                || "buvid3".equals(k) || "buvid4".equals(k) || "b_nut".equals(k)
                || "access_key".equals(k) || "refresh_token".equals(k)
                || "active_mid".equals(k) || "active_name".equals(k) || "active_avatar".equals(k);
    }

    public static File write(String name, String text) {
        try {
            File f = new File(dir(), name);
            FileOutputStream out = new FileOutputStream(f);
            out.write(text.getBytes("UTF-8"));
            out.flush();
            out.close();
            return f;
        } catch (Throwable t) {
            return null;
        }
    }

    public static String read(File f) {
        try {
            FileInputStream in = new FileInputStream(f);
            StringBuilder sb = new StringBuilder();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) sb.append(new String(buf, 0, n, "UTF-8"));
            in.close();
            return sb.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    public static List<File> files() {
        List<File> out = new ArrayList<>();
        File[] fs = dir().listFiles();
        if (fs != null) {
            for (File f : fs) if (f.isFile() && f.getName().endsWith(".json")) out.add(f);
            java.util.Collections.sort(out, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        }
        return out;
    }

    /** 备份结果描述。 */
    public static String doBackup() {
        File f = write("biliwatch-" + stamp() + ".json", snapshot());
        return f == null ? "备份失败：无法写入存储" : "已备份 " + f.getName() + "（" + (f.length() / 1024) + " KB）";
    }

    public static String doAccountBackup() {
        File f = write("accounts-" + stamp() + ".json", Accounts.exportRebili());
        return f == null ? "导出失败" : "已导出 " + f.getName() + "（" + Accounts.list().size() + " 个账号）";
    }

    /**
     * 恢复。返回提示文本。
     * 兼容三种输入：biliwatch.backup 全量、rebili.accounts 账号表、纯 cookies 串。
     */
    public static String restore(String text) {
        if (text == null || text.trim().isEmpty()) return "内容为空";
        text = text.trim();
        JSONObject obj = null;
        try {
            obj = new JSONObject(text);
        } catch (Throwable ignored) {
        }
        if (obj != null && FORMAT.equals(obj.optString("format"))) {
            List<Accounts.Account> acc = Accounts.parse(text);
            if (!acc.isEmpty()) Accounts.save(merge(acc));
            JSONObject st = obj.optJSONObject("settings");
            if (st != null) {
                java.util.LinkedHashMap<String, String> map = new java.util.LinkedHashMap<>();
                java.util.Iterator<String> it = st.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    map.put(k, st.optString(k, ""));
                }
                Prefs.restoreAll(map);
            }
            long mid = 0;
            try {
                mid = Long.parseLong(obj.optString("current_mid", "0"));
            } catch (Throwable ignored) {
            }
            activateMid(mid);
            return "已恢复设置与 " + Accounts.list().size() + " 个账号";
        }
        List<Accounts.Account> acc = Accounts.parse(text);
        if (!acc.isEmpty()) {
            List<Accounts.Account> merged = merge(acc);
            Accounts.save(merged);
            if (Prefs.get("SESSDATA").isEmpty()) activateMid(merged.get(0).mid);
            return "已导入 " + acc.size() + " 个账号";
        }
        return "无法识别的内容格式";
    }

    private static List<Accounts.Account> merge(List<Accounts.Account> incoming) {
        List<Accounts.Account> all = Accounts.list();
        for (Accounts.Account a : incoming) {
            boolean found = false;
            for (int i = 0; i < all.size(); i++) {
                if (all.get(i).mid == a.mid && a.mid != 0) {
                    all.set(i, a);
                    found = true;
                }
            }
            if (!found) all.add(a);
        }
        return all;
    }

    public static void activateMid(long mid) {
        List<Accounts.Account> all = Accounts.list();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).mid == mid) {
                Accounts.active(i);
                return;
            }
        }
        if (mid == 0 && !all.isEmpty()) Accounts.active(0);
    }

    /** 首次启动时把内置账号灌进去。 */
    public static void bootstrap(Context c) {
        try {
            Accounts.loadBundled();
        } catch (Throwable ignored) {
        }
    }
}
