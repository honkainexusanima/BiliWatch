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

/** 会员购：演出、展会、漫展门票列表；本地城市/关键词筛选与价格排序。 */
public class ShowActivity extends Activity {
    private static final String[] CITIES = {"全部", "上海", "北京", "广州", "深圳", "成都", "杭州", "武汉", "南京", "西安"};
    private LinearLayout list, chips;
    private TextView more, count;
    private android.widget.EditText search;
    private final List<Models.Item> all = new ArrayList<>();
    private final List<Models.Item> shown = new ArrayList<>();
    private int page = 1;
    private boolean loading, end, hideSold, onlyFree;
    private int sortMode; // 0 默认 / 1 价格低 / 2 价格高 / 3 开场时间
    private String city = "全部";

    public static Intent intent(Context c) {
        return new Intent(c, ShowActivity.class);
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
        body.addView(Ui.topBar(this, "会员购", v -> finish(), refresh));

        search = field("搜演出 / 场馆 / 城市");
        search.setTextSize(9);
        body.addView(search, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 27)));

        chips = Ui.row(this);
        chips.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        TextView price = Ui.chip(this, sortName());
        price.setOnClickListener(v -> {
            sortMode = (sortMode + 1) % 4;
            price.setText(sortName());
            render();
        });
        chips.addView(price);
        TextView ticket = Ui.chip(this, "有票");
        ticket.setOnClickListener(v -> {
            hideSold = !hideSold;
            ticket.setText(hideSold ? "有票" : "全部票态");
            render();
        });
        chips.addView(ticket);
        TextView free = Ui.chip(this, "免费");
        free.setOnClickListener(v -> {
            onlyFree = !onlyFree;
            free.setText(onlyFree ? "只看免费" : "免费");
            render();
        });
        chips.addView(free);
        count = Ui.text(this, "", 8, Ui.SUB);
        count.setGravity(Gravity.CENTER_VERTICAL);
        count.setPadding(Ui.dp(this, 6), 0, 0, 0);
        chips.addView(count, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        body.addView(chips);

        LinearLayout cityRow = Ui.row(this);
        cityRow.setPadding(0, 0, 0, Ui.dp(this, 3));
        for (final String c : CITIES) {
            TextView chip = Ui.chip(this, c);
            chip.setBackground(Ui.stroke(Ui.BG2, Ui.LINE, 9, this));
            chip.setOnClickListener(v -> {
                city = c;
                for (int i = 0; i < cityRow.getChildCount(); i++) {
                    TextView t = (TextView) cityRow.getChildAt(i);
                    t.setTextColor(c.equals(t.getText().toString()) ? Ui.ACCENT : Ui.SUB);
                }
                render();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 20));
            lp.rightMargin = Ui.dp(this, 3);
            cityRow.addView(chip, lp);
        }
        android.widget.HorizontalScrollView cityScroll = new android.widget.HorizontalScrollView(this);
        cityScroll.setHorizontalScrollBarEnabled(false);
        cityScroll.addView(cityRow);
        body.addView(cityScroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 23)));

        ScrollView scroll = Ui.scrollView(this);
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
                got = BiliApi.showList(p);
            } catch (Throwable t) {
                err = Ui.msg(t, "会员购读取失败");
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
            if (!"全部".equals(city) && !it.city.contains(city)) continue;
            if (hideSold && (it.sale.contains("售罄") || it.sale.contains("缺货"))) continue;
            if (onlyFree && it.extra > 0) continue;
            if (!q.isEmpty() && !it.title.contains(q) && !it.sub.contains(q)) continue;
            shown.add(it);
        }
        if (sortMode == 1) Collections.sort(shown, (a, b) -> a.extra - b.extra);
        else if (sortMode == 2) Collections.sort(shown, (a, b) -> b.extra - a.extra);
        else if (sortMode == 3) Collections.sort(shown, (a, b) -> a.sub.compareTo(b.sub));
        list.removeAllViews();
        count.setText("共 " + shown.size() + " 场");
        if (shown.isEmpty()) {
            list.addView(Cards.empty(this, all.isEmpty() ? "正在读取演出…" : "这个筛选下没有演出"));
            return;
        }
        for (Models.Item it : shown) list.addView(card(it), Cards.fullWidth(this, 4));
    }

    private String sortName() {
        return new String[]{"默认顺序", "价格最低", "价格最高", "开场时间"}[sortMode];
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
        row.addView(cover, Ui.lp(Ui.dp(this, 40), Ui.dp(this, 40)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 7), 0, 0, 0);
        col.addView(Ui.bold(this, Ui.ellipsis(it.title, 34), 9, Ui.TEXT));
        col.addView(Ui.text(this, Ui.ellipsis(it.sub, 42), 7.5f, Ui.SUB));
        String money = it.price == null || it.price.isEmpty()
                ? (it.extra > 0 ? "¥" + (it.extra / 100) + " 起" : "")
                : it.price;
        if (!money.isEmpty() || it.count > 0) {
            col.addView(Ui.text(this, (money.isEmpty() ? "" : money)
                    + (it.count > 0 ? " · " + Ui.num(it.count) + " 人想看" : ""), 7.5f, Ui.GOLD));
        }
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
                    startActivity(android.content.Intent.createChooser(send, "分享演出"));
                } else Links.open(this, it.key);
            });
            return true;
        });
        return row;
    }
}
