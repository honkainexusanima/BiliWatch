package com.bili.watch.youtube;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 列表/详情/评论里的单条数据。 */
final class YtItem {
    static final int VIDEO = 0;
    static final int CHANNEL = 1;
    static final int PLAYLIST = 2;
    static final int HEADER = 3;
    static final int COMMENT = 4;

    int type;
    String id = "";        // videoId / channelId / playlistId
    String title = "";
    String sub = "";
    String dur = "";
    String thumb = "";
    String author = "";
    String text = "";      // 评论正文
    int likes;

    static YtItem header(String t) {
        YtItem i = new YtItem();
        i.type = HEADER;
        i.title = t;
        return i;
    }
}
