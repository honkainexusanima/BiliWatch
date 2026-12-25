package com.bili.watch;

import android.app.Activity;
import android.app.AlertDialog;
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

/** 收音机：国内 / 世界 两个分区，1551 个台，点一下直接进播放器。 */
public class RadioActivity extends Activity {
    private static final int PAGE = 40;

    private int world = 0;
    private String query = "";
    private int shown = PAGE;
    private LinearLayout list;
    private TextView empty;
    private TextView count;
    private TextView tabCn;
    private TextView tabWr;
    private TextView searchChip;

    public static Intent intent(Context c) {
        return new Intent(c, RadioActivity.class);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        render();
        // 媒体表联网获取：没缓存时后台拉，回来后重画一次
        if (!MediaData.loaded()) {
            MediaData.warm(this, () -> {
                if (!isFinishing()) render();
            });
        }
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        body.addView(Ui.topBar(this, "收音机", v -> finish(), null));

        LinearLayout tabs = Ui.row(this);
        tabCn = Ui.pill(this, "国内", true);
        tabCn.setOnClickListener(v -> {
            if (world == 0) return;
            world = 0;
            shown = PAGE;
            render();
        });
        tabWr = Ui.pill(this, "世界", false);
        tabWr.setOnClickListener(v -> {
            if (world == 1) return;
            world = 1;
            shown = PAGE;
            render();
        });
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, Ui.dp(this, 24), 1f);
        tabs.addView(tabCn, tl);
        LinearLayout.LayoutParams tl2 = new LinearLayout.LayoutParams(0, Ui.dp(this, 24), 1f);
        tl2.leftMargin = Ui.dp(this, 5);
        tabs.addView(tabWr, tl2);
        body.addView(tabs, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 26)));

        LinearLayout row2 = Ui.row(this);
        searchChip = Ui.chip(this, "搜台名");
        searchChip.setOnClickListener(v -> askSearch());
        row2.addView(searchChip);
        count = Ui.text(this, "", 8f, Ui.SUB);
        count.setPadding(Ui.dp(this, 6), 0, 0, 0);
        row2.addView(count, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(row2, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 24)));

        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout holder = Ui.col(this);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 4));
        holder.addView(list);
        empty = Ui.text(this, "", 9f, Ui.SUB);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12));
        empty.setVisibility(View.GONE);
        holder.addView(empty);
        scroll.addView(holder);
        body.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(body, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void askSearch() {
        EditText ed = new EditText(this);
        ed.setHint("台名 / 城市 / 类型");
        ed.setSingleLine(true);
        ed.setInputType(InputType.TYPE_CLASS_TEXT);
        ed.setText(query);
        ed.setTextSize(13);
        new AlertDialog.Builder(this)
                .setTitle("搜台")
                .setView(ed)
                .setPositiveButton("搜", (d, w) -> {
                    query = ed.getText().toString().trim();
                    shown = PAGE;
                    render();
                })
                .setNegativeButton("清空", (d, w) -> {
                    query = "";
                    shown = PAGE;
                    render();
                })
                .show();
    }

    private List<MediaData.Station> filtered() {
        List<MediaData.Station> all = MediaData.stations(this);
        List<MediaData.Station> out = new ArrayList<>();
        String q = query.toLowerCase(java.util.Locale.ROOT);
        for (MediaData.Station s : all) {
            if (s.world != world) continue;
            if (!q.isEmpty()) {
                if (!(s.name.toLowerCase(java.util.Locale.ROOT).contains(q)
                        || s.where.toLowerCase(java.util.Locale.ROOT).contains(q)
                        || s.tags.toLowerCase(java.util.Locale.ROOT).contains(q))) continue;
            }
            out.add(s);
        }
        return out;
    }

    private void render() {
        Ui.pillSet(tabCn, world == 0);
        Ui.pillSet(tabWr, world == 1);
        Ui.pillSet(searchChip, !query.isEmpty());
        searchChip.setText(query.isEmpty() ? "搜台名" : "搜：" + Ui.ellipsis(query, 8));
        List<MediaData.Station> data = filtered();
        count.setText(data.size() + " 个台");
        list.removeAllViews();
        if (data.isEmpty()) {
            empty.setVisibility(View.VISIBLE);
            if (!query.isEmpty()) {
                empty.setText("没找到匹配的电台\n换个关键词试试");
            } else if (!MediaData.loaded()) {
                empty.setText(MediaData.warming() ? "正在联网获取电台表…" : "电台表还没下好");
                addReload();
            } else {
                empty.setText("这个分区暂时没有电台");
            }
            return;
        }
        empty.setVisibility(View.GONE);
        int n = Math.min(shown, data.size());
        for (int i = 0; i < n; i++) {
            final MediaData.Station s = data.get(i);
            list.addView(row(i + 1, s), rowLp(i));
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

    /** 空列表底下挂一个「重新获取」，网络恢复后不用退出重进。 */
    private void addReload() {
        TextView b = Ui.button(this, "重新获取电台表");
        b.setOnClickListener(v -> {
            Ui.toast(this, "正在重新获取…");
            new Thread(() -> {
                final boolean ok = MediaData.refresh(getApplicationContext());
                Ui.ui(() -> {
                    if (isFinishing()) return;
                    render();
                    Ui.toast(RadioActivity.this, ok ? "已更新电台表" : "获取失败，检查网络后再试");
                });
            }, "bw-radio-reload").start();
        });
        list.addView(b, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 26)));
    }

    private LinearLayout.LayoutParams rowLp(int i) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        if (i > 0) lp.topMargin = Ui.dp(this, 3);
        return lp;
    }

    private View row(int no, final MediaData.Station s) {
        LinearLayout r = Ui.row(this);
        r.setBackground(Ui.glass(this, 10));
        r.setPadding(Ui.dp(this, 7), Ui.dp(this, 5), Ui.dp(this, 6), Ui.dp(this, 5));
        r.setGravity(Gravity.CENTER_VERTICAL);

        TextView idx = Ui.text(this, String.valueOf(no), 8f, Ui.SUB);
        idx.setMinWidth(Ui.dp(this, 14));
        r.addView(idx);

        LinearLayout col = Ui.col(this);
        TextView name = Ui.bold(this, s.name, 10f, Ui.TEXT);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(name);
        String sub = s.where;
        if (!s.tags.isEmpty() && !s.tags.equals(s.where)) sub = s.where + " · " + s.tags;
        TextView info = Ui.text(this, sub, 8f, Ui.SUB);
        info.setSingleLine(true);
        info.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(info);
        r.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView play = Ui.iconText(this, "play", "", 12f, Ui.ACCENT);
        r.addView(play, new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));
        r.setOnClickListener(v -> startActivity(PlayerActivity.streamIntent(
                this, s.url, s.name, referer(s.url))));
        // 长按：不进播放器直接录这段电台（保存到 本地文件 → 录制）
        Ui.longPress(r, v -> {
            if (Recorder.running()) {
                Recorder.stop();
                Ui.toast(this, "已在收尾上一段，稍后再录");
                return true;
            }
            Ui.toast(this, "开始录音：" + s.name);
            Recorder.start(this, s.url, referer(s.url), s.name, new Recorder.Cb() {
                @Override
                public void tick(long bytes, int sec) {
                }

                @Override
                public void done(java.io.File f, long bytes) {
                    Ui.toast(RadioActivity.this, "已保存 " + f.getName());
                }

                @Override
                public void fail(String msg) {
                    Ui.toast(RadioActivity.this, "录音失败：" + (msg == null ? "未知原因" : msg));
                }
            });
            return true;
        });
        return r;
    }

    /** 蜻蜓/QQ 音乐电台源对 Referer 敏感，按域名给一个。 */
    static String referer(String url) {
        if (url == null) return null;
        if (url.contains("qingting")) return "https://m.qingting.fm/";
        if (url.contains("qtfm")) return "https://m.qtfm.cn/";
        if (url.contains("radio.cn")) return "https://www.radio.cn/";
        return null;
    }
}
