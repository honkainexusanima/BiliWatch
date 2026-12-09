package com.bili.watch;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 投币记录：按时间列出投过币的视频，点进视频详情。 */
public class CoinLogActivity extends Activity {
    private LinearLayout list;
    private TextView foot;
    private int page = 1;
    private boolean loading, ended;
    private final List<Models.Video> all = new ArrayList<>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        load();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout pageCol = Ui.col(this);
        pageCol.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        pageCol.addView(Ui.topBar(this, "投币记录", v -> finish(), null));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 22));
        scroll.addView(list, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        pageCol.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(pageCol, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void load() {
        if (loading || ended) return;
        loading = true;
        showFoot("加载中…");
        Ui.bg(() -> {
            try {
                final List<Models.Video> got = BiliApi.coinLog(page);
                Ui.ui(() -> {
                    loading = false;
                    if (got.isEmpty()) {
                        ended = true;
                        showFoot(all.isEmpty() ? "还没有投币记录" : "没有更多了");
                        if (all.isEmpty()) list.addView(Cards.empty(this, "投币后会出现在这里"));
                        return;
                    }
                    for (Models.Video v : got) {
                        all.add(v);
                        list.addView(Cards.video(this, v, x -> open(v)), Cards.fullWidth(this, 3));
                    }
                    page++;
                    showFoot("继续上滑加载更多 · 共 " + all.size() + " 条");
                    if (got.size() < 20) {
                        ended = true;
                        showFoot("已全部加载 · 共 " + all.size() + " 条");
                    }
                });
            } catch (Throwable t) {
                Ui.ui(() -> {
                    loading = false;
                    ended = true;
                    String m = t.getMessage();
                    showFoot(m == null || m.isEmpty() ? "加载失败，稍后重试" : m);
                });
            }
        });
    }

    private void open(Models.Video v) {
        Intent i = new Intent(this, VideoDetailActivity.class);
        i.putExtra("bvid", v.bvid);
        i.putExtra("aid", v.aid);
        i.putExtra("title", v.title);
        startActivity(i);
    }

    private void showFoot(String s) {
        if (foot == null) {
            foot = Ui.text(this, s, 8, Ui.SUB);
            foot.setGravity(Gravity.CENTER);
            foot.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 4));
            foot.setOnClickListener(v -> load());
            list.addView(foot);
        } else {
            foot.setText(s);
        }
    }
}
