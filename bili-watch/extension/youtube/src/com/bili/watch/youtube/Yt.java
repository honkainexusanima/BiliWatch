package com.bili.watch.youtube;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.zip.GZIPInputStream;

/**
 * YouTube InnerTube 原生客户端（完全不依赖 WebView）。
 * <p>
 * 浏览 / 搜索 / 详情 / 评论 / 点赞 / 订阅 全部走 www.youtube.com/youtubei/v1/* 官方 JSON 接口，
 * 播放地址走 /youtubei/v1/player 的多客户端解析（ANDROID / IOS / WEB / TV），取带音轨的 mp4 直链
 * 交给 MediaPlayer。登录态只依赖本机保存的 Cookie（含 SAPISID 时自动加 SAPISIDHASH 头）。
 */
final class Yt {
    static final String BASE = "https://www.youtube.com";
    static final String KEY = "AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8";
    static final String WEB_CV = "2.20261222.00.00";

    static final class Cli {
        final String name, version, ua;
        final int id;

        Cli(String n, String v, String u, int i) {
            name = n;
            version = v;
            ua = u;
            id = i;
        }
    }

    static final Cli WEB = new Cli("WEB", WEB_CV,
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/126.0.0.0 Safari/537.36", 1);
    static final Cli MWEB = new Cli("MWEB", "2.20261222.01.00",
            "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/126.0.0.0 Mobile Safari/537.36", 2);
    static final Cli ANDROID = new Cli("ANDROID", "20.10.38",
            "com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip", 3);
    static final Cli IOS = new Cli("IOS", "20.10.4",
            "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)", 5);
    /** VR 客户端：老机器上最稳的一条，常年不需要 PO Token。 */
    static final Cli VR = new Cli("ANDROID_VR", "1.60.19",
            "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12; en_US; Quest 3; gzip)", 28);
    static final Cli TV = new Cli("TVHTML5_SIMPLY_EMBEDDED_PLAYER", "2.0",
            "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version", 85);

    /** 播放线路顺序：手表优先吃直链，先移动端再网页端。 */
    static final Cli[] LINES = {ANDROID, VR, IOS, WEB, MWEB};

    static final class Stream {
        String url;
        String label = "";
        String mime = "";
        int itag;
        int height;
        long size;
        boolean audio;

        String title() {
            if (audio) return "仅音频 " + (itag == 140 ? "128k" : "m4a");
            String q = label;
            if (q == null || q.isEmpty()) q = height > 0 ? height + "p" : ("itag " + itag);
            return q + " · " + (size > 0 ? (size / 1048576) + "MB" : "在线");
        }
    }

    static final class Play {
        final List<Stream> streams = new ArrayList<>();
        String title = "";
        String author = "";
        String channelId = "";
        long seconds;
        String status = "";
        String reason = "";
        String line = "";
        boolean live;
        int cipherOnly;

        Stream best() {
            Stream muxed = null;
            Stream audio = null;
            for (Stream s : streams) {
                if (s.audio) {
                    if (audio == null) audio = s;
                } else if (muxed == null || s.height > muxed.height) {
                    muxed = s;
                }
            }
            return muxed != null ? muxed : audio;
        }

        boolean ok() {
            return best() != null;
        }
    }

    private final SharedPreferences prefs;
    private final JSONObject cookies = new JSONObject();
    private String visitor;

    Yt(Context c) {
        prefs = c.getSharedPreferences("youtube_ext", Context.MODE_PRIVATE);
        visitor = prefs.getString("visitor", null);
        reload();
        // 欧洲等地区会先跳「同意 Cookie」页，带上这两个值直接跳过
        try {
            if (!cookies.has("CONSENT")) cookies.put("CONSENT", "YES+cb.20240101-00-p0.en+FX+000");
            if (!cookies.has("SOCS")) cookies.put("SOCS", "CAI");
        } catch (JSONException ignored) {
        }
    }

    void reload() {
        String raw = prefs.getString("cookie_json", "");
        try {
            JSONObject o = new JSONObject(raw == null || raw.isEmpty() ? "{}" : raw);
            Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String k = it.next();
                String v = o.optString(k, "");
                if (v != null && !v.isEmpty()) {
                    try {
                        cookies.put(k, v);
                    } catch (JSONException ignored) {
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /* ---------------- Cookie ---------------- */

    String cookieHeader() {
        StringBuilder sb = new StringBuilder();
        Iterator<String> it = cookies.keys();
        while (it.hasNext()) {
            String k = it.next();
            if (sb.length() > 0) sb.append("; ");
            sb.append(k).append('=').append(cookies.optString(k, ""));
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    String cookieDump() {
        return cookieHeader();
    }

    boolean logged() {
        return cookies.has("SID") || cookies.has("SAPISID") || cookies.has("__Secure-3PSID")
                || cookies.has("__Secure-1PSID");
    }

    int cookieCount() {
        return cookies.length();
    }

    /** 粘贴整段 Cookie（"a=1; b=2" 或 "cookie: ..."）。返回写入条数。 */
    int importCookies(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (s.toLowerCase(Locale.US).startsWith("cookie:")) s = s.substring(7);
        s = s.replace('\n', ';').replace('\r', ';');
        int n = 0;
        for (String part : s.split(";")) {
            String p = part.trim();
            if (p.isEmpty()) continue;
            int eq = p.indexOf('=');
            if (eq <= 0 || eq == p.length() - 1) continue;
            String name = p.substring(0, eq).trim();
            String value = p.substring(eq + 1).trim();
            if (name.isEmpty() || value.isEmpty()) continue;
            try {
                cookies.put(name, value);
                n++;
            } catch (JSONException ignored) {
            }
        }
        if (n > 0) save();
        return n;
    }

    void clearCookies() {
        for (String k : new ArrayList<>(keys(cookies))) {
            cookies.remove(k);
        }
        save();
    }

    private static List<String> keys(JSONObject o) {
        List<String> l = new ArrayList<>();
        Iterator<String> it = o.keys();
        while (it.hasNext()) l.add(it.next());
        return l;
    }

    private void save() {
        prefs.edit().putString("cookie_json", cookies.toString()).apply();
    }

    private String sapisid() {
        String v = cookies.optString("SAPISID", "");
        if (v.isEmpty()) v = cookies.optString("__Secure-3PAPISID", "");
        if (v.isEmpty()) v = cookies.optString("__Secure-1PAPISID", "");
        return v.isEmpty() ? null : v;
    }

    private String authHeader() {
        String sid = sapisid();
        if (sid == null) return null;
        long ts = System.currentTimeMillis() / 1000L;
        String hash = sha1(ts + " " + sid + " " + BASE);
        if (hash == null) return null;
        return "SAPISIDHASH " + ts + "_" + hash;
    }

    private static String sha1(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] d = md.digest(s.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format(Locale.US, "%02x", b));
            return sb.toString();
        } catch (Throwable t) {
            return null;
        }
    }

    /* ---------------- 请求 ---------------- */

    static JSONObject o(Object... kv) {
        JSONObject j = new JSONObject();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            try {
                j.put(String.valueOf(kv[i]), kv[i + 1]);
            } catch (JSONException ignored) {
            }
        }
        return j;
    }

    private JSONObject context(Cli c) {
        JSONObject client = o("clientName", c.name, "clientVersion", c.version,
                "hl", "zh-CN", "gl", "US", "userAgent", c.ua,
                "utcOffsetMinutes", 480);
        try {
            if (visitor != null) client.put("visitorData", visitor);
            if ("ANDROID".equals(c.name)) {
                client.put("androidSdkVersion", 30);
                client.put("osName", "Android");
                client.put("osVersion", "11");
            } else if ("ANDROID_VR".equals(c.name)) {
                client.put("androidSdkVersion", 32);
                client.put("osName", "Android");
                client.put("osVersion", "12");
                client.put("deviceMake", "Oculus");
                client.put("deviceModel", "Quest 3");
            } else if ("IOS".equals(c.name)) {
                client.put("deviceModel", "iPhone16,2");
                client.put("osName", "iOS");
                client.put("osVersion", "17.5.1.21F90");
            }
        } catch (JSONException ignored) {
        }
        return o("client", client);
    }

    private JSONObject exec(String api, JSONObject body, Cli cli, boolean auth) throws IOException {
        HttpURLConnection c = null;
        try {
            URL u = new URL(BASE + "/youtubei/v1/" + api + "?key=" + KEY + "&prettyPrint=false");
            c = (HttpURLConnection) u.openConnection();
            c.setConnectTimeout(12000);
            c.setReadTimeout(18000);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setInstanceFollowRedirects(true);
            c.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            c.setRequestProperty("Accept", "application/json");
            c.setRequestProperty("Accept-Encoding", "gzip");
            c.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.6");
            c.setRequestProperty("User-Agent", cli.ua);
            c.setRequestProperty("X-Youtube-Client-Name", String.valueOf(cli.id));
            c.setRequestProperty("X-Youtube-Client-Version", cli.version);
            c.setRequestProperty("X-Goog-Api-Format-Version", "2");
            c.setRequestProperty("Origin", BASE);
            c.setRequestProperty("Referer", BASE + "/");
            String ck = cookieHeader();
            if (ck != null) c.setRequestProperty("Cookie", ck);
            if (visitor != null && !visitor.isEmpty()) {
                c.setRequestProperty("X-Goog-Visitor-Id", visitor);
            }
            if (auth) {
                String a = authHeader();
                if (a != null) {
                    c.setRequestProperty("Authorization", a);
                    c.setRequestProperty("X-Goog-AuthUser", "0");
                    c.setRequestProperty("X-Origin", BASE);
                }
            }
            byte[] data = body.toString().getBytes("UTF-8");
            c.setFixedLengthStreamingMode(data.length);
            OutputStream os = c.getOutputStream();
            os.write(data);
            os.flush();
            os.close();
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String text = read(in, c.getContentEncoding());
            if (code >= 400) {
                throw new IOException("YouTube 接口返回 " + code
                        + (text != null && text.length() > 120 ? "" : "：" + text));
            }
            if (text == null || text.trim().isEmpty()) return new JSONObject();
            JSONObject j = new JSONObject(text);
            JSONObject rc = j.optJSONObject("responseContext");
            if (visitor == null && rc != null) {
                String v = rc.optString("visitorData", "");
                if (!v.isEmpty() && v.length() > 20) {
                    visitor = v;
                    prefs.edit().putString("visitor", v).apply();
                }
            }
            return j;
        } catch (JSONException e) {
            throw new IOException("YouTube 返回格式异常");
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static String read(InputStream in, String enc) throws IOException {
        if (in == null) return "";
        InputStream s = in;
        if (enc != null && enc.toLowerCase(Locale.US).contains("gzip")) s = new GZIPInputStream(in);
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = s.read(buf)) > 0) bo.write(buf, 0, n);
        try {
            s.close();
        } catch (Throwable ignored) {
        }
        return new String(bo.toByteArray(), "UTF-8");
    }

    /* ---------------- 浏览 / 搜索 ---------------- */

    JSONObject browse(String browseId, String params, String cont) throws IOException {
        JSONObject body = o("context", context(WEB));
        try {
            if (browseId != null) body.put("browseId", browseId);
            if (params != null) body.put("params", params);
            if (cont != null) body.put("continuation", cont);
        } catch (JSONException ignored) {
        }
        return exec("browse", body, WEB, true);
    }

    /** 频道视频标签的 params（网页里视频 tab 的固定值）。 */
    static final String CH_VIDEOS = "EgZ2aWRlb3PyBgQKAjoA";

    JSONObject browseChannel(String channelId, String cont) throws IOException {
        return browse(channelId, CH_VIDEOS, cont);
    }

    JSONObject search(String q, String cont) throws IOException {
        JSONObject body = o("context", context(WEB), "query", q);
        try {
            if (cont != null) body.put("continuation", cont);
        } catch (JSONException ignored) {
        }
        return exec("search", body, WEB, true);
    }

    JSONObject next(String videoId, String cont) throws IOException {
        JSONObject body = o("context", context(WEB));
        try {
            if (videoId != null) body.put("videoId", videoId);
            if (cont != null) body.put("continuation", cont);
        } catch (JSONException ignored) {
        }
        return exec("next", body, WEB, true);
    }

    String account() {
        try {
            JSONObject j = exec("account/account_menu", o("context", context(WEB)), WEB, true);
            String n = str(find(j, "accountName"));
            if (n == null || n.isEmpty()) n = str(find(j, "email"));
            return n == null ? "" : n;
        } catch (Throwable t) {
            return "";
        }
    }

    /* ---------------- 播放 ---------------- */

    Play play(String videoId) {
        Play best = new Play();
        int ciphers = 0;
        for (Cli cli : LINES) {
            Play p = new Play();
            p.line = cli.name;
            try {
                JSONObject body = o("context", context(cli), "videoId", videoId,
                        "contentCheckOk", true, "racyCheckOk", true);
                JSONObject j = exec("player", body, cli, "WEB".equals(cli.name) || "MWEB".equals(cli.name));
                readPlay(j, p);
            } catch (Throwable t) {
                p.status = "ERROR";
                p.reason = t.getMessage() == null ? "网络异常" : t.getMessage();
            }
            if (p.ok()) return p;
            ciphers += p.cipherOnly;
            if (best.streams.isEmpty() && p.reason != null && !p.reason.isEmpty()) {
                best.status = p.status;
                best.reason = p.reason;
                best.line = p.line;
            }
            if (best.title.isEmpty() && !p.title.isEmpty()) {
                best.title = p.title;
                best.author = p.author;
                best.channelId = p.channelId;
                best.seconds = p.seconds;
            }
        }
        best.cipherOnly = ciphers;
        if (best.reason == null || best.reason.isEmpty()) {
            best.reason = ciphers > 0 ? "拿到的是加密地址，当前线路都不给直链" : "没有可用的播放地址";
        }
        // InnerTube 全被挡时，退到公共 Invidious 镜像（走它们服务器代理取直链）
        Play inv = invidious(videoId);
        if (inv.ok()) {
            if (best.title.isEmpty()) {
                best.title = inv.title;
                best.author = inv.author;
                best.channelId = inv.channelId;
                best.seconds = inv.seconds;
            }
            best.streams.addAll(inv.streams);
            best.line = inv.line;
            best.status = "OK";
            best.reason = "";
        }
        return best;
    }

    private static final String[] INV = {
            "https://inv.nadeko.net", "https://invidious.nerdvpn.de", "https://yewtu.be"};

    private Play invidious(String videoId) {
        Play p = new Play();
        for (String base : INV) {
            p.line = "INVIDIOUS";
            try {
                String url = base + "/api/v1/videos/" + videoId
                        + "?fields=title,author,authorId,lengthSeconds,liveNow,formatStreams";
                JSONObject j = new JSONObject(httpGet(url));
                if (p.title.isEmpty()) {
                    p.title = j.optString("title", "");
                    p.author = j.optString("author", "");
                    p.channelId = j.optString("authorId", "");
                    p.seconds = j.optLong("lengthSeconds", 0);
                    p.live = j.optBoolean("liveNow", false);
                }
                org.json.JSONArray fs = j.optJSONArray("formatStreams");
                if (fs != null) {
                    for (int i = 0; i < fs.length(); i++) {
                        JSONObject f = fs.optJSONObject(i);
                        if (f == null) continue;
                        String u = f.optString("url", "");
                        String type = f.optString("type", "");
                        if (u.isEmpty() || !type.contains("mp4")) continue;
                        Stream st = new Stream();
                        st.url = u;
                        st.itag = f.optInt("itag", 0);
                        st.mime = type;
                        st.label = f.optString("qualityLabel", "");
                        String res = f.optString("resolution", "");
                        int x = res.indexOf('x');
                        if (x > 0) {
                            try {
                                st.height = Integer.parseInt(res.substring(x + 1).trim());
                            } catch (Throwable ignored) {
                            }
                        }
                        st.size = f.optLong("size", 0);
                        p.streams.add(st);
                    }
                }
                if (!p.streams.isEmpty()) return p;
            } catch (Throwable ignored) {
            }
        }
        return p;
    }

    static String httpGet(String url) throws IOException {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(15000);
            c.setRequestProperty("Accept", "application/json");
            c.setRequestProperty("Accept-Encoding", "gzip");
            c.setRequestProperty("User-Agent", WEB.ua);
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("镜像返回 " + code);
            return read(c.getInputStream(), c.getContentEncoding());
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private void readPlay(JSONObject j, Play p) {
        JSONObject st = j.optJSONObject("playabilityStatus");
        if (st != null) {
            p.status = st.optString("status", "");
            JSONObject reason = st.optJSONObject("reason");
            p.reason = reason != null ? str(reason) : st.optString("reason", "");
            if (p.reason != null && p.reason.startsWith("{")) p.reason = "";
        }
        JSONObject vd = j.optJSONObject("videoDetails");
        if (vd != null) {
            if (p.title.isEmpty()) p.title = vd.optString("title", "");
            if (p.author.isEmpty()) p.author = vd.optString("author", "");
            if (p.channelId.isEmpty()) p.channelId = vd.optString("channelId", "");
            if (p.seconds <= 0) p.seconds = vd.optLong("lengthSeconds", 0);
            if (vd.optBoolean("isLiveContent", false)) p.live = true;
        }
        JSONObject sd = j.optJSONObject("streamingData");
        if (sd == null) return;
        if (sd.optBoolean("isLive", false) || sd.has("hlsManifestUrl")) p.live = true;
        // 直播只给 HLS 清单，系统播放器原生支持
        String hls = sd.optString("hlsManifestUrl", "");
        if (!hls.isEmpty()) {
            Stream s = new Stream();
            s.url = hls;
            s.label = "直播 HLS";
            s.mime = "application/x-mpegURL";
            s.itag = 0;
            p.streams.add(s);
        }
        addFormats(sd.optJSONArray("formats"), p, false);
        addFormats(sd.optJSONArray("adaptiveFormats"), p, true);
    }

    private void addFormats(org.json.JSONArray arr, Play p, boolean adaptive) {
        if (arr == null) return;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject f = arr.optJSONObject(i);
            if (f == null) continue;
            String url = f.optString("url", "");
            if (url.isEmpty()) {
                if (f.has("signatureCipher") || f.has("cipher")) p.cipherOnly++;
                continue;
            }
            String mime = f.optString("mimeType", "");
            int itag = f.optInt("itag", 0);
            boolean video = mime.startsWith("video/");
            boolean hasAudio = f.has("audioQuality") || itag == 18 || itag == 22 || itag == 17 || itag == 36;
            if (!video || !mime.contains("mp4")) continue;
            if (adaptive && !hasAudio) continue;      // MediaPlayer 不能把音视频轨拼起来
            Stream s = new Stream();
            s.url = url;
            s.itag = itag;
            s.mime = mime;
            s.height = f.optInt("height", 0);
            s.label = f.optString("qualityLabel", "");
            s.size = f.optLong("contentLength", 0);
            s.audio = false;
            p.streams.add(s);
        }
        if (adaptive) {
            // 单独音轨：后台听视频用
            for (int i = 0; i < arr.length(); i++) {
                JSONObject f = arr.optJSONObject(i);
                if (f == null) continue;
                String url = f.optString("url", "");
                if (url.isEmpty()) continue;
                String mime = f.optString("mimeType", "");
                if (!mime.startsWith("audio/") || !mime.contains("mp4")) continue;
                Stream s = new Stream();
                s.url = url;
                s.itag = f.optInt("itag", 0);
                s.mime = mime;
                s.audio = true;
                s.size = f.optLong("contentLength", 0);
                p.streams.add(s);
            }
        }
    }

    /* ---------------- 互动 ---------------- */

    boolean like(String videoId, boolean add) {
        try {
            String api = add ? "like/like" : "like/removelike";
            exec(api, o("context", context(WEB), "target", o("videoId", videoId)), WEB, true);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    boolean dislike(String videoId) {
        try {
            exec("like/dislike", o("context", context(WEB), "target", o("videoId", videoId)), WEB, true);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    boolean subscribe(String channelId, boolean add) {
        try {
            String api = add ? "subscription/subscribe" : "subscription/unsubscribe";
            JSONObject body = o("context", context(WEB), "channelIds",
                    new org.json.JSONArray().put(channelId));
            exec(api, body, WEB, true);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    boolean comment(String params, String text) {
        try {
            JSONObject body = o("context", context(WEB), "createCommentParams", params,
                    "commentText", text);
            exec("comment/create_comment", body, WEB, true);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /* ---------------- JSON 小工具 ---------------- */

    /** 取 simpleText / runs / content 三种文案形态。 */
    static String str(Object o) {
        if (o == null) return "";
        if (o instanceof String) return (String) o;
        if (!(o instanceof JSONObject)) return "";
        JSONObject j = (JSONObject) o;
        String s = j.optString("simpleText", "");
        if (!s.isEmpty()) return s;
        org.json.JSONArray r = j.optJSONArray("runs");
        if (r != null) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < r.length(); i++) {
                JSONObject x = r.optJSONObject(i);
                if (x != null) sb.append(x.optString("text", ""));
            }
            return sb.toString();
        }
        s = j.optString("content", "");
        return s;
    }

    static String txt(JSONObject parent, String key) {
        return parent == null ? "" : str(parent.opt(key));
    }

    /** 深度优先找第一个带该键的对象。 */
    static JSONObject find(Object root, String key) {
        if (root instanceof JSONObject) {
            JSONObject j = (JSONObject) root;
            if (j.has(key) && j.opt(key) instanceof JSONObject) return j.optJSONObject(key);
            Iterator<String> it = j.keys();
            while (it.hasNext()) {
                Object v = j.opt(it.next());
                JSONObject r = find(v, key);
                if (r != null) return r;
            }
        } else if (root instanceof org.json.JSONArray) {
            org.json.JSONArray a = (org.json.JSONArray) root;
            for (int i = 0; i < a.length(); i++) {
                JSONObject r = find(a.opt(i), key);
                if (r != null) return r;
            }
        }
        return null;
    }

    /** 深度优先找所有名为 key 的值（字符串）。 */
    static void findAll(Object root, String key, List<String> out) {
        if (root instanceof JSONObject) {
            JSONObject j = (JSONObject) root;
            Iterator<String> it = j.keys();
            while (it.hasNext()) {
                String k = it.next();
                Object v = j.opt(k);
                if (key.equals(k) && v instanceof String) out.add((String) v);
                else findAll(v, key, out);
            }
        } else if (root instanceof org.json.JSONArray) {
            org.json.JSONArray a = (org.json.JSONArray) root;
            for (int i = 0; i < a.length(); i++) findAll(a.opt(i), key, out);
        }
    }

    static String encode(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (Throwable t) {
            return s;
        }
    }
}
