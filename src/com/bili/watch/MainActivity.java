package com.bili.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import java.util.ArrayList;
import java.util.List;

/** 首页：推荐 / 热门 / 关注 / 我的 四个页签。 */
public class MainActivity extends Activity {
    private static final String[] TAB_NAMES = {"推荐", "热门", "关注", "我的"};

    private TextView titleTv;
    private TextView clockTv;
    private final android.os.Handler clockHandler = new android.os.Handler();
    private LinearLayout list;
    private ScrollView scroll;
    private int index = 0;
    private int freshIdx = 1;

    private List<Models.Video> recCache;
    private List<Models.Video> rankCache;
    private List<Models.Video> dynCache;
    private Models.User user;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        tickClock();
        showTab(getIntent().getIntExtra("tab", 0));
        Update.auto(this);
        Ui.bg(() -> {
            try {
                Net.ensureDevice();
            } catch (Throwable ignored) {
            }
        });
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        int tab = intent.getIntExtra("tab", 0);
        if (tab == 2) dynCache = null;
        if (tab == 3) user = null;
        showTab(tab);
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);

        LinearLayout top = Ui.row(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        titleTv = Ui.bold(this, "⌄ " + TAB_NAMES[0], 12, Ui.TEXT);
        titleTv.setPadding(Ui.dp(this, 2), Ui.dp(this, 2), 0, Ui.dp(this, 2));
        titleTv.setOnClickListener(v -> startActivity(new Intent(this, MenuActivity.class)));
        top.addView(titleTv, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        clockTv = Ui.text(this, hhmm(), 11, Ui.TEXT);
        top.addView(clockTv);
        page.addView(top);

        View sep = new View(this);
        sep.setBackgroundColor(0x22FFFFFF);
        page.addView(sep, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 1)));

        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOnTouchListener(new View.OnTouchListener() {
            float downY = 0;
            boolean armed = false;

            @Override
            public boolean onTouch(View v, android.view.MotionEvent e) {
                switch (e.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        downY = e.getY();
                        armed = scroll.getScrollY() == 0;
                        break;
                    case android.view.MotionEvent.ACTION_MOVE:
                        if (armed && e.getY() - downY > Ui.dp(MainActivity.this, 52)) {
                            armed = false;
                            refreshCurrent();
                        }
                        break;
                    case android.view.MotionEvent.ACTION_UP:
                    case android.view.MotionEvent.ACTION_CANCEL:
                        armed = false;
                        break;
                }
                return false;
            }
        });
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        list = Ui.col(this);
        list.setPadding(0, 0, 0, Ui.dp(this, 12));
        scroll.addView(list, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private String hhmm() {
        return new SimpleDateFormat("HH:mm", Locale.CHINA).format(new Date());
    }

    private void tickClock() {
        if (clockTv != null) clockTv.setText(hhmm());
        clockHandler.postDelayed(this::tickClock, 20000);
    }

    private TextView icon(String s) {
        TextView t = Ui.text(this, s, 10, Ui.TEXT);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.glass(this, 9));
        return t;
    }

    /* ---------------- 页签切换 ---------------- */

    private void showTab(int i) {
        if (i < 0 || i >= TAB_NAMES.length) i = 0;
        index = i;
        if (titleTv != null) titleTv.setText("⌄ " + TAB_NAMES[i]);
        if (i == 0) loadRecommend();
        else if (i == 1) loadRanking();
        else if (i == 2) loadDynamic();
        else showMe();
    }

    private void refreshCurrent() {
        if (index == 0) {
            freshIdx++;
            recCache = null;
        } else if (index == 1) {
            rankCache = null;
        } else if (index == 2) {
            dynCache = null;
        } else {
            user = null;
        }
        Ui.toast(this, "已刷新");
        showTab(index);
    }

    private void clear() {
        list.removeAllViews();
        if (scroll != null) scroll.scrollTo(0, 0);
    }

    private void loading(String text) {
        clear();
        list.addView(Cards.empty(this, text));
    }

    private void error(Throwable t) {
        final String msg = t == null ? "加载失败" : (t.getMessage() == null ? "加载失败" : t.getMessage());
        clear();
        TextView tv = Cards.empty(this, "加载失败：" + msg + "\n\n点这里重试");
        tv.setOnClickListener(v -> showTab(index));
        list.addView(tv);
        TextView login = Ui.accentButton(this, "去登录");
        login.setOnClickListener(v -> startActivity(new Intent(this, LoginActivity.class)));
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER);
        row.addView(login, Ui.lp(Ui.dp(this, 96), Ui.dp(this, 30)));
        list.addView(row);
    }

    private void renderVideos(List<Models.Video> data) {
        clear();
        if (data == null || data.isEmpty()) {
            list.addView(Cards.empty(this, "这里还没有内容"));
            return;
        }
        PlayQueue.items = data;
        int qi = 0;
        for (Models.Video v : data) {
            if (isHidden(v.bvid)) continue;
            final int qidx = qi++;
            View row = Cards.video(this, v, x -> {
                PlayQueue.index = qidx;
                openDetail(v);
            });
            row.setOnLongClickListener(x -> {
                hideVideo(v);
                return true;
            });
            list.addView(row, Cards.fullWidth(this, 5));
        }
    }

    private boolean isHidden(String bvid) {
        String hidden = Prefs.get("hidden_bvids", "");
        return !hidden.isEmpty() && ("|" + hidden + "|").contains("|" + bvid + "|");
    }

    private void hideVideo(Models.Video v) {
        new AlertDialog.Builder(this)
                .setTitle(Ui.ellipsis(v.title, 22))
                .setMessage("在本机隐藏这条推荐？")
                .setNegativeButton("取消", null)
                .setPositiveButton("不感兴趣", (d, w) -> {
                    String hidden = Prefs.get("hidden_bvids", "");
                    if (!isHidden(v.bvid)) {
                        hidden = hidden.isEmpty() ? v.bvid : hidden + "|" + v.bvid;
                        Prefs.set("hidden_bvids", hidden);
                    }
                    Ui.toast(this, "已隐藏，长按可继续标记");
                    showTab(index);
                })
                .show();
    }

    private void openDetail(Models.Video v) {
        Intent i = new Intent(this, VideoDetailActivity.class);
        i.putExtra("bvid", v.bvid);
        i.putExtra("cid", v.cid);
        i.putExtra("title", v.title);
        startActivity(i);
    }

    /* ---------------- 数据 ---------------- */

    private void loadRecommend() {
        if (recCache != null && !recCache.isEmpty()) {
            renderVideos(recCache);
            return;
        }
        loading("正在加载推荐…");
        final int fi = freshIdx;
        Ui.bg(() -> {
            try {
                final List<Models.Video> data = BiliApi.recommend(fi);
                recCache = data;
                Ui.ui(() -> {
                    if (index == 0) renderVideos(data);
                });
            } catch (Throwable t) {
                Ui.ui(() -> {
                    if (index == 0) error(t);
                });
            }
        });
    }

    private void loadRanking() {
        if (rankCache != null && !rankCache.isEmpty()) {
            renderVideos(rankCache);
            return;
        }
        loading("正在加载热门…");
        Ui.bg(() -> {
            try {
                final List<Models.Video> data = BiliApi.ranking();
                rankCache = data;
                Ui.ui(() -> {
                    if (index == 1) renderVideos(data);
                });
            } catch (Throwable t) {
                Ui.ui(() -> {
                    if (index == 1) error(t);
                });
            }
        });
    }

    private void loadDynamic() {
        if (!Net.logged()) {
            clear();
            list.addView(Cards.empty(this, "关注动态需要先登录"));
            TextView login = Ui.accentButton(this, "扫码登录");
            login.setOnClickListener(v -> startActivity(new Intent(this, LoginActivity.class)));
            LinearLayout row = Ui.row(this);
            row.setGravity(Gravity.CENTER);
            row.addView(login, Ui.lp(Ui.dp(this, 100), Ui.dp(this, 30)));
            list.addView(row);
            return;
        }
        if (dynCache != null && !dynCache.isEmpty()) {
            renderVideos(dynCache);
            return;
        }
        loading("正在加载关注动态…");
        Ui.bg(() -> {
            try {
                final List<Models.Video> data = BiliApi.dynamics();
                dynCache = data;
                Ui.ui(() -> {
                    if (index == 2) renderVideos(data);
                });
            } catch (Throwable t) {
                Ui.ui(() -> {
                    if (index == 2) error(t);
                });
            }
        });
    }

    /* ---------------- 我的 ---------------- */

    private void showMe() {
        clear();
        if (user == null) {
            list.addView(Cards.empty(this, "正在读取账号信息…"));
            Ui.bg(() -> {
                try {
                    final Models.User u = BiliApi.nav();
                    if (u.login) {
                        try {
                            long[] rel = BiliApi.relationStat(u.mid);
                            u.following = rel[0];
                            u.follower = rel[1];
                        } catch (Throwable ignored) {
                        }
                    }
                    user = u;
                    Ui.ui(() -> {
                        if (index == 3) renderMe();
                    });
                } catch (Throwable t) {
                    Ui.ui(() -> {
                        if (index == 3) renderMe();
                    });
                }
            });
            return;
        }
        renderMe();
    }

    private void renderMe() {
        clear();
        Models.User u = user == null ? new Models.User() : user;

        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 16));
        have(card, 10);
        ImageView face = new Cards.RoundImageView(this, 22);
        face.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(u.face, face, Ui.dp(this, 48));
        card.addView(face, Ui.lp(Ui.dp(this, 46), Ui.dp(this, 46)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 9), 0, 0, 0);
        col.addView(Ui.bold(this, u.login ? (u.name.isEmpty() ? "已登录" : u.name) : "未登录", 12, Ui.TEXT));
        String sub = u.login
                ? ("Lv" + u.level + (u.vip ? " · 大会员" : "") + " · 硬币 " + u.coin)
                : "登录后可同步关注、历史与互动";
        TextView subTv = Ui.text(this, sub, 9, Ui.SUB);
        subTv.setPadding(0, Ui.dp(this, 3), 0, 0);
        col.addView(subTv);
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        list.addView(card, Cards.fullWidth(this, 2));

        if (!u.login) {
            TextView login = Ui.accentButton(this, "扫码登录");
            login.setOnClickListener(v -> startActivity(new Intent(this, LoginActivity.class)));
            list.addView(login, top(8));
        } else {
            LinearLayout stats = Ui.row(this);
            stats.setBackground(Ui.glass(this, 14));
            have(stats, 8);
            stats.addView(stat("关注", Ui.num(u.following)), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            stats.addView(stat("粉丝", Ui.num(u.follower)), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            stats.addView(stat("硬币", String.valueOf(u.coin)), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            list.addView(stats, Cards.fullWidth(this, 6));
        }

        LinearLayout menu = Ui.col(this);
        menu.addView(entry("消息中心", v -> {
            if (!Net.logged()) {
                Ui.toast(this, "请先登录");
                return;
            }
            startActivity(new Intent(this, MessagesActivity.class));
        }));
        menu.addView(entry("推荐直播", v -> startActivity(FeedActivity.intent(this, "live", "推荐直播", 0, ""))));
        menu.addView(entry("入站必刷", v -> startActivity(FeedActivity.intent(this, "precious", "入站必刷", 0, ""))));
        menu.addView(entry("收藏夹", v -> {
            if (!Net.logged()) {
                Ui.toast(this, "请先登录");
                return;
            }
            startActivity(FeedActivity.intent(this, "favfolders", "收藏夹", u.mid, ""));
        }));
        menu.addView(entry("追番 / 追剧", v -> {
            if (!Net.logged()) {
                Ui.toast(this, "请先登录");
                return;
            }
            startActivity(FeedActivity.intent(this, "bangumi", "追番", u.mid, "1"));
        }));
        menu.addView(entry("稍后再看", v -> {
            if (!Net.logged()) {
                Ui.toast(this, "请先登录");
                return;
            }
            startActivity(FeedActivity.intent(this, "watchlater", "稍后再看", 0, ""));
        }));
        menu.addView(entry("我的关注", v -> {
            if (!Net.logged()) {
                Ui.toast(this, "请先登录");
                return;
            }
            startActivity(FeedActivity.intent(this, "follow", "我的关注", u.mid, ""));
        }));
        menu.addView(entry("设置 / 账号与备份", v -> startActivity(new Intent(this, SettingsActivity.class))));
        menu.addView(entry("观看历史", v -> {
            if (!Net.logged()) {
                Ui.toast(this, "请先登录");
                return;
            }
            startActivity(new Intent(this, HistoryActivity.class));
        }));
        menu.addView(entry("清晰度：" + qualityLabel(), v -> pickQuality()));
        menu.addView(entry("主题：" + (Ui.isLight() ? "浅色" : "深色"), v -> pickTheme()));
        menu.addView(entry("界面与字体：" + Ui.scaleSummary(), v -> pickScale()));
        menu.addView(entry("检查更新", v -> Ui.toast(this, "当前版本 1.0")));
        if (u.login) {
            menu.addView(entry("退出登录", v -> confirmLogout()));
        }
        list.addView(menu, Cards.fullWidth(this, 6));

        TextView foot = Ui.text(this, "BiliWatch 1.0 · 非官方客户端", 8, Ui.SUB);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, Ui.dp(this, 10), 0, 0);
        list.addView(foot);
    }

    private void have(View v, int dp) {
        v.setPadding(Ui.dp(this, dp), Ui.dp(this, dp), Ui.dp(this, dp), Ui.dp(this, dp));
    }

    private View stat(String label, String value) {
        LinearLayout col = Ui.col(this);
        col.setGravity(Gravity.CENTER);
        col.addView(Ui.bold(this, value, 13, Ui.TEXT));
        TextView t = Ui.text(this, label, 8, Ui.SUB);
        t.setGravity(Gravity.CENTER);
        col.addView(t);
        return col;
    }

    private View entry(String label, View.OnClickListener click) {
        LinearLayout row = Ui.row(this);
        row.setBackground(Ui.glass(this, 12));
        row.setPadding(Ui.dp(this, 9), Ui.dp(this, 7), Ui.dp(this, 9), Ui.dp(this, 7));
        row.setLayoutParams(Cards.fullWidth(this, 5));
        TextView t = Ui.text(this, label, 10, Ui.TEXT);
        row.addView(t, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        row.addView(Ui.text(this, "›", 12, Ui.SUB));
        row.setOnClickListener(click);
        return row;
    }

    private LinearLayout.LayoutParams top(int dp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 32));
        lp.topMargin = Ui.dp(this, dp);
        return lp;
    }

    private String qualityLabel() {
        int qn = Prefs.getInt("quality", 32);
        if (qn <= 16) return "360P 省流";
        if (qn <= 32) return "480P 均衡";
        return "720P 清晰";
    }

    private void pickQuality() {
        final int[] values = {16, 32, 64};
        String[] items = {"360P 省流（最流畅）", "480P 均衡（推荐）", "720P 清晰（较吃配置）"};
        int cur = Prefs.getInt("quality", 32);
        int checked = cur <= 16 ? 0 : (cur <= 32 ? 1 : 2);
        new AlertDialog.Builder(this)
                .setTitle("默认清晰度")
                .setSingleChoiceItems(items, checked, (d, which) -> {
                    Prefs.setInt("quality", values[which]);
                    d.dismiss();
                    showTab(3);
                })
                .show();
    }

    private void pickTheme() {
        String[] items = {"深色", "浅色"};
        new AlertDialog.Builder(this)
                .setTitle("主题")
                .setSingleChoiceItems(items, Ui.isLight() ? 1 : 0, (d, which) -> {
                    Prefs.setBool("light", which == 1);
                    Ui.applyMetrics(this);
                    d.dismiss();
                    recreate();
                })
                .show();
    }

    private void pickScale() {
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 4));
        final TextView info = Ui.text(this, Ui.scaleSummary(), 10, Ui.SUB);
        box.addView(info);

        final SeekBar uiBar = bar(Math.round(Ui.getUiScale(this) * 100));
        final SeekBar fontBar = bar(Math.round(Ui.getFontScale(this) * 100));
        box.addView(Ui.text(this, "界面大小", 9, Ui.TEXT));
        box.addView(uiBar, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 34)));
        box.addView(Ui.text(this, "字体大小", 9, Ui.TEXT));
        box.addView(fontBar, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 34)));

        SeekBar.OnSeekBarChangeListener l = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                info.setText("界面 " + (60 + uiBar.getProgress()) + "% · 字体 "
                        + (60 + fontBar.getProgress()) + "%   （应用后重启界面）");
            }

            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        };
        uiBar.setOnSeekBarChangeListener(l);
        fontBar.setOnSeekBarChangeListener(l);

        new AlertDialog.Builder(this)
                .setTitle("界面与字体")
                .setView(box)
                .setPositiveButton("应用", (d, w) -> {
                    Ui.setScale(this, (60 + uiBar.getProgress()) / 100f,
                            (60 + fontBar.getProgress()) / 100f);
                    recreate();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    /** 0~140 对应 60%~200%。 */
    private SeekBar bar(int percent) {
        SeekBar b = new SeekBar(this);
        b.setMax(140);
        b.setProgress(Math.max(0, Math.min(140, percent - 60)));
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            b.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
            b.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
        }
        return b;
    }

    private void confirmLogout() {
        new AlertDialog.Builder(this)
                .setTitle("退出登录")
                .setMessage("将清除本机保存的登录态，关注与历史需要重新登录。")
                .setPositiveButton("退出", (d, w) -> {
                    Net.logout();
                    user = null;
                    recCache = null;
                    dynCache = null;
                    showTab(3);
                })
                .setNegativeButton("取消", null)
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (index == 3) {
            user = null;
            showTab(3);
        }
    }

    @Override
    public void onBackPressed() {
        if (index != 0) {
            showTab(0);
            return;
        }
        super.onBackPressed();
    }
}
