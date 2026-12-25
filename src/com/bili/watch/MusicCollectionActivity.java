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

/**
 * 歌单 / 专辑里面的歌。
 * 列表来自网易云公开接口（歌单 /api/playlist/detail，专辑 /api/album），
 * 点一首就按整张列表建队列，播放页能直接上一首/下一首。
 */
public class MusicCollectionActivity extends Activity {
    public static final int KIND_PLAYLIST = 0, KIND_ALBUM = 1;

    private String id = "", name = "", cover = "", creator = "";
    private int kind;
    private LinearLayout list;
    private TextView status;
    private final List<MusicApi.Song> items = new ArrayList<>();
    private String playing = "";

    public static Intent intent(Context c, MusicApi.Collection col) {
        Intent i = new Intent(c, MusicCollectionActivity.class);
        i.putExtra("id", col.id);
        i.putExtra("name", col.name);
        i.putExtra("cover", col.cover);
        i.putExtra("creator", col.creator);
        i.putExtra("kind", col.kind);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        id = nz(getIntent().getStringExtra("id"));
        name = nz(getIntent().getStringExtra("name"));
        cover = nz(getIntent().getStringExtra("cover"));
        creator = nz(getIntent().getStringExtra("creator"));
        kind = getIntent().getIntExtra("kind", KIND_PLAYLIST);
        setContentView(build());
        load();
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        body.addView(Ui.topBar(this, kind == KIND_ALBUM ? "专辑" : "歌单", v -> finish(), null));

        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setBackground(Ui.glass(this, 10));
        head.setPadding(Ui.dp(this, 6), Ui.dp(this, 5), Ui.dp(this, 6), Ui.dp(this, 5));
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setBackgroundColor(Ui.CARD);
        head.addView(iv, new LinearLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 52)));
        if (!cover.isEmpty()) ImageLoader.load(cover, iv, 120);

        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 6), 0, 0, 0);
        TextView t = Ui.bold(this, name, 10, Ui.TEXT);
        t.setMaxLines(2);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(t);
        if (!creator.isEmpty()) {
            TextView c = Ui.text(this, creator, 8, Ui.SUB);
            c.setSingleLine(true);
            c.setEllipsize(android.text.TextUtils.TruncateAt.END);
            col.addView(c);
        }
        status = Ui.text(this, kind == KIND_ALBUM ? "正在读取专辑…" : "正在读取歌单…", 8, Ui.SUB);
        col.addView(status);
        head.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(head, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout tools = Ui.row(this);
        tools.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 2));
        TextView all = Ui.accentButton(this, "播放全部");
        all.setOnClickListener(v -> playAll());
        tools.addView(all, new LinearLayout.LayoutParams(Ui.dp(this, 66), Ui.dp(this, 24)));
        TextView addAll = Ui.chip(this, "全部下载");
        addAll.setOnClickListener(v -> downloadAll());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 24));
        lp.leftMargin = Ui.dp(this, 5);
        tools.addView(addAll, lp);
        body.addView(tools);

        ScrollView sc = Ui.scrollView(this);
        sc.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, 0, 0, Ui.dp(this, 6));
        sc.addView(list);
        body.addView(sc, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(body, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void load() {
        Ui.bg(() -> {
            List<MusicApi.Song> got = new ArrayList<>();
            String err = null;
            try {
                got = kind == KIND_ALBUM ? MusicApi.albumTracks(id) : MusicApi.playlistTracks(id);
            } catch (Throwable e) {
                err = e.getMessage();
            }
            final List<MusicApi.Song> g = got;
            final String e = err;
            Ui.ui(() -> {
                if (isFinishing()) return;
                items.clear();
                items.addAll(g);
                if (items.isEmpty()) {
                    status.setText(e == null ? "这里没有歌" : "读取失败：" + e);
                    return;
                }
                status.setText(items.size() + " 首");
                renderList();
            });
        });
    }

    private void renderList() {
        if (list == null) return;
        list.removeAllViews();
        for (int i = 0; i < items.size(); i++) {
            final int idx = i;
            final MusicApi.Song s = items.get(i);
            LinearLayout r = Ui.row(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setBackground(Ui.glass(this, 10));
            r.setPadding(Ui.dp(this, 7), Ui.dp(this, 5), Ui.dp(this, 6), Ui.dp(this, 5));
            TextView no = Ui.text(this, String.valueOf(i + 1), 8, Ui.SUB);
            no.setMinWidth(Ui.dp(this, 16));
            r.addView(no);
            LinearLayout col = Ui.col(this);
            TextView t = Ui.bold(this, s.title, 9.5f, Ui.TEXT);
            t.setSingleLine(true);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            col.addView(t);
            String sub = s.artist + (s.album.isEmpty() ? "" : " · " + s.album);
            TextView a = Ui.text(this, sub, 7.5f, Ui.SUB);
            a.setSingleLine(true);
            a.setEllipsize(android.text.TextUtils.TruncateAt.END);
            col.addView(a);
            r.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            r.setOnClickListener(v -> playAt(idx));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.topMargin = Ui.dp(this, 3);
            list.addView(r, lp);
        }
    }

    private void playAll() {
        if (items.isEmpty()) {
            Ui.toast(this, "列表是空的");
            return;
        }
        playAt(0);
    }

    /** 整张表进队列，再解析并交给播放器。 */
    private void playAt(final int idx) {
        if (idx < 0 || idx >= items.size()) return;
        MusicQueue.set(items, idx, name.isEmpty() ? "歌单" : name);
        final MusicApi.Song s = items.get(idx);
        playing = s.title;
        status.setText("解析中：" + s.title);
        MusicStore.pushRecent(s);
        Ui.bg(() -> {
            String[] got = null;
            try {
                got = MusicApi.resolve(s);
            } catch (Throwable ignored) {
            }
            final String[] g = got;
            Ui.ui(() -> {
                if (isFinishing()) return;
                if (g == null || g[0].isEmpty()) {
                    status.setText("放不了：" + s.title + "（版权受限，换一首）");
                    return;
                }
                String title = s.title + (s.artist.isEmpty() ? "" : " - " + s.artist);
                String pos = " [" + (idx + 1) + "/" + items.size() + "]";
                status.setText("正在播放：" + title + pos);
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

    /** 全部下载：走已有的下载器，排队逐个下，界面只提示进度。 */
    private void downloadAll() {
        if (items.isEmpty()) {
            Ui.toast(this, "列表是空的");
            return;
        }
        final List<MusicApi.Song> todo = new ArrayList<>(items);
        Ui.toast(this, "开始下载 " + todo.size() + " 首");
        Ui.bg(() -> {
            int ok = 0, fail = 0;
            for (MusicApi.Song s : todo) {
                try {
                    String[] got = MusicApi.resolve(s);
                    if (got == null || got[0].isEmpty()) {
                        fail++;
                        continue;
                    }
                    MusicDetailActivity.saveSong(getApplicationContext(), s, got[0]);
                    ok++;
                } catch (Throwable t) {
                    fail++;
                }
            }
            final int o = ok, f = fail;
            Ui.ui(() -> {
                if (isFinishing()) return;
                Ui.toast(MusicCollectionActivity.this, "下载完成 " + o + " 首"
                        + (f > 0 ? "，失败 " + f + " 首" : ""));
            });
        });
    }
}
