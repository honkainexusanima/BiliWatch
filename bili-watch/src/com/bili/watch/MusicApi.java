package com.bili.watch;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 在线音乐：网易云 / QQ / 酷狗三家搜索，播放地址按平台各自解析；
 * 受版权限制拿不到直链时，退到 B 站同名音源（只播 DASH 音频轨），保证能听。
 */
public final class MusicApi {
    public static final int NETEASE = 0;
    public static final int QQ = 1;
    public static final int KUGOU = 2;

    public static final class Song {
        public String title = "";
        public String artist = "";
        public String id = "";     // 网易 id / QQ songmid / 酷狗 hash
        public String album = "";
        public int source = NETEASE;
    }

    private MusicApi() {
    }

    public static String sourceName(int s) {
        switch (s) {
            case QQ: return "QQ 音乐";
            case KUGOU: return "酷狗";
            default: return "网易云";
        }
    }

    /* ---------------- 搜索 ---------------- */

    public static List<Song> search(String q, int source) throws IOException {
        switch (source) {
            case QQ: return searchQq(q);
            case KUGOU: return searchKugou(q);
            default: return searchNetease(q);
        }
    }

    /** 网易云：cloudsearch（免登录可用），只取前 20 条。 */
    private static List<Song> searchNetease(String q) throws IOException {
        String u = "https://music.163.com/api/cloudsearch/pc?s=" + Net.enc(q)
                + "&type=1&limit=20&offset=0";
        JSONObject r = Net.get(u, h("https://music.163.com/"));
        JSONObject result = r.optJSONObject("result");
        JSONArray arr = result == null ? null : result.optJSONArray("songs");
        List<Song> out = new ArrayList<>();
        for (int i = 0; arr != null && i < arr.length() && out.size() < 20; i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Song s = new Song();
            s.source = NETEASE;
            s.title = o.optString("name", "");
            s.id = String.valueOf(o.optLong("id", 0));
            JSONArray as = o.optJSONArray("ar");
            if (as == null) as = o.optJSONArray("artists");
            StringBuilder sb = new StringBuilder();
            for (int k = 0; as != null && k < as.length(); k++) {
                JSONObject a = as.optJSONObject(k);
                if (a == null) continue;
                if (sb.length() > 0) sb.append('/');
                sb.append(a.optString("name", ""));
            }
            s.artist = sb.toString();
            JSONObject al = o.optJSONObject("al");
            if (al == null) al = o.optJSONObject("album");
            if (al != null) s.album = al.optString("name", "");
            if (!s.title.isEmpty() && !"0".equals(s.id)) out.add(s);
        }
        return out;
    }

    /** QQ 音乐：smartbox 联想接口免登录返回 songmid，够表用。 */
    private static List<Song> searchQq(String q) throws IOException {
        String u = "https://c.y.qq.com/splcloud/fcgi-bin/smartbox_new.fcg?key=" + Net.enc(q)
                + "&format=json&g_tk=5381&loginUin=0&hostUin=0&inCharset=utf8&outCharset=utf-8"
                + "&notice=0&platform=yqq.json&needNewCode=0";
        JSONObject r = Net.get(u, h("https://y.qq.com/"));
        JSONObject d = r.optJSONObject("data");
        JSONObject song = d == null ? null : d.optJSONObject("song");
        JSONArray arr = song == null ? null : song.optJSONArray("itemlist");
        List<Song> out = new ArrayList<>();
        for (int i = 0; arr != null && i < arr.length() && out.size() < 20; i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Song s = new Song();
            s.source = QQ;
            s.title = o.optString("name", "");
            s.id = o.optString("mid", "");
            s.artist = o.optString("singer", "");
            if (!s.title.isEmpty() && !s.id.isEmpty()) out.add(s);
        }
        return out;
    }

    /** 酷狗：song_search_v2 返回 FileHash。 */
    private static List<Song> searchKugou(String q) throws IOException {
        String u = "https://songsearch.kugou.com/song_search_v2?keyword=" + Net.enc(q)
                + "&page=1&pagesize=20&platform=WebFilter&userid=-1&clientver=2000"
                + "&iscorrection=1&privilege_filter=0";
        JSONObject r = Net.get(u, h("https://www.kugou.com/"));
        JSONObject d = r.optJSONObject("data");
        JSONArray arr = d == null ? null : d.optJSONArray("lists");
        List<Song> out = new ArrayList<>();
        for (int i = 0; arr != null && i < arr.length() && out.size() < 20; i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Song s = new Song();
            s.source = KUGOU;
            s.title = o.optString("SongName", o.optString("FileName", ""));
            s.artist = o.optString("SingerName", "");
            s.album = o.optString("AlbumName", "");
            s.id = o.optString("FileHash", o.optString("HQFileHash", ""));
            if (!s.title.isEmpty() && !s.id.isEmpty()) out.add(s);
        }
        return out;
    }

    /* ---------------- 解析播放地址 ---------------- */

