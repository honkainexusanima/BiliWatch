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

/** 话题广场：热门话题列表，点进去看话题下的动态。 */
public class TopicActivity extends Activity {
    private LinearLayout list;
    private int page = 1;
    private boolean loading;
    private TextView more;

    public static Intent intent(Context c) {
        return new Intent(c, TopicActivity.class);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        load(1);
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        body.addView(Ui.topBar(this, "话题广场", v -> finish(), null));
        android.widget.ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 6));
        scroll.addView(list);
        body.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        more = Ui.button(this, "加载更多话题");
        more.setOnClickListener(v -> load(page + 1));
        body.addView(more, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 28)));
        root.addView(body, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void load(final int p) {
        if (loading) return;
        loading = true;
        more.setText("加载中…");
        Ui.bg(() -> {
            List<Models.Item> got = null;
            String err = null;
            try {
                got = BiliApi.topics(p);
            } catch (Throwable t) {
                err = Ui.msg(t, "话题加载失败");
            }
            final List<Models.Item> data = got;
            final String e = err;
            Ui.ui(() -> {
                loading = false;
                more.setText("加载更多话题");
                if (data == null) {
                    more.setVisibility(View.GONE);
                    if (list.getChildCount() == 0) {
                        TextView retry = Cards.empty(this, e + "\n\n点这里重试");
                        retry.setOnClickListener(v -> load(p));
                        list.addView(retry);
                    }
                    return;
                }
                if (p == 1) list.removeAllViews();
                if (data.isEmpty()) {
                    more.setVisibility(View.GONE);
                    if (p == 1) list.addView(Cards.empty(this, "暂无热门话题"));
                    else Ui.toast(this, "没有更多话题了");
                    return;
                }
                page = p;
                for (Models.Item it : data) list.addView(row(it), Cards.fullWidth(this, 4));
                if (data.size() < 20) more.setVisibility(View.GONE);
            });
        });
    }

    private View row(final Models.Item it) {
        LinearLayout card = Ui.row(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(Ui.glass(this, 12));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        TextView hash = Ui.bold(this, "#", 14, Ui.ACCENT);
        card.addView(hash, Ui.lp(Ui.dp(this, 14), LinearLayout.LayoutParams.WRAP_CONTENT));
        LinearLayout col = Ui.col(this);
        col.addView(Ui.bold(this, Ui.ellipsis(it.title == null ? "" : it.title, 20), 10, Ui.TEXT));
        String sub = it.sub == null || it.sub.isEmpty()
                ? (it.count > 0 ? Ui.num(it.count) + " 浏览" : "热门话题")
                : it.sub;
        col.addView(Ui.text(this, sub, 7.5f, Ui.SUB));
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.addView(Ui.text(this, "›", 13, Ui.SUB));
        card.setOnClickListener(v -> startActivity(
                DynamicsActivity.intentTopic(this, it.id, it.title)));
        card.setOnLongClickListener(v -> {
            Ui.copyToClipboard(this, "#" + (it.title == null ? "" : it.title));
            Ui.toast(this, "已复制话题");
            return true;
        });
        return card;
    }
}
