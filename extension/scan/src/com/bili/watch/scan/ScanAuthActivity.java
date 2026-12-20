package com.bili.watch.scan;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 首次被某个外部应用调用时的授权页。 */
public class ScanAuthActivity extends Activity {
    private String caller;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        caller = getIntent().getStringExtra("caller");
        String label = getIntent().getStringExtra("label");
        if (label == null || label.isEmpty()) label = caller;

        LinearLayout root = Theme.col(this);
        root.setBackgroundColor(Theme.BG);
        root.addView(Theme.topBar(this, "授权扫码助手", "关闭", v -> cancel()));

        LinearLayout card = Theme.col(this);
        card.setPadding(Theme.dp(this, 10), Theme.dp(this, 8),
                Theme.dp(this, 10), Theme.dp(this, 8));
        card.setBackground(Theme.stroke(Theme.CARD, Theme.LINE, 8, this));

        TextView title = Theme.bold(this, "「" + label + "」", 12, Theme.TEXT);
        title.setGravity(Gravity.START);
        card.addView(title);

        TextView pkg = Theme.text(this, caller == null ? "" : caller, 8, Theme.SUB);
        pkg.setPadding(0, Theme.dp(this, 2), 0, Theme.dp(this, 5));
        card.addView(pkg);

        TextView desc = Theme.text(this,
                "请求使用扫码助手。允许后它可以打开扫码页；每次把账号导入本机前，仍需要你本人确认登录码。",
                9, Theme.SUB);
        desc.setLineSpacing(Theme.dp(this, 2), 1f);
        card.addView(desc);

        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        cp.setMargins(Theme.dp(this, 8), Theme.dp(this, 8), Theme.dp(this, 8), 0);
        root.addView(card, cp);

        root.addView(button("允许本次", Theme.ACCENT, v -> done("once")), lp(8));
        root.addView(button("始终允许该应用", Theme.GREEN, v -> done("always")), lp(4));
        root.addView(button("拒绝", Theme.RED, v -> done("deny")), lp(4));
        setContentView(root);
    }

    private LinearLayout.LayoutParams lp(int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Theme.dp(this, 34));
        p.setMargins(Theme.dp(this, 8), Theme.dp(this, top), Theme.dp(this, 8), 0);
        return p;
    }

    private TextView button(String text, int color, View.OnClickListener l) {
        TextView t = Theme.text(this, text, 10, color);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Theme.stroke(Theme.CARD2, Theme.LINE, 8, this));
        t.setOnClickListener(l);
        return t;
    }

    private void done(String decision) {
        Intent d = new Intent();
        d.putExtra("decision", decision);
        setResult(RESULT_OK, d);
        finish();
    }

    private void cancel() {
        setResult(RESULT_CANCELED);
        finish();
    }
}
