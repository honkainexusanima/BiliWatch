package com.bili.watch;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 音乐相关的本地数据：收藏、最近播放、搜索历史。
 * 全部塞在 Prefs 的一个 JSON 数组里，键用「音源|id」，不占独立文件。
 */
public final class MusicStore {
    private static final String K_FAV = "music_favs";
    private static final String K_RECENT = "music_recent";
    private static final String K_HIST = "music_hist";
    private static final int RECENT_MAX = 30;
    private static final int HIST_MAX = 12;

    private MusicStore() {
    }

    /* ---------------- 序列化 ---------------- */

    private static JSONObject toJson(MusicApi.Song s) {
        JSONObject o = new JSONObject();
        try {
            o.put("t", s.title);
            o.put("a", s.artist);
            o.put("id", s.id);
            o.put("al", s.album);
            o.put("src", s.source);
            o.put("aid", s.artistId);
            o.put("nid", s.numId);
            o.put("cv", s.cover);
            o.put("d", s.dur);
        } catch (Throwable ignored) {
        }
        return o;
    }

    private static MusicApi.Song fromJson(JSONObject o) {
        if (o == null) return null;
        MusicApi.Song s = new MusicApi.Song();
        s.title = o.optString("t", "");
        s.artist = o.optString("a", "");
        s.id = o.optString("id", "");
        s.album = o.optString("al", "");
        s.source = o.optInt("src", MusicApi.NETEASE);
        s.artistId = o.optString("aid", "");
        s.numId = o.optString("nid", "");
        s.cover = o.optString("cv", "");
        s.dur = o.optInt("d", 0);
        return s.title.isEmpty() ? null : s;
    }

    private static String key(MusicApi.Song s) {
        return s.source + "|" + s.id + "|" + s.title;
    }

    private static List<MusicApi.Song> load(String k) {
        List<MusicApi.Song> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(Prefs.get(k, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                MusicApi.Song s = fromJson(arr.optJSONObject(i));
                if (s != null) out.add(s);
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    private static void save(String k, List<MusicApi.Song> list) {
        JSONArray arr = new JSONArray();
        for (MusicApi.Song s : list) arr.put(toJson(s));
        Prefs.set(k, arr.toString());
    }

    /* ---------------- 收藏 ---------------- */

    public static List<MusicApi.Song> favs() {
        return load(K_FAV);
    }

    public static boolean isFav(MusicApi.Song s) {
        if (s == null) return false;
        String k = key(s);
        for (MusicApi.Song f : favs()) if (key(f).equals(k)) return true;
        return false;
    }

    /** 收藏 / 取消收藏，返回操作后是否已收藏。 */
    public static boolean toggleFav(MusicApi.Song s) {
        if (s == null) return false;
        List<MusicApi.Song> all = favs();
        String k = key(s);
        for (int i = 0; i < all.size(); i++) {
            if (key(all.get(i)).equals(k)) {
                all.remove(i);
                save(K_FAV, all);
                return false;
            }
        }
        all.add(0, s);
        save(K_FAV, all);
        return true;
    }

    public static void clearFavs() {
        Prefs.set(K_FAV, "[]");
    }

    /* ---------------- 最近播放 ---------------- */

    public static List<MusicApi.Song> recent() {
        return load(K_RECENT);
    }

    public static void pushRecent(MusicApi.Song s) {
        if (s == null) return;
        List<MusicApi.Song> all = recent();
        String k = key(s);
        for (int i = 0; i < all.size(); i++) {
            if (key(all.get(i)).equals(k)) {
                all.remove(i);
                break;
            }
        }
        all.add(0, s);
        while (all.size() > RECENT_MAX) all.remove(all.size() - 1);
        save(K_RECENT, all);
    }

    public static void clearRecent() {
        Prefs.set(K_RECENT, "[]");
    }

    /* ---------------- 搜索历史 ---------------- */

    public static List<String> history() {
        List<String> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(Prefs.get(K_HIST, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                String s = arr.optString(i, "");
                if (!s.isEmpty()) out.add(s);
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    public static void pushHistory(String q) {
        if (q == null) return;
        String word = q.trim();
        if (word.isEmpty()) return;
        List<String> all = history();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).equalsIgnoreCase(word)) {
                all.remove(i);
                break;
            }
        }
        all.add(0, word);
        while (all.size() > HIST_MAX) all.remove(all.size() - 1);
        JSONArray arr = new JSONArray();
        for (String s : all) arr.put(s);
        Prefs.set(K_HIST, arr.toString());
    }

    public static void clearHistory() {
        Prefs.set(K_HIST, "[]");
    }
}
