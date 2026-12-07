package com.bili.watch;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 创作中心：UP 主数据总览。 */
public class UpStatActivity extends Activity {
    private LinearLayout list;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        load();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        page.addView(Ui.topBar(this, "创作中心", v -> finish(), null));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 12));
        scroll.addView(list);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void load() {
        list.removeAllViews();
        list.addView(Cards.empty(this, "正在拉取创作数据…"));
        Ui.bg(() -> {
            long mid = 0;
            try {
                mid = Long.parseLong(Prefs.get("active_mid", "0"));
            } catch (Throwable ignored) {
            }
            long[] st = null;
            String err = null;
            try {
                st = BiliApi.upStat(mid);
            } catch (Throwable t) {
                err = t.getMessage() == null ? "获取失败" : t.getMessage();
            }
            final long[] fs = st;
            final String fe = err;
            Ui.ui(() -> render(fs, fe));
        });
    }

    private void render(long[] st, String err) {
        list.removeAllViews();
        if (st == null) {
            list.addView(Cards.empty(this, err == null ? "获取失败" : err));
            return;
        }
        LinearLayout head = Ui.row(this);
        head.setBackground(Ui.glass(this, 16));
        head.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView face = new Cards.RoundImageView(this, 22);
        face.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(Prefs.get("active_avatar", ""), face, Ui.dp(this, 44));
        head.addView(face, Ui.lp(Ui.dp(this, 42), Ui.dp(this, 42)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 9), 0, 0, 0);
        col.addView(Ui.bold(this, Prefs.get("active_name", "UP 主"), 12, Ui.TEXT));
        TextView sub = Ui.text(this, "UID " + Prefs.get("active_mid", "0") + " · 数据来自 space/upstat", 8, Ui.SUB);
        sub.setPadding(0, Ui.dp(this, 3), 0, 0);
        col.addView(sub);
        head.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        list.addView(head, Cards.fullWidth(this, 4));

        list.addView(Cards.section(this, "内容数据"));
        list.addView(statRow("投稿视频", st[0]), Cards.fullWidth(this, 5));
        list.addView(statRow("总播放量", st[3]), Cards.fullWidth(this, 5));
        list.addView(statRow("获赞数", st[4]), Cards.fullWidth(this, 5));

        list.addView(Cards.section(this, "关系数据"));
        list.addView(statRow("粉丝", st[1]), Cards.fullWidth(this, 5));
        list.addView(statRow("关注", st[2]), Cards.fullWidth(this, 5));

        TextView mine = Ui.button(this, "查看我的投稿");
        mine.setOnClickListener(v -> {
            long mid = 0;
            try {
                mid = Long.parseLong(Prefs.get("active_mid", "0"));
            } catch (Throwable ignored) {
            }
            startActivity(FeedActivity.intent(this, "up", Prefs.get("active_name", "我的投稿"), mid, ""));
        });
        list.addView(mine, Cards.fullWidth(this, 8));
    }

    private View statRow(String label, long value) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 12));
        card.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
        card.addView(Ui.text(this, label, 9.5f, Ui.SUB), Ui.lp(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView v2 = Ui.bold(this, value < 0 ? "—" : Ui.num(value), 11, Ui.TEXT);
        card.addView(v2);
        return card;
    }
}
