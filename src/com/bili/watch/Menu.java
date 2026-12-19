package com.bili.watch;

import android.app.Activity;
import android.content.Intent;

import java.util.ArrayList;
import java.util.List;

/**
 * 菜单项：统一的元数据表、默认顺序和用户自定义顺序（设置 → 菜单排序 里拖动）。
 * key 一旦定下就不要再改，否则用户已保存的顺序会错位。
 */
final class Menu {

    /** 默认顺序：发现 → 内容 → 我的 → 工具。 */
    static final String[] DEFAULT = {
            "popular", "channel", "explore", "weekly", "bangumiindex", "articlerank", "creator", "medals", "dashboard", "youtube", "manga", "show", "search", "rank", "livearea",
            "dynamics", "followtags", "precious", "message",
            "follow", "fans", "history", "watchlater", "favfolders", "bangumi",
            "space", "cache", "black", "queue", "accounts", "browser", "settings", "about",
            "profile"
    };

    private static final String ORDER = "menu_order";
    private static final String HIDDEN = "menu_hidden";

    private Menu() {}

    static String label(String key) {
        switch (key) {
            case "popular": return "热门";
            case "channel": return "分区";
            case "explore": return "探索";
            case "weekly": return "每周必看";
            case "bangumiindex": return "番剧索引";
            case "articlerank": return "专栏榜";
            case "creator": return "创作中心";
            case "medals": return "粉丝勋章";
            case "youtube": return "YouTube";
            case "manga": return "漫画";
            case "show": return "会员购";
            case "dashboard": return "数据看板";
            case "search": return "搜索";
            case "rank": return "排行榜";
            case "livearea": return "直播";
            case "dynamics": return "动态";
            case "followtags": return "关注分组";
            case "precious": return "入站必刷";
            case "message": return "消息";
            case "follow": return "我的关注";
            case "fans": return "粉丝";
            case "history": return "历史";
            case "watchlater": return "稍后再看";
            case "favfolders": return "收藏夹";
            case "bangumi": return "追番追剧";
            case "space": return "我的空间";
            case "cache": return "缓存清理";
            case "black": return "黑名单";
            case "queue": return "播放队列";
            case "accounts": return "账号";
            case "browser": return "浏览器";
            case "settings": return "设置";
            case "about": return "关于";
            case "profile": return "资料";
            default: return "";
        }
    }

    /** 磁贴上的图标名（Icons 表里的字形名，单字兜底）。 */
    static String glyph(String key) {
        switch (key) {
            case "popular": return "fire";
            case "channel": return "layers";
            case "explore": return "eye";
            case "weekly": return "calendar";
            case "bangumiindex": return "book";
            case "articlerank": return "note";
            case "creator": return "pen";
            case "medals": return "crown";
            case "youtube": return "video";
            case "manga": return "picture";
            case "show": return "gift";
            case "dashboard": return "chart";
            case "search": return "search";
            case "rank": return "sliders";
            case "livearea": return "signal";
            case "dynamics": return "spark";
            case "followtags": return "users";
            case "precious": return "star";
            case "message": return "chat";
            case "follow": return "follow";
            case "fans": return "people";
            case "history": return "clock";
            case "watchlater": return "film";
            case "favfolders": return "bookmark";
            case "bangumi": return "heart";
            case "space": return "home";
            case "cache": return "download";
            case "black": return "ban";
            case "queue": return "queue";
            case "accounts": return "card";
            case "browser": return "globe";
            case "settings": return "gear";
            case "about": return "info";
            case "profile": return "idcard";
            default: return "?";
        }
    }

