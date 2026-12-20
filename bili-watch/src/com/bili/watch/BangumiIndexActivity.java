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
import android.widget.TextView;

import java.util.List;

/** 番剧索引：番剧/国创/电影/纪录片/电视剧 × 6 种排序 × 连载状态。 */
public class BangumiIndexActivity extends Activity {
    private static final String[] TYPES = {"番剧", "国创", "电影", "纪录片", "电视剧"};
    private static final int[] TYPE_IDS = {1, 4, 2, 3, 5};
    private static final String[] SORTS = {"最近更新", "追番人数", "播放最多", "追番最多", "评分最高", "最新开播"};
    private static final int[] SORT_IDS = {0, 1, 2, 3, 4, 5};
    private static final String[] FINISH = {"全部", "连载", "完结"};
    private static final int[] FINISH_IDS = {-1, 0, 1};

    private int type = 1;
    private int sort = 0;
    private int finish = -1;
    private int page = 1;
    private boolean loading;
    private boolean end;
    private LinearLayout list;
    private TextView sortChip;
    private TextView finishChip;
    private TextView more;

    public static Intent intent(Context c) {
        return new Intent(c, BangumiIndexActivity.class);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        load(1);
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        body.addView(Ui.topBar(this, "番剧索引", v -> finish(), null));

        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = Ui.row(this);
        for (int i = 0; i < TYPES.length; i++) {
            final int idx = i;
            TextView c = Ui.pill(this, TYPES[i], TYPE_IDS[i] == type);
            c.setOnClickListener(v -> {
                if (TYPE_IDS[idx] == type) return;
                type = TYPE_IDS[idx];
                for (int k = 0; k < row.getChildCount(); k++) {
                    View ch = row.getChildAt(k);
                    if (ch instanceof TextView) {
                        Ui.pillSet((TextView) ch, TYPE_IDS[k] == type);
                    }
                }
                load(1);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 22));
            lp.rightMargin = Ui.dp(this, 4);
            row.addView(c, lp);
        }
        hs.addView(row);
        body.addView(hs, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 26)));

        LinearLayout filters = Ui.row(this);
        sortChip = Ui.chip(this, "排序：" + SORTS[0]);
        sortChip.setOnClickListener(v -> {
            int at = 0;
            for (int i = 0; i < SORT_IDS.length; i++) if (SORT_IDS[i] == sort) at = i;
            at = (at + 1) % SORTS.length;
            sort = SORT_IDS[at];
            sortChip.setText("排序：" + SORTS[at]);
            Ui.pillSet(sortChip, sort != 0);
            load(1);
        });
        finishChip = Ui.chip(this, "状态：全部");
        finishChip.setOnClickListener(v -> {
            int at = 0;
            for (int i = 0; i < FINISH_IDS.length; i++) if (FINISH_IDS[i] == finish) at = i;
            at = (at + 1) % FINISH.length;
            finish = FINISH_IDS[at];
            finishChip.setText("状态：" + FINISH[at]);
            Ui.pillSet(finishChip, finish != -1);
            load(1);
        });
        filters.addView(sortChip);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        flp.leftMargin = Ui.dp(this, 4);
        filters.addView(finishChip, flp);
        body.addView(filters, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        android.widget.ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 6));
        scroll.addView(list);
        body.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        more = Ui.button(this, "加载更多");
        more.setOnClickListener(v -> load(page + 1));
        body.addView(more, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 28)));
        root.addView(body, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void load(final int p) {
        if (loading) return;
        loading = true;
        more.setText("加载中…");
        Ui.bg(() -> {
            List<Models.Item> got = null;
            String err = null;
            try {
                got = BiliApi.bangumiIndex(type, sort, finish, p);
            } catch (Throwable t) {
                err = Ui.msg(t, "索引读取失败");
            }
            final List<Models.Item> data = got;
            final String e = err;
            Ui.ui(() -> {
                loading = false;
                more.setText("加载更多");
                if (data == null) {
                    more.setVisibility(View.GONE);
                    if (list.getChildCount() == 0) {
                        TextView retry = Cards.empty(this, e + "\n\n点这里重试");
                        retry.setOnClickListener(v -> load(p));
                        list.addView(retry);
                    }
                    return;
                }
                if (p == 1) list.removeAllViews();
                if (data.isEmpty()) {
                    more.setVisibility(View.GONE);
                    if (p == 1) list.addView(Cards.empty(this, "这个筛选下没有作品"));
                    else Ui.toast(this, "没有更多了");
                    return;
                }
                page = p;
                for (Models.Item it : data) list.addView(card(it), Cards.fullWidth(this, 5));
                more.setVisibility(data.size() < 20 ? View.GONE : View.VISIBLE);
            });
        });
    }

    private View card(final Models.Item it) {
        LinearLayout row = Ui.row(this);
        row.setBackground(Ui.glass(this, 14));
        row.setPadding(Ui.dp(this, 7), Ui.dp(this, 6), Ui.dp(this, 7), Ui.dp(this, 6));
        ImageView cover = new Cards.RoundImageView(this, 10);
        cover.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(it.cover, cover, Ui.dp(this, 60));
        row.addView(cover, Ui.lp(Ui.dp(this, 60), Ui.dp(this, 84)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 8), 0, 0, 0);
        col.addView(Ui.bold(this, Ui.ellipsis(it.title, 18), 10, Ui.TEXT));
        TextView sub = Ui.text(this, it.sub, 8, Ui.SUB);
        sub.setPadding(0, Ui.dp(this, 2), 0, 0);
        col.addView(sub);
        LinearLayout tags = Ui.row(this);
        tags.setPadding(0, Ui.dp(this, 3), 0, 0);
        tags.addView(Ui.pill(this, it.count == 1 ? "完结" : "连载", it.count == 1));
        if (!it.key.isEmpty()) {
            TextView order = Ui.text(this, it.key, 7.5f, Ui.ACCENT2);
            order.setPadding(Ui.dp(this, 4), 0, 0, 0);
            tags.addView(order);
        }
        col.addView(tags);
        row.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        row.addView(Ui.text(this, "›", 13, Ui.SUB));
        row.setOnClickListener(v -> startActivity(BangumiDetailActivity.intent(this, it.id, it.title)));
        row.setOnLongClickListener(v -> {
            Ui.copyToClipboard(this, it.title);
            Ui.toast(this, "已复制番剧名");
            return true;
        });
        return row;
    }
}
