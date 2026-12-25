package com.bili.watch;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 媒体数据：收音机电台表与电视频道表联网获取，取回后落到 files/media/*.txt 本地缓存。
 * <p>
 * 取表顺序：本地缓存 → GitHub 原始文件 → 豆包 CDN → 安装包内精简副本。
 * 关键约定（曾经导致列表全空的坑）：
 * 1. 只有真的解析出条目才写进内存缓存，空表一律不缓存，下次调用还能重试；
 * 2. 主线程只读缓存，读不到就返回空并让 warm() 在后台下载，不阻塞界面；
 * 3. 内置副本只是兜底，用它的时候仍在后台拉一次完整表，成功后自动换成完整表。
 */
public final class MediaData {
    public static final class Station {
        public String name = "";
        public String url = "";
        public String where = "";
        public String country = "";
        public String tags = "";
        public int world; // 0 国内，1 世界
    }

    public static final class Channel {
        public String name = "";
        public String tags = "";
        public int group; // 0 国内，1 国际
        public final List<String> urls = new ArrayList<>();
    }

    private static volatile List<Station> stations;
    private static volatile List<Channel> channels;
    /**
     * 媒体表来源：GitHub 原始文件排第一（仓库里的 media/*.txt 一改，所有已装好的客户端下次刷新就生效，
     * 不用重新发版），豆包 CDN 作为备线（GitHub 不可达时用），两个都拿不到才退回安装包里的精简副本。
     */
    public static final String[] RADIO_URLS = {
            "https://raw.githubusercontent.com/honkainexusanima/BiliWatch/main/bili-watch/media/radio.txt",
            "https://aka.doubaocdn.com/s/XjkTEB809t"};
    public static final String[] TV_URLS = {
            "https://raw.githubusercontent.com/honkainexusanima/BiliWatch/main/bili-watch/media/tv.txt",
            "https://aka.doubaocdn.com/s/uhC3xHMSdb",
            "https://aka.doubaocdn.com/s/U6tgKyxpiw"};
    private static final long TTL = 7L * 24 * 3600 * 1000;

    private static final Map<String, String> countries = new LinkedHashMap<>();
    private static volatile boolean warming;
    /** 上一次联网失败的时间，避免界面反复重进时疯狂重试。 */
    private static volatile long lastFail;
    private static final long FAIL_GAP = 20 * 1000L;

    private MediaData() {
    }

    public static List<Station> stations(Context c) {
        List<Station> cur = stations;
        if (cur != null) return cur;
        Tbl t = table(c, "radio.txt", RADIO_URLS);
        List<Station> out = new ArrayList<>();
        try {
            out = parseRadio(t.body);
        } catch (Throwable ignored) {
        }
        if (!out.isEmpty()) {
            stations = out;
            if (t.fallback) kickRefresh(c, "radio.txt", RADIO_URLS);
        }
        return out;
    }

    public static List<Channel> channels(Context c) {
        List<Channel> cur = channels;
        if (cur != null) return cur;
        Tbl t = table(c, "tv.txt", TV_URLS);
        List<Channel> out = new ArrayList<>();
        try {
            out = parseTv(t.body);
        } catch (Throwable ignored) {
        }
        if (!out.isEmpty()) {
            channels = out;
            if (t.fallback) kickRefresh(c, "tv.txt", TV_URLS);
        }
        return out;
    }

    private static List<Station> parseRadio(String body) {
        List<Station> out = new ArrayList<>();
        if (body == null) return out;
        for (String line : body.split("\n")) {
            if (line.isEmpty() || "R1".equals(line)) continue;
            if (line.charAt(0) == '@') {
                int p = line.indexOf('\t');
                if (p > 1) countries.put(line.substring(1, p), line.substring(p + 1).trim());
                continue;
            }
            String[] f = line.split("\t", -1);
            if (f.length < 2) continue;
            Station st = new Station();
            st.name = f[0].trim();
            st.url = f[1].trim();
            st.world = f.length > 2 ? toInt(f[2]) : 0;
            st.country = f.length > 3 ? f[3].trim() : "";
            st.tags = f.length > 4 ? f[4].trim() : "";
            if (st.world == 0) st.where = st.tags.isEmpty() ? "国内" : lastTag(st.tags);
            else st.where = countries.containsKey(st.country)
                    ? countries.get(st.country) : st.country;
            if (st.name.isEmpty() || st.url.isEmpty()) continue;
            st.url = cleanUrl(st.url);
            if (st.url.isEmpty()) continue;
            out.add(st);
        }
        return out;
    }

