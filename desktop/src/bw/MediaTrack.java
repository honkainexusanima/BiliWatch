package bw;

import java.io.File;

/** 播放列表里的一个条目：本地文件、网络直链/串流，或 B 站视频取到的流地址。 */
final class MediaTrack {
    String title = "";
    String url = "";
    String author = "";
    String cover = "";
    String referer = "https://www.bilibili.com/";
    String localPath = "";
    long bvidAid;
    long cid;
    long durationMs;

    static MediaTrack local(File f) {
        MediaTrack t = new MediaTrack();
        t.localPath = f.getAbsolutePath();
        t.url = f.getAbsolutePath();
        t.title = f.getName();
        t.referer = "";
        return t;
    }

    static MediaTrack stream(String url, String title) {
        MediaTrack t = new MediaTrack();
        t.url = url;
        t.title = title == null || title.isEmpty() ? url : title;
        t.referer = "";
        return t;
    }

    static MediaTrack bili(String playUrl, String title, String author, String cover, long aid, long cid) {
        MediaTrack t = new MediaTrack();
        t.url = playUrl;
        t.title = title;
        t.author = author;
        t.cover = cover;
        t.bvidAid = aid;
        t.cid = cid;
        return t;
    }

    boolean isLocal() {
        return localPath != null && !localPath.isEmpty();
    }

    boolean isStream() {
        return !isLocal() && (url.startsWith("http://") || url.startsWith("https://")
                || url.startsWith("rtsp://") || url.startsWith("rtmp://") || url.startsWith("mms://"));
    }

    String kindText() {
        if (isLocal()) return "本地";
        if (url.startsWith("rtsp")) return "RTSP";
        if (url.startsWith("rtmp")) return "RTMP";
        if (url.contains(".m3u8")) return "HLS";
        if (url.contains(".mpd")) return "DASH";
        return "网络";
    }

    String subtitle() {
        String who = author == null ? "" : author;
        if (isLocal()) return new File(localPath).getParent();
        if (who.isEmpty()) return kindText();
        return who + " · " + kindText();
    }
}
