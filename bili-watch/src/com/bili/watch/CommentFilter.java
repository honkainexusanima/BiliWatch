package com.bili.watch;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** 评论过滤器：关键词、正则、点赞/回复门槛、图片/链接/长短评论，规则本地保存。 */
public final class CommentFilter {
    public static final String ON = "cf_on";
    public static final String BLACK = "cf_black";
    public static final String WHITE = "cf_white";
    public static final String MIN_LIKE = "cf_min_like";
    public static final String MIN_REPLY = "cf_min_reply";
    public static final String HIDE_UP = "cf_hide_up";
    public static final String HIDE_PIC = "cf_hide_pic";
    public static final String HIDE_LINK = "cf_hide_link";
    public static final String HIDE_LONG = "cf_hide_long";
    public static final String HIDE_SHORT = "cf_hide_short";
    public static final String REGEX = "cf_regex";
    public static final String CASE = "cf_case";

    private CommentFilter() {}

    public static boolean enabled() {
        return Prefs.getBool(ON, false);
    }

    public static List<String> words(String key) {
        List<String> out = new ArrayList<>();
        String s = Prefs.get(key, "");
        for (String line : s.split("\n")) {
            String t = line.trim();
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    public static void setWords(String key, String text) {
        Prefs.set(key, text == null ? "" : text.trim());
    }

    /** true 表示这条评论应被隐藏。 */
    public static boolean hide(Models.Comment c, long upMid) {
        if (!enabled() || c == null) return false;
        String msg = c.message == null ? "" : c.message;
        List<String> white = words(WHITE);
        for (String w : white) {
            if (!w.isEmpty() && contains(msg, w)) return false;
        }
        if (upMid > 0 && Prefs.getBool(HIDE_UP, false) && c.mid == upMid) return true;
        List<String> black = words(BLACK);
        for (String w : black) {
            if (contains(msg, w)) return true;
        }
        int minLike = Prefs.getInt(MIN_LIKE, 0);
        if (minLike > 0 && c.like < minLike) return true;
        int minReply = Prefs.getInt(MIN_REPLY, 0);
        if (minReply > 0 && c.replies < minReply) return true;
        if (Prefs.getBool(HIDE_PIC, false) && c.pics != null && !c.pics.isEmpty()) return true;
        if (Prefs.getBool(HIDE_LINK, false) && looksLikeLink(msg)) return true;
        if (Prefs.getBool(HIDE_LONG, false) && msg.length() > 80) return true;
        if (Prefs.getBool(HIDE_SHORT, false) && msg.length() < 4) return true;
        String rx = Prefs.get(REGEX, "").trim();
        if (!rx.isEmpty()) {
            try {
                int flags = Prefs.getBool(CASE, false) ? 0 : Pattern.CASE_INSENSITIVE;
                if (Pattern.compile(rx, flags).matcher(msg).find()) return true;
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    private static boolean contains(String msg, String w) {
        if (Prefs.getBool(CASE, false)) return msg.contains(w);
        return msg.toLowerCase(java.util.Locale.ROOT).contains(w.toLowerCase(java.util.Locale.ROOT));
    }

    private static boolean looksLikeLink(String s) {
        String t = s.toLowerCase(java.util.Locale.ROOT);
        return t.contains("http://") || t.contains("https://") || t.contains("b23.tv")
                || t.contains("bilibili.com") || t.contains("www.");
    }

    public static String summary() {
        if (!enabled()) return "关闭";
        int n = words(BLACK).size();
        StringBuilder b = new StringBuilder();
        b.append(n).append(" 个屏蔽词");
        if (Prefs.getInt(MIN_LIKE, 0) > 0) b.append(" · 赞≥").append(Prefs.getInt(MIN_LIKE, 0));
        if (Prefs.getBool(HIDE_PIC, false)) b.append(" · 隐藏图片");
        if (Prefs.getBool(HIDE_LINK, false)) b.append(" · 隐藏链接");
        if (!Prefs.get(REGEX, "").trim().isEmpty()) b.append(" · 正则");
        return b.toString();
    }
}
