package com.bili.watch;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.UUID;
import java.util.Map;
import java.util.List;
import java.util.TreeMap;

/**
 * B 站接口封装。
 * 参考：jiabenguiyin/BiliTerminal-Revival（web 端 Cookie + WBI）与
 * cyq114514/Re-BiliTerminal（同上，补 TV 扫码、动态流、分P、历史等）。
 */
public final class BiliApi {
    /** 电视端 appkey/appsec，仅用于扫码取票（与云视听小电视同一套）。 */
    private static final String TV_KEY = "4409e2ce8ffd12b8";
    private static final String TV_SEC = "59b43e04ad6965f34319062b478f83dd";

    private static final String RCMD = Net.API + "/x/web-interface/wbi/index/top/feed/rcmd";
    private static final String RANK = Net.API + "/x/web-interface/ranking/v2";
    private static final String POPULAR = Net.API + "/x/web-interface/popular";
    private static final String SEARCH = Net.API + "/x/web-interface/search/type";
    private static final String VIEW = Net.API + "/x/web-interface/view";
    private static final String PLAYURL = Net.API + "/x/player/wbi/playurl";
    private static final String REPLY = Net.API + "/x/v2/reply/main";
    private static final String DYNAMIC = Net.API + "/x/polymer/web-dynamic/v1/feed/all";
    private static final String HISTORY = Net.API + "/x/web-interface/history/cursor";

    private BiliApi() {}

    /* ---------------- 工具 ---------------- */

    private static JSONObject data(JSONObject r) throws IOException {
        int code = r.optInt("code", -1);
        if (code != 0) throw new IOException(Net.codeMessage(code));
        JSONObject d = r.optJSONObject("data");
        if (d == null) throw new IOException("接口未返回数据");
        return d;
    }

    private static String url(String s) {
        if (s == null) return "";
        if (s.startsWith("//")) return "https:" + s;
        if (s.startsWith("http://")) return "https://" + s.substring(7);
        return s;
    }

    private static String plain(String s) {
        if (s == null) return "";
        return s.replaceAll("<[^>]+>", "").replace("&quot;", "\"").replace("&amp;", "&").trim();
    }

    private static int durOf(JSONObject o) {
        JSONObject d = o.optJSONObject("duration");
        if (d != null) return d.optInt("duration", 0);
        Object raw = o.opt("duration");
        if (raw instanceof Number) return ((Number) raw).intValue();
        if (raw instanceof String) {
            String s = (String) raw;
            try {
                if (s.contains(":")) {
                    String[] p = s.split(":");
                    int total = 0;
                    for (String x : p) total = total * 60 + Integer.parseInt(x.trim());
                    return total;
                }
                return Integer.parseInt(s);
            } catch (Throwable ignored) {
            }
        }
        return 0;
    }

    private static Models.Video parseVideo(JSONObject o) {
        Models.Video v = new Models.Video();
        v.bvid = o.optString("bvid", "");
        v.aid = o.optLong("aid", o.optLong("id", 0));
        v.cid = o.optLong("cid", 0);
        v.title = plain(o.optString("title", ""));
        v.cover = url(o.optString("pic", ""));
        JSONObject owner = o.optJSONObject("owner");
        if (owner != null) {
            v.owner = plain(owner.optString("name", ""));
            v.ownerFace = url(owner.optString("face", ""));
            v.mid = owner.optLong("mid", 0);
        }
        if (v.owner.isEmpty()) v.owner = plain(o.optString("author", ""));
        v.duration = durOf(o);
        JSONObject stat = o.optJSONObject("stat");
        if (stat != null) {
            v.view = stat.optLong("view", 0);
            v.danmaku = stat.optLong("danmaku", 0);
            v.like = stat.optLong("like", 0);
        }
        if (v.view == 0) v.view = o.optLong("play", 0);
        if (v.danmaku == 0) v.danmaku = o.optLong("danmaku", 0);
        v.pubdate = o.optLong("pubdate", 0);
        v.desc = plain(o.optString("desc", o.optString("description", "")));
        v.videos = o.optInt("videos", 1);
        JSONObject reason = o.optJSONObject("rcmd_reason");
        if (reason != null) v.tag = plain(reason.optString("content", ""));
        if (v.tag.isEmpty()) v.tag = o.optString("tname", "");
        if (v.bvid.isEmpty() && v.aid > 0) v.bvid = "av" + v.aid;
        return v;
    }

    /* ---------------- 账号 ---------------- */

    public static Models.User nav() throws IOException {
        JSONObject r = Net.get(Net.API + "/x/web-interface/nav");
        Models.User u = new Models.User();
        JSONObject d = r.optJSONObject("data");
        if (d == null) {
            if (r.optInt("code", 0) == -101) return u;
            throw new IOException(Net.codeMessage(r.optInt("code", -1)));
        }
        u.login = d.optBoolean("isLogin", false);
        u.mid = d.optLong("mid", 0);
        u.name = d.optString("uname", "");
        u.face = url(d.optString("face", ""));
        u.coin = d.optLong("money", 0);
        u.vip = d.optJSONObject("vipStatus") != null && d.optJSONObject("vipStatus").optInt("status", 0) == 1;
        JSONObject lv = d.optJSONObject("level_info");
        if (lv != null) {
            u.level = lv.optInt("current_level", 0);
            u.exp = lv.optLong("current_exp", 0);
        }
        return u;
    }

    /** 创作中心数据：[投稿数, 粉丝, 关注, 播放量, 获赞]。单项失败填 -1。 */
    public static long[] upStat(long mid) throws IOException {
        long[] out = {-1, -1, -1, -1, -1};
        try {
            JSONObject d = data(Net.get(Net.API + "/x/space/navnum?mid=" + mid));
            out[0] = d.optLong("video", 0);
        } catch (Throwable ignored) {
        }
        try {
            long[] rel = relationStat(mid);
            out[1] = rel[1];
            out[2] = rel[0];
        } catch (Throwable ignored) {
        }
        try {
            JSONObject d = data(Net.get(Net.API + "/x/space/upstat?mid=" + mid));
            JSONObject ar = d.optJSONObject("archive");
            if (ar != null) out[3] = ar.optLong("view", 0);
            out[4] = d.optLong("likes", -1);
        } catch (Throwable ignored) {
        }
        return out;
    }

    public static long[] relationStat(long mid) throws IOException {
        JSONObject d = data(Net.get(Net.API + "/x/relation/stat?vmid=" + mid));
        return new long[]{d.optLong("following", 0), d.optLong("follower", 0)};
    }

    /* ---------------- 首页流 ---------------- */

    public static List<Models.Video> recommend(int freshIdx) throws IOException {
        Net.ensureDevice();
        StringBuilder u = new StringBuilder(RCMD)
                .append("?web_location=1430650&y_num=1&fresh_type=4&feed_version=V8")
                .append("&fresh_idx=").append(freshIdx)
                .append("&fresh_idx_1h=").append(freshIdx)
                .append("&fetch_row=").append(freshIdx)
                .append("&brush=").append(freshIdx - 1)
                .append("&homepage_ver=1&ps=20&last_y_num=5&screen=0&seo_info=&uniq_id=");
        JSONObject d = data(Net.get(Net.sign(u.toString())));
        List<Models.Video> out = new ArrayList<>();
        JSONArray items = d.optJSONArray("item");
        if (items != null) {
            for (int i = 0; i < items.length(); i++) {
                JSONObject o = items.optJSONObject(i);
                if (o == null) continue;
                if (!"av".equals(o.optString("goto", "av"))) continue;
                Models.Video v = parseVideo(o);
                if (v.bvid.isEmpty()) continue;
                out.add(v);
            }
        }
        return out;
    }

