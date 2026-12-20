package com.bili.watch;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 本地视频笔记：只存在本机 Prefs 里，按稿件分开，最多保留 200 条。 */
public final class Notes {

    public static class Note {
        public int sec;
        public String text;
        public long at;
    }

    private static final int KEEP = 200;

    private Notes() {
    }

    private static String key(String bvid) {
        return "note_" + (bvid == null ? "" : bvid);
    }

    public static List<Note> list(String bvid) {
        List<Note> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(Prefs.get(key(bvid)));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                Note n = new Note();
                n.sec = Math.max(0, o.optInt("s", 0));
                n.text = o.optString("t", "");
                n.at = o.optLong("at", 0);
                out.add(n);
                if (out.size() >= KEEP) break;
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    /** 全站笔记：返回 [bvid, 条数, 最后写入时间] 列表，按时间倒序。 */
    public static List<String[]> videos() {
        List<String[]> out = new ArrayList<>();
        try {
            java.util.Map<String, String> all = Prefs.all();
            for (String k : all.keySet()) {
                if (!k.startsWith("note_") || k.startsWith("note_title_")) continue;
                String bvid = k.substring(5);
                int n = count(bvid);
                if (n <= 0) continue;
                out.add(new String[]{bvid, String.valueOf(n), String.valueOf(latest(bvid))});
            }
        } catch (Throwable ignored) {
        }
        java.util.Collections.sort(out, (a, b) -> {
            try {
                return Long.compare(Long.parseLong(b[2]), Long.parseLong(a[2]));
            } catch (Throwable t) {
                return 0;
            }
        });
        return out;
    }

    public static long latest(String bvid) {
        List<Note> ns = list(bvid);
        return ns.isEmpty() ? 0 : ns.get(0).at;
    }

    /** 记下稿件标题，笔记列表里能显示人话。 */
    public static void title(String bvid, String t) {
        if (bvid == null || bvid.isEmpty() || t == null || t.isEmpty()) return;
        Prefs.set("note_title_" + bvid, t);
    }

    public static String title(String bvid) {
        return Prefs.get("note_title_" + bvid, "");
    }

    public static void add(String bvid, int sec, String text) {
        List<Note> ns = list(bvid);
        // 同一秒重复写就覆盖，避免误触堆一堆
        for (int i = 0; i < ns.size(); i++) {
            if (ns.get(i).sec == sec) {
                ns.remove(i);
                break;
            }
        }
        Note n = new Note();
        n.sec = Math.max(0, sec);
        n.text = text == null ? "" : text;
        n.at = System.currentTimeMillis();
        ns.add(0, n);
        save(bvid, ns);
    }

    public static void remove(String bvid, int index) {
        List<Note> ns = list(bvid);
        if (index < 0 || index >= ns.size()) return;
        ns.remove(index);
        save(bvid, ns);
    }

    public static int count(String bvid) {
        return list(bvid).size();
    }

    private static void save(String bvid, List<Note> ns) {
        JSONArray a = new JSONArray();
        for (int i = 0; i < ns.size() && i < KEEP; i++) {
            JSONObject o = new JSONObject();
            try {
                o.put("s", ns.get(i).sec);
                o.put("t", ns.get(i).text);
                o.put("at", ns.get(i).at);
            } catch (Throwable ignored) {
            }
            a.put(o);
        }
        Prefs.set(key(bvid), a.toString());
    }
}
