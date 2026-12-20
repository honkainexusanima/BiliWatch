package com.bili.watch;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;

/** 分页容器：横向整屏翻页，松手自动吸附到最近一页。 */
public class SwipePager extends HorizontalScrollView {
    public interface OnPage {
        void onPage(int index);
    }

    private final LinearLayout strip;
    private OnPage cb;
    private int pageW = 1;
    private int current = 0;
    private int pages = 0;

    public SwipePager(Context c) {
        super(c);
        setHorizontalScrollBarEnabled(false);
        setOverScrollMode(View.OVER_SCROLL_NEVER);
        strip = new LinearLayout(c);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        addView(strip, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.MATCH_PARENT));
    }

    public void addPage(View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT);
        strip.addView(v, lp);
        pages++;
        requestLayout();
    }

    public void setOnPage(OnPage c) {
        cb = c;
    }

    public int page() {
        return current;
    }

    public int pageCount() {
        return pages;
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        pageW = Math.max(1, w);
        for (int i = 0; i < strip.getChildCount(); i++) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) strip.getChildAt(i).getLayoutParams();
            if (lp.width != pageW) {
                lp.width = pageW;
                strip.getChildAt(i).setLayoutParams(lp);
            }
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        // 首次布局时页面宽度可能还是 0，这里兜底再同步一次
        if (pageW != getWidth() && getWidth() > 0) {
            pageW = getWidth();
            for (int i = 0; i < strip.getChildCount(); i++) {
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) strip.getChildAt(i).getLayoutParams();
                lp.width = pageW;
                strip.getChildAt(i).setLayoutParams(lp);
            }
        }
        super.onLayout(changed, l, t, r, b);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        boolean r = super.onTouchEvent(e);
        if (e.getActionMasked() == MotionEvent.ACTION_UP
                || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
            snap();
        }
        return r;
    }

    private void snap() {
        int idx = (getScrollX() + pageW / 2) / pageW;
        if (idx < 0) idx = 0;
        if (idx > pages - 1) idx = Math.max(0, pages - 1);
        smoothScrollTo(idx * pageW, 0);
    }

    private float downX, downY;
    private boolean dragging;

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    /** 内层是竖向 ScrollView，会吃掉横向拖动，这里在分发阶段抢先接管横滑翻页。 */
    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent e) {
        switch (e.getActionMasked()) {
            case android.view.MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                dragging = false;
                break;
            case android.view.MotionEvent.ACTION_MOVE:
                float dx = Math.abs(e.getX() - downX);
                float dy = Math.abs(e.getY() - downY);
                if (!dragging && dx > dp(26) && dx > dy * 1.6f) dragging = true;
                if (dragging) {
                    scrollBy((int) (downX - e.getX()), 0);
                    downX = e.getX();
                    return true;
                }
                break;
            case android.view.MotionEvent.ACTION_UP:
            case android.view.MotionEvent.ACTION_CANCEL:
                if (dragging) {
                    dragging = false;
                    go(Math.round((float) getScrollX() / pageW));
                    return true;
                }
                break;
        }
        return super.dispatchTouchEvent(e);
    }

    public void go(int index) {
        if (index < 0) index = 0;
        if (index > pages - 1) index = Math.max(0, pages - 1);
        smoothScrollTo(index * pageW, 0);
        if (index != current) {
            current = index;
            if (cb != null) cb.onPage(index);
        }
    }

    @Override
    protected void onScrollChanged(int x, int y, int ox, int oy) {
        super.onScrollChanged(x, y, ox, oy);
        int idx = Math.round(x / (float) pageW);
        if (idx < 0) idx = 0;
        if (idx > pages - 1) idx = Math.max(0, pages - 1);
        if (idx != current) {
            current = idx;
            if (cb != null) cb.onPage(idx);
        }
    }
}
