package com.bili.watch.youtube;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * YouTube 扩展主界面：原生控件 + InnerTube 接口，完全不创建 WebView。
 * 浏览、搜索、频道、播放列表、历史、订阅都在这里；播放交给主程序 BiliWatch 的播放器。
 */
public class YouTubeActivity extends Activity {
    static final int K_HOME = 0, K_TREND = 1, K_SUBS = 2, K_SEARCH = 3, K_CHANNEL = 4,
            K_PLAYLIST = 5, K_HISTORY = 6, K_LATER = 7, K_LIKED = 8, K_PLAYLISTS = 9, K_NOTIFY = 10;

    private FrameLayout root, stage;
    private LinearLayout main, tabs, list;
    private ScrollView scroll;
    private EditText query;
    private TextView title;
    private ProgressBar bar;
    private LinearLayout searchBar;
    private final TextView[] tabViews = new TextView[4];
    private final ImageView[] tabIcons = new ImageView[4];
    private FrameLayout overlay;
    private SharedPreferences prefs;

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Yt yt;

    private int kind = K_HOME;
    /** 首页对新访客只给一句「搜索视频开启之旅」，空的时候自动退成搜索，续页也要走 search。 */
    private boolean homeAlt;
    static final String HOME_Q = "音乐";
    static final String TREND_Q = "热门";
    private String arg = "";
    private String cont;
    private boolean loading;
    private int seq;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("youtube_ext", MODE_PRIVATE);
        yt = new Yt(this);
        YtImg.init(getCacheDir());
        hideSystemUi();
        getWindow().setBackgroundDrawable(new ColorDrawable(YtTheme.BG));
        build();
        selectTab(0);
        String direct = directTarget(getIntent());
        if (direct != null) {
            openVideo(direct, "");
        } else {
            show(K_HOME, "", "首页");
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        String id = directTarget(intent);
        if (id != null) openVideo(id, "");
    }

    /** 支持主应用传 youtube_id / youtube_url，也支持系统「用其他应用打开」YouTube 链接。 */
    private String directTarget(Intent i) {
        if (i == null) return null;
        String id = i.getStringExtra("youtube_id");
        if (id != null && !id.isEmpty()) return id;
        String u = i.getStringExtra("youtube_url");
        if (u == null) u = i.getDataString();
        if (u == null) return null;
        String vid = idOf(Uri.parse(u));
        return vid == null || vid.isEmpty() ? null : vid;
    }

    static String idOf(Uri u) {
        if (u == null) return "";
        String host = u.getHost() == null ? "" : u.getHost().toLowerCase();
        String p = u.getPath() == null ? "" : u.getPath();
        if (host.endsWith("youtu.be")) return p.replace("/", "");
        if (p.startsWith("/watch")) {
            String v = u.getQueryParameter("v");
            return v == null ? "" : v;
        }
        if (p.startsWith("/shorts/")) return p.substring("/shorts/".length());
        if (p.startsWith("/embed/")) return p.substring("/embed/".length());
        if (p.startsWith("/live/")) return p.substring("/live/".length());
        return "";
    }

