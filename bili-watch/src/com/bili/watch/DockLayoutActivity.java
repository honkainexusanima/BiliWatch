package com.bili.watch;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 播放页按钮排布：左右栏可排序、可多列、可折叠；底栏按钮个数顺序功能自定义。 */
public class DockLayoutActivity extends Activity {

    static final String[] TOK = {"dm", "send", "audio", "sub", "part", "note", "shot",
            "prevp", "nextp", "ab", "sleep", "fit", "later", "like", "coin", "chap", "fav",
            "cast", "orient", "lock", "share", "save", "mirror", "zoom", "cmt", "info",
            "copy", "play", "seek-", "seek+", "speed", "quality", "rotate"};
    static final String[] GLY = {"弹", "发", "听", "字", "P", "笔", "截", "◀P", "P▶", "AB", "定",
            "满", "稍", "赞", "币", "章", "藏", "投", "向", "锁", "享", "下", "镜", "放", "评", "详", "链",
            "播", "−", "+", "速", "清", "屏"};
    static final String[] NAME = {"弹幕开关", "发弹幕", "只听声音", "字幕", "分P 切换", "视频笔记", "截图保存",
            "上一P", "下一P", "A-B 循环", "定时关闭", "画面模式", "稍后再看", "点赞", "投币", "章节", "收藏", "投屏",
            "屏幕方向", "锁定控件", "分享", "下载", "画面镜像", "缩放", "评论页", "视频详情", "复制链接", "播放暂停", "后退",
            "前进", "倍速", "清晰度", "转屏"};

    static final String DEF_LEFT = "dm,audio,sub";
    static final String DEF_RIGHT = "send,part,cast,ab,fit,lock,sleep,later,like";
    static final String DEF_BAR = "seek-,play,seek+,speed,quality,rotate";

    private LinearLayout box;
    private int tab = 0;
    private TextView[] tabs;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        android.widget.FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        page.addView(Ui.topBar(this, "播放页按钮", v -> finish(), null));

