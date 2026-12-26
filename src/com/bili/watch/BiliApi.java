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
 * 接口均为哔哩哔哩公开 Web API，含 Cookie + WBI、TV 扫码、动态流、分P、历史等。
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
    private static final String PLAYURL = Net.API + "/x/player/playurl";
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
            u.expNext = lv.optLong("next_exp", 0);
            if (u.expNext == 0) u.expNext = u.exp;
        }
        JSONObject wallet = d.optJSONObject("wallet");
        if (wallet != null) u.bcoin = wallet.optLong("bcoin_balance", 0);
        JSONObject vs = d.optJSONObject("vipStatus");
        if (vs != null) {
            u.vipDue = vs.optLong("vipDueDate", 0);
            u.vip = vs.optInt("vipStatus", 0) == 1;
        }
        return u;
    }


    /** 账号资料：签名 / 生日 / 性别 / 会员等级（需登录）。 */
    public static Models.User account() throws IOException {
        Models.User u = new Models.User();
        JSONObject d = data(Net.get(Net.API + "/x/member/web/account"));
        u.mid = d.optLong("mid", 0);
        u.name = d.optString("uname", "");
        u.sign = d.optString("sign", "");
        u.birthday = d.optString("birthday", "");
        u.rank = d.optString("rank", "");
        u.login = true;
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

    /** 任意账号的公开概况：[等级, 关注数, 粉丝数]，单项拿不到填 -1（不需要该账号的 Cookie）。 */
    public static long[] briefStat(long mid) {
        long[] out = {-1, -1, -1};
        if (mid <= 0) return out;
        try {
            JSONObject d = data(Net.get(Net.API + "/x/web-interface/card?mid=" + mid));
            JSONObject card = d.optJSONObject("card");
            if (card != null) {
                JSONObject lv = card.optJSONObject("level_info");
                if (lv != null) out[0] = lv.optInt("current_level", -1);
            }
        } catch (Throwable ignored) {
        }
        try {
            long[] rel = relationStat(mid);
            out[1] = rel[0];
            out[2] = rel[1];
        } catch (Throwable ignored) {
        }
        return out;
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
        return videosOf(d.optJSONArray("list"));
    }

    /** 分区最新投稿：newlist 是当前可用接口，旧 dynamic/region 已下线。 */
    public static List<Models.Video> channelNew(int rid, int pn) throws IOException {
        Net.ensureDevice();
        JSONObject d = data(Net.get(Net.API + "/x/web-interface/newlist?rid=" + rid
                + "&pn=" + pn + "&ps=20"));
        return videosOf(d.optJSONArray("archives"));
    }

    /**
     * 分区排行榜。番剧(13)、综艺(71) 走视频榜会报 -400，
     * 这时退回该分区最新投稿，由页面提示“本区无榜单”。
     */
    public static List<Models.Video> channelRank(int rid) throws IOException {
        try {
            return ranking(rid);
        } catch (IOException e) {
            return channelNew(rid, 1);
        }
    }

    /** 番剧/影视榜（PGC）：seasonType 1 番剧 2 电影 3 纪录片 4 国创 5 电视剧。 */
    public static List<Models.Item> pgRank(int seasonType) throws IOException {
        Net.ensureDevice();
        JSONObject r = Net.get("https://api.bilibili.com/pgc/web/rank/list?day=3&season_type="
                + seasonType);
        JSONObject res = r.optJSONObject("result");
        JSONArray list = res == null ? null : res.optJSONArray("list");
        List<Models.Item> out = new ArrayList<>();
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.id = o.optLong("season_id", 0);
            it.title = plain(o.optString("title", ""));
            it.cover = url(o.optString("cover", ""));
            it.extra = o.optInt("rank", i + 1);
            String rating = o.optString("rating", "");
            String ep = "";
            JSONObject ne = o.optJSONObject("new_ep");
            if (ne != null) ep = plain(ne.optString("index_show", ""));
            JSONObject stat = o.optJSONObject("stat");
            String follow = stat == null ? "" : (stat.optLong("follow", 0) / 10000 + " 万追番");
            it.sub = join(rating, ep, follow);
            it.key = "pgc";
            if (it.id > 0 && !it.title.isEmpty()) out.add(it);
        }
        return out;
    }

    private static String join(String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p == null || p.trim().isEmpty()) continue;
            if (sb.length() > 0) sb.append(" · ");
            sb.append(p.trim());
        }
        return sb.toString();
    }

    public static List<Models.Video> popular(int pn) throws IOException {
        Net.ensureDevice();
        JSONObject d = data(Net.get(POPULAR + "?ps=20&pn=" + pn));
        return videosOf(d.optJSONArray("list"));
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
        return search(keyword, page, "totalrank");
    }

    /** order：totalrank 综合 / click 播放多 / pubdate 最新 / dm 弹幕多 / stow 收藏多。 */
    public static List<Models.Video> search(String keyword, int page, String order) throws IOException {
        return search(keyword, page, order, 0, 0);
    }

    /** duration：0 全部 / 1 ≤10 分 / 2 10-30 / 3 30-60 / 4 >60；tid：0 全部分区。 */
    public static List<Models.Video> search(String keyword, int page, String order,
                                            int duration, int tid) throws IOException {
        Net.ensureDevice();
        if (order == null || order.isEmpty()) order = "totalrank";
        String u = SEARCH + "?search_type=video&keyword=" + Net.enc(keyword)
                + "&page=" + page + "&page_size=20&order=" + order;
        if (duration > 0) u += "&duration=" + duration;
        if (tid > 0) u += "&tids=" + tid;
        // search/type 现在也要 w_rid，不带签名经常只回 v_voucher
        JSONObject r = Net.get(Net.sign(u));
        JSONObject d = r.optJSONObject("data");
        if (d == null) {
            if (r.optInt("code", 0) != 0) throw new IOException(Net.codeMessage(r.optInt("code", -1)));
            throw new IOException("没有结果");
        }
        if (d.has("v_voucher") && !d.has("result")) {
            throw new IOException("被风控拦截，登录后再搜");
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

    /** 完整热搜榜：返回 [关键词, 热度标签] 列表。 */
    public static List<String[]> hotSearch(int limit) throws IOException {
        Net.ensureDevice();
        List<String[]> out = new ArrayList<>();
        JSONObject r = Net.get(Net.API + "/x/web-interface/search/square?limit=" + limit);
        JSONObject d = r.optJSONObject("data");
        JSONObject trending = d == null ? null : d.optJSONObject("trending");
        JSONArray list = trending == null ? null : trending.optJSONArray("list");
        if (list == null) return out;
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            String kw = o.optString("keyword", o.optString("show_name", ""));
            if (kw.isEmpty()) continue;
            String tag = o.optString("icon", "").contains("new") ? "新"
                    : (i < 3 ? "热" : "");
            out.add(new String[]{kw, tag});
        }
        return out;
    }


    /* ---------------- 详情 / 播放 ---------------- */

    /** 详情接口的 id 参数：av 号走 aid，其余走 bvid。 */
    private static String videoQuery(String id) {
        String t = id == null ? "" : id.trim();
        if (t.startsWith("av")) return "aid=" + t.substring(2);
        return "bvid=" + Net.enc(t);
    }

    /** 分P列表（cid 兜底）。 */
    public static java.util.List<Models.Page> pages(String bvid) throws IOException {
        JSONObject r = Net.get(Net.API + "/x/player/pagelist?" + videoQuery(bvid));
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

    /** ep 号换所属 season_id（链接识别用）。 */
    public static long seasonOfEp(long ep) throws IOException {
        JSONObject d = pgcData(Net.get(Net.API + "/pgc/view/web/season?ep_id=" + ep));
        return d.optLong("season_id", 0);
    }

    public static Models.Detail detail(String bvid) throws IOException {
        JSONObject d = data(Net.get(VIEW + "?" + videoQuery(bvid)));
        Models.Detail det = new Models.Detail();
        det.base = parseVideo(d);
        String real = d.optString("bvid", "");
        det.base.bvid = real.isEmpty() ? bvid : real;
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
        JSONObject rights = d.optJSONObject("rights");
        det.interactive = rights != null && rights.optInt("is_stein_gate", 0) == 1;
        JSONObject season = d.optJSONObject("ugc_season");
        if (season != null) {
            det.seasonId = season.optLong("id", 0);
            det.seasonTitle = plain(season.optString("title", ""));
        }
        if (Net.logged()) {
            // 一次拿齐「我」对这个稿件的点赞/投币/收藏状态，避免按钮永远显示未操作
            try {
                JSONObject rel = data(Net.get(Net.API + "/x/web-interface/archive/relation?bvid="
                        + Net.enc(det.base.bvid) + "&aid=" + det.base.aid));
                det.liked = rel.optBoolean("like", false);
                det.faved = rel.optBoolean("favorite", false);
                det.coined = rel.optInt("coin", 0) > 0;
            } catch (Throwable ignored) {
            }
        }
        return det;
    }

    /** 评论总条数（详情页显示「共 N 条」，不是已载入条数）。 */
    public static long replyCount(long aid) {
        try {
            JSONObject d = data(Net.get(Net.API + "/x/v2/reply/count?type=1&oid=" + aid));
            return d.optLong("count", 0);
        } catch (Throwable t) {
            return 0;
        }
    }

    /** 直播间基础信息：在线人数、分区、标题。 */
    public static String[] liveRoomInfo(long roomId) {
        try {
            JSONObject d = data(Net.get("https://api.live.bilibili.com/room/v1/Room/get_info?room_id=" + roomId));
            int online = d.optInt("online", 0);
            String area = plain(d.optString("area_name", ""));
            String parent = plain(d.optString("parent_area_name", ""));
            String one = online > 10000
                    ? String.format(java.util.Locale.CHINA, "%.1f 万", online / 10000.0)
                    : String.valueOf(online);
            String where = area.isEmpty() ? parent : (parent.isEmpty() ? area : parent + " · " + area);
            return new String[]{one, where};
        } catch (Throwable t) {
            return null;
        }
    }

    /** 视频标签（详情页标签条）。读不到就返回空表。 */
    public static java.util.List<String> tags(String bvid) throws IOException {
        Net.ensureDevice();
        java.util.List<String> out = new ArrayList<>();
        JSONObject r = Net.get(Net.API + "/x/tag/archive/tags?bvid=" + Net.enc(bvid));
        JSONArray list = r.optJSONArray("data");
        for (int i = 0; list != null && i < list.length() && out.size() < 12; i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            String n = plain(o.optString("tag_name", ""));
            if (!n.isEmpty()) out.add(n);
        }
        return out;
    }

    /** 该分P的互动剧情图 id；普通视频返回 0。 */
    public static long graphVersion(long aid, long cid) throws IOException {
        JSONObject r = Net.get(Net.API + "/x/player/v2?aid=" + aid + "&cid=" + cid, uaFix());
        if (r.optInt("code") != 0) return 0;
        JSONObject d = r.optJSONObject("data");
        JSONObject inter = d == null ? null : d.optJSONObject("interaction");
        return inter == null ? 0 : inter.optLong("graph_version", 0);
    }

    /** 互动视频当前节点：选项、是否结局。edge=0 表示起始节点。 */
    public static Models.Interact interact(long aid, String bvid, long graph, long edge) throws IOException {
        String u = Net.API + "/x/stein/edgeinfo_v2?aid=" + aid
                + (bvid == null || bvid.isEmpty() ? "" : "&bvid=" + Net.enc(bvid))
                + "&graph_version=" + graph + "&edge_id=" + edge;
        JSONObject d = data(Net.get(u));
        Models.Interact it = new Models.Interact();
        it.title = plain(d.optString("title", ""));
        it.edge = d.optLong("edge_id", edge);
        it.leaf = d.optInt("is_leaf", 0) == 1;
        JSONObject edges = d.optJSONObject("edges");
        JSONArray qs = edges == null ? null : edges.optJSONArray("questions");
        for (int i = 0; qs != null && i < qs.length(); i++) {
            JSONObject q = qs.optJSONObject(i);
            if (q == null) continue;
            JSONArray cs = q.optJSONArray("choices");
            for (int j = 0; cs != null && j < cs.length(); j++) {
                JSONObject c = cs.optJSONObject(j);
                if (c == null) continue;
                if (c.optInt("is_hidden", 0) == 1) continue;
                Models.Choice ch = new Models.Choice();
                ch.text = plain(c.optString("option", ""));
                ch.cid = c.optLong("cid", 0);
                ch.edge = c.optLong("id", 0);
                if (ch.cid > 0) it.choices.add(ch);
            }
        }
        return it;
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
            JSONObject raw = playReq(q);
            Models.PlayInfo one = parsePlay(raw);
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
                Models.PlayInfo low = parsePlay(playReq(qh));
                if (qual == null && !low.qual.isEmpty()) qual = new java.util.ArrayList<>(low.qual);
                if (!low.url.isEmpty()) {
                    info = low;
                    break;
                }
            }
        }
        if (info == null || info.url.isEmpty()) {
            throw new IOException("只给 DASH 流播不了");
        }
        if (qual != null && !qual.isEmpty()) info.qual = qual;
        return info;
    }

    /** DASH 取流结果：4K/1080P60/HDR 这些只在 DASH 里有，durl 那份单文件 mp4 拿不到。 */
    public static final class Dash {
        public String videoUrl = "";
        public String audioUrl = "";
        public int id;        // 清晰度 id：120=4K，116=1080P60，80=1080P…
        public int height;
        public int frame;     // 帧率（x1000，如 60000）
        public int codecid;   // 7=AVC，12=HEVC，13=AV1

        public boolean ok() {
            return videoUrl != null && !videoUrl.isEmpty();
        }

        public String name() {
            String n = Models.qnName(id);
            if (frame >= 50000 && !n.endsWith("60")) n += "60";
            return n;
        }
    }

    /**
     * 取 DASH 流（音视频分离）。wantQn 是上限：4K 需要登录 + 大会员，普通登录给到 1080P，
     * 未登录只有 360P/480P —— 这是账号权限，不是接口坏了。
     */
    public static Dash dash(long aid, long cid, int wantQn) throws IOException {
        JSONObject r = playReq(dashQuery(aid, cid));
        JSONObject d = r.optJSONObject("data");
        JSONObject dash = d == null ? null : d.optJSONObject("dash");
        if (dash == null) return null;
        JSONArray vs = dash.optJSONArray("video");
        JSONArray as = dash.optJSONArray("audio");
        Dash best = null;
        for (int i = 0; vs != null && i < vs.length(); i++) {
            JSONObject o = vs.optJSONObject(i);
            if (o == null) continue;
            int id = o.optInt("id", 0);
            if (id <= 0 || id > wantQn) continue;
            String u = url(o.optString("baseUrl", o.optString("base_url", "")));
            if (u.isEmpty()) continue;
            int cc = o.optInt("codecid", 7);
            if (best == null || id > best.id
                    || (id == best.id && rank(cc) < rank(best.codecid))) {
                Dash one = new Dash();
                one.videoUrl = u;
                one.id = id;
                one.height = o.optInt("height", 0);
                one.frame = o.optInt("frameRate", o.optInt("frame_rate", 0));
                one.codecid = cc;
                best = one;
            }
        }
        if (best == null) return null;
        // 音轨：优先 AAC（兼容性最好），同等编码取高码率
        long bw = -1;
        int ac = -1;
        for (int i = 0; as != null && i < as.length(); i++) {
            JSONObject o = as.optJSONObject(i);
            if (o == null) continue;
            String u = url(o.optString("baseUrl", o.optString("base_url", "")));
            if (u.isEmpty()) continue;
            String mime = o.optString("mimeType", o.optString("mime_type", ""));
            int score = mime.contains("mp4a") ? 2 : mime.contains("flac") ? 1 : 0;
            long b = o.optLong("bandwidth", 0);
            if (score > ac || (score == ac && b > bw)) {
                ac = score;
                bw = b;
                best.audioUrl = u;
            }
        }
        return best;
    }

    private static int rank(int codecid) {
        return codecid == 7 ? 0 : codecid == 12 ? 1 : 2;   // AVC > HEVC > AV1
    }

    private static String dashQuery(long aid, long cid) {
        return "?avid=" + aid + "&cid=" + cid + "&qn=127&fnval=4048&fnver=0&fourk=1"
                + "&platform=pc&high_quality=1&gaia_source=pre-load&voice_balance=1";
    }

    /**
     * 这个视频/这个账号到底能看哪些清晰度：DASH 的 accept_quality（含 4K/1080P60）
     * 与 durl 的 accept 合并，界面按它列选项，不再只到 720P。
     */
    public static java.util.List<Integer> qualities(long aid, long cid) {
        java.util.LinkedHashSet<Integer> set = new java.util.LinkedHashSet<>();
        try {
            JSONObject r = playReq(dashQuery(aid, cid));
            JSONObject d = r.optJSONObject("data");
            JSONArray aq = d == null ? null : d.optJSONArray("accept_quality");
            for (int i = 0; aq != null && i < aq.length(); i++) {
                int v = aq.optInt(i, 0);
                if (v > 0) set.add(v);
            }
        } catch (Throwable ignored) {
        }
        try {
            Models.PlayInfo pi = play(aid, cid, 32);
            if (pi != null) for (Integer q : pi.qual) if (q != null && q > 0) set.add(q);
        } catch (Throwable ignored) {
        }
        java.util.List<Integer> out = new java.util.ArrayList<>(set);
        java.util.Collections.sort(out, java.util.Collections.reverseOrder());
        return out;
    }

    /** 只取音频轨（DASH 里的 AAC/FLAC）：音乐页兜底音源用，省流量也不怕视频被删。 */
    public static String playAudio(long aid, long cid) throws IOException {
        String q = "?avid=" + aid + "&cid=" + cid + "&qn=0&fnval=16&fnver=0&fourk=1"
                + "&platform=pc&high_quality=1";
        JSONObject r = playReq(q);
        JSONObject d = r.optJSONObject("data");
        JSONObject dash = d == null ? null : d.optJSONObject("dash");
        JSONArray audios = dash == null ? null : dash.optJSONArray("audio");
        String best = "";
        long bestBw = -1;
        for (int i = 0; audios != null && i < audios.length(); i++) {
            JSONObject a = audios.optJSONObject(i);
            if (a == null) continue;
            String u = a.optString("baseUrl", a.optString("base_url", ""));
            if (u.isEmpty()) continue;
            long bw = a.optLong("bandwidth", 0);
            if (bw > bestBw) {
                bestBw = bw;
                best = u;
            }
        }
        return best.isEmpty() ? "" : url(best);
    }

    /** 取流请求：带 wbi 签名 + 设备一致 UA，遇到风控换指纹重打一次。 */
    private static JSONObject playReq(String query) throws IOException {
        String u = Net.sign(PLAYURL + query);
        try {
            return Net.get(u, uaFix());
        } catch (IOException e) {
            if (!Net.isRisk(e)) throw e;
            Net.refreshFingerprint();
            return Net.get(Net.sign(PLAYURL + query), uaFix());
        }
    }

    /** 取流的请求头必须和本机 UA 一致：UA 与指纹对不上会被 -412 / 403。 */
    private static java.util.Map<String, String> uaFix() {
        java.util.Map<String, String> h = new java.util.HashMap<>();
        h.put("User-Agent", Net.ua());
        h.put("Referer", "https://www.bilibili.com/");
        h.put("Origin", "https://www.bilibili.com");
        // Cookie 由 Net 统一带上（含 SESSDATA 与 buvid），这里不要覆盖
        return h;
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
        JSONObject inter = d.optJSONObject("interaction");
        if (inter != null) info.graphVersion = inter.optLong("graph_version", 0);
        return info;
    }

    private static Models.Comment parseComment(JSONObject o, long oid) {
        Models.Comment c = new Models.Comment();
        JSONObject m = o.optJSONObject("member");
        if (m != null) {
            c.name = plain(m.optString("uname", ""));
            c.face = url(m.optString("avatar", ""));
            c.mid = m.optLong("mid", 0);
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
        c.parent = o.optLong("parent", 0);
        c.oid = oid;
        JSONArray subs = o.optJSONArray("replies");
        for (int i = 0; subs != null && i < subs.length(); i++) {
            JSONObject so = subs.optJSONObject(i);
            if (so != null) c.subs.add(parseComment(so, oid));
        }
        return c;
    }

    public static Models.CommentPage comments(long aid, int next) throws IOException {
        return comments(aid, next, 3);
    }

    /** mode：2 = 按时间，3 = 按热度。 */
    public static Models.CommentPage comments(long aid, int next, int mode) throws IOException {
        return comments(aid, 1, next, mode);
    }

    /** type：1 = 视频，11 = 动态，12 = 专栏；视频/动态/专栏共用同一套游标解析。 */
    public static Models.CommentPage comments(long oid, int type, int next, int mode) throws IOException {
        return replyPage(oid, type, next, mode);
    }

    private static Models.CommentPage replyPage(long oid, int type, int next, int mode)
            throws IOException {
        String u = REPLY + "?type=" + type + "&oid=" + oid + "&mode=" + mode + "&next=" + next + "&ps=20";
        JSONObject d = data(Net.get(u));
        Models.CommentPage page = new Models.CommentPage();
        JSONArray arr = d.optJSONArray("replies");
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Models.Comment c = parseComment(o, oid);
            c.type = type;
            page.list.add(c);
        }
        JSONObject cursor = d.optJSONObject("cursor");
        if (cursor != null) {
            page.next = cursor.optInt("next", 0);
            page.end = cursor.optBoolean("is_end", true);
        }
        return page;
    }

    /** 楼中楼：某条评论下的回复（视频）。 */
    public static Models.CommentPage commentReplies(long aid, long root, int page, int mode) throws IOException {
        return commentReplies(aid, root, page, 1, mode);
    }

    /** 楼中楼：type 1 视频 / 11 动态 / 12 专栏，ps 固定 20 与网页版一致。 */
    public static Models.CommentPage commentReplies(long oid, long root, int page, int type, int mode)
            throws IOException {
        String u = Net.API + "/x/v2/reply/reply?type=" + type + "&oid=" + oid + "&root=" + root
                + "&pn=" + page + "&ps=20";
        JSONObject d = data(Net.get(u));
        Models.CommentPage out = new Models.CommentPage();
        JSONArray arr = d.optJSONArray("replies");
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Models.Comment c = parseComment(o, oid);
            c.type = type;
            c.parent = o.optLong("parent", 0);
            out.list.add(c);
        }
        JSONObject pg = d.optJSONObject("page");
        int total = pg == null ? -1 : pg.optInt("count", -1);
        out.total = total;
        out.end = total > 0 ? page * 20 >= total : out.list.size() < 20;
        out.next = page + 1;
        return out;
    }

    /** 分享登记：让官方计数 +1，失败不影响复制链接。 */
    public static void shareVideo(long aid) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        JSONObject r = Net.postForm(Net.API + "/x/web-interface/share/add",
                "aid=" + aid + "&csrf=" + csrf);
        check(r);
    }

    /* ---------------- 互动 ---------------- */

    public static void like(long aid, boolean on) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        // 取消点赞的取值是 2（传 0 会被判参数错误 -400）
        String u = Net.API + "/x/web-interface/archive/like?aid=" + aid
                + "&like=" + (on ? 1 : 2) + "&csrf=" + csrf;
        JSONObject r = Net.postQuery(u);
        int code = r.optInt("code", -1);
        if (code != 0) throw new IOException(Net.codeMessage(code));
    }

    public static void coin(long aid) throws IOException {
        coin(aid, 1);
    }

    /** 投币，count 只能是 1 或 2。 */
    public static void coin(long aid, int count) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        String u = Net.API + "/x/web-interface/coin/add?aid=" + aid
                + "&multiply=" + (count == 2 ? 2 : 1) + "&select_like=0&csrf=" + csrf;
        JSONObject r = Net.postQuery(u);
        int code = r.optInt("code", -1);
        if (code != 0) throw new IOException(Net.codeMessage(code));
    }

    /** 收藏：先进默认收藏夹，失败直接抛给界面。 */
    public static void fav(long aid, long mid) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        JSONObject folders = Net.get(Net.API + "/x/v3/fav/folder/created/list-all?up_mid=" + mid);
        JSONArray list = folders.optJSONObject("data") == null ? null
                : folders.optJSONObject("data").optJSONArray("list");
        if (list == null || list.length() == 0) throw new IOException("没有可用收藏夹");
        JSONObject first = list.optJSONObject(0);
        long fid = first == null ? 0 : first.optLong("id", 0);
        if (fid <= 0) throw new IOException("没有可用收藏夹");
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
        JSONObject d = r.optJSONObject("data");
        return usersOf(d == null ? null : d.optJSONArray("list"));
    }

    /** 粉丝/分组成员/关注列表共用：mid + uname + sign + face。 */
    private static List<Models.Item> usersOf(JSONArray list) {
        List<Models.Item> out = new ArrayList<>();
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.id = o.optLong("mid", 0);
            it.title = plain(o.optString("uname", ""));
            it.sub = plain(o.optString("sign", ""));
            it.cover = url(o.optString("face", ""));
            it.key = "up";
            it.user = true;
            out.add(it);
        }
        return out;
    }

    /** 排行榜/热门这类「data.list 全是视频」的接口共用。 */
    private static List<Models.Video> videosOf(JSONArray list) {
        List<Models.Video> out = new ArrayList<>();
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o != null) out.add(parseVideo(o));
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
        JSONObject rating = d.optJSONObject("rating");
        double score = rating == null ? 0 : rating.optDouble("score", 0);
        JSONObject newEp = d.optJSONObject("new_ep");
        String idx = newEp == null ? "" : plain(newEp.optString("index_show", ""));
        String state = d.optInt("status", 0) == 2 ? "已完结" : "连载中";
        StringBuilder sb = new StringBuilder();
        if (score > 0) sb.append("评分 ").append(score).append(" · ");
        if (!idx.isEmpty()) sb.append(idx).append(" · ");
        sb.append(state);
        if (stat != null) {
            sb.append(" · ").append(stat.optInt("views", 0)).append(" 播放")
                    .append(" · ").append(stat.optInt("favorites", 0)).append(" 追番");
        }
        if (!show.sub.isEmpty()) sb.append(" · ").append(show.sub);
        show.sub = sb.toString();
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
            String badge = plain(o.optString("badge", ""));
            String longTitle = plain(o.optString("long_title", ""));
            it.sub = (badge.isEmpty() ? "" : "[" + badge + "] ") + longTitle;
            it.count = i + 1;
            it.cover = url(o.optString("cover", ""));
            out.add(it);
        }
        return out;
    }

    /** 追番 / 取消追番。 */
    public static void followBangumi(long seasonId, boolean on) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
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
        return replyPage(dynId, 11, next, 3);
    }

    /** 动态里的互动抽奖详情；不是抽奖动态时返回 null。 */
    public static JSONObject lotteryInfo(long dynId) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        JSONObject r = Net.get("https://api.vc.bilibili.com/lottery_svr/v1/lottery_svr/lottery_notice"
                + "?business_id=" + dynId + "&business_type=1&csrf=" + csrf
                + "&web_location=333.1330");
        if (r.optInt("code") != 0) return null;
        JSONObject d = r.optJSONObject("data");
        if (d == null || d.optLong("lottery_id", 0) == 0) return null;
        return d;
    }

    /** 参与动态抽奖：转发该动态（官方互动抽奖的参与方式即转发）。 */
    public static void joinLottery(long dynId) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        String body = "uid=" + Prefs.get("active_mid", "0")
                + "&dynamic_id=" + dynId
                + "&content=" + android.net.Uri.encode("参与互动抽奖")
                + "&ctrl=&csrf_token=" + csrf
                + "&csrf=" + csrf;
        JSONObject r = Net.postForm("https://api.vc.bilibili.com/dynamic_repost/v1/dynamic_repost/repost", body);
        check(r);
    }

    /** 转发动态（可带转发语），走旧版 dynamic_repost 接口。 */
    public static void repostDynamic(long dynId, String content) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        String body = "uid=" + Prefs.get("active_mid", "0")
                + "&dynamic_id=" + dynId
                + "&content=" + android.net.Uri.encode(content == null ? "" : content)
                + "&ctrl=&csrf_token=" + csrf
                + "&csrf=" + csrf;
        JSONObject r = Net.postForm("https://api.vc.bilibili.com/dynamic_repost/v1/dynamic_repost/repost", body);
        check(r);
    }

    /** 动态点赞。 */
    public static void likeDynamic(long dynId, boolean on) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        JSONObject r = Net.postQuery(Net.API + "/x/dynamic/feed/dyn/thumb?dyn_id=" + dynId
                + "&up=0&csrf=" + csrf);
        check(r);
    }

    /** 评论点赞 / 取消点赞（type=1 视频评论）。 */
    public static void replyLike(long oid, long rpid, boolean on) throws IOException {
        replyLike(oid, rpid, on, 1);
    }

    public static void replyLike(long oid, long rpid, boolean on, int type) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        check(Net.postQuery(Net.API + "/x/v2/reply/action?oid=" + oid + "&type=" + type + "&rpid=" + rpid
                + "&action=" + (on ? 1 : 0) + "&csrf=" + csrf));
    }

    /** 楼中楼：某条根评论下的回复（保留旧签名，内部复用分页实现）。 */
    /** 新建收藏夹。 */
    public static long addFavFolder(String title) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        JSONObject r = Net.postQuery(Net.API + "/x/v3/fav/folder/add?title=" + Net.enc(title)
                + "&privacy=0&csrf=" + csrf);
        JSONObject d = data(r);
        return d.optLong("id", 0);
    }

    /** 删除收藏夹（v3 folder/del）。 */
    public static void delFavFolder(long fid) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        JSONObject r = Net.postQuery(Net.API + "/x/v3/fav/folder/del?media_id=" + fid
                + "&csrf=" + csrf);
        data(r);
    }

    /** 收藏夹批量增删：addFid 为 0 表示只取消，delFid 为 0 表示只加入。 */
    public static void favDeal(long aid, long addFid, long delFid) throws IOException {
        String csrf = Prefs.get("bili_jct", "");
        JSONObject r = Net.postQuery(Net.API + "/x/v3/fav/resource/deal?rid=" + aid + "&type=2"
                + "&add_media_ids=" + (addFid > 0 ? addFid : "")
                + "&del_media_ids=" + (delFid > 0 ? delFid : "") + "&csrf=" + csrf);
        data(r);
    }

    /** 黑名单列表（老版 relation/blacks，兼容 data.list 与 list 两种结构）。 */
    public static List<Models.Item> blacks(int page) throws IOException {
        List<Models.Item> out = new ArrayList<>();
        JSONObject r = Net.get(Net.API + "/x/relation/blacks?pn=" + page + "&ps=20");
        JSONObject d = data(r);
        JSONArray list = d.optJSONArray("list");
        if (list == null) list = d.optJSONArray("data");
        if (list == null) return out;
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.id = o.optLong("mid", 0);
            it.title = plain(o.optString("uname", ""));
            it.cover = o.optString("face", "");
            it.sub = "UID " + it.id;
            it.user = true;
            out.add(it);
        }
        return out;
    }

    /** 收藏到指定收藏夹。 */
    public static void favTo(long aid, long fid) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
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
        JSONObject ti = d.optJSONObject("token_info");
        if (ti != null) Prefs.set("refresh_token", ti.optString("refresh_token", ""));
        try {
            Models.User u = nav();
            if (u.login) {
                Prefs.set("active_name", u.name);
                Prefs.set("active_avatar", u.face);
            }
        } catch (Throwable ignored) {
        }
        try {
            Accounts.rememberCurrent();
        } catch (Throwable ignored) {
        }
        return 0;
    }

    /* ---------------- 网页扫码登录（手机 B 站扫一扫直接确认，不依赖 TV appkey） ---------------- */

    /** 申请网页登录二维码：返回 [qrcode_key, 扫码内容]。 */
    public static String[] webQrGenerate() throws IOException {
        java.util.Map<String, String> h = new java.util.HashMap<>();
        h.put("Referer", "https://www.bilibili.com/");
        h.put("Origin", "https://www.bilibili.com");
        JSONObject r = Net.get(Net.PASSPORT + "/x/passport-login/web/qrcode/generate"
                + "?source=main-fe-header", h);
        JSONObject d = data(r);
        String key = d.optString("qrcode_key", "");
        String url = d.optString("url", "");
        if (key.isEmpty() || url.isEmpty()) throw new IOException("二维码数据为空");
        return new String[]{key, url};
    }

    /** 轮询网页登录：0 成功并写入 Cookie；86101 未扫码；86090 已扫码待确认；86038 已过期。 */
    public static int webQrPoll(String key) throws IOException {
        java.util.Map<String, String> h = new java.util.HashMap<>();
        h.put("Referer", "https://www.bilibili.com/");
        h.put("Origin", "https://www.bilibili.com");
        JSONObject r;
        try {
            Net.captureCookies(true);
            r = Net.get(Net.PASSPORT + "/x/passport-login/web/qrcode/poll?qrcode_key="
                    + Net.enc(key) + "&source=main-fe-header", h);
        } finally {
            Net.captureCookies(false);
        }
        int code = r.optInt("code", -1);
        if (code != 0) return code;
        JSONObject d = r.optJSONObject("data");
        if (d == null) return -1;
        int inner = d.optInt("code", -1);
        if (inner == 0) {
            String got = d.optString("url", "");
            String sess = queryParam(got, "SESSDATA");
            String jct = queryParam(got, "bili_jct");
            String mid = queryParam(got, "DedeUserID");
            // 有的场景只在 Set-Cookie 里给，两路都收
            if (sess.isEmpty()) sess = Net.jarCookie("SESSDATA");
            if (jct.isEmpty()) jct = Net.jarCookie("bili_jct");
            if (mid.isEmpty()) mid = Net.jarCookie("DedeUserID");
            String rt = d.optString("refresh_token", "");
            if (!rt.isEmpty()) Prefs.set("refresh_token", rt);
            if (sess.isEmpty() || mid.isEmpty()) {
                // 码已经确认过但解析不出登录态：先看接口是不是已经认我们了
                return loginNow() ? 0 : -4;
            }
            saveLogin(sess, jct, mid);
            return 0;
        }
        if (inner == 86038) {
            // 手机上确认得太晚时，码会在下一次轮询前过期；这时登录态其实已经生效，
            // 先探一次登录状态，别急着换码
            try {
                Net.captureCookies(false);
            } catch (Throwable ignored) {
            }
            if (loginNow()) return 0;
            return 86038;
        }
        return inner;
    }

    /** 用轮询响应里的 Cookie 落库，并记住账号。 */
    private static void saveLogin(String sess, String jct, String mid) {
        Prefs.set("SESSDATA", Net.safe(sess));
        Prefs.set("bili_jct", Net.safe(jct));
        Prefs.set("DedeUserID", Net.safe(mid));
        Prefs.remove("access_key");
        try {
            Models.User u = nav();
            if (u.login) {
                Prefs.set("active_name", u.name);
                Prefs.set("active_avatar", u.face);
            }
        } catch (Throwable ignored) {
        }
        try {
            Accounts.rememberCurrent();
        } catch (Throwable ignored) {
        }
    }

    /** 当前是否已经是登录态（扫码确认后拿来做兜底判断）。 */
    public static boolean loginNow() {
        try {
            Models.User u = nav();
            if (u != null && u.login) {
                try {
                    Accounts.rememberCurrent();
                } catch (Throwable ignored) {
                }
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** 从 URL 查询串里取一个参数（已做 URL 解码）。 */
    private static String queryParam(String url, String name) {
        if (url == null || url.isEmpty()) return "";
        int q = url.indexOf('?');
        if (q < 0) return "";
        String qs = url.substring(q + 1);
        for (String kv : qs.split("&")) {
            int eq = kv.indexOf('=');
            if (eq <= 0) continue;
            if (!kv.substring(0, eq).equals(name)) continue;
            return Net.dec(kv.substring(eq + 1));
        }
        return "";
    }

    /** 服务端注销当前 Cookie，再清本地会话；网络失败也一定清本地。 */
    public static void logout() {
        try {
            if (!Prefs.get("SESSDATA").isEmpty()) {
                String q = "biliCSRF=" + Net.safe(Prefs.get("bili_jct"));
                Net.postForm("https://passport.bilibili.com/login/exit/v2", q);
            }
        } catch (Throwable ignored) {
        } finally {
            Net.logout();
            Prefs.set("active_name", "");
            Prefs.set("active_avatar", "");
        }
    }

    /** 登录态自检：有 Cookie 但 nav 未登录 = 已失效。 */
    public static int sessionState() {
        if (Prefs.get("SESSDATA").isEmpty()) return 0;
        try {
            Models.User u = nav();
            return u.login ? 2 : 1;
        } catch (Throwable t) {
            return 3;
        }
    }

    /** 导出当前登录信息，格式与账号 JSON 互认，可直接粘贴到另一台设备。 */
    public static String loginInfo() {
        StringBuilder sb = new StringBuilder();
        sb.append("SESSDATA=").append(Net.safe(Prefs.get("SESSDATA")));
        sb.append("; bili_jct=").append(Net.safe(Prefs.get("bili_jct")));
        sb.append("; DedeUserID=").append(Net.safe(Prefs.get("DedeUserID")));
        String b3 = Net.safe(Prefs.get("buvid3"));
        if (!b3.isEmpty()) sb.append("; buvid3=").append(b3);
        String b4 = Net.safe(Prefs.get("buvid4"));
        if (!b4.isEmpty()) sb.append("; buvid4=").append(b4);
        String rt = Prefs.get("refresh_token");
        if (!rt.isEmpty()) sb.append("\nrefresh_token=").append(rt);
        return sb.toString();
    }

    public static String tvCodeText(int code) {        switch (code) {
            case 86101: return "已扫码，请在手机上点确认";
            case 86090: return "已扫码，请在手机上点确认";
            case 86038: return "二维码已失效，请刷新";
            case 86039: return "等待手机端扫码";
            case -101: return "账号未登录";
            default: return "登录状态异常（" + code + "）";
        }
    }

    /** 网页扫码的状态文案（86101 在这里是「还没扫」，与 TV 码相反）。 */
    public static String webQrText(int code) {
        switch (code) {
            case 86101: return "等待手机扫码";
            case 86090: return "已扫码，请在手机上点确认";
            case 86038: return "二维码已失效，请刷新";
            case -101: return "账号未登录";
            case -4: return "登录信息不完整，重扫一次";
            default: return "登录状态异常（" + code + "）";
        }
    }

    /* ================= 以下为 2.0 扩充：直播 / 收藏 / 追番 / 关注 / 消息 / 私信 ================= */

    /** 入站必刷。 */
    /** 投票详情（动态里的投票卡片）。 */
    public static JSONObject vote(long id) throws IOException {
        Net.ensureDevice();
        JSONObject d = data(Net.get(Net.API + "/x/vote/vote_info?vote_id=" + id));
        return d.optJSONObject("vote_info");
    }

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
        // 旧接口 second/getUserRecommend 现在稳定 -352，改用仍在服务的 room/v1 推荐位
        String[] urls = {
                "https://api.live.bilibili.com/room/v1/room/get_user_recommend?page=" + page + "&page_size=24",
                "https://api.live.bilibili.com/xlive/web-interface/v1/second/getUserRecommend?platform=web&page=" + page
        };
        JSONArray list = null;
        String err = "推荐直播不可用";
        for (String u : urls) {
            try {
                JSONObject one = Net.get(Net.sign(u), h);
                list = rows(one);
                if (list != null) break;
                err = Net.codeMessage(one.optInt("code", -1));
            } catch (Throwable t) {
                err = t.getMessage();
            }
        }
        List<Models.Item> out = new ArrayList<>();
        if (list == null) throw new IOException(err);
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.id = o.optLong("roomid", 0);
            it.title = plain(o.optString("title", ""));
            it.sub = plain(o.optString("uname", "")) + " · " + o.optString("online", "0") + "人气 · "
                    + plain(o.optString("area_name", o.optString("areaName", "")));
            it.cover = url(o.optString("cover", o.optString("system_cover",
                    o.optString("user_cover", ""))));
            it.live = true;
            if (it.id > 0) out.add(it);
        }
        return out;
    }

    /** 直播接口既可能把列表放在 data 数组里（room/v1），也可能放在 data.list 里。 */
    private static JSONArray rows(JSONObject r) {
        JSONArray a = r.optJSONArray("data");
        if (a != null) return a;
        JSONObject d = r.optJSONObject("data");
        return d == null ? null : d.optJSONArray("list");
    }

    /** 直播分区列表：parentId 0 走推荐，其余走分区房间列表（人气/最新排序）。 */
    public static List<Models.Item> liveArea(int parentId, String sortType, int page) throws IOException {
        if (parentId <= 0) return liveList(page);
        Net.ensureDevice();
        java.util.Map<String, String> h = new java.util.LinkedHashMap<>();
        h.put("Referer", "https://live.bilibili.com/");
        h.put("Origin", "https://live.bilibili.com");
        String[] urls = {
                "https://api.live.bilibili.com/room/v1/area/getRoomList?parent_area_id=" + parentId
                        + "&area_id=0&sort_type=" + ("new".equals(sortType) ? "live_time" : "online")
                        + "&page=" + page + "&page_size=24",
                "https://api.live.bilibili.com/xlive/web-interface/v1/second/getList?platform=web"
                        + "&parent_area_id=" + parentId + "&area_id=0&sort_type=" + sortType
                        + "&page=" + page + "&page_size=24"
        };
        JSONArray list = null;
        String err = "分区列表不可用";
        for (String u : urls) {
            try {
                JSONArray got = rows(Net.get(Net.sign(u), h));
                if (got != null) {
                    list = got;
                    break;
                }
            } catch (Throwable t) {
                err = t.getMessage();
            }
        }
        List<Models.Item> out = new ArrayList<>();
        if (list == null) throw new IOException(err);
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.id = o.optLong("roomid", 0);
            it.title = plain(o.optString("title", ""));
            it.sub = plain(o.optString("uname", "")) + " · " + o.optString("online", "0") + "人气";
            it.cover = url(o.optString("cover", o.optString("system_cover",
                    o.optString("user_cover", ""))));
            it.live = true;
            if (it.id > 0) out.add(it);
        }
        return out;
    }

    /**
     * 关注的主播正在直播的列表。
     * 旧的 feed/getFollowList、relation/feed/get_list 都已下线（404 / 1000003），
     * 现在的路子是：翻自己的关注列表拿 mid，再用 Room/get_status_info_by_uids 批量查开播状态。
     */
    public static List<Models.Item> followLive(int page) throws IOException {
        Net.ensureDevice();
        long me = Prefs.getLong("DedeUserID", 0);
        if (me <= 0) throw new IOException("先登录再看关注主播");
        Map<String, String> fh = new java.util.LinkedHashMap<>();
        fh.put("Referer", "https://space.bilibili.com/" + me + "/fans/follow");
        JSONObject fr = Net.get(Net.API + "/x/relation/followings?vmid=" + me
                + "&pn=" + Math.max(1, page) + "&ps=50&order=desc", fh);
        JSONObject fd = fr.optJSONObject("data");
        JSONArray list = fd == null ? null : fd.optJSONArray("list");
        if (list == null || list.length() == 0) return new ArrayList<>();
        java.util.List<Long> uids = new ArrayList<>();
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            long mid = o.optLong("mid", 0);
            if (mid > 0) uids.add(mid);
        }
        if (uids.isEmpty()) return new ArrayList<>();
        Map<String, String> h = new java.util.LinkedHashMap<>();
        h.put("Referer", "https://live.bilibili.com/");
        h.put("Origin", "https://live.bilibili.com");
        List<Models.Item> out = new ArrayList<>();
        for (int from = 0; from < uids.size(); from += 40) {
            StringBuilder sb = new StringBuilder();
            for (int i = from; i < Math.min(uids.size(), from + 40); i++) {
                if (sb.length() > 0) sb.append('&');
                sb.append("uids[]=").append(uids.get(i));
            }
            JSONObject r;
            try {
                r = Net.get("https://api.live.bilibili.com/room/v1/Room/get_status_info_by_uids?" + sb, h);
            } catch (Throwable ignored) {
                continue;
            }
            JSONObject d = r.optJSONObject("data");
            if (d == null) continue;
            JSONArray keys = d.names();
            if (keys == null) continue;
            for (int i = 0; i < keys.length(); i++) {
                JSONObject o = d.optJSONObject(keys.optString(i));
                if (o == null) continue;
                if (o.optInt("live_status", 0) != 1) continue;
                Models.Item it = new Models.Item();
                it.id = o.optLong("room_id", 0);
                if (it.id <= 0) it.id = o.optLong("short_id", 0);
                it.title = plain(o.optString("title", ""));
                String uname = plain(o.optString("uname", ""));
                String area = plain(o.optString("area_v2_name", ""));
                it.sub = uname + (area.isEmpty() ? "" : " · " + area);
                it.cover = url(o.optString("cover_from_user", o.optString("keyframe", "")));
                it.count = o.optInt("online", 0);
                it.live = true;
                if (it.id > 0) out.add(it);
            }
        }
        if (out.isEmpty() && page <= 1) return out;
        return out;
    }

    /** 直播间播放地址（H5 m3u8，MediaPlayer 可直接播）。 */
    /** 收藏夹列表（含默认收藏夹）。 */
    /** 视频章节（view_points），返回 {名称, 起始秒}；没有章节给空表。 */
    public static List<String[]> playerChapters(long aid, long cid) throws IOException {
        JSONObject d = data(Net.get(Net.sign(Net.API + "/x/player/wbi/v2?aid=" + aid
                + "&cid=" + cid)));
        List<String[]> out = new ArrayList<>();
        JSONObject vp = d.optJSONObject("view_points");
        if (vp == null) return out;
        JSONArray list = vp.optJSONArray("view_points");
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            String name = plain(o.optString("content", ""));
            if (name.isEmpty()) name = "第" + (i + 1) + "章";
            out.add(new String[]{name, String.valueOf(o.optInt("from", 0))});
        }
        return out;
    }

    public static List<Models.Item> favoriteFolders(long mid) throws IOException {
        JSONObject r = Net.get(Net.API + "/x/v3/fav/folder/created/list-all?up_mid=" + mid);
        List<Models.Item> out = new ArrayList<>();
        JSONArray list = data(r).optJSONArray("list");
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
        return favoriteVideos(mediaId, pn, "");
    }

    /** 收藏夹内容，keyword 非空时只回含该关键词的条目。 */
    public static List<Models.Video> favoriteVideos(long mediaId, int pn, String keyword) throws IOException {
        return favoriteVideos(mediaId, pn, keyword, "mtime");
    }

    /** order：mtime 收藏时间 / view 播放最多 / pubtime 投稿时间。 */
    public static List<Models.Video> favoriteVideos(long mediaId, int pn, String keyword,
                                                    String order) throws IOException {
        if (keyword == null) keyword = "";
        if (order == null || order.isEmpty()) order = "mtime";
        JSONObject r = Net.get(Net.API + "/x/v3/fav/resource/list?media_id=" + mediaId
                + "&pn=" + pn + "&ps=20&platform=web&keyword=" + Net.enc(keyword)
                + "&order=" + Net.enc(order) + "&type=0&tid=0");
        List<Models.Video> out = new ArrayList<>();
        JSONArray medias = data(r).optJSONArray("medias");
        if (medias == null) return out;
        for (int i = 0; i < medias.length(); i++) {
            JSONObject m = medias.optJSONObject(i);
            if (m == null) continue;
            if (m.optInt("type", 2) != 2) continue;
            Models.Video v = new Models.Video();
            v.bvid = m.optString("bvid", "");
            if (v.bvid.isEmpty()) {
                String link = m.optString("link", "");
                int k = link.indexOf("/video/");
                if (k >= 0) {
                    String rest = link.substring(k + 7);
                    int cut = rest.indexOf('/');
                    if (cut < 0) { cut = rest.indexOf('?'); }
                    String got = (cut < 0 ? rest : rest.substring(0, cut)).trim();
                    if (got.startsWith("BV")) v.bvid = got;
                }
            }
            v.aid = m.optLong("id", 0);
            v.title = plain(m.optString("title", ""));
            v.cover = url(m.optString("cover", ""));
            v.owner = plain(m.optJSONObject("upper") == null ? "" : m.optJSONObject("upper").optString("name", ""));
            v.mid = m.optJSONObject("upper") == null ? 0 : m.optJSONObject("upper").optLong("mid", 0);
            v.duration = m.optInt("duration", 0);
            JSONObject cnt = m.optJSONObject("cnt_info");
            if (cnt != null) v.view = cnt.optLong("play", 0);
            if (v.bvid.isEmpty() && v.aid > 0) v.bvid = "av" + v.aid;
            if (!v.bvid.isEmpty()) out.add(v);
        }
        return out;
    }

    /** 直播间在线榜（高能榜），page 从 1 开始，一页 20。 */
    public static List<Models.Item> liveOnlineRank(long anchorUid, long roomId, int page)
            throws IOException {
        String u = "https://api.live.bilibili.com/xlive/general-interface/v1/rank/getOnlineGoldRank"
                + "?ruid=" + anchorUid + "&roomId=" + roomId + "&page=" + page + "&pageSize=20";
        JSONObject r = Net.get(u, Net.baseHeaders("https://live.bilibili.com/"));
        JSONObject d = r.optJSONObject("data");
        if (d == null) throw new IOException(Net.codeMessage(r.optInt("code", -1)));
        JSONArray arr = d.optJSONArray("OnlineRankItem");
        List<Models.Item> out = new ArrayList<>();
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.id = o.optLong("uid", 0);
            it.title = plain(o.optString("name", "用户 " + it.id));
            it.cover = url(o.optString("face", ""));
            it.count = o.optInt("userRank", i + 1);
            long score = o.optLong("score", 0);
            int wealth = o.optInt("wealth_level", 0);
            int guard = o.optInt("guard_level", 0);
            it.sub = "贡献 " + Ui.num(score)
                    + (wealth > 0 ? " · 财富 Lv" + wealth : "")
                    + (guard > 0 ? " · 舰长" + guard : "");
            it.key = "liverank";
            out.add(it);
        }
        return out;
    }

    /** 粉丝勋章墙，一页 20 枚。 */
    public static List<Models.Item> medals(int page) throws IOException {
        String u = "https://api.live.bilibili.com/xlive/app-ucenter/v1/fansMedal/panel?page="
                + page + "&page_size=20";
        JSONObject r = Net.get(u, Net.baseHeaders("https://live.bilibili.com/"));
        JSONObject d = r.optJSONObject("data");
        if (d == null) throw new IOException(Net.codeMessage(r.optInt("code", -1)));
        JSONArray list = d.optJSONArray("list");
        List<Models.Item> out = new ArrayList<>();
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject row = list.optJSONObject(i);
            JSONObject m = row == null ? null : row.optJSONObject("medal");
            if (m == null) continue;
            Models.Item it = new Models.Item();
            it.id = m.optLong("target_id", 0);
            it.title = plain(m.optString("medal_name", "勋章"));
            it.count = m.optInt("level", 0);
            long intimacy = m.optLong("intimacy", 0);
            long next = m.optLong("next_intimacy", 0);
            long today = m.optLong("today_feed", 0);
            long limit = m.optLong("day_limit", 0);
            String up = plain(m.optString("target_name", ""));
            it.sub = "Lv" + it.count + " · " + Ui.num(intimacy)
                    + (next > 0 ? " / " + Ui.num(next) : "")
                    + (limit > 0 ? " · 今日 " + today + "/" + limit : "")
                    + (up.isEmpty() ? "" : " · " + up);
            it.live = m.optInt("is_light", 0) == 1;
            it.extra = (int) Math.min(Integer.MAX_VALUE, intimacy);
            it.cover = url(m.optString("target_face", ""));
            it.key = "medal";
            out.add(it);
        }
        return out;
    }

    /** UP 主充电榜（月榜），返回 {总额, 人数, 条目...}；未开通返回空。 */
    public static List<Models.Item> electricRank(long mid) throws IOException {
        String u = "https://api.bilibili.com/x/ugcpay-rank/elec/month/up?up_mid=" + mid;
        JSONObject r = Net.get(u, Net.baseHeaders("https://www.bilibili.com/"));
        JSONObject d = r.optJSONObject("data");
        if (d == null) throw new IOException(Net.codeMessage(r.optInt("code", -1)));
        JSONArray list = d.optJSONArray("list");
        List<Models.Item> out = new ArrayList<>();
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.id = o.optLong("mid", 0);
            it.title = plain(o.optString("uname", "用户 " + it.id));
            it.cover = url(o.optString("avatar", ""));
            it.count = o.optInt("rank", i + 1);
            int trend = o.optInt("trend_type", 0);
            it.sub = "第 " + it.count + " 名" + (trend > 0 ? " · ↑" + trend : (trend < 0 ? " · ↓" + (-trend) : ""));
            String msg = plain(o.optString("message", ""));
            if (!msg.isEmpty()) it.sub += " · " + msg;
            it.key = "electric";
            out.add(it);
        }
        return out;
    }

    /** 充电榜总额与人数，放在标题下面。 */
    public static String[] electricStat(long mid) throws IOException {
        JSONObject r = Net.get(Net.API + "/x/ugcpay-rank/elec/month/up?up_mid=" + mid,
                Net.baseHeaders("https://www.bilibili.com/"));
        JSONObject d = r.optJSONObject("data");
        if (d == null) throw new IOException(Net.codeMessage(r.optInt("code", -1)));
        return new String[]{Ui.num(d.optLong("total", 0)), String.valueOf(d.optInt("count", 0))};
    }

    /** 当前登录账号的 UID，未登录返回 0。 */
    public static long selfUid() {
        return Prefs.getLong("DedeUserID", 0);
    }

    /** AI 视频摘要（需要登录）。接口要求 WBI 签名，失败就抛给界面提示。 */

    /* ---------------- 专栏 ---------------- */

    /** 把专栏接口返回的一条转成通用 Item，空间列表与排行榜共用。 */
    private static Models.Item articleItem(JSONObject o) {
        Models.Item it = new Models.Item();
        it.id = o.optLong("id", 0);
        it.title = plain(o.optString("title", ""));
        it.cover = url(o.optString("banner_url", ""));
        it.key = "article";
        JSONObject category = o.optJSONObject("category");
        it.extra = category == null ? 0 : category.optInt("id", 0);
        JSONObject stats = o.optJSONObject("stats");
        long view = stats == null ? 0 : stats.optLong("view", 0);
        long like = stats == null ? 0 : stats.optLong("like", 0);
        long reply = stats == null ? 0 : stats.optLong("reply", 0);
        it.sub = Ui.num(view) + " 阅读 · " + Ui.num(like) + " 赞" +
                (reply > 0 ? " · " + Ui.num(reply) + " 评论" : "");
        it.count = (int) view;
        JSONObject author = o.optJSONObject("author");
        if (author != null) {
            it.user = false;
            if (it.sub.isEmpty()) it.sub = plain(author.optString("name", ""));
        }
        return it;
    }

    /** UP 主空间专栏列表（公开老接口，不需要 WBI）。 */
    public static List<Models.Item> spaceArticles(long mid, int page) throws IOException {
        String u = Net.API + "/x/space/article?mid=" + mid + "&pn=" + page + "&ps=20&sort=publish_time";
        JSONObject d = data(Net.get(u));
        List<Models.Item> out = new ArrayList<>();
        JSONArray arr = d.optJSONArray("articles");
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null) out.add(articleItem(o));
        }
        return out;
    }

    /** 专栏排行榜（公开接口，一次给一页热门专栏）。 */
    public static List<Models.Item> articleRank() throws IOException {
        JSONObject r = Net.get(Net.API + "/x/article/rank/list");
        if (r.optInt("code", -1) != 0) throw new IOException(Net.codeMessage(r.optInt("code")));
        JSONArray arr = r.optJSONArray("data");
        List<Models.Item> out = new ArrayList<>();
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null) out.add(articleItem(o));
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
            out.add(dy);
        }
        return out;
    }

    /** 某个用户（UP 主）单独的动态列表，带游标；失败时 code 非 0 由调用方回落。 */
    public static Models.DynamicPage dynamicSpace(long mid, String offset) throws IOException {
        Models.DynamicPage page = new Models.DynamicPage();
        String base = Net.API + "/x/polymer/web-dynamic/v1/feed/space?host_mid=" + mid
                + "&timezone_offset=-480&platform=web&features=itemOpusStyle";
        if (offset != null && !offset.isEmpty()) base = base + "&offset=" + offset;
        JSONObject r;
        try {
            r = Net.get(Net.sign(base));
        } catch (IOException e) {
            page.code = -1;
            return page;
        }
        page.code = r.optInt("code", 0);
        JSONObject d = r.optJSONObject("data");
        if (d == null) return page;
        JSONArray items = d.optJSONArray("items");
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject o = items.optJSONObject(i);
            if (o == null) continue;
            Models.Dynamic dy = parseDynamic(o);
            if (dy != null) page.items.add(dy);
        }
        page.offset = d.optString("offset", "");
        page.more = d.optBoolean("has_more", false);
        return page;
    }

    /** 关注动态流，游标翻页（offset 为空取第一页）。 */
    public static Models.DynamicPage dynamicFeedPage(String offset) throws IOException {
        return dynamicFeedPage(offset, "all");
    }

    /** type：all 全部、video 视频、article 专栏、draw 图文。 */
    public static Models.DynamicPage dynamicFeedPage(String offset, String type) throws IOException {
        Models.DynamicPage page = new Models.DynamicPage();
        String u = Net.API + "/x/polymer/web-dynamic/v1/feed/all?type="
                + (type == null || type.isEmpty() ? "all" : type)
                + "&timezone_offset=-480&platform=web&features=itemOpusStyle";
        if (offset != null && !offset.isEmpty()) u = u + "&offset=" + offset;
        JSONObject r = Net.get(Net.sign(u));
        page.code = r.optInt("code", 0);
        JSONObject d = r.optJSONObject("data");
        if (d == null) return page;
        JSONArray items = d.optJSONArray("items");
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject o = items.optJSONObject(i);
            if (o == null) continue;
            Models.Dynamic dy = parseDynamic(o);
            if (dy != null) page.items.add(dy);
        }
        page.offset = d.optString("offset", "");
        page.more = d.optBoolean("has_more", false);
        return page;
    }

    /** 回落：从关注动态流里筛出某个用户发的动态（覆盖接口受限时）。 */
    public static List<Models.Dynamic> dynamicOfUser(long mid, int maxPage) throws IOException {
        List<Models.Dynamic> out = new ArrayList<>();
        for (int p = 1; p <= maxPage; p++) {
            List<Models.Dynamic> feed = dynamicFeed(p);
            for (Models.Dynamic d : feed) if (d.mid == mid) out.add(d);
            if (feed.isEmpty()) break;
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
        JSONObject vote = major == null ? null : major.optJSONObject("vote");
        if (vote != null) {
            dy.voteId = vote.optLong("vote_id", 0);
            dy.voteTitle = plain(vote.optString("desc", vote.optString("title", "")));
            if (dy.text.isEmpty()) dy.text = "投票：" + dy.voteTitle;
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
            String url = Net.API + "/x/dynamic/feed/create/dyn?csrf=" + Net.enc(Net.safe(Prefs.get("bili_jct")));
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

    /** 当前登录的 mid：优先 active_mid，退回 cookie 里的 DedeUserID。 */
    private static long selfMid() {
        long me = 0;
        try {
            me = Long.parseLong(Prefs.get("active_mid", "0"));
        } catch (Throwable ignored) {
        }
        if (me <= 0) {
            try {
                me = Long.parseLong(Prefs.get("DedeUserID", "0"));
            } catch (Throwable ignored) {
            }
        }
        return me;
    }

    /** 与某人的私信历史（必须带 self_uid，否则接口只回一半或直接报参数错误）。 */
    public static List<Models.Msg> chatHistory(long talker) throws IOException {
        long me = selfMid();
        String u = "https://api.vc.bilibili.com/svr_sync/v1/svr_sync/fetch_session_msgs"
                + "?session_type=1&talker_id=" + talker + "&self_uid=" + me
                + "&size=40&mob_web=1";
        JSONObject r = Net.get(u, Net.baseHeaders("https://message.bilibili.com/"));
        int code = r.optInt("code", -1);
        if (code != 0) throw new IOException(Net.codeMessage(code));
        JSONObject d = r.optJSONObject("data");
        List<Models.Msg> out = new ArrayList<>();
        JSONArray msgs = d == null ? null : d.optJSONArray("messages");
        for (int i = 0; msgs != null && i < msgs.length(); i++) {
            JSONObject o = msgs.optJSONObject(i);
            if (o == null) continue;
            Models.Msg m = new Models.Msg();
            m.sender = o.optLong("sender_uid", 0);
            m.type = o.optInt("msg_type", 1);
            m.ts = o.optLong("timestamp", 0);
            m.mine = me > 0 && m.sender == me;
            String raw = o.optString("content", "");
            try {
                JSONObject cj = new JSONObject(raw);
                switch (m.type) {
                    case 2:
                        m.img = url(cj.optString("url", ""));
                        break;
                    case 7: {
                        String emo = url(cj.optString("url", ""));
                        if (emo.isEmpty()) m.text = "[表情]";
                        else m.img = emo;
                        break;
                    }
                    case 6: {
                        String t = plain(cj.optString("title", ""));
                        if (t.isEmpty()) t = plain(cj.optString("content", ""));
                        m.text = t.isEmpty() ? "[分享]" : "[分享] " + t;
                        break;
                    }
                    case 12:
                    case 13:
                        m.text = "[消息已撤回]";
                        break;
                    default:
                        m.text = plain(cj.optString("content", raw));
                        break;
                }
            } catch (Throwable t) {
                m.text = raw.startsWith("{") ? "[消息]" : raw;
            }
            out.add(m);
        }
        return out;
    }

    /** 私信设备号：服务端按它做去重，必须固定，不能每条消息换新的。 */
    private static String imDev() {
        String d = Prefs.get("im_dev");
        if (d.length() != 16) {
            d = UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase(java.util.Locale.ROOT);
            Prefs.set("im_dev", d);
        }
        return d;
    }

    public static void sendChat(long talker, int type, String content) throws IOException {
        if (!Net.logged()) throw new IOException("请先登录");
        long me = selfMid();
        if (me <= 0) throw new IOException("读不到账号，重新登录");
        String body = "msg[dev_id]=" + imDev()
                + "&msg[msg_type]=" + type
                + "&msg[content]=" + Net.enc(content)
                + "&msg[receiver_type]=1"
                + "&msg[sender_uid]=" + me
                + "&msg[receiver_id]=" + talker
                + "&msg[timestamp]=" + (System.currentTimeMillis() / 1000)
                + "&csrf=" + Net.enc(Net.safe(Prefs.get("bili_jct")));
        JSONObject r = Net.postForm("https://api.vc.bilibili.com/web_im/v1/web_im/send_msg", body,
                Net.baseHeaders("https://message.bilibili.com/"));
        if (r.optInt("code", -1) != 0) throw new IOException(r.optString("message", "发送失败"));
    }

    /** 删除单条观看历史（kid 与 aid 都带上，兼容不同接口版本）。 */
    public static void delHistory(long aid) throws IOException {
        String csrf = Prefs.get("bili_jct", "");
        JSONObject r = Net.postQuery(Net.API + "/x/v2/history/del?aid=" + aid
                + "&kid=" + aid + "&csrf=" + csrf);
        check(r);
    }

    /** 清空全部观看历史。 */
    public static void clearHistory() throws IOException {
        String csrf = Prefs.get("bili_jct", "");
        JSONObject r = Net.postQuery(Net.API + "/x/v2/history/clear?csrf=" + csrf);
        check(r);
    }

    /** 稍后再看。 */
    public static List<Models.Video> watchLater() throws IOException {
        JSONObject r = Net.get(Net.API + "/x/v2/history/toview");
        List<Models.Video> out = new ArrayList<>();
        JSONArray list = data(r).optJSONArray("list");
        if (list == null) return out;
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Video v = parseVideo(o);
            v.playProgress = o.optLong("progress", 0);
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
        JSONArray list = data(r).optJSONArray("list");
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
        java.util.Collections.sort(out, (a, b) -> tagRank(a.id) - tagRank(b.id));
        return out;
    }

    private static int tagRank(long tagid) {
        if (tagid == -10) return 0;
        if (tagid == 0) return 1;
        return 2;
    }

    /** 某个分组成员（tagid=0 是默认分组，-10 是特别关注）。 */
    public static List<Models.Item> tagMembers(long tagid, int pn) throws IOException {
        JSONObject r = Net.get(Net.API + "/x/relation/tag?tagid=" + tagid
                + "&pn=" + pn + "&ps=20");
        int code = r.optInt("code", -1);
        if (code != 0) throw new IOException(Net.codeMessage(code));
        // 这个接口的 data 直接是成员数组（不是 {list:[...]}）；老代码按对象读，
        // 每次都解析失败退到 followings，而 followings 的 tagid 参数 B 站早已忽略，
        // 于是每个分组点进去都是「全部关注」。这里两种形状都认。
        JSONArray arr = r.optJSONArray("data");
        if (arr == null) {
            JSONObject d = r.optJSONObject("data");
            arr = d == null ? null : d.optJSONArray("list");
        }
        return usersOf(arr);
    }

    /** 批量把用户放进某个分组（B 站这个接口是覆盖式：只保留传入的组）。 */
    public static void setTagsFor(String fids, String tagids) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        String v = tagids == null || tagids.isEmpty() ? "0" : tagids;
        ok(Net.postQuery(Net.API + "/x/relation/tags/addUsers?fids=" + Net.enc(fids)
                + "&tagids=" + Net.enc(v) + "&csrf=" + csrf));
    }

    /** 逐个把用户从某组移出，保留其它分组；返回成功人数。 */
    public static int removeFromTag(java.util.List<Long> mids, long tagid) {
        int ok = 0;
        for (long mid : mids) {
            try {
                List<Long> cur = upTags(mid);
                StringBuilder sb = new StringBuilder();
                for (long t : cur) {
                    if (t == tagid || t == 0) continue;
                    if (sb.length() > 0) sb.append(',');
                    sb.append(t);
                }
                setTagsFor(String.valueOf(mid), sb.toString());
                ok++;
            } catch (Throwable ignored) {
            }
        }
        return ok;
    }

    /** 逐个把用户加进某组，保留原有分组；返回成功人数。 */
    public static int addToTag(java.util.List<Long> mids, long tagid) {
        int ok = 0;
        for (long mid : mids) {
            try {
                List<Long> cur = upTags(mid);
                StringBuilder sb = new StringBuilder();
                for (long t : cur) {
                    if (t == tagid || t == 0) continue;
                    if (sb.length() > 0) sb.append(',');
                    sb.append(t);
                }
                if (sb.length() > 0) sb.append(',');
                sb.append(tagid);
                setTagsFor(String.valueOf(mid), sb.toString());
                ok++;
            } catch (Throwable ignored) {
            }
        }
        return ok;
    }

    private static void ok(JSONObject r) throws IOException {
        int code = r.optInt("code", -1);
        if (code != 0) throw new IOException(Net.codeMessage(code));
    }

    /** 新建分组，返回 tagid。 */
    public static long createTag(String name) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        JSONObject r = Net.postQuery(Net.API + "/x/relation/tag/create?tag=" + Net.enc(name)
                + "&csrf=" + csrf);
        ok(r);
        JSONObject d = r.optJSONObject("data");
        return d == null ? 0 : d.optLong("tagid", 0);
    }

    /** 改分组名（只对自定义分组有效）。 */
    public static void renameTag(long tagid, String name) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        ok(Net.postQuery(Net.API + "/x/relation/tag/update?tagid=" + tagid
                + "&name=" + Net.enc(name) + "&csrf=" + csrf));
    }

    /** 删分组（只对自定义分组有效，组内关注会退回默认分组）。 */
    public static void deleteTag(long tagid) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        ok(Net.postQuery(Net.API + "/x/relation/tag/del?tagid=" + tagid + "&csrf=" + csrf));
    }

    /** 某个人当前在哪些分组里。 */
    public static List<Long> upTags(long mid) throws IOException {
        JSONObject r = Net.get(Net.API + "/x/relation?fid=" + mid);
        List<Long> out = new ArrayList<>();
        JSONArray tags = data(r).optJSONArray("tag");
        for (int i = 0; tags != null && i < tags.length(); i++) out.add(tags.optLong(i, 0));
        return out;
    }

    /** 设置某个人所在分组（会整体覆盖；空表示退回默认分组）。 */
    public static void setTags(long mid, String tagids) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        String v = tagids == null || tagids.isEmpty() ? "0" : tagids;
        ok(Net.postQuery(Net.API + "/x/relation/tags/addUsers?fids=" + mid
                + "&tagids=" + Net.enc(v) + "&csrf=" + csrf));
    }

    /** 关注列表。 */
    public static List<Models.Item> followings(long mid, int pn) throws IOException {
        return followings(mid, pn, 0);
    }

    public static List<Models.Item> followings(long mid, int pn, long tagid) throws IOException {
        JSONObject r = Net.get(Net.API + "/x/relation/followings?vmid=" + mid + "&pn=" + pn + "&ps=20&order=desc"
                + (tagid != 0 ? "&tagid=" + tagid : ""));
        return usersOf(data(r).optJSONArray("list"));
    }

    /** UP 主投稿。 */
    public static List<Models.Video> userVideos(long mid, int pn) throws IOException {
        return userVideos(mid, pn, "pubdate");
    }

    /** order：pubdate 最新 / click 播放多 / stow 收藏多。 */
    public static List<Models.Video> userVideos(long mid, int pn, String order) throws IOException {
        Net.ensureDevice();
        if (order == null || order.isEmpty()) order = "pubdate";
        String u = Net.API + "/x/space/wbi/arc/search?mid=" + mid + "&ps=20&pn=" + pn
                + "&order=" + order + "&index=0&order_avoided=true";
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

    /** 每日经验任务完成情况。 */
    public static final class ExpTask {
        public boolean login, watch, coins, share, email, tel;

        public int count() {
            int n = 0;
            if (login) n++;
            if (watch) n++;
            if (coins) n++;
            if (share) n++;
            if (email) n++;
            if (tel) n++;
            return n;
        }

        public String text() {
            return "登录 " + mark(login) + "   观看 " + mark(watch) + "   投币 " + mark(coins)
                    + "\n分享 " + mark(share) + "   邮箱 " + mark(email) + "   手机 " + mark(tel);
        }

        private String mark(boolean b) {
            return b ? "✔" : "○";
        }
    }

    /** 模拟观看若干秒，用于完成“观看”经验任务（best effort，失败不抛）。 */
    public static void watchExp(long aid, long cid) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        long start = System.currentTimeMillis() / 1000L;
        JSONObject last = null;
        for (int i = 0; i < 3; i++) {
            String body = "aid=" + aid + "&cid=" + cid + "&played_time=" + (i * 3)
                    + "&realtime=" + (i * 3) + "&start_ts=" + start
                    + "&type=3&sub_type=0&dt=2&play_type=0&csrf=" + csrf;
            last = Net.postForm("https://api.bilibili.com/x/click-interface/web/heartbeat", body);
            try {
                Thread.sleep(1200);
            } catch (Throwable ignored) {
            }
        }
        int code = last == null ? -1 : last.optInt("code", -1);
        if (code != 0) throw new IOException(Net.codeMessage(code));
    }

    /** 上报观看进度（跨端同步历史与「上次看到」）。隐私模式下不调用。 */
    public static void reportProgress(long aid, long cid, long playedSec, long totalSec) {
        try {
            if (aid <= 0 || cid <= 0 || !Net.logged()) return;
            String csrf = Net.safe(Prefs.get("bili_jct"));
            long start = System.currentTimeMillis() / 1000L - Math.max(0, playedSec);
            String body = "aid=" + aid + "&cid=" + cid
                    + "&played_time=" + Math.max(0, playedSec)
                    + "&realtime=" + Math.max(0, playedSec)
                    + "&start_ts=" + start
                    + "&type=3&sub_type=0&dt=2&play_type=0"
                    + (totalSec > 0 ? "&video_duration=" + totalSec : "")
                    + "&csrf=" + csrf;
            Net.postForm("https://api.bilibili.com/x/click-interface/web/heartbeat", body);
        } catch (Throwable ignored) {
        }
    }

    /** 视频 AI 总结（需要登录 + wbi）。读不到就返回空串。 */
    public static String aiSummary(long aid, long cid, long upMid) throws IOException {
        JSONObject r = Net.get(Net.sign(Net.API + "/x/web-interface/view/conclusion/get?aid="
                + aid + "&cid=" + cid + "&up_mid=" + upMid));
        JSONObject d = r.optJSONObject("data");
        if (d == null) return "";
        JSONObject mr = d.optJSONObject("model_result");
        if (mr == null) mr = d.optJSONObject("result");
        String sum = "";
        if (mr != null) {
            sum = mr.optString("summary", "");
            if (sum.isEmpty()) {
                JSONArray arr = mr.optJSONArray("summary");
                if (arr != null) {
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < arr.length(); i++) {
                        String it = arr.optString(i, "");
                        if (it.isEmpty()) continue;
                        if (sb.length() > 0) sb.append("\n");
                        sb.append(it);
                    }
                    sum = sb.toString();
                }
            }
        }
        if (sum.isEmpty()) sum = d.optString("summary", "");
        return plain(sum);
    }

    /** 删除自己发的评论。 */
    public static void delReply(long oid, long rpid) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        if (csrf.isEmpty()) throw new IOException("缺少 csrf，请重新登录");
        JSONObject r = Net.postForm(Net.API + "/x/v2/reply/del",
                "oid=" + oid + "&type=1&rpid=" + rpid + "&csrf=" + csrf);
        check(r);
    }

    /** 领每日经验（幂等：领过再调不会再给），返回各任务完成情况。 */
    public static ExpTask expReward() throws IOException {
        JSONObject r = Net.get(Net.API + "/x/member/web/exp/reward?web_location=333.33&_t="
                + System.currentTimeMillis());
        ok(r);
        ExpTask t = new ExpTask();
        JSONObject d = r.optJSONObject("data");
        if (d == null) {
            t.login = true;
            return t;
        }
        t.login = d.optBoolean("login", false);
        t.watch = d.optBoolean("watch", false);
        t.coins = d.optBoolean("coins", false) || d.optInt("coins", 0) > 0;
        t.share = d.optBoolean("share", false);
        t.email = d.optBoolean("email", false);
        t.tel = d.optBoolean("tel", false);
        return t;
    }

    /** 消息时间：刚刚 / N 分钟前 / N 小时前 / N 天前。 */
    public static String ago(long sec) {
        if (sec <= 0) return "";
        long d = System.currentTimeMillis() / 1000 - sec;
        if (d < 60) return "刚刚";
        if (d < 3600) return (d / 60) + " 分钟前";
        if (d < 86400) return (d / 3600) + " 小时前";
        if (d < 86400L * 30) return (d / 86400) + " 天前";
        return "";
    }

    /** 一页消息 + 下一页游标（B站这几类消息是 cursor 分页，不是页码）。 */
    public static final class MsgPage {
        public final List<Models.Item> items = new ArrayList<>();
        public long id;
        public long time;
        public boolean end = true;
    }

    /** 未读数：0 评论 1 @ 2 点赞 3 系统 4 私信。 */
    public static int[] msgUnread() {
        int[] n = new int[5];
        try {
            JSONObject r = Net.get("https://api.vc.bilibili.com/x/im/web/msgfeed/unread?build=0&mobi_app=web",
                    Net.baseHeaders("https://message.bilibili.com/"));
            JSONObject d = r.optJSONObject("data");
            if (d != null) {
                n[0] = d.optInt("reply", 0);
                n[1] = d.optInt("at", 0);
                n[2] = d.optInt("like", 0);
                n[3] = d.optInt("sys_msg", 0);
            }
        } catch (Throwable t) {
            try {
                JSONObject d = data(Net.get(Net.API + "/x/msgfeed/unread"));
                n[0] = d.optInt("reply", 0);
                n[1] = d.optInt("at", 0);
                n[2] = d.optInt("like", 0);
                n[3] = d.optInt("sys_msg", 0);
            } catch (Throwable ignored) {
            }
        }
        try {
            JSONObject d = data(Net.get("https://api.vc.bilibili.com/session_svr/v1/session_svr/single_unread"
                    + "?unread_type=0&show_unfollow_list=1&show_dustbin=1",
                    Net.baseHeaders("https://message.bilibili.com/")));
            n[4] = d.optInt("follow_unread", 0) + d.optInt("unfollow_unread", 0);
        } catch (Throwable ignored) {
        }
        return n;
    }

    /** 消息列表：reply 回复我的 / at @我 / like 收到的赞 / sys 系统通知。id、time 传 0 取第一页。 */
    public static MsgPage msgFeed(String kind, long id, long time) throws IOException {
        if ("sys".equals(kind)) return sysNotices(id);
        String path;
        String cur = "";
        if ("reply".equals(kind)) {
            path = "/x/msgfeed/reply?platform=web";
            if (id > 0) cur = "&id=" + id + "&reply_time=" + time;
        } else if ("at".equals(kind)) {
            path = "/x/msgfeed/at?platform=web";
            if (id > 0) cur = "&id=" + id + "&at_time=" + time;
        } else {
            path = "/x/msgfeed/like?platform=web";
            if (id > 0) cur = "&id=" + id + "&like_time=" + time;
        }
        JSONObject r = Net.get(Net.API + path + cur + "&_t=" + System.currentTimeMillis());
        MsgPage p = new MsgPage();
        JSONObject d = r.optJSONObject("data");
        if (d == null) return p;
        JSONArray list = d.optJSONArray("items");
        JSONObject total = d.optJSONObject("total");
        if (list == null && total != null) list = total.optJSONArray("items");
        JSONObject c = d.optJSONObject("cursor");
        if (c == null && total != null) c = total.optJSONObject("cursor");
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            JSONObject user = o.optJSONObject("user");
            JSONArray users = o.optJSONArray("users");
            if (user == null && users != null && users.length() > 0) user = users.optJSONObject(0);
            it.title = plain(user == null ? "" : user.optString("nickname", ""));
            it.cover = url(user == null ? "" : user.optString("avatar", ""));
            if (users != null && users.length() > 1) it.title = it.title + " 等 " + users.length() + " 人";
            JSONObject item = o.optJSONObject("item");
            String src = item == null ? "" : plain(item.optString("source_content", ""));
            String ttl = item == null ? "" : plain(item.optString("title", ""));
            if ("like".equals(kind)) {
                String what = item == null ? "" : plain(item.optString("business", ""));
                String base = what.isEmpty() ? "赞了你的内容" : "赞了你的" + what;
                it.sub = (ttl.isEmpty() ? "" : ttl + "\n") + base;
                int cnt = o.optInt("counts", 0);
                if (cnt > 1) it.sub = it.sub + " · 共 " + cnt + " 次";
            } else {
                it.sub = src;
                if (!ttl.isEmpty()) it.sub = ttl + "\n" + it.sub;
            }
            it.key = item == null ? "" : item.optString("uri", "");
            long ts = o.optLong("reply_time", o.optLong("at_time", o.optLong("like_time", 0)));
            it.extra = (int) ts;
            String when = ago(ts);
            if (!when.isEmpty()) it.sub = when + " · " + it.sub;
            if (it.title.isEmpty() && it.sub.isEmpty()) continue;
            p.items.add(it);
        }
        if (c != null && !c.optBoolean("is_end", true)) {
            p.id = c.optLong("id", 0);
            p.time = c.optLong("time", 0);
            p.end = p.id <= 0;
        }
        return p;
    }

    /** 系统通知走 message.bilibili.com，cursor 是最后一条的 id。 */
    private static MsgPage sysNotices(long cursor) throws IOException {
        String csrf = Prefs.get("bili_jct", "");
        String url = "https://message.bilibili.com/x/sys-msg/query_user_notify?csrf=" + csrf
                + "&page_size=20" + (cursor > 0 ? "&cursor=" + cursor : "");
        JSONObject r = Net.get(url, Net.baseHeaders("https://message.bilibili.com/"));
        MsgPage p = new MsgPage();
        JSONObject d = r.optJSONObject("data");
        if (d == null) return p;
        JSONArray list = d.optJSONArray("system_notify_list");
        long last = 0;
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.title = plain(o.optString("title", "系统通知"));
            it.sub = plain(o.optString("content", "").replaceAll("#\\{[^}]*\\}\\{[^}]*\\}", ""));
            it.key = url(o.optString("card_link", ""));
            it.extra = (int) o.optLong("time_at", o.optLong("ctime", 0));
            if (!it.sub.isEmpty()) p.items.add(it);
            last = o.optLong("cursor", o.optLong("id", last));
        }
        p.end = list == null || list.length() < 20;
        p.id = p.end ? 0 : last;
        return p;
    }

    /** 消息中心：reply 回复我的 / at @我 / like 收到的赞 / sys 系统通知（页码版，保留给旧调用）。 */
    /** 私信会话列表。 */
    /** 直播间发弹幕：web 端 msg/send，需 live.bilibili 的 Referer/Origin 与 csrf。 */
    public static void liveDanmaku(long roomId, String msg) throws IOException {
        String csrf = Prefs.get("bili_jct", "");
        String body = "color=16777215&fontsize=25&mode=1&platform=web&rnd="
                + (System.currentTimeMillis() / 1000) + "&roomid=" + roomId
                + "&csrf=" + csrf + "&csrf_token=" + csrf
                + "&msg=" + java.net.URLEncoder.encode(msg, "UTF-8");
        java.util.Map<String, String> h = Net.baseHeaders("https://live.bilibili.com/" + roomId);
        h.put("Origin", "https://live.bilibili.com");
        JSONObject r = Net.postForm("https://api.live.bilibili.com/msg/send", body, h);
        data(r);
    }

    /** 直播间最近弹幕（web 端 gethistory），返回「昵称：内容」若干条。 */
    public static List<String> liveDanmakuHistory(long roomId) throws IOException {
        JSONObject r = Net.get("https://api.live.bilibili.com/xlive/web-room/v1/dM/gethistory?roomid=" + roomId);
        List<String> out = new ArrayList<>();
        JSONObject d = data(r);
        JSONArray room = d.optJSONArray("room");
        if (room == null) return out;
        for (int i = 0; i < room.length(); i++) {
            JSONObject o = room.optJSONObject(i);
            if (o == null) continue;
            String text = plain(o.optString("text", ""));
            if (text.isEmpty()) continue;
            String name = plain(o.optString("nickname", ""));
            out.add((name.isEmpty() ? "" : name + "：") + (text.length() > 40 ? text.substring(0, 40) + "…" : text));
        }
        return out;
    }

    /** 删除私信会话（只删会话入口，聊天记录仍在服务端）。 */
    public static void delSession(long talker, int type) throws IOException {
        String csrf = Prefs.get("bili_jct", "");
        JSONObject r = Net.postForm("https://api.vc.bilibili.com/session_svr/v1/session_svr/remove_session"
                + "?talker_id=" + talker + "&session_type=" + (type <= 0 ? 1 : type)
                + "&csrf=" + csrf + "&csrf_token=" + csrf, "",
                Net.baseHeaders("https://message.bilibili.com/"));
        data(r);
    }

    public static List<Models.Item> sessions() throws IOException {
        JSONObject r = Net.get("https://api.vc.bilibili.com/session_svr/v1/session_svr/get_sessions"
                + "?session_type=1&group=1&ps=40&build=0&mobi_app=web",
                Net.baseHeaders("https://message.bilibili.com/"));
        int code = r.optInt("code", -1);
        if (code != 0) throw new IOException(Net.codeMessage(code));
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
            it.user = true;
            it.title = "";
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
        if (type == 12 || type == 13) return "[消息已撤回]";
        try {
            JSONObject o = new JSONObject(raw);
            String t = plain(o.optString("content", ""));
            if (t.isEmpty()) t = plain(o.optString("title", ""));
            return t.isEmpty() ? "[消息]" : t;
        } catch (Throwable ignored) {
            return raw.startsWith("{") || raw.isEmpty() ? "[消息]" : raw;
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
        // 这个接口实际返回的是裸 deflate 压缩流（不带 zlib 头），必须先解压再当 XML 读
        byte[] plain = raw;
        try {
            java.util.zip.Inflater inf = new java.util.zip.Inflater(true);
            inf.setInput(raw);
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream(raw.length * 3);
            byte[] buf = new byte[8192];
            while (!inf.finished()) {
                int n = inf.inflate(buf);
                if (n == 0) break;
                bos.write(buf, 0, n);
            }
            inf.end();
            if (bos.size() > 0) plain = bos.toByteArray();
        } catch (Throwable ignored) {
        }
        String xml = new String(plain, java.nio.charset.Charset.forName("UTF-8"));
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
                if (parts.length > 2) d.size = Integer.parseInt(parts[2]);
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
            it.user = true;
            out.add(it);
        }
        return out;
    }

    /** 番剧 / 影视搜索。 */
    public static List<Models.Item> searchBangumi(String keyword, int page) throws IOException {
        return searchMedia(keyword, page, "media_bangumi");
    }

    public static List<Models.Item> searchMovie(String keyword, int page) throws IOException {
        return searchMedia(keyword, page, "media_ft");
    }

    private static List<Models.Item> searchMedia(String keyword, int page, String type) throws IOException {
        String q = "?keyword=" + Net.enc(keyword) + "&search_type=" + type + "&page=" + page + "&page_size=20";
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
            if (season > 0) {
                it.key = "bangumi";
                it.id = season;
            } else {
                it.key = "https://www.bilibili.com/bangumi/media/md" + o.optLong("media_id", 0);
                it.id = o.optLong("media_id", 0);
            }
            out.add(it);
        }
        return out;
    }

    /* ---------------- 专栏（文章） ---------------- */

    /** 把正文 HTML 压成纯文本：保留段落与图片位置，其余标签去掉。 */
    private static String htmlText(String h) {
        if (h == null) return "";
        String s = h
                .replaceAll("(?i)<br\\s*/?>", "\n")
                .replaceAll("(?i)</p>", "\n")
                .replaceAll("(?i)</h[1-6]>", "\n")
                .replaceAll("(?i)</div>", "\n")
                .replaceAll("(?i)</li>", "\n")
                .replaceAll("(?i)<img[^>]*>", "\n[图片]\n")
                .replaceAll("(?i)<figure[^>]*>", "\n")
                .replaceAll("(?i)</figure>", "\n")
                .replaceAll("<[^>]+>", "")
                .replace("&nbsp;", " ")
                .replace("&quot;", "\"")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&#39;", "'")
                .replace("&mdash;", "\u2014")
                .replaceAll("\n{3,}", "\n\n");
        StringBuilder sb = new StringBuilder();
        for (String line : s.split("\n")) {
            String t = line.trim();
            if (t.isEmpty()) {
                if (sb.length() > 0 && sb.charAt(sb.length() - 1) != '\n') sb.append('\n');
                continue;
            }
            sb.append(t).append('\n');
        }
        return sb.toString().trim();
    }

    /** 专栏详情。id 为 cv 号（数字部分）。 */
    public static Models.Article article(long id) throws IOException {
        Net.ensureDevice();
        JSONObject r = Net.get(Net.API + "/x/article/view?id=" + id);
        JSONObject d = data(r);
        Models.Article a = new Models.Article();
        a.id = d.optLong("id", id);
        a.title = plain(d.optString("title", ""));
        a.cover = url(d.optString("banner_url", ""));
        JSONObject au = d.optJSONObject("author");
        if (au != null) {
            a.author = plain(au.optString("name", ""));
            a.face = url(au.optString("face", ""));
            a.mid = au.optLong("mid", 0);
        }
        if (a.author.isEmpty()) a.author = plain(d.optString("author_name", ""));
        a.content = htmlText(d.optString("content", ""));
        JSONObject st = d.optJSONObject("stats");
        if (st == null) st = d;
        a.view = st.optLong("view", 0);
        a.like = st.optLong("like", 0);
        a.coin = st.optLong("coin", 0);
        a.favorite = st.optLong("favorite", 0);
        a.share = st.optLong("share", 0);
        a.reply = st.optLong("reply", 0);
        a.pubdate = d.optLong("publish_time", d.optLong("pubdate", 0));
        return a;
    }

    /** 专栏点赞 / 取消：type=1 点赞，2 取消。 */
    public static void articleLike(long id, boolean on) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        JSONObject r = Net.postForm(Net.API + "/x/article/like",
                "id=" + id + "&type=" + (on ? 1 : 2) + "&csrf=" + Net.enc(csrf));
        check(r);
    }

    /** 搜索专栏。返回 Item：id 为 cv 号，sub 为"作者 · 阅读"。 */
    public static List<Models.Item> searchArticle(String keyword, int page) throws IOException {
        Net.ensureDevice();
        String q = "?search_type=article&keyword=" + Net.enc(keyword) + "&page=" + page + "&page_size=20";
        JSONObject r = Net.get(Net.sign(SEARCH + q));
        if (r.optInt("code", 0) != 0) throw new IOException(Net.codeMessage(r.optInt("code", -1)));
        JSONObject d = r.optJSONObject("data");
        List<Models.Item> out = new ArrayList<>();
        if (d == null) {
            if (r.has("v_voucher") || r.opt("v_voucher") != null) throw new IOException("被风控拦截，登录后再搜");
            return out;
        }
        JSONArray arr = d.optJSONArray("result");
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.id = o.optLong("id", 0);
            if (it.id <= 0) continue;
            it.title = plain(o.optString("title", ""));
            JSONArray imgs = o.optJSONArray("image_urls");
            if (imgs != null && imgs.length() > 0) it.cover = url(imgs.optString(0, ""));
            if (it.cover.isEmpty()) it.cover = url(o.optString("banner_url", ""));
            String author = plain(o.optString("author", ""));
            long view = o.optLong("view", 0);
            it.sub = (author.isEmpty() ? "" : author) + (view > 0 ? " · " + Ui.num(view) + " 阅读" : "");
            it.key = "read";
            out.add(it);
        }
        return out;
    }

    /** 稍后再看。 */
    public static void addWatchLater(long aid) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        JSONObject r = Net.postQuery(Net.API + "/x/v2/history/toview/add?aid=" + aid + "&csrf=" + csrf);
        check(r);
    }

    /** 举报稿件（服务端校验，失败信息原样抛出）。 */
    public static void reportVideo(long aid, int reasonType, String detail) throws IOException {
        String csrf = Prefs.get("bili_jct", "");
        if (csrf.isEmpty()) throw new IOException("需要先登录");
        JSONObject r = Net.postForm(Net.API + "/x/web-interface/archive/report",
                "aid=" + aid + "&reason_type=" + reasonType
                        + "&content=" + Net.enc(detail == null ? "" : detail)
                        + "&csrf=" + csrf);
        check(r);
    }

    /** 清空稍后再看。 */
    public static void clearWatchLater() throws IOException {
        String csrf = Prefs.get("bili_jct", "");
        JSONObject r = Net.postQuery(Net.API + "/x/v2/history/toview/clear?csrf=" + csrf);
        check(r);
    }

    /** 从稍后再看移除（带 aid 与 viewed 参数，兼容不同返回）。 */
    public static void delWatchLater(long aid) throws IOException {
        String csrf = Prefs.get("bili_jct", "");
        JSONObject r = Net.postQuery(Net.API + "/x/v2/history/toview/del?aid=" + aid + "&csrf=" + csrf);
        check(r);
    }

    public static void sendReply(long aid, String message) throws IOException {
        sendReply(aid, message, null);
    }

    public static void sendReply(long aid, String message, String picturesJson) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        String body = "oid=" + aid + "&type=1&message=" + Net.enc(message) + "&plat=1&csrf=" + csrf;
        if (picturesJson != null && !picturesJson.isEmpty()) {
            body += "&pictures=" + Net.enc(picturesJson);
        }
        JSONObject r = Net.postForm(Net.API + "/x/v2/reply/add", body);
        check(r);
    }

    /** 回复某条评论（楼中楼）。root 是顶层评论 rpid，parent 是被回复那条的 rpid。 */
    public static void replyTo(long aid, long root, long parent, String message) throws IOException {
        replyTo(aid, root, parent, message, 1);
    }

    public static void replyTo(long oid, long root, long parent, String message, int type) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        JSONObject r = Net.postForm(Net.API + "/x/v2/reply/add",
                "oid=" + oid + "&type=" + type + "&root=" + root + "&parent=" + parent
                        + "&message=" + Net.enc(message) + "&plat=1&csrf=" + csrf);
        check(r);
    }

    /** 评论点赞 / 取消。 */

    /* ---------------- 番剧时间表 ---------------- */

    /** 番剧更新表：key=day 为日期头，key=ep 为一条更新。 */
    /** 修改昵称（账号资料 modify）。 */
    public static void updateName(String name) throws IOException {
        String jct = Prefs.get("bili_jct", "");
        if (jct.isEmpty()) throw new IOException("需要先登录");
        JSONObject r = Net.postForm(Net.API + "/x/member/web/account/modify",
                "uname=" + Net.enc(name) + "&csrf=" + jct);
        check(r);
    }

    /** 更换头像：先传到图床拿到地址，再提交给账号资料接口。 */
    public static void updateFace(String faceUrl) throws IOException {
        String jct = Prefs.get("bili_jct", "");
        if (jct.isEmpty()) throw new IOException("需要先登录");
        JSONObject r = Net.postForm(Net.API + "/x/member/web/face/upload",
                "face=" + Net.enc(faceUrl) + "&csrf=" + jct);
        check(r);
    }

    public static Models.User spaceInfo(long mid) throws IOException {
        Models.User u = new Models.User();
        u.mid = mid;
        try {
            JSONObject d = data(Net.get(Net.API + "/x/web-interface/card?mid=" + mid + "&photo=false"));
            JSONObject card = d.optJSONObject("card");
            if (card != null) {
                u.name = plain(card.optString("name", ""));
                u.face = url(card.optString("face", ""));
                u.sign = plain(card.optString("sign", ""));
                u.level = card.optInt("level", 0);
            }
            JSONObject follower = d.optJSONObject("follower");
            if (follower != null) u.follower = follower.optLong("fans", 0);
        } catch (Throwable ignored) {
        }
        if (u.name.isEmpty()) {
            try {
                JSONObject d = data(Net.get(Net.sign(Net.API + "/x/space/wbi/acc/info?mid=" + mid + "&platform=web")));
                u.name = plain(d.optString("name", ""));
                u.face = url(d.optString("face", ""));
                u.sign = plain(d.optString("sign", ""));
                u.level = d.optInt("level", 0);
            } catch (Throwable ignored) {
            }
        }
        try {
            JSONObject d = data(Net.get(Net.API + "/x/space/navnum?mid=" + mid));
            u.videoCount = d.optLong("video", 0);
        } catch (Throwable ignored) {
        }
        try {
            long[] rel = relationStat(mid);
            u.following = rel[0];
            u.follower = rel[1];
        } catch (Throwable ignored) {
        }
        try {
            JSONObject d = data(Net.get(Net.API + "/x/space/upstat?mid=" + mid));
            JSONObject ar = d.optJSONObject("archive");
            if (ar != null) u.view = ar.optLong("view", 0);
            u.likes = d.optLong("likes", 0);
        } catch (Throwable ignored) {
        }
        try {
            JSONObject d = data(Net.get(Net.sign(Net.API + "/x/space/wbi/acc/info?mid=" + mid + "&platform=web")));
            JSONObject lr = d.optJSONObject("live_room");
            if (lr != null) {
                u.liveRoom = lr.optLong("roomid", 0);
                u.living = lr.optInt("liveStatus", 0) == 1;
            }
        } catch (Throwable ignored) {
        }
        if (u.name.isEmpty()) u.name = "UP 主 " + mid;
        return u;
    }

    /** 是否已关注该 UP。 */
    public static boolean isFollowing(long mid) {
        try {
            JSONObject d = data(Net.get(Net.sign(Net.API + "/x/space/wbi/acc/relation?mid=" + mid)));
            JSONObject rel = d.optJSONObject("relation");
            return rel != null && rel.optInt("attribute", 0) != 0;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 拉黑 / 取消拉黑（act 5 / 6）。 */
    public static void blockUser(long mid, boolean block) throws IOException {
        String csrf = Prefs.get("bili_jct", "");
        JSONObject r = Net.postForm(Net.API + "/x/relation/modify",
                "fid=" + mid + "&act=" + (block ? 5 : 6) + "&re_src=11&csrf=" + csrf);
        check(r);
    }

    public static void modifyRelation(long mid, boolean follow) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        JSONObject r = Net.postForm(Net.API + "/x/relation/modify",
                "fid=" + mid + "&act=" + (follow ? 1 : 2) + "&re_src=11&csrf=" + csrf);
        check(r);
    }

    public static List<Models.Video> spaceVideos(long mid, int pn) throws IOException {
        return spaceVideos(mid, pn, "pubdate");
    }

    /** order：pubdate 最新 / click 播放最多 / stow 收藏最多。 */
    public static List<Models.Video> spaceVideos(long mid, int pn, String order) throws IOException {
        return spaceVideos(mid, pn, order, "");
    }

    /** kw 非空时按关键词在该空间里搜投稿。 */
    public static List<Models.Video> spaceVideos(long mid, int pn, String order,
                                                 String kw) throws IOException {
        if (order == null || order.isEmpty()) order = "pubdate";
        String k = kw == null || kw.isEmpty() ? "" : "&keyword=" + android.net.Uri.encode(kw);
        JSONObject d;
        try {
            d = data(Net.get(Net.API + "/x/space/arc/search?mid=" + mid
                    + "&pn=" + pn + "&ps=20&order=" + order + k));
        } catch (Throwable t) {
            d = data(Net.get(Net.sign(Net.API + "/x/space/wbi/arc/search?mid=" + mid
                    + "&pn=" + pn + "&ps=20&order=" + order + "&platform=web&web_location=1550101" + k)));
        }
        JSONObject list = d.optJSONObject("list");
        JSONArray vlist = list == null ? null : list.optJSONArray("vlist");
        List<Models.Video> out = new ArrayList<>();
        for (int i = 0; vlist != null && i < vlist.length(); i++) {
            JSONObject o = vlist.optJSONObject(i);
            if (o == null) continue;
            Models.Video v = parseVideo(o);
            v.cover = url(o.optString("pic", ""));
            v.owner = u(o, "author");
            v.pubdate = o.optLong("created", 0);
            v.view = o.optLong("play", 0);
            if (!v.bvid.isEmpty()) out.add(v);
        }
        return out;
    }

    private static String u(JSONObject o, String k) {
        return plain(o.optString(k, ""));
    }

    /* ---------------- 合集 / 系列 ---------------- */

    /** UP 的合集/系列列表。key=season 为合集，key=series 为系列。 */
    public static List<Models.Item> seasons(long mid) throws IOException {
        JSONObject d = data(Net.get(Net.API + "/x/polymer/web-space/seasons_series_list?mid=" + mid
                + "&page_num=1&page_size=20"));
        List<Models.Item> out = new ArrayList<>();
        JSONObject lists = d.optJSONObject("items_lists");
        if (lists == null) return out;
        addSeasons(out, lists.optJSONArray("seasons_list"), "season");
        addSeasons(out, lists.optJSONArray("series_list"), "series");
        return out;
    }

    private static void addSeasons(List<Models.Item> out, JSONArray arr, String kind) {
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.key = kind;
            it.id = o.optLong("season_id", o.optLong("series_id", 0));
            JSONObject meta = o.optJSONObject("meta");
            it.title = plain(o.optString("name", o.optString("title", "")));
            if (meta != null) {
                it.id = meta.optLong("season_id", meta.optLong("series_id", it.id));
                if (it.title.isEmpty()) it.title = plain(meta.optString("name", ""));
                it.count = meta.optInt("total", 0);
                it.cover = url(meta.optString("cover", ""));
            }
            if (it.cover.isEmpty()) it.cover = url(o.optString("cover", ""));
            if (it.id > 0 && !it.title.isEmpty()) out.add(it);
        }
    }

    public static List<Models.Video> seasonArchives(long mid, long seasonId, int page) throws IOException {
        JSONObject d = data(Net.get(Net.API + "/x/polymer/web-space/seasons_archives_list?mid=" + mid
                + "&season_id=" + seasonId + "&page_num=" + page + "&page_size=30&sort_reverse=false"));
        JSONArray items = d.optJSONArray("archives");
        if (items == null) items = d.optJSONArray("items");
        List<Models.Video> out = new ArrayList<>();
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject o = items.optJSONObject(i);
            if (o == null) continue;
            Models.Video v = parseVideo(o);
            v.cover = url(o.optString("cover", o.optString("pic", "")));
            if (v.view == 0) {
                JSONObject stat = o.optJSONObject("stat");
                if (stat != null) v.view = stat.optLong("view", 0);
            }
            if (!v.bvid.isEmpty()) out.add(v);
        }
        if (out.isEmpty()) throw new IOException("合集为空");
        return out;
    }

    /* ---------------- 番剧索引 / 每周必看 / 收藏夹编辑 ---------------- */

    /**
     * 番剧索引。type：1 番剧 / 2 电影 / 3 纪录片 / 4 国创 / 5 电视剧；
     * order：0 最近更新 / 1 追番人数 / 2 播放最多 / 3 追番最多 / 4 评分最高 / 5 最新开播；
     * finish：-1 全部 / 0 连载 / 1 完结。
     */
    public static List<Models.Item> bangumiIndex(int type, int order, int finish, int page)
            throws IOException {
        String u = "https://api.bilibili.com/pgc/season/index/result?st=1&order=" + order
                + "&season_type=" + Math.max(1, type) + "&page=" + Math.max(1, page)
                + "&season_version=-1&spoken_type=-1&is_finish=" + finish
                + "&copyright=-1&season_status=-1&season_month=-1&year=-1&style_id=-1"
                + "&sort=0&page_size=20&type=1";
        JSONObject r = Net.get(u);
        int c = r.optInt("code", -1);
        if (c != 0) throw new IOException(Net.codeMessage(c));
        JSONObject d = r.optJSONObject("data");
        if (d == null) throw new IOException("接口未返回数据");
        JSONArray arr = d.optJSONArray("list");
        List<Models.Item> out = new ArrayList<>();
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.id = o.optLong("season_id", 0);
            it.title = plain(o.optString("title", ""));
            String score = o.optString("score", "");
            String idx = plain(o.optString("index_show", ""));
            it.sub = (score.isEmpty() ? "" : score + " 分 · ") + idx;
            it.key = plain(o.optString("order", ""));
            it.cover = url(o.optString("cover", ""));
            it.count = o.optInt("is_finish", 0);
            if (it.id > 0 && !it.title.isEmpty()) out.add(it);
        }
        return out;
    }

    /** 每周必看的期数列表（最新在前）。 */
    public static List<Models.Item> weeklyList() throws IOException {
        JSONObject d = data(Net.get(Net.API + "/x/web-interface/popular/series/list"));
        JSONArray arr = d.optJSONArray("list");
        List<Models.Item> out = new ArrayList<>();
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.count = o.optInt("number", 0);
            it.title = plain(o.optString("name", "第" + it.count + "期"));
            it.sub = plain(o.optString("subject", ""));
            it.key = String.valueOf(it.count);
            if (it.count > 0) out.add(it);
        }
        return out;
    }

    /** 某一期每周必看的视频。 */
    public static List<Models.Video> weeklyOne(int number) throws IOException {
        JSONObject r = Net.get(Net.API + "/x/web-interface/popular/series/one?number=" + number);
        JSONObject d = null;
        int c = r.optInt("code", -1);
        if (c != 0) throw new IOException(Net.codeMessage(c));
        d = r.optJSONObject("data");
        if (d == null) throw new IOException("接口未返回数据");
        JSONArray arr = d.optJSONArray("list");
        List<Models.Video> out = new ArrayList<>();
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Models.Video v = parseVideo(o);
            if (!v.bvid.isEmpty()) out.add(v);
        }
        return out;
    }

    /** 同一部作品的其它季 / 剧场版 / OVA。 */
    public static List<Models.Item> bangumiSeasons(long seasonId) throws IOException {
        JSONObject r = Net.get(Net.API + "/pgc/view/web/season?season_id=" + seasonId);
        JSONObject d = pgcData(r);
        JSONArray arr = d.optJSONArray("seasons");
        List<Models.Item> out = new ArrayList<>();
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.id = o.optLong("season_id", 0);
            it.title = plain(o.optString("season_title", o.optString("title", "")));
            it.sub = plain(o.optString("badge", ""));
            it.cover = url(o.optString("cover", ""));
            if (it.id > 0 && !it.title.isEmpty()) out.add(it);
        }
        return out;
    }

    /** 搜索联想词，最多 8 个。公开接口，无需登录。 */
    public static java.util.List<String> suggest(String term) {
        java.util.List<String> out = new ArrayList<>();
        try {
            JSONObject r = Net.get("https://s.search.bilibili.com/main/suggest?term=" + Net.enc(term));
            JSONObject res = r.optJSONObject("result");
            JSONArray tags = res == null ? null : res.optJSONArray("tag");
            if (tags != null) for (int i = 0; i < tags.length() && out.size() < 8; i++) {
                JSONObject t = tags.optJSONObject(i);
                String v = t == null ? "" : plain(t.optString("value", ""));
                if (!v.isEmpty() && !out.contains(v)) out.add(v);
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    /** 对推荐流里的视频点“不感兴趣”，减少同类推荐。 */
    public static void dislike(long aid) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        JSONObject r = Net.postForm(Net.API + "/x/feed/dislike",
                "id=" + aid + "&type=1&csrf=" + csrf);
        if (r.optInt("code", -1) != 0) throw new IOException(r.optString("message", "操作失败"));
    }

    /** UP 主空间公告，没有返回空串。 */
    public static String spaceNotice(long mid) throws IOException {
        JSONObject r = Net.get(Net.API + "/x/space/notice?mid=" + mid);
        if (r.optInt("code", -1) != 0) return "";
        return plain(r.optString("data", ""));
    }

    /** 收藏夹改名。 */

    /* ---------------- 扩展数据（探索页） ---------------- */

    /** 硬币收支记录，最近一页。 */
    public static List<Models.Item> coinLog() throws IOException {
        JSONObject d = data(Net.get(Net.API + "/x/member/web/coin/log"));
        List<Models.Item> out = new ArrayList<>();
        JSONArray list = d.optJSONArray("list");
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.title = plain(o.optString("reason", ""));
            if (it.title.isEmpty()) it.title = "硬币变动";
            int delta = o.optInt("delta", 0);
            it.sub = o.optString("time", "") + " · " + (delta > 0 ? "+" : "") + delta;
            it.count = delta;
            it.key = o.optString("time", "");
            out.add(it);
        }
        return out;
    }

    /** 经验收支记录，最近一页。 */
    public static List<Models.Item> expLog() throws IOException {
        JSONObject d = data(Net.get(Net.API + "/x/member/web/exp/log?jsonp=jsonp&web_location=333.33"));
        List<Models.Item> out = new ArrayList<>();
        JSONArray list = d.optJSONArray("list");
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.title = plain(o.optString("reason", ""));
            if (it.title.isEmpty()) it.title = "经验变动";
            int delta = o.optInt("delta", 0);
            it.sub = o.optString("time", "") + " · " + (delta > 0 ? "+" : "") + delta;
            it.count = delta;
            out.add(it);
        }
        return out;
    }

    /** 最近登录设备：安全中心只给一条当前记录，没有就返回空列表。 */
    public static List<Models.Item> loginRecords(long mid) throws IOException {
        JSONObject d = data(Net.get(Net.API + "/x/safecenter/login_notice?mid=" + mid));
        List<Models.Item> out = new ArrayList<>();
        JSONArray arr = d.optJSONArray("records");
        Models.Item one = loginItem(d);
        if (one != null) out.add(one);
        for (int i = 0; arr != null && i < arr.length(); i++) {
            Models.Item it = loginItem(arr.optJSONObject(i));
            if (it != null) out.add(it);
        }
        return out;
    }

    private static Models.Item loginItem(JSONObject o) {
        if (o == null) return null;
        String device = o.optString("device_name", "未知设备");
        String loc = o.optString("location", "");
        String ip = o.optString("ip", "");
        if (device.isEmpty() && loc.isEmpty() && ip.isEmpty()) return null;
        Models.Item it = new Models.Item();
        it.title = device;
        it.sub = o.optString("login_time", "") + (loc.isEmpty() ? "" : " · " + loc)
                + (ip.isEmpty() ? "" : " · " + ip);
        it.key = o.optString("login_type", "");
        return it;
    }

    /** 大会员信息：[是否大会员, 类型, 到期毫秒, 当前成长值, 下一等级成长值]。 */
    public static String[] vipInfo() throws IOException {
        JSONObject d = data(Net.get(Net.API + "/x/vip/privilege/my"));
        return new String[]{
                d.optBoolean("is_vip", false) ? "1" : "0",
                String.valueOf(d.optInt("vip_type", 0)),
                String.valueOf(d.optLong("vip_due_date", 0) * 1000L),
                String.valueOf(d.optLong("cur_exp", 0)),
                String.valueOf(d.optLong("next_exp", 0))
        };
    }

    /** 追番日历：提前 / 延后各几天，返回 result 数组。 */
    public static JSONArray timeline(int before, int after) throws IOException {
        JSONObject r = Net.get("https://api.bilibili.com/pgc/web/timeline?types=1&before="
                + Math.max(0, before) + "&after=" + Math.max(0, after));
        JSONArray arr = r.optJSONArray("result");
        return arr == null ? new JSONArray() : arr;
    }

    /** 话题广场：空关键词按热度给一页。 */
    public static List<Models.Item> topics(int page) throws IOException {
        JSONObject d = data(Net.get(Net.API + "/x/topic/pub/search?keywords=&page_size=20&page_num="
                + Math.max(1, page) + "&web_location=333.1365"));
        List<Models.Item> out = new ArrayList<>();
        JSONArray arr = d.optJSONArray("topic_items");
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.id = o.optLong("id", 0);
            it.title = plain(o.optString("name", ""));
            it.sub = o.optString("stat_desc", "");
            it.count = (int) Math.min(Integer.MAX_VALUE, o.optLong("view", 0));
            if (it.id > 0 && !it.title.isEmpty()) out.add(it);
        }
        return out;
    }

    /** 话题下的动态，offset 为空取第一页。 */
    public static Models.DynamicPage topicFeed(long topicId, String offset) throws IOException {
        Models.DynamicPage page = new Models.DynamicPage();
        String u = Net.API + "/x/polymer/web-dynamic/v1/feed/topic?topic_id=" + topicId
                + "&page_size=20&source=Web&features=itemOpusStyle,listOnlyfans,opusBigCover,onlyfansVote,decorationCard";
        if (offset != null && !offset.isEmpty()) u += "&offset=" + Net.enc(offset);
        JSONObject r = Net.get(Net.sign(u));
        JSONObject d = r.optJSONObject("data");
        if (d == null) return page;
        JSONObject cards = d.optJSONObject("topic_card_list");
        JSONArray items = cards == null ? d.optJSONArray("items") : cards.optJSONArray("items");
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject o = items.optJSONObject(i);
            if (o == null) continue;
            JSONObject card = o.optJSONObject("dynamic_card_item");
            Models.Dynamic dy = parseDynamic(card == null ? o : card);
            if (dy != null) page.items.add(dy);
        }
        page.offset = cards == null ? d.optString("offset", "") : cards.optString("offset", "");
        page.more = cards == null ? d.optBoolean("has_more", false) : cards.optBoolean("has_more", false);
        return page;
    }

    /** 系列（非合集）里的视频。 */
    public static List<Models.Video> seriesArchives(long mid, long seriesId, int page) throws IOException {
        JSONObject d = data(Net.get(Net.API + "/x/series/archives?mid=" + mid + "&series_id=" + seriesId
                + "&page_num=" + Math.max(1, page) + "&page_size=30&sort_reverse=false"));
        JSONArray items = d.optJSONArray("archives");
        if (items == null) items = d.optJSONArray("items");
        List<Models.Video> out = new ArrayList<>();
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject o = items.optJSONObject(i);
            if (o == null) continue;
            Models.Video v = parseVideo(o);
            v.cover = url(o.optString("cover", o.optString("pic", "")));
            if (!v.bvid.isEmpty()) out.add(v);
        }
        return out;
    }

    /* ---------------- 字幕 ---------------- */

    /**
     * 字幕列表：[lan, lan_doc, url]。CC / AI 字幕都要登录 cookie，
     * 未登录或视频没字幕时返回空列表。
     */
    public static List<String[]> subtitleList(long aid, long cid) throws IOException {
        Net.ensureDevice();
        JSONObject d;
        try {
            d = data(Net.get(Net.sign(Net.API + "/x/player/wbi/v2?aid=" + aid + "&cid=" + cid)));
        } catch (Throwable t) {
            d = data(Net.get(Net.API + "/x/player/v2?aid=" + aid + "&cid=" + cid));
        }
        JSONObject sub = d.optJSONObject("subtitle");
        List<String[]> out = new ArrayList<>();
        JSONArray arr = sub == null ? null : sub.optJSONArray("subtitles");
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String lan = o.optString("lan", "");
            String doc = o.optString("lan_doc", lan);
            String url = o.optString("subtitle_url", "");
            if (url.isEmpty()) continue;
            if (url.startsWith("//")) url = "https:" + url;
            else if (url.startsWith("http://")) url = "https" + url.substring(4);
            out.add(new String[]{lan, doc, url});
        }
        return out;
    }

    /** 字幕正文：[from(秒), to(秒), 文本]，按时间升序。 */
    public static List<String[]> subtitleCues(String url) throws IOException {
        JSONObject d;
        if (url.startsWith("/") || url.startsWith("file:")) {
            // 离线缓存：字幕正文已存成本地 JSON
            String path = url.startsWith("file:") ? url.replaceFirst("file://", "").replaceFirst("file:", "") : url;
            java.io.File f = new java.io.File(path);
            byte[] raw = Store.read(f);
            try {
                d = new JSONObject(new String(raw, java.nio.charset.Charset.forName("UTF-8")));
            } catch (Throwable t) {
                throw new IOException("本地字幕读不出来");
            }
        } else {
            d = Net.get(url);
        }
        List<String[]> out = new ArrayList<>();
        JSONArray body = d.optJSONArray("body");
        if (body == null) return out;
        for (int i = 0; i < body.length(); i++) {
            JSONObject o = body.optJSONObject(i);
            if (o == null) continue;
            String text = o.optString("content", "").trim();
            if (text.isEmpty()) continue;
            out.add(new String[]{String.valueOf(o.optDouble("from", 0)),
                    String.valueOf(o.optDouble("to", 0)), text});
        }
        return out;
    }

    /* ---------------- 弹幕发送 ---------------- */

    public static void sendDanmaku(long cid, String bvid, String msg, long progressMs) throws IOException {
        sendDanmaku(cid, bvid, msg, progressMs, 0xFFFFFF, 25, 1);
    }

    /**
     * 发弹幕。color 为 24 位 RGB（官方面板同款色值），fontsize 只接受 18/25/36，
     * mode 1 滚动 / 4 底部 / 5 顶部。
     */
    public static void sendDanmaku(long cid, String bvid, String msg, long progressMs,
                                   int color, int fontsize, int mode) throws IOException {
        String csrf = Net.safe(Prefs.get("bili_jct"));
        if (csrf == null || csrf.trim().isEmpty()) throw new IOException("缺少 csrf，请重新登录");
        color &= 0xFFFFFF;
        if (fontsize != 18 && fontsize != 25 && fontsize != 36) fontsize = 25;
        if (mode != 1 && mode != 4 && mode != 5) mode = 1;
        String body = "type=1&oid=" + cid + "&msg=" + Net.enc(msg) + "&bvid=" + Net.enc(bvid)
                + "&progress=" + Math.max(0, progressMs) + "&mode=" + mode
                + "&fontsize=" + fontsize + "&color=" + color
                + "&pool=0&csrf=" + csrf;
        JSONObject r = Net.postForm(Net.API + "/x/v2/dm/post", body);
        check(r);
    }

    /** 评论点踩/取消点踩。 */
    public static void replyHate(long oid, long rpid, boolean on) throws IOException {
        String csrf = Prefs.get("bili_jct", "");
        if (csrf.isEmpty()) throw new IOException("需要先登录");
        JSONObject r = Net.postForm(Net.API + "/x/v2/reply/hate",
                "oid=" + oid + "&rpid=" + rpid + "&type=1&action=" + (on ? 1 : 0)
                        + "&csrf=" + Net.enc(csrf));
        int code = r.optInt("code", -1);
        if (code != 0) throw new IOException(Net.codeMessage(code));
    }

    /** 举报评论。reason 用官方理由编号，detail 为补充说明。 */
    public static void reportReply(long oid, long rpid, int reason, String detail) throws IOException {
        String csrf = Prefs.get("bili_jct", "");
        if (csrf.isEmpty()) throw new IOException("需要先登录");
        JSONObject r = Net.postForm(Net.API + "/x/v2/reply/report",
                "oid=" + oid + "&rpid=" + rpid + "&type=1&reason=" + reason
                        + "&content=" + Net.enc(detail == null ? "" : detail)
                        + "&csrf=" + Net.enc(csrf));
        int code = r.optInt("code", -1);
        if (code != 0) throw new IOException(Net.codeMessage(code));
    }

    /** 一键三连：点赞 + 投币 + 收藏到第一个默认收藏夹。返回各步结果说明。 */
    public static String triple(long aid) throws IOException {
        StringBuilder sb = new StringBuilder();
        try {
            like(aid, true);
            sb.append("已赞");
        } catch (Throwable t) {
            sb.append("赞失败");
        }
        try {
            coin(aid);
            sb.append(" · 已投币");
        } catch (Throwable t) {
            sb.append(" · 投币失败");
        }
        try {
            long mid = Long.parseLong(Prefs.get("DedeUserID"));
            List<Models.Item> fs = favoriteFolders(mid);
            if (!fs.isEmpty()) {
                favTo(aid, fs.get(0).id);
                sb.append(" · 已收藏");
            } else {
                sb.append(" · 无收藏夹");
            }
        } catch (Throwable t) {
            sb.append(" · 收藏失败");
        }
        return sb.toString();
    }

    /** 搜索直播间。 */
    public static List<Models.Item> searchLive(String keyword, int page) throws IOException {
        String q = "?keyword=" + Net.enc(keyword) + "&search_type=live_room&page=" + page + "&page_size=20";
        JSONObject r = data(Net.get(Net.sign(SEARCH + q)));
        List<Models.Item> out = new ArrayList<>();
        JSONArray list = r.optJSONArray("result");
        if (list == null) return out;
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.id = o.optLong("roomid", 0);
            it.title = plain(o.optString("title", ""));
            String uname = plain(o.optString("uname", ""));
            int online = o.optInt("online", 0);
            it.sub = (uname.isEmpty() ? "" : uname) + " · " + Ui.num(online) + " 人在看";
            it.cover = url(o.optString("user_cover", o.optString("cover", "")));
            it.key = "live";
            out.add(it);
        }
        return out;
    }


    /* ---------------- 漫画与会员购（公开页面接口） ---------------- */

    /** 漫画首页推荐，一页 20 部。 */
    public static List<Models.Item> mangaHome(int page) throws IOException {
        org.json.JSONObject body = new org.json.JSONObject();
        try {
            body.put("pageNum", Math.max(1, page));
            body.put("pageSize", 20);
        } catch (org.json.JSONException ignored) {
        }
        JSONObject r = Net.postJson(
                "https://manga.bilibili.com/twirp/comic.v1.Comic/HomeRecommend?device=pc&platform=web",
                body.toString());
        if (r.optInt("code", -1) != 0) throw new IOException("漫画接口返回 " + r.optString("msg", "失败"));
        JSONObject d = r.optJSONObject("data");
        JSONArray arr = d == null ? null : d.optJSONArray("list");
        List<Models.Item> out = new ArrayList<>();
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.id = o.optLong("comic_id", 0);
            it.title = plain(o.optString("title", "未命名"));
            StringBuilder sub = new StringBuilder();
            JSONArray authors = o.optJSONArray("authors");
            for (int a = 0; authors != null && a < authors.length() && a < 3; a++) {
                String n = authors.optString(a, "");
                if (!n.isEmpty()) {
                    if (sub.length() > 0) sub.append(" / ");
                    sub.append(n);
                }
            }
            JSONArray styles = o.optJSONArray("styles");
            StringBuilder styleNames = new StringBuilder();
            for (int st = 0; styles != null && st < styles.length() && st < 3; st++) {
                JSONObject so = styles.optJSONObject(st);
                String n = so == null ? "" : so.optString("name", "");
                if (!n.isEmpty()) {
                    if (sub.length() > 0) sub.append(" · ");
                    sub.append(n);
                    if (styleNames.length() > 0) styleNames.append(" / ");
                    styleNames.append(n);
                    if (st == 0) it.extra = so.optInt("id", 0);
                }
            }
            it.style = styleNames.toString();
            int comments = o.optInt("comment_total", 0);
            if (comments > 0) sub.append(" · ").append(Ui.num(comments)).append(" 评论");
            it.sub = sub.toString();
            String cover = o.optString("vertical_cover", o.optString("img", ""));
            it.cover = url(cover);
            if (it.cover.startsWith("https://")) it.cover = it.cover.replaceFirst("https://", "https://");
            it.key = "https://manga.bilibili.com/detail/mc" + it.id;
            out.add(it);
        }
        return out;
    }

    /** 会员购演出/展会列表，一页 10 条。 */
    public static List<Models.Item> showList(int page) throws IOException {
        String u = "https://show.bilibili.com/api/ticket/project/listV2"
                + "?version=134&page=" + Math.max(1, page) + "&pagesize=10&area=0&filter=0&platform=web";
        JSONObject r = Net.get(u);
        JSONObject d = r.optJSONObject("data");
        JSONArray arr = d == null ? null : d.optJSONArray("result");
        List<Models.Item> out = new ArrayList<>();
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Models.Item it = new Models.Item();
            it.id = o.optLong("id", 0);
            it.title = plain(o.optString("project_name", "未命名演出"));
            String city = o.optString("city", "");
            String venue = o.optString("venue_name", "");
            String start = o.optString("start_time", "");
            String sale = o.optString("sale_flag", "");
            StringBuilder sub = new StringBuilder();
            if (!start.isEmpty()) sub.append(start);
            if (!city.isEmpty()) {
                if (sub.length() > 0) sub.append(" · ");
                sub.append(city);
            }
            if (!venue.isEmpty()) {
                if (sub.length() > 0) sub.append(" · ");
                sub.append(venue);
            }
            if (!sale.isEmpty()) {
                if (sub.length() > 0) sub.append(" · ");
                sub.append(sale);
            }
            it.sub = sub.toString();
            it.city = city;
            it.sale = sale;
            it.cover = url(o.optString("cover", ""));
            it.count = o.optInt("wish", 0);
            it.key = o.optString("jump_url", "https://show.bilibili.com/platform/detail.html?id=" + it.id);
            String price = o.optString("price_text", "");
            if (price.isEmpty()) {
                long low = o.optLong("price_low", 0);
                if (low > 0) price = "¥" + (low / 100) + " 起";
            }
            it.extra = (int) Math.min(Integer.MAX_VALUE, o.optLong("price_low", 0));
            it.price = price;
            if (!price.isEmpty()) it.title = it.title + "  " + price;
            out.add(it);
        }
        return out;
    }

}
