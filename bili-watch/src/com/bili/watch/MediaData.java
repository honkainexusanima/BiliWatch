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
 * 媒体数据：收音机电台表（国内 + 世界）与电视频道表，随安装包放在 assets/media/*.json，
 * 首次读取后常驻内存，界面切换分区不再重复解析。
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
    private static Map<String, String> countries = new LinkedHashMap<>();
    private static boolean triedStations;
    private static boolean triedChannels;

    private MediaData() {
    }

    public static synchronized List<Station> stations(Context c) {
        if (stations == null && !triedStations) {
            triedStations = true;
            try {
                // 紧凑文本格式（radio.txt 的每一行一个电台），比 JSON 省空间也更省内存：
                // R1 头 + 「@国码\t国名」国家表 + 「名\t地址\t世界\t国码\t标签」
                List<Station> out = new ArrayList<>();
                for (String line : asset(c, "media/radio.txt").split("\n")) {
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
                for (String line : asset(c, "media/tv.txt").split("\n")) {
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
