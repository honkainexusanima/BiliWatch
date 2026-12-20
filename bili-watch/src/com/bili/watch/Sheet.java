package com.bili.watch;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.EditText;
import android.widget.TextView;

/** 自绘弹窗：玻璃卡片 + 圆角按钮，替掉系统 Holo 弹窗。 */
public final class Sheet {
    private Sheet() {
    }

    public static void msg(Activity a, String title, String text) {
        show(a, title, scroll(a, text), "知道了", null, null, null);
    }

    public static void confirm(Activity a, String title, String text, String ok, Runnable run) {
        show(a, title, scroll(a, text), ok, run, "取消", null);
    }

    public static void confirmView(Activity a, String title, View body, String ok, Runnable run) {
        show(a, title, body, ok, run, "取消", null);
        if (body instanceof EditText) body.post(body::requestFocus);
    }

    /** 长按正文后的面板：全文可滚动、可再次长按选中，按钮一键复制。 */
    public static void copyText(Activity a, CharSequence cs) {
        final String s = cs == null ? "" : cs.toString().trim();
        if (s.isEmpty()) return;
        TextView tv = Ui.text(a, s, 9.5f, Ui.TEXT);
        Ui.noCopy(tv);
        try {
            tv.setTextIsSelectable(true);
        } catch (Throwable ignored) {
        }
        tv.setLineSpacing(Ui.dp(a, 2), 1f);
        tv.setPadding(Ui.dp(a, 2), Ui.dp(a, 2), Ui.dp(a, 2), Ui.dp(a, 2));
        ScrollView sc = Ui.scrollView(a);
        sc.setVerticalScrollBarEnabled(false);
        sc.addView(tv);
        show(a, "选中并复制", sc, "复制全文", () -> Ui.copyToClipboard(a, s), "关闭", null);
    }

    public static void view(Activity a, String title, View body, String ok, Runnable run) {
        show(a, title, body, ok, run, null, null);
    }

    public static void list(Activity a, String title, String[] items, int cur, Ui.OnPick cb) {
        LinearLayout box = Ui.col(a);
        box.setPadding(0, Ui.dp(a, 2), 0, Ui.dp(a, 2));
        for (int i = 0; i < items.length; i++) {
            TextView row = Ui.text(a, items[i], 10, i == cur ? Ui.ACCENT : Ui.TEXT);
            row.setPadding(Ui.dp(a, 8), Ui.dp(a, 7), Ui.dp(a, 8), Ui.dp(a, 7));
            row.setBackground(Ui.round(i == cur ? 0x22FB7299 : 0x00000000, 8, a));
            final int idx = i;
            Ui.noCopy(row);
            row.setOnClickListener(v -> {
                dismissTop(a);
                cb.onPick(idx);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(a, 2);
            box.addView(row, lp);
        }
        ScrollView sc = Ui.scrollView(a);
        sc.setVerticalScrollBarEnabled(false);
        sc.addView(box);
        show(a, title, sc, null, null, null, null);
    }


    public interface Num {
        void on(double v);
    }

    private static String fmt(double v, int decimals) {
        if (decimals <= 0) return String.valueOf((int) Math.round(v));
        String f = "%." + decimals + "f";
        String r = String.format(java.util.Locale.US, f, v);
        if (decimals >= 2 && r.endsWith("0")) r = r.substring(0, r.length() - 1);
        return r;
    }

    /** 无级调节：滑动条 + 数值输入双向联动，取消时回滚到原值。 */
    public static void slider(final Activity a, String title, final double min, final double max,
                              final double step, final int decimals, final String unit,
                              final double cur, final Num onChange, final Num onOk) {
        final double orig = cur;
        LinearLayout box = Ui.col(a);
        box.setPadding(0, Ui.dp(a, 2), 0, Ui.dp(a, 2));

        final TextView val = Ui.bold(a, fmt(cur, decimals) + unit, 15, Ui.ACCENT);
        val.setGravity(Gravity.CENTER);
        box.addView(val);

        int steps = (int) Math.round((max - min) / step);
        final SeekBar sb = new SeekBar(a);
        sb.setMax(steps);
        sb.setProgress((int) Math.round((cur - min) / step));
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            android.content.res.ColorStateList c = android.content.res.ColorStateList
                    .valueOf(Ui.ACCENT);
            sb.setProgressTintList(c);
            sb.setThumbTintList(c);
        }
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 28));
        box.addView(sb, slp);

