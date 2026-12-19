package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 哔哩哔哩漫画推荐：本地筛选标题/作者，按评论数排序，点开走官方网页阅读。 */
public class MangaActivity extends Activity {
    private LinearLayout list, chips, styleRow;
    private ScrollView scroll;
    private TextView more, count;
    private android.widget.EditText search;
    private final List<Models.Item> all = new ArrayList<>();
    private final List<Models.Item> shown = new ArrayList<>();
    private int page = 1;
    private boolean loading, end;
    private int sortMode; // 0 推荐 / 1 评论最多 / 2 标题
    private String style = "全部";

    public static Intent intent(Context c) {
        return new Intent(c, MangaActivity.class);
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
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        TextView refresh = Ui.pill(this, "刷", false);
        refresh.setOnClickListener(v -> reloadAll());
        body.addView(Ui.topBar(this, "漫画推荐", v -> finish(), refresh));

        search = field("搜标题 / 作者");
        search.setTextSize(9);
        body.addView(search, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 27)));

        chips = Ui.row(this);
        chips.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        TextView hot = Ui.chip(this, sortName());
        hot.setOnClickListener(v -> {
            sortMode = (sortMode + 1) % 3;
            hot.setText(sortName());
            render();
        });
        chips.addView(hot);
        count = Ui.text(this, "", 8, Ui.SUB);
        count.setGravity(Gravity.CENTER_VERTICAL);
        count.setPadding(Ui.dp(this, 6), 0, 0, 0);
        chips.addView(count, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        body.addView(chips);

        styleRow = Ui.row(this);
        styleRow.setPadding(0, 0, 0, Ui.dp(this, 3));
        android.widget.HorizontalScrollView styleScroll = new android.widget.HorizontalScrollView(this);
        styleScroll.setHorizontalScrollBarEnabled(false);
        styleScroll.addView(styleRow);
        body.addView(styleScroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 23)));

        scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 14));
        scroll.addView(list);
        body.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        more = Ui.button(this, "加载更多");
        more.setOnClickListener(v -> {
            if (!loading && !end) load();
        });
        body.addView(more, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 27)));

        TextWatcher tw = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { render(); }
            public void afterTextChanged(Editable s) {}
        };
        search.addTextChangedListener(tw);

        root.addView(body, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private android.widget.EditText field(String hint) {
        android.widget.EditText e = new android.widget.EditText(this);
        e.setSingleLine(true);
        e.setTextSize(9);
        e.setTextColor(Ui.TEXT);
        e.setHintTextColor(Ui.SUB);
        e.setHint(hint);
        e.setBackground(Ui.stroke(Ui.BG2, Ui.LINE, 8, this));
        e.setPadding(Ui.dp(this, 7), 0, Ui.dp(this, 7), 0);
        e.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        e.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        return e;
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
                got = BiliApi.mangaHome(p);
            } catch (Throwable t) {
                err = Ui.msg(t, "漫画读取失败");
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
                } else {
                    all.addAll(data);
                    page++;
                    more.setText("加载更多");
                }
                render();
            });
        });
    }

    private void render() {
        if (list == null) return;
        String q = search == null || search.getText() == null ? "" : search.getText().toString().trim();
        shown.clear();
        for (Models.Item it : all) {
            if (q.isEmpty() || it.title.contains(q) || it.sub.contains(q)) shown.add(it);
        }
        if (!"全部".equals(style)) {
            java.util.Iterator<Models.Item> it = shown.iterator();
            while (it.hasNext()) {
                Models.Item x = it.next();
                if (x.style == null || !x.style.contains(style)) it.remove();
            }
        }
        if (sortMode == 1) Collections.sort(shown, (a, b) -> b.count - a.count);
        else if (sortMode == 2) Collections.sort(shown, (a, b) -> a.title.compareTo(b.title));
        list.removeAllViews();
        count.setText("共 " + shown.size() + " 部");
        if (shown.isEmpty()) {
            list.addView(Cards.empty(this, all.isEmpty() ? "正在读取漫画…" : "没有匹配的漫画"));
            return;
        }
        buildStyles();
        for (Models.Item it : shown) list.addView(card(it), Cards.fullWidth(this, 4));
    }

    private String sortName() {
        return new String[]{"推荐顺序", "评论最多", "标题 A-Z"}[sortMode];
    }

    private void buildStyles() {
        if (styleRow == null) return;
        java.util.LinkedHashSet<String> names = new java.util.LinkedHashSet<>();
        names.add("全部");
        for (Models.Item it : all) {
            if (it.style == null || it.style.isEmpty()) continue;
            for (String n : it.style.split(" / ")) if (!n.trim().isEmpty()) names.add(n.trim());
        }
        styleRow.removeAllViews();
        for (final String n : names) {
            TextView chip = Ui.chip(this, n);
            chip.setTextColor(n.equals(style) ? Ui.ACCENT : Ui.SUB);
            chip.setBackground(Ui.stroke(Ui.BG2, Ui.LINE, 9, this));
            chip.setOnClickListener(v -> {
                style = n;
                render();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 20));
            lp.rightMargin = Ui.dp(this, 3);
            styleRow.addView(chip, lp);
        }
    }

    private void reloadAll() {
        page = 1;
        end = false;
        loading = false;
        all.clear();
        more.setVisibility(View.VISIBLE);
        load();
    }

    private View card(final Models.Item it) {
        LinearLayout row = Ui.row(this);
        row.setBackground(Ui.glass(this, 13));
        row.setPadding(Ui.dp(this, 7), Ui.dp(this, 6), Ui.dp(this, 7), Ui.dp(this, 6));
        ImageView cover = new Cards.RoundImageView(this, 8);
        cover.setBackgroundColor(Ui.BG2);
        ImageLoader.load(it.cover, cover, Ui.dp(this, 40));
        row.addView(cover, Ui.lp(Ui.dp(this, 35), Ui.dp(this, 46)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 7), 0, 0, 0);
        col.addView(Ui.bold(this, Ui.ellipsis(it.title, 20), 9.5f, Ui.TEXT));
        col.addView(Ui.text(this, Ui.ellipsis(it.sub, 40), 7.5f, Ui.SUB), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        row.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        row.setOnClickListener(v -> Links.open(this, it.key));
        Ui.longPress(row, v -> {
            Sheet.list(this, Ui.ellipsis(it.title, 16), new String[]{"复制标题", "复制链接", "分享", "在浏览器打开"}, -1, w -> {
                if (w == 0) Ui.copyToClipboard(this, it.title);
                else if (w == 1) Ui.copyToClipboard(this, it.key);
                else if (w == 2) {
                    android.content.Intent send = new android.content.Intent(android.content.Intent.ACTION_SEND);
                    send.setType("text/plain");
                    send.putExtra(android.content.Intent.EXTRA_TEXT, it.title + " " + it.key);
                    startActivity(android.content.Intent.createChooser(send, "分享漫画"));
                } else Links.open(this, it.key);
            });
            return true;
        });
        return row;
    }
}
