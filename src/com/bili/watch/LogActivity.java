package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** 硬币 / 经验 / 登录记录，三类共用一套列表。 */
public class LogActivity extends Activity {
    public static final String EXTRA_KIND = "kind";
    private String kind = "coin";
    private LinearLayout list;

    public static Intent intent(Context c, String kind) {
        Intent i = new Intent(c, LogActivity.class);
        i.putExtra(EXTRA_KIND, kind);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String k = getIntent().getStringExtra(EXTRA_KIND);
        if (k != null && !k.isEmpty()) kind = k;
        Ui.applyMetrics(this);
        setContentView(build());
        load();
    }

    private String title() {
        if ("exp".equals(kind)) return "经验记录";
        if ("login".equals(kind)) return "登录记录";
        return "硬币记录";
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        TextView refresh = Ui.pill(this, "刷新", false);
        refresh.setOnClickListener(v -> load());
        page.addView(Ui.topBar(this, title(), v -> finish(), refresh));
        android.widget.ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 20));
        scroll.addView(list);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void load() {
        list.removeAllViews();
        list.addView(Ui.text(this, "正在读取…", 8.5f, Ui.SUB));
        Ui.bg(() -> {
            List<Models.Item> got = null;
            String err = null;
            try {
                if ("exp".equals(kind)) got = BiliApi.expLog();
                else if ("login".equals(kind)) got = BiliApi.loginRecords(navMid());
                else got = BiliApi.coinLog();
            } catch (Throwable t) {
                err = Ui.msg(t, "读取失败");
            }
            final List<Models.Item> data = got;
            final String e = err;
            Ui.ui(() -> {
                list.removeAllViews();
                if (data == null) {
                    TextView retry = Cards.empty(this, title() + "加载失败：" + e + "\n\n点这里重试");
                    retry.setOnClickListener(v -> load());
                    list.addView(retry);
                    return;
                }
                if (data.isEmpty()) {
                    list.addView(Cards.empty(this, "暂无" + title() + "，可能还没登录或没有变动"));
                    return;
                }
                if (!"login".equals(kind)) summary(data);
                for (Models.Item it : data) {
                    LinearLayout card = Ui.row(this);
                    card.setGravity(Gravity.CENTER_VERTICAL);
                    card.setBackground(Ui.glass(this, 12));
                    card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
                    LinearLayout col = Ui.col(this);
                    col.addView(Ui.bold(this, Ui.ellipsis(it.title == null ? "" : it.title, 22),
                            9.5f, Ui.TEXT));
                    TextView sub = Ui.text(this, it.sub == null ? "" : it.sub, 8, Ui.SUB);
                    sub.setPadding(0, Ui.dp(this, 2), 0, 0);
                    col.addView(sub);
                    card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                    if (!"login".equals(kind)) {
                        TextView delta = Ui.bold(this, (it.count > 0 ? "+" : "") + it.count, 11,
                                it.count >= 0 ? Ui.ACCENT : 0xFFFF6B6B);
                        card.addView(delta);
                    } else if (!it.key.isEmpty()) {
                        card.addView(Ui.text(this, it.key, 7.5f, Ui.SUB));
                    }
                    card.setOnLongClickListener(v -> {
                        Ui.copyToClipboard(this, (it.title == null ? "" : it.title)
                                + (it.sub == null || it.sub.isEmpty() ? "" : "\n" + it.sub));
                        Ui.toast(this, "已复制这条记录");
                        return true;
                    });
                    list.addView(card, Cards.fullWidth(this, 3));
                }
                list.addView(Ui.text(this, "共 " + data.size() + " 条 · 长按复制", 8, Ui.SUB),
                        Cards.fullWidth(this, 8));
            });
        });
    }

    private void summary(List<Models.Item> data) {
        int in = 0, out = 0;
        for (Models.Item it : data) {
            if (it.count > 0) in += it.count;
            else out += -it.count;
        }
        LinearLayout box = Ui.col(this);
        box.setBackground(Ui.glass(this, 12));
        box.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        box.addView(Ui.bold(this, ("exp".equals(kind) ? "经验" : "硬币") + " 收支概览", 9, Ui.TEXT));
        box.addView(Ui.text(this, "增加 " + in + " · 减少 " + out + " · 净 "
                + (in - out >= 0 ? "+" : "") + (in - out), 8, Ui.SUB));
        list.addView(box, Cards.fullWidth(this, 4));
    }

    private long navMid() {
        try {
            return Long.parseLong(Prefs.get("active_mid", "0"));
        } catch (Throwable t) {
            return 0;
        }
    }
}
