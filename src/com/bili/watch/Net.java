package com.bili.watch;

import android.os.Build;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.GZIPInputStream;

/**
 * B 站请求层（参考 BiliTerminal-Revival / Re-BiliTerminal 的接口实现）：
 * Web 端 Cookie 体系 + WBI 签名，appkey/appsec 只用于 TV 扫码取票。
 * 所有请求都带 buvid3，否则 ranking / rcmd 会返回 -352 风控。
 */
public final class Net {
    public static final String WEB = "https://www.bilibili.com/";
    public static final String API = "https://api.bilibili.com";
    public static final String PASSPORT = "https://passport.bilibili.com";

    private static final int[] MIXIN_TAB = {
            46, 47, 18, 2, 53, 8, 23, 32, 15, 50, 10, 31, 58, 3, 45, 35, 27, 43, 5, 49,
            33, 9, 42, 19, 29, 28, 14, 39, 12, 38, 41, 13, 37, 48, 7, 16, 24, 55, 40,
            61, 26, 17, 0, 1, 60, 51, 30, 4, 22, 25, 54, 21, 56, 59, 6, 63, 57, 62, 11,
            36, 20, 34, 44, 52};

    private Net() {}

    public static void init() {
        // 首次启动异步补一次设备指纹，失败不影响使用。
        Ui.bg(() -> {
            try {
                ensureDevice();
            } catch (Throwable ignored) {
            }
        });
    }

    public static String ua() {
        String model = Build.MODEL == null ? "Watch" : Build.MODEL.replaceAll("[^A-Za-z0-9._ -]", "");
        String chrome = Build.VERSION.SDK_INT >= 21 ? "103.0.5060.129" : "87.0.4280.141";
        return "Mozilla/5.0 (Linux; Android " + Build.VERSION.SDK_INT + "; " + model
                + ") AppleWebKit/537.36 (KHTML, like Gecko) Chrome/" + chrome + " Mobile Safari/537.36";
    }

    /** 组装 Cookie：登录态 + 设备指纹。 */
    public static String cookie() {
        StringBuilder sb = new StringBuilder();
        String sess = Prefs.get("SESSDATA");
        if (!sess.isEmpty()) sb.append("SESSDATA=").append(sess).append("; ");
        String csrf = Prefs.get("bili_jct");
        if (!csrf.isEmpty()) sb.append("bili_jct=").append(csrf).append("; ");
        String mid = Prefs.get("DedeUserID");
        if (!mid.isEmpty()) sb.append("DedeUserID=").append(mid).append("; ");
        String b3 = Prefs.get("buvid3");
        if (!b3.isEmpty()) sb.append("buvid3=").append(b3).append("; ");
        String b4 = Prefs.get("buvid4");
        if (!b4.isEmpty()) sb.append("buvid4=").append(b4).append("; ");
        String nut = Prefs.get("b_nut");
        if (!nut.isEmpty()) sb.append("b_nut=").append(nut).append("; ");
        return sb.toString();
    }

    public static boolean logged() {
        return !Prefs.get("SESSDATA").isEmpty();
    }

