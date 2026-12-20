package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** 搜索：关键词 + 热搜 + 结果分页。 */
public class SearchActivity extends Activity {
    private EditText input;
    private LinearLayout suggestRow;
    private android.os.Handler debounce;
    private android.widget.HorizontalScrollView suggestScroll;
    private LinearLayout list;
    private ScrollView scroll;
    private String keyword = "";
    private int page = 1;
    private boolean searched;
    private int mode;
    private final TextView[] tabs = new TextView[6];
    private static final String[] TAB_NAMES = {"视频", "番剧", "影视", "直播", "专栏", "用户"};
    private LinearLayout sortRow;
    private LinearLayout filterRow;
    private TextView durationChip;
    private TextView tidChip;
    private String order = "totalrank";
    private int duration = 0;
    private int tid = 0;
    private static final String[] DUR_LABELS = {"时长：全部", "≤10 分", "10-30 分", "30-60 分", ">60 分"};
    private static final int[] DUR_VALUES = {0, 1, 2, 3, 4};
    private static final String[] TID_LABELS = {"分区：全部", "动画", "游戏", "知识", "科技", "生活", "影视"};
    private static final int[] TID_VALUES = {0, 1, 4, 36, 188, 160, 181};
    private static final String[] ORDERS = {"totalrank", "click", "pubdate", "stow"};
    private static final String[] ORDER_LABELS = {"综合", "播放多", "最新", "收藏多"};

    /** 外部带关键词打开（热搜榜点进来用）。 */
    public static Intent intent(Context c, String keyword) {
        Intent i = new Intent(c, SearchActivity.class);
        i.putExtra("keyword", keyword);
        return i;
    }

    public static String historyText() {
        return Prefs.get("search_hist");
    }

    public static void clearHistory() {
        Prefs.set("search_hist", "");
    }

    /** 删除单条搜索历史，其余保持原顺序。 */
    public static void removeHistory(String kw) {
        StringBuilder sb = new StringBuilder();
        for (String s : Prefs.get("search_hist").split("\n")) {
            if (s.trim().isEmpty() || s.equals(kw)) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(s);
        }
        Prefs.set("search_hist", sb.toString());
    }

    private void remember(String kw) {
        if (kw == null || kw.isEmpty()) return;
        java.util.List<String> all = new java.util.ArrayList<>();
        for (String s : Prefs.get("search_hist").split("\n")) {
            if (!s.trim().isEmpty() && !s.equals(kw)) all.add(s);
        }
        all.add(0, kw);
        while (all.size() > 10) all.remove(all.size() - 1);
        StringBuilder sb = new StringBuilder();
        for (String s : all) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(s);
        }
        Prefs.set("search_hist", sb.toString());
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        String kw = getIntent().getStringExtra("keyword");
        if (kw != null && !kw.trim().isEmpty()) {
            input.setText(kw);
            input.setSelection(input.getText().length());
            doSearch(kw.trim());
        } else {
            loadHot();
        }
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.addView(Ui.topBar(this, "搜索", v -> finish(), null));

