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
 * 已折叠的功能：单独一页列出来，点一下就直接打开，不用先去排序页展开。
 * 长按行可立刻展开；底部还能全部展开或去拖动排序。
 */
public class HiddenMenuActivity extends Activity {

    public static Intent intent(Activity a) {
        return new Intent(a, HiddenMenuActivity.class);
    }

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
        page.addView(Ui.topBar(this, "已折叠的功能", v -> finish(), null));

        List<String> keys = Menu.hidden();
        TextView tip = Ui.text(this, keys.isEmpty()
                ? "还没有折叠任何功能"
                : "共 " + keys.size() + " 项 · 点一下直接打开，长按展开", 8, Ui.SUB);
        tip.setPadding(Ui.dp(this, 2), 0, 0, Ui.dp(this, 4));
        page.addView(tip);

        ScrollView sc = Ui.scrollView(this);
        sc.setVerticalScrollBarEnabled(false);
        LinearLayout list = Ui.col(this);
        list.setPadding(0, 0, 0, Ui.dp(this, 10));

        if (keys.isEmpty()) {
            TextView empty = Ui.text(this,
                    "在「菜单排序 → 折叠功能」里点磁贴即可把不常用的收进来，之后从这里随时能打开。",
                    9, Ui.SUB);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(Ui.dp(this, 10), Ui.dp(this, 20), Ui.dp(this, 10), Ui.dp(this, 10));
            list.addView(empty);
        }

        for (final String key : keys) {
            list.addView(row(key), Cards.fullWidth(this, 3));
        }

        if (!keys.isEmpty()) {
            LinearLayout bottom = Ui.row(this);
            bottom.setPadding(0, Ui.dp(this, 6), 0, 0);
            TextView all = Ui.accentButton(this, "全部展开");
            all.setOnClickListener(v -> {
                Menu.showAll();
                Ui.toast(this, "已全部展开，回到菜单就能看到");
                recreate();
            });
            bottom.addView(all, Ui.lp(0, Ui.dp(this, 34), 1));
            TextView order = Ui.chip(this, "排序");
            order.setOnClickListener(v -> startActivity(new Intent(this, MenuOrderActivity.class)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    Ui.dp(this, 48), Ui.dp(this, 34));
            lp.leftMargin = Ui.dp(this, 6);
            bottom.addView(order, lp);
            list.addView(bottom);
        }

        sc.addView(list);
        page.addView(sc, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private View row(final String key) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 7), Ui.dp(this, 6));
        card.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout box = new FrameLayout(this);
        box.setBackground(Ui.stroke(0x10FFFFFF, 0x26FFFFFF, 8, this));
        View icon = Icons.view(this, Menu.glyph(key), Ui.ACCENT);
        if (icon == null) icon = Icons.generic(this, Ui.ACCENT);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(
                Ui.dp(this, 16), Ui.dp(this, 16));
        ilp.gravity = Gravity.CENTER;
        box.addView(icon, ilp);
        card.addView(box, new LinearLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26)));

        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 7), 0, 0, 0);
        col.addView(Ui.bold(this, Menu.label(key), 10.5f, Ui.TEXT));
        col.addView(Ui.text(this, "已折叠 · 点击打开", 8, Ui.SUB));
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView open = Ui.chip(this, "打开");
        card.addView(open);

        card.setOnClickListener(v -> Menu.open(this, key));
        Ui.longPress(card, x -> {
            Menu.toggleHidden(key);
            Ui.toast(this, "已展开「" + Menu.label(key) + "」");
            recreate();
            return true;
        });
        return card;
    }
}
