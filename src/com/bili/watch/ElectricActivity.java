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

/** UP 主充电月榜：本月总额、人数与支持者排名。 */
public class ElectricActivity extends Activity {
    private long mid;
    private String name;
    private LinearLayout head, list;
    private ScrollView scroll;

    public static Intent intent(Context c, long mid, String name) {
        Intent i = new Intent(c, ElectricActivity.class);
        i.putExtra("mid", mid);
        i.putExtra("name", name == null ? "" : name);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        mid = getIntent().getLongExtra("mid", 0);
        String n = getIntent().getStringExtra("name");
        name = n == null ? "" : n;
        Ui.applyMetrics(this);
        setContentView(build());
        load();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        body.addView(Ui.topBar(this, "充电榜", v -> finish(), null));
        head = Ui.col(this);
        body.addView(head);
        scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 16));
        scroll.addView(list);
        body.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(body, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void load() {
        list.removeAllViews();
        list.addView(Cards.empty(this, "正在读取充电榜…"));
        Ui.bg(() -> {
            List<Models.Item> got = null;
            String[] stat = null;
            String err = null;
            try {
                stat = BiliApi.electricStat(mid);
            } catch (Throwable ignored) {
            }
            try {
                got = BiliApi.electricRank(mid);
            } catch (Throwable t) {
                err = Ui.msg(t, "读取失败");
            }
            final List<Models.Item> data = got;
            final String[] st = stat;
            final String e = err;
            Ui.ui(() -> {
                head.removeAllViews();
                if (st != null) {
                    LinearLayout row = Ui.row(this);
                    row.setBackground(Ui.glass(this, 14));
                    row.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
                    row.addView(cell("本月总额", st[0] + " 电池"), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                    row.addView(cell("充电人数", st[1] + " 人"), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                    head.addView(row, Cards.fullWidth(this, 4));
                }
                list.removeAllViews();
                if (data == null || data.isEmpty()) {
                    list.addView(Cards.empty(this, e == null ? "TA 本月还没有人充电" : e));
                    return;
                }
                for (Models.Item it : data) list.addView(card(it), Cards.fullWidth(this, 4));
                list.addView(Cards.section(this, "共 " + data.size() + " 位支持者"));
            });
        });
    }

    private View cell(String label, String value) {
        LinearLayout col = Ui.col(this);
        col.setGravity(Gravity.CENTER);
        col.addView(Ui.bold(this, value, 11, Ui.ACCENT));
        TextView l = Ui.text(this, label, 8, Ui.SUB);
        l.setGravity(Gravity.CENTER);
        col.addView(l);
        return col;
    }

    private View card(Models.Item it) {
        LinearLayout row = Ui.row(this);
        row.setBackground(Ui.glass(this, 14));
        row.setPadding(Ui.dp(this, 7), Ui.dp(this, 6), Ui.dp(this, 7), Ui.dp(this, 6));
        TextView rank = Ui.bold(this, String.valueOf(it.count), 12,
                it.count <= 3 ? Ui.ACCENT : Ui.SUB);
        rank.setGravity(Gravity.CENTER);
        row.addView(rank, Ui.lp(Ui.dp(this, 24), Ui.dp(this, 32)));
        ImageView face = new Cards.RoundImageView(this, 10);
        face.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(it.cover, face, Ui.dp(this, 30));
        row.addView(face, Ui.lp(Ui.dp(this, 30), Ui.dp(this, 30)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 7), 0, 0, 0);
        col.addView(Ui.bold(this, Ui.ellipsis(it.title, 18), 10, Ui.TEXT));
        col.addView(Ui.text(this, Ui.ellipsis(it.sub, 34), 8, Ui.SUB));
        row.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        row.setOnClickListener(v -> {
            if (it.id > 0) startActivity(SpaceActivity.intent(this, it.id, it.title));
        });
        return row;
    }
}