        LinearLayout tabRow = Ui.row(this);
        tabs = new TextView[3];
        String[] tn = {"左栏", "右栏", "底栏"};
        for (int i = 0; i < 3; i++) {
            final int k = i;
            TextView c = Ui.pill(this, tn[i], i == 0);
            c.setOnClickListener(v -> {
                tab = k;
                render();
            });
            tabs[i] = c;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 24), 1f);
            if (i > 0) lp.leftMargin = Ui.dp(this, 3);
            tabRow.addView(c, lp);
        }
        page.addView(tabRow, Cards.fullWidth(this, 4));

        ScrollView sc = Ui.scrollView(this);
        sc.setVerticalScrollBarEnabled(false);
        sc.setOverScrollMode(View.OVER_SCROLL_NEVER);
        box = Ui.col(this);
        box.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 20));
        sc.addView(box);
        page.addView(sc, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout bar = Ui.row(this);
        TextView done = Ui.accentButton(this, "完成");
        done.setOnClickListener(v -> finish());
        bar.addView(done, Ui.lp(0, Ui.dp(this, 29), 1f));
        TextView reset = Ui.button(this, "默认");
        reset.setOnClickListener(v -> {
            Prefs.set("dock_left", DEF_LEFT);
            Prefs.set("dock_right", DEF_RIGHT);
            Prefs.set("bar_tokens", DEF_BAR);
            Prefs.set("dock_lcols", "1");
            Prefs.set("dock_rcols", "1");
            Prefs.setBool("dock_fold", false);
            render();
        });
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0, Ui.dp(this, 29), 0.7f);
        rp.leftMargin = Ui.dp(this, 5);
        bar.addView(reset, rp);
        page.addView(bar, Cards.fullWidth(this, 4));

        root.addView(page, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
        render();
    }

    /* ---------------- 读写 ---------------- */

    private String key() {
        return tab == 0 ? "dock_left" : tab == 1 ? "dock_right" : "bar_tokens";
    }

    private String def() {
        return tab == 0 ? DEF_LEFT : tab == 1 ? DEF_RIGHT : DEF_BAR;
    }

    private List<String> cur() {
        return split(Prefs.get(key(), def()));
    }

    private void save(List<String> list) {
        Prefs.set(key(), join(list));
    }

    private static List<String> split(String s) {
        List<String> out = new ArrayList<>();
        if (s == null) return out;
        for (String x : s.split(",")) {
            String t = x.trim();
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    private static String join(List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (String s : list) {
            if (sb.length() > 0) sb.append(',');
            sb.append(s);
        }
        return sb.toString();
    }

    private static int idx(String tok) {
        for (int i = 0; i < TOK.length; i++) if (TOK[i].equals(tok)) return i;
        return -1;
    }

    /* ---------------- 渲染 ---------------- */

    private void render() {
        if (box == null) return;
        for (int i = 0; i < tabs.length; i++) Ui.pillSet(tabs[i], i == tab);
        box.removeAllViews();
        final List<String> list = cur();

        if (tab < 2) {
            String colsKey = tab == 0 ? "dock_lcols" : "dock_rcols";
            LinearLayout opts = Ui.row(this);
            opts.addView(Ui.text(this, "列数", 8, Ui.SUB));
            for (int n = 1; n <= 3; n++) {
                final int nn = n;
                TextView c = Ui.pill(this, String.valueOf(n), Prefs.getInt(colsKey, 1) == n);
                c.setOnClickListener(v -> {
                    Prefs.set(colsKey, String.valueOf(nn));
                    render();
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        Ui.dp(this, 22), Ui.dp(this, 20));
                lp.leftMargin = Ui.dp(this, 3);
                opts.addView(c, lp);
            }
            TextView fold = Ui.pill(this, "折叠", Prefs.getBool("dock_fold", false));
            fold.setOnClickListener(v -> {
                Prefs.setBool("dock_fold", !Prefs.getBool("dock_fold", false));
                render();
            });
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                    Ui.dp(this, 34), Ui.dp(this, 20));
            flp.leftMargin = Ui.dp(this, 8);
            opts.addView(fold, flp);
            box.addView(opts, Cards.fullWidth(this, 3));
        } else {
            TextView tip = Ui.text(this, "底栏最多 8 个，建议 4–6", 8, Ui.SUB);
            tip.setPadding(Ui.dp(this, 2), Ui.dp(this, 4), 0, Ui.dp(this, 3));
            box.addView(tip);
        }

        for (int i = 0; i < list.size(); i++) {
            final int pos = i;
            final String tok = list.get(i);
            int k = idx(tok);
            if (k < 0) continue;
            LinearLayout row = Ui.row(this);
            row.setBackground(Ui.glass(this, 10));
            row.setPadding(Ui.dp(this, 5), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
            TextView g = Ui.text(this, GLY[k], 9, 0xFFFFFFFF);
            g.setGravity(Gravity.CENTER);
            g.setWidth(Ui.dp(this, 20));
            row.addView(g);
            TextView name = Ui.text(this, NAME[k], 9.5f, Ui.TEXT);
            name.setSingleLine(true);
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            nlp.leftMargin = Ui.dp(this, 3);
            row.addView(name, nlp);
            row.addView(mini("↑", v -> move(list, pos, -1)));
            LinearLayout.LayoutParams m2 = new LinearLayout.LayoutParams(
                    Ui.dp(this, 18), Ui.dp(this, 20));
            m2.leftMargin = Ui.dp(this, 2);
            row.addView(mini("↓", v -> move(list, pos, 1)), m2);
            LinearLayout.LayoutParams m3 = new LinearLayout.LayoutParams(
                    Ui.dp(this, 18), Ui.dp(this, 20));
            m3.leftMargin = Ui.dp(this, 2);
            row.addView(mini("✕", v -> {
                List<String> l2 = cur();
                if (pos < l2.size()) l2.remove(pos);
                save(l2);
                render();
            }), m3);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 25));
            lp.topMargin = Ui.dp(this, 3);
            box.addView(row, lp);
        }

        if (list.isEmpty()) {
            TextView empty = Ui.text(this, "空着就什么都不显示", 9, Ui.SUB);
            empty.setPadding(Ui.dp(this, 2), Ui.dp(this, 6), 0, Ui.dp(this, 4));
            box.addView(empty);
        }

        TextView add = Ui.button(this, "添加功能");
        add.setOnClickListener(v -> pick());
        box.addView(add, Cards.fullWidth(this, 4));
    }

    private TextView mini(String s, View.OnClickListener click) {
        TextView t = Ui.text(this, s, 9, 0xFFFFFFFF);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.glass(this, 6));
        t.setOnClickListener(click);
        return t;
    }

    private void move(List<String> list, int pos, int dir) {
        int to = pos + dir;
        if (to < 0 || to >= list.size()) return;
        String a = list.get(pos);
        list.set(pos, list.get(to));
        list.set(to, a);
        save(list);
        render();
    }

    private void pick() {
        final List<String> used = cur();
        List<String> avail = new ArrayList<>();
        List<Integer> map = new ArrayList<>();
        for (int i = 0; i < TOK.length; i++) {
            if (!used.contains(TOK[i])) {
                avail.add(GLY[i] + "  " + NAME[i]);
                map.add(i);
            }
        }
        if (avail.isEmpty()) {
            Ui.toast(this, "全部功能都已在用");
            return;
        }
        final int cap = tab < 2 ? 99 : 8;
        Sheet.list(this, "添加功能", avail.toArray(new String[0]), -1, sel -> {
            if (sel < 0 || sel >= map.size()) return;
            List<String> l2 = cur();
            if (l2.size() >= cap) {
                Ui.toast(this, "底栏最多 8 个，先删掉一个");
                return;
            }
            l2.add(TOK[map.get(sel)]);
            save(l2);
            render();
        });
    }

    @Override
    public void onBackPressed() {
        finish();
    }
}
