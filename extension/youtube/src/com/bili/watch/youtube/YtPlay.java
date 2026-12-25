package com.bili.watch.youtube;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;

/**
 * 播放入口：解析出直链后交给主程序 BiliWatch 的播放器（PlayerActivity 串流模式），
 * 扩展自己不再带播放器、不再带 SurfaceView/控制条，包体和功能都不重复。
 */
final class YtPlay {
    static final String MAIN_PKG = "com.bili.watch";
    static final String MAIN_PLAYER = "com.bili.watch.PlayerActivity";

    private YtPlay() {
    }

    static void open(final Activity a, final String videoId, final String title) {
        if (videoId == null || videoId.isEmpty()) return;
        toast(a, "正在解析播放地址…");
        final Yt yt = new Yt(a);
        Thread t = new Thread(() -> {
            final Yt.Play p = yt.play(videoId);
            a.runOnUiThread(() -> {
                if (a.isFinishing()) return;
                Yt.Stream s = p.ok() ? p.best() : null;
                if (s == null) {
                    String why = p.reason == null ? "" : p.reason;
                    if (why.contains("Sign in") || why.contains("bot") || why.contains("机器人")) {
                        why = "当前节点被要求验证身份，换个节点或导入 Cookie";
                    }
                    toast(a, "播不了：" + (why.isEmpty() ? "没有可用直链" : why));
                    return;
                }
                Intent i = new Intent();
                i.setClassName(MAIN_PKG, MAIN_PLAYER);
                i.putExtra("stream_url", s.url);
                String name = title != null && !title.isEmpty() ? title : p.title;
                i.putExtra("title", name == null || name.isEmpty() ? "YouTube" : name);
                i.putExtra("stream_referer", "https://www.youtube.com/");
                i.putExtra("stream_direct", true);
                try {
                    a.startActivity(i);
                } catch (Throwable e) {
                    toast(a, "没找到 BiliWatch 主程序，先装主应用再用扩展播放");
                }
            });
        }, "yt-play");
        t.setDaemon(true);
        t.start();
    }

    private static void toast(Context c, String s) {
        Toast.makeText(c, s, Toast.LENGTH_SHORT).show();
    }
}
