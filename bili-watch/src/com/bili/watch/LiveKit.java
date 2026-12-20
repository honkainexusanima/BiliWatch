package com.bili.watch;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 直播相关接口：取流（必须给 MediaPlayer 喂 m3u8）、开播状态、天选时刻抽奖。
 * BiliApi.livePlayUrl 会把裸 FLV 排在最前，MediaPlayer 播不了，所以这里单独实现。
 */
public final class LiveKit {
    private static final String LIVE = "https://api.live.bilibili.com";

    private LiveKit() {}

    private static Map<String, String> head(long roomId) {
        Map<String, String> h = new LinkedHashMap<>();
        h.put("Referer", "https://live.bilibili.com/" + roomId);
        h.put("Origin", "https://live.bilibili.com");
        return h;
    }

    /** 取直播流地址：优先 m3u8（ts / fmp4），优先 avc，最后才退回 durl。 */
    public static String playUrl(long roomId) throws IOException {
        return playUrl(roomId, Prefs.getInt("live_qn", 150));
    }

    /** 指定清晰度取流（qn: 10000 原画 / 400 蓝光 / 250 超清 / 150 高清 / 80 流畅）。 */
    public static String playUrl(long roomId, int qn) throws IOException {
        Net.ensureDevice();
        JSONObject r = Net.get(LIVE + "/xlive/web-room/v2/index/getRoomPlayInfo?room_id=" + roomId
                + "&qn=" + qn + "&protocol=0,1&format=0,1,2&codec=0,1,2&platform=web&ptype=8&dolby=5",
                head(roomId));
        JSONObject d = r.optJSONObject("data");
        JSONObject pr = d == null ? null : d.optJSONObject("playurl_info");
        JSONObject purl = pr == null ? null : pr.optJSONObject("playurl");
        JSONArray streams = purl == null ? null : purl.optJSONArray("stream");
        String best = "";
        int bestScore = -1;
        for (int i = 0; streams != null && i < streams.length(); i++) {
            JSONObject s = streams.optJSONObject(i);
            JSONArray fmts = s == null ? null : s.optJSONArray("format");
            for (int j = 0; fmts != null && j < fmts.length(); j++) {
                JSONObject f = fmts.optJSONObject(j);
                JSONArray codecs = f == null ? null : f.optJSONArray("codec");
                for (int k = 0; codecs != null && k < codecs.length(); k++) {
                    JSONObject c = codecs.optJSONObject(k);
                    if (c == null) continue;
                    JSONArray infos = c.optJSONArray("url_info");
                    JSONObject info = infos == null ? null : infos.optJSONObject(0);
                    if (info == null) continue;
                    String host = info.optString("host", "");
                    String base = c.optString("base_url", "");
                    if (host.isEmpty() || base.isEmpty()) continue;
                    String full = host + base + info.optString("extra", "");
                    int score = 0;
                    if (full.contains(".m3u8")) score += 30;
                    String codec = c.optString("codec_name", "");
                    if ("avc".equals(codec)) score += 10;
                    if ("hevc".equals(codec) || "av1".equals(codec)) score -= 5;
                    if (score > bestScore) {
                        bestScore = score;
                        best = full;
                    }
                }
            }
        }
        if (!best.isEmpty()) return best;

        JSONObject r2 = Net.get(LIVE + "/xlive/web-room/v1/playUrl/playUrl?cid=" + roomId
                + "&platform=h5&qn=0&ptype=8", head(roomId));
        JSONObject d2 = r2.optJSONObject("data");
        JSONObject durl = d2 == null ? null : d2.optJSONObject("durl");
        JSONArray arr = durl == null ? null : durl.optJSONArray("durl");
        JSONObject first = arr == null ? null : arr.optJSONObject(0);
        if (first != null && !first.optString("url", "").isEmpty()) return first.optString("url", "");
        throw new IOException("未开播或无可用线路");
    }

    /** 开播状态：live=true 表示正在直播。 */
    public static Models.Item roomInfo(long roomId) throws IOException {
        JSONObject r = Net.get(LIVE + "/room/v1/Room/get_info?room_id=" + roomId, head(roomId));
        if (r.optInt("code", -1) != 0) throw new IOException(Net.codeMessage(r.optInt("code", -1)));
        JSONObject d = r.optJSONObject("data");
        Models.Item it = new Models.Item();
        it.id = roomId;
        if (d == null) return it;
        it.key = String.valueOf(d.optLong("uid", 0));
        it.title = plain(d.optString("title", ""));
        it.sub = plain(d.optString("area_name", ""));
        it.count = d.optInt("online", 0);
        it.live = d.optInt("live_status", 0) == 1;
        return it;
    }

    /** 当前可参与的天选时刻；没有则返回 null。 */
    public static Models.Lottery lottery(long roomId) throws IOException {
        JSONObject r = Net.get(LIVE + "/xlive/lottery-interface/v1/Anchor/Check?roomid=" + roomId, head(roomId));
        int code = r.optInt("code", -1);
        if (code != 0) throw new IOException(r.optString("message", Net.codeMessage(code)));
        JSONObject d = r.optJSONObject("data");
        if (d == null || d.optLong("id", 0) <= 0) return null;
        Models.Lottery lot = new Models.Lottery();
        lot.roomId = roomId;
        lot.id = d.optLong("id", 0);
        lot.award = plain(d.optString("award_name", ""));
        lot.num = d.optInt("award_num", 0);
        lot.danmu = plain(d.optString("danmu", ""));
        lot.require = plain(d.optString("require_text", ""));
        lot.status = d.optInt("status", 0);
        lot.giftId = d.optLong("gift_id", 0);
        lot.giftNum = d.optInt("gift_num", 0);
        lot.giftName = plain(d.optString("gift_name", ""));
        lot.giftPrice = d.optInt("gift_price", 0);
        return lot;
    }

    /** 参与天选时刻。 */
    public static void join(Models.Lottery lot) throws IOException {
        if (lot == null) throw new IOException("抽奖信息已失效");
        String csrf = Prefs.get("bili_jct");
        String body = "id=" + lot.id
                + "&gift_id=" + lot.giftId
                + "&gift_num=" + lot.giftNum
                + "&csrf=" + Net.enc(csrf)
                + "&csrf_token=" + Net.enc(csrf)
                + "&visit_id=" + visitId()
                + "&platform=pc";
        JSONObject r = Net.postForm(LIVE + "/xlive/lottery-interface/v1/Anchor/Join", body, head(lot.roomId));
        int code = r.optInt("code", -1);
        if (code != 0) throw new IOException(r.optString("message", Net.codeMessage(code)));
    }

    private static String visitId() {
        String abc = "0123456789abcdefghijklmnopqrstuvwxyz";
        java.util.Random rnd = new java.util.Random(System.nanoTime() ^ System.currentTimeMillis());
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 12; i++) sb.append(abc.charAt(rnd.nextInt(abc.length())));
        return sb.toString();
    }

    private static String plain(String s) {
        if (s == null) return "";
        return s.replaceAll("<[^>]+>", "").replace("&quot;", "\"").replace("&amp;", "&").trim();
    }
}
