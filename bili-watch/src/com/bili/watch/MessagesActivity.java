package com.bili.watch;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 消息中心：回复我的 / @我 / 收到的赞 / 系统通知 / 私信，右侧显示各类未读数。 */
public class MessagesActivity extends Activity {
    private final java.util.Map<String, TextView> badges = new java.util.HashMap<>();
    private TextView tipTotal;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        String yt = getIntent().getStringExtra("youtube_url");
        if (yt != null && !yt.isEmpty()) {
            setContentView(youtube(yt));
            return;
        }
        setContentView(build());
    }

    /** 复用消息页外壳显示 YouTube 通知；避免再为消息单独造一套页面。 */
    private View youtube(String url) {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 2), Ui.statusH(this), Ui.dp(this, 2), 0);
        page.addView(Ui.topBar(this, "YouTube 消息", v -> finish(), null));
        WebView web = new WebView(this);
        web.setBackgroundColor(0xFF10141B);
        String ck = getIntent().getStringExtra("youtube_cookie");
        if (ck != null && !ck.isEmpty()) {
            CookieManager cm = CookieManager.getInstance();
            cm.setAcceptCookie(true);
            cm.setCookie("https://www.youtube.com", ck);
            cm.flush();
        }
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setUserAgentString("Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 "
                + "(KHTML, like Gecko) Chrome/120 Mobile Safari/537.36");
        web.setWebViewClient(new WebViewClient());
        page.addView(web, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        web.loadUrl(url);
        return root;
    }

    private View build() {
        Ui.Page g = Ui.page(this, "消息", null, 4, 22);
        LinearLayout list = g.list;
        tipTotal = Ui.text(this, "正在取未读数…", 8, Ui.SUB);
        tipTotal.setPadding(Ui.dp(this, 3), Ui.dp(this, 2), 0, Ui.dp(this, 2));
        tipTotal.setOnClickListener(v -> loadUnread());
        Ui.longPress(tipTotal, v -> {
            Sheet.list(this, "未读数", new String[]{"重新拉一次", "清掉菜单上的红点缓存"}, 0, w -> {
                if (w == 0) {
                    tipTotal.setText("正在取未读数…");
                    loadUnread();
                } else {
                    Prefs.setInt("unread_all", 0);
                    Ui.toast(this, "已清掉红点缓存，下次进来会重新拉");
                }
            });
            return true;
        });
        list.addView(tipTotal);
        list.addView(Cards.section(this, "消息"));
        if (on("notify_reply")) list.addView(entry(list, "回复我的", "评论里有人回复你", "reply"));
        if (on("notify_at")) list.addView(entry(list, "＠我", "动态或评论里 @ 了你", "at"));
        if (on("notify_like")) list.addView(entry(list, "收到的赞", "视频 / 评论被点赞", "like"));
        if (on("notify_sys")) list.addView(entry(list, "系统通知", "官方公告与账号消息", "sys"));
        if (on("notify_session")) {
            list.addView(Cards.section(this, "私信"));
            list.addView(entry(list, "私信列表", "会话与最近消息", "sessions"));
        }
        if (!on("notify_reply") && !on("notify_at") && !on("notify_like")
                && !on("notify_sys") && !on("notify_session")) {
            TextView tip = Ui.text(this, "提醒都在设置里关了", 8.5f, Ui.SUB);
            tip.setGravity(android.view.Gravity.CENTER);
            tip.setPadding(0, Ui.dp(this, 20), 0, 0);
            list.addView(tip);
        }
        loadUnread();
        return g.root;
    }

    /** 拉一次各类未读数（评论 / @ / 点赞 / 系统 / 私信）。 */
    private void loadUnread() {
        if (!Net.logged()) {
            tipTotal.setText(Lang.t("登录后才有未读数"));
            return;
        }
        Ui.bg(() -> {
            final int[] n = BiliApi.msgUnread();
            Ui.ui(() -> {
                if (isFinishing()) return;
                int total = n[0] + n[1] + n[2] + n[3] + n[4];
                Prefs.setInt("unread_all", total);
                tipTotal.setText(total == 0 ? "没有未读消息" : "共 " + total + " 条未读");
                tipTotal.setTextColor(total == 0 ? Ui.SUB : Ui.TEXT);
                setBadge("reply", n[0]);
                setBadge("at", n[1]);
                setBadge("like", n[2]);
                setBadge("sys", n[3]);
                setBadge("sessions", n[4]);
            });
        });
    }

    private void setBadge(String kind, int n) {
        TextView t = badges.get(kind);
        if (t == null) return;
        if (n <= 0) {
            t.setVisibility(View.GONE);
            return;
        }
        t.setVisibility(View.VISIBLE);
        t.setText(n > 99 ? "99+" : String.valueOf(n));
    }

    private boolean on(String key) {
        return Prefs.getBool(key, true);
    }

    private View entry(LinearLayout parent, String title, String sub, String kind) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 12));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        LinearLayout col = Ui.col(this);
        col.addView(Ui.bold(this, title, 10.5f, Ui.TEXT));
        TextView s = Ui.text(this, sub, 8.5f, Ui.SUB);
        s.setPadding(0, Ui.dp(this, 2), 0, 0);
        col.addView(s);
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView badge = Ui.text(this, "", 8, 0xFFFFFFFF);
        badge.setGravity(android.view.Gravity.CENTER);
        badge.setPadding(Ui.dp(this, 5), Ui.dp(this, 1), Ui.dp(this, 5), Ui.dp(this, 1));
        badge.setBackground(Ui.stroke(0x33FF6699, 0x66FF6699, 8, this));
        badge.setVisibility(View.GONE);
        card.addView(badge, Ui.lp(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        badges.put(kind, badge);
        Ui.longPress(card, v -> {
            Sheet.list(this, Ui.ellipsis(title, 12), new String[]{"打开", "复制名称", "复制说明"}, 0, w -> {
                if (w == 0) {
                    card.performClick();
                } else if (w == 1) {
                    Ui.copyToClipboard(this, title);
                } else {
                    Ui.copyToClipboard(this, sub);
                }
            });
            return true;
        });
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
