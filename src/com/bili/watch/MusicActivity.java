package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 在线音乐：搜歌（网易云 / QQ / 酷狗）、官方榜单、收藏与最近播放。
 * 列表里可单曲播，也可「播放全部」进队列；长按进详情看歌词 / 歌手 / 下载。
 */
public class MusicActivity extends Activity {
    private static final int MODE_SEARCH = 0, MODE_TOP = 1, MODE_MINE = 2;

    private int mode = MODE_SEARCH;
    private int source = MusicApi.NETEASE;
    private int topWhich = MusicApi.TOP_HOT;

    private final List<MusicApi.Song> items = new ArrayList<>();
    private final List<TextView> modePills = new ArrayList<>();
    private final List<TextView> sourcePills = new ArrayList<>();
    private final List<TextView> topPills = new ArrayList<>();

    private EditText input;
    private LinearLayout toolbar;
    private LinearLayout headBar;
    private LinearLayout list;
    private TextView status;
    private TextView now;

    private String playing = "";
    private int playingIdx = -1;
    private boolean loading;
    /** 搜索类型：0 单曲，1 歌单，2 专辑。 */
    private int findKind = 0;
    private final List<MusicApi.Collection> cols = new ArrayList<>();
    private final List<TextView> kindPills = new ArrayList<>();

