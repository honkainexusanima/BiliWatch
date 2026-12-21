package com.bili.watch;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

import java.util.HashMap;
import java.util.Map;

/** 自绘矢量图标：用线条画出可辨识图形，替掉磁贴与设置行里当图标用的汉字。 */
public final class Icons {
    private Icons() {
    }

    /** 图标包 assets/icons/*.webp 的对应表：用户提供的 icons.zip 是唯一图标来源。 */
    private static final Map<String, String> PACK = new HashMap<>();
    private static final Map<String, Bitmap> BITMAPS = new HashMap<>();
    private static AssetManager assets;

    /** 在 Application 启动时调用；assets 为空时自动退回旧的自绘图。 */
    public static void init(Context c) {
        if (c == null) return;
        assets = c.getAssets();
        BITMAPS.clear();
    }

    private static final HashMap<String, String> MAP = new HashMap<>();

    static {
        PACK.put("home", "nav_home");
        PACK.put("spark", "nav_dynamic");
        PACK.put("chat", "comment");
        PACK.put("comment", "comment");
        PACK.put("bell", "nav_message");
        PACK.put("user", "nav_me");
        PACK.put("heart", "like");
        PACK.put("good", "good");
        PACK.put("bad", "bad");
        PACK.put("share", "share");
        PACK.put("search", "search");
        PACK.put("gear", "settings");
        PACK.put("headphone", "audio");
        PACK.put("play", "play");
        PACK.put("pause", "pause");
        PACK.put("next", "next");
        PACK.put("prev", "prev");
        PACK.put("rew", "rew");
        PACK.put("fwd", "fwd");
        PACK.put("screen", "full");
        PACK.put("speed", "speed");
        PACK.put("subtitle", "subtitle");
        PACK.put("check", "check");
        PACK.put("back", "back");
        PACK.put("close", "close");
        PACK.put("clock", "clock");
        PACK.put("star", "star");
        PACK.put("more", "more");
        PACK.put("menu", "more");
        PACK.put("ban", "block");
        PACK.put("refresh", "refresh");
        PACK.put("qr", "scan");
                PACK.put("scan", "scan");
        PACK.put("fire", "fire");
        PACK.put("pen", "pen");
        PACK.put("trash", "trash");
        MAP.put("首", "home");
        MAP.put("热", "fire");
        MAP.put("榜", "chart");
        MAP.put("搜", "search");
        MAP.put("动", "spark");
        MAP.put("注", "follow");
        MAP.put("番", "calendar");
        MAP.put("播", "broadcast");
        MAP.put("必", "star");
        MAP.put("短", "film");
        MAP.put("聊", "chat");
        MAP.put("组", "people");
        MAP.put("史", "clock");
        MAP.put("迟", "clock");
        MAP.put("藏", "bookmark");
        MAP.put("追", "heart");
        MAP.put("关", "user");
        MAP.put("粉", "people");
        MAP.put("我", "user");
        MAP.put("创", "pen");
        MAP.put("存", "download");
                MAP.put("览", "eye");
        MAP.put("设", "gear");
        MAP.put("账", "card");
        MAP.put("崩", "warn");
        MAP.put("评", "chat");
        MAP.put("详", "info");
        MAP.put("每", "star");
        MAP.put("册", "bookmark");
        MAP.put("于", "info");
        MAP.put("默", "eye");
        MAP.put("跳", "clock");
        MAP.put("弹", "chat");
        MAP.put("界", "grid");
        MAP.put("字", "font");
        MAP.put("圆", "grid");
        MAP.put("主", "palette");
        MAP.put("隐", "lock");
        MAP.put("网", "broadcast");
        MAP.put("版", "info");
        MAP.put("检", "refresh");
        MAP.put("参", "link");
        MAP.put("清", "trash");
        MAP.put("扫", "qr");
        MAP.put("验", "check");
        MAP.put("显", "grid");
        MAP.put("链", "link");
        MAP.put("听", "headphone");
        MAP.put("音", "headphone");
        MAP.put("画", "picture");
        MAP.put("镜", "mirror");
        MAP.put("发", "send");
        MAP.put("列", "list");
        MAP.put("币", "coin");
                MAP.put("黑", "ban");
        MAP.put("删", "trash");
        MAP.put("图", "picture");
        MAP.put("资", "user");
        MAP.put("直", "broadcast");
        MAP.put("报", "warn");
        MAP.put("排", "chart");
        MAP.put("区", "list");
        MAP.put("签", "sign");
        MAP.put("锁", "lock");
                MAP.put("AB", "ab");
        MAP.put("退", "exit");
        MAP.put("省", "moon");
        MAP.put("速", "speed");
        MAP.put("屏", "screen");
        MAP.put("码", "code");
        // 播放页侧栏：每个按钮给一个真正独立的图形，别再落到同一个兜底图标
        MAP.put("P", "list");
        MAP.put("章", "chap");
        MAP.put("定", "clock");
        MAP.put("满", "picture");
        MAP.put("稍", "calendar");
        MAP.put("赞", "heart");
        MAP.put("投", "screen");
        MAP.put("向", "refresh");
        MAP.put("＋", "plus");
        MAP.put("－", "minus");
        MAP.put("笔", "pen");
        MAP.put("截", "picture");
        MAP.put("◀P", "prev");
        MAP.put("P▶", "next");
        // 单字按钮也要有真图形：补齐还在当图标用的几个字
        MAP.put("刷", "refresh");
        MAP.put("选", "check");
        MAP.put("体", "font");
        MAP.put("回", "back");
        MAP.put("大", "font");
        MAP.put("自", "idcard");
        MAP.put("‹", "back");
        MAP.put("⋯", "more");
    }

