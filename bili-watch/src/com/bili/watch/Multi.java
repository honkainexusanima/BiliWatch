package com.bili.watch;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 多账号模式：常规单账号模式与多账号模式可随时切换。
 * 多账号模式下选一个主账号（首页推荐、个人信息都按主账号走）+ 若干参与账号，
 * 点赞/投币/收藏/分享/评论/关注等写操作会在每个参与账号上各执行一次。
 */
public final class Multi {

    /** 一个可以在任意账号会话下执行的动作。 */
    public interface Op {
        void run() throws Exception;
    }

    private static final String ON = "multi_on", MIDS = "multi_mids", PRI = "multi_primary";

    private Multi() {}

    public static boolean on() {
        return Prefs.getBool(ON, false);
    }

    public static long primary() {
        long p = Prefs.getLong(PRI, 0);
        return p > 0 ? p : Prefs.getLong("DedeUserID", 0);
    }

    public static List<Long> picked() {
        List<Long> out = new ArrayList<>();
        for (String s : Prefs.get(MIDS).split(",")) {
            try {
                if (!s.trim().isEmpty()) out.add(Long.parseLong(s.trim()));
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    public static boolean picked(long mid) {
        return mid > 0 && picked().contains(mid);
    }

    private static void store(List<Long> ids) {
        StringBuilder sb = new StringBuilder();
        for (long id : ids) {
            if (sb.length() > 0) sb.append(',');
            sb.append(id);
        }
        Prefs.set(MIDS, sb.toString());
    }

    /** 勾选 / 取消勾选；主账号不能被取消。 */
    public static void pick(long mid) {
        if (mid <= 0) return;
        List<Long> cur = picked();
        if (cur.contains(mid)) {
            if (mid == primary()) return;
            cur.remove(Long.valueOf(mid));
        } else {
            cur.add(mid);
        }
        store(cur);
        apply();
    }

    public static void setOn(boolean v) {
        Prefs.setBool(ON, v);
        long p = primary();
        if (v && p > 0) {
            List<Long> cur = picked();
            if (!cur.contains(p)) {
                cur.add(0, p);
                store(cur);
            }
        }
        apply();
    }

    public static void setPrimary(long mid) {
        if (mid <= 0) return;
        Prefs.set(PRI, String.valueOf(mid));
        List<Long> cur = picked();
        if (!cur.contains(mid)) {
            cur.add(0, mid);
            store(cur);
        }
        apply();
    }

    /** 把主账号切成真实登录态，首页推荐/账号信息就跟着主账号。 */
    public static void apply() {
        if (!on()) return;
        long p = primary();
        if (p <= 0) return;
        List<Accounts.Account> all = Accounts.list();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).mid != p) continue;
            String b3 = Prefs.get("buvid3"), b4 = Prefs.get("buvid4"), nut = Prefs.get("b_nut");
            Accounts.active(i);
            Prefs.set("buvid3", b3);
            Prefs.set("buvid4", b4);
            Prefs.set("b_nut", nut);
            return;
        }
    }

    private static Map<String, String> session(Accounts.Account a) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("SESSDATA", Accounts.cookieValue(a.cookies, "SESSDATA"));
        m.put("bili_jct", a.csrf.isEmpty() ? Accounts.cookieValue(a.cookies, "bili_jct") : a.csrf);
        m.put("DedeUserID", a.mid > 0 ? String.valueOf(a.mid)
                : Accounts.cookieValue(a.cookies, "DedeUserID"));
        m.put("access_key", a.accessKey);
        m.put("refresh_token", a.refreshToken);
        return m;
    }

    /** 参与批量执行的账号：主账号排在最前，其余按勾选顺序。 */
    public static List<Accounts.Account> targets() {
        List<Accounts.Account> out = new ArrayList<>();
        List<Long> ids = new ArrayList<>();
        long p = primary();
        if (on()) {
            for (long id : picked()) if (id != p) ids.add(id);
            if (p > 0) ids.add(0, p);
        }
        List<Accounts.Account> all = Accounts.list();
        if (!ids.isEmpty()) {
            for (long id : ids) for (Accounts.Account a : all) if (a.mid == id) out.add(a);
        }
        if (out.isEmpty()) {
            Accounts.Account c = Accounts.current();
            if (c != null) out.add(c);
        }
        return out;
    }

    /**
     * 执行一个动作：单账号模式直接跑；多账号模式逐个账号切换会话各跑一次。
     * 返回空串表示单账号，否则返回「N/M 账号」摘要。
     */
    /** 可单独关闭的功能项：键、显示名交替。 */
    public static final String[] OPS = {
            "like", "点赞", "coin", "投币", "triple", "一键三连", "fav", "收藏",
            "share", "分享", "reply", "评论", "follow", "关注"};

    private static final String OFF = "multi_off";

    /** 某个功能是否参与批量；默认全开，关掉的记在 multi_off 里。 */
    public static boolean opOn(String key) {
        if (key == null || key.isEmpty()) return true;
        for (String x : Prefs.get(OFF).split(",")) if (x.trim().equals(key)) return false;
        return true;
    }

    public static void opSet(String key, boolean on) {
        if (key == null || key.isEmpty()) return;
        java.util.List<String> keep = new ArrayList<>();
        for (String x : Prefs.get(OFF).split(",")) {
            String t = x.trim();
            if (!t.isEmpty() && !t.equals(key)) keep.add(t);
        }
        if (!on) keep.add(key);
        StringBuilder sb = new StringBuilder();
        for (String x : keep) {
            if (sb.length() > 0) sb.append(',');
            sb.append(x);
        }
        Prefs.set(OFF, sb.toString());
    }

    /** 功能项的显示名。 */
    public static String opName(String key) {
        for (int i = 0; i < OPS.length; i += 2) if (OPS[i].equals(key)) return OPS[i + 1];
        return key == null ? "" : key;
    }

    /** 带功能键的执行：该功能被关掉时退化成单账号执行。 */
    public static String run(String key, Op op) throws Exception {
        if (!opOn(key)) {
            op.run();
            return "";
        }
        return run(op, opName(key));
    }

    /** 不分功能项的批量执行。 */
    public static String run(Op op) throws Exception {
        return run(op, "");
    }

    private static String run(Op op, String label) throws Exception {
        List<Accounts.Account> ts = targets();
        if (ts.size() <= 1) {
            op.run();
            return "";
        }
        Progress.Ticket tk = Progress.begin(App.get(),
                label == null || label.isEmpty() ? "多账号操作" : "多账号·" + label);
        int ok = 0;
        Exception first = null;
        try {
            int n = ts.size();
            for (int i = 0; i < n; i++) {
                Accounts.Account a = ts.get(i);
                tk.update((i + 1) + "/" + n + " 账号：" + (a.name == null ? "" : a.name), i * 100 / n);
                Prefs.begin(session(a));
                try {
                    op.run();
                    ok++;
                } catch (Exception e) {
                    if (first == null) first = e;
                } finally {
                    Prefs.end();
                }
            }
            if (ok == 0) {
                tk.fail("全部失败：" + (first == null ? "操作失败" : first.getMessage()));
                throw first == null ? new Exception("操作失败") : first;
            }
            tk.done("完成 " + ok + "/" + n + " 账号");
            return ok + "/" + ts.size() + " 账号";
        } catch (Exception e) {
            if (ok == 0) tk.fail("操作失败");
            throw e;
        }
    }
}