    static void open(Activity a, String key) {
        long mid = mid();
        switch (key) {
            case "popular":
                a.startActivity(FeedActivity.intent(a, "popular", "热门", 0, ""));
                break;
            case "channel":
                a.startActivity(ChannelActivity.intent(a));
                break;
            case "explore":
                a.startActivity(ExploreActivity.intent(a));
                break;
            case "weekly":
                a.startActivity(WeeklyActivity.intent(a));
                break;
            case "bangumiindex":
                a.startActivity(BangumiIndexActivity.intent(a));
                break;
            case "articlerank":
                a.startActivity(ArticleListActivity.rank(a));
                break;
            case "creator":
                a.startActivity(CreatorActivity.intent(a));
                break;
            case "medals":
                a.startActivity(MedalActivity.intent(a));
                break;
            case "youtube":
                YoutubeExtActivity.open(a);
                break;
            case "manga":
                a.startActivity(MangaActivity.intent(a));
                break;
            case "show":
                a.startActivity(ShowActivity.intent(a));
                break;
            case "dashboard":
                a.startActivity(DashboardActivity.intent(a));
                break;
            case "search":
                a.startActivity(new Intent(a, SearchActivity.class));
                break;
            case "rank":
                a.startActivity(new Intent(a, RankActivity.class));
                break;
            case "livearea":
                a.startActivity(LiveAreaActivity.intent(a));
                break;
            case "dynamics":
                a.startActivity(new Intent(a, DynamicsActivity.class));
                break;
            case "followtags":
                a.startActivity(FollowTagsActivity.intent(a));
                break;
            case "precious":
                a.startActivity(FeedActivity.intent(a, "precious", "入站必刷", 0, ""));
                break;
            case "message":
                a.startActivity(new Intent(a, MessagesActivity.class));
                break;
            case "follow":
                a.startActivity(FeedActivity.intent(a, "follow", "我的关注", mid, ""));
                break;
            case "fans":
                a.startActivity(FeedActivity.intent(a, "fans", "我的粉丝", mid, ""));
                break;
            case "history":
                a.startActivity(FeedActivity.intent(a, "history", "观看历史", 0, ""));
                break;
            case "watchlater":
                a.startActivity(FeedActivity.intent(a, "watchlater", "稍后再看", 0, ""));
                break;
            case "favfolders":
                a.startActivity(FeedActivity.intent(a, "favfolders", "收藏夹", mid, ""));
                break;
            case "bangumi":
                a.startActivity(FeedActivity.intent(a, "bangumi", "追番", mid, "1"));
                break;
            case "space":
                a.startActivity(SpaceActivity.intent(a, mid, "我"));
                break;
            case "cache":
                a.startActivity(new Intent(a, CacheActivity.class));
                break;
            case "black":
                a.startActivity(BlackListActivity.intent(a));
                break;
            case "queue":
                a.startActivity(new Intent(a, QueueActivity.class));
                break;
            case "accounts":
                a.startActivity(new Intent(a, AccountsActivity.class));
                break;
            case "browser":
                BrowserActivity.ask(a);
                break;
            case "settings":
                a.startActivity(new Intent(a, SettingsActivity.class));
                break;
            case "about":
                a.startActivity(AboutActivity.intent(a));
                break;
            case "profile":
                a.startActivity(EditProfileActivity.intent(a));
                break;
            default:
                Ui.toast(a, "这一项还没接上");
                break;
        }
    }

    /** 设置项永远不能折叠，避免把入口藏死后无法恢复。 */
    static boolean canHide(String key) {
        return !"settings".equals(key);
    }

    static List<String> hidden() {
        List<String> out = new ArrayList<>();
        for (String s : Prefs.get(HIDDEN).split(",")) {
            String k = s.trim();
            if (!k.isEmpty() && !out.contains(k) && canHide(k)) out.add(k);
        }
        return out;
    }

    static boolean isHidden(String key) {
        return hidden().contains(key);
    }

    static int hiddenCount() {
        return hidden().size();
    }

    static void toggleHidden(String key) {
        if (!canHide(key)) return;
        List<String> h = hidden();
        if (h.contains(key)) h.remove(key);
        else h.add(key);
        saveHidden(h);
    }

    static void showAll() {
        saveHidden(new ArrayList<>());
    }

    private static void saveHidden(List<String> h) {
        StringBuilder sb = new StringBuilder();
        for (String k : h) {
            if (sb.length() > 0) sb.append(',');
            sb.append(k);
        }
        Prefs.set(HIDDEN, sb.toString());
    }

    /** 菜单实际显示的顺序：在完整顺序里跳过已折叠的项。 */
    static List<String> visible() {
        List<String> out = new ArrayList<>();
        List<String> hide = hidden();
        for (String k : order()) if (!hide.contains(k)) out.add(k);
        return out;
    }

    /** 当前的展示顺序：用户拖动过的顺序在前，缺失的按默认顺序补到末尾。 */
    static List<String> order() {
        List<String> out = new ArrayList<>();
        List<String> known = new ArrayList<>();
        for (String k : DEFAULT) known.add(k);
        for (String s : Prefs.get(ORDER).split(",")) {
            String k = s.trim();
            if (!k.isEmpty() && known.contains(k) && !out.contains(k)) out.add(k);
        }
        for (String k : DEFAULT) if (!out.contains(k)) out.add(k);
        return out;
    }

    static void save(List<String> keys) {
        StringBuilder sb = new StringBuilder();
        for (String k : keys) {
            if (sb.length() > 0) sb.append(',');
            sb.append(k);
        }
        Prefs.set(ORDER, sb.toString());
    }

    static void reset() {
        Prefs.set(ORDER, "");
    }

    static boolean custom() {
        return !Prefs.get(ORDER).isEmpty();
    }

    private static long mid() {
        try {
            return Long.parseLong(Prefs.get("active_mid", "0"));
        } catch (Throwable t) {
            return 0;
        }
    }
}
