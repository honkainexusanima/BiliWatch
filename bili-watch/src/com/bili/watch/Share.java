package com.bili.watch;

import android.content.Context;

/**
 * 分享：复制链接之外，还要在服务端登记一次分享（官方分享计数 +1）。
 * 多账号模式下每个参与账号各登记一次；失败只是不提示，不影响复制链接。
 */
final class Share {

    private Share() {}

    /** 登记视频分享；aid 未知或未登录时直接返回。 */
    static void register(Context c, long aid) {
        if (aid <= 0 || !Net.logged()) return;
        final Context app = c.getApplicationContext();
        Ui.bg(() -> {
            String sum = "";
            try {
                sum = Multi.run("share", () -> BiliApi.shareVideo(aid));
            } catch (Throwable t) {
                final String e = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
                Ui.ui(() -> Ui.toast(app, "分享登记失败：" + e));
                return;
            }
            if (sum == null || sum.isEmpty()) Ui.ui(() -> Ui.toast(app, "分享已登记"));
        });
    }
}
