package com.bili.watch;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 菜单排序：3 列网格，按住磁贴 0.4 秒后磁贴浮起跟着手指走，
 * 松手即插到落点位置并立刻保存（不用点保存按钮）。
 */
public class MenuOrderActivity extends Activity {
    private static final int COLUMNS = 3;
    private static final long HOLD_MS = 400;

    private FrameLayout root;
    private ScrollView scroll;
    private LinearLayout grid;
    private TextView hint;

    private final List<String> keys = new ArrayList<>();
    private final List<View> cells = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean foldMode;

    private View ghost;
    private int from = -1;
    private int target = -1;
    private boolean dragging;
    private float rawX;
    private float rawY;
    private float downX;
    private float downY;
    private boolean fingerDown;
    private int ghostW;
    private int ghostH;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);

        TextView done = Ui.button(this, "完成");
        done.setOnClickListener(v -> finish());
        page.addView(Ui.topBar(this, "菜单排序", v -> finish(), done));

        hint = Ui.text(this, "", 8, Ui.SUB);
        hint.setPadding(Ui.dp(this, 4), Ui.dp(this, 2), 0, Ui.dp(this, 2));
        page.addView(hint, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout modes = Ui.row(this);
        modes.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
        TextView sortBtn = Ui.button(this, "拖动排序");
        sortBtn.setOnClickListener(v -> {
            if (foldMode) {
                foldMode = false;
                rebuild();
            }
        });
        TextView foldBtn = Ui.button(this, "折叠功能");
        foldBtn.setOnClickListener(v -> {
            if (!foldMode) {
                foldMode = true;
                rebuild();
            }
        });
        LinearLayout.LayoutParams mlp = Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        modes.addView(sortBtn, mlp);
        LinearLayout.LayoutParams mrp = Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        mrp.leftMargin = Ui.dp(this, 4);
        modes.addView(foldBtn, mrp);
        page.addView(modes, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        grid = Ui.col(this);
        scroll.addView(grid, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout bottom = Ui.row(this);
        bottom.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 6));
        TextView expand = Ui.button(this, "全部展开");
        expand.setOnClickListener(v -> {
            Menu.showAll();
            rebuild();
            Ui.toast(this, "已展开全部功能");
        });
        TextView reset = Ui.button(this, "恢复顺序");
        reset.setOnClickListener(v -> {
            Menu.reset();
            rebuild();
            Ui.toast(this, "已恢复默认顺序");
        });
        bottom.addView(expand, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams rlp = Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        rlp.leftMargin = Ui.dp(this, 4);
        bottom.addView(reset, rlp);
        page.addView(bottom, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
        rebuild();
    }

    private void rebuild() {
        final int keep = scroll == null ? 0 : scroll.getScrollY();
        hint.setText(foldMode
                ? "点一下折叠，再点一下展开；半透明表示已折叠。设置项始终显示"
                : "按住磁贴不放，浮起后拖到新位置；点上方“折叠功能”可隐藏不常用的项");
        keys.clear();
        keys.addAll(Menu.order());
        grid.removeAllViews();
        cells.clear();

        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 5), Ui.dp(this, 4), Ui.dp(this, 5), Ui.dp(this, 6));
        grid.setPadding(0, 0, 0, Ui.dp(this, 4));
        grid.addView(card, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout row = null;
        for (int i = 0; i < keys.size(); i++) {
            if (i % COLUMNS == 0) {
                row = Ui.row(this);
                row.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
                card.addView(row, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT));
            }
            final String key = keys.get(i);
            final FrameLayout cell = new FrameLayout(this);
            View body = Ui.tile(this, Menu.glyph(key), Menu.label(key), null);
            boolean hidden = Menu.isHidden(key);
            if (hidden) body.setAlpha(0.34f);
            if (foldMode) {
                body.setClickable(true);
                body.setFocusable(true);
                body.setOnClickListener(v -> {
                    if (!Menu.canHide(key)) {
                        Ui.toast(this, "设置项不能折叠，否则会找不到入口");
                        return;
                    }
                    Menu.toggleHidden(key);
                    rebuild();
                    Ui.toast(this, Menu.isHidden(key) ? "已折叠 " + Menu.label(key) : "已展开 " + Menu.label(key));
                });
            } else {
                body.setOnClickListener(null);
                body.setClickable(false);
                body.setFocusable(false);
                body.setFocusableInTouchMode(false);
                attachDrag(cell, i);
            }
            FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
            blp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            cell.addView(body, blp);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i % COLUMNS > 0) lp.leftMargin = Ui.dp(this, 4);
            row.addView(cell, lp);
            cells.add(cell);
        }
        int rest = keys.size() % COLUMNS;
        if (rest > 0 && row != null) {
            for (int i = rest; i < COLUMNS; i++) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                lp.leftMargin = Ui.dp(this, 4);
                row.addView(new View(this), lp);
            }
        }
        if (keep > 0) {
            scroll.post(() -> scroll.scrollTo(0, keep));
        }
    }

    private void attachDrag(View cell, int index) {
        final Runnable press = () -> startDrag(cell, index);
        final int slop = android.view.ViewConfiguration.get(this).getScaledTouchSlop();
        cell.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    rawX = downX = e.getRawX();
                    rawY = downY = e.getRawY();
                    fingerDown = true;
                    handler.postDelayed(press, HOLD_MS);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    rawX = e.getRawX();
                    rawY = e.getRawY();
                    if (!dragging) {
                        // 还没到长按时限就滑动了：让 ScrollView 接管，正常滚动页面
                        if (Math.hypot(rawX - downX, rawY - downY) > slop) {
                            handler.removeCallbacks(press);
                            scroll.requestDisallowInterceptTouchEvent(false);
                            fingerDown = false;
                        }
                        return false;
                    }
                    moveGhost();
                    updateTarget();
                    autoScroll();
                    return true;
                case MotionEvent.ACTION_UP:
                    fingerDown = false;
                    handler.removeCallbacks(press);
                    if (dragging) {
                        moveGhost();
                        updateTarget();
                        endDrag(true);
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    fingerDown = false;
                    handler.removeCallbacks(press);
                    if (dragging) endDrag(false);
                    return true;
                default:
                    return true;
            }
        });
    }

    private void startDrag(View cell, int index) {
        if (dragging || !fingerDown) return;
        if (index < 0 || index >= keys.size()) return;
        dragging = true;
        from = index;
        target = index;
        scroll.requestDisallowInterceptTouchEvent(true);
        cell.setAlpha(0.3f);
        cell.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);

        ghost = Ui.tile(this, Menu.glyph(keys.get(index)), Menu.label(keys.get(index)), null);
        int spec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        ghost.measure(spec, spec);
        ghostW = ghost.getMeasuredWidth();
        ghostH = ghost.getMeasuredHeight();
        root.addView(ghost, new FrameLayout.LayoutParams(ghostW, ghostH));
        ghost.setAlpha(0.95f);
        moveGhost();
        updateTarget();
        if (hint != null) hint.setText("松手放到这里");
    }

    private void moveGhost() {
        if (ghost == null) return;
        int[] loc = new int[2];
        root.getLocationOnScreen(loc);
        ghost.setX(rawX - loc[0] - ghostW / 2f);
        ghost.setY(rawY - loc[1] - ghostH / 2f + Ui.dp(this, 8));
    }

    private void updateTarget() {
        int hit = indexAt(rawX, rawY);
        if (hit == target) return;
        if (target >= 0 && target < cells.size()) cells.get(target).setBackground(null);
        target = hit;
        if (target >= 0 && target < cells.size()) {
            cells.get(target).setBackground(Ui.round(highlight(), 12, this));
        }
    }

    private int highlight() {
        return (Ui.ACCENT & 0x00FFFFFF) | 0x3A000000;
    }

    /** 落点：先找矩形包含点的那格，找不到取最近一格（限制在 90dp 内）。 */
    private int indexAt(float x, float y) {
        int[] rootLoc = new int[2];
        root.getLocationOnScreen(rootLoc);
        float max = Ui.dp(this, 90);
        int best = -1;
        float bestD = Float.MAX_VALUE;
        for (int i = 0; i < cells.size(); i++) {
            View c = cells.get(i);
            if (c.getVisibility() != View.VISIBLE || c.getWidth() == 0) continue;
            int[] loc = new int[2];
            c.getLocationOnScreen(loc);
            float cx = loc[0] + c.getWidth() / 2f;
            float cy = loc[1] + c.getHeight() / 2f;
            if (x >= loc[0] && x <= loc[0] + c.getWidth()
                    && y >= loc[1] && y <= loc[1] + c.getHeight()) {
                return i;
            }
            float d = (float) Math.hypot(x - cx, y - cy);
            if (d < bestD && d <= max) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    /** 拖到屏幕上下边缘时自动滚动，方便把项放到列表末尾。 */
    private void autoScroll() {
        int[] loc = new int[2];
        scroll.getLocationOnScreen(loc);
        float top = loc[1];
        float bottom = loc[1] + scroll.getHeight();
        float edge = Ui.dp(this, 22);
        if (rawY > bottom - edge) {
            scroll.scrollBy(0, Ui.dp(this, 8));
        } else if (rawY < top + edge) {
            scroll.scrollBy(0, -Ui.dp(this, 8));
        }
    }

    private void endDrag(boolean commit) {
        handler.removeCallbacksAndMessages(null);
        int to = target;
        int start = from;
        if (ghost != null) {
            root.removeView(ghost);
            ghost = null;
        }
        for (View c : cells) {
            c.setAlpha(1f);
            c.setBackground(null);
        }
        dragging = false;
        fingerDown = false;
        scroll.requestDisallowInterceptTouchEvent(false);
        from = -1;
        target = -1;
        if (hint != null) hint.setText("按住磁贴不放，浮起后拖到新位置");
        if (!commit || start < 0 || to < 0 || to == start || start >= keys.size()) return;
        String k = keys.remove(start);
        if (to > keys.size()) to = keys.size();
        keys.add(to, k);
        Menu.save(keys);
        rebuild();
    }
}