    public static void saveLogin(JSONObject cookieInfo, String accessKey) {
        try {
            if (cookieInfo != null) {
                org.json.JSONArray arr = cookieInfo.optJSONArray("cookies");
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o == null) continue;
                        String name = o.optString("name", "");
                        if ("SESSDATA".equals(name) || "bili_jct".equals(name)
                                || "DedeUserID".equals(name)) {
                            Prefs.set(name, o.optString("value", ""));
                        }
                    }
                }
            }
            if (accessKey != null && !accessKey.isEmpty()) Prefs.set("access_key", accessKey);
        } catch (Throwable ignored) {
        }
    }

    public static void logout() {
        Prefs.remove("SESSDATA");
        Prefs.remove("bili_jct");
        Prefs.remove("DedeUserID");
        Prefs.remove("access_key");
    }

    /** 没有 buvid3 时向 finger/spi 申请一份，后面所有接口复用。 */
    public static synchronized void ensureDevice() throws IOException {
        if (!Prefs.get("buvid3").isEmpty()) return;
        Map<String, String> h = baseHeaders(WEB);
        h.put("Cookie", cookie());
        JSONObject r = exec(API + "/x/frontend/finger/spi", null, "GET", h);
        JSONObject d = r.optJSONObject("data");
        if (d == null) return;
        Prefs.set("buvid3", d.optString("b_3", ""));
        Prefs.set("buvid4", d.optString("b_4", ""));
        Prefs.set("b_nut", String.valueOf(System.currentTimeMillis() / 1000));
    }

    public static Map<String, String> baseHeaders(String referer) {
        Map<String, String> h = new LinkedHashMap<>();
        h.put("User-Agent", ua());
        h.put("Referer", referer == null ? WEB : referer);
        h.put("Origin", "https://www.bilibili.com");
        h.put("Accept", "application/json, text/plain, */*");
        h.put("Accept-Language", "zh-CN,zh;q=0.9");
        String ck = cookie();
        if (!ck.isEmpty()) h.put("Cookie", ck);
        return h;
    }

    public static JSONObject get(String url) throws IOException {
        return get(url, null);
    }

    public static JSONObject get(String url, Map<String, String> extra) throws IOException {
        Map<String, String> h = baseHeaders(WEB);
        if (extra != null) h.putAll(extra);
        IOException last = null;
        for (int i = 0; i < 2; i++) {
            try {
                return exec(url, null, "GET", h);
            } catch (IOException e) {
                last = e;
                try {
                    Thread.sleep(150);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
        }
        throw last == null ? new IOException("网络错误") : last;
    }

    /** form 表单 POST（登录接口用）。 */
    public static JSONObject postForm(String url, String body) throws IOException {
        return postForm(url, body, null);
    }

    /** form 表单 POST，可覆盖请求头（直播接口要求 live.bilibili.com 的 Referer/Origin）。 */
    public static JSONObject postForm(String url, String body, Map<String, String> extra) throws IOException {
        Map<String, String> h = baseHeaders(WEB);
        if (extra != null) h.putAll(extra);
        h.put("Content-Type", "application/x-www-form-urlencoded");
        return exec(url, body, "POST", h);
    }

    /** JSON POST（动态发布等）。 */
    public static JSONObject postJson(String url, String json) throws IOException {
        Map<String, String> h = baseHeaders(WEB);
        h.put("Content-Type", "application/json");
        return exec(url, json, "POST", h);
    }

    /** multipart 上传单张图片，返回接口 JSON。 */
    public static JSONObject postMultipart(String url, Map<String, String> fields,
                                           String fileField, String fileName, byte[] data,
                                           String mime) throws IOException {
        String boundary = "----BW" + Long.toHexString(System.nanoTime());
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(9000);
            conn.setReadTimeout(30000);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            Map<String, String> h = baseHeaders(WEB);
            h.remove("Content-Type");
            for (Map.Entry<String, String> e : h.entrySet()) conn.setRequestProperty(e.getKey(), e.getValue());
            conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            java.io.DataOutputStream ds = new java.io.DataOutputStream(out);
            if (fields != null) {
                for (Map.Entry<String, String> e : fields.entrySet()) {
                    ds.writeBytes("--" + boundary + "\r\n");
                    ds.writeBytes("Content-Disposition: form-data; name=\"" + e.getKey() + "\"\r\n\r\n");
                    ds.write(e.getValue().getBytes("UTF-8"));
                    ds.writeBytes("\r\n");
                }
            }
            ds.writeBytes("--" + boundary + "\r\n");
            ds.writeBytes("Content-Disposition: form-data; name=\"" + fileField + "\"; filename=\""
                    + fileName + "\"\r\n");
            ds.writeBytes("Content-Type: " + (mime == null ? "image/*" : mime) + "\r\n\r\n");
            ds.write(data);
            ds.writeBytes("\r\n--" + boundary + "--\r\n");
            ds.flush();
            byte[] body = out.toByteArray();
            conn.setFixedLengthStreamingMode(body.length);
            java.io.OutputStream os = conn.getOutputStream();
            os.write(body);
            os.flush();
            os.close();
            int status = conn.getResponseCode();
            InputStream is = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String text = is == null ? "" : read(is, null);
            if (status >= 400) throw new IOException("HTTP " + status + " " + trimTo(text, 120));
            if (text.trim().startsWith("<")) throw new IOException("上传接口返回了网页");
            JSONObject r = new JSONObject(text);
            if (r.optInt("code", -1) != 0) {
                throw new IOException(r.optString("message", r.optString("msg", "上传失败")));
            }
            return r;
        } catch (org.json.JSONException e) {
            throw new IOException("上传返回格式异常");
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String trimTo(String s, int n) {
        return s == null ? "" : (s.length() <= n ? s : s.substring(0, n));
    }

    /** 普通 POST，参数拼在 query 上（点赞/投币等接口）。 */
    public static JSONObject postQuery(String url) throws IOException {
        Map<String, String> h = baseHeaders(WEB);
        h.put("Content-Type", "application/x-www-form-urlencoded");
        return exec(url, "", "POST", h);
    }

    /** 把 CDN 视频流拉到本地缓存（MediaPlayer 直接吃本地文件最稳）。 */
    public static void download(String url, java.io.File out, Map<String, String> h) throws IOException {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(9000);
            conn.setReadTimeout(20000);
            if (h != null) for (Map.Entry<String, String> e : h.entrySet()) conn.setRequestProperty(e.getKey(), e.getValue());
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("Accept-Encoding", "identity");
            int status = conn.getResponseCode();
            if (status >= 400) throw new IOException("HTTP " + status + " @" + conn.getHeaderField("Server"));
            InputStream is = conn.getInputStream();
            java.io.FileOutputStream os = new java.io.FileOutputStream(out);
            byte[] buf = new byte[16384];
            int n;
            long total = 0;
            while ((n = is.read(buf)) > 0) {
                os.write(buf, 0, n);
                total += n;
            }
            os.flush();
            os.close();
            is.close();
            if (total < 1024) throw new IOException("下载内容为空");
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static JSONObject exec(String url, String body, String method,
                                   Map<String, String> hs) throws IOException {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(9000);
            conn.setReadTimeout(20000);
            conn.setRequestMethod(method);
            conn.setInstanceFollowRedirects(true);
            for (Map.Entry<String, String> e : hs.entrySet()) {
                conn.setRequestProperty(e.getKey(), e.getValue());
            }
            conn.setRequestProperty("Accept-Encoding", "gzip");
            if (body != null && "POST".equals(method)) {
                conn.setDoOutput(true);
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                conn.setFixedLengthStreamingMode(bytes.length);
                OutputStream os = conn.getOutputStream();
                os.write(bytes);
                os.flush();
                os.close();
            }
            int status = conn.getResponseCode();
            InputStream is = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String text = read(is, conn.getContentEncoding());
            JSONObject obj;
            try {
                obj = new JSONObject(text);
            } catch (Exception e) {
                throw new IOException("接口返回异常（HTTP " + status + "）");
            }
            try {
                obj.put("_http", status);
            } catch (Throwable ignored) {
            }
            return obj;
        } catch (IOException e) {
            if (conn != null) conn.disconnect();
            throw e;
        }
    }

    /** 取原始字节（弹幕 XML 是 deflate 压缩的）。 */
    public static byte[] bytes(String url, Map<String, String> extra) throws IOException {
        Map<String, String> h = baseHeaders(WEB);
        if (extra != null) h.putAll(extra);
        h.put("Accept-Encoding", "identity");
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(9000);
            conn.setReadTimeout(15000);
            for (Map.Entry<String, String> e : h.entrySet()) conn.setRequestProperty(e.getKey(), e.getValue());
            int status = conn.getResponseCode();
            InputStream is = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
            if (is == null) throw new IOException("HTTP " + status);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            is.close();
            byte[] raw = bos.toByteArray();
            byte[] out = null;
            if (raw.length > 2 && (raw[0] & 0xFF) == 0x1f && (raw[1] & 0xFF) == 0x8b) {
                try {
                    java.util.zip.GZIPInputStream in = new java.util.zip.GZIPInputStream(new java.io.ByteArrayInputStream(raw));
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                    in.close();
                    out = bo.toByteArray();
                } catch (Throwable ignored) {
                }
            } else if (raw.length > 2 && (raw[0] & 0xFF) == 0x78) {
                out = inflate(raw, false, buf);
                if (out == null) out = inflate(raw, true, buf);
            } else if (raw.length > 8) {
                out = inflate(raw, true, buf);
            }
            return out != null && out.length > 0 ? out : raw;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static byte[] inflate(byte[] raw, boolean nowrap, byte[] buf) {
        try {
            java.util.zip.Inflater inf = new java.util.zip.Inflater(nowrap);
            inf.setInput(raw);
            ByteArrayOutputStream out = new ByteArrayOutputStream(raw.length * 4);
            while (!inf.finished()) {
                int got;
                try {
                    got = inf.inflate(buf);
                } catch (java.util.zip.DataFormatException e) {
                    return null;
                }
                if (got == 0) {
                    if (inf.needsInput() || inf.needsDictionary()) break;
                }
                out.write(buf, 0, got);
            }
            inf.end();
            return out.toByteArray();
        } catch (Throwable t) {
            return null;
        }
    }

    private static String read(InputStream is, String encoding) throws IOException {
        if (is == null) return "";
        InputStream in = is;
        if (encoding != null && encoding.toLowerCase().contains("gzip")) in = new GZIPInputStream(is);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        in.close();
        return new String(bos.toByteArray(), StandardCharsets.UTF_8);
    }

    /* ---------------- WBI 签名 ---------------- */

    private static String mixinKey() {
        String cached = Prefs.get("wbi_key");
        int day = Prefs.getInt("wbi_day", 0);
        int today = (int) (System.currentTimeMillis() / 86400000L);
        if (cached.length() == 32 && day == today) return cached;
        try {
            JSONObject nav = get(API + "/x/web-interface/nav");
            JSONObject data = nav.optJSONObject("data");
            JSONObject img = data == null ? null : data.optJSONObject("wbi_img");
            if (img == null) return cached;
            String imgKey = fileKey(img.optString("img_url", ""));
            String subKey = fileKey(img.optString("sub_url", ""));
            if (imgKey.isEmpty() || subKey.isEmpty()) return cached;
            String raw = imgKey + subKey;
            StringBuilder key = new StringBuilder();
            for (int i = 0; i < 32 && i < raw.length(); i++) key.append(raw.charAt(MIXIN_TAB[i]));
            Prefs.set("wbi_key", key.toString());
            Prefs.setInt("wbi_day", today);
            return key.toString();
        } catch (Throwable t) {
            return cached;
        }
    }

    private static String fileKey(String url) {
        try {
            String name = url.substring(url.lastIndexOf('/') + 1);
            int dot = name.lastIndexOf('.');
            return dot > 0 ? name.substring(0, dot) : name;
        } catch (Throwable t) {
            return "";
        }
    }

    /** 给 URL 补 wts / w_rid；失败时原样返回（legacy 接口仍可用）。 */
    public static String sign(String url) {
        try {
            String mixin = mixinKey();
            if (mixin.length() != 32) return url;
            String query = url.substring(url.indexOf('?') + 1);
            TreeMap<String, String> params = new TreeMap<>();
            for (String kv : query.split("&")) {
                if (kv.isEmpty()) continue;
                int eq = kv.indexOf('=');
                if (eq > 0) params.put(kv.substring(0, eq), kv.substring(eq + 1));
                else params.put(kv, "");
            }
            String wts = String.valueOf(System.currentTimeMillis() / 1000);
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<String, String> e : params.entrySet()) {
                if (sb.length() > 0) sb.append('&');
                sb.append(e.getKey()).append('=').append(e.getValue());
            }
            sb.append("&wts=").append(wts);
            String rid = md5(sb + mixin);
            return url.replace(query, "") + query + "&wts=" + wts + "&w_rid=" + rid;
        } catch (Throwable t) {
            return url;
        }
    }

    public static String md5(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] d = md.digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    public static String enc(String v) {
        try {
            return URLEncoder.encode(v == null ? "" : v, "UTF-8");
        } catch (Throwable t) {
            return "";
        }
    }

    public static String codeMessage(int code) {
        switch (code) {
            case -101: return "账号未登录";
            case -352: return "触发风控，请稍后再试";
            case -400: return "请求参数错误";
            case -403: return "权限不足";
            case -404: return "内容不存在";
            case -500: return "服务器错误";
            case -509: return "请求过于频繁";
            case 62002: return "稿件不可见";
            case 62004: return "稿件审核中";
            default: return "错误码 " + code;
        }
    }
}
