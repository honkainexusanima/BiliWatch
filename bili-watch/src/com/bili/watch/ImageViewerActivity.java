package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Matrix;
import android.os.Bundle;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 全屏看图：双击/按钮缩放、单指拖动，点空白退出（单点触摸屏也能用）。 */
public class ImageViewerActivity extends Activity {
    private ImageView image;
    private final Matrix matrix = new Matrix();
    private float scale = 1f;
    private float dx = 0, dy = 0;
    private GestureDetector tapDetector;
    private View root;

    public static Intent intent(Context c, String url) {
        Intent i = new Intent(c, ImageViewerActivity.class);
        i.putExtra("url", url);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String url = getIntent().getStringExtra("url");
        FrameLayout page = new FrameLayout(this);
        page.setBackgroundColor(0xFF000000);
        image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.MATRIX);
        page.addView(image, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        android.widget.FrameLayout close = Ui.navIcon(this, "close", 22, 0xCCFFFFFF);
        close.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        clp.gravity = android.view.Gravity.TOP | android.view.Gravity.END;
        clp.topMargin = Ui.dp(this, 4);
        clp.rightMargin = Ui.dp(this, 4);
        close.setOnClickListener(v -> finish());
        page.addView(close, clp);

        TextView hint = Ui.text(this, "双击放大 · 拖动 · 点空白退出", 8, 0x88FFFFFF);
        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        hlp.gravity = android.view.Gravity.BOTTOM | android.view.Gravity.CENTER_HORIZONTAL;
        hlp.bottomMargin = Ui.dp(this, 10);
        page.addView(hint, hlp);
        LinearLayout zoomBar = Ui.row(this);
        zoomBar.setPadding(0, 0, 0, 0);
        View zin = Ui.iconChip(this, "plus", 0xFFFFFFFF);
        zin.setOnClickListener(v -> zoomBy(1.5f));
        zoomBar.addView(zin, Ui.lp(Ui.dp(this, 26), Ui.dp(this, 26)));
        View zout = Ui.iconChip(this, "minus", 0xFFFFFFFF);
        zout.setOnClickListener(v -> zoomBy(1 / 1.5f));
        LinearLayout.LayoutParams zlp = new LinearLayout.LayoutParams(
                Ui.dp(this, 26), Ui.dp(this, 26));
        zlp.leftMargin = Ui.dp(this, 4);
        zoomBar.addView(zout, zlp);
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        blp.gravity = android.view.Gravity.BOTTOM | android.view.Gravity.START;
        blp.leftMargin = Ui.dp(this, 6);
        blp.bottomMargin = Ui.dp(this, 8);
        page.addView(zoomBar, blp);

        root = page;
        setContentView(page);

        ImageLoader.load(url, image, Ui.width(this));

        tapDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDoubleTap(MotionEvent e) {
                if (scale > 1.02f) {
                    reset();
                } else {
                    scale = 2f;
                    matrix.postScale(2f, 2f, e.getX(), e.getY());
                    apply();
                }
                return true;
            }

            @Override
            public boolean onSingleTapConfirmed(MotionEvent e) {
                if (scale > 1.02f) reset();
                else finish();
                return true;
            }

            @Override
            public boolean onScroll(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (scale > 1f) {
                    dx -= vx;
                    dy -= vy;
                    matrix.postTranslate(-vx, -vy);
                    apply();
                    return true;
                }
                return false;
            }
        });

        image.setOnTouchListener((v, e) -> {
            tapDetector.onTouchEvent(e);
            return true;
        });
    }

    /** 按钮缩放：单点触摸屏没有两指，靠这两个键放大缩小。 */
    private void zoomBy(float f) {
        float ns = Math.max(1f, Math.min(4f, scale * f));
        if (ns <= 1.02f) {
            reset();
            return;
        }
        float r = ns / scale;
        scale = ns;
        matrix.postScale(r, r, image.getWidth() / 2f, image.getHeight() / 2f);
        apply();
    }

    private void reset() {
        scale = 1f;
        dx = 0;
        dy = 0;
        matrix.reset();
        apply();
    }

    private void apply() {
        image.setImageMatrix(matrix);
    }
}
