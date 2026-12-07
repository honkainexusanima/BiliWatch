package com.bili.watch;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 列表卡片与通用小块。 */
public final class Cards {
    private Cards() {}

    /** 圆角图片：手表上少一层 clip，自己画。 */
    public static class RoundImageView extends ImageView {
        private final float radius;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        public RoundImageView(Context c, float radiusDp) {
            super(c);
            radius = Ui.dp(c, radiusDp);
            setScaleType(ScaleType.CENTER_CROP);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;
            path.reset();
            RectF rect = new RectF(0, 0, w, h);
            path.addRoundRect(rect, radius, radius, Path.Direction.CW);
            canvas.save();
            canvas.clipPath(path);
            super.onDraw(canvas);
            canvas.restore();
        }
    }

    public static ImageView cover(Context c, int wDp, int hDp) {
        RoundImageView iv = new RoundImageView(c, 8);
        iv.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        iv.setLayoutParams(Ui.lp(wDp, hDp));
        return iv;
    }

    /** 封面 + 右下角时长。 */
    public static FrameLayout coverBox(Context c, int wDp, int hDp, String duration) {
        FrameLayout box = new FrameLayout(c);
        ImageView iv = cover(c, wDp, hDp);
        box.addView(iv, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        if (duration != null && !duration.isEmpty()) {
            TextView d = Ui.text(c, duration, 8, 0xFFFFFFFF);
            d.setBackground(Ui.round(0x99000000, 4, c));
            d.setPadding(Ui.dp(c, 3), 0, Ui.dp(c, 3), 0);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
            lp.gravity = Gravity.BOTTOM | Gravity.END;
            lp.setMargins(0, 0, Ui.dp(c, 3), Ui.dp(c, 3));
            box.addView(d, lp);
        }
        box.setLayoutParams(Ui.lp(wDp, hDp));
        box.setTag(iv);
        return box;
    }

    public static ImageView coverOf(FrameLayout box) {
        return (ImageView) box.getTag();
    }

    /** 一个视频条目：封面 + 标题 + 作者/数据/时长。 */
    public static View video(Context c, Models.Video v, View.OnClickListener click) {
        LinearLayout card = Ui.row(c);
        card.setBackground(Ui.glass(c, 14));
        int pad = Ui.dp(c, 6);
        card.setPadding(pad, pad, pad, pad);

        FrameLayout box = coverBox(c, 96, 54, Ui.dur(v.duration));
        card.addView(box, Ui.lp(Ui.dp(c, 96), Ui.dp(c, 54)));
        ImageLoader.load(v.cover, coverOf(box), Ui.dp(c, 104));

        LinearLayout col = Ui.col(c);
        col.setPadding(Ui.dp(c, 7), 0, 0, 0);
        TextView title = Ui.bold(c, Ui.ellipsis(v.title, 60), 10, Ui.TEXT);
        title.setMaxLines(3);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(title);

        String meta = "";
        if (v.view > 0) meta = "▶ " + Ui.num(v.view) + "观看";
        if (!v.owner.isEmpty()) meta += (meta.isEmpty() ? "" : "   ") + "◇ " + v.owner;
        if (meta.isEmpty()) meta = v.tag;
        TextView sub = Ui.text(c, meta, 8, Ui.SUB);
        sub.setSingleLine(true);
        sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        sub.setPadding(0, Ui.dp(c, 3), 0, 0);
        col.addView(sub);

        if (!v.tag.isEmpty() && !v.tag.equals(v.owner)) {
            TextView tag = Ui.text(c, Ui.ellipsis(v.tag, 18), 8, Ui.ACCENT);
            tag.setSingleLine(true);
            col.addView(tag);
        }
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        if (click != null) card.setOnClickListener(click);
        return card;
    }

    public static TextView section(Context c, String text) {
        TextView t = Ui.bold(c, text, 10, Ui.SUB);
        t.setPadding(Ui.dp(c, 3), Ui.dp(c, 2), Ui.dp(c, 3), Ui.dp(c, 2));
        return t;
    }

    public static TextView empty(Context c, String text) {
        TextView t = Ui.text(c, text, 10, Ui.SUB);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(c, 24), 0, Ui.dp(c, 24));
        return t;
    }

    /** 评论区单条。 */
    public static View comment(Context c, Models.Comment cm) {
        LinearLayout card = Ui.col(c);
        card.setBackground(Ui.glass(c, 12));
        int pad = Ui.dp(c, 8);
        card.setPadding(pad, Ui.dp(c, 6), pad, Ui.dp(c, 6));

        LinearLayout head = Ui.row(c);
        ImageView face = new RoundImageView(c, 9);
        face.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(cm.face, face, Ui.dp(c, 18));
        head.addView(face, Ui.lp(Ui.dp(c, 18), Ui.dp(c, 18)));
        TextView name = Ui.text(c, cm.name, 9, Ui.ACCENT2);
        name.setSingleLine(true);
        name.setPadding(Ui.dp(c, 5), 0, 0, 0);
        head.addView(name, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        head.addView(Ui.text(c, "♥ " + Ui.num(cm.like), 8, Ui.SUB));
        card.addView(head);

        TextView msg = Ui.text(c, "", 9, Ui.TEXT);
        msg.setMaxLines(6);
        msg.setEllipsize(android.text.TextUtils.TruncateAt.END);
        msg.setPadding(0, Ui.dp(c, 4), 0, 0);
        Emotes.apply(msg, cm.message);
        card.addView(msg);
        if (cm.pics != null && !cm.pics.isEmpty()) {
            LinearLayout pics = Ui.row(c);
            pics.setPadding(0, Ui.dp(c, 4), 0, 0);
            int n = 0;
            for (final String url : cm.pics) {
                if (n++ >= 3) break;
                android.view.View iv = Media.imageView(c, url, Ui.dp(c, 54), Ui.dp(c, 40));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        Ui.dp(c, 54), Ui.dp(c, 40));
                lp.rightMargin = Ui.dp(c, 3);
                pics.addView(iv, lp);
                iv.setOnClickListener(v -> {
                    if (iv.getContext() instanceof android.app.Activity) {
                        Media.showImage((android.app.Activity) iv.getContext(), url);
                    }
                });
            }
            card.addView(pics);
        }
        if (cm.replies > 0) {
            card.addView(Ui.text(c, "共 " + cm.replies + " 条回复", 8, Ui.SUB));
        }
        return card;
    }

    public static LinearLayout.LayoutParams fullWidth(Context c, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(c, topDp);
        return lp;
    }
}
