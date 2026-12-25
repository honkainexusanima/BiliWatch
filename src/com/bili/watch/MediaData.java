package com.bili.watch;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 媒体数据：收音机电台表与电视频道表改成联网获取（豆包 CDN），首次取回后落到
 * files/media/*.txt 本地缓存，之后秒开；缓存超过 7 天会在后台静默更新一次。
 * 这样安装包不用再带货（省 57KB），频道又不用等发版就能换源。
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

    private static List<Station> stations;
    private static List<Channel> channels;
    /**
     * 媒体表来源：GitHub 原始文件排第一（仓库里的 media/*.txt 一改，所有已装好的客户端下次刷新就生效，
     * 不用重新发版），豆包 CDN 作为备线（GitHub 不可达时用），两个都拿不到才退回安装包里的 assets/media。
     */
    public static final String[] RADIO_URLS = {
            "https://raw.githubusercontent.com/honkainexusanima/BiliWatch/main/bili-watch/media/radio.txt",
            "https://aka.doubaocdn.com/s/XjkTEB809t"};
    public static final String[] TV_URLS = {
            "https://raw.githubusercontent.com/honkainexusanima/BiliWatch/main/bili-watch/media/tv.txt",
            "https://aka.doubaocdn.com/s/uhC3xHMSdb",
            "https://aka.doubaocdn.com/s/U6tgKyxpiw"};
    private static final long TTL = 7L * 24 * 3600 * 1000;

    private static Map<String, String> countries = new LinkedHashMap<>();
    private static boolean triedStations;
    private static boolean triedChannels;
    private static volatile boolean warming;

    private MediaData() {
    }

    public static synchronized List<Station> stations(Context c) {
        if (stations == null && !triedStations) {
            triedStations = true;
            try {
                // 紧凑文本格式（radio.txt 的每一行一个电台），比 JSON 省空间也更省内存：
                // R1 头 + 「@国码\t国名」国家表 + 「名\t地址\t世界\t国码\t标签」
                List<Station> out = new ArrayList<>();
                for (String line : table(c, "radio.txt", RADIO_URLS).split("\n")) {
                    if (line.isEmpty() || "R1".equals(line)) continue;
                    if (line.charAt(0) == '@') {
                        int p = line.indexOf('\t');
                        if (p > 1) countries.put(line.substring(1, p), line.substring(p + 1));
                        continue;
                    }
                    String[] f = line.split("\t", -1);
                    if (f.length < 2) continue;
                    Station st = new Station();
                    st.name = f[0];
                    st.url = f[1];
                    st.world = f.length > 2 ? toInt(f[2]) : 0;
                    st.country = f.length > 3 ? f[3] : "";
                    st.tags = f.length > 4 ? f[4] : "";
                    if (st.world == 0) st.where = st.tags.isEmpty() ? "国内" : lastTag(st.tags);
                    else st.where = countries.containsKey(st.country)
                            ? countries.get(st.country) : st.country;
                    if (st.name.isEmpty() || st.url.isEmpty()) continue;
                    out.add(st);
                }
                stations = out;
            } catch (Throwable t) {
                stations = new ArrayList<>();
            }
        }
        return stations == null ? new ArrayList<Station>() : stations;
    }

    public static synchronized List<Channel> channels(Context c) {
        if (channels == null && !triedChannels) {
            triedChannels = true;
            try {
                // 紧凑文本：T1 头 + 「名\t分组\t标签\t源1 源2 …」（多个源用空格分隔）
                List<Channel> out = new ArrayList<>();
                for (String line : table(c, "tv.txt", TV_URLS).split("\n")) {
                    if (line.isEmpty() || "T1".equals(line)) continue;
                    String[] f = line.split("\t", -1);
                    if (f.length < 2) continue;
                    Channel ch = new Channel();
                    ch.name = f[0];
                    ch.group = toInt(f[1]);
                    ch.tags = f.length > 2 ? f[2] : "";
                    if (f.length > 3 && !f[3].isEmpty()) {
                        for (String u : f[3].split(" ")) {
                            if (!u.isEmpty()) ch.urls.add(u);
                        }
                    }
                    if (!ch.name.isEmpty() && !ch.urls.isEmpty()) out.add(ch);
                }
                channels = out;
            } catch (Throwable t) {
                channels = new ArrayList<>();
            }
        }
        return channels == null ? new ArrayList<Channel>() : channels;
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

    /**
     * 取一张表：优先本地缓存，其次联网下载（豆包 CDN），都没有再退回安装包里的旧副本。
     * 缓存过期只在后台补更新，不挡当前这次读取。
     */
    private static String table(Context c, String name, String[] urls) {
        java.io.File f = cacheFile(c, name);
        String body = null;
        if (f.exists() && f.length() > 512) body = read(f);
        boolean mainThread = android.os.Looper.myLooper() == android.os.Looper.getMainLooper();
        if ((body == null || body.length() < 512) && !mainThread) {
            body = downloadAny(urls);
            if (body != null && body.length() > 512) write(f, body);
        }
        if (body == null || body.length() < 512) {
            try {
                body = asset(c, "media/" + name);
            } catch (Throwable ignored) {
            }
        }
        if (body == null) body = "";
        if (body.length() < 512 && mainThread) warm(c, null);   // 界面别等，后台自己补
        final String stale = body;
        final long age = f.exists() ? System.currentTimeMillis() - f.lastModified() : Long.MAX_VALUE;
        final Context app = c.getApplicationContext();
        if (age > TTL && !stale.isEmpty()) {
            Thread t = new Thread(() -> {
                String fresh = downloadAny(urls);
                if (fresh != null && fresh.length() > 512 && !fresh.equals(stale)) {
                    write(cacheFile(app, name), fresh);
                }
            }, "bw-media-refresh");
            t.setDaemon(true);
            t.start();
        }
        return body;
    }

    /** 两张表是否已在内存里。 */
    public static boolean loaded() {
        return stations != null && channels != null;
    }

    /**
     * 主线程调用：表还没好就在后台下载 + 解析，完成后回调（已切回主线程）。
     * 界面先照常渲染（列表空着并提示正在下载），不用卡住启动。
     */
    public static void warm(final Context c, final Runnable then) {
        if (loaded()) {
            if (then != null) then.run();
            return;
        }
        if (warming) return;
        warming = true;
        final Context app = c.getApplicationContext();
        Thread t = new Thread(() -> {
            try {
                stations(app);
                channels(app);
            } catch (Throwable ignored) {
            }
            warming = false;
            if (then != null) Ui.ui(then);
        }, "bw-media-load");
        t.setDaemon(true);
        t.start();
    }

    /** 强制重新拉一次媒体表（设置里的“刷新媒体表”用），返回是否成功。 */
    public static boolean refresh(Context c) {
        boolean ok = false;
        String[] names = {"radio.txt", "tv.txt"};
        String[][] urls = {RADIO_URLS, TV_URLS};
        for (int i = 0; i < names.length; i++) {
            String b = downloadAny(urls[i]);
            if (b != null && b.length() > 512) {
                write(cacheFile(c, names[i]), b);
                ok = true;
            }
        }
        return ok;
    }

    /** 依次试候选源，取第一个像样的。 */
    private static String downloadAny(String[] urls) {
        for (String u : urls) {
            if (u == null || u.isEmpty()) continue;
            String b = download(u);
            if (b != null && b.length() > 512) return b;
        }
        return null;
    }

    private static String download(String url) {
        java.net.HttpURLConnection conn = null;
        try {
            conn = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(12000);
            conn.setRequestProperty("User-Agent", "BiliWatch/" + android.os.Build.VERSION.SDK_INT);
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
            java.io.FileOutputStream out = new java.io.FileOutputStream(f);
            out.write(body.getBytes("UTF-8"));
            out.close();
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
