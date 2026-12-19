package com.bili.watch;

import android.app.Activity;
import android.content.Intent;

/**
 * B 站链接识别：BV/av 视频、番剧 ss/ep、UP 主空间、直播间、opus 动态、
 * 专栏 read、搜索词、热门，以及 b23.tv / bili2233 短链（自动跟着 302 展开）。
 * 支持带/不带协议头、m./www. 前缀和分享文案里夹带链接的情况。
 */
public final class Links {

    private static final String AV_TAB = "fZodR9XQDSUm21yCkr6zBqiveYah8bt4xsWpHnJE7jL5VG3guMTKNPAwcF";

    private Links() {
    }

    /** 把 bilibili://video/123 这类自定义协议换成 https 地址，其他原样返回。 */
    public static String canonical(String raw) {
        String s = stripText(raw).trim();
        String low = s.toLowerCase(java.util.Locale.ROOT);
        String prefix = low.startsWith("bstar://") ? "bstar://"
                : (low.startsWith("bilibili://") ? "bilibili://" : null);
        if (prefix == null) return s;
        String rest = s.substring(prefix.length());
        int q = rest.indexOf('?');
        if (q >= 0) rest = rest.substring(0, q);
        while (rest.endsWith("/")) rest = rest.substring(0, rest.length() - 1);
        int slash = rest.indexOf('/');
        String host = slash < 0 ? rest : rest.substring(0, slash);
        String id = slash < 0 ? "" : rest.substring(slash + 1);
        if (host.isEmpty() || id.isEmpty()) return "https://www.bilibili.com";
        switch (host) {
            case "video":
                return id.matches("\\d{1,9}")
                        ? "https://www.bilibili.com/video/av" + id
                        : "https://www.bilibili.com/video/" + id;
            case "space":
                return "https://space.bilibili.com/" + id;
            case "live":
                return "https://live.bilibili.com/" + id;
            case "article":
                return "https://www.bilibili.com/read/" + (id.matches("\\d+") ? "cv" + id : id);
            case "bangumi":
            case "season":
            case "ep":
                return "https://www.bilibili.com/bangumi/play/" + id;
            case "search":
                return "https://m.bilibili.com/search?keyword=" + id;
            default:
                return "https://www.bilibili.com/" + host + "/" + id;
        }
    }

    /** 一段文字看起来像不像 B 站链接（搜索框里用来决定"搜"还是"打开"）。 */
    public static boolean looks(String raw) {
        if (raw == null) return false;
        String s = raw.trim().toLowerCase(java.util.Locale.ROOT);
        if (s.isEmpty()) return false;
        if (s.contains("bilibili.com") || s.contains("b23.tv") || s.contains("bili2233")) return true;
        return s.matches("^(bv[0-9a-z]{10}|av\\d{1,9}|ss\\d{2,6}|ep\\d{2,7}|cv\\d{2,9})$");
    }

    /** 识别结果，用来做"识别为 xxx"的提示。 */
    public static final class Hit {
        public String kind = "unknown";
        public String label = "没认出这个链接";
        public String code = "";
        public long num = 0;
        public boolean ok = false;
    }

