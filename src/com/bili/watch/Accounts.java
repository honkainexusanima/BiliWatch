package com.bili.watch;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 多账号管理。
 * 存储与导入导出都使用与 Re-BiliTerminal 相同的 rebili.accounts (version=1) 结构：
 * {"format":"rebili.accounts","version":1,"exported_at":<秒>,"accounts":[{mid,name,cookies,
 *  refresh_token,access_key,csrf,avatar}]}
 * 这样把别人导出的账号文件直接喂进来就能用，本应用导出的文件也能在别处还原。
 */
public final class Accounts {

    public static class Account {
        public long mid = 0;
        public String name = "";
        public String cookies = "";
        public String refreshToken = "";
        public String accessKey = "";
        public String csrf = "";
        public String avatar = "";

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("mid", mid);
                o.put("name", name);
                o.put("cookies", cookies);
                o.put("refresh_token", refreshToken);
                o.put("access_key", accessKey);
                o.put("csrf", csrf);
                o.put("avatar", avatar);
            } catch (Throwable ignored) {
            }
            return o;
        }

        public static Account fromJson(JSONObject o) {
            Account a = new Account();
            if (o == null) return a;
            a.mid = o.optLong("mid", 0);
            a.name = o.optString("name", "");
            a.cookies = o.optString("cookies", "");
            a.refreshToken = o.optString("refresh_token", "");
            a.accessKey = o.optString("access_key", "");
            a.csrf = o.optString("csrf", "");
            a.avatar = o.optString("avatar", "");
            if (a.name.isEmpty()) a.name = "UID:" + a.mid;
            return a;
        }
    }

    private Accounts() {}

    public static List<Account> list() {
        List<Account> out = new ArrayList<>();
        String raw = Prefs.get("accounts_json");
        if (raw.isEmpty()) {
            loadBundled();
            raw = Prefs.get("accounts_json");
        }
        try {
            JSONArray arr = new JSONArray(raw.isEmpty() ? "[]" : raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) out.add(Account.fromJson(o));
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    public static void save(List<Account> accounts) {
        JSONArray arr = new JSONArray();
        for (Account a : accounts) arr.put(a.toJson());
        Prefs.set("accounts_json", arr.toString());
    }

    /** 首次安装时把内置的 9 个账号灌进去（不会覆盖用户已有的账号表）。 */
    public static void loadBundled() {
        if (Prefs.get("accounts_json").length() > 2) return;
        try {
            Context c = App.get();
            InputStream in = c.getAssets().open("accounts.json");
            StringBuilder sb = new StringBuilder();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) sb.append(new String(buf, 0, n, "UTF-8"));
            in.close();
            List<Account> add = parse(sb.toString());
            if (add.isEmpty()) return;
            List<Account> cur = new ArrayList<>();
            String raw = Prefs.get("accounts_json");
            if (!raw.isEmpty()) {
                try {
                    JSONArray arr = new JSONArray(raw);
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o != null) cur.add(Account.fromJson(o));
                    }
                } catch (Throwable ignored) {
                }
            }
            for (Account a : add) {
                boolean dup = false;
                for (Account b : cur) if (b.mid == a.mid) dup = true;
                if (!dup) cur.add(a);
            }
            save(cur);
            if (Prefs.get("SESSDATA").isEmpty() && !cur.isEmpty()) active(0);
        } catch (Throwable ignored) {
        }
    }

    /** 解析任意形式的账号 JSON：rebili.accounts / 单个 cookies 字符串 / 数组。 */
    public static List<Account> parse(String text) {
        List<Account> out = new ArrayList<>();
        if (text == null) return out;
        text = text.trim();
        try {
            JSONObject obj = new JSONObject(text);
            JSONArray arr = obj.optJSONArray("accounts");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    Account a = Account.fromJson(o);
                    applyCookieDefaults(a);
                    if (!a.cookies.isEmpty()) out.add(a);
                }
                return out;
            }
            String cookies = obj.optString("cookies", "");
            if (!cookies.isEmpty()) {
                Account a = Account.fromJson(obj);
                applyCookieDefaults(a);
                out.add(a);
                return out;
            }
        } catch (Throwable ignored) {
        }
        try {
            JSONArray arr = new JSONArray(text);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) {
                    Account a = Account.fromJson(o);
                    applyCookieDefaults(a);
                    if (!a.cookies.isEmpty()) out.add(a);
                }
            }
            return out;
        } catch (Throwable ignored) {
        }
        // 直接贴的 cookie 串
        if (text.contains("SESSDATA=")) {
            Account a = new Account();
            a.cookies = text;
            applyCookieDefaults(a);
            out.add(a);
        }
        return out;
    }

    private static void applyCookieDefaults(Account a) {
        if (a.cookies == null) a.cookies = "";
        if (a.mid == 0) a.mid = Long.parseLong(cookieValue(a.cookies, "DedeUserID"));
        if (a.csrf.isEmpty()) a.csrf = cookieValue(a.cookies, "bili_jct");
        if (a.name.isEmpty() || a.name.equals("UID:" + a.mid)) {
            String n = Prefs.get("name_of_" + a.mid);
            if (!n.isEmpty()) a.name = n;
        }
    }

    public static String cookieValue(String cookies, String key) {
        if (cookies == null) return "";
        for (String kv : cookies.split(";")) {
            String t = kv.trim();
            if (t.startsWith(key + "=")) return t.substring(key.length() + 1);
        }
        return "";
    }

    /** 切换当前账号：把 cookie 串里的关键字段写进会话 prefs。 */
    public static void active(int index) {
        List<Account> all = list();
        if (index < 0 || index >= all.size()) return;
        Account a = all.get(index);
        Prefs.set("SESSDATA", cookieValue(a.cookies, "SESSDATA"));
        Prefs.set("bili_jct", cookieValue(a.cookies, "bili_jct"));
        Prefs.set("DedeUserID", cookieValue(a.cookies, "DedeUserID"));
        Prefs.set("buvid3", cookieValue(a.cookies, "buvid3"));
        Prefs.set("buvid4", cookieValue(a.cookies, "buvid4"));
        Prefs.set("b_nut", cookieValue(a.cookies, "b_nut"));
        Prefs.set("access_key", a.accessKey);
        Prefs.set("refresh_token", a.refreshToken);
        Prefs.set("active_mid", String.valueOf(a.mid));
        if (!a.name.isEmpty()) Prefs.set("name_of_" + a.mid, a.name);
        Prefs.set("active_name", a.name);
        Prefs.set("active_avatar", a.avatar);
    }

    public static Account current() {
        List<Account> all = list();
        long mid = Long.parseLong(Prefs.get("DedeUserID").isEmpty() ? "0" : Prefs.get("DedeUserID"));
        for (Account a : all) if (a.mid == mid) return a;
        if (Prefs.get("SESSDATA").isEmpty()) return null;
        Account a = new Account();
        a.mid = mid;
        a.name = Prefs.get("active_name");
        a.cookies = Net.cookie();
        a.csrf = Prefs.get("bili_jct");
        a.accessKey = Prefs.get("access_key");
        a.refreshToken = Prefs.get("refresh_token");
        a.avatar = Prefs.get("active_avatar");
        if (a.name.isEmpty()) a.name = "UID:" + mid;
        return a;
    }

    /** 把当前登录态写回账号表（扫码登录后调用）。 */
    public static void rememberCurrent() {
        Account cur = current();
        if (cur == null || cur.cookies.isEmpty()) return;
        List<Account> all = list();
        boolean replaced = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).mid == cur.mid) {
                all.set(i, cur);
                replaced = true;
            }
        }
        if (!replaced) all.add(cur);
        save(all);
        Prefs.set("active_mid", String.valueOf(cur.mid));
        Prefs.set("active_name", cur.name);
    }

    public static void add(Account a) {
        if (a == null || a.cookies.isEmpty()) return;
        List<Account> all = list();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).mid == a.mid && a.mid != 0) {
                all.set(i, a);
                save(all);
                active(i);
                return;
            }
        }
        all.add(a);
        save(all);
        active(all.size() - 1);
    }

    public static void remove(int index) {
        List<Account> all = list();
        if (index < 0 || index >= all.size()) return;
        all.remove(index);
        save(all);
    }

    /** 导出成 rebili.accounts 兼容的 JSON 文本。 */
    public static String exportRebili() {
        JSONObject root = new JSONObject();
        JSONArray arr = new JSONArray();
        for (Account a : list()) arr.put(a.toJson());
        try {
            root.put("format", "rebili.accounts");
            root.put("version", 1);
            root.put("exported_at", System.currentTimeMillis() / 1000);
            root.put("accounts", arr);
        } catch (Throwable ignored) {
        }
        return root.toString();
    }
}