    public static List<Models.Video> ranking() throws IOException {
        return ranking(0);
    }

    /** 分区排行：rid 0=全站，1=动画 3=音乐 4=游戏 188=科技 160=生活 181=影视 36=知识 119=鬼畜。 */
    public static List<Models.Video> ranking(int rid) throws IOException {
        Net.ensureDevice();
        JSONObject d = data(Net.get(RANK + "?rid=" + rid + "&type=all"));
        List<Models.Video> out = new ArrayList<>();
        JSONArray list = d.optJSONArray("list");
        if (list != null) {
            for (int i = 0; i < list.length(); i++) {
                JSONObject o = list.optJSONObject(i);
                if (o != null) out.add(parseVideo(o));
            }
        }
        return out;
    }

    public static List<Models.Video> popular(int pn) throws IOException {
        Net.ensureDevice();
        JSONObject d = data(Net.get(POPULAR + "?ps=20&pn=" + pn));
        List<Models.Video> out = new ArrayList<>();
        JSONArray list = d.optJSONArray("list");
        if (list != null) {
            for (int i = 0; i < list.length(); i++) {
                JSONObject o = list.optJSONObject(i);
                if (o != null) out.add(parseVideo(o));
            }
        }
        return out;
    }

    public static List<Models.Video> dynamics() throws IOException {
        Net.ensureDevice();
        String u = DYNAMIC + "?type=video&page=1&timezone_offset=-480&features=itemOpusStyle";
        JSONObject d = data(Net.get(Net.sign(u)));
        List<Models.Video> out = new ArrayList<>();
        JSONArray items = d.optJSONArray("items");
        if (items == null) return out;
        for (int i = 0; i < items.length(); i++) {
            JSONObject it = items.optJSONObject(i);
            if (it == null) continue;
            JSONObject modules = it.optJSONObject("modules");
            if (modules == null) continue;
            JSONObject dynamic = modules.optJSONObject("module_dynamic");
            if (dynamic == null) continue;
            JSONObject major = dynamic.optJSONObject("major");
            if (major == null) continue;
            JSONObject archive = major.optJSONObject("archive");
            if (archive == null) continue;
            Models.Video v = parseVideo(archive);
            JSONObject author = modules.optJSONObject("module_author");
            if (author != null) {
                if (v.owner.isEmpty()) v.owner = plain(author.optString("name", ""));
                v.ownerFace = url(author.optString("face", ""));
                v.mid = author.optLong("mid", 0);
                v.pubdate = author.optLong("pub_ts", 0);
                v.tag = author.optString("pub_time", "");
            }
            JSONObject desc = dynamic.optJSONObject("desc");
            if (desc != null) v.desc = plain(desc.optString("text", ""));
            if (!v.bvid.isEmpty()) out.add(v);
        }
        return out;
    }

