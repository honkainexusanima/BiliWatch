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

import java.util.List;

/** 动态详情：正文、图片、点赞、评论。 */
public class DynamicDetailActivity extends Activity {
    private long id;
    private Models.Dynamic dyn;
    private TextView likeBtn;
    private LinearLayout comments;
    private int next = 0;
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
        ScrollView scroll = new ScrollView(this);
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
                err = t.getMessage() == null ? "加载失败" : t.getMessage();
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
        head.setOnClickListener(v -> startActivity(FeedActivity.intent(this, "up", dyn.name, dyn.mid, "")));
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
        LinearLayout.LayoutParams lp = Ui.lp(0, Ui.dp(this, 26), 1);
        lp.leftMargin = Ui.dp(this, 5);
        acts.addView(fwd, lp);
        body.addView(acts);

        body.addView(Cards.section(this, "评论 " + dyn.comments));
        comments = Ui.col(this);
        body.addView(comments);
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
                    v.setOnLongClickListener(x -> {
                        startActivity(ReplyInfoActivity.intent(this, c.oid, c.rpid, c.name));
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