    /**
     * 返回 [直链, 说明]；拿不到直链返回 null。
     * 顺序：平台官方直链 → B 站同名音源。
     */
    public static String[] resolve(Song s) {
        if (s == null) return null;
        try {
            String u = direct(s);
            if (u != null && !u.isEmpty()) return new String[]{u, "在线直链"};
        } catch (Throwable ignored) {
        }
        try {
            String u = fromBili(s);
            if (u != null && !u.isEmpty()) return new String[]{u, "B 站音源"};
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static String direct(Song s) throws IOException {
        if (s.source == NETEASE) {
            String u = "https://music.163.com/song/media/outer/url?id=" + s.id + ".mp3";
            if (probe(u, "https://music.163.com/")) return u;
            String api = "https://music.163.com/api/song/enhance/player/url?ids=%5B" + s.id + "%5D&br=320000";
            JSONObject r = Net.get(api, h("https://music.163.com/"));
            JSONArray arr = r.optJSONArray("data");
            JSONObject o = arr == null ? null : arr.optJSONObject(0);
            String url = o == null ? "" : o.optString("url", "");
            return url.isEmpty() ? null : url.replaceFirst("^http:", "https:");
        }
        if (s.source == QQ) {
            JSONObject payload = new JSONObject();
            try {
                JSONObject req = new JSONObject();
                req.put("module", "vkey.GetVkeyServer");
                req.put("method", "CgiGetVkey");
                JSONObject p = new JSONObject();
                p.put("guid", "10000");
                p.put("songmid", new JSONArray().put(s.id));
                p.put("songtype", new JSONArray().put(0));
                p.put("uin", "0");
                p.put("loginflag", 1);
                p.put("platform", "20");
                req.put("param", p);
                payload.put("req_0", req);
                JSONObject comm = new JSONObject();
                comm.put("uin", 0);
                comm.put("format", "json");
                comm.put("ct", 24);
                comm.put("cv", 0);
                payload.put("comm", comm);
            } catch (Throwable ignored) {
            }
            JSONObject r = Net.postJson("https://u.y.qq.com/cgi-bin/musicu.fcg", payload.toString());
            JSONObject d = r.optJSONObject("req_0");
            JSONObject dd = d == null ? null : d.optJSONObject("data");
            JSONArray info = dd == null ? null : dd.optJSONArray("midurlinfo");
            JSONObject o = info == null ? null : info.optJSONObject(0);
            String purl = o == null ? "" : o.optString("purl", "");
            if (purl.isEmpty()) return null;
            String sip = "";
            JSONArray ss = dd.optJSONArray("sip");
            if (ss != null && ss.length() > 0) sip = ss.optString(0, "");
            return sip + purl;
        }
        // 酷狗：新版接口要 cookie，先用歌曲信息接口碰一下
        String u = "https://m.kugou.com/app/i/getSongInfo.php?cmd=playInfo&hash=" + s.id;
        JSONObject r = Net.get(u, h("https://m.kugou.com/"));
        String url = r.optString("url", "");
        if (url.isEmpty()) {
            JSONArray bk = r.optJSONArray("backup_url");
            if (bk != null && bk.length() > 0) url = bk.optString(0, "");
        }
        return url.isEmpty() ? null : url.replaceFirst("^http:", "https:");
    }

    /** B 站兜底：按「歌名 歌手」搜视频，取第一条的 DASH 音频轨。 */
    private static String fromBili(Song s) {
        String q = (s.title + " " + s.artist).trim();
        try {
            List<Models.Video> vs = BiliApi.search(q, 1);
            for (int i = 0; vs != null && i < Math.min(3, vs.size()); i++) {
                Models.Video v = vs.get(i);
                if (v == null || v.aid == 0 || v.cid == 0) continue;
                String u = BiliApi.playAudio(v.aid, v.cid);
                if (u != null && !u.isEmpty()) {
                    lastBiliTitle = v.title;
                    return u;
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** 兜底音源来源视频标题，界面上标一下，用户知道听到的是谁上传的。 */
    public static String lastBiliTitle = "";

    /** HEAD 探一下：网易直链在版权受限时会给 404。 */
    private static boolean probe(String url, String referer) {
        try {
            java.net.HttpURLConnection c = (java.net.HttpURLConnection)
                    new java.net.URL(url).openConnection();
            c.setInstanceFollowRedirects(true);
            c.setConnectTimeout(6000);
            c.setReadTimeout(6000);
            c.setRequestMethod("GET");
            c.setRequestProperty("User-Agent", Net.ua());
            c.setRequestProperty("Referer", referer);
            c.setRequestProperty("Range", "bytes=0-1024");
            int code = c.getResponseCode();
            String ct = c.getContentType();
            c.disconnect();
            if (code != 200 && code != 206) return false;
            return ct == null || ct.startsWith("audio") || ct.contains("octet-stream")
                    || ct.contains("mpeg") || ct.contains("mp4");
        } catch (Throwable t) {
            return false;
        }
    }

    private static java.util.Map<String, String> h(String referer) {
        java.util.Map<String, String> m = new java.util.HashMap<>();
        m.put("Referer", referer);
        m.put("User-Agent", Net.ua());
        return m;
    }
}
