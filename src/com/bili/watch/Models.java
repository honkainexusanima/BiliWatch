package com.bili.watch;

import java.util.ArrayList;
import java.util.List;

/** 数据模型集中放这里，避免各页面重复解析。 */
public final class Models {
    private Models() {}

    public static class Video {
        public String bvid = "";
        public long aid = 0;
        public long cid = 0;
        public String title = "";
        public String cover = "";
        public String owner = "";
        public String ownerFace = "";
        public long mid = 0;
        public int duration = 0;
        public long view = 0;
        public long danmaku = 0;
        public long like = 0;
        public long pubdate = 0;
        public String desc = "";
        public String tag = "";       // 推荐理由 / 分区 / 关注动态时间
        public long playProgress = 0; // 历史记录进度（秒）
        public int videos = 1;
    }

    public static class Page {
        public long cid;
        public int page;
        public String part = "";
        public int duration;
    }

    /** 通用列表项：收藏夹 / 追番 / 消息 / 私信 / 直播 / 用户 都用它。 */
    public static class Item {
        public long id = 0;
        public String key = "";
        public String title = "";
        public String sub = "";
        public String cover = "";
        public int count = 0;
        public int extra = 0;
        public boolean live = false;

        public Item() {}

        public Item(String title, String sub, String cover) {
            this.title = title;
            this.sub = sub;
            this.cover = cover;
        }
    }

    public static class Detail {
        public Video base = new Video();
        public long coin = 0;
        public long fav = 0;
        public long share = 0;
        public long reply = 0;
        public long follow = 0;
        public boolean liked = false;
        public boolean coined = false;
        public boolean faved = false;
        public String tname = "";
        public List<Page> pages = new ArrayList<>();
    }

    /** 一条图文动态。 */
    public static class Dynamic {
        public long id = 0;
        public String name = "";
        public String face = "";
        public long mid = 0;
        public String text = "";
        public long ctime = 0;
        public int likes = 0;
        public int comments = 0;
        public int forwards = 0;
        public java.util.List<String> pics = new java.util.ArrayList<>();
    }

    /** 一条私信。 */
    public static class Msg {
        public long sender = 0;
        public int type = 1;
        public String text = "";
        public String img = "";
        public long ts = 0;
        public boolean mine = false;
    }

    public static class Comment {
        public String name = "";
        public String face = "";
        public String message = "";
        public long like = 0;
        public long ctime = 0;
        public int replies = 0;
        public long rpid = 0;
        public long oid = 0;
        public java.util.List<String> pics = new java.util.ArrayList<>();
    }

    /** 一条弹幕。 */
    public static class Danmaku {
        public double time = 0;
        public int mode = 1;
        public int color = 0xFFFFFF;
        public String text = "";
    }

    public static class CommentPage {
        public List<Comment> list = new ArrayList<>();
        public int next = 0;
        public boolean end = true;
    }

    public static class PlayInfo {
        public String url = "";
        public List<String> backups = new ArrayList<>();
        public List<Integer> qual = new ArrayList<>();
        public int quality = 0;
        public long size = 0;
        public boolean dash = false;

        public String qualityName() {
            switch (quality) {
                case 6: return "240P";
                case 16: return "360P";
                case 32: return "480P";
                case 64: return "720P";
                case 74: return "720P60";
                case 80: return "1080P";
                case 112: return "1080P+";
                case 116: return "1080P60";
                case 120: return "4K";
                case 125: return "HDR";
                case 126: return "杜比视界";
                default: return quality > 0 ? quality + "P" : "未知";
            }
        }
    }

    /** 直播间天选时刻（抽奖）。 */
    public static class Lottery {
        public long id = 0;
        public long roomId = 0;
        public long giftId = 0;
        public int giftNum = 0;
        public int giftPrice = 0;
        public String giftName = "";
        public String award = "";
        public int num = 0;
        public String danmu = "";
        public String require = "";
        public int status = 0;   // 1 可参与，2 已开奖

        public String text() {
            StringBuilder sb = new StringBuilder(award);
            if (num > 0) sb.append(" × ").append(num);
            if (!require.isEmpty()) sb.append('\n').append("条件：").append(require);
            if (giftPrice > 0) {
                sb.append('\n').append("需送「").append(giftName).append("」").append(giftNum).append(" 个");
            }
            if (!danmu.isEmpty()) sb.append('\n').append("弹幕：").append(danmu);
            return sb.toString();
        }
    }

    public static class User {
        public boolean login = false;
        public long mid = 0;
        public String name = "";
        public String face = "";
        public int level = 0;
        public long coin = 0;
        public long following = 0;
        public long follower = 0;
        public boolean vip = false;
        public long exp = 0;
    }
}