    public static Intent intent(Context c) {
        return new Intent(c, MusicActivity.class);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        loadTop();                       // 默认先把榜单铺上，不用搜也有东西听
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        body.addView(Ui.topBar(this, "音乐", v -> finish(), null));

        // 一级栏：搜索 / 榜单 / 我的
        LinearLayout tabs = Ui.row(this);
        String[] names = {"搜索", "榜单", "我的"};
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            TextView p = Ui.pill(this, names[i], i == mode);
            p.setOnClickListener(v -> switchMode(idx));
            modePills.add(p);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 22), 1f);
            if (i > 0) lp.leftMargin = Ui.dp(this, 4);
            tabs.addView(p, lp);
        }
        body.addView(tabs, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 24)));

        // 二级栏：随模式换内容（音源 / 榜单类型）
        toolbar = Ui.col(this);
        body.addView(toolbar, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        status = Ui.text(this, "点歌名播放，长按看歌词/歌手/下载", 8f, Ui.SUB);
        status.setSingleLine(true);
        status.setEllipsize(android.text.TextUtils.TruncateAt.END);
        status.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
        body.addView(status, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        headBar = Ui.row(this);
        headBar.setPadding(0, 0, 0, Ui.dp(this, 2));
        body.addView(headBar, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 1), 0, Ui.dp(this, 6));
        scroll.addView(list);
        body.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        now = Ui.text(this, "未播放", 8f, Ui.SUB);
        now.setSingleLine(true);
        now.setEllipsize(android.text.TextUtils.TruncateAt.END);
        now.setPadding(Ui.dp(this, 2), 0, Ui.dp(this, 2), 0);
        body.addView(now, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 14)));

        root.addView(body, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void switchMode(int m) {
        if (mode == m) return;
        mode = m;
        for (int i = 0; i < modePills.size(); i++) Ui.pillSet(modePills.get(i), i == mode);
        rebuildToolbar();
        if (mode == MODE_SEARCH) {
            status.setText("搜歌；点播放，长按看歌词/歌手/下载");
            if (topWhich < 0) {
                renderList();           // 保留上次搜索结果
            } else {
                items.clear();
                renderList();
            }
        } else if (mode == MODE_TOP) {
            if (items.isEmpty() || topWhich < 0) loadTop();
            else renderList();
        } else {
            renderMine();
        }
    }

    private void rebuildToolbar() {
        toolbar.removeAllViews();
        sourcePills.clear();
        topPills.clear();
        if (mode == MODE_SEARCH) {
            LinearLayout find = Ui.row(this);
            input = new EditText(this);
            input.setHint("歌名 / 歌手");
            input.setSingleLine(true);
            input.setTextSize(11);
            input.setTextColor(Ui.TEXT);
            input.setHintTextColor(Ui.SUB);
            input.setBackground(Ui.glass(this, 8));
            input.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
            input.setInputType(InputType.TYPE_CLASS_TEXT);
            find.addView(input, Ui.lp(0, Ui.dp(this, 26), 1f));
            TextView go = Ui.accentButton(this, "搜");
            go.setOnClickListener(v -> search());
            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 26));
            glp.leftMargin = Ui.dp(this, 4);
            find.addView(go, glp);
            toolbar.addView(find, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 28)));

            LinearLayout src = Ui.row(this);
            String[] names = {"网易云", "QQ", "酷狗"};
            for (int i = 0; i < names.length; i++) {
                final int idx = i;
                TextView p = Ui.pill(this, names[i], i == source);
                p.setOnClickListener(v -> {
                    if (source == idx) return;
                    source = idx;
                    for (int k = 0; k < sourcePills.size(); k++) Ui.pillSet(sourcePills.get(k), k == source);
                    status.setText("已切到 " + MusicApi.sourceName(source) + "，重新搜一次");
                });
                sourcePills.add(p);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 22), 1f);
                if (i > 0) lp.leftMargin = Ui.dp(this, 4);
                src.addView(p, lp);
            }
            toolbar.addView(src, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 24)));

            // 找什么：单曲 / 歌单 / 专辑（歌单专辑走网易云公开接口）
            LinearLayout kinds = Ui.row(this);
            String[] kname = {"单曲", "歌单", "专辑"};
            for (int i = 0; i < kname.length; i++) {
                final int idx2 = i;
                TextView p = Ui.pill(this, kname[i], i == findKind);
                p.setOnClickListener(v -> {
                    if (findKind == idx2) return;
                    findKind = idx2;
                    rebuildToolbar();
                    if (!cols.isEmpty() || !items.isEmpty()) search();
                });
                kindPills.add(p);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 22), 1f);
                if (i > 0) lp.leftMargin = Ui.dp(this, 4);
                kinds.addView(p, lp);
            }
            toolbar.addView(kinds, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 24)));

            List<String> hist = MusicStore.history();
            if (!hist.isEmpty()) {
                HorizontalScrollView hs = new HorizontalScrollView(this);
                hs.setHorizontalScrollBarEnabled(false);
                LinearLayout row = Ui.row(this);
                row.setPadding(0, Ui.dp(this, 3), 0, 0);
                for (int i = 0; i < hist.size(); i++) {
                    final String q = hist.get(i);
                    TextView c = Ui.chip(this, Ui.ellipsis(q, 10));
                    c.setOnClickListener(v -> {
                        input.setText(q);
                        search();
                    });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 20));
                    lp.rightMargin = Ui.dp(this, 4);
                    row.addView(c, lp);
                }
                TextView clr = Ui.iconText(this, "×", "", 11f, Ui.SUB);
                clr.setOnClickListener(v -> {
                    MusicStore.clearHistory();
                    rebuildToolbar();
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 20), Ui.dp(this, 20));
                lp.leftMargin = Ui.dp(this, 2);
                row.addView(clr, lp);
                hs.addView(row);
                toolbar.addView(hs);
            }
        } else if (mode == MODE_TOP) {
            HorizontalScrollView hs = new HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout row = Ui.row(this);
            for (int i = 0; i < MusicApi.TOP_NAMES.length; i++) {
                final int idx = i;
                TextView p = Ui.pill(this, MusicApi.TOP_NAMES[i], i == topWhich);
                p.setOnClickListener(v -> {
                    if (topWhich == idx) return;
                    topWhich = idx;
                    for (int k = 0; k < topPills.size(); k++) Ui.pillSet(topPills.get(k), k == topWhich);
                    loadTop();
                });
                topPills.add(p);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 22));
                lp.rightMargin = Ui.dp(this, 4);
                row.addView(p, lp);
            }
            hs.addView(row);
            toolbar.addView(hs);
        } else {
            LinearLayout row = Ui.row(this);
            TextView fav = Ui.chip(this, "收藏 " + MusicStore.favs().size());
            fav.setOnClickListener(v -> showFavs());
            TextView rec = Ui.chip(this, "最近 " + MusicStore.recent().size());
            rec.setOnClickListener(v -> showRecent());
            LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 22));
            lp1.rightMargin = Ui.dp(this, 4);
            row.addView(fav, lp1);
            row.addView(rec, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 22)));
            toolbar.addView(row, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 24)));
        }
    }

    /* ---------------- 搜索 ---------------- */

    private void search() {
        if (findKind != 0) {
            searchCollections();
            return;
        }
        String q = input == null || input.getText() == null ? "" : input.getText().toString().trim();
        if (q.isEmpty()) {
            status.setText("先输歌名或歌手");
            return;
        }
        if (loading) return;
        loading = true;
        status.setText("在 " + MusicApi.sourceName(source) + " 找「" + Ui.ellipsis(q, 10) + "」…");
        MusicStore.pushHistory(q);
        topWhich = -1;
        Ui.bg(() -> {
            List<MusicApi.Song> got = null;
            String err = null;
            try {
                got = MusicApi.search(q, source);
            } catch (Throwable t) {
                err = Ui.msg(t, "搜索失败");
            }
            final List<MusicApi.Song> g = got;
            final String e = err;
            Ui.ui(() -> {
                loading = false;
                items.clear();
                if (g != null) items.addAll(g);
                playingIdx = -1;
                if (e != null) status.setText("搜索失败：" + e);
                else if (items.isEmpty()) status.setText("没搜到，换个关键词或音源");
                else status.setText("找到 " + items.size() + " 首 · 点播放，长按看详情");
                rebuildToolbar();
                renderList();
            });
        });
    }

    /** 搜歌单 / 专辑，点进去看整张列表。 */
    private void searchCollections() {
        String q = input == null || input.getText() == null ? "" : input.getText().toString().trim();
        if (q.isEmpty()) {
            status.setText(findKind == 1 ? "先输歌单关键词" : "先输专辑名");
            return;
        }
        if (loading) return;
        loading = true;
        status.setText("正在找" + (findKind == 1 ? "歌单" : "专辑") + "「" + Ui.ellipsis(q, 10) + "」…");
        MusicStore.pushHistory(q);
        Ui.bg(() -> {
            List<MusicApi.Collection> got = null;
            String err = null;
            try {
                got = findKind == 1 ? MusicApi.searchPlaylists(q) : MusicApi.searchAlbums(q);
            } catch (Throwable t) {
                err = Ui.msg(t, "搜索失败");
            }
            final List<MusicApi.Collection> g = got;
            final String e = err;
            Ui.ui(() -> {
                loading = false;
                cols.clear();
                if (g != null) cols.addAll(g);
                if (e != null) status.setText("搜索失败：" + e);
                else if (cols.isEmpty()) status.setText("没找到，换个关键词");
                else status.setText("找到 " + cols.size() + " 个"
                        + (findKind == 1 ? "歌单" : "专辑") + " · 点进去听整张");
                renderCollections();
            });
        });
    }

    private void renderCollections() {
        list.removeAllViews();
        headBar.removeAllViews();
        items.clear();
        if (cols.isEmpty()) {
            list.addView(hint(findKind == 1 ? "搜歌单：试试「周杰伦」「粤语」「睡前」" : "搜专辑：试试专辑名"));
            return;
        }
        for (int i = 0; i < cols.size(); i++) {
            final MusicApi.Collection c = cols.get(i);
            LinearLayout r = Ui.row(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setBackground(Ui.glass(this, 10));
            r.setPadding(Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4));
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackgroundColor(Ui.CARD);
            r.addView(iv, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
            if (!c.cover.isEmpty()) ImageLoader.load(c.cover, iv, 100);

            LinearLayout col = Ui.col(this);
            col.setPadding(Ui.dp(this, 6), 0, 0, 0);
            TextView name = Ui.bold(this, Ui.ellipsis(c.name, 18), 9.5f, Ui.TEXT);
            name.setSingleLine(true);
            col.addView(name);
            String sub = (c.creator.isEmpty() ? "" : c.creator)
                    + (c.count > 0 ? (c.creator.isEmpty() ? "" : " · ") + c.count + " 首" : "");
            TextView subTv = Ui.text(this, sub.isEmpty() ? "点开看列表" : sub, 8f, Ui.SUB);
            subTv.setSingleLine(true);
            col.addView(subTv);
            r.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            r.setOnClickListener(v -> startActivity(MusicCollectionActivity.intent(this, c)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.topMargin = Ui.dp(this, 3);
            list.addView(r, lp);
        }
    }

    /* ---------------- 榜单 ---------------- */

    private void loadTop() {
        if (loading) return;
        loading = true;
        status.setText("正在取「" + MusicApi.TOP_NAMES[topWhich] + "」…");
        final int which = topWhich;
        Ui.bg(() -> {
            List<MusicApi.Song> got = null;
            String err = null;
            try {
                got = MusicApi.toplist(which);
            } catch (Throwable t) {
                err = Ui.msg(t, "榜单取不到");
            }
            final List<MusicApi.Song> g = got;
            final String e = err;
            Ui.ui(() -> {
                loading = false;
                items.clear();
                if (g != null) items.addAll(g);
                playingIdx = -1;
                if (e != null) status.setText("榜单取不到：" + e);
                else if (items.isEmpty()) status.setText("这个榜单暂时没有歌");
                else status.setText(MusicApi.TOP_NAMES[which] + " · " + items.size() + " 首");
                renderList();
            });
        });
    }

    /* ---------------- 我的 ---------------- */

    private void renderMine() {
        items.clear();
        list.removeAllViews();
        buildHead("");
        List<MusicApi.Song> favs = MusicStore.favs();
        list.addView(section("收藏 · " + favs.size(), () -> {
            MusicStore.clearFavs();
            renderMine();
        }));
        if (favs.isEmpty()) list.addView(hint("还没有收藏；列表里点 ♡ 就收进来"));
        else addRows(favs, "我的收藏");

        List<MusicApi.Song> rec = MusicStore.recent();
        list.addView(section("最近播放 · " + rec.size(), () -> {
            MusicStore.clearRecent();
            renderMine();
        }));
        if (rec.isEmpty()) list.addView(hint("听过的歌会记在这里"));
        else addRows(rec, "最近播放");
        status.setText("收藏 " + favs.size() + " 首 · 最近 " + rec.size() + " 首");
    }

    private View section(String title, Runnable clear) {
        LinearLayout r = Ui.row(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 2));
        TextView t = Ui.bold(this, title, 9f, Ui.SUB);
        r.addView(t, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        if (clear != null) {
            TextView c = Ui.iconText(this, "清", "", 9f, Ui.SUB);
            c.setGravity(Gravity.CENTER);
            c.setOnClickListener(v -> clear.run());
            r.addView(c, new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 18)));
        }
        return r;
    }

    private View hint(String text) {
        TextView t = Ui.text(this, text, 8f, Ui.SUB);
        t.setPadding(Ui.dp(this, 2), Ui.dp(this, 3), 0, Ui.dp(this, 5));
        return t;
    }

    private void showFavs() {
        items.clear();
        items.addAll(MusicStore.favs());
        playingIdx = -1;
        status.setText("收藏 " + items.size() + " 首");
        renderList();
    }

    private void showRecent() {
        items.clear();
        items.addAll(MusicStore.recent());
        playingIdx = -1;
        status.setText("最近播放 " + items.size() + " 首");
        renderList();
    }

    /* ---------------- 列表 ---------------- */

    private void buildHead(String label) {
        headBar.removeAllViews();
        if (label.isEmpty() || items.isEmpty()) return;
        TextView all = Ui.accentButton(this, "播放全部");
        all.setOnClickListener(v -> playAll(label));
        headBar.addView(all, Ui.lp(0, Ui.dp(this, 24), 1f));
    }

    private void renderList() {
        list.removeAllViews();
        if (findKind != 0) return;
        buildHead(currentLabel());
        addRows(items, currentLabel());
    }

    private String currentLabel() {
        if (mode == MODE_TOP) return MusicApi.TOP_NAMES[topWhich];
        if (mode == MODE_MINE) return "我的音乐";
        return "搜索结果";
    }

    private void addRows(List<MusicApi.Song> data, String label) {
        for (int i = 0; i < data.size(); i++) {
            final int idx = i;
            final MusicApi.Song s = data.get(i);
            final boolean fromItems = data == items;
            LinearLayout r = Ui.row(this);
            r.setBackground(Ui.glass(this, 10));
            r.setPadding(Ui.dp(this, 7), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
            r.setGravity(Gravity.CENTER_VERTICAL);

            LinearLayout col = Ui.col(this);
            TextView name = Ui.bold(this, Ui.ellipsis(s.title, 18), 10f,
                    fromItems && idx == playingIdx ? Ui.ACCENT : Ui.TEXT);
            name.setSingleLine(true);
            col.addView(name, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            String sub = s.artist + (s.album.isEmpty() ? "" : " · " + s.album);
            if (s.dur > 0) sub = sub + " · " + dur(s.dur);
            TextView subTv = Ui.text(this, Ui.ellipsis(sub, 22), 8f, Ui.SUB);
            subTv.setSingleLine(true);
            col.addView(subTv, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            r.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            final boolean favNow = MusicStore.isFav(s);
            final TextView heart = Ui.iconText(this, favNow ? "♥" : "♡", "",
                    12f, favNow ? Ui.ACCENT : Ui.SUB);
            heart.setGravity(Gravity.CENTER);
            heart.setOnClickListener(v -> {
                boolean on = MusicStore.toggleFav(s);
                heart.setText(on ? "♥" : "♡");
                heart.setTextColor(on ? Ui.ACCENT : Ui.SUB);
                Ui.toast(this, on ? "已收藏" : "已取消收藏");
                if (mode == MODE_MINE) renderMine();
            });
            r.addView(heart, new LinearLayout.LayoutParams(Ui.dp(this, 20), Ui.dp(this, 22)));

            TextView pl = Ui.iconText(this, "▶", "", 11f, Ui.ACCENT);
            pl.setGravity(Gravity.CENTER);
            pl.setOnClickListener(v -> startFrom(data, idx, label, fromItems));
            r.addView(pl, new LinearLayout.LayoutParams(Ui.dp(this, 20), Ui.dp(this, 22)));

            r.setOnClickListener(v -> startFrom(data, idx, label, fromItems));
            Ui.longPress(r, v -> {
                startActivity(MusicDetailActivity.intent(MusicActivity.this, s));
                return true;
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.topMargin = Ui.dp(this, 3);
            list.addView(r, lp);
        }
    }

    /** 从某个列表的第 idx 首开始放，并让队列指向这个列表。 */
    private void startFrom(List<MusicApi.Song> data, int idx, String label, boolean fromItems) {
        if (fromItems) {
            play(idx);
        } else {
            MusicQueue.set(data, idx, label);
            playSong(data.get(idx), idx);
        }
    }

    private static String dur(int sec) {
        return (sec / 60) + ":" + (sec % 60 < 10 ? "0" : "") + (sec % 60);
    }

    /* ---------------- 播放 ---------------- */

    private void playAll(String label) {
        if (items.isEmpty()) {
            Ui.toast(this, "列表是空的");
            return;
        }
        MusicQueue.set(items, 0, label);
        play(0);
    }

    private void play(final int idx) {
        if (idx < 0 || idx >= items.size()) return;
        // 单点也要让队列对齐当前列表，这样播放页能上/下一首
        MusicQueue.set(items, idx, currentLabel());
        playSong(items.get(idx), idx);
    }

    private void playSong(final MusicApi.Song s, final int idx) {
        playingIdx = idx;
        renderList();
        now.setText("解析中：" + s.title);
        MusicStore.pushRecent(s);
        Ui.bg(() -> {
            String[] got = null;
            try {
                got = MusicApi.resolve(s);
            } catch (Throwable ignored) {
            }
            final String[] g = got;
            Ui.ui(() -> {
                if (g == null || g[0].isEmpty()) {
                    now.setText("放不了：" + s.title + "（版权受限，换一首试试）");
                    return;
                }
                String title = s.title + (s.artist.isEmpty() ? "" : " - " + s.artist);
                playing = title;
                String extra = "B 站音源".equals(g[1]) && !MusicApi.lastBiliTitle.isEmpty()
                        ? "（来自：" + Ui.ellipsis(MusicApi.lastBiliTitle, 12) + "）" : "";
                String pos = MusicQueue.has() && MusicQueue.size() > 1
                        ? " [" + (MusicQueue.index + 1) + "/" + MusicQueue.size() + "]" : "";
                now.setText("正在播放：" + title + pos + extra);
                Intent it = PlayerActivity.streamIntent(this, g[0], title + pos,
                        MusicApi.refererOf(g[0]));
                it.putExtra("music_title", s.title);
                it.putExtra("music_artist", s.artist);
                it.putExtra("music_id", s.id == null ? "" : s.id);
                it.putExtra("music_src", s.source);
                it.putExtra("music_album", s.album);
                startActivity(it);
            });
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!playing.isEmpty() && now != null) {
            String pos = MusicQueue.has() && MusicQueue.size() > 1
                    ? " [" + (MusicQueue.index + 1) + "/" + MusicQueue.size() + "]" : "";
            now.setText("正在播放：" + playing + pos);
        }
        if (mode == MODE_MINE && list != null) renderMine();
    }
}
