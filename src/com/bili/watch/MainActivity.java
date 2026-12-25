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
    private static final String[] TAB_NAMES = {"推荐", "排行", "关注", "我的"};

    private TextView titleTv;
    private TextView clockTv;
    private TextView battTv;
    private boolean loadingMore = false;
    private final android.os.Handler clockHandler = new android.os.Handler();
    private LinearLayout list;
    private ScrollView scroll;
    private TextView pullHint;
    private LinearLayout playBar;
    private TextView playBarTv;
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
        if (!Prefs.get("lock_pin", "").isEmpty() && !LockActivity.isUnlocked()) {
            startActivity(new Intent(this, LockActivity.class));
        }
        tickClock();
        showTab(getIntent().getIntExtra("tab", Prefs.getInt("home_tab", 0)));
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
        if (intent.getBooleanExtra("restart_language", false)) {
            recreate();
            return;
        }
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
        battTv = Ui.text(this, "…%", 8f, Ui.SUB);
        battTv.setPadding(Ui.dp(this, 5), 0, Ui.dp(this, 4), 0);
        top.addView(battTv);
        clockTv = Ui.text(this, hhmm(), 11, Ui.TEXT);
        top.addView(clockTv);
        page.addView(top);

        View sep = new View(this);
        sep.setBackgroundColor(0x22FFFFFF);
        page.addView(sep, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 1)));

        // 播放器在后台“消失”时的救生索：声音还在就一定有这条，点一下回到播放器
        playBar = Ui.row(this);
        playBar.setGravity(Gravity.CENTER_VERTICAL);
        playBar.setBackground(Ui.glass(this, 10));
        playBar.setPadding(Ui.dp(this, 7), Ui.dp(this, 3), Ui.dp(this, 4), Ui.dp(this, 3));
        playBarTv = Ui.bold(this, "", 8.5f, Ui.TEXT);
        playBarTv.setSingleLine(true);
        playBarTv.setEllipsize(android.text.TextUtils.TruncateAt.MARQUEE);
        playBarTv.setMarqueeRepeatLimit(-1);
        playBarTv.setSelected(true);
        playBar.addView(playBarTv, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView stopBtn = Ui.iconText(this, "close", "", 11f, Ui.SUB);
        stopBtn.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 3), 0);
        stopBtn.setOnClickListener(v -> {
            PlayerActivity.hardStop();
            playBar.setVisibility(View.GONE);
        });
        playBar.addView(stopBtn, new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));
        playBar.setVisibility(View.GONE);
        playBar.setOnClickListener(v -> {
            if (!PlayerActivity.bringBack(this)) {
                playBar.setVisibility(View.GONE);
                Ui.toast(this, "播放器已经关了");
            }
        });
        page.addView(playBar, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 26)));

        pullHint = Ui.text(this, "下拉刷新", 8, Ui.SUB);
        pullHint.setGravity(Gravity.CENTER);
        pullHint.setVisibility(View.GONE);
        pullHint.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 3));
        page.addView(pullHint, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.getViewTreeObserver().addOnScrollChangedListener(() -> {
            if (index != 0 || loadingMore || recCache == null) return;
            if (list.getHeight() <= 0 || scroll.getHeight() <= 0) return;
            if (scroll.getScrollY() + scroll.getHeight() >= list.getHeight() - Ui.dp(this, 40)) {
                loadMoreRec();
            }
        });
        scroll.setOnTouchListener(new View.OnTouchListener() {
            float downY = 0;
            boolean armed = false;
            final float th = Ui.dp(MainActivity.this, 46);

            @Override
            public boolean onTouch(View v, android.view.MotionEvent e) {
                switch (e.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        downY = e.getY();
                        armed = scroll.getScrollY() <= 0;
                        break;
                    case android.view.MotionEvent.ACTION_MOVE:
                        if (!armed) break;
                        float dy = e.getY() - downY;
                        if (scroll.getScrollY() > 0 || dy <= 0) {
                            if (pullHint != null) pullHint.setVisibility(View.GONE);
                            break;
                        }
                        if (dy > Ui.dp(MainActivity.this, 12)) {
                            if (pullHint != null) {
                                pullHint.setVisibility(View.VISIBLE);
                                pullHint.setText(dy >= th ? "松开刷新" : "下拉刷新");
                                pullHint.setTextColor(dy >= th ? Ui.ACCENT : Ui.SUB);
                            }
                            // 轻微跟随手指，给出下拉手感
                            list.setTranslationY(Math.min(dy * 0.45f, th * 1.2f));
                        }
                        break;
                    case android.view.MotionEvent.ACTION_UP:
                    case android.view.MotionEvent.ACTION_CANCEL:
                        float upDy = e.getY() - downY;
                        boolean fire = armed && scroll.getScrollY() <= 0 && upDy >= th;
                        armed = false;
                        if (list != null) list.animate().translationY(0).setDuration(120).start();
                        if (pullHint != null) {
                            if (fire) {
                                pullHint.setVisibility(View.VISIBLE);
                                pullHint.setText(Lang.t("刷新中…"));
                                pullHint.setTextColor(Ui.ACCENT);
                            } else {
                                pullHint.setVisibility(View.GONE);
                            }
                        }
                        if (fire) refreshCurrent();
                        break;
                }
                return false;
            }
        });
        list = Ui.col(this);
        list.setPadding(0, 0, 0, Ui.dp(this, 22));
        scroll.addView(list, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private String hhmm() {
        String fmt = Prefs.getBool("clock_24", true) ? "HH:mm" : "h:mm";
        return new SimpleDateFormat(fmt, Locale.CHINA).format(new Date());
    }

    private void tickClock() {
        if (clockTv != null) clockTv.setText(hhmm());
        if (battTv != null) {
            int pct = -1;
            try {
                android.content.Intent b = registerReceiver(null,
                        new android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED));
                if (b != null) {
                    int lv = b.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1);
                    int sc = b.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1);
                    if (lv >= 0 && sc > 0) pct = lv * 100 / sc;
                    boolean chg = b.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, 0)
                            == android.os.BatteryManager.BATTERY_STATUS_CHARGING;
                    battTv.setText(pct < 0 ? "" : (chg ? "⚡" : "") + pct + "%");
                    battTv.setTextColor(pct >= 0 && pct <= 15 ? 0xFFFF7043 : Ui.SUB);
                }
            } catch (Throwable ignored) {
            }
        }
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
        if (pullHint != null) pullHint.setVisibility(View.GONE);
        if (scroll != null) scroll.scrollTo(0, 0);
    }

    private void loading(String text) {
        clear();
        list.addView(Cards.empty(this, text));
    }

    private void error(Throwable t) {
        final String msg = t == null ? "加载失败" : (Ui.msg(t, "加载失败"));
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
            if (isHidden(v.bvid) || isHiddenUp(v.mid)) continue;
            final int qidx = qi++;
            View row = Cards.video(this, v, x -> {
                PlayQueue.index = qidx;
                openDetail(v);
            });
            final Models.Video vv = v;
            Ui.longPress(row, x -> {
                longPressMenu(vv);
                return true;
            });
            list.addView(row, Cards.fullWidth(this, 5));
        }
    }

    /** 首页卡片长按：稍后再看 / 不感兴趣 / 复制 BV / 看 UP 主。 */
    private void longPressMenu(final Models.Video v) {
        String[] items = {"稍后再看", "不感兴趣", "屏蔽此 UP 主", "复制 BV 号", "看 UP 主"};
        Sheet.list(this, Ui.ellipsis(v.title, 18), items, -1, which -> {
            if (which == 0) {
                Ui.bg(() -> {
                    String err = null;
                    try {
                        BiliApi.addWatchLater(v.aid);
                    } catch (Throwable t) {
                        err = t.getMessage();
                    }
                    final String e = err;
                    Ui.ui(() -> Ui.toast(this, e == null ? "已加入稍后再看" : "失败：" + e));
                });
            } else if (which == 1) {
                hideVideo(v);
            } else if (which == 2) {
                blockUp(v);
            } else if (which == 3) {
                Ui.copyToClipboard(this, v.bvid);
                Ui.toast(this, "已复制 " + v.bvid);
            } else if (which == 4) {
                if (v.mid > 0) startActivity(SpaceActivity.intent(this, v.mid, v.owner));
                else Ui.toast(this, "没有 UP 信息");
            }
        });
    }

    /** 推荐流滑到底自动续一页（同一次刷新批次内换 fresh_idx）。 */
    private void loadMoreRec() {
        if (loadingMore) return;
        loadingMore = true;
        final int fi = ++freshIdx;
        Ui.bg(() -> {
            List<Models.Video> more = null;
            try {
                more = BiliApi.recommend(fi);
            } catch (Throwable ignored) {
            }
            final List<Models.Video> fm = more;
            Ui.ui(() -> {
                loadingMore = false;
                if (index != 0 || fm == null || fm.isEmpty()) return;
                if (recCache == null) recCache = new java.util.ArrayList<>();
                recCache.addAll(fm);
                if (PlayQueue.items != null) PlayQueue.items.addAll(fm);
                for (Models.Video v : fm) {
                    if (isHidden(v.bvid) || isHiddenUp(v.mid)) continue;
                    final int qidx = PlayQueue.items == null ? 0 : PlayQueue.items.indexOf(v);
                    View row = Cards.video(this, v, x -> {
                        PlayQueue.index = qidx;
                        openDetail(v);
                    });
                    final Models.Video vv = v;
                    Ui.longPress(row, x -> {
                        longPressMenu(vv);
                        return true;
                    });
                    list.addView(row, Cards.fullWidth(this, 5));
                }
            });
        });
    }

    private boolean isHidden(String bvid) {
        String hidden = Prefs.get("hidden_bvids", "");
        return !hidden.isEmpty() && ("|" + hidden + "|").contains("|" + bvid + "|");
    }

    private boolean isHiddenUp(long mid) {
        String hidden = Prefs.get("hidden_mids", "");
        return mid > 0 && !hidden.isEmpty()
                && ("|" + hidden + "|").contains("|" + mid + "|");
    }

    /** 首页里把某个 UP 主的推荐整条屏蔽掉，比逐条不感兴趣省事。 */
    private void blockUp(final Models.Video v) {
        if (v.mid <= 0) {
            Ui.toast(this, "没有 UP 信息");
            return;
        }
        Sheet.confirm(this, Ui.ellipsis(v.owner, 16), "首页不再推荐这位 UP 主？", "屏蔽", () -> {
            if (!isHiddenUp(v.mid)) {
                String hidden = Prefs.get("hidden_mids", "");
                hidden = hidden.isEmpty() ? String.valueOf(v.mid) : hidden + "|" + v.mid;
                Prefs.set("hidden_mids", hidden);
            }
            Ui.toast(this, "已屏蔽，可在设置里恢复");
            showTab(index);
        });
    }

    private void hideVideo(Models.Video v) {
        Sheet.confirm(this, Ui.ellipsis(v.title, 22), "在本机隐藏这条推荐？", "不感兴趣", () -> {
                    String hidden = Prefs.get("hidden_bvids", "");
                    if (!isHidden(v.bvid)) {
                        hidden = hidden.isEmpty() ? v.bvid : hidden + "|" + v.bvid;
                        Prefs.set("hidden_bvids", hidden);
                    }
            Ui.toast(this, "已隐藏，长按可继续标记");
            showTab(index);
        });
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
        loading("正在加载排行榜…");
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
                : "登录后同步关注与历史";
        TextView subTv = Ui.text(this, sub, 9, Ui.SUB);
        subTv.setPadding(0, Ui.dp(this, 3), 0, 0);
        col.addView(subTv);
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.addView(Ui.text(this, "账号 ›", 8.5f, Ui.ACCENT));
        card.setOnClickListener(v -> startActivity(new Intent(this,
                u.login ? AccountsActivity.class : LoginActivity.class)));
        list.addView(card, Cards.fullWidth(this, 2));

        if (!u.login) {
            TextView login = Ui.accentButton(this, "扫码登录");
            login.setOnClickListener(v -> startActivity(new Intent(this, LoginActivity.class)));
            list.addView(login, top(8));
        } else {
            LinearLayout stats = Ui.row(this);
            stats.setBackground(Ui.glass(this, 14));
            have(stats, 8);
            View fw = stat("关注", Ui.num(u.following));
            fw.setOnClickListener(v -> startActivity(FeedActivity.intent(this, "follow", "我的关注", u.mid, "")));
            stats.addView(fw, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            View fs = stat("粉丝", Ui.num(u.follower));
            fs.setOnClickListener(v -> startActivity(FeedActivity.intent(this, "fans", "我的粉丝", u.mid, "")));
            stats.addView(fs, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            stats.addView(stat("硬币", String.valueOf(u.coin)), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            list.addView(stats, Cards.fullWidth(this, 6));

            // 账号框入口：切换账号 / 签到，和菜单顶部账号框进的是同一个页面
            LinearLayout quick = Ui.row(this);
            TextView sw = Ui.accentButton(this, "账号切换");
            sw.setOnClickListener(v -> startActivity(new Intent(this, AccountsActivity.class)));
            quick.addView(sw, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            TextView ck = Ui.accentButton(this, "账号签到");
            LinearLayout.LayoutParams cklp = Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            cklp.leftMargin = Ui.dp(this, 6);
            ck.setOnClickListener(v -> startActivity(CheckinActivity.intent(this)));
            quick.addView(ck, cklp);
            list.addView(quick, Cards.fullWidth(this, 6));
        }

        LinearLayout menu = Ui.col(this);
        menu.addView(entry("设置", v -> startActivity(new Intent(this, SettingsActivity.class))));
        if (u.login) {
            menu.addView(entry("退出登录", v -> confirmLogout()));
        }
        list.addView(menu, Cards.fullWidth(this, 6));

        TextView foot = Ui.text(this, "BiliWatch " + Update.myName(this) + " · 非官方客户端", 8, Ui.SUB);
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
        String icon = "sliders";
        if (label.contains("账号")) icon = "user";
        else if (label.contains("设置")) icon = "gear";
        else if (label.contains("关于")) icon = "info";
        else if (label.contains("退出")) icon = "exit";
        else if (label.contains("签名")) icon = "sign";
        else if (label.contains("缓存")) icon = "download";
        return entry(icon, label, click);
    }

    private View entry(String glyph, String label, View.OnClickListener click) {
        View row = Ui.actionRow(this, glyph, label, null, click);
        row.setLayoutParams(Cards.fullWidth(this, 5));
        return row;
    }

    private LinearLayout.LayoutParams top(int dp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 32));
        lp.topMargin = Ui.dp(this, dp);
        return lp;
    }

    private String qualityLabel() {
        int qn = Prefs.qn(this);
        if (qn <= 16) return "360P 省流";
        if (qn <= 32) return "480P 均衡";
        return "720P 清晰";
    }

    private void pickQuality() {
        final int[] values = {16, 32, 64};
        String[] items = {"360P 省流", "480P 均衡", "720P 清晰"};
        int cur = Prefs.getInt("quality", 32);
        int checked = cur <= 16 ? 0 : (cur <= 32 ? 1 : 2);
        Sheet.list(this, "默认清晰度", items, checked, which -> {
            Prefs.setInt("quality", values[which]);
            showTab(3);
        });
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
        Sheet.confirm(this, "退出登录", "将清除登录态，需重新登录", "退出", () -> {
            Net.logout();
            user = null;
            recCache = null;
            dynCache = null;
            showTab(3);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshPlayBar();
        if (Ui.scaleDirty(this)) {
            recreate();
            return;
        }
        if (index == 3) {
            user = null;
            showTab(3);
        }
    }

    /** 有声音还在放就显示「正在播放」条：点回播放器，右侧叉号彻底停掉。 */
    private void refreshPlayBar() {
        if (playBar == null) return;
        if (PlayerActivity.liveOn()) {
            String t = PlayerActivity.liveName();
            playBarTv.setText((PlayerActivity.nowBehind() ? "后台播放 · " : "正在播放 · ")
                    + (t == null || t.isEmpty() ? "BiliWatch" : t));
            playBar.setVisibility(View.VISIBLE);
        } else {
            playBar.setVisibility(View.GONE);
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
