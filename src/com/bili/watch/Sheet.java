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
            row.setOnClickListener(v -> {
                dismissTop(a);
                cb.onPick(idx);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(a, 2);
            box.addView(row, lp);
        }
        ScrollView sc = new ScrollView(a);
        sc.setVerticalScrollBarEnabled(false);
        sc.addView(box);
        show(a, title, sc, null, null, null, null);
    }

    private static Activity current;

    private static void dismissTop(Activity a) {
        if (current != null && !current.isFinishing()) dismiss();
    }

    private static Dialog dlg;

    private static void dismiss() {
        try {
            if (dlg != null && dlg.isShowing()) dlg.dismiss();
        } catch (Throwable ignored) {
        }
        dlg = null;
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
        return et;
    }

    private static View scroll(Activity a, String text) {
        TextView tv = Ui.text(a, text == null ? "" : text, 9, Ui.TEXT);
        tv.setLineSpacing(Ui.dp(a, 2), 1f);
        tv.setPadding(Ui.dp(a, 2), Ui.dp(a, 2), Ui.dp(a, 2), Ui.dp(a, 2));
        ScrollView sc = new ScrollView(a);
        sc.setVerticalScrollBarEnabled(false);
        sc.addView(tv);
        return sc;
    }

    /** 通用展示：标题 + 内容（自动滚动）+ 可选按钮。 */
    public static void show(Activity a, String title, View body,
                            String okLabel, final Runnable okRun,
                            String cancelLabel, final Runnable cancelRun) {
        if (a == null || a.isFinishing()) return;
        dismiss();
        current = a;
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setDimAmount(0.6f);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }

        FrameLayout root = new FrameLayout(a);
        root.setPadding(Ui.dp(a, 12), Ui.statusH(a) + Ui.dp(a, 6), Ui.dp(a, 12), Ui.dp(a, 10));
        root.setOnClickListener(v -> {
            d.dismiss();
            dlg = null;
        });

        LinearLayout card = Ui.col(a);
        card.setBackground(Ui.stroke(0xFA12161F, 0x33FFFFFF, 12, a));
        card.setPadding(Ui.dp(a, 10), Ui.dp(a, 8), Ui.dp(a, 10), Ui.dp(a, 8));
        card.setOnClickListener(v -> {
        });
        if (title != null && !title.isEmpty()) {
            TextView t = Ui.bold(a, title, 10, Ui.TEXT);
            t.setPadding(0, 0, 0, Ui.dp(a, 4));
            card.addView(t);
        }
        if (body != null) {
            card.addView(body, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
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
        clp.gravity = Gravity.CENTER;
        root.addView(card, clp);
        d.setContentView(root);
        d.show();
        Window win = d.getWindow();
        if (win != null) win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        dlg = d;
    }
}
