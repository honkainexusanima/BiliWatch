package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 番剧 / 国创 / 电影 / 纪录片 / 电视剧 排行榜，对应网页版排行榜里的 PGC 榜。 */
public class PgRankActivity extends Activity {
    private static final String[] NAMES = {"番剧", "国创", "电影", "纪录片", "电视剧"};
    private static final int[] TYPES = {1, 4, 2, 3, 5};

    private int picked = 0;
    private final List<TextView> chips = new ArrayList<>();
    private LinearLayout list;
    private boolean loading;
    private int seq = 0;

    public static Intent intent(Context c) {
        return new Intent(c, PgRankActivity.class);
    }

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
        page.addView(Ui.topBar(this, "番剧影视榜", v -> finish(), null));

        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 3));
        for (int i = 0; i < NAMES.length; i++) {
            final int idx = i;
            TextView c = Ui.pill(this, NAMES[i], i == 0);
            c.setOnClickListener(v -> {
                picked = idx;
                for (int k = 0; k < chips.size(); k++) Ui.pillSet(chips.get(k), k == picked);
                load();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 22));
            lp.setMargins(0, 0, Ui.dp(this, 5), 0);
            row.addView(c, lp);
            chips.add(c);
        }
        android.widget.HorizontalScrollView sc = new android.widget.HorizontalScrollView(this);
        sc.setHorizontalScrollBarEnabled(false);
        sc.addView(row);
        page.addView(sc, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 28)));

        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 10));
        scroll.addView(list);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void load() {
        if (loading) return;
        loading = true;
        final int my = ++seq;
        final int type = TYPES[picked];
        list.removeAllViews();
        list.addView(Ui.text(this, "载入中…", 8, Ui.SUB));
        Ui.bg(() -> {
            List<Models.Item> got = null;
            String err = null;
            try {
                got = BiliApi.pgRank(type);
            } catch (Throwable t) {
                err = Ui.msg(t, "加载失败");
            }
            final List<Models.Item> g = got;
            final String e = err;
            Ui.ui(() -> {
                loading = false;
                if (my != seq) return;
                list.removeAllViews();
                if (e != null) {
                    list.addView(Ui.text(this, e, 9, Ui.SUB));
                    return;
                }
                if (g == null || g.isEmpty()) {
                    list.addView(Ui.text(this, "这个榜暂时没有内容", 9, Ui.SUB));
                    return;
                }
                for (Models.Item it : g) list.addView(row(it), Cards.fullWidth(this, 4));
            });
        });
    }

    private View row(final Models.Item it) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 6), Ui.dp(this, 5), Ui.dp(this, 6), Ui.dp(this, 5));
        card.setGravity(Gravity.CENTER_VERTICAL);

        TextView no = Ui.bold(this, String.valueOf(it.extra),
                13, it.extra <= 3 ? Ui.ACCENT : Ui.SUB);
        no.setGravity(Gravity.CENTER);
        card.addView(no, new LinearLayout.LayoutParams(Ui.dp(this, 20),
                LinearLayout.LayoutParams.WRAP_CONTENT));

        ImageView cover = new ImageView(this);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setBackground(Ui.round(0x18FFFFFF, 6, this));
        ImageLoader.load(it.cover, cover, Ui.dp(this, 62));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                Ui.dp(this, 46), Ui.dp(this, 62));
        clp.leftMargin = Ui.dp(this, 5);
        card.addView(cover, clp);

        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 7), 0, 0, 0);
        TextView t = Ui.bold(this, it.title, 10, Ui.TEXT);
        t.setMaxLines(2);
        col.addView(t);
        col.addView(Ui.text(this, it.sub, 8, Ui.SUB));
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        card.setOnClickListener(v -> startActivity(
                BangumiDetailActivity.intent(this, it.id, it.title)));
        return card;
    }
}
