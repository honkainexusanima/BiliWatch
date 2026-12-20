package com.bili.watch;

import java.util.ArrayList;
import java.util.List;

/** 当前信息流的播放队列，供播放器上下滑切视频使用。 */
public class PlayQueue {
    public static List<Models.Video> items = new ArrayList<>();
    public static int index = -1;

    public static Models.Video at(int i) {
        if (items == null || i < 0 || i >= items.size()) return null;
        return items.get(i);
    }
}
