package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** 全部账号签到：任务可自选，逐个账号切 Cookie 跑一遍。 */
public class CheckinActivity extends Activity {

    public static Intent intent(Context c) {
        return new Intent(c, CheckinActivity.class);
    }

    private final String[] KEYS = {"ci_login", "ci_share", "ci_watch", "ci_coin"};
    private final String[] LABELS = {"登录签到", "分享视频", "观看 5 秒", "投币 1 枚"};
    private TextView[] chips;
    private LinearLayout result;
    private TextView runBtn;
    private TextView retryBtn;
    private boolean running = false;
    private final java.util.List<String[]> fails = new java.util.ArrayList<>();
    private long lastAid = 0, lastCid = 0;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        page.addView(Ui.topBar(this, "一键签到", v -> finish(), null));

        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        card.addView(Ui.text(this, "任务（点一下开关）", 8.5f, Ui.SUB));
        chips = new TextView[KEYS.length];
        for (int i = 0; i < KEYS.length; i++) {
            final int k = i;
            TextView t = Ui.text(this, "", 9, Ui.TEXT);
            t.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 4));
            t.setOnClickListener(v -> {
                Prefs.set(KEYS[k], Prefs.get(KEYS[k], "1").equals("1") ? "0" : "1");
                paintChips();
            });
            chips[i] = t;
            card.addView(t);
        }
        page.addView(card, Cards.fullWidth(this, 3));
        paintChips();

        runBtn = Ui.button(this, "开始签到");
        runBtn.setOnClickListener(v -> run());
        page.addView(runBtn, Cards.fullWidth(this, 7));

        retryBtn = Ui.button(this, "重试失败任务");
        retryBtn.setVisibility(View.GONE);
        retryBtn.setOnClickListener(v -> retryFails());
        page.addView(retryBtn, Cards.fullWidth(this, 5));

        ScrollView sc = Ui.scrollView(this);
        sc.setVerticalScrollBarEnabled(false);
        sc.setOverScrollMode(View.OVER_SCROLL_NEVER);
        result = Ui.col(this);
        result.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 20));
        sc.addView(result, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        page.addView(sc, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private boolean on(String key) {
        return Prefs.get(key, "1").equals("1");
    }

    private void paintChips() {
        for (int i = 0; i < KEYS.length; i++) {
            chips[i].setText((on(KEYS[i]) ? "✔ " : "○ ") + LABELS[i]);
            chips[i].setTextColor(on(KEYS[i]) ? Ui.ACCENT : Ui.SUB);
        }
    }

    private void run() {
        if (running) return;
        List<Accounts.Account> all = Accounts.list();
        if (all.isEmpty()) {
            Ui.toast(this, "还没有保存的账号");
            return;
        }
        running = true;
        result.removeAllViews();
        runBtn.setText(Lang.t("签到中…"));
        final boolean doLogin = on("ci_login"), doShare = on("ci_share");
        final boolean doWatch = on("ci_watch"), doCoin = on("ci_coin");
        final String oldS = Prefs.get("SESSDATA"), oldJ = Prefs.get("bili_jct");
        final String oldM = Prefs.get("DedeUserID"), oldC = Prefs.get("active_mid");
        new Thread(() -> {
            long aid = 0, cid = 0;
            fails.clear();
            if (doShare || doWatch || doCoin) {
                try {
                    List<Models.Video> hot = BiliApi.popular(1);
                    if (hot != null && !hot.isEmpty()) {
                        aid = hot.get(0).aid;
                        cid = hot.get(0).cid;
                    }
                } catch (Throwable ignored) {
                }
            }
            for (int i = 0; i < all.size(); i++) {
                final Accounts.Account a = all.get(i);
                String sess = Accounts.cookieValue(a.cookies, "SESSDATA");
                if (sess.isEmpty()) {
                    show(a.name + "：无 Cookie，跳过", Ui.SUB);
                    continue;
                }
                Prefs.set("SESSDATA", sess);
                Prefs.set("bili_jct", Accounts.cookieValue(a.cookies, "bili_jct"));
                Prefs.set("DedeUserID", String.valueOf(a.mid));
                StringBuilder sb = new StringBuilder();
                String tail = "";
                if (doLogin) {
                    try {
                        BiliApi.ExpTask t = BiliApi.expReward();
                        tail = "  " + (t.count() >= 6 ? "全勤" : t.count() + "/6");
                        sb.append("✔登录");
                    } catch (Throwable e) {
                        sb.append("✖登录");
                        tail = "  " + shortMsg(e);
                        addFail(a, "ci_login", aid, cid);
                    }
                }
                if (doShare) {
                    try {
                        doTask("ci_share", aid, cid);
                        sb.append(" ✔分享");
                    } catch (Throwable e) {
                        sb.append(" ✖分享");
                        addFail(a, "ci_share", aid, cid);
                    }
                }
                if (doWatch && aid > 0) {
                    try {
                        doTask("ci_watch", aid, cid);
                        sb.append(" ✔观看");
                    } catch (Throwable e) {
                        sb.append(" ✖观看");
                        addFail(a, "ci_watch", aid, cid);
                    }
                }
                if (doCoin && aid > 0) {
                    try {
                        doTask("ci_coin", aid, cid);
                        sb.append(" ✔投币");
                    } catch (Throwable e) {
                        sb.append(" ✖投币");
                        addFail(a, "ci_coin", aid, cid);
                    }
                }
                show(a.name + "：" + sb + tail, sb.indexOf("✖") < 0 ? Ui.ACCENT : Ui.TEXT);
                try {
                    Thread.sleep(350);
                } catch (Throwable ignored) {
                }
            }
            Prefs.set("SESSDATA", oldS);
            Prefs.set("bili_jct", oldJ);
            Prefs.set("DedeUserID", oldM);
            Prefs.set("active_mid", oldC);
            runOnUiThread(() -> {
                running = false;
                runBtn.setText(Lang.t("重新签到"));
                updateRetry();
                Ui.toast(this, "签到完成，共 " + all.size() + " 个账号");
            });
        }).start();
    }

    /** 失败任务记下来：账号 Cookie 快照 + 任务键 + 视频参数。 */
    private void addFail(Accounts.Account a, String key, long aid, long cid) {
        lastAid = aid;
        lastCid = cid;
        fails.add(new String[]{a.name, Accounts.cookieValue(a.cookies, "SESSDATA"),
                Accounts.cookieValue(a.cookies, "bili_jct"), String.valueOf(a.mid), key});
    }

    private void doTask(String key, long aid, long cid) throws Exception {
        if ("ci_login".equals(key)) BiliApi.expReward();
        else if ("ci_share".equals(key)) BiliApi.shareVideo(aid);
        else if ("ci_watch".equals(key)) BiliApi.watchExp(aid, cid);
        else BiliApi.coin(aid);
    }

    private static String taskName(String key) {
        return key.equals("ci_login") ? "登录" : key.equals("ci_share") ? "分享"
                : key.equals("ci_watch") ? "观看" : "投币";
    }

    private void updateRetry() {
        if (retryBtn == null) return;
        if (fails.isEmpty()) {
            retryBtn.setVisibility(View.GONE);
        } else {
            retryBtn.setVisibility(View.VISIBLE);
            retryBtn.setText("重试失败任务 " + fails.size() + " 项");
        }
    }

    /** 只把上次失败的那几项再跑一遍，成功的从清单里划掉。 */
    private void retryFails() {
        if (running || fails.isEmpty()) return;
        running = true;
        retryBtn.setText(Lang.t("重试中…"));
        final java.util.List<String[]> todo = new java.util.ArrayList<>(fails);
        fails.clear();
        final String oldS = Prefs.get("SESSDATA"), oldJ = Prefs.get("bili_jct");
        final String oldD = Prefs.get("DedeUserID"), oldC = Prefs.get("active_mid");
        new Thread(() -> {
            for (String[] f : todo) {
                Prefs.set("SESSDATA", f[1]);
                Prefs.set("bili_jct", f[2]);
                Prefs.set("DedeUserID", f[3]);
                String err = null;
                try {
                    doTask(f[4], lastAid, lastCid);
                } catch (Throwable e) {
                    err = shortMsg(e);
                }
                if (err == null) show(f[0] + "：" + taskName(f[4]) + " 补成功", Ui.ACCENT);
                else {
                    show(f[0] + "：" + taskName(f[4]) + " 仍失败 · " + err, Ui.TEXT);
                    fails.add(f);
                }
                try {
                    Thread.sleep(350);
                } catch (Throwable ignored) {
                }
            }
            Prefs.set("SESSDATA", oldS);
            Prefs.set("bili_jct", oldJ);
            Prefs.set("DedeUserID", oldD);
            Prefs.set("active_mid", oldC);
            runOnUiThread(() -> {
                running = false;
                updateRetry();
            });
        }).start();
    }

    private String shortMsg(Throwable e) {
        String m = e.getMessage();
        return m == null || m.isEmpty() ? e.getClass().getSimpleName() : m;
    }

    private void show(String text, int color) {
        runOnUiThread(() -> {
            TextView t = Ui.text(this, text, 9, color);
            t.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 3));
            result.addView(t);
        });
    }
}
