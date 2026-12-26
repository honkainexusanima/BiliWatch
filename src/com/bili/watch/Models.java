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

    /** 专栏（文章）。 */
    public static class Article {
        public long id = 0;
        public long mid = 0;
        public String title = "";
        public String cover = "";
        public String author = "";
        public String face = "";
        public String content = "";
        public long view = 0;
        public long like = 0;
        public long coin = 0;
        public long favorite = 0;
        public long share = 0;
        public long reply = 0;
        public long pubdate = 0;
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
        /** 这一条是用户（关注/粉丝/私信/搜索用户），列表按头像 + 昵称 + UID 排版。 */
        public boolean user = false;
        /** 附加展示：漫画题材、会员购票价/售卖状态/城市。 */
        public String style = "";
        public String price = "";
        public String sale = "";
        public String city = "";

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
        public List<String> tags = new ArrayList<>();
        public long seasonId = 0;
        public String seasonTitle = "";
        public boolean interactive = false;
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
        public long voteId = 0;
        public String voteTitle = "";
    }

    /** 一页用户动态（space 动态接口带游标）。 */
    public static class DynamicPage {
        public int code = 0;
        public String offset = "";
        public boolean more = false;
        public java.util.List<Dynamic> items = new java.util.ArrayList<>();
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
        public long mid = 0;
        /** 评论所属业务：1 视频，11 动态，12 专栏。 */
        public int type = 1;
        /** 楼中楼里被回复的那条 rpid（0 表示直接回复根评论）。 */
        public long parent = 0;
        public java.util.List<String> pics = new java.util.ArrayList<>();
        /** 楼中楼预览（主接口自带，最多 3 条）。 */
        public java.util.List<Comment> subs = new java.util.ArrayList<>();
        /** 自己发的（或刚发出还没进服务端列表的）。 */
        public boolean mine;
    }

    /** 一条弹幕。 */
    public static class Danmaku {
        public double time = 0;
        public int mode = 1;
        public int color = 0xFFFFFF;
        /** 字号：官方 18 小 / 25 中 / 36 大，缺省按中号。 */
        public int size = 25;
        public String text = "";
    }

    public static class CommentPage {
        public List<Comment> list = new ArrayList<>();
        public int next = 0;
        public boolean end = true;
        /** 服务端报的总条数，-1 表示没拿到（楼中楼用 page.count）。 */
        public int total = -1;
    }

    public static class PlayInfo {
        public String url = "";
        public List<String> backups = new ArrayList<>();
        public List<Integer> qual = new ArrayList<>();
        public int quality = 0;
        public long size = 0;
        public boolean dash = false;
        public long graphVersion = 0;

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

    /** 清晰度 id → 列表里显示的名字（播放器、下载共用一套）。 */
    public static String qnName(int qn) {
        switch (qn) {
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
            case 127: return "8K";
            default: return qn > 0 ? qn + "P" : "未知";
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
        public long expNext = 0;
        public long bcoin = 0;
        public long vipDue = 0;
        public String birthday = "";
        public String rank = "";
        public String sign = "";
        public long videoCount = 0;
        public long view = 0;
        public long likes = 0;
        /** UP 主的直播间号，0 表示没开播/没有直播间。 */
        public long liveRoom = 0;
        public boolean living = false;
    }

    /** 直播间粉丝勋章。 */
    public static class Medal {
        public String name = "";
        public int level = 0;
        public long roomId = 0;
        public String upName = "";
        public boolean lit = false;
        public long intimacy = 0;
    }

    /** 互动视频的一个选项。 */
    public static class Choice {
        public String text = "";
        public long cid = 0;
        public long edge = 0;
    }

    /** 互动视频当前模块。 */
    public static class Interact {
        public String title = "";
        public long edge = 0;
        public boolean leaf = false;
        public List<Choice> choices = new ArrayList<>();
    }
}
