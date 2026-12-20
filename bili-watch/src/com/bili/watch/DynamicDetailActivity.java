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

/** 动态详情：正文、图片、点赞、评论。 */
public class DynamicDetailActivity extends Activity {
    private long id;
    private Models.Dynamic dyn;
    private TextView likeBtn;
    private LinearLayout comments;
    private int next = 0;
    private LinearLayout lotteryBox;
    private boolean end = false, loading = false;

    public static Intent intent(Activity c, long dynId) {
        Intent i = new Intent(c, DynamicDetailActivity.class);
        i.putExtra("dyn", dynId);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        id = getIntent().getLongExtra("dyn", 0);
        Ui.applyMetrics(this);
        setContentView(build());
        load();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        page.addView(Ui.topBar(this, "动态详情", v -> finish(), null));
        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = Ui.col(this);
        body.setId(android.R.id.content);
        body.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 10));
        scroll.addView(body);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        this.body = body;
        return root;
    }

    private LinearLayout body;

    private void load() {
        Ui.bg(() -> {
            Models.Dynamic d = null;
            String err = null;
            try {
                d = BiliApi.dynamicDetail(id);
            } catch (Throwable t) {
                err = Ui.msg(t, "加载失败");
            }
            final Models.Dynamic got = d;
            final String e = err;
            Ui.ui(() -> {
                if (e != null) {
                    body.addView(Cards.empty(this, e));
                    return;
                }
                dyn = got;
                render();
                loadComments();
                loadLottery();
            });
        });
    }

    private void render() {
        body.removeAllViews();
        LinearLayout head = Ui.row(this);
        head.setBackground(Ui.glass(this, 14));
        head.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        ImageView face = new Cards.RoundImageView(this, 18);
        ImageLoader.load(dyn.face, face, Ui.dp(this, 36));
        head.addView(face, Ui.lp(Ui.dp(this, 34), Ui.dp(this, 34)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 8), 0, 0, 0);
        col.addView(Ui.bold(this, dyn.name, 10.5f, Ui.TEXT));
        col.addView(Ui.text(this, Ui.date(dyn.ctime), 8, Ui.SUB));
        head.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        head.setOnClickListener(v -> startActivity(SpaceActivity.intent(this, dyn.mid, dyn.name)));
        body.addView(head, Cards.fullWidth(this, 4));

        TextView text = Ui.text(this, dyn.text, 10, Ui.TEXT);
        text.setLineSpacing(Ui.dp(this, 3), 1);
        text.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 4));
        body.addView(text);

        for (String pic : dyn.pics) {
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setAdjustViewBounds(true);
            ImageLoader.load(pic, iv, Ui.dp(this, 200));
            iv.setOnClickListener(v -> Media.showImage(this, pic));
            body.addView(iv, Cards.fullWidth(this, 4));
        }

        LinearLayout acts = Ui.row(this);
        acts.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 4));
        likeBtn = Ui.pill(this, "赞 " + dyn.likes, false);
        likeBtn.setOnClickListener(v -> toggleLike());
        acts.addView(likeBtn, Ui.lp(0, Ui.dp(this, 26), 1));
        TextView fwd = Ui.pill(this, "转发 " + dyn.forwards, false);
        fwd.setOnClickListener(v -> doRepost());
        LinearLayout.LayoutParams lp = Ui.lp(0, Ui.dp(this, 26), 1);
        lp.leftMargin = Ui.dp(this, 5);
        acts.addView(fwd, lp);
        body.addView(acts);

        lotteryBox = Ui.col(this);
        body.addView(lotteryBox);

        body.addView(Cards.section(this, "评论 " + dyn.comments));
        comments = Ui.col(this);
        body.addView(comments);
    }

    /** 若该动态带互动抽奖，显示奖品、参与人数与参与按钮。 */
    private void loadLottery() {
        Ui.bg(() -> {
            org.json.JSONObject info = null;
            try {
                info = BiliApi.lotteryInfo(id);
            } catch (Throwable ignored) {
            }
            final org.json.JSONObject got = info;
            Ui.ui(() -> {
                if (got == null || lotteryBox == null) return;
                lotteryBox.removeAllViews();
                lotteryBox.addView(lotteryCard(got), Cards.fullWidth(this, 6));
            });
        });
    }

    private View lotteryCard(final org.json.JSONObject info) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));

        LinearLayout titleRow = Ui.row(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.addView(Ui.bold(this, "互动抽奖", 10.5f, Ui.ACCENT),
                Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        titleRow.addView(Ui.text(this, "已开奖".equals("") ? "" : (info.optInt("status", 0) == 2 ? "已开奖" : "进行中"), 8, Ui.SUB));
        card.addView(titleRow);

        String prize = info.optString("first_prize_cmt", "");
        if (!prize.isEmpty()) {
            TextView p = Ui.text(this, "奖品：" + prize, 9, Ui.TEXT);
            p.setPadding(0, Ui.dp(this, 3), 0, 0);
            card.addView(p);
        }
        String line = "参与 " + info.optLong("participants", 0) + " 人 · 开奖 "
                + Ui.date(info.optLong("lottery_time", 0));
        TextView sub = Ui.text(this, line, 8, Ui.SUB);
        sub.setPadding(0, Ui.dp(this, 2), 0, 0);
        card.addView(sub);

        boolean joined = info.optBoolean("participated", false);
        boolean ended = info.optInt("status", 0) == 2;
        TextView btn = Ui.pill(this, ended ? "已开奖" : (joined ? "已参与" : "参与抽奖（转发）"), !ended && !joined);
        if (!ended && !joined) btn.setOnClickListener(v -> doJoin());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 26));
        blp.topMargin = Ui.dp(this, 6);
        card.addView(btn, blp);

        org.json.JSONObject result = info.optJSONObject("lottery_result");
        org.json.JSONArray win = result == null ? null : result.optJSONArray("first_prize_result");
        if (win != null && win.length() > 0) {
            StringBuilder sb = new StringBuilder("中奖：");
            for (int i = 0; i < win.length() && i < 3; i++) {
                org.json.JSONObject o = win.optJSONObject(i);
                if (o == null) continue;
                if (sb.length() > 3) sb.append("、");
                sb.append(o.optString("name", ""));
            }
            TextView w = Ui.text(this, sb.toString(), 8, Ui.SUB);
            w.setPadding(0, Ui.dp(this, 4), 0, 0);
            card.addView(w);
        }
        return card;
    }

    private void doJoin() {
        Ui.bg(() -> {
            String err = null;
            try {
                if (!Net.logged()) throw new IOException("请先登录");
                BiliApi.joinLottery(id);
            } catch (Throwable t) {
                err = Ui.msg(t, "参与失败");
            }
            final String e = err;
            Ui.ui(() -> {
                Ui.toast(this, e == null ? "已转发，开奖后来看" : ("参与失败：" + e));
                if (e == null) loadLottery();
            });
        });
    }

    private void doRepost() {
        android.widget.EditText et = (android.widget.EditText) Sheet.field(this, "转发语（可留空）");
        LinearLayout wrap = Ui.col(this);
        wrap.addView(et, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));
        Sheet.confirmView(this, "转发这条动态", wrap, "转发", () -> {
            String txt = et.getText().toString().trim();
            Ui.bg(() -> {
                String err = null;
                try {
                    if (!Net.logged()) throw new IOException("请先登录");
                    BiliApi.repostDynamic(id, txt);
                } catch (Throwable t) {
                    err = Ui.msg(t, "转发失败");
                }
                final String e = err;
                Ui.ui(() -> {
                    if (e != null) {
                        Ui.toast(this, "转发失败：" + e);
                        return;
                    }
                    Ui.toast(this, "已转发");
                    render();
                });
            });
        });
    }

    private void toggleLike() {
        final boolean on = true;
        Ui.bg(() -> {
            String err = null;
            try {
                BiliApi.likeDynamic(id, on);
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final String e = err;
            Ui.ui(() -> {
                if (e != null) {
                    Ui.toast(this, "点赞失败：" + e);
                    return;
                }
                dyn.likes++;
                likeBtn.setText("赞 " + dyn.likes);
            });
        });
    }

    private void loadComments() {
        if (loading || end) return;
        loading = true;
        Ui.bg(() -> {
            Models.CommentPage p = null;
            String err = null;
            try {
                p = BiliApi.dynamicComments(id, next);
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final Models.CommentPage page = p;
            final String e = err;
            Ui.ui(() -> {
                loading = false;
                if (e != null) {
                    comments.addView(Cards.empty(this, "评论加载失败：" + e));
                    end = true;
                    return;
                }
                next = page.next;
                end = page.end;
                for (Models.Comment c : page.list) {
                    View v = Cards.comment(this, c);
                    Ui.longPress(v, x -> {
                        startActivity(ReplyInfoActivity.intent(this, c.oid, 11, c.rpid,
                                c.name, c.message));
                        return true;
                    });
                    comments.addView(v, Cards.fullWidth(this, 4));
                }
                if (comments.getChildCount() == 0) comments.addView(Cards.empty(this, "还没有评论"));
                if (!end) {
                    TextView more = Ui.pill(this, "加载更多评论", false);
                    more.setOnClickListener(x -> loadComments());
                    comments.addView(more, Cards.fullWidth(this, 4));
                }
            });
        });
    }
}
