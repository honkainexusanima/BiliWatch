package com.bili.watch;

import android.app.Activity;
import android.content.Intent;

/** 各列表共用的视频长按操作，避免每个页面重复写一套复制/分享/稍后再看。 */
public final class VideoActions {
    private VideoActions() {}

    public static void menu(final Activity a, final Models.Video v) {
        String[] items = {"播放", "复制标题", "复制 BV 号", "复制链接",
                "加入稍后再看", "打开 UP 空间"};
        Sheet.list(a, Ui.ellipsis(v.title, 14), items, -1, w -> {
            switch (w) {
                case 0:
                    open(a, v);
                    break;
                case 1:
                    Ui.copyToClipboard(a, v.title);
                    break;
                case 2:
                    Ui.copyToClipboard(a, v.bvid);
                    break;
                case 3:
                    Ui.copyToClipboard(a, "https://www.bilibili.com/video/" + v.bvid);
                    break;
                case 4:
                    Ui.bg(() -> {
                        try {
                            BiliApi.addWatchLater(v.aid);
                            Ui.ui(() -> Ui.toast(a, "已加入稍后再看"));
                        } catch (Throwable t) {
                            Ui.ui(() -> Ui.toast(a, "加入失败：" + t.getMessage()));
                        }
                    });
                    break;
                default:
                    a.startActivity(SpaceActivity.intent(a, v.mid, v.owner));
                    break;
            }
        });
    }

    public static void open(Activity a, Models.Video v) {
        Intent i = new Intent(a, VideoDetailActivity.class);
        i.putExtra("bvid", v.bvid);
        i.putExtra("cid", v.cid);
        i.putExtra("title", v.title);
        i.putExtra("cover", v.cover);
        i.putExtra("owner", v.owner);
        a.startActivity(i);
    }
}
