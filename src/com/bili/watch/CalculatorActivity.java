package com.bili.watch;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 计算器：小屏四则运算（支持括号、百分号），按钮按 4×5 排布。 */
public class CalculatorActivity extends Activity {
    private TextView exprTv;
    private TextView resultTv;
    private String expr = "";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), Ui.dp(this, 12));
        page.addView(Ui.topBar(this, "计算器", v -> finish(), null));

        LinearLayout board = Ui.col(this);
        board.setBackground(Ui.glass(this, 14));
        board.setGravity(Gravity.END);
        board.setPadding(Ui.dp(this, 9), Ui.dp(this, 5), Ui.dp(this, 9), Ui.dp(this, 5));
        exprTv = Ui.text(this, "", 9, Ui.SUB);
        exprTv.setGravity(Gravity.END);
        exprTv.setSingleLine(true);
        exprTv.setEllipsize(android.text.TextUtils.TruncateAt.START);
        board.addView(exprTv);
        resultTv = Ui.bold(this, "0", 17, Ui.TEXT);
        resultTv.setGravity(Gravity.END);
        resultTv.setSingleLine(true);
        board.addView(resultTv);
        page.addView(board, Cards.fullWidth(this, 4));

        String[] keys = {"C", "(", ")", "÷", "7", "8", "9", "×",
                "4", "5", "6", "−", "1", "2", "3", "+", "±", "0", ".", "="};
        for (int r = 0; r < 5; r++) {
            LinearLayout row = Ui.row(this);
            for (int c = 0; c < 4; c++) {
                String k = keys[r * 4 + c];
                TextView t = key(k);
                if (c < 3) t.setPadding(0, 0, Ui.dp(this, 4), 0);
                row.addView(t, new LinearLayout.LayoutParams(0, Ui.dp(this, 34), 1f));
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 34));
            lp.topMargin = Ui.dp(this, 4);
            page.addView(row, lp);
        }
        page.addView(Ui.text(this, "长按结果可复制", 7.5f, Ui.SUB)
                , Cards.fullWidth(this, 4));
        return root;
    }

    private TextView key(String k) {
        boolean op = "÷×−+=".contains(k);
        TextView t = Ui.bold(this, k, op ? 13 : 12, op ? Ui.TEXT : Ui.SUB);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.round(op ? 0x33FFFFFF : 0x1FFFFFFF, 10, this));
        if ("=".equals(k)) t.setBackground(Ui.round(Ui.ACCENT, 10, this));
        t.setOnClickListener(v -> tap(k));
        Ui.noCopy(t);
        return t;
    }

    private void tap(String k) {
        switch (k) {
            case "C":
                expr = "";
                exprTv.setText("");
                resultTv.setText("0");
                return;
            case "±":
                if (!expr.isEmpty()) {
                    if (expr.startsWith("-")) expr = expr.substring(1);
                    else expr = "-" + expr;
                }
                refresh();
                return;
            case "=":
                try {
                    double v = Calc.eval(expr);
                    String s = Calc.fmt(v);
                    exprTv.setText(expr + " =");
                    resultTv.setText(s);
                    expr = s;
                } catch (Throwable t) {
                    resultTv.setText("算式有误");
                }
                return;
            default:
                String ch = k;
                if ("÷".equals(k)) ch = "/";
                if ("×".equals(k)) ch = "*";
                if ("−".equals(k)) ch = "-";
                if (expr.length() >= 40) return;
                expr = expr + ch;
                refresh();
        }
    }

    private void refresh() {
        exprTv.setText(expr);
        String s = expr.replace("/", "÷").replace("*", "×");
        resultTv.setText(s.isEmpty() ? "0" : s);
    }
}