    private static List<Channel> parseTv(String body) {
        List<Channel> out = new ArrayList<>();
        if (body == null) return out;
        for (String line : body.split("\n")) {
            if (line.isEmpty() || "T1".equals(line)) continue;
            String[] f = line.split("\t", -1);
            if (f.length < 2) continue;
            Channel ch = new Channel();
            ch.name = f[0].trim();
            ch.group = toInt(f[1]);
            ch.tags = f.length > 2 ? f[2].trim() : "";
            if (f.length > 3 && !f[3].isEmpty()) {
                for (String u : f[3].split(" ")) {
                    String x = cleanUrl(u);
                    if (!x.isEmpty() && !ch.urls.contains(x)) ch.urls.add(x);
                }
            }
            if (!ch.name.isEmpty() && !ch.urls.isEmpty()) out.add(ch);
        }
        return out;
    }

    /** 表里偶尔混进空格、引号、中文标点，粘到地址上就整条打不开，这里统一清一遍。 */
    private static String cleanUrl(String u) {
        if (u == null) return "";
        String s = u.trim();
        while (s.startsWith("\"") || s.startsWith("'")) s = s.substring(1);
        while (s.endsWith("\"") || s.endsWith("'") || s.endsWith("，")
                || s.endsWith("、") || s.endsWith(";")) {
            s = s.substring(0, s.length() - 1);
        }
        if (!s.startsWith("http://") && !s.startsWith("https://") && !s.startsWith("rtmp")) return "";
        return s.trim();
    }

    public static int stationCount(Context c) {
        return stations(c).size();
    }

    public static int channelCount(Context c) {
        return channels(c).size();
    }

    /** 手机端要显示国家名，先把码换成中文/英文全名。 */
    public static String countryName(String cc) {
        String v = countries.get(cc);
        return v == null || v.isEmpty() ? cc : v;
    }

    private static int toInt(String v) {
        try {
            return Integer.parseInt(v.trim());
        } catch (Throwable t) {
            return 0;
        }
    }

    private static String lastTag(String tags) {
        String[] p = tags.split(",");
        return p.length == 0 ? tags : p[p.length - 1].trim();
    }

    /** 本地缓存文件（files/media/*.txt）。 */
    private static java.io.File cacheFile(Context c, String name) {
        java.io.File dir = new java.io.File(c.getFilesDir(), "media");
        if (!dir.exists()) dir.mkdirs();
        return new java.io.File(dir, name);
    }

    private static final class Tbl {
        String body = "";
        boolean fallback;   // true 表示用的是安装包内置副本
    }

    /**
     * 取一张表：优先本地缓存，其次联网下载，都没有再退回安装包里的精简副本。
     * 缓存过期只在后台补更新，不挡当前这次读取。
     */
    private static Tbl table(Context c, String name, String[] urls) {
        Tbl t = new Tbl();
        java.io.File f = cacheFile(c, name);
        String body = f.exists() && f.length() > 64 ? read(f) : null;
        boolean mainThread = android.os.Looper.myLooper() == android.os.Looper.getMainLooper();
        if ((body == null || body.length() < 64) && !mainThread) {
            body = downloadAny(urls);
            if (body != null && body.length() > 64) {
                write(f, body);
            } else {
                lastFail = System.currentTimeMillis();
            }
        }
        if (body == null || body.length() < 64) {
            String a = null;
            try {
                a = asset(c, "media/" + name);
            } catch (Throwable ignored) {
            }
            if (a != null && a.length() > 64) {
                body = a;
                t.fallback = true;
            }
        }
        t.body = body == null ? "" : body;
        final String stale = body;
        final long age = f.exists() ? System.currentTimeMillis() - f.lastModified() : Long.MAX_VALUE;
        if (!t.fallback && stale != null && !stale.isEmpty() && age > TTL) {
            final Context app = c.getApplicationContext();
            Thread th = new Thread(() -> {
                String fresh = downloadAny(urls);
                if (fresh != null && fresh.length() > 64 && !fresh.equals(stale)) {
                    write(cacheFile(app, name), fresh);
                }
            }, "bw-media-refresh");
            th.setDaemon(true);
            th.start();
        }
        return t;
    }