    private void hideSystemUi() {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        View d = getWindow().getDecorView();
        d.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        if (Build.VERSION.SDK_INT >= 28) {
            getWindow().getAttributes().layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
    }

    /* ---------------- 骨架 ---------------- */

    private void build() {
        root = new FrameLayout(this);
        main = YtTheme.col(this);
        main.setBackgroundColor(YtTheme.BG);

        LinearLayout top = YtTheme.row(this);
        top.setPadding(YtTheme.dp(this, 4), YtTheme.dp(this, 2),
                YtTheme.dp(this, 4), YtTheme.dp(this, 2));
        top.setBackgroundColor(0xFF11151D);
        ImageView back = YtTheme.icon(this, R.drawable.back, 15);
        back.setOnClickListener(v -> onBack());
        top.addView(back);
        title = YtTheme.bold(this, "YouTube", 9.5f, YtTheme.TEXT);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setPadding(YtTheme.dp(this, 4), 0, YtTheme.dp(this, 2), 0);
        top.addView(title, YtTheme.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        ImageView refresh = YtTheme.icon(this, R.drawable.refresh, 15);
        refresh.setOnClickListener(v -> reload());
        top.addView(refresh);
        top.addView(YtTheme.gap(this, 5, 1));
        ImageView search = YtTheme.icon(this, R.drawable.search, 16);
        search.setOnClickListener(v -> toggleSearch());
        top.addView(search);
        top.addView(YtTheme.gap(this, 5, 1));
        ImageView more = YtTheme.icon(this, R.drawable.more, 16);
        more.setOnClickListener(v -> showMenu());
        top.addView(more);
        main.addView(top, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, YtTheme.dp(this, 28)));

        searchBar = YtTheme.row(this);
        searchBar.setVisibility(View.GONE);
        searchBar.setBackgroundColor(0xFF171C25);
        searchBar.setPadding(YtTheme.dp(this, 5), YtTheme.dp(this, 2),
                YtTheme.dp(this, 5), YtTheme.dp(this, 2));
        query = new EditText(this);
        query.setSingleLine(true);
        query.setTextSize(9);
        query.setTextColor(YtTheme.TEXT);
        query.setHintTextColor(YtTheme.SUB);
        query.setHint("搜索 YouTube");
        query.setBackground(YtTheme.stroke(YtTheme.CARD2, YtTheme.LINE, 8, this));
        query.setPadding(YtTheme.dp(this, 6), 0, YtTheme.dp(this, 6), 0);
        query.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        query.setInputType(InputType.TYPE_CLASS_TEXT);
        query.setOnEditorActionListener((v, action, e) -> {
            if (action == EditorInfo.IME_ACTION_SEARCH
                    || (e != null && e.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                doSearch();
                return true;
            }
            return false;
        });
        searchBar.addView(query, YtTheme.lp(0, YtTheme.dp(this, 26), 1));
        TextView go = YtTheme.bold(this, "搜索", 9, YtTheme.ACCENT);
        go.setGravity(Gravity.CENTER);
        go.setPadding(YtTheme.dp(this, 8), 0, YtTheme.dp(this, 2), 0);
        go.setOnClickListener(v -> doSearch());
        searchBar.addView(go);
        main.addView(searchBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, YtTheme.dp(this, 30)));

        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setVisibility(View.INVISIBLE);
        if (Build.VERSION.SDK_INT >= 21) {
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(YtTheme.ACCENT));
        }
        main.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, YtTheme.dp(this, 2)));

        stage = new FrameLayout(this);
        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setBackgroundColor(YtTheme.BG);
        list = YtTheme.col(this);
        list.setPadding(YtTheme.dp(this, 4), YtTheme.dp(this, 3),
                YtTheme.dp(this, 4), YtTheme.dp(this, 8));
        scroll.addView(list, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        stage.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        main.addView(stage, YtTheme.lp(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        tabs = YtTheme.row(this);
        tabs.setBackgroundColor(0xFF11151D);
        tabs.setPadding(YtTheme.dp(this, 2), 0, YtTheme.dp(this, 2), 0);
        tabs.addView(tab(0, "首页", R.drawable.nav_home));
        tabs.addView(tab(1, "热门", R.drawable.fire));
        tabs.addView(tab(2, "订阅", R.drawable.nav_message));
        tabs.addView(tab(3, "我的", R.drawable.nav_me));
        main.addView(tabs, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, YtTheme.dp(this, 31)));

        root.addView(main, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
    }

    private View tab(final int idx, String label, int icon) {
        LinearLayout col = YtTheme.col(this);
        col.setGravity(Gravity.CENTER);
        col.setPadding(0, YtTheme.dp(this, 2), 0, YtTheme.dp(this, 1));
        ImageView im = YtTheme.icon(this, icon, 14);
        col.addView(im);
        TextView tv = YtTheme.text(this, label, 7.5f, YtTheme.SUB);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(0, YtTheme.dp(this, 1), 0, 0);
        col.addView(tv);
        col.setOnClickListener(v -> {
            selectTab(idx);
            if (idx == 0) show(K_HOME, "", "首页");
            else if (idx == 1) show(K_TREND, "", "热门");
            else if (idx == 2) show(K_SUBS, "", "订阅");
            else {
                selectTab(3);
                showAccount();
            }
        });
        tabViews[idx] = tv;
        tabIcons[idx] = im;
        col.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1));
        return col;
    }

    private void selectTab(int idx) {
        for (int i = 0; i < 4; i++) {
            int color = i == idx ? YtTheme.ACCENT : YtTheme.SUB;
            tabViews[i].setTextColor(color);
            tabIcons[i].setColorFilter(color);
        }
    }

    /* ---------------- 列表加载 ---------------- */

    private void show(int k, String a, String heading) {
        kind = k;
        arg = a == null ? "" : a;
        title.setText(heading);
        cont = null;
        list.removeAllViews();
        load(false);
    }

    private void reload() {
        if (kind == K_SEARCH && !arg.isEmpty()) {
            cont = null;
            list.removeAllViews();
            load(false);
        } else if (kind == K_CHANNEL || kind == K_PLAYLIST) {
            cont = null;
            list.removeAllViews();
            load(false);
        } else {
            show(kind, arg, title.getText().toString());
        }
    }

    private void load(final boolean append) {
        if (loading) return;
        loading = true;
        final int my = ++seq;
        bar.setVisibility(View.VISIBLE);
        bar.setProgress(0);
        if (!append) {
            list.removeAllViews();
            list.addView(note("正在加载…", YtTheme.SUB));
        }
        final String useCont = append ? cont : null;
        if (!append) homeAlt = false;
        io.execute(() -> {
            YtFeed f = null;
            String err = null;
            try {
                JSONObject resp = null;
                switch (kind) {
                    case K_HOME:
                        resp = homeAlt
                                ? yt.search(HOME_Q, useCont)
                                : yt.browse("FEwhat_to_watch", null, useCont);
                        break;
                    case K_TREND:
                        // 2026 年 YouTube 已下线「热门」页（FEtrending 直接 400），改用搜索兜住
                        resp = yt.search(TREND_Q, useCont);
                        break;
                    case K_SUBS:
                        resp = yt.browse("FEsubscriptions", null, useCont);
                        break;
                    case K_NOTIFY:
                        resp = yt.browse("FEnotifications_inbox", null, useCont);
                        break;
                    case K_HISTORY:
                        resp = yt.browse("FEhistory", null, useCont);
                        break;
                    case K_LATER:
                        resp = yt.browse("VLWL", null, useCont);
                        break;
                    case K_LIKED:
                        resp = yt.browse("VLLL", null, useCont);
                        break;
                    case K_PLAYLISTS:
                        resp = yt.browse("FEplaylists", null, useCont);
                        break;
                    case K_CHANNEL:
                        resp = yt.browseChannel(arg, useCont);
                        break;
                    case K_PLAYLIST:
                        resp = yt.browse("VL" + arg, null, useCont);
                        break;
                    case K_SEARCH:
                        resp = yt.search(arg, useCont);
                        break;
                    default:
                        resp = yt.browse("FEwhat_to_watch", null, useCont);
                }
                f = YtFeed.of(resp);
                // 首页空（新访客/无历史）→ 退成一组搜索，至少能看能点
                if (kind == K_HOME && f.items.isEmpty() && useCont == null) {
                    YtFeed alt = YtFeed.of(yt.search(HOME_Q, null));
                    if (!alt.items.isEmpty()) {
                        f = alt;
                        homeAlt = true;
                    }
                }
            } catch (Throwable t) {
                err = t.getMessage() == null ? "网络异常" : t.getMessage();
            }
            final YtFeed feed = f;
            final String e = err;
            ui.post(() -> {
                if (my != seq) return;
                loading = false;
                bar.setVisibility(View.INVISIBLE);
                if (e != null || feed == null) {
                    if (!append) {
                        list.removeAllViews();
                        boolean loginHint = needsLogin(kind) && e != null
                                && (e.contains("401") || e.contains("403"));
                        list.addView(errorRow(loginHint
                                ? "这一栏要登录：菜单 → 账号与 Cookie，粘贴浏览器 Cookie 后再试"
                                : "加载失败：" + e, () -> load(false)));
                    } else {
                        toast(e);
                    }
                    return;
                }
                cont = feed.cont;
                if (!append) list.removeAllViews();
                else if (list.getChildCount() > 0
                        && list.getChildAt(list.getChildCount() - 1) instanceof TextView) {
                    list.removeViewAt(list.getChildCount() - 1);
                }
                if (feed.items.isEmpty() && !append) {
                    String tip = needsLogin(kind) && !yt.logged()
                            ? "这一栏需要登录。点右上角菜单 → 账号与 Cookie，粘贴浏览器 Cookie 后即可用。"
                            : "这里现在没有内容，换个栏目或点右上角刷新试试。";
                    list.addView(note(tip, YtTheme.SUB));
                    return;
                }
                for (YtItem it : feed.items) addRow(it);
                if (cont != null) list.addView(moreRow());
            });
        });
    }

    private boolean needsLogin(int k) {
        return k == K_SUBS || k == K_HISTORY || k == K_LATER || k == K_LIKED
                || k == K_PLAYLISTS || k == K_NOTIFY;
    }

    private View note(String s, int color) {
        TextView t = YtTheme.text(this, s, 8.5f, color);
        t.setLineSpacing(YtTheme.dp(this, 1), 1.2f);
        t.setPadding(YtTheme.dp(this, 6), YtTheme.dp(this, 6),
                YtTheme.dp(this, 6), YtTheme.dp(this, 6));
        return t;
    }

    private View errorRow(String s, final Runnable retry) {
        LinearLayout box = YtTheme.col(this);
        box.setBackground(YtTheme.stroke(YtTheme.CARD, YtTheme.LINE, 9, this));
        box.setPadding(YtTheme.dp(this, 7), YtTheme.dp(this, 6),
                YtTheme.dp(this, 7), YtTheme.dp(this, 7));
        box.addView(YtTheme.text(this, s, 8.5f, YtTheme.RED));
        TextView r = YtTheme.bold(this, "重试", 9, YtTheme.ACCENT);
        r.setPadding(0, YtTheme.dp(this, 5), 0, 0);
        r.setOnClickListener(v -> retry.run());
        box.addView(r);
        return box;
    }

    private View moreRow() {
        TextView t = YtTheme.bold(this, "加载更多", 9, YtTheme.ACCENT);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, YtTheme.dp(this, 8), 0, YtTheme.dp(this, 8));
        t.setBackground(YtTheme.stroke(YtTheme.CARD, YtTheme.LINE, 9, this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = YtTheme.dp(this, 5);
        t.setLayoutParams(lp);
        t.setOnClickListener(v -> {
            t.setText("正在加载…");
            loading = false;
            load(true);
        });
        return t;
    }

    private void addRow(final YtItem it) {
        if (it.type == YtItem.HEADER) {
            TextView h = YtTheme.bold(this, it.title, 9, YtTheme.SUB);
            h.setPadding(YtTheme.dp(this, 2), YtTheme.dp(this, 6),
                    YtTheme.dp(this, 2), YtTheme.dp(this, 2));
            list.addView(h);
            return;
        }
        LinearLayout row = YtTheme.row(this);
        row.setBackground(YtTheme.stroke(YtTheme.CARD, YtTheme.LINE, 9, this));
        row.setPadding(YtTheme.dp(this, 4), YtTheme.dp(this, 4),
                YtTheme.dp(this, 5), YtTheme.dp(this, 4));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = YtTheme.dp(this, 4);
        row.setLayoutParams(rlp);

        boolean avatar = it.type == YtItem.CHANNEL;
        FrameLayout box = new FrameLayout(this);
        int tw = avatar ? 30 : 62, th = avatar ? 30 : 35;
        ImageView img = new ImageView(this);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setBackgroundColor(YtTheme.CARD2);
        box.addView(img, new FrameLayout.LayoutParams(
                YtTheme.dp(this, tw), YtTheme.dp(this, th)));
        if (!it.dur.isEmpty() && !avatar) {
            TextView dur = YtTheme.text(this, it.dur, 6.5f, 0xFFFFFFFF);
            dur.setBackgroundColor(0xAA000000);
            dur.setPadding(YtTheme.dp(this, 2), 0, YtTheme.dp(this, 2), 0);
            FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.gravity = Gravity.BOTTOM | Gravity.END;
            box.addView(dur, dlp);
        }
        row.addView(box);
        YtImg.load(img, it.thumb, tw, th);

        LinearLayout col = YtTheme.col(this);
        col.setPadding(YtTheme.dp(this, 5), 0, 0, 0);
        TextView t = YtTheme.bold(this, it.title, 8.5f, YtTheme.TEXT);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setLineSpacing(0, 1.05f);
        col.addView(t);
        String sub = it.type == YtItem.PLAYLIST ? it.sub
                : it.type == YtItem.CHANNEL ? it.sub : it.sub;
        if (sub != null && !sub.isEmpty()) {
            TextView s = YtTheme.text(this, sub, 7.5f, YtTheme.SUB);
            s.setMaxLines(1);
            s.setEllipsize(TextUtils.TruncateAt.END);
            s.setPadding(0, YtTheme.dp(this, 2), 0, 0);
            col.addView(s);
        }
        row.addView(col, YtTheme.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        row.setOnLongClickListener(v -> {
            if (it.type != YtItem.VIDEO) return false;
            openDetail(it);
            return true;
        });
        row.setOnClickListener(v -> {
            if (it.type == YtItem.CHANNEL) {
                selectTab(-1);
                show(K_CHANNEL, it.id, it.title);
            } else if (it.type == YtItem.PLAYLIST) {
                selectTab(-1);
                show(K_PLAYLIST, it.id, it.title);
            } else {
                openVideo(it.id, it.title);
            }
        });
        list.addView(row);
    }

    private void openVideo(String id, String t) {
        YtPlay.open(this, id, t);
    }

    /** 长按一条视频：看简介、评论、点赞、订阅（详情页不带播放器）。 */
    private void openDetail(YtItem it) {
        Intent i = new Intent(this, YtDetailActivity.class);
        i.putExtra("video_id", it.id);
        i.putExtra("title", it.title);
        startActivity(i);
    }

    /* ---------------- 搜索 ---------------- */

    private void toggleSearch() {
        boolean show = searchBar.getVisibility() != View.VISIBLE;
        searchBar.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            query.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(query, InputMethodManager.SHOW_IMPLICIT);
        } else {
            hideKeyboard();
        }
    }

    private void doSearch() {
        String q = query.getText() == null ? "" : query.getText().toString().trim();
        if (q.isEmpty()) {
            toast("先输入要搜的内容");
            return;
        }
        hideKeyboard();
        searchBar.setVisibility(View.GONE);
        selectTab(-1);
        show(K_SEARCH, q, "搜索：" + q);
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(query.getWindowToken(), 0);
    }

    /* ---------------- 面板 ---------------- */

    private void showMenu() {
        LinearLayout body = YtTheme.col(this);
        action(body, "搜索", "视频、频道、播放列表", YtTheme.TEXT, () -> {
            panel();
            toggleSearch();
        });
        action(body, "热门", "各地区时下流行", YtTheme.TEXT, () -> {
            panel();
            selectTab(1);
            show(K_TREND, "", "热门");
        });
        action(body, "订阅", "已订阅频道的新内容", YtTheme.TEXT, () -> {
            panel();
            selectTab(2);
            show(K_SUBS, "", "订阅");
        });
        action(body, "通知", "评论回复与频道动态", YtTheme.TEXT, () -> {
            panel();
            selectTab(-1);
            show(K_NOTIFY, "", "通知");
        });
        action(body, "观看历史", "YouTube 服务端记录", YtTheme.TEXT, () -> {
            panel();
            selectTab(-1);
            show(K_HISTORY, "", "观看历史");
        });
        action(body, "稍后观看", "官方播放列表 WL", YtTheme.TEXT, () -> {
            panel();
            selectTab(-1);
            show(K_LATER, "", "稍后观看");
        });
        action(body, "喜欢的视频", "官方播放列表 LL", YtTheme.TEXT, () -> {
            panel();
            selectTab(-1);
            show(K_LIKED, "", "喜欢的视频");
        });
        action(body, "我的播放列表", "自己建的播放列表", YtTheme.TEXT, () -> {
            panel();
            selectTab(-1);
            show(K_PLAYLISTS, "", "播放列表");
        });
        action(body, "粘贴链接播放", "剪贴板里的 YouTube 链接直接播", YtTheme.TEXT, this::playFromClipboard);
        action(body, "账号与 Cookie", yt.logged() ? "已登录，可管理账号" : "未登录，粘贴 Cookie 后可用订阅/点赞/评论",
                YtTheme.TEXT, () -> {
                    panel();
                    showAccount();
                });
        action(body, "清空图片缓存", "只删缩略图，不动 Cookie", YtTheme.TEXT, () -> {
            YtImg.clear();
            toast("缩略图缓存已清空");
        });
        action(body, "关于这个扩展", "版本、实现方式与非官方说明", YtTheme.TEXT, () -> {
            panel();
            showAbout();
        });
        showPanel("YouTube 菜单", body);
    }

    private void playFromClipboard() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null || !cm.hasPrimaryClip() || cm.getPrimaryClip() == null) {
                toast("剪贴板是空的");
                return;
            }
            CharSequence cs = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
            String s = cs == null ? "" : cs.toString().trim();
            String id = idOf(Uri.parse(s));
            if (id.isEmpty()) {
                toast("剪贴板里没有 YouTube 视频链接");
                return;
            }
            panel();
            openVideo(id, "");
        } catch (Throwable t) {
            toast("读剪贴板失败");
        }
    }

    private void showAccount() {
        LinearLayout body = YtTheme.col(this);
        boolean logged = yt.logged();
        TextView st = YtTheme.text(this, logged
                ? "已登录：" + yt.cookieCount() + " 条 Cookie 已在本机\n正在读取账号名…"
                : "未登录。\n\n这个扩展没有网页登录页（不依赖 WebView），请用浏览器登录 YouTube 后"
                + "把整段 Cookie 粘进来：需要 SID、HSID、SSID、SAPISID、APISID 这几项。",
                8.5f, logged ? YtTheme.GREEN : YtTheme.SUB);
        st.setLineSpacing(YtTheme.dp(this, 1), 1.2f);
        st.setBackground(YtTheme.round(YtTheme.CARD, 9, this));
        st.setPadding(YtTheme.dp(this, 7), YtTheme.dp(this, 6),
                YtTheme.dp(this, 7), YtTheme.dp(this, 6));
        body.addView(st);
        if (logged) {
            io.execute(() -> {
                final String n = yt.account();
                if (n == null || n.isEmpty()) return;
                ui.post(() -> st.setText("已登录：" + n + "\n本机 " + yt.cookieCount()
                        + " 条 Cookie，订阅/点赞/评论可用"));
            });
        }

        action(body, "导入 Cookie", "从浏览器复制整段 Cookie 粘贴进来", YtTheme.ACCENT, () -> {
            panel();
            showCookieImport();
        });
        action(body, "复制本机 Cookie", "迁移到别的设备或备份", YtTheme.TEXT, () -> {
            String c = yt.cookieDump();
            if (c == null || c.isEmpty()) {
                toast("本机还没有 Cookie");
                return;
            }
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("YouTube Cookie", c));
            toast("Cookie 已复制，注意别外传");
        });
        action(body, "清除 Cookie", "退出账号，清空本机登录状态", YtTheme.RED, () -> {
            panel();
            confirmClear();
        });
        action(body, "怎么拿到 Cookie", "电脑浏览器登录 → F12 → Network → 任意请求的 Cookie", YtTheme.TEXT,
                () -> toast("Chrome: F12 → Application → Cookies → youtube.com，把 SID…SAPISID 拼成 a=b; c=d 格式"));
        showPanel("我的 YouTube", body);
    }

    private void showCookieImport() {
        LinearLayout body = YtTheme.col(this);
        TextView tip = YtTheme.text(this,
                "粘贴 youtube.com 的 Cookie（形如 SID=…; HSID=…; SSID=…; SAPISID=…; APISID=…）。"
                        + "只保存在本机，不会上传到任何第三方。", 8.5f, YtTheme.SUB);
        tip.setLineSpacing(YtTheme.dp(this, 1), 1.15f);
        body.addView(tip);
        final EditText in = new EditText(this);
        in.setTextSize(8);
        in.setTextColor(YtTheme.TEXT);
        in.setHintTextColor(YtTheme.SUB);
        in.setHint("SID=…; HSID=…; SSID=…; SAPISID=…");
        in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        in.setMinLines(4);
        in.setGravity(Gravity.TOP | Gravity.START);
        in.setBackground(YtTheme.stroke(YtTheme.CARD2, YtTheme.LINE, 8, this));
        in.setPadding(YtTheme.dp(this, 6), YtTheme.dp(this, 5),
                YtTheme.dp(this, 6), YtTheme.dp(this, 5));
        body.addView(in, YtTheme.top(this, 5));
        TextView save = YtTheme.bold(this, "保存", 9.5f, YtTheme.TEXT);
        save.setGravity(Gravity.CENTER);
        save.setBackground(YtTheme.round(YtTheme.ACCENT, 9, this));
        save.setOnClickListener(v -> {
            String raw = in.getText() == null ? "" : in.getText().toString().trim();
            if (raw.isEmpty()) {
                toast("先粘贴 Cookie");
                return;
            }
            int n = yt.importCookies(raw);
            if (n <= 0) {
                toast("没识别到有效 Cookie");
                return;
            }
            panel();
            toast("已保存 " + n + " 条 Cookie");
            reload();
        });
        body.addView(save, YtTheme.top(this, 6));
        TextView cancel = YtTheme.text(this, "取消", 9, YtTheme.SUB);
        cancel.setGravity(Gravity.CENTER);
        cancel.setOnClickListener(v -> panel());
        body.addView(cancel, YtTheme.top(this, 4));
        showPanel("导入 Cookie", body);
    }

    private void confirmClear() {
        LinearLayout body = YtTheme.col(this);
        body.addView(YtTheme.text(this,
                "将清空本机保存的 Cookie。YouTube 服务端的订阅、历史不会被删除。", 8.5f, YtTheme.SUB));
        TextView ok = YtTheme.bold(this, "确认清除", 9.5f, YtTheme.TEXT);
        ok.setGravity(Gravity.CENTER);
        ok.setBackground(YtTheme.round(YtTheme.RED, 9, this));
        ok.setOnClickListener(v -> {
            yt.clearCookies();
            panel();
            toast("已清除登录状态");
            reload();
        });
        body.addView(ok, YtTheme.top(this, 7));
        TextView cancel = YtTheme.text(this, "取消", 9, YtTheme.SUB);
        cancel.setGravity(Gravity.CENTER);
        cancel.setOnClickListener(v -> panel());
        body.addView(cancel, YtTheme.top(this, 4));
        showPanel("清除 Cookie", body);
    }

    private void showAbout() {
        LinearLayout body = YtTheme.col(this);
        body.addView(YtTheme.bold(this, "YouTube 扩展 1.3", 11, YtTheme.TEXT));
        TextView t = YtTheme.text(this,
                "这一版彻底去掉了 WebView：界面是原生控件，数据走 YouTube 官方 InnerTube JSON 接口，"
                        + "播放用系统的 MediaPlayer 直接播 mp4 直链，所以体积小、滚动不卡、也不依赖系统 WebView 组件。\n\n"
                        + "支持：首页推荐、热门、订阅、搜索、频道页、播放列表、历史、稍后观看、喜欢的视频、"
                        + "原生全屏播放（倍速、快进 10 秒、仅音频后台听）、详情与评论、点赞、踩、订阅频道。\n\n"
                        + "登录只靠本机 Cookie（含 SAPISID 时自动做 SAPISIDHASH 鉴权）。\n\n"
                        + "非官方客户端，与 Google / YouTube 无关联，请遵守 YouTube 服务条款。",
                8.5f, YtTheme.SUB);
        t.setLineSpacing(YtTheme.dp(this, 1), 1.18f);
        body.addView(t, YtTheme.top(this, 5));
        showPanel("关于", body);
    }

    /* ---------------- 面板骨架 ---------------- */

    private void showPanel(String heading, View content) {
        panel();
        overlay = new FrameLayout(this);
        overlay.setBackgroundColor(0xCC000000);
        LinearLayout card = YtTheme.col(this);
        card.setBackground(YtTheme.stroke(YtTheme.BG, YtTheme.LINE, 12, this));
        card.setPadding(YtTheme.dp(this, 8), YtTheme.dp(this, 7),
                YtTheme.dp(this, 8), YtTheme.dp(this, 8));
        LinearLayout head = YtTheme.row(this);
        head.addView(YtTheme.bold(this, heading, 11, YtTheme.TEXT),
                YtTheme.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView close = YtTheme.text(this, "关闭", 8.5f, YtTheme.ACCENT);
        close.setPadding(YtTheme.dp(this, 8), 0, YtTheme.dp(this, 2), 0);
        close.setOnClickListener(v -> panel());
        head.addView(close);
        card.addView(head);
        ScrollView sc = new ScrollView(this);
        sc.setVerticalScrollBarEnabled(false);
        sc.addView(content);
        card.addView(sc, YtTheme.lp(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        lp.setMargins(YtTheme.dp(this, 5), YtTheme.dp(this, 5),
                YtTheme.dp(this, 5), YtTheme.dp(this, 5));
        overlay.addView(card, lp);
        stage.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void panel() {
        if (overlay != null) {
            stage.removeView(overlay);
            overlay = null;
        }
    }

    private void action(LinearLayout parent, String label, String desc, int color, Runnable r) {
        LinearLayout row = YtTheme.col(this);
        row.setBackground(YtTheme.stroke(YtTheme.CARD, YtTheme.LINE, 9, this));
        row.setPadding(YtTheme.dp(this, 8), YtTheme.dp(this, 6),
                YtTheme.dp(this, 8), YtTheme.dp(this, 6));
        row.setLayoutParams(YtTheme.top(this, 5));
        row.addView(YtTheme.bold(this, label, 9.5f, color));
        TextView d = YtTheme.text(this, desc, 8, YtTheme.SUB);
        d.setPadding(0, YtTheme.dp(this, 2), 0, 0);
        d.setLineSpacing(YtTheme.dp(this, 1), 1.1f);
        row.addView(d);
        row.setOnClickListener(v -> r.run());
        parent.addView(row);
    }

    /* ---------------- 生命周期 ---------------- */

    private void onBack() {
        if (overlay != null) {
            panel();
            return;
        }
        if (searchBar.getVisibility() == View.VISIBLE) {
            toggleSearch();
            return;
        }
        if (kind != K_HOME) {
            selectTab(0);
            show(K_HOME, "", "首页");
            return;
        }
        finish();
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        onBack();
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUi();
    }

    @Override
    protected void onDestroy() {
        seq++;
        io.shutdownNow();
        overlay = null;
        super.onDestroy();
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}
