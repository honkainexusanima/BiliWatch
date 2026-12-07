package com.bili.watch;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.List;

/** 楼中楼：某条评论下的回复列表。 */
public class ReplyInfoActivity extends Activity {
    private long oid, root;
    private String title;
    private LinearLayout list;
    private int next = 0;
    private boolean end = false, loading = false;

    public static Intent intent(Activity c, long oid, long root, String title) {
        Intent i = new Intent(c, ReplyInfoActivity.class);
        i.putExtra("oid", oid);
        i.putExtra("root", root);
        i.putExtra("title", title);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        oid = getIntent().getLongExtra("oid", 0);
        root = getIntent().getLongExtra("root", 0);
        title = getIntent().getStringExtra("title");
        Ui.applyMetrics(this);
        setContentView(build());
        load();
    }

    private View build() {
        FrameLayout frame = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        page.addView(Ui.topBar(this, "回复 · " + (title == null ? "" : title), v -> finish(), null));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 10));
        scroll.addView(list);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        frame.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return frame;
    }

    private void load() {
        if (loading || end) return;
        loading = true;
        final int pn = next;
        Ui.bg(() -> {
            List<Models.Comment> got = null;
            String err = null;
            try {
                got = BiliApi.replyReplies(oid, root, pn);
            } catch (Throwable t) {
                err = t.getMessage() == null ? "加载失败" : t.getMessage();
            }
            final List<Models.Comment> cs = got;
            final String e = err;
            Ui.ui(() -> {
                loading = false;
                if (e != null) {
                    list.addView(Cards.empty(this, e));
                    end = true;
                    return;
                }
                for (Models.Comment c : cs) list.addView(Cards.comment(this, c), Cards.fullWidth(this, 4));
                next = pn + 1;
                if (cs.isEmpty()) {
                    end = true;
                    if (list.getChildCount() == 0) list.addView(Cards.empty(this, "没有更多回复"));
                } else {
                    android.widget.TextView more = Ui.pill(this, "加载更多", false);
                    more.setOnClickListener(v -> {
                        list.removeView(more);
                        load();
                    });
                    list.addView(more, Cards.fullWidth(this, 4));
                }
            });
        });
    }
}
