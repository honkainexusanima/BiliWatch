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

/**
 * 菜单：全部入口统一排进一张卡片的 3 列网格，顺序可在 设置 → 菜单排序 里拖动调整，
 * 长按任意磁贴也能直接进排序页。
 */
public class MenuActivity extends Activity {
    private static final int COLUMNS = 3;

    private View messageDot;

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
        page.addView(Ui.topBar(this, "菜单", v -> finish(), null));

        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 22));
        scroll.addView(list, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        list.addView(accountRow(), Cards.fullWidth(this, 2));

        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 5), Ui.dp(this, 4), Ui.dp(this, 5), Ui.dp(this, 6));

        List<String> keys = Menu.visible();
        LinearLayout row = null;
        for (int i = 0; i < keys.size(); i++) {
            if (i % COLUMNS == 0) {
                row = Ui.row(this);
                row.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
                card.addView(row, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT));
            }
            row.addView(cell(keys.get(i)), cellLp(i % COLUMNS > 0));
        }
        int rest = keys.size() % COLUMNS;
        if (rest > 0 && row != null) {
            for (int i = rest; i < COLUMNS; i++) row.addView(new View(this), cellLp(true));
        }
        list.addView(card, Cards.fullWidth(this, 5));

        if (Menu.hiddenCount() > 0) {
            list.addView(Ui.actionRow(this, "list", "已折叠 " + Menu.hiddenCount() + " 项",
                    "点进去可直接打开这些功能",
                    v -> startActivity(HiddenMenuActivity.intent(this))),
                    Cards.fullWidth(this, 4));
        }

        TextView foot = Ui.text(this, "BiliWatch · 非官方客户端", 8, Ui.SUB);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, Ui.dp(this, 8), 0, 0);
        list.addView(foot);
        return root;
    }

    /** 三列等宽：不设左右 padding，靠 leftMargin 4dp 做列间距。 */
    private LinearLayout.LayoutParams cellLp(boolean gap) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        if (gap) lp.leftMargin = Ui.dp(this, 4);
        return lp;
    }

    private View cell(String key) {
        View body;
        if ("message".equals(key)) {
            body = messageTile();
        } else {
            body = Ui.tile(this, Menu.glyph(key), Menu.label(key),
                    v -> Menu.open(this, key));
        }
        body.setOnLongClickListener(v -> {
            startActivity(new Intent(this, MenuOrderActivity.class));
            return true;
        });
        return body;
    }

    /** 消息磁贴：右上角红点表示有未读，顺序变了也跟着走。 */
    private View messageTile() {
        View body = Ui.tile(this, Menu.glyph("message"), Menu.label("message"),
                v -> Menu.open(this, "message"));
        FrameLayout wrap = new FrameLayout(this);
        // 外框占满整格，磁贴必须居中放；否则用 wrap_content 的磁贴会贴左边，看起来比同列其他项左偏
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        blp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        wrap.addView(body, blp);
        messageDot = new View(this);
        messageDot.setBackground(Ui.round(0xFFFF4A5B, 4, this));
        FrameLayout.LayoutParams dp = new FrameLayout.LayoutParams(Ui.dp(this, 7), Ui.dp(this, 7));
        // 红点跟着居中的磁贴走：从格中线往右挪半个图标宽，落在磁贴右上角
        dp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        dp.topMargin = Ui.dp(this, 3);
        messageDot.setTranslationX(Ui.dp(this, 16));
        wrap.addView(messageDot, dp);
        refreshUnread();
        return wrap;
    }

    private void refreshUnread() {
        int n = Prefs.getInt("unread_all", 0);
        if (messageDot != null) messageDot.setVisibility(n > 0 ? View.VISIBLE : View.GONE);
        if (!Net.logged()) return;
        Ui.bg(() -> {
            try {
                int[] u = BiliApi.msgUnread();
                final int total = u[0] + u[1] + u[2] + u[3] + u[4];
                Prefs.setInt("unread_all", total);
                Ui.ui(() -> {
                    if (messageDot != null) messageDot.setVisibility(total > 0 ? View.VISIBLE : View.GONE);
                });
            } catch (Throwable ignored) {
            }
        });
    }

    /** 顶部账号行：未登录去登录，已登录进个人主页。 */
    private View accountRow() {
        String name = Prefs.get("active_name", "");
        return Ui.actionRow(this, "我", name.isEmpty() ? "未登录" : name,
                name.isEmpty() ? "扫码或粘贴登录信息" : "UID " + mid() + " · 进个人主页",
                v -> {
                    if (name.isEmpty()) startActivity(new Intent(this, LoginActivity.class));
                    else openTab(3);
                });
    }

    private void openTab(int tab) {
        Intent i = new Intent(this, MainActivity.class);
        i.putExtra("tab", tab);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(i);
        finish();
    }

    private long mid() {
        try {
            return Long.parseLong(Prefs.get("active_mid", "0"));
        } catch (Throwable t) {
            return 0;
        }
    }
}