    /** 纯字符串识别（不联网），短链只标记出来，真正展开在 open 里做。 */
    public static Hit detect(String raw) {
        Hit h = new Hit();
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) return h;
        String low = s.toLowerCase(java.util.Locale.ROOT);
        if (!low.startsWith("http")) {
            if (low.matches("bv[0-9a-z]{10}")) {
                String bv = "BV" + s.substring(2);
                return video(h, bv, "视频 " + bv);
            }
            if (low.matches("av\\d{1,9}")) return video(h, low, "视频 " + low.toUpperCase(java.util.Locale.ROOT));
            if (low.matches("ss\\d{2,6}")) return bangumi(h, numOf(low), "番剧 ss" + numOf(low));
            if (low.matches("ep\\d{2,7}")) return episode(h, numOf(low), "剧集 ep" + numOf(low));
            return h;
        }
        if (low.contains("b23.tv") || low.contains("bili2233")) {
            h.kind = "short";
            h.label = "短链，打开时自动解析";
            h.ok = true;
            return h;
        }
        String host = hostOf(low);
        // 路径与查询保留原始大小写：BV 号大小写有意义，搜索词也不该被改写。
        String path = pathOf(s);
        String query = queryOf(s);
        if (host.contains("live.bilibili.com")) {
            long room = firstNum(path);
            if (room > 0) {
                h.kind = "live";
                h.num = room;
                h.label = "直播间 " + room;
                h.ok = true;
                return h;
            }
            return h;
        }
        if (host.contains("space.bilibili.com")) {
            long mid = firstNum(path);
            if (mid > 0) {
                boolean dyn = path.contains("/dynamic") || path.contains("/t/");
                h.kind = dyn ? "userdyn" : "space";
                h.num = mid;
                h.label = (dyn ? "用户动态 " : "UP 主空间 ") + mid;
                h.ok = true;
                return h;
            }
            return h;
        }
        if (host.contains("bangumi.bilibili.com")) {
            long season = firstNum(path);
            if (season > 0) return bangumi(h, season, "番剧 " + season);
            return h;
        }
        // www / m / api 之外的主站路径
        if (path.contains("/bangumi/play/")) {
            String tail = lastSegment(path);
            if (tail.startsWith("ss") || tail.startsWith("md")) return bangumi(h, numOf(tail), "番剧 " + tail);
            if (tail.startsWith("ep")) return episode(h, numOf(tail), "剧集 " + tail);
            return h;
        }
        if (path.contains("/video/")) {
            String id = afterSegment(path, "/video/");
            String idLow = id.toLowerCase(java.util.Locale.ROOT);
            if (idLow.startsWith("bv")) {
                String bv = "BV" + id.substring(2);   // bvid 大小写有意义，只规范前缀
                return video(h, bv, "视频 " + bv);
            }
            if (idLow.startsWith("av")) return video(h, idLow, "视频 " + idLow.toUpperCase(java.util.Locale.ROOT));
            return h;
        }
        if (path.startsWith("/opus/") || path.contains("/opus/")) {
            long dyn = firstNum(path);
            if (dyn > 0) {
                h.kind = "dyn";
                h.num = dyn;
                h.label = "动态 " + dyn;
                h.ok = true;
                return h;
            }
        }
        if (path.startsWith("/read/") || path.contains("/read/")) {
            long id = firstNum(afterSegment(path, "/read/"));
            h.kind = "read";
            h.num = id;
            h.label = "专栏 cv" + id;
            h.ok = id > 0;
            return h;
        }
        if (path.startsWith("/search") || path.contains("/search/")) {
            String kw = param(query, "keyword");
            if (kw.isEmpty()) kw = param(query, "q");
            if (!kw.isEmpty()) {
                h.kind = "search";
                h.code = kw;
                h.label = "搜索「" + kw + "」";
                h.ok = true;
                return h;
            }
        }
        if (path.startsWith("/v/popular") || path.startsWith("/v/rank") || path.startsWith("/popular")) {
            h.kind = "popular";
            h.label = "热门排行";
            h.ok = true;
            return h;
        }
        if (path.startsWith("/list/watchlater")) {
            h.kind = "watchlater";
            h.label = "稍后再看";
            h.ok = true;
            return h;
        }
        if (path.startsWith("/medialist") || path.startsWith("/list/")) {
            h.kind = "fav";
            h.label = "收藏夹";
            h.ok = true;
            return h;
        }
        if (path.startsWith("/festival")) {
            h.kind = "popular";
            h.label = "活动页（跳到热门去看内容）";
            h.ok = true;
            return h;
        }
        return h;
    }

    /** 完整打开：短链先跟 302，再把识别结果变成 Intent。 */
    public static boolean open(final Activity act, String raw) {
        final String s = raw == null ? "" : stripText(raw);
        if (s.isEmpty() || !looks(s)) return false;
        Ui.bg(() -> {
            Intent target = null;
            String err = null;
            String url = null;
            try {
                url = expand(s);
                target = route(act, url);
            } catch (Throwable t) {
                err = Ui.msg(t, "链接解析失败");
            }
            final Intent in = target;
            final String e = err;
            final String u = url;
            Ui.ui(() -> {
                if (in != null) {
                    act.startActivity(in);
                } else if (u != null && u.toLowerCase(java.util.Locale.ROOT).startsWith("http")) {
                    // 认不出具体页面（活动页、话题页等）就用内置浏览器打开，别把用户挡在外面
                    act.startActivity(BrowserActivity.intent(act, u));
                } else {
                    Ui.toast(act, e != null ? e : "没认出这个链接");
                }
            });
        });
        return true;
    }

    /** 分享文案里可能夹着"【标题】 https://b23.tv/xxx"，把链接抠出来。 */
    public static String stripText(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        int at = s.toLowerCase(java.util.Locale.ROOT).indexOf("http");
        if (at < 0) return s;
        String tail = s.substring(at);
        // 分享文案常用空格/换行/中文标点收尾，不能把后面的说明一起塞进 URL。
        for (int i = 0; i < tail.length(); i++) {
            char c = tail.charAt(i);
            if (Character.isWhitespace(c) || c == '，' || c == '。' || c == '、'
                    || c == '；' || c == '）' || c == '】' || c == '」') {
                return tail.substring(0, i).trim();
            }
        }
        return tail.trim();
    }

    private static String expand(String s) {
        String url = s;
        if (!url.toLowerCase(java.util.Locale.ROOT).startsWith("http")) url = "https://" + url;
        for (int i = 0; i < 4; i++) {
            String low = url.toLowerCase(java.util.Locale.ROOT);
            if (!low.contains("b23.tv") && !low.contains("bili2233")) break;
            String loc = Net.redirect(url);
            if (loc.isEmpty()) break;
            url = loc.startsWith("http") ? loc : "https://" + loc;
        }
        return url;
    }

    private static Intent route(Activity act, String url) throws java.io.IOException {
        Hit h = detect(url);
        if (!h.ok) throw new java.io.IOException("没认出这个链接");
        switch (h.kind) {
            case "video": {
                String bvid = h.code;
                if (bvid.toLowerCase(java.util.Locale.ROOT).startsWith("av")) bvid = av2bv(numOf(bvid));
                Intent i = new Intent(act, VideoDetailActivity.class);
                i.putExtra("bvid", bvid);
                i.putExtra("cid", 0L);
                i.putExtra("title", "");
                return i;
            }
            case "bangumi":
                return BangumiDetailActivity.intent(act, h.num, "");
            case "ep": {
                long season = BiliApi.seasonOfEp(h.num);
                if (season <= 0) throw new java.io.IOException("这个剧集找不到所属番剧");
                return BangumiDetailActivity.intent(act, season, "");
            }
            case "live":
                return LiveRoomActivity.intent(act, h.num, "直播间 " + h.num);
            case "space":
                return SpaceActivity.intent(act, h.num, "");
            case "userdyn":
                return DynamicsActivity.intent(act, h.num, "");
            case "dyn":
                return DynamicDetailActivity.intent(act, h.num);
            case "search":
                return SearchActivity.intent(act, h.code);
            case "popular":
                return FeedActivity.intent(act, "popular", "热门", 0, "");
            case "fav":
                return FeedActivity.intent(act, "favfolders", "收藏夹", 0, "");
            case "watchlater":
                return FeedActivity.intent(act, "watchlater", "稍后再看", 0, "");
            case "read":
                return ArticleActivity.intent(act, h.num);
            default:
                throw new java.io.IOException("没认出这个链接");
        }
    }

    /* ---------------- 字符串小工具 ---------------- */

    private static Hit video(Hit h, String code, String label) {
        h.kind = "video";
        h.code = code;
        h.label = label;
        h.ok = true;
        return h;
    }

    private static Hit bangumi(Hit h, long id, String label) {
        h.kind = "bangumi";
        h.num = id;
        h.label = label;
        h.ok = id > 0;
        return h;
    }

    private static Hit episode(Hit h, long id, String label) {
        h.kind = "ep";
        h.num = id;
        h.label = label;
        h.ok = id > 0;
        return h;
    }

    private static String hostOf(String url) {
        try {
            String rest = url.substring(url.indexOf("//") + 2);
            int cut = rest.length();
            for (int i = 0; i < rest.length(); i++) {
                char c = rest.charAt(i);
                if (c == '/' || c == '?' || c == '#') {
                    cut = i;
                    break;
                }
            }
            return rest.substring(0, cut).toLowerCase(java.util.Locale.ROOT);
        } catch (Throwable t) {
            return "";
        }
    }

    private static String pathOf(String url) {
        try {
            String rest = url.substring(url.indexOf("//") + 2);
            int q = rest.indexOf('?');
            if (q >= 0) rest = rest.substring(0, q);
            int h = rest.indexOf('/');
            if (h < 0) return "/";
            String p = rest.substring(h);
            int hash = p.indexOf('#');
            return hash >= 0 ? p.substring(0, hash) : p;
        } catch (Throwable t) {
            return "/";
        }
    }

    private static String queryOf(String url) {
        try {
            int q = url.indexOf('?');
            if (q < 0) return "";
            String s = url.substring(q + 1);
            int hash = s.indexOf('#');
            return hash >= 0 ? s.substring(0, hash) : s;
        } catch (Throwable t) {
            return "";
        }
    }

    private static String param(String query, String key) {
        for (String kv : query.split("&")) {
            int eq = kv.indexOf('=');
            if (eq <= 0) continue;
            if (kv.substring(0, eq).equals(key)) {
                try {
                    return java.net.URLDecoder.decode(kv.substring(eq + 1), "UTF-8");
                } catch (Throwable t) {
                    return kv.substring(eq + 1);
                }
            }
        }
        return "";
    }

    private static String lastSegment(String path) {
        String p = path;
        int hash = p.indexOf('#');
        if (hash >= 0) p = p.substring(0, hash);
        String[] parts = p.split("/");
        for (int i = parts.length - 1; i >= 0; i--) {
            if (!parts[i].isEmpty()) return parts[i];
        }
        return "";
    }

    private static String afterSegment(String path, String key) {
        int at = path.indexOf(key);
        if (at < 0) return "";
        String rest = path.substring(at + key.length());
        int slash = rest.indexOf('/');
        if (slash >= 0) rest = rest.substring(0, slash);
        return rest;
    }

    private static long firstNum(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isDigit(c)) sb.append(c);
            else if (sb.length() > 0) break;
        }
        return sb.length() == 0 ? 0 : numOf(sb.toString());
    }

    /** av 号换算 BV 号（B 站公开的位移算法，完全离线，不用请求接口）。 */
    public static String av2bv(long av) {
        long x = (av ^ 177451812L) + 8728348608L;
        char[] bv = "BV1  4 1 7  ".toCharArray();
        int[] pos = {11, 10, 3, 8, 4, 6};
        for (int i = 0; i < 6; i++) {
            bv[pos[i]] = AV_TAB.charAt((int) ((x / (long) Math.pow(58, i)) % 58));
        }
        return new String(bv);
    }

    /** BV 号换算 av 号（av2bv 的逆运算，纯本地计算）。 */
    public static long bv2av(String bv) {
        if (bv == null || bv.length() < 12) return 0;
        int[] pos = {11, 10, 3, 8, 4, 6};
        long x = 0;
        for (int i = 0; i < 6; i++) {
            int idx = AV_TAB.indexOf(bv.charAt(pos[i]));
            if (idx < 0) return 0;
            x += (long) idx * (long) Math.pow(58, i);
        }
        return (x - 8728348608L) ^ 177451812L;
    }

    private static long numOf(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isDigit(c)) sb.append(c);
        }
        if (sb.length() == 0) return 0;
        try {
            return Long.parseLong(sb.toString());
        } catch (Throwable t) {
            return 0;
        }
    }
}
