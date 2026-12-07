package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 手表端统一界面：玻璃质感卡片、小屏自适应、主题色。 */
public final class Ui {
    public static int BG = 0xFF0B0E14;
    public static int BG2 = 0xFF141A24;
    public static int TEXT = 0xFFEDF1F7;
    public static int SUB = 0xFF9AA6B5;
    public static int ACCENT = 0xFFFB7299;
    public static int ACCENT2 = 0xFF7DD3FC;
    public static int LINE = 0x33FFFFFF;
    public static int CARD = 0xFF151C26;
    public static int RED = 0xFFFF6B81;
    public static int GREEN = 0xFF5BD6A0;
    public static int GOLD = 0xFFF3C56B;

    private static boolean light;
    private static float scale = 1f;
    private static float textScale = 1f;
    private static boolean metricsReady;

    public static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);

    private Ui() {}

    public static int dp(Context c, float v) {
        if (!metricsReady) applyMetrics(c);
        return Math.max(1, (int) (TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics()) * scale));
    }

    public static int sp(Context c, float v) {
        if (!metricsReady) applyMetrics(c);
        return Math.max(1, (int) (TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v,
                c.getResources().getDisplayMetrics()) * textScale));
    }

    public static boolean isLight() {
        if (!metricsReady) return Prefs.getBool("light", false);
        return light;
    }

    public static void applyTheme(Context c) {
        light = Prefs.getBool("light", false);
        if (light) {
            BG = 0xFFF2F5F9;
            BG2 = 0xFFE7EDF4;
            TEXT = 0xFF18222E;
            SUB = 0xFF5F6B7A;
            ACCENT = 0xFFD6336C;
            ACCENT2 = 0xFF0E7490;
            LINE = 0x22000000;
            CARD = 0xFFFFFFFF;
            RED = 0xFFC92A2A;
            GREEN = 0xFF1F8F52;
            GOLD = 0xFF9A6B12;
        } else {
            BG = 0xFF0B0E14;
            BG2 = 0xFF141A24;
            TEXT = 0xFFEDF1F7;
            SUB = 0xFF9AA6B5;
            ACCENT = 0xFFFB7299;
            ACCENT2 = 0xFF7DD3FC;
            LINE = 0x33FFFFFF;
            CARD = 0xFF151C26;
            RED = 0xFFFF6B81;
            GREEN = 0xFF5BD6A0;
            GOLD = 0xFFF3C56B;
        }
    }

    public static void applyMetrics(Context c) {
        applyTheme(c);
        float auto = autoScale(c);
        float ui = auto;
        String raw = Prefs.get("ui_scale", "");
        if (!raw.isEmpty()) {
            try {
                float v = Float.parseFloat(raw);
                if (v > 0) ui = v;
            } catch (Exception ignored) {
            }
        }
        float font = 1f;
        String fraw = Prefs.get("font_scale", "");
        if (!fraw.isEmpty()) {
            try {
                font = Float.parseFloat(fraw);
            } catch (Exception ignored) {
            }
        }
        scale = clamp(ui);
        textScale = clamp(font);
        metricsReady = true;
    }

    private static float clamp(float v) {
        if (Float.isNaN(v) || v <= 0) return 1f;
        return Math.max(0.6f, Math.min(2f, v));
    }

    private static float autoScale(Context c) {
        float wdp = c.getResources().getDisplayMetrics().widthPixels
                / c.getResources().getDisplayMetrics().density;
        float hdp = c.getResources().getDisplayMetrics().heightPixels
                / c.getResources().getDisplayMetrics().density;
        float s = wdp < 300 ? 0.80f : (wdp < 340 ? 0.86f : (wdp < 380 ? 0.93f : 1f));
        if (wdp <= 250 || hdp <= 330) s = Math.min(s, 0.78f);
        return s;
    }

    public static void setScale(Context c, float ui, float font) {
        Prefs.set("ui_scale", String.valueOf(clamp(ui)));
        Prefs.set("font_scale", String.valueOf(clamp(font)));
        metricsReady = false;
        applyMetrics(c);
    }

    public static float getUiScale(Context c) {
        if (!metricsReady) applyMetrics(c);
        return scale;
    }

    public static float getFontScale(Context c) {
        if (!metricsReady) applyMetrics(c);
        return textScale;
    }

    public static String scaleSummary() {
        return "界面 " + Math.round(scale * 100) + "% · 字体 " + Math.round(textScale * 100) + "%";
    }

    /* ---------------- 背景与卡片 ---------------- */

    /** 玻璃底：半透明渐变 + 细描边，深浅主题通用。 */
    public static GradientDrawable glass(Context c, float radiusDp) {
        int top = isLight() ? 0xF2FFFFFF : 0x1FFFFFFF;
        int bottom = isLight() ? 0xE0F7FAFF : 0x12FFFFFF;
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{top, bottom});
        d.setCornerRadius(dp(c, radiusDp));
        d.setStroke(dp(c, 1), isLight() ? 0x1A000000 : 0x2EFFFFFF);
        return d;
    }

    public static GradientDrawable glassStrong(Context c, float radiusDp) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0x40FB7299, 0x1A7DD3FC});
        d.setCornerRadius(dp(c, radiusDp));
        d.setStroke(dp(c, 1), 0x66FB7299);
        return d;
    }

    public static GradientDrawable round(int color, float radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    public static GradientDrawable stroke(int fill, int strokeColor, float radiusDp, Context c) {
        GradientDrawable d = round(fill, radiusDp, c);
        d.setStroke(dp(c, 1), strokeColor);
        return d;
    }

    /** 顶栏/底栏用的柔和渐变遮罩。 */
    public static GradientDrawable scrim(boolean top, Context c) {
        int a = 0xD90B0E14;
        int b = 0x000B0E14;
        if (isLight()) {
            a = 0xF2F2F5F9;
            b = 0x00F2F5F9;
        }
        GradientDrawable d = new GradientDrawable(
                top ? GradientDrawable.Orientation.TOP_BOTTOM : GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{a, b});
        return d;
    }

    public static View bgLayer(Context c) {
        View v = new View(c);
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{isLight() ? 0xFFFAFCFE : 0xFF0B0E14,
                        isLight() ? 0xFFE9F0F7 : 0xFF10161F,
                        isLight() ? 0xFFF7FAFD : 0xFF0A0D12});
        d.setGradientType(GradientDrawable.LINEAR_GRADIENT);
        v.setBackground(d);
        return v;
    }

    /* ---------------- 文本与控件 ---------------- */

    public static TextView text(Context c, String s, float size, int color) {
        TextView t = new TextView(c);
        t.setText(s == null ? "" : s);
        t.setTextSize(size * textScale);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.2f);
        t.setIncludeFontPadding(false);
        return t;
    }

    public static TextView bold(Context c, String s, float size, int color) {
        TextView t = text(c, s, size, color);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    /** 小屏友好的选项列表：自绘滚动行，避免系统列表在 240x320 上被裁掉。 */
    public interface OnPick {
        void onPick(int index);
    }

    public static void choose(android.app.Activity a, String title, String[] items, int cur, OnPick cb) {
        final android.app.AlertDialog[] holder = new android.app.AlertDialog[1];
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(a, 6), dp(a, 2), dp(a, 6), dp(a, 2));
        for (int i = 0; i < items.length; i++) {
            TextView row = text(a, items[i], 10, i == cur ? ACCENT : TEXT);
            row.setPadding(dp(a, 8), dp(a, 7), dp(a, 8), dp(a, 7));
            final int idx = i;
            row.setOnClickListener(v -> {
                if (holder[0] != null) holder[0].dismiss();
                cb.onPick(idx);
            });
            box.addView(row);
        }
        android.widget.ScrollView sc = new android.widget.ScrollView(a);
        sc.setVerticalScrollBarEnabled(false);
        sc.addView(box);
        holder[0] = new android.app.AlertDialog.Builder(a)
                .setTitle(title)
                .setView(sc)
                .setNegativeButton("取消", null)
                .create();
        holder[0].show();
    }

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams lp(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    public static TextView chip(Context c, String label) {
        TextView t = text(c, label, 10, SUB);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 9), dp(c, 5), dp(c, 9), dp(c, 5));
        t.setBackground(stroke(0x14FFFFFF, LINE, 9, c));
        t.setSingleLine(true);
        return t;
    }

    public static TextView pill(Context c, String label, boolean selected) {
        TextView t = text(c, label, 11, selected ? Color.WHITE : SUB);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 8), dp(c, 5), dp(c, 8), dp(c, 5));
        pillSet(t, selected);
        return t;
    }

    public static void pillSet(TextView t, boolean selected) {
        if (t == null) return;
        Context c = t.getContext();
        t.setTextColor(selected ? Color.WHITE : SUB);
        if (selected) {
            GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{0xFFFB7299, 0xFFE85E92});
            d.setCornerRadius(dp(c, 11));
            t.setBackground(d);
            t.setTypeface(Typeface.DEFAULT_BOLD);
        } else {
            t.setBackground(glass(c, 11));
            t.setTypeface(Typeface.DEFAULT);
        }
    }

    public static TextView button(Context c, String label) {
        TextView t = text(c, label, 11, TEXT);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 6), dp(c, 7), dp(c, 6), dp(c, 7));
        t.setBackground(glass(c, 10));
        t.setSingleLine(true);
        return t;
    }

    public static TextView accentButton(Context c, String label) {
        TextView t = text(c, label, 11, Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 6), dp(c, 7), dp(c, 6), dp(c, 7));
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFFFB7299, 0xFFE85E92});
        d.setCornerRadius(dp(c, 10));
        t.setBackground(d);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setSingleLine(true);
        return t;
    }

    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(isLight() ? 0x14000000 : 0x1AFFFFFF);
        v.setLayoutParams(lp(LinearLayout.LayoutParams.MATCH_PARENT, dp(c, 1)));
        return v;
    }

    /** 全屏主题下要手动让出的状态栏高度。 */
    public static int statusH(Context c) {
        try {
            int id = c.getResources().getIdentifier("status_bar_height", "dimen", "android");
            if (id > 0) return c.getResources().getDimensionPixelSize(id) + dp(c, 2);
        } catch (Throwable ignored) {
        }
        return dp(c, 24);
    }

    public static int width(Context c) {
        return c.getResources().getDisplayMetrics().widthPixels;
    }

    public static int height(Context c) {
        return c.getResources().getDisplayMetrics().heightPixels;
    }

    /** 屏幕可用宽度（dp），列表按这个宽度算卡片。 */
    public static int availWidth(Context c) {
        return width(c) - dp(c, 16);
    }

    /* ---------------- 通用容器 ---------------- */

    /** 带返回键的顶栏：返回 + 标题 + 右侧自定义区（可空）。 */
    public static LinearLayout topBar(Activity a, String title, View.OnClickListener back,
                                      View right) {
        LinearLayout bar = row(a);
        bar.setPadding(dp(a, 4), dp(a, 4), dp(a, 4), dp(a, 2));
        TextView b = text(a, "‹", 20, TEXT);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(a, 6), 0, dp(a, 8), 0);
        if (back != null) b.setOnClickListener(back);
        bar.addView(b, lp(0, dp(a, 30), 0.01f));
        TextView t = bold(a, title, 12, TEXT);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bar.addView(t, lp(0, dp(a, 30), 1f));
        if (right != null) bar.addView(right, lp(0, dp(a, 30), 0.01f));
        return bar;
    }

    /** 页面根：背景层 + 纵向内容。 */
    public static FrameLayout pageRoot(Activity a) {
        FrameLayout root = new FrameLayout(a);
        root.addView(bgLayer(a), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    public static ViewGroup.MarginLayoutParams margins(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(l, t, r, b);
        return p;
    }

    /* ---------------- 线程与提示 ---------------- */

    public static void toast(Context c, String s) {
        if (c == null || s == null) return;
        Toast.makeText(c.getApplicationContext(), s, Toast.LENGTH_SHORT).show();
    }

    public static void bg(Runnable r) {
        POOL.execute(() -> {
            try {
                r.run();
            } catch (Throwable ignored) {
            }
        });
    }

    public static void ui(Runnable r) {
        MAIN.post(r);
    }

    public static String ellipsis(String s, int n) {
        if (s == null) return "";
        s = s.replace('\n', ' ').trim();
        return s.length() > n ? s.substring(0, n) + "…" : s;
    }

    public static String num(long v) {
        if (v >= 100000000L) return String.format(java.util.Locale.US, "%.1f亿", v / 100000000f);
        if (v >= 10000L) return String.format(java.util.Locale.US, "%.1f万", v / 10000f);
        return String.valueOf(v);
    }

    public static String dur(int seconds) {
        if (seconds <= 0) return "";
        int h = seconds / 3600;
        int m = (seconds % 3600) / 60;
        int s = seconds % 60;
        if (h > 0) return String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s);
        return String.format(java.util.Locale.US, "%02d:%02d", m, s);
    }

    public static String date(long ts) {
        if (ts <= 0) return "";
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.CHINA);
        return f.format(new java.util.Date(ts * 1000L));
    }
}
