package com.bili.watch;

/** 与手机端 ChannelActivity.ZONES 一致的 21 个分区（已剔除取不到内容的综艺/课堂）。 */
public final class ChannelZones {
    public static final String[] NAMES = {
            "动画", "番剧", "国创", "音乐", "舞蹈", "游戏", "知识", "科技",
            "运动", "汽车", "生活", "美食", "动物圈", "鬼畜", "时尚", "资讯",
            "娱乐", "影视", "纪录片", "电影", "电视剧"};
    public static final int[] RIDS = {
            1, 13, 168, 3, 129, 4, 36, 188,
            234, 223, 160, 211, 217, 119, 155, 202,
            5, 181, 177, 23, 11};

    /** 服务端排行不可用的分区（番剧、资讯）。 */
    public static boolean hasRank(int rid) {
        return rid != 13 && rid != 202;
    }

    private ChannelZones() {
    }
}
