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
        public String artistId = "";   // 网易歌手 id / QQ 歌手 mid / 酷狗 hash
        public String numId = "";      // QQ 数字 id（聚合接口按它取流）
        public String cover = "";
        public int dur = 0;            // 秒
    }

    /** 歌手卡片：名字、头像、简介、热门歌。 */
    public static final class Artist {
        public String name = "";
        public String pic = "";
        public String desc = "";
        public List<Song> songs = new ArrayList<>();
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
            if (as != null && as.length() > 0) {
                JSONObject a0 = as.optJSONObject(0);
                if (a0 != null) s.artistId = String.valueOf(a0.optLong("id", 0));
            }
            s.dur = o.optInt("dt", 0) / 1000;
            JSONObject al0 = o.optJSONObject("al");
            if (al0 == null) al0 = o.optJSONObject("album");
            if (al0 != null) {
                s.cover = al0.optString("picUrl", "");
                if (s.artistId.isEmpty() || "0".equals(s.artistId)) {
                    JSONArray aa = al0.optJSONArray("artists");
                    if (aa != null && aa.length() > 0) {
                        JSONObject a0 = aa.optJSONObject(0);
                        if (a0 != null) s.artistId = String.valueOf(a0.optLong("id", 0));
                    }
                }
            }
            JSONObject al = o.optJSONObject("al");
            if (al == null) al = o.optJSONObject("album");
            if (al != null) s.album = al.optString("name", "");
            if (!s.title.isEmpty() && !"0".equals(s.id)) out.add(s);
        }
        return out;
    }

    /** QQ 音乐：先用聚合接口（给 mid + 数字 id + 歌手 mid + 封面），失败退回 smartbox。 */
    private static List<Song> searchQq(String q) throws IOException {
        List<Song> out = new ArrayList<>();
        try {
            String u = "https://api.vkeys.cn/v2/music/tencent?word=" + Net.enc(q) + "&num=20";
            JSONObject r = Net.get(u, h("https://api.vkeys.cn/"));
            JSONArray arr = r.optJSONArray("data");
            for (int i = 0; arr != null && i < arr.length() && out.size() < 20; i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Song s = new Song();
                s.source = QQ;
                s.title = o.optString("song", "");
                s.id = o.optString("mid", "");
                s.numId = o.optString("id", "");
                s.artist = o.optString("singer", "");
                s.album = o.optString("album", "");
                s.cover = o.optString("cover", "");
                JSONArray sl = o.optJSONArray("singer_list");
                JSONObject s0 = sl == null ? null : sl.optJSONObject(0);
                if (s0 != null) s.artistId = s0.optString("mid", "");
                s.dur = durText(o.optString("interval", ""));
                if (!s.title.isEmpty() && !s.id.isEmpty()) out.add(s);
            }
        } catch (Throwable ignored) {
        }
        if (!out.isEmpty()) return out;
        try {
            String u2 = "https://c.y.qq.com/splcloud/fcgi-bin/smartbox_new.fcg?key=" + Net.enc(q)
                    + "&format=json&g_tk=5381&loginUin=0&hostUin=0&inCharset=utf8&outCharset=utf-8"
                    + "&notice=0&platform=yqq.json&needNewCode=0";
            JSONObject r2 = Net.get(u2, h("https://y.qq.com/"));
            JSONObject d2 = r2.optJSONObject("data");
            JSONObject song2 = d2 == null ? null : d2.optJSONObject("song");
            JSONArray arr2 = song2 == null ? null : song2.optJSONArray("itemlist");
            for (int i = 0; arr2 != null && i < arr2.length() && out.size() < 20; i++) {
                JSONObject o = arr2.optJSONObject(i);
                if (o == null) continue;
                Song s = new Song();
                s.source = QQ;
                s.title = o.optString("name", "");
                s.id = o.optString("mid", "");
                s.artist = o.optString("singer", "");
                if (!s.title.isEmpty() && !s.id.isEmpty()) out.add(s);
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    /** "3分43秒" → 223 */
    private static int durText(String t) {
        try {
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("(\\d+)分(\\d+)秒").matcher(t == null ? "" : t);
            if (m.find()) return Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2));
            m = java.util.regex.Pattern.compile("^(\\d+):(\\d+)$").matcher(t == null ? "" : t);
            if (m.find()) return Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2));
        } catch (Throwable ignored) {
        }
        return 0;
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
            s.dur = o.optInt("Duration", 0);
            s.cover = o.optString("Image", "");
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
            String u = vkeysUrl(s);
            if (u != null && !u.isEmpty()) return new String[]{u, "聚合源直链"};
        } catch (Throwable ignored) {
        }
        try {
            String u = crossDirect(s);
            if (u != null && !u.isEmpty()) return new String[]{u, "跨平台直链"};
        } catch (Throwable ignored) {
        }
        try {
            String u = fromBili(s);
            if (u != null && !u.isEmpty()) return new String[]{u, "B 站音源"};
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** 聚合接口（api.vkeys.cn）按平台 id 取直链：网易/QQ 都有，酷狗没有。 */
    private static String vkeysUrl(Song s) throws IOException {
        String path = s.source == NETEASE ? "netease" : (s.source == QQ ? "tencent" : "");
        String id = s.source == QQ && !s.numId.isEmpty() ? s.numId : s.id;
        if (path.isEmpty() || id.isEmpty()) return null;
        JSONObject r = Net.get("https://api.vkeys.cn/v2/music/" + path + "?id=" + Net.enc(id),
                h("https://api.vkeys.cn/"));
        JSONObject d = r.optJSONObject("data");
        String u = d == null ? "" : d.optString("url", "");
        if (u.isEmpty() || "null".equals(u)) return null;
        return u.replaceFirst("^http:", "https:");
    }

    /** 跨平台兜底：拿歌名+歌手去另外两家搜，取第一条能直接播的。 */
    private static String crossDirect(Song s) {
        String q = (s.title + " " + firstArtist(s.artist)).trim();
        if (q.isEmpty()) return null;
        for (int src : new int[]{NETEASE, QQ, KUGOU}) {
            if (src == s.source) continue;
            try {
                List<Song> cand = search(q, src);
                for (int i = 0; i < cand.size() && i < 4; i++) {
                    Song c = cand.get(i);
                    if (!similar(c.title, s.title)) continue;
                    String u = direct(c);
                    if (u != null && !u.isEmpty()) {
                        crossFrom = sourceName(src) + " · " + c.title;
                        return u;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    /** 跨平台兜底命中的那首，界面上标一下来源。 */
    public static String crossFrom = "";

    private static boolean similar(String a, String b) {
        String x = a == null ? "" : a.replaceAll("[\\s\\(\\)（）\\-—·]", "");
        String y = b == null ? "" : b.replaceAll("[\\s\\(\\)（）\\-—·]", "");
        if (x.isEmpty() || y.isEmpty()) return false;
        return x.contains(y) || y.contains(x);
    }

    private static String firstArtist(String a) {
        if (a == null) return "";
        int i = a.indexOf('/');
        return i > 0 ? a.substring(0, i) : a;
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


    /* ---------------- 榜单 ---------------- */

    public static final int TOP_HOT = 0, TOP_NEW = 1, TOP_SOAR = 2, TOP_ORIGIN = 3, TOP_ELEC = 4;
    public static final String[] TOP_NAMES = {"热歌榜", "新歌榜", "飙升榜", "原创榜", "电音榜"};
    private static final long[] TOP_IDS = {3778678L, 3779629L, 19723756L, 2884035L, 1978921795L};

    /** 网易云官方榜单（免登录），取前 50 首。 */
    public static List<Song> toplist(int which) throws IOException {
        int w = Math.max(0, Math.min(which, TOP_IDS.length - 1));
        String u = "https://music.163.com/api/playlist/detail?id=" + TOP_IDS[w] + "&n=100&s=0";
        JSONObject r = Net.get(u, h("https://music.163.com/"));
        JSONObject res = r.optJSONObject("result");
        JSONArray arr = res == null ? null : res.optJSONArray("tracks");
        List<Song> out = new ArrayList<>();
        for (int i = 0; arr != null && i < arr.length() && out.size() < 50; i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Song s = new Song();
            s.source = NETEASE;
            s.title = o.optString("name", "");
            s.id = String.valueOf(o.optLong("id", 0));
            JSONArray as = o.optJSONArray("artists");
            if (as == null) as = o.optJSONArray("ar");
            StringBuilder sb = new StringBuilder();
            for (int k = 0; as != null && k < as.length(); k++) {
                JSONObject a = as.optJSONObject(k);
                if (a == null) continue;
                if (sb.length() > 0) sb.append('/');
                sb.append(a.optString("name", ""));
            }
            s.artist = sb.toString();
            if (as != null && as.length() > 0) {
                JSONObject a0 = as.optJSONObject(0);
                if (a0 != null) s.artistId = String.valueOf(a0.optLong("id", 0));
            }
            s.dur = o.optInt("duration", 0) / 1000;
            JSONObject al = o.optJSONObject("album");
            if (al == null) al = o.optJSONObject("al");
            if (al != null) {
                s.album = al.optString("name", "");
                s.cover = al.optString("picUrl", "");
            }
            if (!s.title.isEmpty() && !"0".equals(s.id)) out.add(s);
        }
        return out;
    }

    /* ---------------- 歌单 / 专辑（网易云，免登录可用） ---------------- */

    /** 歌单或专辑卡片。 */
    public static final class Collection {
        public String id = "";
        public String name = "";
        public String cover = "";
        public String creator = "";
        public String desc = "";
        public int count;
        public int kind;      // 0 歌单，1 专辑
        public boolean album() {
            return kind == 1;
        }
    }

    /** 搜歌单：cloudsearch type=1000。 */
    public static List<Collection> searchPlaylists(String q) throws IOException {
        return searchCollections(q, 1000, 0);
    }

    /** 搜专辑：cloudsearch type=10。 */
    public static List<Collection> searchAlbums(String q) throws IOException {
        return searchCollections(q, 10, 1);
    }

    private static List<Collection> searchCollections(String q, int type, int kind)
            throws IOException {
        String u = "https://music.163.com/api/cloudsearch/pc?s=" + Net.enc(q)
                + "&type=" + type + "&limit=20&offset=0";
        JSONObject r = Net.get(u, h("https://music.163.com/"));
        JSONObject result = r.optJSONObject("result");
        JSONArray arr = result == null ? null
                : (kind == 1 ? result.optJSONArray("albums") : result.optJSONArray("playlists"));
        List<Collection> out = new ArrayList<>();
        for (int i = 0; arr != null && i < arr.length() && out.size() < 20; i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Collection c = new Collection();
            c.kind = kind;
            c.id = String.valueOf(o.optLong("id", 0));
            c.name = o.optString("name", "");
            c.cover = o.optString(kind == 1 ? "picUrl" : "coverImgUrl", "");
            if (kind == 1) {
                c.count = o.optInt("size", 0);
                JSONObject ar = o.optJSONObject("artist");
                c.creator = ar == null ? "" : ar.optString("name", "");
            } else {
                c.count = o.optInt("trackCount", 0);
                JSONObject cr = o.optJSONObject("creator");
                c.creator = cr == null ? "" : cr.optString("nickname", "");
            }
            if (!c.name.isEmpty() && !"0".equals(c.id)) out.add(c);
        }
        return out;
    }

    /** 歌单里的歌（取前 100 首）。detail 只带一部分曲目，剩下的按 trackIds 补齐。 */
    public static List<Song> playlistTracks(String id) throws IOException {
        JSONObject r = Net.get("https://music.163.com/api/playlist/detail?id=" + Net.enc(id)
                + "&n=200&s=0", h("https://music.163.com/"));
        JSONObject res = r.optJSONObject("result");
        if (res == null) res = r.optJSONObject("playlist");
        if (res == null) return new ArrayList<>();
        List<Song> out = parseTracks(res.optJSONArray("tracks"), 100);
        JSONArray ids = res.optJSONArray("trackIds");
        if (ids != null && ids.length() > out.size()) {
            java.util.Set<String> have = new java.util.HashSet<>();
            for (Song s : out) have.add(s.id);
            StringBuilder q = new StringBuilder();
            int want = 0;
            for (int i = 0; i < ids.length() && out.size() + want < 100; i++) {
                JSONObject o = ids.optJSONObject(i);
                String sid = o == null ? "" : String.valueOf(o.optLong("id", 0));
                if (sid.isEmpty() || "0".equals(sid) || have.contains(sid)) continue;
                if (q.length() > 0) q.append(',');
                q.append(sid);
                want++;
            }
            if (q.length() > 0) {
                try {
                    JSONObject d = Net.get("https://music.163.com/api/song/detail?ids=%5B" + q + "%5D",
                            h("https://music.163.com/"));
                    out.addAll(parseTracks(d.optJSONArray("songs"), 100 - out.size()));
                } catch (Throwable ignored) {
                }
            }
        }
        return out;
    }

    /** 专辑里的歌：老的 /api/album/ 现在要手机验证（code -462），改走 /api/v1/album/。 */
    public static List<Song> albumTracks(String id) throws IOException {
        List<Song> out = new ArrayList<>();
        try {
            JSONObject r = loose("https://music.163.com/api/v1/album/" + Net.enc(id),
                    h("https://music.163.com/"));
            out = parseTracks(r.optJSONArray("songs"), 100);
        } catch (Throwable ignored) {
        }
        if (!out.isEmpty()) return out;
        JSONObject r = loose("https://music.163.com/api/album/" + Net.enc(id),
                h("https://music.163.com/"));
        return parseTracks(r.optJSONArray("songs"), 100);
    }

    /** 歌单详情里的作者/简介，列表头用。 */
    public static String playlistDesc(String id) {
        try {
            JSONObject r = Net.get("https://music.163.com/api/playlist/detail?id=" + Net.enc(id)
                    + "&n=0&s=0", h("https://music.163.com/"));
            JSONObject res = r.optJSONObject("result");
            if (res == null) return "";
            String d = res.optString("description", "").trim();
            if (d.isEmpty()) return "";
            return d.length() > 300 ? d.substring(0, 300) + "…" : d;
        } catch (Throwable t) {
            return "";
        }
    }

    /** 网易两套字段（artists/ar、album/al、duration/dt）统一解析。 */
    private static List<Song> parseTracks(JSONArray arr, int max) {
        List<Song> out = new ArrayList<>();
        for (int i = 0; arr != null && i < arr.length() && out.size() < max; i++) {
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
            if (as != null && as.length() > 0) {
                JSONObject a0 = as.optJSONObject(0);
                if (a0 != null) s.artistId = String.valueOf(a0.optLong("id", 0));
            }
            int dt = o.optInt("dt", 0);
            if (dt == 0) dt = o.optInt("duration", 0);
            s.dur = dt / 1000;
            JSONObject al = o.optJSONObject("al");
            if (al == null) al = o.optJSONObject("album");
            if (al != null) {
                s.album = al.optString("name", "");
                s.cover = al.optString("picUrl", "");
            }
            if (!s.title.isEmpty() && !"0".equals(s.id)) out.add(s);
        }
        return out;
    }

    /** 播放时该带哪个 Referer，防各站防盗链。 */
    public static String refererOf(String url) {
        if (url == null) return null;
        if (url.contains("163.com")) return "https://music.163.com/";
        if (url.contains("qq.com")) return "https://y.qq.com/";
        if (url.contains("kugou")) return "https://www.kugou.com/";
        if (url.contains("bilibili")) return "https://www.bilibili.com/";
        return null;
    }

    /* ---------------- 歌词 ---------------- */

    /** 取 LRC 文本；本平台没有就按「歌名 歌手」去别家找。 */
    public static String lyric(Song s) {
        if (s == null) return "";
        String t = "";
        if (s.id != null && !s.id.isEmpty()) {
            try {
                t = ownLyric(s);
            } catch (Throwable ignored) {
            }
            if (!t.trim().isEmpty()) return t;
        }
        String q = (s.title + " " + firstArtist(s.artist)).trim();
        for (int src : new int[]{NETEASE, QQ, KUGOU}) {
            if (src == s.source) continue;
            try {
                List<Song> cand = search(q, src);
                for (int i = 0; i < cand.size() && i < 3; i++) {
                    if (!similar(cand.get(i).title, s.title)) continue;
                    String l = ownLyric(cand.get(i));
                    if (!l.trim().isEmpty()) return l;
                }
            } catch (Throwable ignored) {
            }
        }
        return "";
    }

    /** 只知道歌名和歌手时，挨家搜一遍，取第一份能对上的 LRC。 */
    public static String lyricByQuery(String title, String artist) {
        String t = title == null ? "" : title.trim();
        if (t.isEmpty()) return "";
        String a = artist == null ? "" : artist.trim();
        String q = a.isEmpty() ? t : t + " " + a;
        for (int src : new int[]{NETEASE, QQ, KUGOU}) {
            try {
                List<Song> cand = search(q, src);
                for (int i = 0; i < cand.size() && i < 3; i++) {
                    if (!similar(cand.get(i).title, t)) continue;
                    String l = ownLyric(cand.get(i));
                    if (!l.trim().isEmpty()) return l;
                }
            } catch (Throwable ignored) {
            }
        }
        return "";
    }

    private static String ownLyric(Song s) throws IOException {
        if (s.source == NETEASE) {
            JSONObject r = Net.get("https://music.163.com/api/song/lyric?id=" + Net.enc(s.id)
                    + "&lv=1&kv=1&tv=-1", h("https://music.163.com/"));
            JSONObject lrc = r.optJSONObject("lrc");
            return lrc == null ? "" : lrc.optString("lyric", "");
        }
        if (s.source == QQ) {
            String u = "https://c.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg?songmid="
                    + Net.enc(s.id) + "&format=json&nobase64=1&g_tk=5381";
            JSONObject r = Net.get(u, h("https://y.qq.com/portal/player.html"));
            String l = r.optString("lyric", "");
            // 接口偶尔仍给 base64
            if (!l.contains("[") && l.length() > 24 && l.matches("[A-Za-z0-9+/=\\s]+")) {
                try {
                    l = new String(android.util.Base64.decode(l, android.util.Base64.DEFAULT), "UTF-8");
                } catch (Throwable ignored) {
                }
            }
            return l.replace("&#58;", ":").replace("&#10;", "\n").replace("&apos;", "'");
        }
        // 酷狗：先按 hash 找歌词 id，再下载
        String dur = s.dur > 0 ? String.valueOf(s.dur) : "";
        String u = "https://krcs.kugou.com/search?ver=1&man=yes&client=mobi&keyword=&duration="
                + Net.enc(dur) + "&hash=" + Net.enc(s.id);
        JSONObject r = Net.get(u, h("https://www.kugou.com/"));
        JSONArray cands = r.optJSONArray("candidates");
        JSONObject c0 = cands == null ? null : cands.optJSONObject(0);
        if (c0 == null) return "";
        String id = c0.optString("id", "");
        String key = c0.optString("accesskey", "");
        if (id.isEmpty() || key.isEmpty()) return "";
        JSONObject d = Net.get("https://lyrics.kugou.com/download?ver=1&client=pc&id="
                + Net.enc(id) + "&accesskey=" + Net.enc(key) + "&fmt=lrc&charset=utf8",
                h("https://www.kugou.com/"));
        String b64 = d.optString("content", "");
        if (b64.isEmpty()) return "";
        String txt = new String(android.util.Base64.decode(b64, android.util.Base64.DEFAULT), "UTF-8");
        return txt.replace("\r\n", "\n").replace("\r", "\n");
    }

    /* ---------------- 歌手 ---------------- */

    public static Artist artist(Song s) {
        Artist a = new Artist();
        if (s == null) return a;
        a.name = firstArtist(s.artist);
        try {
            if (s.source == NETEASE) {
                String id = s.artistId;
                if (id == null || id.isEmpty() || "0".equals(id)) id = neteaseArtistId(a.name);
                if (!id.isEmpty()) {
                    JSONObject r = loose("https://music.163.com/api/artist/" + Net.enc(id),
                            h("https://music.163.com/"));
                    JSONObject ar = r.optJSONObject("artist");
                    if (ar != null) {
                        a.name = ar.optString("name", a.name);
                        a.pic = ar.optString("picUrl", ar.optString("img1v1Url", ""));
                        a.desc = ar.optString("briefDesc", ar.optString("description", ""));
                        if (a.desc.trim().isEmpty()) a.desc = neteaseDesc(id);
                    }
                    JSONArray hot = r.optJSONArray("hotSongs");
                    for (int i = 0; hot != null && i < hot.length() && a.songs.size() < 20; i++) {
                        JSONObject o = hot.optJSONObject(i);
                        if (o == null) continue;
                        Song c = new Song();
                        c.source = NETEASE;
                        c.title = o.optString("name", "");
                        c.id = String.valueOf(o.optLong("id", 0));
                        c.artist = a.name;
                        c.artistId = id;
                        c.dur = o.optInt("dt", 0) / 1000;
                        if (!c.title.isEmpty()) a.songs.add(c);
                    }
                }
            } else if (s.source == QQ) {
                String mid = s.artistId;
                if (mid == null || mid.isEmpty()) mid = qqSingerMid(a.name);
                if (!mid.isEmpty()) {
                    JSONObject req = new JSONObject();
                    req.put("module", "music.musichallSinger.SingerInfoInter");
                    req.put("method", "GetSingerDetail");
                    JSONObject p = new JSONObject();
                    p.put("singer_mids", new JSONArray().put(mid));
                    p.put("pic", 1);
                    req.put("param", p);
                    JSONObject payload = new JSONObject();
                    payload.put("req_0", req);
                    JSONObject r = Net.get("https://u.y.qq.com/cgi-bin/musicu.fcg?data="
                            + Net.enc(payload.toString()), h("https://y.qq.com/"));
                    JSONObject r0 = r.optJSONObject("req_0");
                    JSONObject d = r0 == null ? null : r0.optJSONObject("data");
                    JSONArray list = d == null ? null : d.optJSONArray("singer_list");
                    JSONObject o = list == null ? null : list.optJSONObject(0);
                    JSONObject basic = o == null ? null : o.optJSONObject("basic_info");
                    if (basic != null) a.name = basic.optString("name", a.name);
                    JSONObject pic = o == null ? null : o.optJSONObject("pic");
                    if (pic != null) a.pic = pic.optString("pic", "");
                }
            }
            // 酷狗没有稳定的歌手接口，歌手页就用「名字 + 同歌手搜索结果」。
            if (a.songs.isEmpty()) {
                List<Song> got = search(a.name, s.source);
                for (int i = 0; i < got.size() && a.songs.size() < 20; i++) {
                    Song c = got.get(i);
                    if (c.artist.contains(a.name) || a.name.contains(firstArtist(c.artist))) a.songs.add(c);
                }
            }
        } catch (Throwable ignored) {
        }
        return a;
    }

    /** 歌手简介：/api/artist/introduction 返回 [{ti,txt}]，按小节拼。 */
    private static String neteaseDesc(String id) {
        try {
            JSONObject r = loose("https://music.163.com/api/artist/introduction?id=" + Net.enc(id),
                    h("https://music.163.com/"));
            JSONArray arr = r.optJSONArray("introduction");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; arr != null && i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String ti = o.optString("ti", "").trim(), tx = o.optString("txt", "").trim();
                if (tx.isEmpty()) continue;
                if (!ti.isEmpty()) sb.append("【").append(ti).append("】\n");
                sb.append(tx).append("\n");
                if (sb.length() > 1200) break;
            }
            return sb.toString().trim();
        } catch (Throwable t) {
            return "";
        }
    }

    private static String neteaseArtistId(String name) {
        try {
            JSONObject r = Net.get("https://music.163.com/api/search/get?s=" + Net.enc(name)
                    + "&type=100&limit=1&offset=0", h("https://music.163.com/"));
            JSONObject res = r.optJSONObject("result");
            JSONArray arr = res == null ? null : res.optJSONArray("artists");
            JSONObject o = arr == null ? null : arr.optJSONObject(0);
            return o == null ? "" : String.valueOf(o.optLong("id", 0));
        } catch (Throwable t) {
            return "";
        }
    }

    private static String qqSingerMid(String name) {
        try {
            List<Song> got = searchQq(name);
            for (int i = 0; i < got.size(); i++) {
                Song c = got.get(i);
                if (c.artist.contains(name) && c.artistId != null && !c.artistId.isEmpty()) return c.artistId;
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    /** 取 JSON：网易部分接口正文后带杂字节，直接解析会失败，这里截首尾大括号。 */
    private static JSONObject loose(String url, java.util.Map<String, String> hd) throws IOException {
        byte[] b = Net.bytes(url, hd);
        String t = new String(b, "UTF-8").trim();
        int a = t.indexOf('{'), z = t.lastIndexOf('}');
        if (a < 0 || z <= a) throw new IOException("返回不是 JSON");
        try {
            return new JSONObject(t.substring(a, z + 1));
        } catch (org.json.JSONException e) {
            throw new IOException("解析失败：" + e.getMessage());
        }
    }

    private static java.util.Map<String, String> h(String referer) {
        java.util.Map<String, String> m = new java.util.HashMap<>();
        m.put("Referer", referer);
        m.put("User-Agent", Net.ua());
        return m;
    }
}
