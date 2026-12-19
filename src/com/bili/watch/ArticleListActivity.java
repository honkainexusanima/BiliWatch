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

import java.util.List;

/** 专栏列表：UP 主空间专栏（分页）与全站专栏排行榜共用。 */
public class ArticleListActivity extends Activity {
    private static final int MODE_SPACE = 0;
    private static final int MODE_RANK = 1;

    private int mode = MODE_SPACE;
    private long mid = 0;
    private String name = "";
    private int page = 1;
    private boolean loading;
    private boolean end;
    private int filterId = 0;
    private List<Models.Item> allRank;
    private LinearLayout list;
    private ScrollView scroll;
    private TextView more;

    public static Intent space(Context c, long mid, String name) {
        Intent i = new Intent(c, ArticleListActivity.class);
        i.putExtra("mode", MODE_SPACE);
        i.putExtra("mid", mid);
        i.putExtra("name", name == null ? "" : name);
        return i;
    }

    public static Intent rank(Context c) {
        Intent i = new Intent(c, ArticleListActivity.class);
        i.putExtra("mode", MODE_RANK);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        mode = getIntent().getIntExtra("mode", MODE_SPACE);
        mid = getIntent().getLongExtra("mid", 0);
        String n = getIntent().getStringExtra("name");
        name = n == null ? "" : n;
        Ui.applyMetrics(this);
        setContentView(build());
        load();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        String title = mode == MODE_RANK ? "专栏排行榜"
                : (name.isEmpty() ? "TA 的专栏" : name + " · 专栏");
        body.addView(Ui.topBar(this, title, v -> finish(), null));
        if (mode == MODE_RANK) {
            String[] names = {"全部", "动画", "游戏", "影视", "生活", "兴趣", "同人文", "科技", "笔记", "画师"};
            int[] ids = {0, 2, 1, 28, 3, 29, 16, 17, 41, 43};
            LinearLayout row = Ui.row(this);
            for (int i = 0; i < names.length; i++) {
                final int id = ids[i];
                TextView chip = Ui.pill(this, names[i], filterId == id);
                chip.setTag(id);
                chip.setOnClickListener(v -> {
                    filterId = id;
                    for (int k = 0; k < row.getChildCount(); k++) {
                        View cv = row.getChildAt(k);
                        if (cv instanceof TextView) Ui.pillSet((TextView) cv,
                                id == (Integer) cv.getTag());
                    }
                    if (allRank != null) renderRank();
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.rightMargin = Ui.dp(this, 4);
                row.addView(chip, lp);
            }
            android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            hs.addView(row);
            body.addView(hs, Cards.fullWidth(this, 4));
        }

        scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 20));
        scroll.addView(list);
        body.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        more = Ui.button(this, "加载更多");
        more.setOnClickListener(v -> {
            if (!loading && !end) load();
        });
        body.addView(more, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 28)));
        root.addView(body, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void load() {
        if (loading) return;
        loading = true;
        more.setText("加载中…");
        final int p = page;
        Ui.bg(() -> {
            List<Models.Item> got = null;
            String err = null;
            try {
                got = mode == MODE_RANK ? BiliApi.articleRank() : BiliApi.spaceArticles(mid, p);
            } catch (Throwable t) {
                err = Ui.msg(t, "专栏加载失败");
            }
            final List<Models.Item> data = got;
            final String e = err;
            Ui.ui(() -> {
                loading = false;
                if (data == null) {
                    more.setText("重试");
                    if (list.getChildCount() == 0) list.addView(Cards.empty(this, e));
                    return;
                }
                if (data.isEmpty()) {
                    end = true;
                    more.setVisibility(View.GONE);
                    if (list.getChildCount() == 0) {
                        list.addView(Cards.empty(this, mode == MODE_RANK ? "榜单暂时为空" : "TA 还没写过专栏"));
                    }
                    return;
                }
                if (mode == MODE_RANK) {
                    allRank = data;
                    end = true;
                    more.setVisibility(View.GONE);
                    renderRank();
                } else {
                    for (Models.Item it : data) list.addView(card(it), Cards.fullWidth(this, 4));
                    page++;
                    more.setText("加载更多");
                }
            });
        });
    }

    private void renderRank() {
        list.removeAllViews();
        int shown = 0;
        for (Models.Item it : allRank) {
            if (filterId != 0 && it.extra != filterId) continue;
            list.addView(card(it), Cards.fullWidth(this, 4));
            shown++;
        }
        if (shown == 0) list.addView(Cards.empty(this, "这个分类暂时没有上榜专栏"));
        else list.addView(Cards.section(this, "本期榜单共 " + shown + " 篇"));
    }

    private View card(final Models.Item it) {
        LinearLayout row = Ui.row(this);
        row.setBackground(Ui.glass(this, 14));
        row.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));

        ImageView cover = new Cards.RoundImageView(this, 8);
        cover.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(it.cover, cover, Ui.dp(this, 56));
        row.addView(cover, Ui.lp(Ui.dp(this, 58), Ui.dp(this, 46)));

        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 7), 0, 0, 0);
        col.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.bold(this, Ui.ellipsis(it.title, 30), 9.5f, Ui.TEXT);
        title.setMaxLines(2);
        col.addView(title);
        TextView sub = Ui.text(this, Ui.ellipsis(it.sub, 30), 8, Ui.SUB);
        sub.setPadding(0, Ui.dp(this, 3), 0, 0);
        col.addView(sub);
        row.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        row.setOnClickListener(v -> startActivity(ArticleActivity.intent(this, it.id)));
        Ui.longPress(row, v -> {
            Sheet.list(this, Ui.ellipsis(it.title, 14),
                    new String[]{"打开专栏", "复制标题", "复制链接"}, -1, w -> {
                        if (w == 0) startActivity(ArticleActivity.intent(this, it.id));
                        else if (w == 1) Ui.copyToClipboard(this, it.title);
                        else Ui.copyToClipboard(this, "https://www.bilibili.com/read/cv" + it.id);
                    });
            return true;
        });
        return row;
    }
}
