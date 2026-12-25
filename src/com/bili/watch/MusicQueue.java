package com.bili.watch;

import java.util.ArrayList;
import java.util.List;

/** 音乐队列：搜索/榜单/收藏里点「播放全部」后，播放页上/下一首走这里。 */
public final class MusicQueue {
    private static final List<MusicApi.Song> items = new ArrayList<>();
    public static int index = -1;
    public static String label = "";

    private MusicQueue() {
    }

    public static void set(List<MusicApi.Song> list, int start, String name) {
        items.clear();
        if (list != null) items.addAll(list);
        index = Math.max(0, Math.min(start, items.size() - 1));
        label = name == null ? "" : name;
    }

    public static boolean has() {
        return !items.isEmpty();
    }

    public static int size() {
        return items.size();
    }

    public static MusicApi.Song at(int i) {
        if (i < 0 || i >= items.size()) return null;
        return items.get(i);
    }

    public static MusicApi.Song current() {
        return at(index);
    }

    /** 前后翻一首；到头返回 null，不循环。 */
    public static MusicApi.Song move(int step) {
        int t = index + step;
        if (t < 0 || t >= items.size()) return null;
        index = t;
        return items.get(t);
    }

    public static void clear() {
        items.clear();
        index = -1;
        label = "";
    }
}
