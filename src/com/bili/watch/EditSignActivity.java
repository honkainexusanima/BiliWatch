package com.bili.watch;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 个性签名编辑（对标参考端 EditSign）。 */
public class EditSignActivity extends Activity {
    private EditText input;
    private TextView hint;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        load();
    }

    private long mid() {
        try {
            return Long.parseLong(Prefs.get("active_mid", "0"));
        } catch (Throwable t) {
            return 0;
        }
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), Ui.dp(this, 14));
        page.addView(Ui.topBar(this, "个性签名", v -> finish(), null));

        input = new EditText(this);
        input.setHint("写点什么，最多 100 字");
        input.setTextSize(10);
        input.setTextColor(Ui.TEXT);
        input.setHintTextColor(0x88FFFFFF);
        input.setBackground(Ui.stroke(Ui.isLight() ? 0x14000000 : 0x14FFFFFF, Ui.LINE, 12, this));
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setMinLines(2);
        input.setMaxLines(4);
        input.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        page.addView(input, Cards.fullWidth(this, 6));

        hint = Ui.text(this, "", 8, Ui.SUB);
        hint.setGravity(Gravity.CENTER);
        page.addView(hint, Cards.fullWidth(this, 4));

        TextView save = Ui.accentButton(this, "保存签名");
        save.setOnClickListener(v -> save());
        page.addView(save, Cards.fullWidth(this, 6));

        TextView clr = Ui.button(this, "清空");
        clr.setOnClickListener(v -> input.setText(""));
        page.addView(clr, Cards.fullWidth(this, 6));
        return root;
    }

    private void load() {
        long m = mid();
        if (m <= 0) {
            hint.setText("未登录，无法编辑");
            return;
        }
        hint.setText("正在读取当前签名…");
        Ui.bg(() -> {
            try {
                final Models.User u = BiliApi.spaceInfo(m);
                Ui.ui(() -> {
                    if (u.sign != null && !u.sign.isEmpty()) input.setText(u.sign);
                    hint.setText("当前：" + (u.sign == null || u.sign.isEmpty() ? "暂无签名" : u.sign));
                });
            } catch (Throwable t) {
                Ui.ui(() -> hint.setText("读取失败，可直接填写后保存"));
            }
        });
    }

    private void save() {
        final String s = input.getText().toString().trim();
        if (s.length() > 100) {
            Ui.toast(this, "签名最多 100 字");
            return;
        }
        hint.setText("保存中…");
        Ui.bg(() -> {
            try {
                BiliApi.updateSign(s);
                Ui.ui(() -> {
                    Ui.toast(this, "签名已更新");
                    finish();
                });
            } catch (Throwable t) {
                Ui.ui(() -> {
                    String m = t.getMessage();
                    hint.setText(m == null || m.isEmpty() ? "保存失败" : m);
                });
            }
        });
    }
}
