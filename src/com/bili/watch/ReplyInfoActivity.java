package com.bili.watch;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** 楼中楼：某条评论下的完整回复列表，可继续回复任意一层。 */
public class ReplyInfoActivity extends Activity {
    private long oid, root;
    private int type = 1;
    private String title, text;
    private LinearLayout list;
    private TextView count;
    private int next = 1, gen = 0;
    private boolean end = false, loading = false;

    public static Intent intent(Activity c, long oid, int type, long root, String title, String text) {
        Intent i = new Intent(c, ReplyInfoActivity.class);
        i.putExtra("oid", oid);
        i.putExtra("type", type);
        i.putExtra("root", root);
        i.putExtra("title", title);
        i.putExtra("text", text);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        oid = getIntent().getLongExtra("oid", 0);
        root = getIntent().getLongExtra("root", 0);
        type = getIntent().getIntExtra("type", 1);
        title = getIntent().getStringExtra("title");
        text = getIntent().getStringExtra("text");
        Ui.applyMetrics(this);
        setContentView(build());
        load();
    }

    private View build() {
        Ui.Page g = Ui.page(this, "回复 · " + (title == null ? "" : title), null, 4, 10);
        list = g.list;

        LinearLayout head = Ui.col(this);
        head.setBackground(Ui.glass(this, 12));
        int pad = Ui.dp(this, 7);
        head.setPadding(pad, Ui.dp(this, 6), pad, Ui.dp(this, 6));
        LinearLayout top = Ui.row(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView who = Ui.text(this, (title == null ? "这条评论" : title) + " 的回复", 8.5f, Ui.ACCENT2);
        who.setSingleLine(true);
        top.addView(who, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        count = Ui.text(this, "", 7.5f, Ui.SUB);
        top.addView(count);
        head.addView(top);
        if (text != null && !text.isEmpty()) {
            TextView msg = Ui.text(this, "", 8.5f, Ui.TEXT);
            msg.setPadding(0, Ui.dp(this, 3), 0, 0);
            Emotes.apply(msg, text);
            head.addView(msg);
        }
        TextView write = Ui.chip(this, "回复这条评论");
        write.setOnClickListener(v -> Replies.compose(this, oid, type, root, root,
                title == null ? "TA" : title, this::reload));
        head.addView(write, Cards.fullWidth(this, 4));
        list.addView(head, Cards.fullWidth(this, 4));
        return g.root;
    }

    private void reload() {
        gen++;
        next = 1;
        end = false;
        loading = false;
        while (list.getChildCount() > 1) list.removeViewAt(1);
        load();
    }

    private void load() {
        if (loading || end) return;
        loading = true;
        final int pn = next;
        final int g = gen;
        Ui.bg(() -> {
            Models.CommentPage got = null;
            String err = null;
            try {
                got = BiliApi.commentReplies(oid, root, pn, type, 3);
            } catch (Throwable t) {
                err = Ui.msg(t, "加载失败");
            }
            final Models.CommentPage pg = got;
            final List<Models.Comment> cs = pg == null ? null : pg.list;
            final String e = err;
            Ui.ui(() -> {
                if (g != gen) return;
                loading = false;
                if (e != null) {
                    end = true;
                    if (pn == 1) {
                        list.addView(Cards.empty(this, e));
                        TextView retry = Ui.button(this, "重试");
                        retry.setOnClickListener(v -> {
                            list.removeView(retry);
                            end = false;
                            loading = false;
                            load();
                        });
                        list.addView(retry, Cards.fullWidth(this, 4));
                    } else {
                        Ui.toast(this, e);
                    }
                    return;
                }
                if (pn == 1) {
                    while (list.getChildCount() > 1) list.removeViewAt(1);
                    int total = pg.total > 0 ? pg.total : cs.size();
                    count.setText(total <= 0 ? "暂无回复" : "共 " + total + " 条");
                }
                int before = list.getChildCount();
                if (pn > 1 && before > 1 && list.getChildAt(before - 1) instanceof TextView) {
                    list.removeViewAt(before - 1);
                }
                for (Models.Comment c : cs) {
                    list.addView(Replies.row(this, oid, type, root, c, this::reload),
                            Cards.fullWidth(this, 3));
                }
                next = pn + 1;
                end = pg.end;
                if (pn == 1 && cs.isEmpty()) {
                    list.addView(Cards.empty(this, "还没有人回复，来抢个沙发"));
                }
                if (!end) {
                    TextView more = Ui.button(this, "加载更多回复");
                    more.setOnClickListener(v -> {
                        list.removeView(more);
                        load();
                    });
                    list.addView(more, Cards.fullWidth(this, 5));
                }
            });
        });
    }
}