        final boolean[] lock = {false};
        final double[] last = {cur};
        final android.widget.EditText et = new android.widget.EditText(a);
        et.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.sp(a, 10));
        et.setTextColor(Ui.TEXT);
        et.setGravity(Gravity.CENTER);
        et.setSingleLine(true);
        et.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
                | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        et.setBackground(Ui.stroke(0x14FFFFFF, 0x33FFFFFF, 10, a));
        et.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 4));
        et.setText(fmt(cur, decimals));

        LinearLayout inRow = Ui.row(a);
        inRow.setGravity(Gravity.CENTER_VERTICAL);
        inRow.addView(et, Ui.lp(Ui.dp(a, 62), Ui.dp(a, 28)));
        TextView u = Ui.text(a, unit + "  ·  可输入任意值", 8, Ui.SUB);
        u.setPadding(Ui.dp(a, 6), 0, 0, 0);
        inRow.addView(u, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        box.addView(inRow);

        final Runnable push = () -> {
            val.setText(fmt(last[0], decimals) + unit);
            lock[0] = true;
            et.setText(fmt(last[0], decimals));
            et.setSelection(et.getText().length());
            lock[0] = false;
            if (onChange != null) onChange.on(last[0]);
        };

        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (!fromUser) return;
                last[0] = Math.min(max, Math.max(min, min + p * step));
                push.run();
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });

        et.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int st, int c, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int st, int b, int c) {
            }

            @Override
            public void afterTextChanged(android.text.Editable e) {
                if (lock[0]) return;
                String raw = e.toString().trim();
                if (raw.isEmpty() || raw.equals("-") || raw.equals(".")) return;
                double v = 0;
                try {
                    v = Double.parseDouble(raw);
                } catch (Throwable t) {
                    return;
                }
                v = Math.min(max, Math.max(min, v));
                last[0] = v;
                val.setText(fmt(v, decimals) + unit);
                int p = (int) Math.round((v - min) / step);
                lock[0] = true;
                sb.setProgress(p);
                lock[0] = false;
                if (onChange != null) onChange.on(v);
            }
        });

        show(a, title, box, "确定", () -> {
            if (onOk != null) onOk.on(last[0]);
        }, "取消", () -> {
            if (onChange != null) onChange.on(orig);
        });
    }

    private static Activity current;

    /** 关闭最上层自绘弹窗，供自定义按钮回调使用。 */
    public static void close(Activity a) {
        dismissTop(a);
    }

    private static void dismissTop(Activity a) {
        if (current != null && !current.isFinishing()) dismiss();
    }

    private static Dialog dlg;

    static void dismiss() {
        try {
            if (dlg != null && dlg.isShowing()) dlg.dismiss();
        } catch (Throwable ignored) {
        }
        dlg = null;
    }

    /** 带底色的输入框，多行、可直接回车提交。 */
    public static android.widget.EditText fieldEditable(Activity a, String text) {
        android.widget.EditText et = (android.widget.EditText) field(a, "");
        if (text != null && !text.isEmpty()) {
            et.setText(text);
            et.setSelection(text.length());
        }
        et.setSingleLine(true);
        et.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        return et;
    }

    public static TextView field(Activity a, String hint) {
        TextView t = null;
        android.widget.EditText et = new android.widget.EditText(a);
        et.setHint(hint);
        et.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.sp(a, 10));
        et.setTextColor(Ui.TEXT);
        et.setHintTextColor(Ui.SUB);
        et.setBackground(Ui.stroke(0x14FFFFFF, 0x33FFFFFF, 10, a));
        et.setPadding(Ui.dp(a, 8), Ui.dp(a, 6), Ui.dp(a, 8), Ui.dp(a, 6));
        Font.apply(et);
        return et;
    }

    private static View scroll(Activity a, String text) {
        TextView tv = Ui.text(a, text == null ? "" : text, 9, Ui.TEXT);
        tv.setLineSpacing(Ui.dp(a, 2), 1f);
        tv.setPadding(Ui.dp(a, 2), Ui.dp(a, 2), Ui.dp(a, 2), Ui.dp(a, 2));
        ScrollView sc = Ui.scrollView(a);
        sc.setVerticalScrollBarEnabled(false);
        sc.addView(tv);
        return sc;
    }

    /** 通用展示：标题 + 内容（自动滚动）+ 可选按钮。 */
    public static void show(Activity a, String title, View body,
                            String okLabel, final Runnable okRun,
                            String cancelLabel, final Runnable cancelRun) {
        lay(a, title, body, okLabel, okRun, cancelLabel, cancelRun, false);
    }

    /** 同上，但卡片贴顶显示，避免弹出的软键盘压住输入框。 */

    private static void lay(Activity a, String title, View body,
                            String okLabel, final Runnable okRun,
                            String cancelLabel, final Runnable cancelRun, boolean top) {
        if (a == null || a.isFinishing()) return;
        dismiss();
        current = a;
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        // 弹窗本身不是全屏窗口，弹出再关闭后系统的状态栏/导航栏会重新露出来压住页面，关闭时补回沉浸
        d.setOnDismissListener(x -> Ui.immersive(a));
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setDimAmount(0.6f);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }

        FrameLayout root = new FrameLayout(a);
        int side = Math.max(Ui.dp(a, 12), Ui.sideInset(a));
        root.setPadding(side, Ui.statusH(a) + Ui.dp(a, 6), side,
                Ui.dp(a, 10) + Ui.vInset(a));
        root.setOnClickListener(v -> {
            d.dismiss();
            dlg = null;
        });

        LinearLayout card = Ui.col(a);
        card.setBackground(Ui.stroke(0xFA12161F, 0x33FFFFFF, 12, a));
        card.setPadding(Ui.dp(a, 10), Ui.dp(a, 7), Ui.dp(a, 10), Ui.dp(a, 7));
        card.setOnClickListener(v -> {
        });
        if (title != null && !title.isEmpty()) {
            TextView t = Ui.bold(a, title, 10, Ui.TEXT);
            t.setPadding(0, 0, 0, Ui.dp(a, 4));
            Ui.noCopy(t);
            card.addView(t);
        }
        if (body != null) {
            android.view.ViewGroup.LayoutParams bp = body.getLayoutParams();
            if (bp != null && bp.height > 0) {
                // 自带高度的内容（图片、预览图）直接按原尺寸放，权重会把高度压成 0
                card.addView(body);
            } else {
                card.addView(body, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
            }
        }
        LinearLayout btns = Ui.row(a);
        btns.setGravity(Gravity.CENTER_VERTICAL);
        btns.setPadding(0, Ui.dp(a, 6), 0, 0);
        if (cancelLabel != null || okLabel != null) {
            if (cancelLabel != null) {
                TextView n = Ui.chip(a, cancelLabel);
                n.setOnClickListener(v -> {
                    d.dismiss();
                    dlg = null;
                    if (cancelRun != null) cancelRun.run();
                });
                btns.addView(n, Ui.lp(0, Ui.dp(a, 24), 1));
            }
            if (okLabel != null) {
                TextView p = Ui.accentButton(a, okLabel);
                p.setGravity(Gravity.CENTER);
                p.setOnClickListener(v -> {
                    d.dismiss();
                    dlg = null;
                    if (okRun != null) okRun.run();
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(a, 24), 1);
                lp.leftMargin = Ui.dp(a, 6);
                btns.addView(p, lp);
            }
        }
        card.addView(btns);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        clp.gravity = top ? (Gravity.TOP | Gravity.CENTER_HORIZONTAL) : Gravity.CENTER;
        root.addView(card, clp);
        d.setContentView(root);
        d.show();
        Window win = d.getWindow();
        if (win != null) win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        dlg = d;
    }
}
