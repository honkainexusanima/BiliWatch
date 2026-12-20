package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** 视频合集 / 系列：按顺序列出剧集，点一条进详情。 */
public class CollectionActivity extends Activity {
    private long mid;
    private long seasonId;
    private String kind = "season";
    private String title = "合集";
    private LinearLayout list;
    private TextView more;
    private int page = 1;
    private boolean loading = false;

    public static Intent intent(Context c, long mid, long seasonId, String title) {
        return intent(c, mid, seasonId, title, "season");
    }

    public static Intent intent(Context c, long mid, long id, String title, String kind) {
        Intent i = new Intent(c, CollectionActivity.class);
        i.putExtra("mid", mid);
        i.putExtra("seasonId", id);
        i.putExtra("title", title);
        i.putExtra("kind", kind);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        mid = getIntent().getLongExtra("mid", 0);
        seasonId = getIntent().getLongExtra("seasonId", 0);
        String k = getIntent().getStringExtra("kind");
        if ("series".equals(k)) kind = "series";
        String t = getIntent().getStringExtra("title");
        if (t != null && !t.isEmpty()) title = t;
        Ui.applyMetrics(this);
        setContentView(build());
        if (seasonId <= 0) loadSeasons();
        else load(1);
    }

    private View build() {
        Ui.Page g = Ui.page(this, Ui.ellipsis(title, 12), null, 4, 10);
        list = g.list;
        more = Ui.pill(this, "加载更多", false);
        more.setOnClickListener(v -> load(page + 1));
        more.setVisibility(View.GONE);
        g.body.addView(more, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 28)));
        return g.root;
    }

    private void loadSeasons() {
        Ui.bg(() -> {
            List<Models.Item> got = null;
            String err = null;
            try {
                got = BiliApi.seasons(mid);
            } catch (Throwable t) {
                err = Ui.msg(t, "读取失败");
            }
            final List<Models.Item> data = got;
            final String e = err;
            Ui.ui(() -> {
                list.removeAllViews();
                if (data == null || data.isEmpty()) {
                    list.addView(Cards.empty(this, data == null ? "合集加载失败：" + e : "还没有合集"));
                    return;
                }
                for (Models.Item it : data) {
                    LinearLayout row = Ui.row(this);
                    row.setBackground(Ui.glass(this, 12));
                    row.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
                    android.widget.ImageView cover = Cards.cover(this, 30, 40);
                    ImageLoader.load(it.cover, cover, Ui.dp(this, 30));
                    row.addView(cover);
                    LinearLayout col = Ui.col(this);
                    col.setPadding(Ui.dp(this, 8), 0, 0, 0);
                    col.addView(Ui.bold(this, it.title, 10, Ui.TEXT));
                    col.addView(Ui.text(this, it.count + " 个视频", 8, Ui.SUB));
                    row.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                    row.addView(Ui.text(this, "›", 12, Ui.SUB));
                    final long sid = it.id;
                    final String name = it.title;
                    row.setOnClickListener(v -> {
                        Intent i = CollectionActivity.intent(this, mid, sid, name, it.key);
                        startActivity(i);
                    });
                    list.addView(row, Cards.fullWidth(this, 4));
                }
            });
        });
    }

    private void load(int p) {
        if (loading || seasonId <= 0) return;
        loading = true;
        more.setVisibility(View.VISIBLE);
        more.setText(Lang.t("加载中…"));
        final int target = p;
        Ui.bg(() -> {
            List<Models.Video> got = null;
            String err = null;
            try {
                got = "series".equals(kind)
                        ? BiliApi.seriesArchives(mid, seasonId, target)
                        : BiliApi.seasonArchives(mid, seasonId, target);
            } catch (Throwable t) {
                err = Ui.msg(t, "读取失败");
            }
            final List<Models.Video> data = got;
            final String e = err;
            Ui.ui(() -> {
                loading = false;
                if (data == null) {
                    if (list.getChildCount() == 0) {
                        TextView tv = Cards.empty(this, "合集加载失败：" + e + "\n\n点这里重试");
                        tv.setOnClickListener(v -> load(1));
                        list.addView(tv);
                    }
                    more.setText(Lang.t("重试"));
                    return;
                }
                for (Models.Video v : data) {
                    View row = Cards.video(this, v, x -> {
                        PlayQueue.items = data;
                        PlayQueue.index = data.indexOf(v);
                        Intent i = new Intent(this, VideoDetailActivity.class);
                        i.putExtra("bvid", v.bvid);
                        i.putExtra("cid", v.cid);
                        i.putExtra("title", v.title);
                        startActivity(i);
                    });
                    list.addView(row, Cards.fullWidth(this, 4));
                }
                page = target;
                if (data.size() >= 30) more.setText(Lang.t("加载更多"));
                else more.setVisibility(View.GONE);
            });
        });
    }
}
