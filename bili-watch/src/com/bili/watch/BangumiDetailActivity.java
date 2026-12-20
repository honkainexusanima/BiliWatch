package com.bili.watch;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.IOException;
import java.util.List;

/** 番剧详情：封面、追番、剧集列表。 */
public class BangumiDetailActivity extends Activity {
    private long season;
    private String title;
    private LinearLayout eps;
    private TextView followBtn;

    public static Intent intent(Activity c, long seasonId, String title) {
        Intent i = new Intent(c, BangumiDetailActivity.class);
        i.putExtra("season", seasonId);
        i.putExtra("title", title);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        season = getIntent().getLongExtra("season", 0);
        title = getIntent().getStringExtra("title");
        Ui.applyMetrics(this);
        setContentView(build());
        load();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        page.addView(Ui.topBar(this, title == null ? "番剧" : title, v -> finish(), null));

        LinearLayout head = Ui.row(this);
        head.setBackground(Ui.glassStrong(this, 14));
        head.setPadding(Ui.dp(this, 7), Ui.dp(this, 7), Ui.dp(this, 7), Ui.dp(this, 7));
        ImageView cover = new Cards.RoundImageView(this, 10);
        cover.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        head.addView(cover, Ui.lp(Ui.dp(this, 74), Ui.dp(this, 96)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 8), 0, 0, 0);
        TextView t = Ui.bold(this, title == null ? "" : title, 11, Ui.TEXT);
        col.addView(t, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView info = Ui.text(this, "", 8.5f, Ui.SUB);
        info.setId(android.R.id.text1);
        info.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 4));
        col.addView(info, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        followBtn = Ui.accentButton(this, "追番");
        followBtn.setGravity(Gravity.CENTER);
        col.addView(followBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 26)));
        head.addView(col, Ui.lp(0, Ui.dp(this, 96), 1));
        page.addView(head, Cards.fullWidth(this, 4));

        seasonRow = Ui.row(this);
        seasonRow.setVisibility(View.GONE);
        page.addView(seasonRow, Cards.fullWidth(this, 3));
        page.addView(Cards.section(this, "点任意一话播放"));
        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        eps = Ui.col(this);
        eps.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 10));
        scroll.addView(eps);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        this.cover = cover;
        this.info = info;
        return root;
    }

    private ImageView cover;
    private TextView info;
    private LinearLayout seasonRow;

    private void load() {
        Ui.bg(() -> {
            Models.Item show = null;
            List<Models.Item> list = null;
            String err = null;
            try {
                if (season <= 0) throw new IOException("缺少番剧 ID");
                show = BiliApi.bangumiDetail(season);
                list = BiliApi.bangumiEpisodes(season);
            } catch (Throwable t) {
                err = Ui.msg(t, "加载失败");
            }
            final Models.Item s = show;
            final List<Models.Item> es = list;
            final String e = err;
            Ui.ui(() -> {
                if (e != null) {
                    info.setText(e);
                    return;
                }
                ImageLoader.load(s.cover, cover, Ui.dp(this, 120));
                if (!s.title.isEmpty() && (title == null || title.isEmpty())) {
                    title = s.title;
                }
                info.setText(s.sub);
                loadSeasons();
                followBtn.setText(Lang.t("追番"));
                followBtn.setOnClickListener(v -> toggleFollow());
                if (es == null || es.isEmpty()) {
                    eps.addView(Cards.empty(this, "还没有剧集"));
                    return;
                }
                for (int ei = 0; ei < es.size(); ei++) {
                    final Models.Item it = es.get(ei);
                    final int epIdx = ei;
                    LinearLayout row = Ui.row(this);
                    row.setBackground(Ui.glass(this, 12));
                    row.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
                    LinearLayout col = Ui.col(this);
                    col.addView(Ui.bold(this, it.title, 10, Ui.TEXT));
                    if (!it.sub.isEmpty()) col.addView(Ui.text(this, it.sub, 8, Ui.SUB));
                    row.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                    TextView go = Ui.chip(this, "播放");
                    row.addView(go);
                    row.setOnClickListener(x -> openEp(it, epIdx));
                    eps.addView(row, Cards.fullWidth(this, 4));
                }
            });
        });
    }

    /** 同系列其它季 / 剧场版 / OVA，点一下整季切换。 */
    private void loadSeasons() {
        Ui.bg(() -> {
            List<Models.Item> ss = null;
            try {
                ss = BiliApi.bangumiSeasons(season);
            } catch (Throwable ignored) {
            }
            final List<Models.Item> data = ss;
            Ui.ui(() -> {
                if (seasonRow == null || data == null || data.size() <= 1) return;
                seasonRow.removeAllViews();
                for (Models.Item it : data) {
                    final Models.Item one = it;
                    TextView chip = Ui.pill(this, Ui.ellipsis(it.title, 10), it.id == season);
                    chip.setOnClickListener(v -> {
                        if (one.id == season) return;
                        startActivity(BangumiDetailActivity.intent(this, one.id, one.title));
                        finish();
                    });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 22));
                    lp.rightMargin = Ui.dp(this, 4);
                    seasonRow.addView(chip, lp);
                }
                seasonRow.setVisibility(View.VISIBLE);
            });
        });
    }

    private void toggleFollow() {
        Ui.bg(() -> {
            String err = null;
            try {
                BiliApi.followBangumi(season, true);
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final String e = err;
            Ui.ui(() -> Ui.toast(this, e == null ? "已加入追番" : ("操作失败：" + e)));
        });
    }

    private void openEp(Models.Item it, int epIndex) {
        String[] p = it.key.split("\\|");
        Intent i = new Intent(this, VideoDetailActivity.class);
        i.putExtra("bvid", p.length > 0 ? p[0] : "");
        i.putExtra("cid", p.length > 1 ? parseLong(p[1]) : 0L);
        i.putExtra("title", it.title);
        i.putExtra("cover", it.cover);
        if (season > 0) {
            i.putExtra("season", season);
            i.putExtra("epIndex", epIndex);
        }
        startActivity(i);
    }

    private long parseLong(String s) {
        try {
            return Long.parseLong(s);
        } catch (Throwable t) {
            return 0;
        }
    }
}
