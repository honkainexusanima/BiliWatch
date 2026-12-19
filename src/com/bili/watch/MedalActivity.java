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

/** 粉丝勋章墙：等级、亲密度、今日上限、亮牌状态。 */
public class MedalActivity extends Activity {
    private LinearLayout list;
    private ScrollView scroll;
    private TextView more;
    private int page = 1;
    private boolean loading, end;

    public static Intent intent(Context c) {
        return new Intent(c, MedalActivity.class);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        if (!Net.logged()) list.addView(Cards.empty(this, "登录后才能看粉丝勋章"));
        else load();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        body.addView(Ui.topBar(this, "粉丝勋章", v -> finish(), null));
        scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 20));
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
                got = BiliApi.medals(p);
            } catch (Throwable t) {
                err = Ui.msg(t, "勋章读取失败");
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
                    if (list.getChildCount() == 0) list.addView(Cards.empty(this, "还没有点亮任何粉丝勋章"));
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
        row.setPadding(Ui.dp(this, 7), Ui.dp(this, 6), Ui.dp(this, 7), Ui.dp(this, 6));
        ImageView face = new Cards.RoundImageView(this, 10);
        face.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(it.cover, face, Ui.dp(this, 34));
        row.addView(face, Ui.lp(Ui.dp(this, 34), Ui.dp(this, 34)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 7), 0, 0, 0);
        TextView name = Ui.bold(this, Ui.ellipsis(it.title, 18), 10, Ui.TEXT);
        col.addView(name);
        TextView sub = Ui.text(this, Ui.ellipsis(it.sub, 38), 8, Ui.SUB);
        sub.setPadding(0, Ui.dp(this, 2), 0, 0);
        col.addView(sub);
        row.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView lv = Ui.bold(this, "Lv" + it.count, 10, it.live ? Ui.ACCENT : Ui.SUB);
        lv.setGravity(Gravity.CENTER);
        row.addView(lv, Ui.lp(Ui.dp(this, 30), Ui.dp(this, 28)));
        row.setOnClickListener(v -> {
            if (it.id > 0) startActivity(SpaceActivity.intent(this, it.id, it.title));
        });
        Ui.longPress(row, v -> {
            Sheet.list(this, Ui.ellipsis(it.title, 14),
                    new String[]{"复制勋章名", "复制 UP UID", "打开 UP 空间"}, -1, w -> {
                        if (w == 0) Ui.copyToClipboard(this, it.title);
                        else if (w == 1) Ui.copyToClipboard(this, String.valueOf(it.id));
                        else startActivity(SpaceActivity.intent(this, it.id, it.title));
                    });
            return true;
        });
        return row;
    }
}
