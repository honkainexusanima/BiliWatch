package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 扫码组件自带的小型主题，不依赖主应用资源；配色跟随 B 站粉。 */
final class ScanTheme {
    static final int BG = 0xFF12141A;
    static final int CARD = 0xFF1B1F27;
    static final int CARD2 = 0xFF232832;
    static final int LINE = 0xFF303743;
    static final int TEXT = 0xFFF3F4F6;
    static final int SUB = 0xFF9AA5B4;
    static final int ACCENT = 0xFFFB7299;
    static final int GREEN = 0xFF66D69A;
    static final int RED = 0xFFFF7A7A;

    private ScanTheme() {}

    static int dp(Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    static GradientDrawable round(int color, float radiusDp, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusDp * c.getResources().getDisplayMetrics().density);
        return g;
    }

    static GradientDrawable stroke(int fill, int line, float radiusDp, Context c) {
        GradientDrawable g = round(fill, radiusDp, c);
        g.setStroke(dp(c, 1), line);
        return g;
    }

    static TextView text(Context c, String s, float size, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        return t;
    }

    static TextView bold(Context c, String s, float size, int color) {
        TextView t = text(c, s, size, color);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return t;
    }

    static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout topBar(Activity a, String title, String action, View.OnClickListener click) {
        LinearLayout bar = row(a);
        bar.setPadding(dp(a, 10), dp(a, 6), dp(a, 10), dp(a, 6));
        TextView t = bold(a, title, 12, TEXT);
        bar.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        if (action != null) {
            TextView b = text(a, action, 10, ACCENT);
            b.setGravity(Gravity.CENTER);
            b.setPadding(dp(a, 8), dp(a, 4), dp(a, 8), dp(a, 4));
            b.setBackground(stroke(CARD2, LINE, 9, a));
            b.setOnClickListener(click);
            bar.addView(b);
        }
        return bar;
    }

    static TextView btn(Context c, String label, View.OnClickListener l) {
        TextView t = text(c, label, 10, TEXT);
        t.setGravity(Gravity.CENTER);
        t.setBackground(stroke(CARD2, LINE, 9, c));
        t.setOnClickListener(l);
        return t;
    }
}
