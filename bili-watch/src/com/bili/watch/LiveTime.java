package com.bili.watch;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 直播开播时间解析：尽量拿到真实开播时间，拿不到返回 0。
 *
 * 三级来源（按可靠性排序）：
 * 1. 主播的动态「直播预约」卡：additional.reserve.desc1.text 形如 "12-20 19:30 直播"；
 * 2. 直播间已开播：room_info.live_start_time（秒）；
 * 3. 直播间标题 / 简介里的日期时间，形如 "12月20日 19:30"、"2026-12-20 19:30"、"12-20 19:30"。
 *
 * 只做只读请求，失败一律当"没查到"，由调用方回退到当前时间。
 */
public final class LiveTime {

    private LiveTime() {}

    /** 结果：start=开始毫秒(0 未知)，uid=主播，live=是否正在播，source=时间来源说明。 */
    public static final class Info {
        public long start;
        public long uid;
        public boolean live;
        public String source = "";
        public String title = "";
    }

    /** 查一个直播间的开播时间，可能联网，请在工作线程调用。 */
    public static Info resolve(long roomId) {
        Info out = new Info();
        String desc = "";
        String title = "";
        long liveStart = 0;
        try {
            JSONObject d = d(Net.get(
                    "https://api.live.bilibili.com/room/v1/Room/get_info?room_id=" + roomId));
            out.uid = d.optLong("uid", 0);
            out.live = d.optInt("live_status", 0) == 1;
            out.title = d.optString("title", "");
            title = out.title;
            desc = d.optString("description", "");
            liveStart = parseTime(d.optString("live_time", "")) / 1000L;   // 秒
            if (out.live && liveStart > 0) {
                out.start = liveStart * 1000L;
                out.source = "正在直播";
                return out;
            }
        } catch (Throwable ignored) {
        }

        // 1. 动态里的直播预约卡
        long r = fromReserve(out.uid);
        if (r > 0) {
            out.start = r;
            out.source = "预约卡";
            return out;
        }
        // 2. 直播间已开播（get_info 没给 live_time 的情况用 room_info）
        try {
            JSONObject d = d(Net.get(
                    "https://api.live.bilibili.com/xlive/web-room/v1/index/getInfoByRoom?room_id=" + roomId));
            JSONObject ri = d.optJSONObject("room_info");
            if (ri != null) {
                long st = ri.optLong("live_start_time", 0);
                if (ri.optInt("live_status", 0) == 1 && st > 0) {
                    out.live = true;
                    out.start = st * 1000L;
                    out.source = "正在直播";
                    return out;
                }
            }
        } catch (Throwable ignored) {
        }
        // 3. 标题/简介里的时间
        long t = parseTime(title);
        if (t <= 0) t = parseTime(desc);
        if (t > 0) {
            out.start = t;
            out.source = "房间简介";
            return out;
        }
        return out;
    }

    private static JSONObject d(JSONObject r) throws java.io.IOException {
        if (r == null || r.optInt("code", -1) != 0) throw new java.io.IOException("接口返回异常");
        JSONObject o = r.optJSONObject("data");
        if (o == null) throw new java.io.IOException("接口未返回数据");
        return o;
    }

    /** 主播最近的直播预约卡开播时间；没有返回 0。 */
    static long fromReserve(long uid) {
        if (uid <= 0) return 0;
        long now = System.currentTimeMillis();
        long best = 0;
        try {
            JSONObject r = Net.get("https://api.bilibili.com/x/polymer/web-dynamic/v1/feed/space"
                    + "?host_mid=" + uid + "&features=itemOpusStyle&timezone_offset=-540");
            JSONObject d = r.optJSONObject("data");
            JSONArray items = d == null ? null : d.optJSONArray("items");
            for (int i = 0; items != null && i < items.length(); i++) {
                JSONObject it = items.optJSONObject(i);
                JSONObject mods = it == null ? null : it.optJSONObject("modules");
                JSONObject dyn = mods == null ? null : mods.optJSONObject("module_dynamic");
                JSONObject add = dyn == null ? null : dyn.optJSONObject("additional");
                JSONObject rs = add == null ? null : add.optJSONObject("reserve");
                if (rs == null) continue;
                int stype = rs.optInt("stype", 0);
                if (stype != 0 && stype != 2) continue;          // 2=直播预约
                JSONObject d1 = rs.optJSONObject("desc1");
                String txt = d1 == null ? "" : d1.optString("text", "");
                long t = parseTime(txt);
                if (t <= 0) continue;
                if (t < now - 30 * 60 * 1000L) continue;          // 已经开过了
                if (best == 0 || t < best) best = t;              // 取最近的一场
            }
        } catch (Throwable ignored) {
        }
        return best;
    }

    /** 把 "12-20 19:30"、"12月20日 19:30"、"2026-12-20 19:30"、"2026-12-20 19:30:00" 解析成毫秒，失败 0。 */
    public static long parseTime(String s) {
        if (s == null || s.isEmpty()) return 0;
        long now = System.currentTimeMillis();
        Matcher m = Pattern.compile(
                "(20\\d{2})\\s*[-/.年]\\s*(\\d{1,2})\\s*[-/.月]\\s*(\\d{1,2})\\s*日?\\s*(\\d{1,2})[:：](\\d{2})")
                .matcher(s);
        if (m.find()) {
            return build(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)),
                    Integer.parseInt(m.group(3)), Integer.parseInt(m.group(4)),
                    Integer.parseInt(m.group(5)), now);
        }
        m = Pattern.compile("(\\d{1,2})\\s*[-/.月]\\s*(\\d{1,2})\\s*日?\\s*(\\d{1,2})[:：](\\d{2})").matcher(s);
        if (m.find()) {
            Calendar c = Calendar.getInstance();
            int year = c.get(Calendar.YEAR);
            long t = build(year, Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)),
                    Integer.parseInt(m.group(3)), Integer.parseInt(m.group(4)), now);
            if (t > 0 && t < now - 30L * 24 * 3600 * 1000) {      // 明显是去年
                t = build(year + 1, Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)),
                        Integer.parseInt(m.group(3)), Integer.parseInt(m.group(4)), now);
            }
            return t;
        }
        return 0;
    }

    private static long build(int y, int mo, int d, int h, int mi, long now) {
        if (mo < 1 || mo > 12 || d < 1 || d > 31 || h > 23 || mi > 59) return 0;
        Calendar c = Calendar.getInstance();
        c.set(y, mo - 1, d, h, mi, 0);
        c.set(Calendar.MILLISECOND, 0);
        long t = c.getTimeInMillis();
        // 没写年份且已经过去很久的，往后挪一年
        if (t < now - 30L * 24 * 3600 * 1000) {
            c.add(Calendar.YEAR, 1);
            t = c.getTimeInMillis();
        }
        return t;
    }

    /** "12-20 19:30" 这样的短格式，给列表展示用。 */
    public static String label(long ms) {
        if (ms <= 0) return "";
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        return String.format(java.util.Locale.CHINA, "%02d-%02d %02d:%02d",
                c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH),
                c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
    }
}