    /** 按钮文案 -> 图标（整串优先，其次取首字）。 */
    private static final HashMap<String, String> LABEL = new HashMap<>();

    static {
        String[][] m = {
                {"按热度", "chart"}, {"按时间", "clock"}, {"只看UP", "user"}, {"只在UP", "user"},
                {"只看UP主", "user"}, {"标准", "list"}, {"精简", "grid"},
                {"写评论", "pen"}, {"刷新", "refresh"}, {"重载", "refresh"}, {"重试", "refresh"},
                {"标准", "list"}, {"精简", "grid"}, {"清空", "trash"}, {"清除", "trash"},
                {"清理", "trash"}, {"删除", "trash"}, {"移除", "trash"}, {"新建", "pen"},
                {"表情", "chat"}, {"图片/动图", "picture"}, {"加图", "picture"},
                {"播放", "play"}, {"播放全部", "play"}, {"加载更多", "refresh"},
                {"加载更多评论", "refresh"}, {"加载更多投稿", "refresh"},
                {"收藏…", "bookmark"}, {"保存", "download"}, {"下载", "download"},
                {"分享", "send"}, {"转发", "send"}, {"举报", "warn"},
                {"关注", "follow"}, {"已关注", "check"}, {"取关", "close"},
                {"扫一扫", "qr"}, {"退出", "exit"}, {"搜索", "search"}, {"搜", "search"},
                {"设置", "gear"}, {"管理", "sliders"}, {"更改", "pen"}, {"复制", "link"},
                {"复制全文", "copy"}, {"复制链接", "link"}, {"复制原文链接", "link"},
                {"从剪贴板粘贴", "clip"}, {"空间", "home"}, {"人气", "fire"},
                {"抽奖", "gift"}, {"预约", "clock"}, {"发弹幕", "send"},
                {"互动", "chat"}, {"取消", "close"}, {"折叠", "list"}, {"展开", "list"},
                {"a", "font"},
                {"点赞", "heart"}, {"已赞", "heart"}, {"已点赞", "heart"},
                {"投币", "coin"}, {"已投币", "coin"}, {"收藏", "bookmark"}, {"已收藏", "bookmark"},
                {"稍后再看", "clock"}, {"三连", "star"}, {"UP主页", "user"},
                {"TA 动态", "spark"}, {"发动态", "spark"}, {"空间", "home"},
                {"历史", "clock"}, {"关注分组", "people"}, {"黑名单", "ban"},
                {"我的关注", "follow"}, {"粉丝", "people"}, {"消息", "chat"},
                {"导入", "download"}, {"添加", "pen"}, {"导入本地视频", "download"},
                {"返回", "back"}, {"登录", "user"}, {"退出登录", "exit"}, {"切换账号", "card"},
        };
        for (String[] e : m) LABEL.put(e[0], e[1]);
    }

    /** 按文案推断图标 key；推断不出返回 null（就不加图标）。 */
    public static String keyOf(String text) {
        if (text == null || text.isEmpty()) return null;
        String k = LABEL.get(text);
        if (k != null && has(k)) return k;
        if (text.length() > 1 && Character.isDigit(text.charAt(1))) return null;
        String first = text.substring(0, 1);
        k = MAP.get(first);
        if (k != null) return k;
        if (text.length() <= 3 && KEYS.contains(text)) return text;
        return null;
    }

    /** 从 assets/icons 取图并按目标像素缩放；同一尺寸复用同一张，避免列表反复解码。 */
    private static Bitmap packed(String key, int px) {
        String name = PACK.get(key);
        if (name == null || assets == null) return null;
        String cacheKey = name + "@" + px;
        Bitmap hit = BITMAPS.get(cacheKey);
        if (hit != null) return hit;
        try {
            java.io.InputStream in = assets.open("icons/" + name + ".webp");
            Bitmap raw = BitmapFactory.decodeStream(in);
            in.close();
            if (raw == null) return null;
            Bitmap scaled = raw.getWidth() == px && raw.getHeight() == px
                    ? raw : Bitmap.createScaledBitmap(raw, px, px, true);
            if (scaled != raw) raw.recycle();
            BITMAPS.put(cacheKey, scaled);
            return scaled;
        } catch (Throwable t) {
            return null;
        }
    }

    /** 可缩放的矢量 Drawable，供 TextView 的 compoundDrawable 用。 */
    public static android.graphics.drawable.Drawable drawable(
            final String glyph, final int color, final int sizePx) {
        final String key = MAP.containsKey(glyph) ? MAP.get(glyph)
                : (KEYS.contains(glyph) ? glyph : "sliders");
        final Bitmap bmp = packed(key, Math.max(1, sizePx));
        if (bmp != null) {
            android.graphics.drawable.BitmapDrawable bd =
                    new android.graphics.drawable.BitmapDrawable(
                            App.get() == null ? null : App.get().getResources(), bmp);
            bd.setColorFilter(color, android.graphics.PorterDuff.Mode.SRC_IN);
            return bd;
        }
        return new android.graphics.drawable.Drawable() {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            private int alpha = 255;

            @Override
            public void draw(Canvas cv) {
                android.graphics.Rect b = getBounds();
                float w = b.width(), h = b.height();
                float s = Math.min(w, h) / 24f;
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeJoin(Paint.Join.ROUND);
                p.setStrokeWidth(1.7f);
                p.setColor((color & 0x00FFFFFF) | (alpha << 24));
                cv.save();
                cv.translate(b.left + (w - 24 * s) / 2f, b.top + (h - 24 * s) / 2f);
                cv.scale(s, s);
                drawIcon(cv, key, p);
                cv.restore();
            }

            @Override
            public void setAlpha(int a) {
                alpha = a;
            }

            @Override
            public void setColorFilter(android.graphics.ColorFilter cf) {
            }

            @Override
            public int getOpacity() {
                return android.graphics.PixelFormat.TRANSLUCENT;
            }

            @Override
            public int getIntrinsicWidth() {
                return sizePx;
            }

            @Override
            public int getIntrinsicHeight() {
                return sizePx;
            }
        };
    }

