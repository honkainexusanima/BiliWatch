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
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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
    private static int scaleVer;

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
        applyAccent(light);
    }

    private static void applyAccent(boolean lightMode) {
        String a = Prefs.get("accent", "0");
        if ("1".equals(a)) {
            ACCENT = lightMode ? 0xFF0288D1 : 0xFF4FC3F7;
            ACCENT2 = lightMode ? 0xFF512DA8 : 0xFF7C4DFF;
        } else if ("2".equals(a)) {
            ACCENT = lightMode ? 0xFF1F8F52 : 0xFF5BD6A0;
            ACCENT2 = lightMode ? 0xFF33691E : 0xFFA5D6A7;
        } else if ("3".equals(a)) {
            ACCENT = lightMode ? 0xFFE65100 : 0xFFFFAB66;
            ACCENT2 = lightMode ? 0xFFBF360C : 0xFFFFD180;
        } else if ("4".equals(a)) {
            ACCENT = lightMode ? 0xFF6D28D9 : 0xFFA78BFA;
            ACCENT2 = lightMode ? 0xFF312E81 : 0xFFC4B5FD;
        } else if ("5".equals(a)) {
            ACCENT = lightMode ? 0xFF0E7490 : 0xFF22D3EE;
            ACCENT2 = lightMode ? 0xFF115E59 : 0xFF67E8F9;
        } else {
            ACCENT = lightMode ? 0xFFD6336C : 0xFFFB7299;
            ACCENT2 = lightMode ? 0xFF0E7490 : 0xFF7DD3FC;
        }
    }

    public static String accentName() {
        switch (Prefs.get("accent", "0")) {
            case "1": return "蓝色";
            case "2": return "绿色";
            case "3": return "橙色";
            case "4": return "紫色";
            case "5": return "青色";
            default: return "粉色";
        }
    }

    /** 手表屏只有 240×320，系统状态栏/导航栏会把内容挤没，统一铺满全屏。 */
    public static void immersive(Context c) {
        if (!(c instanceof android.app.Activity)) return;
        final android.app.Activity a = (android.app.Activity) c;
        try {
            android.view.Window w = a.getWindow();
            w.addFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
            final View decor = w.getDecorView();
            final Runnable hide = () -> {
                try {
                    decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
                } catch (Throwable ignored) {
                }
            };
            hide.run();
            decor.post(hide);   // 窗口 attach 后再设一次，否则会被系统重置
        } catch (Throwable ignored) {
        }
    }

    public static void applyMetrics(Context c) {
        applyTheme(c);
        immersive(c);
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
        scaleVer = Prefs.getInt("scale_ver", 0);
        metricsReady = true;
        if (c instanceof android.app.Activity) applyOrientation((android.app.Activity) c);
    }

    /** 应用默认屏幕方向：全局生效，设置里可改；5/6 交给播放页或系统决定。 */
    public static void applyOrientation(android.app.Activity a) {
        int o = Prefs.getInt("orient", 0);
        int req = -1;
        switch (o) {
            case 0:
            case 5:
                req = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
                break;
            case 1: req = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT; break;
            case 2: req = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE; break;
            case 3: req = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE; break;
            case 4: req = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT; break;
            default: return;   // 跟随应用
        }
        try {
            a.setRequestedOrientation(req);
        } catch (Throwable ignored) {
        }
    }

    private static float clamp(float v) {
        if (Float.isNaN(v) || v <= 0) return 1f;
        return Math.max(0.3f, Math.min(3f, v));
    }

    private static float autoScale(Context c) {
        float wdp = c.getResources().getDisplayMetrics().widthPixels
                / c.getResources().getDisplayMetrics().density;
        float hdp = c.getResources().getDisplayMetrics().heightPixels
                / c.getResources().getDisplayMetrics().density;
        float s = wdp < 300 ? 0.80f : (wdp < 340 ? 0.86f : (wdp < 380 ? 0.93f : 1f));
        // 高度也参与：矮屏（方形/小表）按短边收缩，别把一屏挤成两屏
        float hs = hdp < 280 ? 0.74f : (hdp < 320 ? 0.78f : (hdp < 360 ? 0.86f : 1f));
        s = Math.min(s, hs);
        if (wdp <= 250 || hdp <= 330) s = Math.min(s, 0.78f);
        return s;
    }

    /** 圆屏判定：手动开关优先，屏幕接近正方形（±5%）时自动按圆屏处理。 */
    public static boolean isRoundScreen(Context c) {
        if (Prefs.getBool("round_screen", false)) return true;
        int w = width(c), h = height(c);
        if (w <= 0 || h <= 0) return false;
        return Math.abs(w - h) <= Math.max(w, h) * 0.05f;
    }

    /** 左右安全边距：圆屏让开弧边 + 用户设的横向边距百分比。 */
    public static int sideInset(Context c) {
        int w = width(c);
        int pct = Math.max(0, Math.min(20, Prefs.getInt("pad_h", 0)));
        int extra = Math.round(w * pct / 100f);
        if (isRoundScreen(c)) extra = Math.max(extra, dp(c, 9));
        return extra;
    }

    /** 上下安全边距：圆屏底/顶弧边 + 纵向边距百分比。 */
    public static int vInset(Context c) {
        int h = height(c);
        int pct = Math.max(0, Math.min(20, Prefs.getInt("pad_v", 0)));
        int extra = Math.round(h * pct / 100f);
        if (isRoundScreen(c)) extra = Math.max(extra, Math.round(h * 0.05f));
        return extra;
    }

    public static void setScale(Context c, float ui, float font) {
        Prefs.set("ui_scale", String.valueOf(clamp(ui)));
        Prefs.set("font_scale", String.valueOf(clamp(font)));
        Prefs.setInt("scale_ver", Prefs.getInt("scale_ver", 0) + 1);
        metricsReady = false;
        applyMetrics(c);
    }

    /** 比例被改过、当前页面还是旧尺寸时返回 true，调用方自行 recreate。 */
    public static boolean scaleDirty(Context c) {
        if (!metricsReady) applyMetrics(c);
        return Prefs.getInt("scale_ver", 0) != scaleVer;
    }

    public static float getUiScale(Context c) {
        if (!metricsReady) applyMetrics(c);
        return scale;
    }

    public static float getFontScale(Context c) {
        if (!metricsReady) applyMetrics(c);
        return textScale;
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
        t.setText(Lang.t(s == null ? "" : s));
        t.setTextSize(size * textScale);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.2f);
        t.setIncludeFontPadding(false);
        if (c instanceof android.app.Activity) copyable((android.app.Activity) c, t);
        Font.apply(t);
        return t;
    }

    /** 长按正文弹"选中并复制"面板；按钮类的文字要调 noCopy 去掉。 */
    public static void copyable(final android.app.Activity a, TextView t) {
        if (a == null || t == null) return;
        if (t.isTextSelectable()) return;   // 自己可拉选的文字走系统手势，别再抢长按
        CharSequence cs = t.getText();
        if (cs == null || cs.toString().trim().isEmpty()) return;
        Ui.longPress(t, v -> {
            // 这块文字自己后来又挂了长按（删笔记、改备注等），先让它跑
            if (t.hasOnLongClickListeners() && t.performLongClick()) return true;
            // 外层行/卡片自己带长按动作（菜单、批量选择等）时，长按归外层，别被"复制"截胡
            if (fireAncestorLong(t)) return true;
            Sheet.copyText(a, t.getText());
            return true;
        });
        // 设了长按监听的 TextView 会自己消费按下，导致外层可点击行（列表行、设置项）点文字区域没反应。
        // 这里把短按转交给第一个可点的祖先，长按仍然复制。
        t.setClickable(true);
        t.setOnClickListener(v -> bubbleClick(t));
    }

    /** 长按冲突的仲裁：从当前视图往上找最近一个"有长按动作"的容器，有就交给它。 */
    private static boolean fireAncestorLong(View v) {
        View p = v.getParent() instanceof View ? (View) v.getParent() : null;
        int guard = 0;
        while (p != null && guard++ < 8) {
            View.OnLongClickListener l = LONG.get(p);
            if (l != null) {
                l.onLongClick(p);
                return true;
            }
            if (p.isLongClickable() && p.performLongClick()) return true;
            p = p.getParent() instanceof View ? (View) p.getParent() : null;
        }
        return false;
    }

    /** 让文本可以自己拉选、用系统"复制/全选"菜单；同时撤掉我们的长按复制，免得两套手势打架。 */
    public static void selectable(TextView t) {
        if (t == null) return;
        t.setOnTouchListener(null);
        t.setClickable(false);
        t.setLongClickable(false);
        try {
            t.setTextIsSelectable(true);
        } catch (Throwable ignored) {
        }
    }

    private static void bubbleClick(View v) {
        View p = v.getParent() instanceof View ? (View) v.getParent() : null;
        int guard = 0;
        while (p != null && guard++ < 8) {
            if (p.isClickable()) {
                p.performClick();
                return;
            }
            p = p.getParent() instanceof View ? (View) p.getParent() : null;
        }
    }

    /** 这些文字属于按键/开关，长按不弹复制，更不能挡住外层按钮的点击。 */
    public static void noCopy(TextView t) {
        if (t == null) return;
        t.setOnTouchListener(null);
        t.setClickable(false);
        t.setLongClickable(false);
    }

    /** 读剪贴板第一条文本，读不到返回空串。 */
    public static String clipText(Context c) {
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    c.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null || cm.getPrimaryClip() == null || cm.getPrimaryClip().getItemCount() == 0) return "";
            CharSequence t = cm.getPrimaryClip().getItemAt(0).coerceToText(c);
            return t == null ? "" : t.toString().trim();
        } catch (Throwable t) {
            return "";
        }
    }

    public static void copyToClipboard(android.app.Activity a, String s) {
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    a.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null) throw new IllegalStateException("no clipboard");
            cm.setPrimaryClip(android.content.ClipData.newPlainText("BiliWatch", s));
            toast(a, "已复制");
        } catch (Throwable t) {
            toast(a, "复制失败");
        }
    }

    public static TextView bold(Context c, String s, float size, int color) {
        TextView t = text(c, s, size, color);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        Font.apply(t);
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
        Sheet.list(a, title, items, cur, cb);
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
        t.setPadding(dp(c, 9), dp(c, 6), dp(c, 9), dp(c, 6));
        t.setBackground(stroke(0x14FFFFFF, LINE, 9, c));
        t.setSingleLine(true);
        noCopy(t);
        chipIcon(t, label, SUB);
        return t;
    }

    /** 给 chip/pill 补一个矢量图标：多字按钮 = 图标 + 全称；单字按钮留给纯图标形态。 */
    public static void chipIcon(TextView t, String label, int color) {
        if (t == null) return;
        Context c = t.getContext();
        String k = Icons.keyOf(label);
        if (k != null && label != null && label.length() == 1) {
            // 单字按钮不再拿汉字当图形：换成纯图标，字收进 tag 供重设样式时回读
            t.setTag(label);
            if (t.getText() != null && t.getText().length() > 0) t.setText("");
            t.setCompoundDrawables(Icons.drawable(k, color, dp(c, 12)), null, null, null);
            t.setCompoundDrawablePadding(0);
            t.setPadding(dp(c, 6), t.getPaddingTop(), dp(c, 6), t.getPaddingBottom());
            return;
        }
        if (k == null || label == null) {
            t.setCompoundDrawables(null, null, null, null);
            return;
        }
        t.setCompoundDrawables(Icons.drawable(k, color, dp(c, 9)), null, null, null);
        t.setCompoundDrawablePadding(dp(c, 2));
        int l = Math.max(dp(c, 3), t.getPaddingLeft() - dp(c, 6));
        t.setPadding(l, t.getPaddingTop(), Math.max(dp(c, 5), t.getPaddingRight() - dp(c, 2)),
                t.getPaddingBottom());
    }

    /** 图标 + 文字（小号），用于点赞数这类紧凑行内按钮。 */
    public static TextView iconText(Context c, String glyph, String label, float size, int color) {
        TextView t = text(c, label, size, color);
        t.setCompoundDrawables(Icons.drawable(glyph, color, dp(c, 11)), null, null, null);
        t.setCompoundDrawablePadding(dp(c, 2));
        return t;
    }

    /** 换掉文本后同步图标颜色。 */
    public static void setIconColor(TextView t, String glyph, int color) {
        if (t == null) return;
        t.setCompoundDrawables(Icons.drawable(glyph, color, dp(t.getContext(), 11)),
                null, null, null);
        t.setCompoundDrawablePadding(dp(t.getContext(), 2));
    }

    /** 方形小图标按钮（替代「删」「图」这类单字 chip）。 */
    public static FrameLayout iconChip(Context c, String glyph) {
        return iconChip(c, glyph, SUB);
    }

    /** 指定颜色的方形纯图标按钮。 */
    public static FrameLayout iconChip(Context c, String glyph, int color) {
        FrameLayout box = new FrameLayout(c);
        box.setBackground(stroke(0x14FFFFFF, LINE, 9, c));
        fillIcon(box, glyph, color);
        box.setPadding(dp(c, 6), dp(c, 5), dp(c, 6), dp(c, 5));
        return box;
    }

    public static TextView pill(Context c, String label, boolean selected) {
        TextView t = text(c, label, 11, selected ? Color.WHITE : SUB);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 8), dp(c, 6), dp(c, 8), dp(c, 6));
        pillSet(t, selected);
        chipIcon(t, label, selected ? Color.WHITE : SUB);
        noCopy(t);
        return t;
    }

    public static void pillSet(TextView t, boolean selected) {
        if (t == null) return;
        Context c = t.getContext();
        t.setTextColor(selected ? Color.WHITE : SUB);
        String label = t.getText() == null ? "" : t.getText().toString();
        if (label.isEmpty() && t.getTag() instanceof String) label = (String) t.getTag();
        chipIcon(t, label, selected ? Color.WHITE : SUB);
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
        noCopy(t);
        chipIcon(t, label, TEXT);
        return t;
    }

    public static TextView accentButton(Context c, String label) {
        TextView t = text(c, label, 11, Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 6), dp(c, 7), dp(c, 6), dp(c, 7));
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{ACCENT, ACCENT2});
        d.setCornerRadius(dp(c, 10));
        t.setBackground(d);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setSingleLine(true);
        noCopy(t);
        chipIcon(t, label, Color.WHITE);
        return t;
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
        FrameLayout b = navIcon(a, "back", 24, TEXT);
        if (back != null) b.setOnClickListener(back);
        bar.addView(b, lp(dp(a, 26), dp(a, 32), 0f));
        TextView t = bold(a, title, 12, TEXT);
        t.setOnLongClickListener(v -> {
            android.content.Intent i = new android.content.Intent(a, MainActivity.class);
            i.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP);
            a.startActivity(i);
            return true;
        });
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bar.addView(t, lp(0, dp(a, 32), 1f));
        if (right != null) bar.addView(right, lp(LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(a, 32), 0f));
        return bar;
    }

    /** 纯图标按钮：只画矢量图形，不带文字和外框（返回、关闭这类）。 */
    public static FrameLayout navIcon(Context c, String key, int sizeDp, int color) {
        FrameLayout box = new FrameLayout(c);
        View icon = Icons.view(c, key, color);
        if (icon == null) icon = Icons.generic(c, color);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp));
        ilp.gravity = Gravity.CENTER;
        box.addView(icon, ilp);
        box.setContentDescription(key);
        return box;
    }

    /** 页面根：背景层 + 纵向内容。 */
    public static FrameLayout pageRoot(Activity a) {
        final FrameLayout root = new FrameLayout(a);
        root.addView(bgLayer(a), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        final int side = sideInset(a);
        final int bottomExtra = vInset(a);
        if (android.os.Build.VERSION.SDK_INT >= 20) {
            root.setOnApplyWindowInsetsListener((v, ins) -> {
                int top = ins.getSystemWindowInsetTop();
                int bottom = ins.getSystemWindowInsetBottom() + bottomExtra;
                if (v.getPaddingTop() != top || v.getPaddingBottom() != bottom
                        || v.getPaddingLeft() != side || v.getPaddingRight() != side) {
                    v.setPadding(side, top, side, bottom);
                }
                return ins;
            });
        } else {
            root.setPadding(side, 0, side, bottomExtra);
        }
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
        String text = Lang.t(s);
        Toast.makeText(c.getApplicationContext(), text,
                text.length() > 18 ? Toast.LENGTH_LONG : Toast.LENGTH_SHORT).show();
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


    /** 异常取文案：空消息时用兜底词，避免每处重复三元判断。 */
    public static String msg(Throwable t, String fallback) {
        String m = t == null ? null : t.getMessage();
        return m == null || m.trim().isEmpty() ? fallback : m;
    }

    /** 列表页骨架：顶栏 + 滚动列表，各列表页共用。 */
    public static final class Page {
        public FrameLayout root;
        public LinearLayout body;
        public LinearLayout list;
        public ScrollView scroll;
    }

    /** 统一列表页容器；top/bottom 为列表上下留白（dp）。 */
    public static Page page(Activity a, String title, View right, int top, int bottom) {
        Page g = new Page();
        g.root = pageRoot(a);
        g.body = col(a);
        g.body.setPadding(dp(a, 8), statusH(a), dp(a, 8), 0);
        g.body.addView(topBar(a, title, v -> a.finish(), right));
        g.scroll = scrollView(a);
        g.scroll.setVerticalScrollBarEnabled(false);
        g.scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        g.list = col(a);
        g.list.setPadding(0, dp(a, top), 0, dp(a, bottom));
        g.scroll.addView(g.list, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        g.body.addView(g.scroll, lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        g.root.addView(g.body, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return g;
    }

    /** 最近的滚动容器当前偏移；没有就返回 -1。长按时用它判断列表有没有在动。 */
    private static int scrollOffset(View v) {
        View p = v;
        while (p != null) {
            if (p instanceof ScrollView) return ((ScrollView) p).getScrollY();
            if (p instanceof android.widget.HorizontalScrollView) {
                return ((android.widget.HorizontalScrollView) p).getScrollX();
            }
            android.view.ViewParent up = p.getParent();
            p = up instanceof View ? (View) up : null;
        }
        return -1;
    }

    /** 滚动容器：位移超过半格即接管手势，子项待触发的长按随之取消，滑动不会误触复制菜单。 */
    public static final class VScroll extends ScrollView {
        private float downY;
        private final int guard;

        public VScroll(Context c) {
            super(c);
            guard = Math.max(3, android.view.ViewConfiguration.get(c).getScaledTouchSlop() / 2);
            setVerticalScrollBarEnabled(false);
            setOverScrollMode(View.OVER_SCROLL_NEVER);
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                downY = e.getY();
            } else if (a == MotionEvent.ACTION_MOVE && Math.abs(e.getY() - downY) > guard) {
                return true;
            }
            return super.onInterceptTouchEvent(e);
        }
    }

    public static ScrollView scrollView(Context c) {
        return new VScroll(c);
    }

    private static final java.util.WeakHashMap<View, View.OnLongClickListener> LONG =
            new java.util.WeakHashMap<>();

    /** 长按：静止系统长按时长（约 500ms）、位移不超 6dp、父容器没有滚动才触发；任一条件破坏即取消。 */
    public static void longPress(final View v, final View.OnLongClickListener l) {
        if (v == null) return;
        if (l == null) {
            LONG.remove(v);
        } else {
            LONG.put(v, l);
        }
        final Handler h = new Handler(Looper.getMainLooper());
        final float[] x0 = new float[1];
        final float[] y0 = new float[1];
        final boolean[] fired = new boolean[1];
        final boolean[] moved = new boolean[1];
        final int[] scroll0 = new int[1];
        final Runnable[] task = new Runnable[1];
        final int slop = dp(v.getContext(), 6);
        v.setOnTouchListener((view, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    x0[0] = e.getX();
                    y0[0] = e.getY();
                    fired[0] = false;
                    moved[0] = false;
                    scroll0[0] = scrollOffset(view);
                    task[0] = () -> {
                        if (moved[0] || !view.isPressed() || scrollOffset(view) != scroll0[0]) return;
                        fired[0] = true;
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                        if (l != null) l.onLongClick(view);
                    };
                    h.postDelayed(task[0], Math.max(450,
                            android.view.ViewConfiguration.getLongPressTimeout()));
                    view.setPressed(true);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (!moved[0] && Math.abs(e.getX() - x0[0]) + Math.abs(e.getY() - y0[0]) > slop) {
                        moved[0] = true;
                        h.removeCallbacks(task[0]);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    h.removeCallbacks(task[0]);
                    view.setPressed(false);
                    if (e.getActionMasked() == MotionEvent.ACTION_UP && !fired[0] && !moved[0]) {
                        view.performClick();
                    }
                    return true;
                default:
                    return false;
            }
        });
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
        return dateMs(ts * 1000L);
    }

    /** 毫秒时间戳（File.lastModified 这类）直接格式化，别先乘 1000。 */
    public static String dateMs(long ms) {
        if (ms <= 0) return "";
        // 误把秒当毫秒传进来时自动纠正，避免显示成 5 万年以后
        if (ms < 100000000000L) ms *= 1000L;
        try {
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.CHINA);
            return f.format(new java.util.Date(ms));
        } catch (Throwable t) {
            return "";
        }
    }

    /** 圆形图标磁贴：上圆图标 + 下文字，两列排布用。 */
    public static View tile(Context c, String glyph, String label, View.OnClickListener click) {
        LinearLayout box = col(c);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(0, dp(c, 2), 0, dp(c, 2));
        int d = dp(c, 46);
        FrameLayout plate = new FrameLayout(c);
        android.graphics.drawable.GradientDrawable base =
                new android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                        isLight() ? new int[]{0xFFFFFFFF, 0xFFEDF3FA}
                                : new int[]{0x26FFFFFF, 0x0CFFFFFF});
        base.setCornerRadius(dp(c, 12));
        base.setStroke(dp(c, 1), isLight() ? 0x14000000 : 0x33FFFFFF);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            android.graphics.drawable.GradientDrawable mask =
                    new android.graphics.drawable.GradientDrawable();
            mask.setCornerRadius(dp(c, 12));
            mask.setColor(0xFFFFFFFF);
            plate.setBackground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(
                            isLight() ? 0x22475569 : 0x40FFFFFF), base, mask));
        } else {
            plate.setBackground(base);
        }
        View icon = Icons.view(c, glyph, ACCENT);
        if (icon == null) icon = Icons.generic(c, ACCENT);
        int is = dp(c, 21);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(is, is);
        ilp.gravity = Gravity.CENTER;
        plate.addView(icon, ilp);
        box.addView(plate, new LinearLayout.LayoutParams(d, d));
        TextView t = new TextView(c);
        t.setText(Lang.t(label));
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(c, 8f));
        t.setTextColor(TEXT);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, 3);
        box.addView(t, lp);
        box.setOnClickListener(click);
        return box;
    }

    /** 字节数转 B/KB/MB 文本。 */
    public static String sizeText(long bytes) {
        if (bytes <= 0) return "0 B";
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024L * 1024) return String.format(java.util.Locale.US, "%.0f KB", bytes / 1024f);
        if (bytes < 1024L * 1024 * 1024) return String.format(java.util.Locale.US, "%.1f MB", bytes / 1048576f);
        return String.format(java.util.Locale.US, "%.2f GB", bytes / 1073741824f);
    }

    /** 圆形/圆角图标按钮外壳：优先矢量图标，未收录字样回落文字。 */
    public static FrameLayout iconBox(Context c, String glyph, int radiusDp, int color) {
        FrameLayout box = new FrameLayout(c);
        box.setBackground(stroke(0x22FFFFFF, 0x44FFFFFF, radiusDp, c));
        fillIcon(box, glyph, color);
        return box;
    }

    /** 替换图标盒里的图形（用于开/关状态切换，避免中文单字来回变）。 */
    public static void fillIcon(FrameLayout box, String glyph, int color) {
        box.removeAllViews();
        View icon = Icons.view(box.getContext(), glyph, color);
        if (icon == null) icon = Icons.generic(box.getContext(), color);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(
                dp(box.getContext(), 17), dp(box.getContext(), 17));
        ilp.gravity = Gravity.CENTER;
        box.addView(icon, ilp);
    }

    /** 关闭态图标淡化表示。 */
    public static void setIconAlpha(FrameLayout box, float a) {
        for (int i = 0; i < box.getChildCount(); i++) box.getChildAt(i).setAlpha(a);
    }

    /** 行式条目：左侧小图标块 + 标题副标题 + 右箭头。 */
    public static View actionRow(Context c, String glyph, String title, String sub,
                                 View.OnClickListener click) {
        LinearLayout row = row(c);
        row.setBackground(glass(c, 12));
        row.setPadding(dp(c, 7), dp(c, 6), dp(c, 7), dp(c, 6));
        row.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout iconBox = new FrameLayout(c);
        iconBox.setBackground(stroke(0x10FFFFFF, 0x26FFFFFF, 7, c));
        View icon = Icons.view(c, glyph, ACCENT);
        if (icon == null) icon = Icons.generic(c, ACCENT);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(dp(c, 15), dp(c, 15));
        ilp.gravity = Gravity.CENTER;
        iconBox.addView(icon, ilp);
        row.addView(iconBox, new LinearLayout.LayoutParams(dp(c, 24), dp(c, 24)));
        LinearLayout col = col(c);
        col.setPadding(dp(c, 7), 0, 0, 0);
        col.addView(bold(c, title, 10f, TEXT));
        if (sub != null && !sub.isEmpty()) {
            TextView s = text(c, sub, 8f, SUB);
            s.setPadding(0, dp(c, 1), 0, 0);
            col.addView(s);
        }
        row.addView(col, lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        View arrow = Icons.view(c, "next", SUB);
        if (arrow == null) arrow = text(c, "›", 12f, SUB);
        row.addView(arrow, new LinearLayout.LayoutParams(dp(c, 12), dp(c, 12)));
        row.setOnClickListener(click);
        return row;
    }

    /** 两列磁贴行，左空格用 null 补。 */
    /** 单格磁贴：占左半边，右半边留白，避免最后一行突然铺满。 */
    /** 倍速文本：8.00→8、1.50→1.5、0.05→0.05，统一带 ×。 */
    public static String speedText(float v) {
        String t = String.format(java.util.Locale.US, "%.2f", v);
        if (t.endsWith(".00")) t = t.substring(0, t.length() - 3);
        else if (t.endsWith("0")) t = t.substring(0, t.length() - 1);
        return t + "×";
    }

    /** 读回已存的倍速并夹在 0.01–8 之间，坏数据回落 1。 */
    public static float readSpeed() {
        float v = 1f;
        try {
            v = Float.parseFloat(Prefs.get("speed", "1.0"));
        } catch (Throwable ignored) {
        }
        if (!(v >= 0.01f && v <= 8f)) v = 1f;
        return v;
    }

    public static View tileGrid(Context c, View one) {
        LinearLayout row = row(c);
        row.setPadding(0, dp(c, 2), 0, dp(c, 2));
        row.addView(one, lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        View blank = new View(c);
        row.addView(blank, lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        return row;
    }

    public static View tileGrid(Context c, View left, View right) {
        LinearLayout row = row(c);
        row.setPadding(0, dp(c, 2), 0, dp(c, 2));
        LinearLayout.LayoutParams lp = lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        lp.setMargins(0, 0, dp(c, 4), 0);
        if (left != null) row.addView(left, lp);
        else row.addView(new View(c), lp);
        LinearLayout.LayoutParams rp = lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        rp.setMargins(dp(c, 4), 0, 0, 0);
        if (right != null) row.addView(right, rp);
        else row.addView(new View(c), rp);
        return row;
    }
}
