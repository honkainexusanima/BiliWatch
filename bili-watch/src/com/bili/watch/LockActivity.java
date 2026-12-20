package com.bili.watch;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 隐私锁：输入 4 位密码。设置里开启后每次冷启动进主界面先过这一页。 */
public class LockActivity extends Activity {
    private static boolean unlocked;

    private String input = "";
    private TextView dots;
    private TextView tip;

    public static boolean isUnlocked() {
        return unlocked;
    }

    public static void lock() {
        unlocked = false;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
    }

    private android.view.View build() {
        LinearLayout page = Ui.col(this);
        page.setBackgroundColor(Ui.BG);
        page.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 8));
        page.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView title = Ui.bold(this, "隐私锁", 14, Ui.TEXT);
        title.setGravity(Gravity.CENTER);
        page.addView(title);

        tip = Ui.text(this, "输入 4 位数字密码", 9, Ui.SUB);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(0, Ui.dp(this, 4), 0, 0);
        page.addView(tip);

        dots = Ui.bold(this, "", 16, Ui.ACCENT);
        dots.setGravity(Gravity.CENTER);
        dots.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        page.addView(dots);
        renderDots();

        for (int r = 0; r < 4; r++) {
            LinearLayout row = Ui.row(this);
            row.setGravity(Gravity.CENTER);
            for (int c = 0; c < 3; c++) {
                int n = r * 3 + c + 1;
                if (n <= 9) {
                    TextView k = key(String.valueOf(n));
                    k.setOnClickListener(v -> press(String.valueOf(n)));
                    LinearLayout.LayoutParams lp = Ui.lp(Ui.dp(this, 58), Ui.dp(this, 40), 0f);
                    lp.setMargins(Ui.dp(this, 3), Ui.dp(this, 4), Ui.dp(this, 3), 0);
                    row.addView(k, lp);
                }
            }
            page.addView(row);
        }

        LinearLayout last = Ui.row(this);
        last.setGravity(Gravity.CENTER);
        TextView clear = key("清");
        clear.setOnClickListener(v -> {
            input = "";
            renderDots();
        });
        last.addView(clear, Ui.lp(Ui.dp(this, 58), Ui.dp(this, 40)));
        TextView zero = key("0");
        zero.setOnClickListener(v -> press("0"));
        LinearLayout.LayoutParams zlp = Ui.lp(Ui.dp(this, 58), Ui.dp(this, 40));
        zlp.leftMargin = Ui.dp(this, 6);
        zlp.rightMargin = Ui.dp(this, 6);
        last.addView(zero, zlp);
        TextView del = key("删");
        del.setOnClickListener(v -> {
            if (!input.isEmpty()) input = input.substring(0, input.length() - 1);
            renderDots();
        });
        last.addView(del, Ui.lp(Ui.dp(this, 58), Ui.dp(this, 40)));
        page.addView(last);
        return page;
    }

    private TextView key(String label) {
        TextView t = Ui.button(this, label);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.sp(this, 13));
        return t;
    }

    private void press(String d) {
        if (input.length() >= 4) return;
        input += d;
        renderDots();
        if (input.length() == 4) check();
    }

    private void renderDots() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 4; i++) sb.append(i < input.length() ? "●" : "○");
        dots.setText(sb.toString());
    }

    private void check() {
        String pin = Prefs.get("lock_pin", "");
        if (pin.equals(input)) {
            unlocked = true;
            Ui.toast(this, "已解锁");
            finish();
        } else {
            input = "";
            renderDots();
            tip.setText(Lang.t("密码不对，再试一次"));
        }
    }
}