    /** 已收录的图形 key（MAP 之外也允许直接按 key 取名）。 */
    private static final java.util.HashSet<String> KEYS = new java.util.HashSet<>();

    static {
        String[] keys = {"home", "fire", "chart", "search", "spark", "follow", "calendar",
                "broadcast", "star", "film", "chat", "people", "clock", "bookmark", "heart",
                "user", "pen", "download", "moon", "eye", "gear", "info", "lock",
                "palette", "grid", "font", "trash", "link", "refresh", "qr", "warn", "card",
                "check", "headphone", "picture", "mirror", "send", "list", "coin", "chap",
                "ban", "sign", "ab", "exit", "sliders", "speed", "screen",
                "code", "server", "bell", "back", "close", "play", "pause",
                "copy", "clip", "gift", "plus", "minus", "prev", "next",
                "comment", "good", "bad", "share", "more", "menu", "rew", "fwd", "subtitle", "scan",
                "book", "note", "crown", "video", "wrench", "idcard", "users", "queue", "signal", "globe", "layers"};

        for (String k : keys) KEYS.add(k);
    }

    public static boolean has(String glyph) {
        if (glyph == null) return false;
        return MAP.containsKey(glyph) || KEYS.contains(glyph);
    }

    /** 通用图标（未收录内容时兜底，避免再拿汉字当图形）。 */
    public static View generic(Context c, int color) {
        return view(c, "sliders", color);
    }

    /** 24dp 方块内绘制，未收录的字返回 null。 */
    public static View view(Context c, String glyph, int color) {
        if (glyph == null) return null;
        String key = MAP.containsKey(glyph) ? MAP.get(glyph)
                : (KEYS.contains(glyph) ? glyph : null);
        if (key == null) return null;
        Icon v = new Icon(c, key);
        v.color = color;
        return v;
    }

    public static class Icon extends View {
        private final String key;
        private int color = Ui.ACCENT;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Icon(Context c, String key) {
            super(c);
            this.key = key;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override
        protected void onDraw(Canvas cv) {
            float w = getWidth();
            float h = getHeight();
            float s = Math.min(w, h) / 24f;
            cv.save();
            cv.translate((w - 24 * s) / 2f, (h - 24 * s) / 2f);
            cv.scale(s, s);
            p.setColor(color);
            p.setStrokeWidth(1.7f);
            drawIcon(cv, key, p);
            cv.restore();
        }
    }

