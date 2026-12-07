package com.bili.watch;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Movie;
import android.os.SystemClock;
import android.view.View;

/** 极简 GIF 播放视图（用 Movie 逐帧画，不依赖第三方库）。 */
public class GifView extends View {
    private Movie movie;
    private long start;
    private boolean dead;
    private String url;

    public GifView(Context c) {
        super(c);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    public void load(final String url) {
        this.url = url;
        Ui.bg(() -> {
            try {
                final byte[] data = Net.bytes(url, Net.baseHeaders("https://www.bilibili.com/"));
                final Movie m = Movie.decodeByteArray(data, 0, data.length);
                Ui.ui(() -> {
                    if (dead) return;
                    movie = m;
                    start = 0;
                    invalidate();
                });
            } catch (Throwable ignored) {
            }
        });
    }

    public void setMovie(Movie m) {
        movie = m;
        start = 0;
        invalidate();
    }

    public String url() {
        return url;
    }

    @Override
    protected void onDetachedFromWindow() {
        dead = true;
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (movie == null) return;
        long now = SystemClock.uptimeMillis();
        if (start == 0) start = now;
        int dur = movie.duration();
        if (dur <= 0) dur = 1000;
        int rel = (int) ((now - start) % dur);
        movie.setTime(rel);
        int mw = Math.max(1, movie.width());
        int mh = Math.max(1, movie.height());
        canvas.save();
        canvas.scale(getWidth() / (float) mw, getHeight() / (float) mh);
        movie.draw(canvas, 0, 0);
        canvas.restore();
        postInvalidateDelayed(40);
    }
}
