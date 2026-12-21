package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 在线音乐：网易云 / QQ / 酷狗 搜歌，点了就放。
 * 官方直链拿不到（版权/限免）时自动退到 B 站同名音源，只放音频轨。
 */
public class MusicActivity extends Activity {
    private int source = MusicApi.NETEASE;
    private final List<MusicApi.Song> items = new ArrayList<>();
    private final List<TextView> sourcePills = new ArrayList<>();
    private EditText input;
    private LinearLayout list;
    private TextView status;
    private TextView now;

    private String playing = "";
    private int playingIdx = -1;

    public static Intent intent(Context c) {
        return new Intent(c, MusicActivity.class);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        body.addView(Ui.topBar(this, "在线音乐", v -> finish(), null));

        LinearLayout tabs = Ui.row(this);
        String[] names = {"网易云", "QQ", "酷狗"};
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            TextView p = Ui.pill(this, names[i], i == source);
            p.setOnClickListener(v -> {
                if (source == idx) return;
                source = idx;
                for (int k = 0; k < sourcePills.size(); k++) {
                    Ui.pillSet(sourcePills.get(k), k == source);
                }
                status.setText("已切到 " + MusicApi.sourceName(source) + "，重新搜一次");
            });
            sourcePills.add(p);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 24), 1f);
            if (i > 0) lp.leftMargin = Ui.dp(this, 4);
            tabs.addView(p, lp);
        }
        body.addView(tabs, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 26)));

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
        body.addView(find, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 28)));

        status = Ui.text(this, "搜歌；点播放，长按看歌词/歌手/下载", 8f, Ui.SUB);
        status.setSingleLine(true);
        status.setEllipsize(android.text.TextUtils.TruncateAt.END);
        status.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
        body.addView(status, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 4));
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

    private void search() {
        String q = input.getText() == null ? "" : input.getText().toString().trim();
        if (q.isEmpty()) {
            status.setText("先输歌名或歌手");
            return;
        }
        status.setText("正在搜索 " + MusicApi.sourceName(source) + "…");
        list.removeAllViews();
        items.clear();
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
                if (g == null) {
                    status.setText("搜索失败：" + e);
                    return;
                }
                if (g.isEmpty()) {
                    status.setText("没搜到，换个关键词或换平台");
                    return;
                }
                items.addAll(g);
                status.setText("找到 " + g.size() + " 首，点一首播放");
                renderList();
            });
        });
    }

    private void renderList() {
        list.removeAllViews();
        for (int i = 0; i < items.size(); i++) {
            final int idx = i;
            final MusicApi.Song s = items.get(i);
            LinearLayout r = Ui.row(this);
            r.setBackground(Ui.glass(this, 10));
            r.setPadding(Ui.dp(this, 7), Ui.dp(this, 5), Ui.dp(this, 6), Ui.dp(this, 5));
            r.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout col = Ui.col(this);
            TextView name = Ui.bold(this, Ui.ellipsis(s.title, 20), 10f,
                    idx == playingIdx ? Ui.ACCENT : Ui.TEXT);
            name.setSingleLine(true);
            col.addView(name);
            TextView sub = Ui.text(this, Ui.ellipsis(s.artist + (s.album.isEmpty() ? ""
                    : " · " + s.album), 24), 8f, Ui.SUB);
            sub.setSingleLine(true);
            col.addView(sub);
            r.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            TextView pl = Ui.iconText(this, "play", "", 12f, Ui.ACCENT);
            r.addView(pl, new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));
            r.setOnClickListener(v -> play(idx));
            // 长按看歌词 / 歌手 / 下载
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

    private void play(final int idx) {
        if (idx < 0 || idx >= items.size()) return;
        final MusicApi.Song s = items.get(idx);
        playingIdx = idx;
        renderList();
        now.setText("解析中：" + s.title);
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
                now.setText("正在播放：" + title + extra);
                android.content.Intent it = PlayerActivity.streamIntent(this, g[0], title,
                        "B 站音源".equals(g[1]) ? "https://www.bilibili.com/"
                                : refererFor(g[0]));
                // 带上歌曲信息，播放页据此自动拉歌词
                it.putExtra("music_title", s.title);
                it.putExtra("music_artist", s.artist);
                it.putExtra("music_id", s.id == null ? "" : s.id);
                it.putExtra("music_src", s.source);
                startActivity(it);
            });
        });
    }

    private String refererFor(String url) {
        if (url.contains("163.com")) return "https://music.163.com/";
        if (url.contains("qq.com")) return "https://y.qq.com/";
        if (url.contains("kugou")) return "https://www.kugou.com/";
        return null;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!playing.isEmpty() && now != null) now.setText("正在播放：" + playing);
    }
}
