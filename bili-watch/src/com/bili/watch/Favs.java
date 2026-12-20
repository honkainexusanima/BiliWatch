package com.bili.watch;

import android.app.Activity;
import android.widget.EditText;
import android.widget.LinearLayout;

/** 收藏夹选择：播放页与视频详情页共用同一套逻辑，避免两处各写一份。 */
public final class Favs {

    private Favs() {}

    /** 读收藏夹 → 选一个 → 收藏；新建夹也在里面。done 在成功后回调（可为 null）。 */
    public static void pick(Activity a, long aid, Runnable done) {
        if (!Net.logged()) {
            Ui.toast(a, "先登录再收藏");
            return;
        }
        Ui.bg(() -> {
            java.util.List<Models.Item> fs = null;
            String err = null;
            try {
                fs = BiliApi.favoriteFolders(mid());
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final java.util.List<Models.Item> folders = fs;
            final String e = err;
            Ui.ui(() -> {
                if (e != null) {
                    Ui.toast(a, "读取收藏夹失败：" + e);
                    return;
                }
                if (folders == null || folders.isEmpty()) {
                    newFolder(a, aid, done, null);
                    return;
                }
                String[] names = new String[folders.size() + 1];
                for (int i = 0; i < folders.size(); i++) {
                    names[i] = folders.get(i).title + "（" + folders.get(i).count + "）";
                }
                names[folders.size()] = "新建收藏夹";
                Sheet.list(a, "收藏到哪个收藏夹", names, -1, which -> {
                    if (which >= folders.size()) {
                        newFolder(a, aid, done, folders);
                    } else {
                        put(a, aid, folders.get(which), done);
                    }
                });
            });
        });
    }

    private static void newFolder(Activity a, long aid, Runnable done,
                                  java.util.List<Models.Item> exist) {
        final EditText et = (EditText) Sheet.field(a, "新建收藏夹名称");
        LinearLayout wrap = Ui.col(a);
        wrap.setPadding(Ui.dp(a, 2), Ui.dp(a, 2), Ui.dp(a, 2), 0);
        wrap.addView(et, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 34)));
        Sheet.confirmView(a, "新建收藏夹", wrap, "创建", () -> {
            final String title = et.getText().toString().trim();
            if (title.isEmpty()) {
                Ui.toast(a, "名称不能为空");
                return;
            }
            Ui.bg(() -> {
                long id = 0;
                String err = null;
                try {
                    id = BiliApi.addFavFolder(title);
                } catch (Throwable t) {
                    err = t.getMessage();
                }
                final long fid = id;
                final String e = err;
                Ui.ui(() -> {
                    if (e != null || fid <= 0) {
                        Ui.toast(a, "新建失败：" + (e == null ? "未知错误" : e));
                        return;
                    }
                    Models.Item it = new Models.Item();
                    it.id = fid;
                    it.title = title;
                    put(a, aid, it, done);
                });
            });
        });
    }

    private static void put(Activity a, long aid, Models.Item folder, Runnable done) {
        final long fid = folder.id;
        final String name = folder.title;
        Ui.bg(() -> {
            String err = null;
            String ex = "";
            boolean many = Multi.on() && Multi.targets().size() > 1;
            try {
                if (many) {
                    // 每个账号用自己的默认收藏夹（收藏夹 id 各不相同）
                    ex = Multi.run("fav", () -> BiliApi.fav(aid, Prefs.getLong("DedeUserID", 0)));
                } else {
                    BiliApi.favTo(aid, fid);
                }
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final String e = err;
            final String x = ex;
            Ui.ui(() -> {
                if (e != null) {
                    Ui.toast(a, "收藏失败：" + e);
                    return;
                }
                Ui.toast(a, (many ? "已收藏到各账号默认收藏夹" : "已收藏到「" + name + "」")
                        + (x.isEmpty() ? "" : " · " + x));
                if (done != null) done.run();
            });
        });
    }

    private static long mid() {
        try {
            return Long.parseLong(Prefs.get("DedeUserID"));
        } catch (Throwable ignored) {
            return 0;
        }
    }
}
