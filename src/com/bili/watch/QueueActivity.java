package com.bili.watch;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** 播放队列：当前信息流里待播的条目，可点选跳播、删除或清空。 */
public class QueueActivity extends Activity {
    private LinearLayout list;
    private TextView countTv;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        render();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        page.addView(Ui.topBar(this, "播放队列", v -> finish(), null));

        LinearLayout hero = Ui.row(this);
        hero.setBackground(Ui.glass(this, 14));
        hero.setPadding(Ui.dp(this, 9), Ui.dp(this, 6), Ui.dp(this, 9), Ui.dp(this, 6));
        countTv = Ui.bold(this, "", 10, Ui.TEXT);
        hero.addView(countTv, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView clear = Ui.chip(this, "清空");
        clear.setOnClickListener(v -> {
            PlayQueue.items.clear();
            PlayQueue.index = -1;
            render();
            Ui.toast(this, "队列已清空");
        });
        hero.addView(clear);
        page.addView(hero, Cards.fullWidth(this, 5));

        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 22));
        scroll.addView(list, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void render() {
        list.removeAllViews();
        List<Models.Video> q = PlayQueue.items;
        countTv.setText(q.isEmpty() ? "队列为空" : "共 " + q.size() + " 条 · 当前第 " + (PlayQueue.index + 1) + " 条");
        if (q.isEmpty()) {
            list.addView(Cards.empty(this, "进视频时自动建队列"));
            return;
        }
        for (int i = 0; i < q.size(); i++) {
            final int idx = i;
            Models.Video v = q.get(i);
            LinearLayout row = Ui.row(this);
            row.setBackground(Ui.glass(this, 12));
            row.setPadding(Ui.dp(this, 7), Ui.dp(this, 5), Ui.dp(this, 7), Ui.dp(this, 5));
            TextView no = Ui.bold(this, String.valueOf(i + 1), 9,
                    i == PlayQueue.index ? Ui.ACCENT : Ui.SUB);
            row.addView(no, Ui.lp(Ui.dp(this, 16), LinearLayout.LayoutParams.WRAP_CONTENT, 0));
            LinearLayout col = Ui.col(this);
            TextView t = Ui.bold(this, Ui.ellipsis(v.title, 46), 9.5f, Ui.TEXT);
            t.setMaxLines(2);
            col.addView(t);
            TextView sub = Ui.text(this, (v.owner.isEmpty() ? "" : v.owner + "  ")
                    + (v.duration > 0 ? Ui.dur(v.duration) : ""), 8, Ui.SUB);
            sub.setSingleLine(true);
            col.addView(sub);
            row.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            FrameLayout del = Ui.iconChip(this, "删"); del.setMinimumWidth(Ui.dp(this, 30)); del.setMinimumHeight(Ui.dp(this, 22));
            del.setOnClickListener(x -> {
                if (PlayQueue.index > idx) PlayQueue.index--;
                else if (PlayQueue.index == idx) PlayQueue.index = -1;
                PlayQueue.items.remove(idx);
                render();
            });
            row.addView(del);
            row.setOnClickListener(x -> jump(idx));
            list.addView(row, Cards.fullWidth(this, 3));
        }
        TextView foot = Ui.text(this, "点条目直接播", 8, Ui.SUB);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, Ui.dp(this, 6), 0, 0);
        list.addView(foot);
    }

    private void jump(int idx) {
        Models.Video v = PlayQueue.at(idx);
        if (v == null || v.bvid.isEmpty()) {
            Ui.toast(this, "没有地址，播不了");
            return;
        }
        Intent i = new Intent(this, VideoDetailActivity.class);
        i.putExtra("bvid", v.bvid);
        i.putExtra("aid", v.aid);
        i.putExtra("cid", v.cid);
        i.putExtra("title", v.title);
        startActivity(i);
        finish();
    }
}
