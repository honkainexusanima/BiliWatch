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
import android.widget.TextView;

/** 探索 hub：热搜、追番日历、收支记录、大会员、话题、笔记。 */
public class ExploreActivity extends Activity {

    public static Intent intent(Context c) {
        return new Intent(c, ExploreActivity.class);
    }

    private static final String[][] ITEMS = {
            {"数据看板", "等级、硬币、粉丝、分享", "chart", "dash"},
            {"番剧影视榜", "番剧/国创/电影/纪录片/电视剧", "crown", "pgrank"},
            {"追番日历", "今明两天更新表", "calendar", "timeline"},
            {"硬币记录", "赚了多少、投了多少", "coin", "coin"},
            {"经验记录", "升级经验流水", "chart", "exp"},
            {"登录记录", "最近登录设备", "lock", "login"},
            {"大会员", "状态、到期、成长值", "star", "vip"},
            {"话题广场", "热门话题与讨论", "spark", "topic"},
            {"全部笔记", "看过的视频随手记", "pen", "notes"}
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        page.addView(Ui.topBar(this, "探索", v -> finish(), null));
        android.widget.ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = Ui.col(this);
        body.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 20));
        body.addView(Ui.text(this, "更多 B 站数据与入口，登录后数据更全", 8, Ui.SUB),
                Cards.fullWidth(this, 6));
        for (int i = 0; i < ITEMS.length; i += 2) {
            LinearLayout row = Ui.row(this);
            row.addView(card(ITEMS[i]), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            View gap = new View(this);
            row.addView(gap, Ui.lp(Ui.dp(this, 6), 1));
            if (i + 1 < ITEMS.length) {
                row.addView(card(ITEMS[i + 1]), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            } else {
                row.addView(new View(this), Ui.lp(0, 1, 1));
            }
            body.addView(row, Cards.fullWidth(this, 6));
        }
        scroll.addView(body);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private View card(final String[] it) {
        LinearLayout card = Ui.col(this);
        card.setGravity(Gravity.CENTER);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 6), Ui.dp(this, 9), Ui.dp(this, 6), Ui.dp(this, 9));
        FrameLayout circle = new FrameLayout(this);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        g.setColor(0x22FB7299);
        g.setStroke(Ui.dp(this, 1), 0x44FB7299);
        circle.setBackground(g);
        ImageView icon = new ImageView(this);
        icon.setImageDrawable(Icons.drawable(it[2], Ui.ACCENT, Ui.dp(this, 17)));
        circle.addView(icon, new FrameLayout.LayoutParams(Ui.dp(this, 17), Ui.dp(this, 17),
                Gravity.CENTER));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36));
        card.addView(circle, clp);
        TextView t = Ui.bold(this, it[0], 10, Ui.TEXT);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(this, 5), 0, 0);
        card.addView(t);
        TextView s = Ui.text(this, it[1], 7.5f, Ui.SUB);
        s.setGravity(Gravity.CENTER);
        card.addView(s);
        card.setOnClickListener(v -> open(it[3]));
        return card;
    }

    private void open(String key) {
        switch (key) {
            case "dash":
                startActivity(DashboardActivity.intent(this));
                break;
            case "pgrank":
                startActivity(PgRankActivity.intent(this));
                break;
            case "timeline":
                startActivity(TimelineActivity.intent(this));
                break;
            case "coin":
            case "exp":
            case "login":
                startActivity(LogActivity.intent(this, key));
                break;
            case "vip":
                startActivity(VipActivity.intent(this));
                break;
            case "topic":
                startActivity(TopicActivity.intent(this));
                break;
            case "notes":
                startActivity(NotesActivity.intent(this));
                break;
            default:
                break;
        }
    }
}
