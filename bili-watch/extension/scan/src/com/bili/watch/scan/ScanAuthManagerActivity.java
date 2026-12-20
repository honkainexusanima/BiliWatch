package com.bili.watch.scan;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 已授权/已拒绝的外部应用列表，可逐个撤销。 */
public class ScanAuthManagerActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        render();
    }

    private void render() {
        LinearLayout root = Theme.col(this);
        root.setBackgroundColor(Theme.BG);
        root.addView(Theme.topBar(this, "授权管理", "关闭", v -> finish()));

        TextView hint = Theme.text(this,
                "外部应用调用扫码助手前会先请求授权；每次导入账号仍需要你本人确认登录码。",
                8, Theme.SUB);
        hint.setPadding(Theme.dp(this, 10), Theme.dp(this, 4),
                Theme.dp(this, 10), Theme.dp(this, 4));
        root.addView(hint);

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = Theme.col(this);
        list.setPadding(Theme.dp(this, 6), 0, Theme.dp(this, 6), Theme.dp(this, 4));
        scroll.addView(list, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        String[] packages = AuthStore.packages(this);
        if (packages.length == 0) {
            TextView empty = Theme.text(this, "暂无外部应用授权", 9, Theme.SUB);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, Theme.dp(this, 24), 0, 0);
            list.addView(empty);
        } else {
            for (String pkg : packages) list.addView(row(pkg));
            TextView clear = Theme.text(this, "全部撤销", 9, Theme.RED);
            clear.setGravity(Gravity.CENTER);
            clear.setBackground(Theme.stroke(Theme.CARD2, Theme.LINE, 8, this));
            clear.setOnClickListener(v -> confirmClearAll());
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, Theme.dp(this, 32));
            cp.setMargins(Theme.dp(this, 2), Theme.dp(this, 6), Theme.dp(this, 2), 0);
            list.addView(clear, cp);
        }
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
    }

    private View row(String pkg) {
        int state = AuthStore.state(this, pkg);
        LinearLayout row = Theme.col(this);
        row.setPadding(Theme.dp(this, 8), Theme.dp(this, 6),
                Theme.dp(this, 8), Theme.dp(this, 6));
        row.setBackground(Theme.stroke(Theme.CARD, Theme.LINE, 8, this));

        LinearLayout head = Theme.row(this);
        TextView label = Theme.bold(this, AuthStore.label(this, pkg), 10, Theme.TEXT);
        head.addView(label, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView status = Theme.text(this,
                state == AuthStore.ALLOW ? "已允许" : "已拒绝", 8,
                state == AuthStore.ALLOW ? Theme.GREEN : Theme.RED);
        head.addView(status);
        row.addView(head);

        TextView id = Theme.text(this, pkg, 7, Theme.SUB);
        id.setPadding(0, Theme.dp(this, 1), 0, 0);
        row.addView(id);

        TextView revoke = Theme.text(this, "点击撤销该应用授权", 8, Theme.ACCENT);
        revoke.setPadding(0, Theme.dp(this, 3), 0, 0);
        row.addView(revoke);
        row.setOnClickListener(v -> confirmRevoke(pkg));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, 0, 0, Theme.dp(this, 5));
        row.setLayoutParams(p);
        return row;
    }

    private void confirmRevoke(final String pkg) {
        new AlertDialog.Builder(this)
                .setTitle("撤销授权")
                .setMessage("撤销后，该应用再次调用扫码助手时需要重新授权。")
                .setPositiveButton("撤销", (d, w) -> {
                    AuthStore.clear(this, pkg);
                    render();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void confirmClearAll() {
        new AlertDialog.Builder(this)
                .setTitle("全部撤销")
                .setMessage("所有外部应用都需要重新授权后才能调用扫码助手。")
                .setPositiveButton("全部撤销", (d, w) -> {
                    AuthStore.clearAll(this);
                    render();
                })
                .setNegativeButton("取消", null)
                .show();
    }
}