    private static void drawIcon(Canvas cv, String k, Paint p) {
        Path path = new Path();
        switch (k) {
            case "home":
                path.moveTo(3.6f, 11f);
                path.lineTo(12f, 4.4f);
                path.lineTo(20.4f, 11f);
                cv.drawPath(path, p);
                path.reset();
                path.moveTo(6.4f, 11f);
                path.lineTo(6.4f, 20f);
                path.lineTo(17.6f, 20f);
                path.lineTo(17.6f, 11f);
                cv.drawPath(path, p);
                break;
            case "fire":
                path.moveTo(12f, 20.6f);
                path.quadTo(6.4f, 17f, 8.2f, 11.4f);
                path.quadTo(9.2f, 8.2f, 11.4f, 6f);
                path.quadTo(11.2f, 9.6f, 13.2f, 11f);
                path.quadTo(16.4f, 12.6f, 15.6f, 16f);
                path.quadTo(15.2f, 20.6f, 12f, 20.6f);
                cv.drawPath(path, p);
                path.reset();
                path.moveTo(12f, 18.6f);
                path.quadTo(9.8f, 16.4f, 11.4f, 13.4f);
                path.quadTo(13f, 15.6f, 12f, 18.6f);
                cv.drawPath(path, p);
                break;
            case "chart":
                cv.drawLine(5.6f, 20f, 5.6f, 13.4f, p);
                cv.drawLine(12f, 20f, 12f, 8.4f, p);
                cv.drawLine(18.4f, 20f, 18.4f, 5.4f, p);
                break;
            case "search":
                cv.drawCircle(10.4f, 10.4f, 5.4f, p);
                cv.drawLine(14.4f, 14.4f, 20f, 20f, p);
                break;
            case "spark":
                path.moveTo(13.4f, 3.2f);
                path.lineTo(6.6f, 13.6f);
                path.lineTo(11.4f, 13.6f);
                path.lineTo(10.4f, 21f);
                path.lineTo(18f, 10.4f);
                path.lineTo(12.8f, 10.4f);
                path.close();
                cv.drawPath(path, p);
                break;
            case "follow":
                cv.drawCircle(9.6f, 8.6f, 3.6f, p);
                path.moveTo(3.6f, 19.8f);
                path.quadTo(4f, 13.6f, 9.6f, 13.6f);
                path.quadTo(15.2f, 13.6f, 15.6f, 19.8f);
                cv.drawPath(path, p);
                cv.drawLine(19.2f, 6.6f, 19.2f, 12.2f, p);
                cv.drawLine(16.4f, 9.4f, 22f, 9.4f, p);
                break;
            case "calendar":
                path.addRoundRect(new RectF(4f, 6.6f, 20f, 20.4f), 2f, 2f, Path.Direction.CW);
                cv.drawPath(path, p);
                cv.drawLine(4f, 10.8f, 20f, 10.8f, p);
                cv.drawLine(8.2f, 3.6f, 8.2f, 6.8f, p);
                cv.drawLine(15.8f, 3.6f, 15.8f, 6.8f, p);
                break;
            case "broadcast":
                cv.drawCircle(12f, 12f, 2.4f, p);
                cv.drawArc(new RectF(5.4f, 5.4f, 18.6f, 18.6f), 135f, 90f, false, p);
                cv.drawArc(new RectF(5.4f, 5.4f, 18.6f, 18.6f), -45f, 90f, false, p);
                cv.drawArc(new RectF(1.8f, 1.8f, 22.2f, 22.2f), 150f, 60f, false, p);
                cv.drawArc(new RectF(1.8f, 1.8f, 22.2f, 22.2f), -30f, 60f, false, p);
                break;
            case "star":
                for (int i = 0; i < 10; i++) {
                    double a = -Math.PI / 2 + i * Math.PI / 5;
                    float r = (i % 2 == 0) ? 8.4f : 3.6f;
                    float x = 12 + r * (float) Math.cos(a);
                    float y = 12 + r * (float) Math.sin(a);
                    if (i == 0) path.moveTo(x, y);
                    else path.lineTo(x, y);
                }
                path.close();
                cv.drawPath(path, p);
                break;
            case "film":
                path.addRoundRect(new RectF(3.6f, 5.6f, 20.4f, 18.4f), 2.4f, 2.4f,
                        Path.Direction.CW);
                cv.drawPath(path, p);
                path.reset();
                path.moveTo(10.2f, 9f);
                path.lineTo(15f, 12f);
                path.lineTo(10.2f, 15f);
                path.close();
                cv.drawPath(path, p);
                break;
            case "chat":
                path.addRoundRect(new RectF(3.6f, 4.6f, 20.4f, 16.6f), 3.4f, 3.4f,
                        Path.Direction.CW);
                cv.drawPath(path, p);
                path.reset();
                path.moveTo(8f, 16.4f);
                path.lineTo(8.4f, 21f);
                path.lineTo(13.4f, 16.4f);
                cv.drawPath(path, p);
                break;
            case "people":
                cv.drawCircle(8.6f, 8.4f, 3.4f, p);
                path.moveTo(3f, 19.6f);
                path.quadTo(3.4f, 13.6f, 8.6f, 13.6f);
                path.quadTo(13.8f, 13.6f, 14.2f, 19.6f);
                cv.drawPath(path, p);
                cv.drawCircle(16.6f, 9.6f, 2.8f, p);
                path.reset();
                path.moveTo(16.2f, 14.4f);
                path.quadTo(20.8f, 15f, 20.8f, 19.6f);
                cv.drawPath(path, p);
                break;
            case "clock":
                cv.drawCircle(12f, 12f, 8.2f, p);
                cv.drawLine(12f, 12f, 12f, 7.2f, p);
                cv.drawLine(12f, 12f, 16f, 13.8f, p);
                break;
            case "bookmark":
                path.moveTo(6.8f, 3.6f);
                path.lineTo(17.2f, 3.6f);
                path.lineTo(17.2f, 20.6f);
                path.lineTo(12f, 16.4f);
                path.lineTo(6.8f, 20.6f);
                path.close();
                cv.drawPath(path, p);
                break;
            case "heart":
                path.moveTo(12f, 20.4f);
                path.quadTo(3.2f, 13.6f, 7.2f, 7.8f);
                path.quadTo(10f, 4.4f, 12f, 8f);
                path.quadTo(14f, 4.4f, 16.8f, 7.8f);
                path.quadTo(20.8f, 13.6f, 12f, 20.4f);
                cv.drawPath(path, p);
                break;
            case "user":
                cv.drawCircle(12f, 8.6f, 3.8f, p);
                path.moveTo(4.6f, 20.4f);
                path.quadTo(5f, 13.8f, 12f, 13.8f);
                path.quadTo(19f, 13.8f, 19.4f, 20.4f);
                cv.drawPath(path, p);
                break;
            case "pen":
                path.moveTo(4.6f, 19.4f);
                path.lineTo(6.6f, 13.4f);
                path.lineTo(15.4f, 4.6f);
                path.lineTo(19.4f, 8.6f);
                path.lineTo(10.6f, 17.4f);
                path.close();
                cv.drawPath(path, p);
                break;
            case "download":
                cv.drawLine(12f, 4f, 12f, 15f, p);
                path.moveTo(8.4f, 11.4f);
                path.lineTo(12f, 15f);
                path.lineTo(15.6f, 11.4f);
                cv.drawPath(path, p);
                cv.drawLine(5f, 19.6f, 19f, 19.6f, p);
                break;
            case "moon":
                path.moveTo(15f, 3.6f);
                path.quadTo(3.4f, 7.6f, 9f, 20.4f);
                path.quadTo(16.6f, 17.6f, 15f, 3.6f);
                cv.drawPath(path, p);
                break;
            case "eye":
                path.moveTo(2.8f, 12f);
                path.quadTo(12f, 4.2f, 21.2f, 12f);
                path.quadTo(12f, 19.8f, 2.8f, 12f);
                cv.drawPath(path, p);
                cv.drawCircle(12f, 12f, 2.6f, p);
                break;
            case "gear":
                cv.drawLine(3f, 7f, 21f, 7f, p);
                cv.drawCircle(8f, 7f, 1.9f, p);
                cv.drawLine(3f, 12f, 21f, 12f, p);
                cv.drawCircle(14.6f, 12f, 1.9f, p);
                cv.drawLine(3f, 17f, 21f, 17f, p);
                cv.drawCircle(10f, 17f, 1.9f, p);
                break;
            case "info":
                cv.drawCircle(12f, 12f, 8.2f, p);
                cv.drawLine(12f, 11f, 12f, 17f, p);
                cv.drawCircle(12f, 7.4f, 1.1f, p);
                break;
            case "lock":
                path.addRoundRect(new RectF(5f, 10.4f, 19f, 20.6f), 2f, 2f,
                        Path.Direction.CW);
                cv.drawPath(path, p);
                cv.drawArc(new RectF(7.6f, 4.2f, 16.4f, 13f), 180f, 180f, false, p);
                break;
            case "palette":
                cv.drawCircle(12f, 12f, 8.4f, p);
                cv.drawCircle(8.6f, 8.6f, 1.2f, p);
                cv.drawCircle(15.4f, 8.6f, 1.2f, p);
                cv.drawCircle(7.6f, 14.4f, 1.2f, p);
                break;
            case "grid":
                path.addRect(new RectF(4f, 4f, 10.6f, 10.6f), Path.Direction.CW);
                path.addRect(new RectF(13.4f, 4f, 20f, 10.6f), Path.Direction.CW);
                path.addRect(new RectF(4f, 13.4f, 10.6f, 20f), Path.Direction.CW);
                path.addRect(new RectF(13.4f, 13.4f, 20f, 20f), Path.Direction.CW);
                cv.drawPath(path, p);
                break;
            case "font":
                path.moveTo(6.4f, 19.6f);
                path.lineTo(12f, 4.4f);
                path.lineTo(17.6f, 19.6f);
                cv.drawPath(path, p);
                cv.drawLine(8.8f, 14.4f, 15.2f, 14.4f, p);
                break;
            case "trash":
                path.addRoundRect(new RectF(6.2f, 7.4f, 17.8f, 20.6f), 1.6f, 1.6f,
                        Path.Direction.CW);
                cv.drawPath(path, p);
                cv.drawLine(4f, 7.4f, 20f, 7.4f, p);
                cv.drawLine(9.4f, 4.4f, 14.6f, 4.4f, p);
                break;
            case "layers":
                path.moveTo(12f, 3.6f);
                path.lineTo(20.4f, 8.2f);
                path.lineTo(12f, 12.8f);
                path.lineTo(3.6f, 8.2f);
                path.close();
                cv.drawPath(path, p);
                path.reset();
                path.moveTo(3.6f, 12.4f);
                path.lineTo(12f, 17f);
                path.lineTo(20.4f, 12.4f);
                cv.drawPath(path, p);
                path.reset();
                path.moveTo(3.6f, 16.2f);
                path.lineTo(12f, 20.8f);
                path.lineTo(20.4f, 16.2f);
                cv.drawPath(path, p);
                break;
            case "globe":
                cv.drawCircle(12f, 12f, 8.2f, p);
                cv.drawOval(new RectF(7.4f, 3.8f, 16.6f, 20.2f), p);
                cv.drawLine(3.8f, 12f, 20.2f, 12f, p);
                cv.drawLine(5.2f, 7.6f, 18.8f, 7.6f, p);
                cv.drawLine(5.2f, 16.4f, 18.8f, 16.4f, p);
                break;
            case "link":
                cv.drawArc(new RectF(3.4f, 8f, 13.4f, 16f), 40f, 220f, false, p);
                cv.drawArc(new RectF(10.6f, 8f, 20.6f, 16f), 220f, 220f, false, p);
                break;
            case "refresh":
                cv.drawArc(new RectF(4f, 4f, 20f, 20f), -60f, 300f, false, p);
                path.moveTo(17.6f, 2.6f);
                path.lineTo(20.6f, 6.4f);
                path.lineTo(16.2f, 7.4f);
                cv.drawPath(path, p);
                break;
            case "qr":
                path.addRect(new RectF(3.6f, 3.6f, 9.6f, 9.6f), Path.Direction.CW);
                path.addRect(new RectF(14.4f, 3.6f, 20.4f, 9.6f), Path.Direction.CW);
                path.addRect(new RectF(3.6f, 14.4f, 9.6f, 20.4f), Path.Direction.CW);
                cv.drawPath(path, p);
                cv.drawCircle(17.4f, 17.4f, 1.4f, p);
                cv.drawLine(14.4f, 17.4f, 18f, 17.4f, p);
                break;
            case "warn":
                path.moveTo(12f, 3.8f);
                path.lineTo(21f, 19.6f);
                path.lineTo(3f, 19.6f);
                path.close();
                cv.drawPath(path, p);
                cv.drawLine(12f, 9.4f, 12f, 14.6f, p);
                cv.drawCircle(12f, 17f, 0.9f, p);
                break;
            case "card":
                path.addRoundRect(new RectF(3.4f, 6.4f, 20.6f, 17.6f), 2f, 2f,
                        Path.Direction.CW);
                cv.drawPath(path, p);
                cv.drawLine(3.4f, 10.4f, 20.6f, 10.4f, p);
                cv.drawCircle(6.8f, 14f, 1f, p);
                break;
            case "check":
                cv.drawCircle(12f, 12f, 8f, p);
                path.moveTo(7.6f, 12.2f);
                path.lineTo(10.6f, 15.2f);
                path.lineTo(16.4f, 8.8f);
                cv.drawPath(path, p);
                break;
            case "headphone":
                cv.drawArc(new RectF(4f, 4.6f, 20f, 18.4f), 180f, 180f, false, p);
                cv.drawRoundRect(new RectF(3.4f, 13.4f, 7.2f, 19.6f), 1.8f, 1.8f, p);
                cv.drawRoundRect(new RectF(16.8f, 13.4f, 20.6f, 19.6f), 1.8f, 1.8f, p);
                break;
            case "picture":
                cv.drawRoundRect(new RectF(3f, 5.2f, 21f, 18.8f), 2.2f, 2.2f, p);
                path.moveTo(3.6f, 16.4f);
                path.lineTo(8.6f, 10.2f);
                path.lineTo(12f, 14f);
                path.lineTo(15.2f, 9.6f);
                path.lineTo(20.4f, 16.4f);
                cv.drawPath(path, p);
                cv.drawCircle(16.2f, 8f, 1.5f, p);
                break;
            case "mirror":
                cv.drawLine(12f, 3.2f, 12f, 20.8f, p);
                path.moveTo(9.4f, 7.4f);
                path.lineTo(3.2f, 12f);
                path.lineTo(9.4f, 16.6f);
                cv.drawPath(path, p);
                path.moveTo(14.6f, 7.4f);
                path.lineTo(20.8f, 12f);
                path.lineTo(14.6f, 16.6f);
                cv.drawPath(path, p);
                break;
            case "send":
                path.moveTo(2.8f, 11.4f);
                path.lineTo(21.2f, 3.4f);
                path.lineTo(13.4f, 21.2f);
                path.lineTo(11.2f, 14.2f);
                path.close();
                cv.drawPath(path, p);
                break;
            case "list":
                cv.drawCircle(4f, 7f, 1.4f, p);
                cv.drawCircle(4f, 12f, 1.4f, p);
                cv.drawCircle(4f, 17f, 1.4f, p);
                cv.drawLine(8f, 7f, 20f, 7f, p);
                cv.drawLine(8f, 12f, 20f, 12f, p);
                cv.drawLine(8f, 17f, 20f, 17f, p);
                break;
            case "chap":
                // 章节：竖直时间轴 + 三道分段
                cv.drawLine(4.6f, 5.4f, 4.6f, 18.6f, p);
                cv.drawCircle(4.6f, 5.4f, 1.5f, p);
                cv.drawCircle(4.6f, 12f, 1.5f, p);
                cv.drawCircle(4.6f, 18.6f, 1.5f, p);
                cv.drawLine(9.4f, 5.4f, 19.4f, 5.4f, p);
                cv.drawLine(9.4f, 12f, 16.4f, 12f, p);
                cv.drawLine(9.4f, 18.6f, 19.4f, 18.6f, p);
                break;
            case "coin":
                cv.drawCircle(12f, 12f, 8.2f, p);
                cv.drawLine(12f, 7.6f, 12f, 16.4f, p);
                cv.drawLine(8.8f, 10.2f, 12f, 13.2f, p);
                cv.drawLine(15.2f, 10.2f, 12f, 13.2f, p);
                break;
            case "ban":
                cv.drawCircle(12f, 12f, 8.4f, p);
                cv.drawLine(6.4f, 17.6f, 17.6f, 6.4f, p);
                break;
            case "sign":
                // 签名：笔尖 + 下划线
                path.moveTo(4.4f, 17.6f);
                path.quadTo(7.2f, 16.4f, 8.6f, 15.6f);
                path.lineTo(17.8f, 6.4f);
                path.lineTo(20.2f, 8.8f);
                path.lineTo(11f, 18f);
                path.quadTo(9f, 19.6f, 6.2f, 20f);
                path.lineTo(4.4f, 20.2f);
                path.close();
                cv.drawPath(path, p);
                cv.drawLine(4.4f, 21.2f, 19.6f, 21.2f, p);
                break;
            case "play":
                path.moveTo(7.4f, 3.8f);
                path.lineTo(18.6f, 12f);
                path.lineTo(7.4f, 20.2f);
                path.close();
                cv.drawPath(path, p);
                break;
            case "pause":
                path.addRoundRect(new RectF(6.4f, 4.2f, 10.2f, 19.8f), 1.2f, 1.2f,
                        Path.Direction.CW);
                cv.drawPath(path, p);
                path.reset();
                path.addRoundRect(new RectF(13.8f, 4.2f, 17.6f, 19.8f), 1.2f, 1.2f,
                        Path.Direction.CW);
                cv.drawPath(path, p);
                break;
            case "back":
                path.moveTo(16.6f, 3.4f);
                path.lineTo(8.4f, 12f);
                path.lineTo(16.6f, 20.6f);
                cv.drawPath(path, p);
                break;
            case "close":
                cv.drawLine(6.4f, 6.4f, 17.6f, 17.6f, p);
                cv.drawLine(17.6f, 6.4f, 6.4f, 17.6f, p);
                break;
            case "ab":
                // A-B 区间循环：首尾相接的循环箭头
                cv.drawArc(new RectF(4.2f, 5.6f, 19.8f, 18.4f), 200f, 200f, false, p);
                path.moveTo(9f, 3.4f);
                path.lineTo(6.4f, 7f);
                path.lineTo(10.4f, 8.4f);
                cv.drawPath(path, p);
                cv.drawLine(12f, 9.4f, 12f, 14.6f, p);
                cv.drawCircle(8.8f, 12f, 1.2f, p);
                cv.drawCircle(15.2f, 12f, 1.2f, p);
                break;
            case "exit":
                path.addRoundRect(new RectF(4.4f, 4.4f, 11.6f, 19.6f), 2f, 2f,
                        Path.Direction.CW);
                cv.drawPath(path, p);
                cv.drawLine(13.4f, 12f, 21f, 12f, p);
                path.reset();
                path.moveTo(18f, 8.8f);
                path.lineTo(21.4f, 12f);
                path.lineTo(18f, 15.2f);
                cv.drawPath(path, p);
                break;
            case "sliders":
                cv.drawLine(4.2f, 8f, 19.8f, 8f, p);
                cv.drawCircle(9f, 8f, 2.2f, p);
                cv.drawLine(4.2f, 14.4f, 19.8f, 14.4f, p);
                cv.drawCircle(15f, 14.4f, 2.2f, p);
                cv.drawLine(4.2f, 20.2f, 19.8f, 20.2f, p);
                cv.drawCircle(11.4f, 20.2f, 2.2f, p);
                break;
            case "speed":
                // 速度表：半圆刻度 + 指针
                cv.drawArc(new RectF(4.4f, 6.4f, 19.6f, 21.6f), 180f, 180f, false, p);
                cv.drawLine(12f, 15.6f, 16.4f, 10.4f, p);
                cv.drawCircle(12f, 15.6f, 1.4f, p);
                break;
            case "screen":
                path.addRoundRect(new RectF(3.4f, 5.6f, 20.6f, 16.8f), 2.2f, 2.2f,
                        Path.Direction.CW);
                cv.drawPath(path, p);
                cv.drawLine(8.6f, 19.8f, 15.4f, 19.8f, p);
                cv.drawLine(12f, 16.8f, 12f, 19.8f, p);
                break;
            case "code":
                path.moveTo(8.6f, 7.4f);
                path.lineTo(3.8f, 12f);
                path.lineTo(8.6f, 16.6f);
                cv.drawPath(path, p);
                path.reset();
                path.moveTo(15.4f, 7.4f);
                path.lineTo(20.2f, 12f);
                path.lineTo(15.4f, 16.6f);
                cv.drawPath(path, p);
                break;
            case "server":
                path.addRoundRect(new RectF(4.2f, 4.4f, 19.8f, 10.4f), 2f, 2f,
                        Path.Direction.CW);
                cv.drawPath(path, p);
                path.reset();
                path.addRoundRect(new RectF(4.2f, 13.6f, 19.8f, 19.6f), 2f, 2f,
                        Path.Direction.CW);
                cv.drawPath(path, p);
                cv.drawCircle(7.4f, 7.4f, 1.1f, p);
                cv.drawCircle(7.4f, 16.6f, 1.1f, p);
                break;
            case "bell":
                path.moveTo(6.4f, 17f);
                path.quadTo(7.2f, 15.6f, 7.2f, 11.6f);
                path.quadTo(7.2f, 6.6f, 12f, 6.6f);
                path.quadTo(16.8f, 6.6f, 16.8f, 11.6f);
                path.quadTo(16.8f, 15.6f, 17.6f, 17f);
                path.close();
                cv.drawPath(path, p);
                cv.drawLine(4.6f, 17.4f, 19.4f, 17.4f, p);
                cv.drawArc(new RectF(9.4f, 17.4f, 14.6f, 21.4f), 0f, 180f, false, p);
                break;
            case "plus":
                cv.drawLine(12f, 5.4f, 12f, 18.6f, p);
                cv.drawLine(5.4f, 12f, 18.6f, 12f, p);
                break;
            case "minus":
                cv.drawLine(5.4f, 12f, 18.6f, 12f, p);
                break;
            case "prev":
                path.moveTo(16.4f, 5.4f);
                path.lineTo(8.4f, 12f);
                path.lineTo(16.4f, 18.6f);
                cv.drawPath(path, p);
                cv.drawLine(6f, 5.4f, 6f, 18.6f, p);
                break;
            case "next":
                path.moveTo(7.6f, 5.4f);
                path.lineTo(15.6f, 12f);
                path.lineTo(7.6f, 18.6f);
                cv.drawPath(path, p);
                cv.drawLine(18f, 5.4f, 18f, 18.6f, p);
                break;
            case "copy":
                path.moveTo(8.4f, 4.6f);
                path.lineTo(17.4f, 4.6f);
                path.lineTo(17.4f, 13.6f);
                cv.drawPath(path, p);
                path.reset();
                path.moveTo(5.2f, 8.2f);
                path.lineTo(5.2f, 19.4f);
                path.lineTo(14.4f, 19.4f);
                path.lineTo(14.4f, 8.2f);
                path.close();
                cv.drawPath(path, p);
                break;
            case "clip":
                path.moveTo(9f, 15.4f);
                path.lineTo(14.6f, 9.6f);
                cv.drawPath(path, p);
                path.reset();
                path.moveTo(12.6f, 6.4f);
                path.quadTo(15.6f, 4.2f, 17.6f, 6.4f);
                path.quadTo(19.6f, 8.6f, 17.4f, 10.8f);
                path.lineTo(11.6f, 16.8f);
                cv.drawPath(path, p);
                path.reset();
                path.moveTo(6.4f, 13.8f);
                path.quadTo(4.2f, 17f, 6.6f, 19.2f);
                path.quadTo(9f, 21.4f, 11.4f, 18.8f);
                cv.drawPath(path, p);
                break;
            case "gift":
                cv.drawRect(4.6f, 10.6f, 19.4f, 13.4f, p);
                cv.drawRect(6.2f, 13.4f, 17.8f, 20f, p);
                cv.drawLine(12f, 10.6f, 12f, 20f, p);
                path.moveTo(12f, 10.4f);
                path.quadTo(8.4f, 10.6f, 8.2f, 8.2f);
                path.quadTo(10.8f, 6.4f, 12f, 10.4f);
                cv.drawPath(path, p);
                path.reset();
                path.moveTo(12f, 10.4f);
                path.quadTo(15.6f, 10.6f, 15.8f, 8.2f);
                path.quadTo(13.2f, 6.4f, 12f, 10.4f);
                cv.drawPath(path, p);
                break;
            case "book":
                cv.drawRect(4.2f, 5.2f, 11.6f, 19.2f, p);
                cv.drawRect(12.4f, 5.2f, 19.8f, 19.2f, p);
                cv.drawLine(12f, 5.2f, 12f, 19.2f, p);
                break;
            case "note":
                cv.drawRect(5.2f, 4.2f, 18.8f, 19.8f, p);
                cv.drawLine(8f, 8.2f, 16f, 8.2f, p);
                cv.drawLine(8f, 12f, 16f, 12f, p);
                cv.drawLine(8f, 15.8f, 13.6f, 15.8f, p);
                break;
            case "crown":
                path.moveTo(4.2f, 9.4f);
                path.lineTo(6.6f, 15.6f);
                path.lineTo(9.4f, 11.4f);
                path.lineTo(12f, 16.2f);
                path.lineTo(14.6f, 11.4f);
                path.lineTo(17.4f, 15.6f);
                path.lineTo(19.8f, 9.4f);
                path.lineTo(16.4f, 11.2f);
                path.lineTo(12f, 7.2f);
                path.lineTo(7.6f, 11.2f);
                path.close();
                cv.drawPath(path, p);
                break;
            case "video":
                cv.drawRect(4f, 6.4f, 20f, 17.6f, p);
                path.moveTo(10f, 9.4f);
                path.lineTo(15.6f, 12f);
                path.lineTo(10f, 14.6f);
                path.close();
                cv.drawPath(path, p);
                break;
            case "wrench":
                path.moveTo(5f, 19.2f);
                path.lineTo(11.4f, 12.8f);
                cv.drawPath(path, p);
                path.moveTo(10.6f, 9.6f);
                path.lineTo(14.4f, 13.4f);
                cv.drawPath(path, p);
                path.moveTo(12.4f, 7.8f);
                path.quadTo(14.6f, 4.2f, 19.4f, 4.6f);
                path.lineTo(16.4f, 7.6f);
                path.quadTo(19.2f, 10.4f, 16.2f, 11.6f);
                path.quadTo(16f, 8.6f, 12.4f, 7.8f);
                cv.drawPath(path, p);
                break;
            case "idcard":
                cv.drawRect(3.6f, 5.8f, 20.4f, 18.2f, p);
                cv.drawCircle(8f, 10.8f, 1.9f, p);
                path.moveTo(5.4f, 15.8f);
                path.quadTo(8f, 13.4f, 10.6f, 15.8f);
                cv.drawPath(path, p);
                cv.drawLine(13f, 10.2f, 18.2f, 10.2f, p);
                cv.drawLine(13f, 13.4f, 18.2f, 13.4f, p);
                break;
            case "users":
                cv.drawCircle(8.4f, 9.4f, 2.6f, p);
                path.moveTo(4.6f, 18f);
                path.quadTo(8.4f, 13.8f, 12.2f, 18f);
                cv.drawPath(path, p);
                cv.drawCircle(16.4f, 8.8f, 2.1f, p);
                path.reset();
                path.moveTo(13.8f, 16.4f);
                path.quadTo(16.4f, 13.2f, 19.2f, 16.4f);
                cv.drawPath(path, p);
                break;
            case "queue":
                cv.drawLine(4.4f, 6.4f, 14.4f, 6.4f, p);
                cv.drawLine(4.4f, 10.4f, 14.4f, 10.4f, p);
                cv.drawLine(4.4f, 14.4f, 10.4f, 14.4f, p);
                path.moveTo(16f, 8.4f);
                path.lineTo(21f, 11.6f);
                path.lineTo(16f, 14.8f);
                path.close();
                cv.drawPath(path, p);
                break;
            case "signal":
                path.moveTo(5f, 15.6f);
                path.quadTo(7.2f, 19.4f, 12f, 19.4f);
                path.quadTo(16.8f, 19.4f, 19f, 15.6f);
                cv.drawPath(path, p);
                path.reset();
                path.moveTo(8f, 11.2f);
                path.quadTo(9.6f, 13.8f, 12f, 13.8f);
                path.quadTo(14.4f, 13.8f, 16f, 11.2f);
                cv.drawPath(path, p);
                cv.drawCircle(12f, 7.4f, 1.4f, p);
                break;
            default:
                break;
        }
    }
}