    /** 内置兜底表用完就补一次完整表，成功后清内存缓存，下次渲染就是完整列表。 */
    private static void kickRefresh(final Context c, final String name, final String[] urls) {
        final Context app = c.getApplicationContext();
        Thread th = new Thread(() -> {
            String fresh = downloadAny(urls);
            if (fresh != null && fresh.length() > 64) {
                write(cacheFile(app, name), fresh);
                if ("radio.txt".equals(name)) stations = null;
                else channels = null;
            }
        }, "bw-media-full");
        th.setDaemon(true);
        th.start();
    }

    /** 两张表是否都已解析出条目。 */
    public static boolean loaded() {
        return stations != null && channels != null;
    }

    /** 是否正在下载媒体表（界面用来显示转圈文案）。 */
    public static boolean warming() {
        return warming;
    }

    /**
     * 主线程调用：表还没好就在后台下载 + 解析，完成后回调（已切回主线程）。
     * 界面先照常渲染（列表空着并提示正在下载），不用卡住启动；失败会自动再试两次。
     */
    public static void warm(final Context c, final Runnable then) {
        if (loaded()) {
            if (then != null) then.run();
            return;
        }
        if (warming) return;
        long now = System.currentTimeMillis();
        if (lastFail != 0 && now - lastFail < FAIL_GAP) {
            if (then != null) then.run();
            return;
        }
        warming = true;
        final Context app = c.getApplicationContext();
        Thread t = new Thread(() -> {
            for (int i = 0; i < 3; i++) {
                try {
                    stations(app);
                    channels(app);
                } catch (Throwable ignored) {
                }
                if (loaded()) break;
                try {
                    Thread.sleep(1500L + i * 1500L);
                } catch (InterruptedException e) {
                    break;
                }
            }
            warming = false;
            if (then != null) Ui.ui(then);
        }, "bw-media-load");
        t.setDaemon(true);
        t.start();
    }

    /** 强制重新拉一次媒体表（设置/空列表里的“重新获取”用），返回是否成功。 */
    public static boolean refresh(Context c) {
        boolean ok = false;
        String[] names = {"radio.txt", "tv.txt"};
        String[][] urls = {RADIO_URLS, TV_URLS};
        for (int i = 0; i < names.length; i++) {
            String b = downloadAny(urls[i]);
            if (b != null && b.length() > 64) {
                write(cacheFile(c, names[i]), b);
                ok = true;
            }
        }
        // 内存里的空结果（或旧结果）必须清掉，否则刷新完界面还是老的
        stations = null;
        channels = null;
        lastFail = ok ? 0 : System.currentTimeMillis();
        return ok;
    }

    /** 依次试候选源，取第一个像样的。 */
    private static String downloadAny(String[] urls) {
        for (String u : urls) {
            if (u == null || u.isEmpty()) continue;
            String b = download(u);
            if (b != null && b.length() > 64) return b;
        }
        return null;
    }

    private static String download(String url) {
        java.net.HttpURLConnection conn = null;
        try {
            conn = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(12000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android "
                    + android.os.Build.VERSION.SDK_INT + ") BiliWatch");
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) return null;
            return slurp(conn.getInputStream());
        } catch (Throwable t) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String read(java.io.File f) {
        try {
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            String s = slurp(in);
            in.close();
            return s;
        } catch (Throwable t) {
            return null;
        }
    }

    private static void write(java.io.File f, String body) {
        try {
            java.io.File tmp = new java.io.File(f.getAbsolutePath() + ".tmp");
            java.io.FileOutputStream out = new java.io.FileOutputStream(tmp);
            out.write(body.getBytes("UTF-8"));
            out.close();
            if (!tmp.renameTo(f)) {
                java.io.FileOutputStream o2 = new java.io.FileOutputStream(f);
                o2.write(body.getBytes("UTF-8"));
                o2.close();
                tmp.delete();
            }
        } catch (Throwable ignored) {
        }
    }

    private static String slurp(InputStream in) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(1 << 16);
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        in.close();
        return new String(bos.toByteArray(), "UTF-8");
    }

    private static String asset(Context c, String name) throws Exception {
        InputStream in = c.getAssets().open(name);
        ByteArrayOutputStream bos = new ByteArrayOutputStream(1 << 16);
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        in.close();
        return new String(bos.toByteArray(), "UTF-8");
    }
}
