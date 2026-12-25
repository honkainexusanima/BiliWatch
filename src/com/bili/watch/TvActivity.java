package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * 电视直播：国内 / 国际分区，按标签筛台；每个频道带多条源，点开默认第一条，
 * 长按可切到备用源（原源挂了就换一条，不用去改代码）。
 */
public class TvActivity extends Activity {
    private static final int PAGE = 40;

    private int group = 0;
    private String tag = "";          // 空 = 全部
    private int shown = PAGE;
    private LinearLayout list;
    private TextView tabCn;
    private TextView tabIntl;
    private TextView tagChip;
    private TextView count;
    private final List<String> tags = new ArrayList<>();

    public static Intent intent(Context c) {
        return new Intent(c, TvActivity.class);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        collectTags();
        setContentView(build());
        render();
        if (!MediaData.loaded()) {
            MediaData.warm(this, () -> {
                if (!isFinishing()) recreate();   // 频道表回来了再重建一次（分组/标签都要重算）
            });
        }
    }

    private void collectTags() {
        LinkedHashSet<String> set = new LinkedHashSet<>();
        for (MediaData.Channel c : MediaData.channels(this)) {
            if (c.group != 0) continue;
            for (String t : c.tags.split(",")) {
                String v = t.trim();
                if (!v.isEmpty() && set.size() < 8) set.add(v);
            }
        }
        tags.clear();
        tags.add("");
        tags.addAll(set);
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        body.addView(Ui.topBar(this, "电视直播", v -> finish(), null));

        LinearLayout tabs = Ui.row(this);
        tabCn = Ui.pill(this, "国内", true);
        tabCn.setOnClickListener(v -> {
            if (group == 0) return;
            group = 0;
            tag = "";
            shown = PAGE;
            render();
        });
        tabIntl = Ui.pill(this, "国际", false);
        tabIntl.setOnClickListener(v -> {
            if (group == 1) return;
            group = 1;
            tag = "";
            shown = PAGE;
            render();
        });
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 24), 1f);
        tabs.addView(tabCn, lp1);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, Ui.dp(this, 24), 1f);
        lp2.leftMargin = Ui.dp(this, 5);
        tabs.addView(tabIntl, lp2);
        body.addView(tabs, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 26)));

        LinearLayout row2 = Ui.row(this);
        tagChip = Ui.chip(this, "分类：全部");
        tagChip.setOnClickListener(v -> cycleTag());
        row2.addView(tagChip);
        count = Ui.text(this, "", 8f, Ui.SUB);
        count.setPadding(Ui.dp(this, 6), 0, 0, 0);
        row2.addView(count, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(row2, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 24)));

        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 4));
        scroll.addView(list);
        body.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(body, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void cycleTag() {
        List<String> all = group == 0 && !tags.isEmpty() ? tags
                : new ArrayList<>(java.util.Arrays.asList(""));
        int at = all.indexOf(tag);
        at = (at + 1) % all.size();
        tag = all.get(at);
        tagChip.setText("分类：" + (tag.isEmpty() ? "全部" : tag));
        Ui.pillSet(tagChip, !tag.isEmpty());
        shown = PAGE;
        render();
    }

    private List<MediaData.Channel> filtered() {
        List<MediaData.Channel> out = new ArrayList<>();
        for (MediaData.Channel c : MediaData.channels(this)) {
            if (c.group != group) continue;
            if (!tag.isEmpty() && !c.tags.contains(tag)) continue;
            out.add(c);
        }
        return out;
    }

    private void render() {
        Ui.pillSet(tabCn, group == 0);
        Ui.pillSet(tabIntl, group == 1);
        tagChip.setVisibility(group == 0 ? View.VISIBLE : View.GONE);
        List<MediaData.Channel> data = filtered();
        count.setText(data.size() + " 个频道");
        list.removeAllViews();
        if (data.isEmpty()) {
            TextView empty = Ui.text(this, MediaData.loaded()
                    ? "没有可播的频道"
                    : (MediaData.warming() ? "正在联网获取频道表…" : "频道表还没下好"), 9f, Ui.SUB);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, Ui.dp(this, 16), 0, 0);
            list.addView(empty);
            if (!MediaData.loaded()) {
                TextView b = Ui.button(this, "重新获取频道表");
                b.setOnClickListener(v -> {
                    Ui.toast(this, "正在重新获取…");
                    new Thread(() -> {
                        final boolean ok = MediaData.refresh(getApplicationContext());
                        Ui.ui(() -> {
                            if (isFinishing()) return;
                            render();
                            Ui.toast(TvActivity.this, ok ? "已更新频道表" : "获取失败，检查网络后再试");
                        });
                    }, "bw-tv-reload").start();
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 26));
                lp.topMargin = Ui.dp(this, 4);
                list.addView(b, lp);
            }
            return;
        }
        int n = Math.min(shown, data.size());
        for (int i = 0; i < n; i++) {
            list.addView(row(data.get(i)), rowLp(i));
        }
        if (n < data.size()) {
            TextView more = Ui.button(this, "加载更多（还有 " + (data.size() - n) + " 个）");
            more.setOnClickListener(v -> {
                shown += PAGE;
                render();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 26));
            lp.topMargin = Ui.dp(this, 4);
            list.addView(more, lp);
        }
    }

    private LinearLayout.LayoutParams rowLp(int i) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        if (i > 0) lp.topMargin = Ui.dp(this, 3);
        return lp;
    }

    private View row(final MediaData.Channel ch) {
        LinearLayout r = Ui.row(this);
        r.setBackground(Ui.glass(this, 10));
        r.setPadding(Ui.dp(this, 7), Ui.dp(this, 5), Ui.dp(this, 6), Ui.dp(this, 5));
        r.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout col = Ui.col(this);
        TextView name = Ui.bold(this, ch.name, 10f, Ui.TEXT);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(name);
        String sub = (ch.tags.isEmpty() ? "直播" : ch.tags) + " · " + ch.urls.size() + " 个源";
        TextView info = Ui.text(this, sub, 8f, Ui.SUB);
        info.setSingleLine(true);
        col.addView(info);
        r.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        r.setOnClickListener(v -> play(ch, 0));
        r.setOnLongClickListener(v -> {
            if (ch.urls.size() <= 1) {
                Ui.toast(this, "这个频道只有一条源");
                return true;
            }
            String[] items = new String[ch.urls.size()];
            for (int i = 0; i < ch.urls.size(); i++) {
                items[i] = "源 " + (i + 1) + " · " + host(ch.urls.get(i));
            }
            Ui.choose(this, ch.name, items, 0, idx -> play(ch, idx));
            return true;
        });

        TextView play = Ui.iconText(this, "play", "", 12f, Ui.ACCENT);
        r.addView(play, new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));
        // 右侧小录制键：不进播放器直接把这个频道录下来（用第一个源）
        TextView rec = Ui.text(this, "●", 13f, Ui.RED);
        rec.setGravity(Gravity.CENTER);
        rec.setOnClickListener(v -> record(ch));
        r.addView(rec, new LinearLayout.LayoutParams(Ui.dp(this, 20), Ui.dp(this, 20)));
        return r;
    }

    /** 直接从列表录一个频道，录完的通知栏能停，成品在「本地文件 → 录制」。 */
    private void record(MediaData.Channel ch) {
        if (Recorder.running()) {
            Recorder.stop();
            Ui.toast(this, "正在收尾上一段，稍后再录");
            return;
        }
        String u = ch.urls.isEmpty() ? "" : ch.urls.get(0);
        if (u.isEmpty()) {
            Ui.toast(this, "这个频道没有可用源");
            return;
        }
        Ui.toast(this, "开始录台：" + ch.name);
        Recorder.start(this, u, "", ch.name, new Recorder.Cb() {
            @Override
            public void tick(long bytes, int sec) {
            }

            @Override
            public void done(java.io.File f, long bytes) {
                Ui.toast(TvActivity.this, "已保存 " + f.getName());
            }

            @Override
            public void fail(String msg) {
                Ui.toast(TvActivity.this, "录制失败：" + (msg == null ? "未知原因" : msg));
            }
        });
    }

    private void play(MediaData.Channel ch, int idx) {
        if (idx < 0 || idx >= ch.urls.size()) idx = 0;
        String url = ch.urls.get(idx);
        android.content.Intent i =
                PlayerActivity.streamIntent(this, url, ch.name, "");
        // 把同频道的全部源一起带过去：第一条播不了，播放器自己往下换
        i.putExtra("stream_urls", ch.urls.toArray(new String[0]));
        startActivity(i);
    }

    private String host(String u) {
        try {
            java.net.URL x = new java.net.URL(u);
            String h = x.getHost();
            return h.startsWith("www.") ? h.substring(4) : h;
        } catch (Throwable t) {
            return "播放";
        }
    }
}
