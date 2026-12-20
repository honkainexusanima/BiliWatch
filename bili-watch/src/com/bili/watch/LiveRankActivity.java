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

import java.util.List;

/** 直播间在线榜：贡献值、财富等级、舰长等级，点人进空间。 */
public class LiveRankActivity extends Activity {
    private long anchor, room;
    private String title;
    private LinearLayout list;
    private ScrollView scroll;
    private TextView more;
    private int page = 1;
    private boolean loading, end;

    public static Intent intent(Context c, long anchor, long room, String title) {
        Intent i = new Intent(c, LiveRankActivity.class);
        i.putExtra("anchor", anchor);
        i.putExtra("room", room);
        i.putExtra("title", title == null ? "" : title);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        anchor = getIntent().getLongExtra("anchor", 0);
        room = getIntent().getLongExtra("room", 0);
        String t = getIntent().getStringExtra("title");
        title = t == null ? "" : t;
        Ui.applyMetrics(this);
        setContentView(build());
        load();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        body.addView(Ui.topBar(this, title.isEmpty() ? "在线榜" : title + " · 在线榜",
                v -> finish(), null));
        scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 16));
        scroll.addView(list);
        body.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        more = Ui.button(this, "加载更多");
        more.setOnClickListener(v -> { if (!loading && !end) load(); });
        body.addView(more, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 28)));
        root.addView(body, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void load() {
        if (loading) return;
        loading = true;
        more.setText("加载中…");
        final int p = page;
        Ui.bg(() -> {
            List<Models.Item> got = null;
            String err = null;
            try {
                got = BiliApi.liveOnlineRank(anchor, room, p);
            } catch (Throwable t) {
                err = Ui.msg(t, "榜单读取失败");
            }
            final List<Models.Item> data = got;
            final String e = err;
            Ui.ui(() -> {
                loading = false;
                if (data == null) {
                    more.setText("重试");
                    if (list.getChildCount() == 0) list.addView(Cards.empty(this, e));
                    return;
                }
                if (data.isEmpty()) {
                    end = true;
                    more.setVisibility(View.GONE);
                    if (list.getChildCount() == 0) list.addView(Cards.empty(this, "榜单还没有人"));
                    return;
                }
                for (Models.Item it : data) list.addView(card(it), Cards.fullWidth(this, 4));
                page++;
                more.setText("加载更多");
            });
        });
    }

    private View card(Models.Item it) {
        LinearLayout row = Ui.row(this);
        row.setBackground(Ui.glass(this, 14));
        row.setPadding(Ui.dp(this, 6), Ui.dp(this, 5), Ui.dp(this, 6), Ui.dp(this, 5));
        TextView rank = Ui.bold(this, String.valueOf(it.count), 12,
                it.count <= 3 ? Ui.ACCENT : Ui.SUB);
        rank.setGravity(Gravity.CENTER);
        row.addView(rank, Ui.lp(Ui.dp(this, 24), Ui.dp(this, 30)));
        ImageView face = new Cards.RoundImageView(this, 10);
        face.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(it.cover, face, Ui.dp(this, 28));
        row.addView(face, Ui.lp(Ui.dp(this, 28), Ui.dp(this, 28)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 7), 0, 0, 0);
        col.addView(Ui.bold(this, Ui.ellipsis(it.title, 18), 10, Ui.TEXT));
        col.addView(Ui.text(this, Ui.ellipsis(it.sub, 34), 8, Ui.SUB));
        row.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        row.setOnClickListener(v -> {
            if (it.id > 0) startActivity(SpaceActivity.intent(this, it.id, it.title));
        });
        Ui.longPress(row, v -> {
            Sheet.list(this, Ui.ellipsis(it.title, 14),
                    new String[]{"复制昵称", "复制 UID", "打开空间"}, -1, w -> {
                        if (w == 0) Ui.copyToClipboard(this, it.title);
                        else if (w == 1) Ui.copyToClipboard(this, String.valueOf(it.id));
                        else startActivity(SpaceActivity.intent(this, it.id, it.title));
                    });
            return true;
        });
        return row;
    }
}
