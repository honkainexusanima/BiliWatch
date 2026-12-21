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
                String s = asset(c, "media/radio.json");
                JSONObject o = new JSONObject(s);
                JSONObject nm = o.optJSONObject("names");
                if (nm != null) {
                    java.util.Iterator<String> it = nm.keys();
                    while (it.hasNext()) {
                        String k = it.next();
                        countries.put(k, nm.optString(k, k));
                    }
                }
                JSONArray arr = o.optJSONArray("list");
                List<Station> out = new ArrayList<>();
                for (int i = 0; arr != null && i < arr.length(); i++) {
                    JSONArray a = arr.optJSONArray(i);
                    if (a == null || a.length() < 2) continue;
                    Station st = new Station();
                    st.name = a.optString(0, "");
                    st.url = a.optString(1, "");
                    st.world = a.optInt(2, 0);
                    st.country = a.optString(3, "");
                    st.tags = a.optString(4, "");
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
                JSONArray arr = new JSONArray(asset(c, "media/tv.json"));
                List<Channel> out = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    JSONArray a = arr.optJSONArray(i);
                    if (a == null || a.length() < 2) continue;
                    Channel ch = new Channel();
                    ch.name = a.optString(0, "");
                    ch.group = a.optInt(1, 0);
                    ch.tags = a.optString(2, "");
                    JSONArray us = a.optJSONArray(3);
                    for (int k = 0; us != null && k < us.length(); k++) {
                        String u = us.optString(k, "");
                        if (!u.isEmpty()) ch.urls.add(u);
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
