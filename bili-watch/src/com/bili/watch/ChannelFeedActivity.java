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
import java.util.List;

/** 单个分区：最新投稿 / 分区排行两个视角，翻到底自动接着加载。 */
public class ChannelFeedActivity extends Activity {
    private static final String EXTRA_RID = "rid";
    private static final String EXTRA_NAME = "name";

    private int rid;
    private String name = "分区";
    private int tab = 0; // 0 最新 1 排行
    private int page = 1;
    private boolean loading;
    private boolean end;
    private LinearLayout list;
    private TextView more;
    private TextView tabNew, tabRank;
    private final List<Object> items = new ArrayList<>();

    public static Intent intent(Context c, int rid, String name) {
        Intent i = new Intent(c, ChannelFeedActivity.class);
        i.putExtra(EXTRA_RID, rid);
        i.putExtra(EXTRA_NAME, name);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        rid = getIntent().getIntExtra(EXTRA_RID, 0);
        String n = getIntent().getStringExtra(EXTRA_NAME);
        if (n != null && !n.isEmpty()) name = n;
        if (!ChannelActivity.hasNew(String.valueOf(rid)) && ChannelActivity.hasRank(String.valueOf(rid))) {
            tab = 1;
        }
        setContentView(build());
        load(1);
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout pane = Ui.col(this);
        pane.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        pane.addView(Ui.topBar(this, name, v -> finish(), null));

        LinearLayout tabs = Ui.row(this);
        tabs.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 3));
        tabNew = Ui.chip(this, "最新");
        tabNew.setOnClickListener(v -> switchTab(0));
        tabs.addView(tabNew);
        tabRank = Ui.chip(this, "排行");
        tabRank.setOnClickListener(v -> switchTab(1));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.leftMargin = Ui.dp(this, 4);
        if (ChannelActivity.hasRank(String.valueOf(rid))) tabs.addView(tabRank, rlp);
        else tabRank.setVisibility(View.GONE);
        pane.addView(tabs);
        tabNew.setVisibility(ChannelActivity.hasNew(String.valueOf(rid)) ? View.VISIBLE : View.GONE);

        ScrollView sc = Ui.scrollView(this);
        sc.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, 0, 0, Ui.dp(this, 8));
        more = Ui.text(this, "载入中…", 8, Ui.SUB);
        more.setGravity(Gravity.CENTER);
        more.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 12));
        more.setOnClickListener(v -> {
            if (!end) load(page);
        });
        list.addView(more);
        sc.addView(list);
        pane.addView(sc, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(pane, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        paintTabs();
        return root;
    }

    private void paintTabs() {
        tabNew.setTextColor(tab == 0 ? Ui.ACCENT : Ui.SUB);
        tabRank.setTextColor(tab == 1 ? Ui.ACCENT : Ui.SUB);
    }

    private void switchTab(int t) {
        if (tab == t) return;
        tab = t;
        paintTabs();
        list.removeAllViews();
        list.addView(more);
        items.clear();
        end = false;
        page = 1;
        load(1);
    }

    private void openVideo(Models.Video v) {
        Intent i = new Intent(this, VideoDetailActivity.class);
        i.putExtra("bvid", v.bvid);
        i.putExtra("cid", v.cid);
        i.putExtra("title", v.title);
        startActivity(i);
    }

    private void load(final int p) {
        if (loading) return;
        loading = true;
        more.setText("载入中…");
        final int t = tab;
        Ui.bg(() -> {
            List<Models.Video> got = null;
            String err = null;
            try {
                got = t == 0 ? BiliApi.channelNew(rid, p) : (p == 1 ? BiliApi.channelRank(rid) : new ArrayList<>());
            } catch (Throwable e) {
                err = Ui.msg(e, "加载失败");
            }
            final List<Models.Video> g = got;
            final String e = err;
            Ui.ui(() -> {
                loading = false;
                if (e != null) {
                    more.setText(e + " · 点此重试");
                    return;
                }
                if (g == null || g.isEmpty()) {
                    end = true;
                    more.setText(items.isEmpty() ? "这个分区暂时没有内容" : "没有更多了");
                    return;
                }
                more.setText("");
                int idx = list.indexOfChild(more);
                for (Models.Video v : g) {
                    View card = Cards.video(this, v, x -> openVideo(v));
                    list.addView(card, idx++, Cards.fullWidth(this, 5));
                }
                items.addAll(g);
                page = p + 1;
                if (t == 1 || g.size() < 20) {
                    end = true;
                    more.setText("没有更多了");
                } else {
                    more.setText("继续加载 ▾");
                }
            });
        });
    }
}