    public static List<Models.Video> history() throws IOException {
        Net.ensureDevice();
        JSONObject d = data(Net.get(HISTORY + "?ps=20&type=archive"));
        List<Models.Video> out = new ArrayList<>();
        JSONArray list = d.optJSONArray("list");
        if (list == null) return out;
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Video v = new Models.Video();
            v.title = plain(o.optString("title", ""));
            v.cover = url(o.optString("cover", o.optString("covers", "")));
            v.owner = plain(o.optString("author_name", ""));
            v.ownerFace = url(o.optString("author_face", ""));
            v.duration = durOf(o);
            v.playProgress = o.optLong("progress", 0);
            v.pubdate = o.optLong("view_at", 0);
            JSONObject h = o.optJSONObject("history");
            if (h != null) {
                v.bvid = h.optString("bvid", "");
                v.aid = h.optLong("oid", 0);
                v.cid = h.optLong("cid", 0);
            }
            if (v.cover.isEmpty()) v.cover = url(o.optString("cover", ""));
            if (!v.bvid.isEmpty()) out.add(v);
        }
        return out;
    }

    /* ---------------- 搜索 ---------------- */

    public static List<Models.Video> search(String keyword, int page) throws IOException {
        Net.ensureDevice();
        String u = SEARCH + "?search_type=video&keyword=" + Net.enc(keyword)
                + "&page=" + page + "&page_size=20&order=totalrank";
        JSONObject r = Net.get(u);
        JSONObject d = r.optJSONObject("data");
        if (d == null) {
            if (r.optInt("code", 0) != 0) throw new IOException(Net.codeMessage(r.optInt("code", -1)));
            throw new IOException("没有结果");
        }
        if (d.has("v_voucher") && !d.has("result")) {
            throw new IOException("搜索被风控拦截，登录后可正常搜索");
        }
        JSONArray arr = d.optJSONArray("result");
        List<Models.Video> out = new ArrayList<>();
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            if (!"video".equals(o.optString("type", "video"))) continue;
            Models.Video v = parseVideo(o);
            if (v.bvid.isEmpty()) continue;
            out.add(v);
        }
        return out;
    }

    public static List<String> hotWords() throws IOException {
        List<String> out = new ArrayList<>();
        JSONObject r = Net.get(Net.API + "/x/web-interface/search/square?limit=12");
        JSONObject d = r.optJSONObject("data");
        JSONObject trending = d == null ? null : d.optJSONObject("trending");
        JSONArray list = trending == null ? null : trending.optJSONArray("list");
        if (list == null) return out;
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o != null) {
                String kw = o.optString("keyword", o.optString("show_name", ""));
                if (!kw.isEmpty()) out.add(kw);
            }
        }
        return out;
    }

    /* ---------------- 详情 / 播放 ---------------- */

    /** 分P列表（cid 兜底）。 */
    public static java.util.List<Models.Page> pages(String bvid) throws IOException {
        JSONObject r = Net.get(Net.API + "/x/player/pagelist?bvid=" + Net.enc(bvid));
        java.util.List<Models.Page> out = new ArrayList<>();
        JSONArray list = r.optJSONArray("data");
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Page p = new Models.Page();
            p.cid = o.optLong("cid", 0);
            p.page = o.optInt("page", i + 1);
            p.part = plain(o.optString("part", ""));
            out.add(p);
        }
        return out;
    }

    public static Models.Detail detail(String bvid) throws IOException {
        JSONObject d = data(Net.get(VIEW + "?bvid=" + Net.enc(bvid)));
        Models.Detail det = new Models.Detail();
        det.base = parseVideo(d);
        det.base.bvid = bvid;
        JSONObject stat = d.optJSONObject("stat");
        if (stat != null) {
            det.coin = stat.optLong("coin", 0);
            det.fav = stat.optLong("favorite", 0);
            det.share = stat.optLong("share", 0);
            det.reply = stat.optLong("reply", 0);
            det.base.like = stat.optLong("like", 0);
            det.base.view = stat.optLong("view", 0);
            det.base.danmaku = stat.optLong("danmaku", 0);
        }
        det.tname = d.optString("tname", "");
        JSONArray pages = d.optJSONArray("pages");
        if (pages != null) {
            for (int i = 0; i < pages.length(); i++) {
                JSONObject o = pages.optJSONObject(i);
                if (o == null) continue;
                Models.Page p = new Models.Page();
                p.cid = o.optLong("cid", 0);
                p.page = o.optInt("page", i + 1);
                p.part = o.optString("part", "");
                p.duration = o.optInt("duration", 0);
                det.pages.add(p);
            }
        }
        return det;
    }

    /**
     * 取流：优先 durl 单段 mp4（手表 MediaPlayer 可直接播），失败再退回 html5。
     * fnval=1 时接口仍会给 durl，同时带上更高清晰度。
     */
    public static Models.PlayInfo play(long aid, long cid, int qn) throws IOException {
        java.util.List<Integer> tries = new java.util.ArrayList<>();
        tries.add(qn);
        for (int q : new int[]{116, 80, 64, 48, 32, 16}) {
            if (q < qn && !tries.contains(q)) tries.add(q);
        }
        if (tries.size() > 4) tries = tries.subList(0, 4);
        java.util.List<Integer> qual = null;
        Models.PlayInfo info = null;
        for (int t : tries) {
            String q = "?avid=" + aid + "&cid=" + cid + "&qn=" + t
                    + "&fnval=1&fnver=0&fourk=1&platform=pc&high_quality=1&gaia_source=pre-load&voice_balance=1";
            Models.PlayInfo one = parsePlay(Net.get(Net.sign(PLAYURL + q)));
            if (qual == null && !one.qual.isEmpty()) qual = new java.util.ArrayList<>(one.qual);
            if (!one.url.isEmpty()) {
                info = one;
                break;
            }
        }
        if (info == null) {
            // html5 只保留低档，避免一路试到高码率白等
            int[] lows = {qn <= 64 ? qn : 64, 32, 16};
            for (int t : lows) {
                String qh = "?avid=" + aid + "&cid=" + cid + "&qn=" + t
                        + "&fnval=0&fnver=0&platform=html5&high_quality=1";
                Models.PlayInfo low = parsePlay(Net.get(Net.sign(PLAYURL + qh)));
                if (qual == null && !low.qual.isEmpty()) qual = new java.util.ArrayList<>(low.qual);
                if (!low.url.isEmpty()) {
                    info = low;
                    break;
                }
            }
        }
        if (info == null || info.url.isEmpty()) {
            throw new IOException("这个视频只给 DASH 分离流，手表播不了");
        }
        if (qual != null && !qual.isEmpty()) info.qual = qual;
        return info;
    }

    private static Models.PlayInfo parsePlay(JSONObject r) {
        Models.PlayInfo info = new Models.PlayInfo();
        JSONObject d = r.optJSONObject("data");
        if (d == null) return info;
        info.quality = d.optInt("quality", 0);
        JSONArray aq = d.optJSONArray("accept_quality");
        for (int i = 0; aq != null && i < aq.length(); i++) {
            int v = aq.optInt(i, 0);
            if (v > 0) info.qual.add(v);
        }
        JSONArray durl = d.optJSONArray("durl");
        if (durl != null && durl.length() > 0) {
            JSONObject seg = durl.optJSONObject(0);
            if (seg != null) {
                info.url = url(seg.optString("url", ""));
                info.size = seg.optLong("size", 0);
                JSONArray backups = seg.optJSONArray("backup_url");
                if (backups != null) {
                    for (int i = 0; i < backups.length(); i++) {
                        String b = url(backups.optString(i, ""));
                        if (!b.isEmpty()) info.backups.add(b);
                    }
                }
            }
            if (durl.length() > 1) info.backups.add(url(durl.optJSONObject(1).optString("url", "")));
        }
        if (info.url.isEmpty()) info.dash = d.optJSONObject("dash") != null;
        return info;
    }

    private static Models.Comment parseComment(JSONObject o, long oid) {
        Models.Comment c = new Models.Comment();
        JSONObject m = o.optJSONObject("member");
        if (m != null) {
            c.name = plain(m.optString("uname", ""));
            c.face = url(m.optString("avatar", ""));
        }
        JSONObject content = o.optJSONObject("content");
        if (content != null) {
            c.message = content.optString("message", "");
            JSONArray pics = content.optJSONArray("pictures");
            for (int i = 0; pics != null && i < pics.length(); i++) {
                JSONObject p = pics.optJSONObject(i);
                if (p != null) c.pics.add(url(p.optString("img_src", "")));
            }
        }
        c.like = o.optLong("like", 0);
        c.ctime = o.optLong("ctime", 0);
        c.replies = o.optInt("rcount", 0);
        c.rpid = o.optLong("rpid", 0);
        c.oid = oid;
        return c;
    }

    public static Models.CommentPage comments(long aid, int next) throws IOException {
        String u = REPLY + "?type=1&oid=" + aid + "&mode=3&next=" + next + "&ps=20";
        JSONObject d = data(Net.get(u));
        Models.CommentPage page = new Models.CommentPage();
        JSONArray arr = d.optJSONArray("replies");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                page.list.add(parseComment(o, aid));
            }
        }
        JSONObject cursor = d.optJSONObject("cursor");
        if (cursor != null) {
            page.next = cursor.optInt("next", 0);
            page.end = cursor.optBoolean("is_end", true);
        }
        return page;
    }

    /* ---------------- 互动 ---------------- */

    public static void like(long aid, boolean on) throws IOException {
        String csrf = Prefs.get("bili_jct");
        String u = Net.API + "/x/web-interface/archive/like?aid=" + aid
                + "&like=" + (on ? 1 : 0) + "&csrf=" + csrf;
        JSONObject r = Net.postQuery(u);
        int code = r.optInt("code", -1);
        if (code != 0) throw new IOException(Net.codeMessage(code));
    }

    public static void coin(long aid) throws IOException {
        String csrf = Prefs.get("bili_jct");
        String u = Net.API + "/x/web-interface/coin/add?aid=" + aid
                + "&multiply=1&select_like=0&csrf=" + csrf;
        JSONObject r = Net.postQuery(u);
        int code = r.optInt("code", -1);
        if (code != 0) throw new IOException(Net.codeMessage(code));
    }

    /** 收藏：先进默认收藏夹，失败直接抛给界面。 */
    public static void fav(long aid, long mid) throws IOException {
        String csrf = Prefs.get("bili_jct");
        JSONObject folders = Net.get(Net.API + "/x/v3/fav/folder/created/list-all?up_mid=" + mid);
        JSONArray list = folders.optJSONObject("data") == null ? null
                : folders.optJSONObject("data").optJSONArray("list");
        if (list == null || list.length() == 0) throw new IOException("没有可用收藏夹");
        long fid = list.optJSONObject(0).optLong("id", 0);
        String u = Net.API + "/x/v3/fav/resource/deal?rid=" + aid + "&type=2&add_media_ids=" + fid
                + "&del_media_ids=&csrf=" + csrf;
        JSONObject r = Net.postQuery(u);
        int code = r.optInt("code", -1);
        if (code != 0) throw new IOException(Net.codeMessage(code));
    }

    private static void check(JSONObject r) throws IOException {
        int code = r.optInt("code", -1);
        if (code != 0) throw new IOException(Net.codeMessage(code));
    }


    /* ---------------- 2.7 补充 ---------------- */

    /** 粉丝列表。 */
    public static List<Models.Item> fans(long mid, int pn) throws IOException {
        JSONObject r = Net.get(Net.API + "/x/relation/fans?vmid=" + mid + "&pn=" + pn + "&ps=20&order=desc");
        List<Models.Item> out = new ArrayList<>();
        JSONObject d = r.optJSONObject("data");
        JSONArray list = d == null ? null : d.optJSONArray("list");
        if (list == null) return out;
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.id = o.optLong("mid", 0);
            it.title = plain(o.optString("uname", ""));
            it.sub = plain(o.optString("sign", ""));
            it.cover = url(o.optString("face", ""));
            it.key = "up";
            out.add(it);
        }
        return out;
    }

    private static JSONObject pgcData(JSONObject r) throws IOException {
        JSONObject d = r.optJSONObject("result");
        if (d == null) d = r.optJSONObject("data");
        if (d == null) {
            int code = r.optInt("code", -1);
            throw new IOException(code == 0 ? "接口未返回数据" : Net.codeMessage(code));
        }
        return d;
    }

    /** 番剧详情：返回剧集（作为 Item，key 存 bvid|cid|ep_id）。 */
    public static Models.Item bangumiDetail(long seasonId) throws IOException {
        JSONObject r = Net.get(Net.API + "/pgc/view/web/season?season_id=" + seasonId);
        JSONObject d = pgcData(r);
        Models.Item show = new Models.Item();
        show.id = seasonId;
        show.title = plain(d.optString("title", ""));
        show.sub = plain(d.optString("evaluate", ""));
        show.cover = url(d.optString("cover", ""));
        JSONObject stat = d.optJSONObject("stat");
        if (stat != null) show.count = stat.optInt("favorites", 0);
        show.key = String.valueOf(stat == null ? 0 : stat.optInt("views", 0));
        JSONObject newEp = d.optJSONObject("new_ep");
        if (newEp != null) show.sub = plain(newEp.optString("index_show", "")) + " · " + show.sub;
        return show;
    }

    /** 番剧剧集列表。 */
    public static List<Models.Item> bangumiEpisodes(long seasonId) throws IOException {
        JSONObject r = Net.get(Net.API + "/pgc/view/web/season?season_id=" + seasonId);
        JSONObject d = pgcData(r);
        List<Models.Item> out = new ArrayList<>();
        JSONArray eps = d.optJSONArray("episodes");
        if (eps == null) return out;
        for (int i = 0; i < eps.length(); i++) {
            JSONObject o = eps.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.id = o.optLong("id", 0);
            it.title = plain(o.optString("share_copy", o.optString("title", "第" + (i + 1) + "话")));
            it.key = o.optString("bvid", "") + "|" + o.optLong("cid", 0) + "|" + it.id;
            it.sub = plain(o.optString("long_title", ""));
            it.cover = url(o.optString("cover", ""));
            out.add(it);
        }
        return out;
    }

    /** 追番 / 取消追番。 */
    public static void followBangumi(long seasonId, boolean on) throws IOException {
        String csrf = Prefs.get("bili_jct");
        String path = on ? "/pgc/web/follow/add" : "/pgc/web/follow/del";
        JSONObject r = Net.postQuery(Net.API + path + "?season_id=" + seasonId + "&csrf=" + csrf);
        check(r);
    }

    /** 动态详情。 */
    public static Models.Dynamic dynamicDetail(long dynId) throws IOException {
        JSONObject r = Net.get(Net.API + "/x/polymer/web-dynamic/v1/detail?id=" + dynId
                + "&features=itemOpusStyle");
        JSONObject d = data(r);
        JSONObject item = d.optJSONObject("item");
        if (item == null) throw new IOException("动态不存在");
        return parseDynamic(item);
    }

    /** 动态评论区（type=11 为动态）。 */
    public static Models.CommentPage dynamicComments(long dynId, int next) throws IOException {
        JSONObject d = data(Net.get(REPLY.replace("/reply/main", "/reply/main")
                + "?type=11&oid=" + dynId + "&mode=3&next=" + next + "&ps=20"));
        Models.CommentPage page = new Models.CommentPage();
        JSONArray arr = d.optJSONArray("replies");
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null) page.list.add(parseComment(o, dynId));
        }
        JSONObject cursor = d.optJSONObject("cursor");
        if (cursor != null) {
            page.next = cursor.optInt("next", 0);
            page.end = cursor.optBoolean("is_end", true);
        }
        return page;
    }

    /** 动态点赞。 */
    public static void likeDynamic(long dynId, boolean on) throws IOException {
        String csrf = Prefs.get("bili_jct");
        JSONObject r = Net.postQuery(Net.API + "/x/dynamic/feed/dyn/thumb?dyn_id=" + dynId
                + "&up=0&csrf=" + csrf);
        check(r);
    }

    /** 楼中楼：某条根评论下的回复。 */
    public static List<Models.Comment> replyReplies(long oid, long root, int pn) throws IOException {
        JSONObject r = Net.get(Net.API + "/x/v2/reply/reply?oid=" + oid + "&root=" + root
                + "&pn=" + pn + "&ps=20&type=1");
        JSONObject d = r.optJSONObject("data");
        List<Models.Comment> out = new ArrayList<>();
        JSONArray reps = d == null ? null : d.optJSONArray("replies");
        if (reps == null) return out;
        for (int i = 0; i < reps.length(); i++) {
            JSONObject o = reps.optJSONObject(i);
            if (o == null) continue;
            out.add(parseComment(o, oid));
        }
        return out;
    }

    /** 新建收藏夹。 */
    public static long addFavFolder(String title) throws IOException {
        String csrf = Prefs.get("bili_jct");
        JSONObject r = Net.postQuery(Net.API + "/x/v3/fav/folder/add?title=" + Net.enc(title)
                + "&privacy=0&csrf=" + csrf);
        JSONObject d = data(r);
        return d.optLong("id", 0);
    }

    /** 收藏到指定收藏夹。 */
    public static void favTo(long aid, long fid) throws IOException {
        String csrf = Prefs.get("bili_jct");
        JSONObject r = Net.postQuery(Net.API + "/x/v3/fav/resource/deal?rid=" + aid + "&type=2"
                + "&add_media_ids=" + fid + "&del_media_ids=&csrf=" + csrf);
        check(r);
    }

    /* ---------------- 扫码登录（TV 端票据） ---------------- */

    private static String tvSign(TreeMap<String, String> params) {
        TreeMap<String, String> sorted = new TreeMap<>(params);
        sorted.put("appkey", TV_KEY);
        sorted.put("ts", String.valueOf(System.currentTimeMillis() / 1000));
        StringBuilder sb = new StringBuilder();
        for (java.util.Map.Entry<String, String> e : sorted.entrySet()) {
            if (sb.length() > 0) sb.append('&');
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        String sign = Net.md5(sb + TV_SEC);
        sb.append("&sign=").append(sign);
        return sb.toString();
    }

    /** 返回 [auth_code, 二维码内容]。 */
    public static String[] tvAuthCode() throws IOException {
        TreeMap<String, String> p = new TreeMap<>();
        p.put("local_id", "0");
        JSONObject r = Net.postForm(Net.PASSPORT + "/x/passport-tv-login/qrcode/auth_code", tvSign(p));
        JSONObject d = data(r);
        String code = d.optString("auth_code", "");
        String url = d.optString("url", "");
        if (code.isEmpty() || url.isEmpty()) throw new IOException("二维码数据为空");
        return new String[]{code, url};
    }

    /** 轮询：返回 0 表示登录成功并已写入 Cookie；其余为未完成 / 失效码。 */
    public static int tvPoll(String authCode) throws IOException {
        TreeMap<String, String> p = new TreeMap<>();
        p.put("auth_code", authCode);
        p.put("local_id", "0");
        JSONObject r = Net.postForm(Net.PASSPORT + "/x/passport-tv-login/qrcode/poll", tvSign(p));
        int code = r.optInt("code", -1);
        if (code != 0) return code;
        JSONObject d = r.optJSONObject("data");
        if (d == null) return -1;
        Net.saveLogin(d.optJSONObject("cookie_info"), d.optString("access_token", ""));
        return 0;
    }

    public static String tvCodeText(int code) {
        switch (code) {
            case 86101: return "等待使用手机客户端扫码";
            case 86090: return "已扫码，请在手机上确认";
            case 86038: return "二维码已失效，请刷新";
            case 86039: return "二维码尚未验证";
            case -101: return "账号未登录";
            default: return "登录状态异常（" + code + "）";
        }
    }

    /* ================= 以下为 2.0 扩充：直播 / 收藏 / 追番 / 关注 / 消息 / 私信 ================= */

    /** 入站必刷。 */
    public static List<Models.Video> precious(int pn) throws IOException {
        Net.ensureDevice();
        JSONObject d = data(Net.get(Net.API + "/x/web-interface/popular/precious?page_size=20&page=" + pn));
        List<Models.Video> out = new ArrayList<>();
        JSONArray list = d.optJSONArray("list");
        if (list != null) for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o != null) out.add(parseVideo(o));
        }
        return out;
    }

    /** 推荐直播（按人气）。 */
    public static List<Models.Item> liveList(int page) throws IOException {
        Net.ensureDevice();
        Map<String, String> h = new java.util.LinkedHashMap<>();
        h.put("Referer", "https://live.bilibili.com/");
        h.put("Origin", "https://live.bilibili.com");
        String u = "https://api.live.bilibili.com/xlive/web-interface/v1/second/getUserRecommend"
                + "?platform=web&page=" + page + "&page_size=24";
        JSONObject r = Net.get(Net.sign(u), h);
        JSONObject d = r.optJSONObject("data");
        List<Models.Item> out = new ArrayList<>();
        if (d == null) {
            if (r.optInt("code", 0) != 0) throw new IOException(Net.codeMessage(r.optInt("code", -1)));
            return out;
        }
        JSONArray list = d.optJSONArray("list");
        if (list == null) return out;
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.id = o.optLong("roomid", 0);
            it.title = plain(o.optString("title", ""));
            it.sub = plain(o.optString("uname", "")) + " · " + o.optString("online", "0") + "人气 · " + o.optString("area_name", "");
            it.cover = url(o.optString("cover", o.optString("system_cover", "")));
            it.live = true;
            if (it.id > 0) out.add(it);
        }
        return out;
    }

    /** 直播间播放地址（H5 m3u8，MediaPlayer 可直接播）。 */
    public static String livePlayUrl(long roomId) throws IOException {
        Net.ensureDevice();
        Map<String, String> h = new java.util.LinkedHashMap<>();
        h.put("Referer", "https://live.bilibili.com/" + roomId);
        h.put("Origin", "https://live.bilibili.com");
        JSONObject r = Net.get("https://api.live.bilibili.com/xlive/web-room/v2/index/getRoomPlayInfo?room_id="
                + roomId + "&qn=150&protocol=0,1&format=0,1,2&codec=0,1,2&platform=web&ptype=8&dolby=5", h);
        JSONObject d = r.optJSONObject("data");
        if (d != null) {
            JSONObject pr = d.optJSONObject("playurl_info");
            JSONObject purl = pr == null ? null : pr.optJSONObject("playurl");
            JSONArray streams = purl == null ? null : purl.optJSONArray("stream");
            if (streams != null) {
                for (int i = 0; i < streams.length(); i++) {
                    JSONObject s = streams.optJSONObject(i);
                    JSONArray fmts = s == null ? null : s.optJSONArray("format");
                    if (fmts == null) continue;
                    for (int j = 0; j < fmts.length(); j++) {
                        JSONObject f = fmts.optJSONObject(j);
                        JSONArray codecs = f == null ? null : f.optJSONArray("codec");
                        if (codecs == null) continue;
                        JSONObject c = codecs.optJSONObject(0);
                        JSONArray infos = c == null ? null : c.optJSONArray("url_info");
                        if (infos == null || infos.length() == 0) continue;
                        JSONObject info = infos.optJSONObject(0);
                        if (info == null) continue;
                        String host = info.optString("host", "");
                        String base = c.optString("base_url", "");
                        String extra = info.optString("extra", "");
                        if (!host.isEmpty() && !base.isEmpty()) return host + base + extra;
                    }
                }
            }
        }
        JSONObject r2 = Net.get("https://api.live.bilibili.com/xlive/web-room/v1/playUrl/playUrl?cid="
                + roomId + "&platform=h5&qn=0&ptype=8");
        JSONObject d2 = r2.optJSONObject("data");
        JSONObject durl = d2 == null ? null : d2.optJSONObject("durl");
        if (durl != null) {
            JSONArray arr = durl.optJSONArray("durl");
            JSONObject first = arr == null ? null : arr.optJSONObject(0);
            if (first != null && !first.optString("url", "").isEmpty()) return url(first.optString("url"));
        }
        throw new IOException("直播间暂未开播或没有可用线路");
    }

    /** 收藏夹列表（含默认收藏夹）。 */
    public static List<Models.Item> favoriteFolders(long mid) throws IOException {
        JSONObject r = Net.get(Net.API + "/x/v3/fav/folder/created/list-all?up_mid=" + mid);
        List<Models.Item> out = new ArrayList<>();
        JSONArray list = r.optJSONObject("data") == null ? null : r.optJSONObject("data").optJSONArray("list");
        if (list == null) return out;
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.id = o.optLong("id", 0);
            it.title = plain(o.optString("title", ""));
            it.count = o.optInt("media_count", 0);
            it.sub = it.count + " 个内容";
            it.key = "fav";
            out.add(it);
        }
        return out;
    }

    /** 收藏夹内容。 */
    public static List<Models.Video> favoriteVideos(long mediaId, int pn) throws IOException {
        JSONObject r = Net.get(Net.API + "/x/v3/fav/resource/list?media_id=" + mediaId
                + "&pn=" + pn + "&ps=20&platform=web&keyword=&order=mtime&type=0&tid=0");
        List<Models.Video> out = new ArrayList<>();
        JSONArray medias = r.optJSONObject("data") == null ? null : r.optJSONObject("data").optJSONArray("medias");
        if (medias == null) return out;
        for (int i = 0; i < medias.length(); i++) {
            JSONObject m = medias.optJSONObject(i);
            if (m == null) continue;
            Models.Video v = new Models.Video();
            v.bvid = m.optString("bvid", "");
            v.aid = m.optLong("id", 0);
            v.title = plain(m.optString("title", ""));
            v.cover = url(m.optString("cover", ""));
            v.owner = plain(m.optJSONObject("upper") == null ? "" : m.optJSONObject("upper").optString("name", ""));
            v.mid = m.optJSONObject("upper") == null ? 0 : m.optJSONObject("upper").optLong("mid", 0);
            v.duration = m.optInt("duration", 0);
            JSONObject cnt = m.optJSONObject("cnt_info");
            if (cnt != null) v.view = cnt.optLong("play", 0);
            if (!v.bvid.isEmpty()) out.add(v);
        }
        return out;
    }

    /* ---------------- 动态 / 私信 ---------------- */

    public static List<Models.Dynamic> dynamicFeed(int page) throws IOException {
        String u = Net.API + "/x/polymer/web-dynamic/v1/feed/all?type=dynamic&page=" + page;
        JSONObject r = Net.get(u, Net.baseHeaders("https://www.bilibili.com/"));
        JSONObject d = r.optJSONObject("data");
        List<Models.Dynamic> out = new ArrayList<>();
        JSONArray items = d == null ? null : d.optJSONArray("items");
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject o = items.optJSONObject(i);
            if (o == null) continue;
            Models.Dynamic dy = parseDynamic(o);
            if (dy == null) continue;
        }
        return out;
    }

    /** 解析一条动态（feed 与详情共用）。 */
    private static Models.Dynamic parseDynamic(JSONObject o) throws IOException {
        Models.Dynamic dy = new Models.Dynamic();
        dy.id = Long.parseLong(o.optString("id_str", "0").isEmpty() ? "0" : o.optString("id_str", "0"));
        JSONObject mods = o.optJSONObject("modules");
        JSONObject author = mods == null ? null : mods.optJSONObject("module_author");
        if (author != null) {
            dy.name = plain(author.optString("name", ""));
            dy.face = url(author.optString("face", ""));
            dy.mid = author.optLong("mid", 0);
            dy.ctime = author.optLong("pub_ts", 0);
        }
        JSONObject md = mods == null ? null : mods.optJSONObject("module_dynamic");
        JSONObject desc = md == null ? null : md.optJSONObject("desc");
        if (desc != null) dy.text = plain(desc.optString("text", ""));
        JSONObject major = md == null ? null : md.optJSONObject("major");
        if (dy.text.isEmpty() && major != null) {
            JSONObject archive = major.optJSONObject("archive");
            if (archive != null) {
                String title = plain(archive.optString("title", ""));
                String adesc = plain(archive.optString("desc", ""));
                dy.text = adesc.isEmpty() ? title : (title + "\n" + adesc);
                String cover = url(archive.optString("cover", ""));
                if (!cover.isEmpty()) dy.pics.add(cover);
            }
            JSONObject opus = major.optJSONObject("opus");
            if (opus != null && dy.text.isEmpty()) {
                JSONObject summary = opus.optJSONObject("summary");
                if (summary != null) dy.text = plain(summary.optString("text", ""));
                JSONArray pics = opus.optJSONArray("pics");
                for (int p = 0; pics != null && p < pics.length(); p++) {
                    JSONObject pic = pics.optJSONObject(p);
                    if (pic == null) continue;
                    String src = url(pic.optString("url", ""));
                    if (!src.isEmpty()) dy.pics.add(src);
                }
            }
        }
        JSONObject draw = major == null ? null : major.optJSONObject("draw");
        JSONArray its = draw == null ? null : draw.optJSONArray("items");
        for (int p = 0; its != null && p < its.length(); p++) {
            JSONObject it = its.optJSONObject(p);
            if (it == null) continue;
            String src = url(it.optString("src", ""));
            if (!src.isEmpty()) dy.pics.add(src);
        }
        JSONObject stat = o.optJSONObject("stat");
        if (stat != null) {
            dy.likes = stat.optInt("like", 0);
            dy.comments = stat.optInt("comment", 0);
            dy.forwards = stat.optInt("forward", 0);
        }
        return dy;
    }

    public static long publishDynamic(String text, JSONArray pics) throws IOException {
        JSONObject content = new JSONObject();
        try {
            JSONArray contents = new JSONArray();
            contents.put(new JSONObject().put("raw_text", text).put("type", 1).put("biz_id", ""));
            content.put("contents", contents);
            JSONObject req = new JSONObject();
            req.put("content", content);
            req.put("scene", 1);
            req.put("meta", new JSONObject().put("app_meta", new JSONObject()
                    .put("from", "create.dynamic.web").put("mobi_app", "web")));
            if (pics != null && pics.length() > 0) req.put("pics", pics);
            JSONObject body = new JSONObject().put("dyn_req", req);
            String url = Net.API + "/x/dynamic/feed/create/dyn?csrf=" + Net.enc(Prefs.get("bili_jct"));
            JSONObject r = Net.postJson(url, body.toString());
            if (r.optInt("code", -1) != 0) {
                throw new IOException(r.optString("message", "发布失败"));
            }
            JSONObject data = r.optJSONObject("data");
            return data == null ? 1 : Long.parseLong(data.optString("dyn_id_str", "1").isEmpty() ? "1" : data.optString("dyn_id_str", "1"));
        } catch (org.json.JSONException e) {
            throw new IOException("动态内容格式错误");
        }
    }

    public static List<Models.Msg> chatHistory(long talker) throws IOException {
        String u = "https://api.vc.bilibili.com/svr_sync/v1/svr_sync/fetch_session_msgs?session_type=1&talker_id="
                + talker + "&size=30";
        JSONObject r = Net.get(u, Net.baseHeaders("https://message.bilibili.com/"));
        JSONObject d = r.optJSONObject("data");
        List<Models.Msg> out = new ArrayList<>();
        JSONArray msgs = d == null ? null : d.optJSONArray("messages");
        long me = 0;
        try {
            me = Long.parseLong(Prefs.get("active_mid", "0"));
        } catch (Throwable ignored) {
        }
        for (int i = 0; msgs != null && i < msgs.length(); i++) {
            JSONObject o = msgs.optJSONObject(i);
            if (o == null) continue;
            Models.Msg m = new Models.Msg();
            m.sender = o.optLong("sender_uid", 0);
            m.type = o.optInt("msg_type", 1);
            m.ts = o.optLong("timestamp", 0);
            m.mine = m.sender == me;
            String raw = o.optString("content", "");
            try {
                JSONObject cj = new JSONObject(raw);
                if (m.type == 2) m.img = cj.optString("url", "");
                else if (m.type == 7) m.text = "[表情]";
                else m.text = cj.optString("content", raw);
            } catch (Throwable t) {
                m.text = raw;
            }
            out.add(m);
        }
        return out;
    }

    public static void sendChat(long talker, int type, String content) throws IOException {
        long me = 0;
        try {
            me = Long.parseLong(Prefs.get("active_mid", "0"));
        } catch (Throwable ignored) {
        }
        String dev = UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
        String body = "msg[dev_id]=" + dev
                + "&msg[msg_type]=" + type
                + "&msg[content]=" + Net.enc(content)
                + "&msg[receiver_type]=1"
                + "&msg[sender_uid]=" + me
                + "&msg[receiver_id]=" + talker
                + "&msg[timestamp]=" + (System.currentTimeMillis() / 1000)
                + "&csrf=" + Net.enc(Prefs.get("bili_jct"));
        JSONObject r = Net.postForm("https://api.vc.bilibili.com/web_im/v1/web_im/send_msg", body);
        if (r.optInt("code", -1) != 0) throw new IOException(r.optString("message", "发送失败"));
    }

    /** 稍后再看。 */
    public static List<Models.Video> watchLater() throws IOException {
        JSONObject r = Net.get(Net.API + "/x/v2/history/toview");
        List<Models.Video> out = new ArrayList<>();
        JSONArray list = r.optJSONObject("data") == null ? null : r.optJSONObject("data").optJSONArray("list");
        if (list == null) return out;
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Video v = parseVideo(o);
            if (v.bvid.isEmpty() && v.aid > 0) v.bvid = "av" + v.aid;
            if (!v.bvid.isEmpty()) out.add(v);
        }
        return out;
    }

    /** 追番 / 追剧列表（type=1 番剧，type=2 影视）。 */
    public static List<Models.Item> bangumi(long mid, int type, int pn) throws IOException {
        JSONObject r = Net.get(Net.API + "/x/space/bangumi/follow/list?type=" + type + "&pn=" + pn
                + "&ps=20&vmid=" + mid + "&follow_status=0");
        List<Models.Item> out = new ArrayList<>();
        JSONArray list = r.optJSONObject("data") == null ? null : r.optJSONObject("data").optJSONArray("list");
        if (list == null) return out;
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.extra = type;
            it.title = plain(o.optString("title", ""));
            it.cover = url(o.optString("cover", ""));
            it.sub = plain(o.optString("new_ep", "")) + " · " + plain(o.optString("evaluate", ""));
            it.key = o.optString("season_id", "");
            it.id = Long.parseLong(o.optString("season_id", "0").isEmpty() ? "0" : o.optString("season_id", "0"));
            out.add(it);
        }
        return out;
    }

    /** 关注分组。 */
    public static List<Models.Item> followTags() throws IOException {
        JSONObject r = Net.get(Net.API + "/x/relation/tags");
        List<Models.Item> out = new ArrayList<>();
        JSONArray tags = r.optJSONArray("data");
        for (int i = 0; tags != null && i < tags.length(); i++) {
            JSONObject o = tags.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.id = o.optLong("tagid", 0);
            it.title = plain(o.optString("name", "分组"));
            it.sub = o.optInt("count", 0) + " 人";
            it.key = "tag";
            out.add(it);
        }
        return out;
    }

    /** 关注列表。 */
    public static List<Models.Item> followings(long mid, int pn) throws IOException {
        return followings(mid, pn, 0);
    }

    public static List<Models.Item> followings(long mid, int pn, long tagid) throws IOException {
        JSONObject r = Net.get(Net.API + "/x/relation/followings?vmid=" + mid + "&pn=" + pn + "&ps=20&order=desc"
                + (tagid != 0 ? "&tagid=" + tagid : ""));
        List<Models.Item> out = new ArrayList<>();
        JSONArray list = r.optJSONObject("data") == null ? null : r.optJSONObject("data").optJSONArray("list");
        if (list == null) return out;
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.id = o.optLong("mid", 0);
            it.title = plain(o.optString("uname", ""));
            it.sub = plain(o.optString("sign", ""));
            it.cover = url(o.optString("face", ""));
            it.key = "up";
            out.add(it);
        }
        return out;
    }

    /** UP 主投稿。 */
    public static List<Models.Video> userVideos(long mid, int pn) throws IOException {
        Net.ensureDevice();
        String u = Net.API + "/x/space/wbi/arc/search?mid=" + mid + "&ps=20&pn=" + pn
                + "&order=pubdate&index=0&order_avoided=true";
        JSONObject r = Net.get(Net.sign(u));
        List<Models.Video> out = new ArrayList<>();
        JSONObject d = r.optJSONObject("data");
        JSONObject vl = d == null ? null : d.optJSONObject("list");
        JSONArray vlist = vl == null ? null : vl.optJSONArray("vlist");
        if (vlist == null) return out;
        for (int i = 0; i < vlist.length(); i++) {
            JSONObject o = vlist.optJSONObject(i);
            if (o == null) continue;
            Models.Video v = new Models.Video();
            v.bvid = o.optString("bvid", "");
            v.aid = o.optLong("aid", 0);
            v.title = plain(o.optString("title", ""));
            v.cover = url(o.optString("pic", ""));
            v.owner = plain(o.optString("author", ""));
            v.duration = durOf(o);
            v.view = o.optLong("play", 0);
            v.pubdate = o.optLong("created", 0);
            v.mid = mid;
            if (!v.bvid.isEmpty()) out.add(v);
        }
        return out;
    }

    /** 消息中心：reply 回复我的 / at @我 / like 收到的赞 / sys 系统通知。 */
    public static List<Models.Item> messages(String kind, int pn) throws IOException {
        String path;
        if ("reply".equals(kind)) path = "/x/msgfeed/reply?pn=" + pn + "&ps=20";
        else if ("at".equals(kind)) path = "/x/msgfeed/at?pn=" + pn + "&ps=20";
        else if ("like".equals(kind)) path = "/x/msgfeed/like?pn=" + pn + "&ps=20";
        else path = "/x/msgfeed/sys_msg?pn=" + pn + "&ps=20";
        JSONObject r = Net.get(Net.API + path);
        List<Models.Item> out = new ArrayList<>();
        JSONObject d = r.optJSONObject("data");
        if (d == null) return out;
        JSONArray list = d.optJSONArray("items");
        if (list == null) list = d.optJSONArray("list");
        if (list == null) return out;
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            JSONObject user = o.optJSONObject("user");
            it.title = plain(user == null ? o.optString("title", "") : user.optString("nickname", ""));
            if (it.title.isEmpty()) it.title = plain(o.optString("title", "系统通知"));
            it.cover = url(user == null ? "" : user.optString("avatar", ""));
            JSONObject item = o.optJSONObject("item");
            String content = item == null ? o.optString("content", "") : item.optString("source_content", "");
            String title = item == null ? "" : plain(item.optString("title", ""));
            it.sub = plain(content);
            if (!title.isEmpty()) it.sub = title + "\n" + it.sub;
            it.key = item == null ? "" : item.optString("uri", "");
            it.extra = (int) (o.optLong("reply_time", o.optLong("timestamp", 0)));
            if (it.sub.isEmpty() && it.title.isEmpty()) continue;
            out.add(it);
        }
        return out;
    }

    /** 私信会话列表。 */
    public static List<Models.Item> sessions() throws IOException {
        JSONObject r = Net.get("https://api.vc.bilibili.com/session_svr/v1/session_svr/get_sessions"
                + "?session_type=1&group=1&ps=20&build=0&mobi_app=web");
        List<Models.Item> out = new ArrayList<>();
        JSONObject d = r.optJSONObject("data");
        JSONArray list = d == null ? null : d.optJSONArray("session_list");
        if (list == null) return out;
        StringBuilder uids = new StringBuilder();
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.id = o.optLong("talker_id", 0);
            it.extra = o.optInt("session_type", 1);
            it.key = o.optString("session_ts", "");
            it.title = "UID:" + it.id;
            JSONObject lm = o.optJSONObject("last_msg");
            if (lm != null) {
                it.sub = preview(lm.optString("content", ""), lm.optInt("msg_type", 1));
            }
            out.add(it);
            if (uids.length() > 0) uids.append(',');
            uids.append(it.id);
        }
        try {
            JSONObject c = Net.get("https://api.vc.bilibili.com/account/v1/user/cards?uids=" + uids);
            JSONArray cards = c.optJSONArray("data");
            for (int i = 0; cards != null && i < cards.length(); i++) {
                JSONObject card = cards.optJSONObject(i);
                if (card == null) continue;
                long mid = card.optLong("mid", 0);
                for (Models.Item it : out) {
                    if (it.id != mid) continue;
                    String nm = plain(card.optString("name", ""));
                    if (!nm.isEmpty()) it.title = nm;
                    it.cover = url(card.optString("face", ""));
                }
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    private static String preview(String raw, int type) {
        if (type == 2) return "[图片]";
        if (type == 7) return "[表情]";
        try {
            JSONObject o = new JSONObject(raw);
            String t = plain(o.optString("content", ""));
            return t.isEmpty() ? "[消息]" : t;
        } catch (Throwable ignored) {
            return "[消息]";
        }
    }

    /** 相关推荐。 */
    public static List<Models.Video> related(String bvid) throws IOException {
        JSONObject r = Net.get(Net.API + "/x/web-interface/archive/related?bvid=" + bvid);
        List<Models.Video> out = new ArrayList<>();
        JSONArray list = r.optJSONArray("data");
        if (list == null) return out;
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o != null) out.add(parseVideo(o));
        }
        return out;
    }

    /** 发评论。 */
    /** 弹幕列表：/x/v1/dm/list.so 返回 deflate 的 XML。 */
    public static List<Models.Danmaku> danmaku(long cid) throws IOException {
        List<Models.Danmaku> out = new ArrayList<>();
        if (cid <= 0) return out;
        byte[] raw = Net.bytes("https://api.bilibili.com/x/v1/dm/list.so?oid=" + cid,
                java.util.Collections.singletonMap("Referer", "https://www.bilibili.com/"));
        String xml = new String(raw, java.nio.charset.Charset.forName("UTF-8"));
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                "<d p=\"([^\"]+)\"[^>]*>(.*?)</d>", java.util.regex.Pattern.DOTALL).matcher(xml);
        int guard = 0;
        while (m.find() && guard++ < 4000) {
            String[] parts = m.group(1).split(",");
            if (parts.length < 4) continue;
            Models.Danmaku d = new Models.Danmaku();
            try {
                d.time = Double.parseDouble(parts[0]);
                d.mode = Integer.parseInt(parts[1]);
                d.color = Integer.parseInt(parts[3]);
            } catch (Throwable ignored) {
                continue;
            }
            d.text = m.group(2).replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">");
            if (d.text.trim().isEmpty()) continue;
            out.add(d);
        }
        return out;
    }

    /** 搜索用户。 */
    public static List<Models.Item> searchUser(String keyword, int page) throws IOException {
        String q = "?keyword=" + Net.enc(keyword) + "&search_type=bili_user&page=" + page + "&page_size=20";
        JSONObject r = data(Net.get(Net.sign(SEARCH + q)));
        List<Models.Item> out = new ArrayList<>();
        JSONArray list = r.optJSONArray("result");
        if (list == null) return out;
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.id = o.optLong("mid", 0);
            it.title = plain(o.optString("uname", ""));
            it.sub = Ui.num(o.optLong("fans", 0)) + " 粉丝 · " + plain(o.optString("usign", ""));
            it.cover = url(o.optString("upic", ""));
            it.key = "up";
            out.add(it);
        }
        return out;
    }

    /** 番剧 / 影视搜索。 */
    public static List<Models.Item> searchBangumi(String keyword, int page) throws IOException {
        String q = "?keyword=" + Net.enc(keyword) + "&search_type=media_bangumi&page=" + page + "&page_size=20";
        JSONObject r = data(Net.get(Net.sign(SEARCH + q)));
        List<Models.Item> out = new ArrayList<>();
        JSONArray list = r.optJSONArray("result");
        if (list == null) return out;
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.title = plain(o.optString("title", ""));
            String styles = plain(o.optString("styles", ""));
            String desc = plain(o.optString("desc", ""));
            String area = plain(o.optString("areas", ""));
            it.sub = (styles.isEmpty() ? "" : styles) + (area.isEmpty() ? "" : " · " + area)
                    + (desc.isEmpty() ? "" : " · " + desc);
            it.cover = url(o.optString("cover", ""));
            long season = o.optLong("season_id", 0);
            it.key = season > 0 ? "https://www.bilibili.com/bangumi/play/ss" + season : "";
            it.id = o.optLong("media_id", 0);
            out.add(it);
        }
        return out;
    }

    /** 稍后再看。 */
    public static void addWatchLater(long aid) throws IOException {
        String csrf = Prefs.get("bili_jct");
        JSONObject r = Net.postQuery(Net.API + "/x/v2/history/toview/add?aid=" + aid + "&csrf=" + csrf);
        check(r);
    }

    public static void sendReply(long aid, String message) throws IOException {
        sendReply(aid, message, null);
    }

    public static void sendReply(long aid, String message, String picturesJson) throws IOException {
        String csrf = Prefs.get("bili_jct");
        String body = "oid=" + aid + "&type=1&message=" + Net.enc(message) + "&plat=1&csrf=" + csrf;
        if (picturesJson != null && !picturesJson.isEmpty()) {
            body += "&pictures=" + Net.enc(picturesJson);
        }
        JSONObject r = Net.postForm(Net.API + "/x/v2/reply/add", body);
        check(r);
    }

    /** 评论点赞 / 取消。 */
    public static void likeReply(long aid, long rpid, boolean on) throws IOException {
        String csrf = Prefs.get("bili_jct");
        JSONObject r = Net.postForm(Net.API + "/x/v2/reply/action",
                "oid=" + aid + "&type=1&rpid=" + rpid + "&action=" + (on ? 1 : 0) + "&csrf=" + csrf);
        check(r);
    }
}