        LinearLayout row = Ui.row(this);
        row.setBackground(Ui.glass(this, 12));
        row.setPadding(Ui.dp(this, 8), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));

        input = new EditText(this);
        input.setHint("搜视频/UP主/番剧/专栏");
        input.setSingleLine(true);
        input.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.sp(this, 10));
        input.setTextColor(Ui.TEXT);
        input.setHintTextColor(Ui.SUB);
        input.setBackground(null);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        input.setOnEditorActionListener((v, actionId, event) -> {
            doSearch(input.getText().toString().trim());
            return true;
        });
        row.addView(input, Ui.lp(0, Ui.dp(this, 28), 1));

        TextView go = Ui.accentButton(this, "搜索");
        go.setOnClickListener(v -> doSearch(input.getText().toString().trim()));
        row.addView(go, Ui.lp(Ui.dp(this, 46), Ui.dp(this, 28)));
        input.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable e) {
                final String t = e.toString().trim();
                if (!input.hasFocus()) return;
                if (debounce != null) debounce.removeCallbacksAndMessages(null);
                debounce = new android.os.Handler(android.os.Looper.getMainLooper());
                debounce.postDelayed(() -> loadSuggest(t), 300);
            }
        });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(this, 2);
        page.addView(row, rlp);

        suggestRow = Ui.row(this);
        suggestScroll = new android.widget.HorizontalScrollView(this);
        suggestScroll.setHorizontalScrollBarEnabled(false);
        suggestScroll.addView(suggestRow, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT));
        suggestScroll.setVisibility(android.view.View.GONE);
        LinearLayout.LayoutParams sglp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sglp.topMargin = Ui.dp(this, 3);
        page.addView(suggestScroll, sglp);

        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout tabRow = Ui.row(this);
        for (int i = 0; i < TAB_NAMES.length; i++) {
            final int idx = i;
            TextView tb = Ui.pill(this, TAB_NAMES[i], i == 0);
            tb.setOnClickListener(v -> setMode(idx));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.leftMargin = Ui.dp(this, 5);
            tabRow.addView(tb, lp);
            tabs[i] = tb;
        }
        hs.addView(tabRow);
        LinearLayout.LayoutParams tabsLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tabsLp.topMargin = Ui.dp(this, 4);
        page.addView(hs, tabsLp);
        paintTabs();

        sortRow = Ui.row(this);
        for (int i = 0; i < ORDERS.length; i++) {
            final String o = ORDERS[i];
            TextView chip = Ui.chip(this, ORDER_LABELS[i]);
            chip.setOnClickListener(v -> {
                if (order.equals(o)) return;
                order = o;
                paintSort();
                if (searched && !keyword.isEmpty()) doSearch(keyword);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, Ui.dp(this, 4), 0);
            sortRow.addView(chip, lp);
        }
        sortRow.setVisibility(mode == 0 ? View.VISIBLE : View.GONE);
        LinearLayout.LayoutParams sortLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sortLp.topMargin = Ui.dp(this, 4);
        page.addView(sortRow, sortLp);
        paintSort();

        filterRow = Ui.row(this);
        durationChip = Ui.chip(this, DUR_LABELS[0]);
        durationChip.setOnClickListener(v -> {
            int at = 0;
            for (int i = 0; i < DUR_VALUES.length; i++) if (DUR_VALUES[i] == duration) at = i;
            duration = DUR_VALUES[(at + 1) % DUR_VALUES.length];
            durationChip.setText(DUR_LABELS[(at + 1) % DUR_LABELS.length]);
            Ui.pillSet(durationChip, duration != 0);
            if (searched && !keyword.isEmpty()) doSearch(keyword);
        });
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        flp.rightMargin = Ui.dp(this, 4);
        filterRow.addView(durationChip, flp);
        tidChip = Ui.chip(this, TID_LABELS[0]);
        tidChip.setOnClickListener(v -> {
            int at = 0;
            for (int i = 0; i < TID_VALUES.length; i++) if (TID_VALUES[i] == tid) at = i;
            tid = TID_VALUES[(at + 1) % TID_VALUES.length];
            tidChip.setText(TID_LABELS[(at + 1) % TID_LABELS.length]);
            Ui.pillSet(tidChip, tid != 0);
            if (searched && !keyword.isEmpty()) doSearch(keyword);
        });
        filterRow.addView(tidChip, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        filterRow.setVisibility(mode == 0 ? View.VISIBLE : View.GONE);
        LinearLayout.LayoutParams filterLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        filterLp.topMargin = Ui.dp(this, 4);
        page.addView(filterRow, filterLp);

        scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 22));
        scroll.addView(list);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void loadSuggest(String term) {
        if (suggestRow == null) return;
        if (term.isEmpty()) {
            suggestRow.removeAllViews();
            suggestScroll.setVisibility(android.view.View.GONE);
            return;
        }
        Ui.bg(() -> {
            java.util.List<String> words = BiliApi.suggest(term);
            Ui.ui(() -> {
                if (!term.equals(input.getText().toString().trim())) return;
                suggestRow.removeAllViews();
                for (String w : words) {
                    TextView c = Ui.chip(this, Ui.ellipsis(w, 12));
                    c.setOnClickListener(v -> {
                        input.setText(w);
                        input.setSelection(w.length());
                        hideSuggest();
                        doSearch(w);
                    });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    lp.rightMargin = Ui.dp(this, 4);
                    suggestRow.addView(c, lp);
                }
                suggestScroll.setVisibility(words.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);
            });
        });
    }

    private void hideSuggest() {
        if (suggestRow != null) suggestRow.removeAllViews();
        if (suggestScroll != null) suggestScroll.setVisibility(android.view.View.GONE);
    }

    private void loadHot() {
        renderHistory();
        Ui.bg(() -> {
            try {
                final List<String[]> words = BiliApi.hotSearch(30);
                Ui.ui(() -> {
                    if (searched) return;
                    if (words.isEmpty()) {
                        list.addView(Cards.empty(this, "热搜没读出，直接输关键词"));
                        return;
                    }
                    list.addView(Cards.section(this, "bilibili 热搜"));
                    for (int i = 0; i < words.size(); i++) {
                        final String kw = words.get(i)[0];
                        final String tag = words.get(i)[1];
                        final int rank = i + 1;
                        LinearLayout r = Ui.row(this);
                        r.setBackground(Ui.glass(this, 12));
                        r.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
                        TextView no = Ui.bold(this, String.valueOf(rank), 10.5f,
                                rank <= 3 ? Ui.ACCENT : Ui.SUB);
                        r.addView(no, Ui.lp(Ui.dp(this, 22), LinearLayout.LayoutParams.WRAP_CONTENT));
                        TextView name = Ui.text(this, kw, 10, Ui.TEXT);
                        name.setSingleLine(true);
                        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
                        r.addView(name, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                        if (!tag.isEmpty()) {
                            TextView tp = Ui.pill(this, tag, tag.equals("热"));
                            r.addView(tp, Ui.lp(Ui.dp(this, 26), Ui.dp(this, 20)));
                        }
                        r.setOnClickListener(v -> {
                            input.setText(kw);
                            doSearch(kw);
                        });
                        list.addView(r, Cards.fullWidth(this, 4));
                    }
                });
            } catch (Throwable ignored) {
            }
        });
    }

    /** 搜索历史直接铺在空状态顶部，和热搜榜同页。 */
    private void renderHistory() {
        if (searched) return;
        String hist = historyText();
        if (hist.isEmpty()) return;
        list.addView(Cards.section(this, "最近搜索"));
        LinearLayout wrap = Ui.row(this);
        for (String w : hist.split("\n")) {
            if (w.trim().isEmpty()) continue;
            TextView chip = Ui.chip(this, w);
            chip.setOnClickListener(v -> {
                input.setText(w);
                doSearch(w);
            });
            final String word = w;
            Ui.longPress(chip, v -> {
                Sheet.list(this, "搜索历史", new String[]{"删除这条"}, 0, x -> {
                    removeHistory(word);
                    list.removeAllViews();
                    loadHot();
                });
                return true;
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, Ui.dp(this, 4), Ui.dp(this, 4));
            wrap.addView(chip, lp);
        }
        list.addView(wrap);
        TextView clear = Ui.text(this, "清空搜索历史", 8.5f, Ui.SUB);
        clear.setPadding(0, Ui.dp(this, 3), 0, 0);
        clear.setOnClickListener(v -> {
            clearHistory();
            list.removeAllViews();
            loadHot();
        });
        list.addView(clear);
    }

    private void paintTabs() {
        if (tabs[0] == null) return;
        for (int i = 0; i < tabs.length; i++) {
            if (tabs[i] != null) Ui.pillSet(tabs[i], mode == i);
        }
        if (sortRow != null) sortRow.setVisibility(mode == 0 ? View.VISIBLE : View.GONE);
        if (filterRow != null) filterRow.setVisibility(mode == 0 ? View.VISIBLE : View.GONE);
    }


    private void paintSort() {
        if (sortRow == null) return;
        for (int i = 0; i < sortRow.getChildCount(); i++) {
            View v = sortRow.getChildAt(i);
            if (v instanceof TextView) Ui.pillSet((TextView) v, ORDERS[i].equals(order));
        }
    }

    private void setMode(int m) {
        mode = m;
        paintTabs();
        if (sortRow != null) sortRow.setVisibility(m <= 1 ? View.VISIBLE : View.GONE);
        if (filterRow != null) filterRow.setVisibility(m == 0 ? View.VISIBLE : View.GONE);
        if (searched && !keyword.isEmpty()) doSearch(keyword);
    }

    private void doSearch(String kw) {
        hideSuggest();
        if (kw == null || kw.isEmpty()) {
            Ui.toast(this, "先输入关键词");
            return;
        }
        String link = Links.stripText(kw);
        if (Links.looks(link)) {
            remember(link);
            Links.open(this, link);
            searched = true;
            keyword = link;
            return;
        }
        keyword = kw;
        remember(kw);
        searched = true;
        page = 1;
        input.clearFocus();
        list.removeAllViews();
        list.addView(Cards.empty(this, "正在搜索「" + kw + "」…"));
        Ui.bg(() -> {
            try {
                if (mode == 1) {
                    final List<Models.Item> animes = BiliApi.searchBangumi(kw, 1);
                    Ui.ui(() -> renderMedia(animes, "番剧"));
                    return;
                }
                if (mode == 2) {
                    final List<Models.Item> movies = BiliApi.searchMovie(kw, 1);
                    Ui.ui(() -> renderMedia(movies, "影视"));
                    return;
                }
                if (mode == 3) {
                    final List<Models.Item> lives = BiliApi.searchLive(kw, 1);
                    Ui.ui(() -> renderMedia(lives, "直播"));
                    return;
                }
                if (mode == 4) {
                    final List<Models.Item> arts = BiliApi.searchArticle(kw, 1);
                    Ui.ui(() -> renderArticle(arts));
                    return;
                }
                if (mode == 5) {
                    final List<Models.Item> users = BiliApi.searchUser(kw, 1);
                    Ui.ui(() -> renderUsers(users));
                    return;
                }
                final List<Models.Video> data = BiliApi.search(kw, 1, order, duration, tid);
                Ui.ui(() -> render(data, true));
            } catch (Throwable t) {
                final String msg = Ui.msg(t, "搜索失败");
                Ui.ui(() -> {
                    list.removeAllViews();
                    list.addView(Cards.empty(this, msg));
                });
            }
        });
    }

    private void render(List<Models.Video> data, boolean reset) {
        list.removeAllViews();
        if (data.isEmpty()) {
            list.addView(Cards.empty(this, "没有找到相关视频"));
            return;
        }
        for (Models.Video v : data) {
            View row = Cards.video(this, v, x -> {
                Intent i = new Intent(this, VideoDetailActivity.class);
                i.putExtra("bvid", v.bvid);
                i.putExtra("cid", v.cid);
                i.putExtra("title", v.title);
                startActivity(i);
            });
            Ui.longPress(row, x -> {
                Sheet.list(this, Ui.ellipsis(v.title, 14),
                        new String[]{"看详情", "复制标题", "复制链接", "只搜这个 UP",
                                "屏蔽这个 UP"}, 0, w -> {
                            if (w == 0) {
                                Intent i = new Intent(this, VideoDetailActivity.class);
                                i.putExtra("bvid", v.bvid);
                                i.putExtra("cid", v.cid);
                                i.putExtra("title", v.title);
                                startActivity(i);
                            } else if (w == 1) {
                                Ui.copyToClipboard(this, v.title);
                            } else if (w == 2) {
                                Ui.copyToClipboard(this, "https://www.bilibili.com/video/" + v.bvid);
                            } else if (w == 3) {
                                if (v.owner == null || v.owner.isEmpty()) {
                                    Ui.toast(this, "没有 UP 名字");
                                    return;
                                }
                                input.setText(v.owner);
                                doSearch(v.owner);
                            } else {
                                if (v.mid <= 0) {
                                    Ui.toast(this, "没有 UP 信息");
                                    return;
                                }
                                String h = Prefs.get("hidden_mids", "");
                                if (!("|" + h + "|").contains("|" + v.mid + "|")) {
                                    Prefs.set("hidden_mids", h.isEmpty() ? String.valueOf(v.mid)
                                            : h + "|" + v.mid);
                                }
                                Ui.toast(this, "已屏蔽，首页不再推他");
                            }
                        });
                return true;
            });
            list.addView(row, Cards.fullWidth(this, 5));
        }
        TextView more = Ui.button(this, "加载更多结果");
        more.setOnClickListener(v -> loadMore());
        list.addView(more, Cards.fullWidth(this, 6));
    }

    private void renderUsers(List<Models.Item> users) {
        list.removeAllViews();
        if (users.isEmpty()) {
            list.addView(Cards.empty(this, "没有找到相关用户"));
            return;
        }
        for (Models.Item it : users) list.addView(userRow(it), Cards.fullWidth(this, 5));
        TextView more = Ui.button(this, "加载更多结果");
        more.setOnClickListener(v -> loadMore());
        list.addView(more, Cards.fullWidth(this, 6));
    }

    private void renderMedia(List<Models.Item> items, String label) {
        list.removeAllViews();
        if (items.isEmpty()) {
            list.addView(Cards.empty(this, "没有找到相关" + label));
            return;
        }
        for (Models.Item it : items) list.addView(animeRow(it), Cards.fullWidth(this, 5));
        TextView more = Ui.button(this, "加载更多结果");
        more.setOnClickListener(v -> loadMore());
        list.addView(more, Cards.fullWidth(this, 6));
    }

    private void renderArticle(List<Models.Item> arts) {
        list.removeAllViews();
        if (arts.isEmpty()) {
            list.addView(Cards.empty(this, "没有找到相关专栏"));
            return;
        }
        for (Models.Item it : arts) list.addView(articleRow(it), Cards.fullWidth(this, 5));
        TextView more = Ui.button(this, "加载更多结果");
        more.setOnClickListener(v -> loadMore());
        list.addView(more, Cards.fullWidth(this, 6));
    }

    /** 番剧/影视/直播共用：下一页追加，末项换回“加载更多”。 */
    private void appendMedia(List<Models.Item> media) {
        if (media.isEmpty()) {
            Ui.toast(this, "没有更多了");
            return;
        }
        int count = list.getChildCount();
        if (count > 0) list.removeViewAt(count - 1);
        for (Models.Item it : media) list.addView(animeRow(it), Cards.fullWidth(this, 5));
        TextView more = Ui.button(this, "加载更多结果");
        more.setOnClickListener(v -> loadMore());
        list.addView(more, Cards.fullWidth(this, 6));
    }

    private View articleRow(Models.Item it) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        ImageView img = new Cards.RoundImageView(this, 8);
        img.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(it.cover, img, Ui.dp(this, 60));
        card.addView(img, Ui.lp(Ui.dp(this, 62), Ui.dp(this, 48)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 7), 0, 0, 0);
        col.setGravity(Gravity.CENTER_VERTICAL);
        col.addView(Ui.bold(this, Ui.ellipsis(it.title, 34), 9.5f, Ui.TEXT));
        TextView s2 = Ui.text(this, Ui.ellipsis(it.sub, 34), 8, Ui.SUB);
        s2.setPadding(0, Ui.dp(this, 3), 0, 0);
        col.addView(s2);
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.setOnClickListener(v -> startActivity(ArticleActivity.intent(this, it.id)));
        Ui.longPress(card, v -> {
            Sheet.list(this, Ui.ellipsis(it.title, 14),
                    new String[]{"打开专栏", "复制标题", "复制链接"}, -1, w -> {
                        if (w == 0) startActivity(ArticleActivity.intent(this, it.id));
                        else if (w == 1) Ui.copyToClipboard(this, it.title);
                        else Ui.copyToClipboard(this, "https://www.bilibili.com/read/cv" + it.id);
                    });
            return true;
        });
        return card;
    }

    private View animeRow(Models.Item it) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        android.widget.ImageView img = new Cards.RoundImageView(this, 8);
        img.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(it.cover, img, Ui.dp(this, 50));
        card.addView(img, Ui.lp(Ui.dp(this, 46), Ui.dp(this, 58)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 7), 0, 0, 0);
        col.addView(Ui.bold(this, Ui.ellipsis(it.title, 40), 10, Ui.TEXT));
        TextView s2 = Ui.text(this, Ui.ellipsis(it.sub, 40), 8, Ui.SUB);
        s2.setPadding(0, Ui.dp(this, 3), 0, 0);
        col.addView(s2);
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.setOnClickListener(v -> {
            if ("live".equals(it.key) && it.id > 0) {
                startActivity(LiveRoomActivity.intent(this, it.id, it.title));
                return;
            }
            if ("bangumi".equals(it.key) && it.id > 0) {
                startActivity(BangumiDetailActivity.intent(this, it.id, it.title));
                return;
            }
            String url = it.key.isEmpty() ? "https://www.bilibili.com/" : it.key;
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)));
            } catch (Throwable t) {
                Ui.toast(this, "打不开番剧页");
            }
        });
        return card;
    }

    private View userRow(Models.Item it) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        android.widget.ImageView img = new Cards.RoundImageView(this, 10);
        img.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(it.cover, img, Ui.dp(this, 36));
        card.addView(img, Ui.lp(Ui.dp(this, 34), Ui.dp(this, 34)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 8), 0, 0, 0);
        col.addView(Ui.bold(this, Ui.ellipsis(it.title, 20), 10.5f, Ui.TEXT));
        TextView s2 = Ui.text(this, it.id > 0 ? "UID " + it.id : "UID 未知", 8.5f, Ui.SUB);
        s2.setPadding(0, Ui.dp(this, 2), 0, 0);
        s2.setSingleLine(true);
        col.addView(s2);
        if (it.sub != null && !it.sub.trim().isEmpty()) {
            TextView fans = Ui.text(this, Ui.ellipsis(it.sub, 26), 8f, Ui.SUB);
            fans.setPadding(0, Ui.dp(this, 1), 0, 0);
            fans.setSingleLine(true);
            col.addView(fans);
        }
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.setOnClickListener(v -> startActivity(SpaceActivity.intent(this, it.id, it.title)));
        Ui.longPress(card, v -> {
            Sheet.list(this, Ui.ellipsis(it.title, 14),
                    new String[]{"打开主页", "复制昵称", "复制 UID", "复制主页链接"}, -1, w -> {
                        if (w == 0) startActivity(SpaceActivity.intent(this, it.id, it.title));
                        else if (w == 1) Ui.copyToClipboard(this, it.title);
                        else if (w == 2) Ui.copyToClipboard(this, String.valueOf(it.id));
                        else Ui.copyToClipboard(this, "https://space.bilibili.com/" + it.id);
                    });
            return true;
        });
        return card;
    }

    private void loadMore() {
        page++;
        final int p = page;
        final String kw = keyword;
        Ui.bg(() -> {
            try {
                if (mode == 1) {
                    final List<Models.Item> media = BiliApi.searchBangumi(kw, p);
                    Ui.ui(() -> appendMedia(media));
                    return;
                }
                if (mode == 2) {
                    final List<Models.Item> media = BiliApi.searchMovie(kw, p);
                    Ui.ui(() -> appendMedia(media));
                    return;
                }
                if (mode == 3) {
                    final List<Models.Item> media = BiliApi.searchLive(kw, p);
                    Ui.ui(() -> appendMedia(media));
                    return;
                }
                if (mode == 5) {
                    final List<Models.Item> users = BiliApi.searchUser(kw, p);
                    Ui.ui(() -> {
                        if (users.isEmpty()) { Ui.toast(this, "没有更多了"); return; }
                        int count = list.getChildCount();
                        if (count > 0) list.removeViewAt(count - 1);
                        for (Models.Item it : users) list.addView(userRow(it), Cards.fullWidth(this, 5));
                        TextView more = Ui.button(this, "加载更多结果");
                        more.setOnClickListener(v -> loadMore());
                        list.addView(more, Cards.fullWidth(this, 6));
                    });
                    return;
                }
                if (mode == 4) {
                    final List<Models.Item> arts = BiliApi.searchArticle(kw, p);
                    Ui.ui(() -> {
                        if (arts.isEmpty()) { Ui.toast(this, "没有更多了"); return; }
                        int count = list.getChildCount();
                        if (count > 0) list.removeViewAt(count - 1);
                        for (Models.Item it : arts) list.addView(articleRow(it), Cards.fullWidth(this, 5));
                        TextView more = Ui.button(this, "加载更多结果");
                        more.setOnClickListener(v -> loadMore());
                        list.addView(more, Cards.fullWidth(this, 6));
                    });
                    return;
                }
                final List<Models.Video> data = BiliApi.search(kw, p, order, duration, tid);
                Ui.ui(() -> {
                    if (data.isEmpty()) {
                        Ui.toast(this, "没有更多了");
                        return;
                    }
                    int count = list.getChildCount();
                    if (count > 0) list.removeViewAt(count - 1);
                    for (Models.Video v : data) {
                        View row = Cards.video(this, v, x -> {
                            PlayQueue.items = null;
                            PlayQueue.index = -1;
                            Intent i = new Intent(this, VideoDetailActivity.class);
                            i.putExtra("bvid", v.bvid);
                            i.putExtra("cid", v.cid);
                            i.putExtra("title", v.title);
                            startActivity(i);
                        });
                        list.addView(row, Cards.fullWidth(this, 5));
                    }
                    TextView more = Ui.button(this, "加载更多结果");
                    more.setOnClickListener(v -> loadMore());
                    list.addView(more, Cards.fullWidth(this, 6));
                });
            } catch (Throwable t) {
                Ui.ui(() -> Ui.toast(this, Ui.msg(t, "加载失败")));
            }
        });
    }
}
