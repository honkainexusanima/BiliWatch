package com.bili.watch;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 消息中心：回复我的 / @我 / 收到的赞 / 系统通知 / 私信。 */
public class MessagesActivity extends Activity {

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
        page.addView(Ui.topBar(this, "消息", v -> finish(), null));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 10));
        scroll.addView(list, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        list.addView(Cards.section(this, "消息"));
        list.addView(entry(list, "回复我的", "评论里有人回复你", "reply"));
        list.addView(entry(list, "＠我", "动态或评论里 @ 了你", "at"));
        list.addView(entry(list, "收到的赞", "视频 / 评论被点赞", "like"));
        list.addView(entry(list, "系统通知", "官方公告与账号消息", "sys"));
        list.addView(Cards.section(this, "私信"));
        list.addView(entry(list, "私信列表", "会话与最近消息", "sessions"));
        return root;
    }

    private View entry(LinearLayout parent, String title, String sub, String kind) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.glass(this, 12));
        card.setPadding(Ui.dp(this, 9), Ui.dp(this, 7), Ui.dp(this, 9), Ui.dp(this, 7));
        card.addView(Ui.bold(this, title, 10.5f, Ui.TEXT));
        TextView s = Ui.text(this, sub, 8.5f, Ui.SUB);
        s.setPadding(0, Ui.dp(this, 2), 0, 0);
        card.addView(s);
        card.setOnClickListener(v -> {
            if (!Net.logged()) {
                Ui.toast(this, "请先登录");
                return;
            }
            if ("sessions".equals(kind)) {
                startActivity(FeedActivity.intent(this, "sessions", "私信", 0, ""));
            } else {
                startActivity(FeedActivity.intent(this, "msg", title, 0, kind));
            }
        });
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, Ui.dp(this, 5), 0, 0);
        card.setLayoutParams(lp);
        return card;
    }
}
