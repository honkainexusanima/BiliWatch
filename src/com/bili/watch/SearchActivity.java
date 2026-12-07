package com.bili.watch;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** 搜索：关键词 + 热搜 + 结果分页。 */
public class SearchActivity extends Activity {
    private EditText input;
    private LinearLayout list;
    private ScrollView scroll;
    private String keyword = "";
    private int page = 1;
    private boolean searched;
    private int mode;
    private TextView tabVideo, tabUser, tabBangumi;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        loadHot();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.addView(Ui.topBar(this, "搜索", v -> finish(), null));

        LinearLayout row = Ui.row(this);
        row.setBackground(Ui.glass(this, 12));
        row.setPadding(Ui.dp(this, 8), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));

        input = new EditText(this);
        input.setHint("搜索视频、UP主、番剧");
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
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(this, 2);
        page.addView(row, rlp);

        LinearLayout tabs = Ui.row(this);
        tabVideo = Ui.pill(this, "视频", true);
        tabVideo.setOnClickListener(v -> setMode(0));
        tabUser = Ui.pill(this, "用户", false);
        tabUser.setOnClickListener(v -> setMode(1));
        tabBangumi = Ui.pill(this, "番剧", false);
        tabBangumi.setOnClickListener(v -> setMode(2));
        tabs.addView(tabVideo);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tp.leftMargin = Ui.dp(this, 5);
        tabs.addView(tabUser, tp);
        LinearLayout.LayoutParams tp2 = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tp2.leftMargin = Ui.dp(this, 5);
        tabs.addView(tabBangumi, tp2);
        LinearLayout.LayoutParams tabsLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tabsLp.topMargin = Ui.dp(this, 4);
        page.addView(tabs, tabsLp);
        paintTabs();

        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 12));
        scroll.addView(list);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void loadHot() {
        Ui.bg(() -> {
            try {
                final List<String> words = BiliApi.hotWords();
                Ui.ui(() -> {
                    if (searched || words.isEmpty()) return;
                    list.removeAllViews();
                    list.addView(Cards.section(this, "热搜"));
                    LinearLayout wrap = Ui.row(this);
                    for (String w : words) {
                        TextView chip = Ui.chip(this, w);
                        chip.setOnClickListener(v -> {
                            input.setText(w);
                            doSearch(w);
                        });
                        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.WRAP_CONTENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT);
                        lp.setMargins(0, 0, Ui.dp(this, 4), Ui.dp(this, 4));
                        wrap.addView(chip, lp);
                    }
                    list.addView(wrap);
                });
            } catch (Throwable ignored) {
            }
        });
    }

    private void paintTabs() {
        if (tabVideo == null) return;
        Ui.pillSet(tabVideo, mode == 0);
        Ui.pillSet(tabUser, mode == 1);
        Ui.pillSet(tabBangumi, mode == 2);
    }

    private void setMode(int m) {
        mode = m;
        paintTabs();
        if (searched && !keyword.isEmpty()) doSearch(keyword);
    }

    private void doSearch(String kw) {
        if (kw == null || kw.isEmpty()) {
            Ui.toast(this, "先输入关键词");
            return;
        }
        if (kw.matches("(?i)(BV[0-9A-Za-z]{10}|av[0-9]{1,12})")) {
            Intent i = new Intent(this, VideoDetailActivity.class);
            i.putExtra("bvid", kw);
            i.putExtra("title", kw);
            startActivity(i);
            searched = true;
            keyword = kw;
            return;
        }
        keyword = kw;
        searched = true;
        page = 1;
        input.clearFocus();
        list.removeAllViews();
        list.addView(Cards.empty(this, "正在搜索「" + kw + "」…"));
        Ui.bg(() -> {
            try {
                if (mode == 1) {
                    final List<Models.Item> users = BiliApi.searchUser(kw, 1);
                    Ui.ui(() -> renderUsers(users));
                    return;
                }
                if (mode == 2) {
                    final List<Models.Item> animes = BiliApi.searchBangumi(kw, 1);
                    Ui.ui(() -> renderAnime(animes));
                    return;
                }
                final List<Models.Video> data = BiliApi.search(kw, 1);
                Ui.ui(() -> render(data, true));
            } catch (Throwable t) {
                final String msg = t.getMessage() == null ? "搜索失败" : t.getMessage();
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

    private void renderAnime(List<Models.Item> animes) {
        list.removeAllViews();
        if (animes.isEmpty()) {
            list.addView(Cards.empty(this, "没有找到相关番剧"));
            return;
        }
        for (Models.Item it : animes) list.addView(animeRow(it), Cards.fullWidth(this, 5));
        TextView more = Ui.button(this, "加载更多结果");
        more.setOnClickListener(v -> loadMore());
        list.addView(more, Cards.fullWidth(this, 6));
    }

    private View animeRow(Models.Item it) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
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
        TextView s2 = Ui.text(this, Ui.ellipsis(it.sub, 30), 8.5f, Ui.SUB);
        s2.setPadding(0, Ui.dp(this, 3), 0, 0);
        col.addView(s2);
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.setOnClickListener(v -> startActivity(FeedActivity.intent(this, "up", it.title, it.id, "")));
        return card;
    }

    private void loadMore() {
        page++;
        final int p = page;
        final String kw = keyword;
        Ui.bg(() -> {
            try {
                if (mode == 1) {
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
                if (mode == 2) {
                    final List<Models.Item> animes = BiliApi.searchBangumi(kw, p);
                    Ui.ui(() -> {
                        if (animes.isEmpty()) { Ui.toast(this, "没有更多了"); return; }
                        int count = list.getChildCount();
                        if (count > 0) list.removeViewAt(count - 1);
                        for (Models.Item it : animes) list.addView(animeRow(it), Cards.fullWidth(this, 5));
                        TextView more = Ui.button(this, "加载更多结果");
                        more.setOnClickListener(v -> loadMore());
                        list.addView(more, Cards.fullWidth(this, 6));
                    });
                    return;
                }
                final List<Models.Video> data = BiliApi.search(kw, p);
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
                Ui.ui(() -> Ui.toast(this, t.getMessage() == null ? "加载失败" : t.getMessage()));
            }
        });
    }
}
