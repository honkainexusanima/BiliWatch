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
 * B 站请求层：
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
        enableTls12();
        // 首次启动异步补一次设备指纹，失败不影响使用。
        Ui.bg(() -> {
            try {
                ensureDevice();
            } catch (Throwable ignored) {
            }
        });
    }

    /** 老系统（Android 4.x）默认不启用 TLS 1.2，B 站只收 1.2+，这里手动打开。 */
    private static void enableTls12() {
        try {
            int sdk = android.os.Build.VERSION.SDK_INT;
            if (sdk >= 9 && sdk < 21) {
                javax.net.ssl.SSLContext sc = javax.net.ssl.SSLContext.getInstance("TLSv1.2");
                sc.init(null, null, null);
                javax.net.ssl.HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory());
            }
        } catch (Throwable ignored) {
        }
    }

    /** 桌面端 UA：必须是真实存在的浏览器串，自造 UA（BiliWatch-Desktop 之类）会被 B 站风控。 */
    private static final String UA_DESKTOP = "Mozilla/5.0 (Windows NT 10.0; Win64; x64)"
            + " AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";

    /** 当前跑在电脑（JVM）还是手机（Android 运行时）。 */
    public static boolean desktop() {
        try {
            String v = System.getProperty("java.vm.vendor", "");
            String n = System.getProperty("java.vm.name", "");
            if (v != null && v.toLowerCase(java.util.Locale.ROOT).contains("android")) return false;
            if (n != null && (n.toLowerCase(java.util.Locale.ROOT).contains("dalvik")
                    || n.toLowerCase(java.util.Locale.ROOT).equals("art"))) return false;
            return true;
        } catch (Throwable t) {
            return true;
        }
    }

    public static String ua() {
        if (desktop()) return UA_DESKTOP;
        String model = Build.MODEL == null ? "Watch" : Build.MODEL.replaceAll("[^A-Za-z0-9._ -]", "");
        String chrome = Build.VERSION.SDK_INT >= 21 ? "103.0.5060.129" : "87.0.4280.141";
        return "Mozilla/5.0 (Linux; Android " + Build.VERSION.SDK_INT + "; " + model
                + ") AppleWebKit/537.36 (KHTML, like Gecko) Chrome/" + chrome + " Mobile Safari/537.36";
    }

    /** 指纹版本：UA 或取指纹方式变了就换一版，让老指纹自动作废。 */
    private static final int FP_VER = 2;

    /** UA / 指纹口径变了以后清掉旧 buvid，下次请求自动重新申请。 */
    private static void migrateFingerprint() {
        if (Prefs.getInt("fp_ver", 0) == FP_VER) return;
        Prefs.remove("buvid3");
        Prefs.remove("buvid4");
        Prefs.remove("_uuid");
        Prefs.remove("buvid_fp");
        Prefs.remove("wbi_key");
        Prefs.setInt("fp_ver", FP_VER);
    }

    /** 请求头值：去掉换行/控制字符，但保留空格（UA、Accept、Referer 都靠空格分隔）。 */
    public static String hdr(String v) {
        if (v == null) return "";
        StringBuilder b = new StringBuilder(v.length());
        for (int i = 0, n = v.length(); i < n; i++) {
            char c = v.charAt(i);
            if (c >= 0x20 && c < 0x7f) b.append(c);
        }
        return b.toString();
    }

    /** Cookie 名值里不能有空格、引号和控制字符，贴过来的多行 cookie 常带这些。 */
    public static String safe(String v) {
        if (v == null) return "";
        StringBuilder b = new StringBuilder(v.length());
        for (int i = 0, n = v.length(); i < n; i++) {
            char c = v.charAt(i);
            if (c > 0x20 && c < 0x7f && c != '"') b.append(c);
        }
        return b.toString();
    }

    /** 组装 Cookie：登录态 + 设备指纹。 */
    private static final ThreadLocal<Boolean> IN_ENSURE = new ThreadLocal<>();

    /** 没有 buvid3 时先补一张：B 站详情/评论/搜索在没有设备指纹时直接 412。 */
    private static void ensureDeviceQuiet(String url) {
        if (url == null) return;
        migrateFingerprint();
        if (!url.contains("api.bilibili.com") && !url.contains("passport.bilibili.com")) return;
        if (!Prefs.get("buvid3").isEmpty()) return;
        if (Boolean.TRUE.equals(IN_ENSURE.get())) return;
        long last = Prefs.getLong("buvid_try", 0);
        if (System.currentTimeMillis() - last < 5000) return;
        Prefs.setLong("buvid_try", System.currentTimeMillis());
        IN_ENSURE.set(Boolean.TRUE);
        try {
            ensureDevice();
        } catch (Throwable ignored) {
        } finally {
            IN_ENSURE.remove();
        }
    }

    public static String cookie() {
        StringBuilder sb = new StringBuilder();
        String sess = safe(Prefs.get("SESSDATA"));
        if (!sess.isEmpty()) sb.append("SESSDATA=").append(sess).append("; ");
        String csrf = safe(Prefs.get("bili_jct"));
        if (!csrf.isEmpty()) sb.append("bili_jct=").append(csrf).append("; ");
        String mid = safe(Prefs.get("DedeUserID"));
        if (!mid.isEmpty()) sb.append("DedeUserID=").append(mid).append("; ");
        String b3 = safe(Prefs.get("buvid3"));
        if (!b3.isEmpty()) sb.append("buvid3=").append(b3).append("; ");
        String b4 = safe(Prefs.get("buvid4"));
        if (!b4.isEmpty()) sb.append("buvid4=").append(b4).append("; ");
        String nut = safe(Prefs.get("b_nut"));
        if (!nut.isEmpty()) sb.append("b_nut=").append(nut).append("; ");
        String uu = safe(Prefs.get("_uuid"));
        if (!uu.isEmpty()) sb.append("_uuid=").append(uu).append("; ");
        return sb.toString();
    }

    /** 生成一份 _uuid（B 站统计/风控认这个值，缺了老被拦）。 */
    private static String newUuid() {
        java.util.Random r = new java.util.Random();
        StringBuilder sb = new StringBuilder();
        String hex = "0123456789ABCDEF";
        for (int i = 0; i < 32; i++) {
            if (i == 8 || i == 12 || i == 16 || i == 20) sb.append('-');
            if (i == 12) sb.append('4');
            else if (i == 16) sb.append("89AB".charAt(r.nextInt(4)));
            else sb.append(hex.charAt(r.nextInt(16)));
        }
        sb.append(Long.toString(System.currentTimeMillis()).substring(0, 5)).append("infoc");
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
                            Prefs.set(name, safe(o.optString("value", "")));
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
        if (Prefs.get("buvid3").isEmpty()) {
            Map<String, String> h = baseHeaders(WEB);
            h.put("Cookie", cookie());
            JSONObject r = exec(API + "/x/frontend/finger/spi", null, "GET", h);
            JSONObject d = r.optJSONObject("data");
            String b3 = d == null ? "" : d.optString("b_3", "");
            if (b3.isEmpty()) return;
            Prefs.set("buvid3", b3);
            Prefs.set("buvid4", d.optString("b_4", ""));
            Prefs.set("b_nut", String.valueOf(System.currentTimeMillis() / 1000));
        }
        if (Prefs.get("_uuid").isEmpty()) Prefs.set("_uuid", newUuid());
    }

    /** 被风控时重拿一份设备指纹：老指纹/IP 被标记后，只换 cookie 没用，得换 buvid。 */
    public static synchronized void refreshFingerprint() {
        long last = Prefs.getLong("fp_refresh", 0);
        if (System.currentTimeMillis() - last < 20000) return;
        Prefs.setLong("fp_refresh", System.currentTimeMillis());
        Prefs.remove("buvid3");
        Prefs.remove("buvid4");
        Prefs.remove("_uuid");
        Prefs.set("b_nut", String.valueOf(System.currentTimeMillis() / 1000));
        try {
            ensureDevice();
        } catch (Throwable ignored) {
        }
    }

    /** 只看 302 的 Location（b23.tv 短链展开用），拿不到返回空串。 */
    public static String redirect(String url) {
        java.net.HttpURLConnection c = null;
        try {
            c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setRequestProperty("User-Agent", ua());
            int code = c.getResponseCode();
            String loc = c.getHeaderField("Location");
            if (code >= 300 && code < 400 && loc != null) return loc;
            return "";
        } catch (Throwable t) {
            return "";
        } finally {
            if (c != null) c.disconnect();
        }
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

    /** 把状态码翻成人话，失败提示不再是一串 HTTP 404。 */
    private static String friendly(int status, String text) {
        switch (status) {
            case 412: return "被风控拦住了（412），过一会儿再试";
            case 403: return "接口拒绝了（403），可能需要登录";
            case 404: return "内容不存在（404），可能已经删了";
            case 429: return "请求太频繁（429），稍等再试";
            case 502:
            case 503:
            case 504: return "服务器忙（" + status + "），稍后重试";
            default:
                String extra = text == null || text.trim().isEmpty() ? "" : " " + trimTo(text, 80);
                return "请求失败（HTTP " + status + "）" + extra;
        }
    }

    /* ---- 临时 Cookie 收集 ----
       扫码登录成功后，服务端有两路把登录态交回来：poll 返回的 data.url 查询串，
       以及同一个响应里的 Set-Cookie。以前只读前者，一旦前者给空（或格式变了）
       就当作"没登录"，接着又把码判过期，于是界面刷出一张新二维码。 */
    private static volatile boolean jarOn;
    private static final java.util.LinkedHashMap<String, String> JAR =
            new java.util.LinkedHashMap<>();

    public static void captureCookies(boolean on) {
        jarOn = on;
        if (on) {
            synchronized (JAR) {
                JAR.clear();
            }
        }
    }

    public static String jarCookie(String name) {
        synchronized (JAR) {
            String v = JAR.get(name);
            return v == null ? "" : v;
        }
    }

    private static void eatCookie(String line) {
        if (line == null) return;
        int semi = line.indexOf(';');
        String first = semi >= 0 ? line.substring(0, semi) : line;
        int eq = first.indexOf('=');
        if (eq <= 0) return;
        String k = first.substring(0, eq).trim();
        String v = first.substring(eq + 1).trim();
        if (k.isEmpty() || v.isEmpty()) return;
        if (v.length() > 1 && v.startsWith("\"") && v.endsWith("\"")) {
            v = v.substring(1, v.length() - 1);
        }
        synchronized (JAR) {
            JAR.put(k, v);
        }
    }

    public static JSONObject get(String url) throws IOException {
        return get(url, null);
    }

    public static JSONObject get(String url, Map<String, String> extra) throws IOException {
        url = https(url);
        ensureDeviceQuiet(url);
        Map<String, String> h = baseHeaders(WEB);
        if (extra != null) h.putAll(extra);
        IOException last = null;
        boolean fpDone = false;
        for (int i = 0; i < 3; i++) {
            try {
                return exec(url, null, "GET", h);
            } catch (IOException e) {
                last = e;
                // 412 / 风控：先换一份设备指纹再打一次，多半就通了
                if (!fpDone && isRisk(e)) {
                    fpDone = true;
                    refreshFingerprint();
                    h = baseHeaders(WEB);
                    if (extra != null) h.putAll(extra);
                    sleep(400L);
                    continue;
                }
                // 4xx 是接口在拒绝我们（412 风控、403 未登录、404 已删），再重试只会更糟
                if (!retryable(e) || i == 2) throw e;
                sleep(150L * (i + 1));
            }
        }
        throw last == null ? new IOException("网络错误") : last;
    }

    /** 这次失败是不是被风控拦了。 */
    public static boolean isRisk(Throwable e) {
        String m = e == null || e.getMessage() == null ? "" : e.getMessage();
        return m.contains("风控") || m.contains("412") || m.contains("-352") || m.contains("-412");
    }

    private static void sleep(long ms) throws IOException {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new IOException("已取消");
        }
    }

    /** 只有网络层错误和 5xx/429 值得重试。 */
    private static boolean retryable(IOException e) {
        String m = e.getMessage() == null ? "" : e.getMessage();
        int hp = m.indexOf("HTTP ");
        if (hp >= 0) {
            int start = hp + 5;
            int end = start;
            while (end < m.length() && Character.isDigit(m.charAt(end))) end++;
            try {
                int code = Integer.parseInt(m.substring(start, end));
                return code >= 500 || code == 429;
            } catch (Throwable ignored) {
            }
        }
        // 412/403/404 友好文案里没有 HTTP 前缀，但含中文提示，不重试
        return !m.contains("风控") && !m.contains("拒绝了") && !m.contains("不存在")
                && !m.contains("太频繁") && !m.contains("参数错误") && !m.contains("未登录");
    }

    /** form 表单 POST（登录接口用）。 */
    public static JSONObject postForm(String url, String body) throws IOException {
        return postForm(url, body, null);
    }

    /** form 表单 POST，可覆盖请求头（直播接口要求 live.bilibili.com 的 Referer/Origin）。 */
    public static JSONObject postForm(String url, String body, Map<String, String> extra) throws IOException {
        url = https(url);
        ensureDeviceQuiet(url);
        Map<String, String> h = baseHeaders(WEB);
        if (extra != null) h.putAll(extra);
        h.put("Content-Type", "application/x-www-form-urlencoded");
        return exec(url, body, "POST", h);
    }

    /** JSON POST（动态发布等）。 */
    public static JSONObject postJson(String url, String json) throws IOException {
        ensureDeviceQuiet(url);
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
            for (Map.Entry<String, String> e : h.entrySet()) conn.setRequestProperty(e.getKey(), hdr(e.getValue()));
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
            if (jarOn) {
                try {
                    for (Map.Entry<String, java.util.List<String>> e
                            : conn.getHeaderFields().entrySet()) {
                        String k = e.getKey();
                        if (k == null || !"set-cookie".equalsIgnoreCase(k)) continue;
                        for (String v : e.getValue()) eatCookie(v);
                    }
                } catch (Throwable ignored) {
                }
            }
            InputStream is = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String text = is == null ? "" : read(is, null);
            if (status >= 400) throw new IOException(friendly(status, text));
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
        url = https(url);
        ensureDeviceQuiet(url);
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
            Map<String, String> hh = h == null ? baseHeaders(WEB) : h;
            for (Map.Entry<String, String> e : hh.entrySet()) conn.setRequestProperty(e.getKey(), hdr(e.getValue()));
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("Accept-Encoding", "identity");
            int status = conn.getResponseCode();
            if (status >= 400) throw new IOException("HTTP " + status + " @" + conn.getHeaderField("Server"));
            InputStream is = conn.getInputStream();
            long expect = conn.getContentLength();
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
            if (expect > 0 && total != expect) {
                throw new IOException("下载被截断（" + total + "/" + expect + "）");
            }
        } catch (IOException e) {
            // 截图/缓存都靠文件是否存在判断，残包会让播放器直接报解析错误
            if (!out.delete() && out.exists()) out.deleteOnExit();
            throw e;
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
                conn.setRequestProperty(e.getKey(), hdr(e.getValue()));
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
                // 412 之类会直接返回整页 HTML，别把它当 JSON 硬解
                throw new IOException(friendly(status, text));
            }
            if (status >= 400) throw new IOException(friendly(status, text));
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
        url = https(url);
        ensureDeviceQuiet(url);
        Map<String, String> h = baseHeaders(WEB);
        if (extra != null) h.putAll(extra);
        h.put("Accept-Encoding", "identity");
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(9000);
            conn.setReadTimeout(15000);
            for (Map.Entry<String, String> e : h.entrySet()) conn.setRequestProperty(e.getKey(), hdr(e.getValue()));
            int status = conn.getResponseCode();
            if (status >= 400) throw new IOException(friendly(status, ""));
            InputStream is = conn.getInputStream();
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
        java.io.BufferedInputStream bufIn = new java.io.BufferedInputStream(is, 8192);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = bufIn.read(buf)) > 0) bos.write(buf, 0, n);
        bufIn.close();
        byte[] raw = bos.toByteArray();
        boolean magic = raw.length > 1 && (raw[0] & 0xff) == 0x1f && (raw[1] & 0xff) == 0x8b;
        boolean head = encoding != null && encoding.toLowerCase(java.util.Locale.ROOT).contains("gzip");
        if (magic || head) {
            try {
                InputStream in = new GZIPInputStream(new java.io.ByteArrayInputStream(raw));
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                in.close();
                return new String(out.toByteArray(), StandardCharsets.UTF_8);
            } catch (IOException broken) {
                // 头写 gzip 但实际没压（部分代理会这样），按原样解
            }
        }
        return new String(raw, StandardCharsets.UTF_8);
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
    /** 「强制 HTTPS」开关：把裸 http 的接口/媒体地址升级成 https。 */
    public static String https(String url) {
        if (url == null) return url;
        if (url.startsWith("http://") && Prefs.getBool("https_only", true)) {
            return "https://" + url.substring(7);
        }
        return url;
    }

    public static String sign(String url) {
        try {
            if (!url.contains("?")) return url;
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
            int q = url.indexOf('?');
            String head = q < 0 ? url : url.substring(0, q + 1);
            String tail = url.contains("#") ? url.substring(url.indexOf('#')) : "";
            return head + query + "&wts=" + wts + "&w_rid=" + rid + tail;
        } catch (Throwable t) {
            return url;
        }
    }

    public static String md5(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] d = md.digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format(java.util.Locale.US, "%02x", b));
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

    public static String dec(String v) {
        if (v == null || v.isEmpty()) return "";
        try {
            return java.net.URLDecoder.decode(v, "UTF-8");
        } catch (Throwable t) {
            return v;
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
