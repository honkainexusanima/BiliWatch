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

/** 创作中心（轻量版）：本人资料、播放/获赞/粉丝、最近投稿，全部走公开空间接口。 */
public class CreatorActivity extends Activity {
    private LinearLayout headBox;
    private LinearLayout list;
    private ScrollView scroll;
    private TextView more;
    private long mid;
    private int page = 1;
    private boolean loading, end;

    public static Intent intent(Context c) {
        return new Intent(c, CreatorActivity.class);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        mid = BiliApi.selfUid();
        if (mid <= 0) {
            headBox.addView(Cards.empty(this, "登录后才有创作数据"));
            return;
        }
        loadHead();
        loadVideos();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        body.addView(Ui.topBar(this, "创作中心", v -> finish(), null));

        scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout all = Ui.col(this);
        all.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 20));
        scroll.addView(all);
        body.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        headBox = Ui.col(this);
        all.addView(headBox);
        all.addView(Cards.section(this, "最近投稿"));

        list = Ui.col(this);
        all.addView(list);

        more = Ui.button(this, "加载更多");
        more.setOnClickListener(v -> {
            if (!loading && !end) loadVideos();
        });
        all.addView(more, Cards.fullWidth(this, 6));
        root.addView(body, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void loadHead() {
        headBox.removeAllViews();
        headBox.addView(Cards.empty(this, "正在读取创作数据…"));
        Ui.bg(() -> {
            Models.User u = null;
            String err = null;
            try {
                u = BiliApi.spaceInfo(mid);
            } catch (Throwable t) {
                err = Ui.msg(t, "读取失败");
            }
            final Models.User got = u;
            final String bad = err;
            Ui.ui(() -> {
                headBox.removeAllViews();
                if (got == null) {
                    headBox.addView(Cards.empty(this, bad));
                    return;
                }
                LinearLayout card = Ui.row(this);
                card.setBackground(Ui.glass(this, 16));
                card.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
                ImageView face = new Cards.RoundImageView(this, 14);
                face.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
                ImageLoader.load(got.face, face, Ui.dp(this, 40));
                card.addView(face, Ui.lp(Ui.dp(this, 42), Ui.dp(this, 42)));
                LinearLayout col = Ui.col(this);
                col.setPadding(Ui.dp(this, 8), 0, 0, 0);
                col.addView(Ui.bold(this, Ui.ellipsis(got.name, 18), 11, Ui.TEXT));
                col.addView(Ui.text(this, "UID " + mid + " · Lv" + got.level, 8, Ui.SUB));
                card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                TextView space = Ui.chip(this, "主页");
                space.setOnClickListener(v -> startActivity(SpaceActivity.intent(this, mid, got.name)));
                card.addView(space);
                headBox.addView(card, Cards.fullWidth(this, 6));

                LinearLayout stats = Ui.row(this);
                stats.addView(stat("播放", got.view), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                stats.addView(stat("获赞", got.likes), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                stats.addView(stat("粉丝", got.follower), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                stats.addView(stat("稿件", got.videoCount), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                slp.topMargin = Ui.dp(this, 6);
                headBox.addView(stats, slp);

                LinearLayout tools = Ui.row(this);
                TextView copyUid = Ui.chip(this, "复制 UID");
                copyUid.setOnClickListener(v -> Ui.copyToClipboard(this, String.valueOf(mid)));
                tools.addView(copyUid);
                TextView refresh = Ui.chip(this, "刷新数据");
                refresh.setOnClickListener(v -> {
                    loadHead();
                    page = 1;
                    end = false;
                    list.removeAllViews();
                    loadVideos();
                });
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                rlp.leftMargin = Ui.dp(this, 4);
                tools.addView(refresh, rlp);
                bodyHint(headBox, "数据来自公开空间接口，不含收益/商单");
            });
        });
    }

    private void bodyHint(LinearLayout parent, String text) {
        TextView tv = Ui.text(this, text, 7.5f, Ui.SUB);
        tv.setPadding(0, Ui.dp(this, 4), 0, 0);
        parent.addView(tv);
    }

    private View stat(String label, long value) {
        LinearLayout col = Ui.col(this);
        col.setGravity(Gravity.CENTER);
        col.setBackground(Ui.glass(this, 12));
        col.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        col.addView(Ui.bold(this, Ui.num(value), 12, Ui.ACCENT));
        TextView l = Ui.text(this, label, 8, Ui.SUB);
        l.setGravity(Gravity.CENTER);
        col.addView(l);
        return col;
    }

    private void loadVideos() {
        if (loading) return;
        loading = true;
        more.setText("加载中…");
        final int p = page;
        Ui.bg(() -> {
            List<Models.Video> got = null;
            String err = null;
            try {
                got = BiliApi.userVideos(mid, p, "pubdate");
            } catch (Throwable t) {
                err = Ui.msg(t, "投稿读取失败");
            }
            final List<Models.Video> data = got;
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
                    if (list.getChildCount() == 0) list.addView(Cards.empty(this, "还没有投稿"));
                    return;
                }
                for (Models.Video v : data) {
                    View card = Cards.video(this, v, x -> VideoActions.open(this, v));
                    Ui.longPress(card, x -> { VideoActions.menu(this, v); return true; });
                    list.addView(card, Cards.fullWidth(this, 4));
                }
                page++;
                more.setText("加载更多");
            });
        });
    }
}
