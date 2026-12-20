package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** 每周必看：按期刊号翻，列出这一期入选的视频。 */
public class WeeklyActivity extends Activity {
    private List<Models.Item> issues;
    private int number;
    private String subject = "";
    private LinearLayout list;
    private LinearLayout issueRow;
    private TextView titleTv;

    public static Intent intent(Context c) {
        return new Intent(c, WeeklyActivity.class);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        loadIssues();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        body.addView(Ui.topBar(this, "每周必看", v -> finish(), null));
        titleTv = Ui.text(this, "正在读取期数…", 8.5f, Ui.SUB);
        body.addView(titleTv, Cards.fullWidth(this, 4));

        issueRow = Ui.row(this);
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(issueRow);
        body.addView(hs, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 26)));

        android.widget.ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 20));
        scroll.addView(list);
        body.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(body, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void loadIssues() {
        Ui.bg(() -> {
            List<Models.Item> got = null;
            String err = null;
            try {
                got = BiliApi.weeklyList();
            } catch (Throwable t) {
                err = Ui.msg(t, "期数读取失败");
            }
            final List<Models.Item> data = got;
            final String e = err;
            Ui.ui(() -> {
                if (data == null || data.isEmpty()) {
                    titleTv.setText(e == null ? "还没有每周必看" : e);
                    return;
                }
                issues = data;
                number = data.get(0).count;
                subject = data.get(0).sub;
                paintIssues();
                load(number);
            });
        });
    }

    private void paintIssues() {
        issueRow.removeAllViews();
        int start = 0;
        for (int i = 0; i < issues.size(); i++) {
            if (issues.get(i).count == number) {
                start = Math.max(0, Math.min(i - 3, issues.size() - 7));
                break;
            }
        }
        for (int i = start; i < issues.size() && i < start + 7; i++) {
            final Models.Item it = issues.get(i);
            TextView c = Ui.pill(this, "第" + it.count + "期", it.count == number);
            c.setOnClickListener(v -> {
                number = it.count;
                subject = it.sub;
                paintIssues();
                load(number);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 20));
            lp.rightMargin = Ui.dp(this, 4);
            issueRow.addView(c, lp);
        }
        TextView all = Ui.chip(this, "全部期数");
        all.setOnClickListener(v -> {
            String[] names = new String[issues.size()];
            for (int i = 0; i < issues.size(); i++) names[i] = issues.get(i).title;
            Sheet.list(this, "选择期数", names, -1, i -> {
                number = issues.get(i).count;
                subject = issues.get(i).sub;
                paintIssues();
                load(number);
            });
        });
        issueRow.addView(all);
    }

    private void load(final int n) {
        list.removeAllViews();
        titleTv.setText("第 " + n + " 期" + (subject.isEmpty() ? "" : " · " + subject));
        list.addView(Ui.text(this, "正在读取这一期…", 8, Ui.SUB));
        Ui.bg(() -> {
            List<Models.Video> got = null;
            String err = null;
            try {
                got = BiliApi.weeklyOne(n);
            } catch (Throwable t) {
                err = Ui.msg(t, "这一期读取失败");
            }
            final List<Models.Video> data = got;
            final String e = err;
            Ui.ui(() -> {
                list.removeAllViews();
                if (data == null || data.isEmpty()) {
                    TextView retry = Cards.empty(this, (e == null ? "这一期没有视频" : e) + "\n\n点这里重试");
                    retry.setOnClickListener(v -> load(n));
                    list.addView(retry);
                    return;
                }
                list.addView(Ui.text(this, "共 " + data.size() + " 个视频 · 点开播放", 8, Ui.SUB),
                        Cards.fullWidth(this, 4));
                for (Models.Video v : data) {
                    View card = Cards.video(this, v, x -> open(v));
                    Ui.longPress(card, x -> {
                        VideoActions.menu(this, v);
                        return true;
                    });
                    list.addView(card, Cards.fullWidth(this, 5));
                }
                TextView prev = Ui.chip(this, "上一期");
                prev.setOnClickListener(v -> {
                    for (int i = 0; i < issues.size(); i++) {
                        if (issues.get(i).count == number && i + 1 < issues.size()) {
                            number = issues.get(i + 1).count;
                            subject = issues.get(i + 1).sub;
                            paintIssues();
                            load(number);
                            return;
                        }
                    }
                    Ui.toast(this, "已经是最早一期");
                });
                TextView next = Ui.chip(this, "下一期");
                next.setOnClickListener(v -> {
                    for (int i = 0; i < issues.size(); i++) {
                        if (issues.get(i).count == number && i > 0) {
                            number = issues.get(i - 1).count;
                            subject = issues.get(i - 1).sub;
                            paintIssues();
                            load(number);
                            return;
                        }
                    }
                    Ui.toast(this, "已经是最新一期");
                });
                LinearLayout nav = Ui.row(this);
                nav.setGravity(Gravity.CENTER);
                nav.addView(prev);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.leftMargin = Ui.dp(this, 6);
                nav.addView(next, lp);
                list.addView(nav, Cards.fullWidth(this, 8));
            });
        });
    }

    private void open(Models.Video v) {
        Intent i = new Intent(this, VideoDetailActivity.class);
        i.putExtra("bvid", v.bvid);
        i.putExtra("cid", v.cid);
        i.putExtra("title", v.title);
        i.putExtra("cover", v.cover);
        i.putExtra("owner", v.owner);
        startActivity(i);
    }
}
