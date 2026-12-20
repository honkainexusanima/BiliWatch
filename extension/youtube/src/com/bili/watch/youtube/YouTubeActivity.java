package com.bili.watch.youtube;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * YouTube 可选扩展：账户、播放、评论、订阅、历史、播放列表等全部由 YouTube 官方网页提供，
 * 扩展只负责手表尺寸的导航、搜索、账号 Cookie 与全屏播放。主应用不内置任何 YouTube 代码。
 */
public class YouTubeActivity extends Activity {
    private static final String HOME = "https://m.youtube.com/";
    private static final String TRENDING = "https://m.youtube.com/feed/trending";
    private static final String SUBS = "https://m.youtube.com/feed/subscriptions";
    private static final String HISTORY = "https://m.youtube.com/feed/history";
    private static final String LIBRARY = "https://m.youtube.com/feed/library";
    private static final String LIKED = "https://m.youtube.com/playlist?list=LL";
    private static final String WATCH_LATER = "https://m.youtube.com/playlist?list=WL";
    private static final String LOGIN = "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fm.youtube.com%2F";
    private static final String CHOOSER = "https://accounts.google.com/AccountChooser?service=youtube&continue=https%3A%2F%2Fm.youtube.com%2F";
    private static final String NOTIFY = "https://m.youtube.com/feed/notifications";
    private static final String STUDIO = "https://studio.youtube.com/";
    private static final String UA_MOBILE =
            "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/120.0.0.0 Mobile Safari/537.36";
    private static final String UA_DESKTOP =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/120.0.0.0 Safari/537.36";

    private FrameLayout root, stage;
    private LinearLayout main, tabs, searchBar;
    private WebView web;
    private ProgressBar bar;
    private TextView title, error;
    private EditText query;
    private View customView;
    private WebChromeClient.CustomViewCallback customCb;
    private ValueCallback<Uri[]> upload;
    private FrameLayout overlay;
    private boolean fullscreen;
    private String tab = "home";
    private final TextView[] tabViews = new TextView[4];
    private final ImageView[] tabIcons = new ImageView[4];
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("youtube_ext", MODE_PRIVATE);
        hideSystemUi();
        getWindow().setBackgroundDrawable(new ColorDrawable(YtTheme.BG));
        build();
        configureWeb();
        if (b != null) web.restoreState(b);
        else load(prefs.getBoolean("first", true) ? HOME : HOME, false);
        prefs.edit().putBoolean("first", false).apply();
    }

    private void hideSystemUi() {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        View d = getWindow().getDecorView();
        int f = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
        d.setSystemUiVisibility(f);
        if (Build.VERSION.SDK_INT >= 28) {
            getWindow().getAttributes().layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
    }

    private void build() {
        root = new FrameLayout(this);
        main = YtTheme.col(this);
        main.setBackgroundColor(YtTheme.BG);

        LinearLayout top = YtTheme.row(this);
        top.setPadding(YtTheme.dp(this, 5), YtTheme.dp(this, 2),
                YtTheme.dp(this, 5), YtTheme.dp(this, 2));
        top.setBackgroundColor(0xFF11151D);
        ImageView back = YtTheme.icon(this, R.drawable.back, 15);
        back.setOnClickListener(v -> onBackPressed());
        top.addView(back);
        title = YtTheme.bold(this, "YouTube", 9.5f, YtTheme.TEXT);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setPadding(YtTheme.dp(this, 4), 0, YtTheme.dp(this, 2), 0);
        top.addView(title, YtTheme.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        ImageView search = YtTheme.icon(this, R.drawable.search, 16);
        search.setOnClickListener(v -> toggleSearch());
        top.addView(search);
        top.addView(YtTheme.gap(this, 4, 1));
        ImageView msg = YtTheme.icon(this, R.drawable.nav_message, 16);
        msg.setOnClickListener(v -> openMain("MessagesActivity",
                "https://m.youtube.com/feed/notifications"));
        top.addView(msg);
        top.addView(YtTheme.gap(this, 4, 1));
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
            if (action == EditorInfo.IME_ACTION_SEARCH || e != null && e.getKeyCode() == KeyEvent.KEYCODE_ENTER) {
                doSearch();
                return true;
            }
            return false;
        });
        searchBar.addView(query, YtTheme.lp(0, YtTheme.dp(this, 25), 1));
        TextView go = YtTheme.text(this, "搜", 9, YtTheme.ACCENT);
        go.setGravity(Gravity.CENTER);
        go.setPadding(YtTheme.dp(this, 7), 0, 0, 0);
        go.setOnClickListener(v -> doSearch());
        searchBar.addView(go);
        main.addView(searchBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, YtTheme.dp(this, 29)));

        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(0);
        bar.setVisibility(View.GONE);
        if (Build.VERSION.SDK_INT >= 21) bar.setProgressTintList(
                android.content.res.ColorStateList.valueOf(YtTheme.ACCENT));
        main.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, YtTheme.dp(this, 2)));

        error = YtTheme.text(this, "", 8.5f, YtTheme.RED);
        error.setBackgroundColor(0x33FF0033);
        error.setPadding(YtTheme.dp(this, 6), YtTheme.dp(this, 3),
                YtTheme.dp(this, 6), YtTheme.dp(this, 3));
        error.setVisibility(View.GONE);
        error.setOnClickListener(v -> {
            error.setVisibility(View.GONE);
            load(web.getUrl() == null ? HOME : web.getUrl(), false);
        });
        main.addView(error, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        stage = new FrameLayout(this);
        web = new WebView(this);
        web.setBackgroundColor(YtTheme.BG);
        stage.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        main.addView(stage, YtTheme.lp(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        tabs = YtTheme.row(this);
        tabs.setBackgroundColor(0xFF11151D);
        tabs.setPadding(YtTheme.dp(this, 2), 0, YtTheme.dp(this, 2), 0);
        tabs.addView(tab(0, "首页", R.drawable.nav_home, HOME));
        tabs.addView(tab(1, "热门", R.drawable.fire, TRENDING));
        tabs.addView(tab(2, "订阅", R.drawable.nav_message, SUBS));
        tabs.addView(tab(3, "我的", R.drawable.nav_me, null));
        main.addView(tabs, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, YtTheme.dp(this, 31)));

        root.addView(main, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
        selectTab(0);
    }

    private View tab(final int idx, String label, int icon, final String url) {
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
            if (url == null) showAccount();
            else load(url, true);
        });
        tabViews[idx] = tv;
        tabIcons[idx] = im;
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1);
        col.setLayoutParams(lp);
        return col;
    }

    private void selectTab(int idx) {
        for (int i = 0; i < 4; i++) {
            int color = i == idx ? YtTheme.ACCENT : YtTheme.SUB;
            tabViews[i].setTextColor(color);
            tabIcons[i].setColorFilter(color);
        }
    }

    private void configureWeb() {
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadsImagesAutomatically(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setTextZoom(100);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setSupportMultipleWindows(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setUserAgentString(prefs.getBoolean("desktop", false) ? UA_DESKTOP : UA_MOBILE);
        if (Build.VERSION.SDK_INT >= 21) {
            s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
            s.setMediaPlaybackRequiresUserGesture(false);
        }
        if (Build.VERSION.SDK_INT >= 29) s.setForceDark(WebSettings.FORCE_DARK_ON);
        if (Build.VERSION.SDK_INT >= 33) s.setAlgorithmicDarkeningAllowed(true);

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        if (Build.VERSION.SDK_INT >= 21) cm.setAcceptThirdPartyCookies(web, true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return route(url);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                return route(req.getUrl().toString());
            }

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                bar.setVisibility(View.VISIBLE);
                bar.setProgress(0);
                error.setVisibility(View.GONE);
                panel(false);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                bar.setVisibility(View.GONE);
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest req, WebResourceError er) {
                if (Build.VERSION.SDK_INT >= 23 && req.isForMainFrame()) {
                    error.setText("网络打不开 YouTube，点此重试");
                    error.setVisibility(View.VISIBLE);
                }
            }

            @SuppressWarnings("deprecation")
            @Override
            public void onReceivedError(WebView view, int code, String desc, String url) {
                if (Build.VERSION.SDK_INT < 23) {
                    error.setText("网络打不开 YouTube，点此重试");
                    error.setVisibility(View.VISIBLE);
                }
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int p) {
                bar.setVisibility(p < 100 ? View.VISIBLE : View.GONE);
                bar.setProgress(p);
            }

            @Override
            public void onReceivedTitle(WebView view, String t) {
                String v = t == null || t.trim().isEmpty() ? "YouTube" : t.trim();
                title.setText(v.length() > 16 ? v.substring(0, 16) + "…" : v);
            }

            @Override
            public void onShowCustomView(View v, CustomViewCallback cb) {
                if (customView != null) return;
                customView = v;
                customCb = cb;
                fullscreen = true;
                v.setBackgroundColor(Color.BLACK);
                root.addView(v, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                main.setVisibility(View.GONE);
                getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            }

            @Override
            public void onHideCustomView() {
                hideCustom();
            }

            @Override
            public boolean onShowFileChooser(WebView w, ValueCallback<Uri[]> cb,
                                             FileChooserParams params) {
                if (upload != null) upload.onReceiveValue(null);
                upload = cb;
                try {
                    Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("*/*");
                    startActivityForResult(Intent.createChooser(i, "选择文件"), 7001);
                    return true;
                } catch (Throwable t) {
                    upload = null;
                    return false;
                }
            }
        });

        web.setDownloadListener((url, ua, cd, mime, len) -> {
            // YouTube 官方网页本身不提供视频下载；其它文件交给系统浏览器。
            openExternal(Uri.parse(url));
        });
    }

    /** 页面内域名留在 WebView，站外链接交给系统浏览器。 */
    private boolean route(String url) {
        if (url == null) return true;
        Uri u = Uri.parse(url);
        String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase();
        if (!"http".equals(scheme) && !"https".equals(scheme)) {
            openExternal(u);
            return true;
        }
        String host = u.getHost() == null ? "" : u.getHost().toLowerCase();
        String id = watchId(u);
        if (host.endsWith("youtube.com") && id != null) {
            openMain("VideoDetailActivity", url, id);
            return true;
        }
        if (host.endsWith("youtu.be")) {
            String vid = u.getPath() == null ? "" : u.getPath().replace("/", "");
            if (!vid.isEmpty()) {
                openMain("VideoDetailActivity", url, vid);
                return true;
            }
        }
        if (host.endsWith("youtube.com") || host.endsWith("youtu.be")
                || host.endsWith("google.com") || host.endsWith("googleusercontent.com")
                || host.endsWith("gstatic.com") || host.endsWith("ggpht.com")
                || host.endsWith("doubleclick.net")) {
            return false;
        }
        openExternal(u);
        return true;
    }

    /** 只把视频页交给主应用的详情/播放组件；列表、搜索仍留在扩展内。 */
    private void openMain(String activity, String url) {
        openMain(activity, url, null);
    }

    private void openMain(String activity, String url, String id) {
        try {
            Intent i = new Intent();
            i.setClassName("com.bili.watch", "com.bili.watch." + activity);
            i.putExtra("youtube_url", url);
            if (id != null) i.putExtra("youtube_id", id);
            try {
                String ck = android.webkit.CookieManager.getInstance()
                        .getCookie("https://www.youtube.com");
                if (ck != null && !ck.isEmpty()) i.putExtra("youtube_cookie", ck);
            } catch (Throwable ignored) {
            }
            startActivity(i);
        } catch (Throwable t) {
            toast("主应用版本过低，请先升级 BiliWatch");
        }
    }

    private static String watchId(Uri u) {
        if (u.getPath() == null) return null;
        String p = u.getPath();
        if (p.startsWith("/watch")) {
            String v = u.getQueryParameter("v");
            return v == null || v.isEmpty() ? null : v;
        }
        if (p.startsWith("/shorts/")) {
            String v = p.substring("/shorts/".length());
            return v.isEmpty() ? null : v;
        }
        return null;
    }

    private void openExternal(Uri u) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, u);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable t) {
            toast("没有可打开此链接的应用");
        }
    }

    private void load(String url, boolean fromTab) {
        if (url == null) return;
        if (fromTab) selectTab(tabIndex(url));
        if (web != null) web.loadUrl(url);
    }

    private int tabIndex(String url) {
        if (url.startsWith(TRENDING)) return 1;
        if (url.startsWith(SUBS)) return 2;
        return 0;
    }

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
        load("https://m.youtube.com/results?search_query=" + Uri.encode(q), false);
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(query.getWindowToken(), 0);
    }

    /* ---------------- 我的 / 菜单 / Cookie ---------------- */

    private void showAccount() {
        LinearLayout body = YtTheme.col(this);
        String cookie = CookieManager.getInstance().getCookie("https://www.youtube.com");
        boolean logged = isLogged(cookie);
        TextView st = YtTheme.text(this, logged
                ? "已登录 YouTube（检测到 " + count(cookie) + " 条 Cookie）"
                : "未登录。网页登录或从浏览器导入 Cookie 后可用订阅、点赞、评论和播放列表。",
                8.5f, logged ? YtTheme.GREEN : YtTheme.SUB);
        st.setLineSpacing(YtTheme.dp(this, 1), 1.15f);
        st.setBackground(YtTheme.round(YtTheme.CARD, 9, this));
        st.setPadding(YtTheme.dp(this, 7), YtTheme.dp(this, 6),
                YtTheme.dp(this, 7), YtTheme.dp(this, 6));
        body.addView(st);

        action(body, "网页登录 Google", "在扩展内打开 accounts.google.com，登录后 Cookie 留在本机", YtTheme.ACCENT, () -> {
            panel(false);
            load(LOGIN, false);
        });
        action(body, "切换 Google 账号", "已登录多个账号时打开账号选择器", YtTheme.TEXT, () -> {
            panel(false);
            load(CHOOSER, false);
        });
        action(body, "导入 Cookie", "粘贴浏览器 Cookie，适合网页登录被拦截时使用", YtTheme.TEXT, this::showCookieImport);
        action(body, "导出 Cookie", "复制本机 YouTube Cookie，便于迁移或备份", YtTheme.TEXT, this::exportCookie);
        action(body, "清除 Cookie", "退出当前账号并清空本机网页登录状态", YtTheme.RED, this::confirmClearCookie);

        action(body, "观看历史", "YouTube 服务端记录", YtTheme.TEXT, () -> {
            panel(false);
            load(HISTORY, false);
        });
        action(body, "稍后观看", "官方播放列表 WL", YtTheme.TEXT, () -> {
            panel(false);
            load(WATCH_LATER, false);
        });
        action(body, "喜欢的视频", "官方播放列表 LL", YtTheme.TEXT, () -> {
            panel(false);
            load(LIKED, false);
        });
        action(body, "媒体库 / 播放列表", "自己的全部播放列表", YtTheme.TEXT, () -> {
            panel(false);
            load(LIBRARY, false);
        });
        showPanel("我的 YouTube", body);
    }

    private void showMenu() {
        LinearLayout body = YtTheme.col(this);
        action(body, "搜索", "视频、频道、播放列表", YtTheme.TEXT, () -> {
            panel(false);
            toggleSearch();
        });
        action(body, "订阅内容", "已订阅频道的最新视频", YtTheme.TEXT, () -> {
            panel(false);
            load(SUBS, true);
        });
        action(body, "热门 / 时下流行", "各地区热门榜", YtTheme.TEXT, () -> {
            panel(false);
            load(TRENDING, true);
        });
        action(body, "通知", "评论回复、订阅更新与频道动态", YtTheme.TEXT, () -> {
            panel(false);
            load(NOTIFY, false);
        });
        action(body, "电视登录码", "在手机打开 youtube.com/activate 输入本机代码，官方免密登录", YtTheme.TEXT, () -> {
            panel(false);
            load("https://www.youtube.com/activate", false);
        });
        action(body, "Shorts 短视频", "竖屏短视频流", YtTheme.TEXT, () -> {
            panel(false);
            load("https://m.youtube.com/shorts", false);
        });
        action(body, "复制当前链接", "把正在看的视频或频道链接复制到剪贴板", YtTheme.TEXT,
                this::copyCurrent);
        action(body, "账号与登录", "登录、导入 Cookie、历史与播放列表", YtTheme.TEXT, () -> {
            panel(false);
            showAccount();
        });
        action(body, "刷新当前页", "重新加载", YtTheme.TEXT, () -> {
            panel(false);
            web.reload();
        });
        action(body, prefs.getBoolean("desktop", false) ? "切回移动版" : "切换桌面版",
                "桌面版布局更全，适合登录和工作室", YtTheme.TEXT, () -> {
                    boolean d = !prefs.getBoolean("desktop", false);
                    prefs.edit().putBoolean("desktop", d).apply();
                    web.getSettings().setUserAgentString(d ? UA_DESKTOP : UA_MOBILE);
                    panel(false);
                    web.reload();
                    toast(d ? "已切换桌面版" : "已切换移动版");
                });
        action(body, "创作者工作室", "上传、稿件数据与评论管理（桌面版）", YtTheme.TEXT, () -> {
            prefs.edit().putBoolean("desktop", true).apply();
            web.getSettings().setUserAgentString(UA_DESKTOP);
            panel(false);
            load(STUDIO, false);
        });
        action(body, "在浏览器打开", "当前页面交给系统浏览器", YtTheme.TEXT, () -> {
            String u = web.getUrl();
            if (u != null) openExternal(Uri.parse(u));
        });
        action(body, "清除网页缓存", "不动账号 Cookie，只清临时文件", YtTheme.TEXT, () -> {
            web.clearCache(true);
            toast("缓存已清除");
        });
        action(body, "关于 YouTube 扩展", "版本、边界与非官方说明", YtTheme.TEXT, this::showAbout);
        showPanel("YouTube 菜单", body);
    }

    private void showCookieImport() {
        LinearLayout body = YtTheme.col(this);
        TextView tip = YtTheme.text(this,
                "从已登录 YouTube 的浏览器复制整段 Cookie（需包含 SID、HSID、SSID、APISID、SAPISID 等），"
                        + "粘贴到下面。只保存在本机，不上传。", 8.5f, YtTheme.SUB);
        tip.setLineSpacing(YtTheme.dp(this, 1), 1.15f);
        body.addView(tip);
        EditText in = new EditText(this);
        in.setTextSize(8);
        in.setTextColor(YtTheme.TEXT);
        in.setHintTextColor(YtTheme.SUB);
        in.setHint("SID=...; HSID=...; SSID=...; SAPISID=...");
        in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        in.setMinLines(4);
        in.setGravity(Gravity.TOP | Gravity.START);
        in.setBackground(YtTheme.stroke(YtTheme.CARD2, YtTheme.LINE, 8, this));
        in.setPadding(YtTheme.dp(this, 6), YtTheme.dp(this, 5),
                YtTheme.dp(this, 6), YtTheme.dp(this, 5));
        body.addView(in, YtTheme.top(this, 5));
        TextView save = YtTheme.bold(this, "保存并刷新", 9.5f, YtTheme.TEXT);
        save.setGravity(Gravity.CENTER);
        save.setBackground(YtTheme.round(YtTheme.ACCENT, 9, this));
        save.setOnClickListener(v -> {
            String raw = in.getText() == null ? "" : in.getText().toString().trim();
            if (raw.isEmpty()) {
                toast("先粘贴 Cookie");
                return;
            }
            int n = importCookie(raw);
            if (n <= 0) {
                toast("没识别到有效 Cookie");
                return;
            }
            panel(false);
            toast("已写入 " + n + " 条 Cookie，正在刷新");
            web.loadUrl(HOME);
        });
        body.addView(save, YtTheme.top(this, 6));
        TextView cancel = YtTheme.text(this, "取消", 9, YtTheme.SUB);
        cancel.setGravity(Gravity.CENTER);
        cancel.setOnClickListener(v -> panel(false));
        body.addView(cancel, YtTheme.top(this, 4));
        showPanel("导入 Cookie", body);
    }

    private void exportCookie() {
        String c = CookieManager.getInstance().getCookie("https://www.youtube.com");
        if (c == null || c.trim().isEmpty()) {
            toast("本机还没有 YouTube Cookie");
            return;
        }
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("YouTube Cookie", c));
        toast("Cookie 已复制，注意不要发给别人");
    }

    private void confirmClearCookie() {
        LinearLayout body = YtTheme.col(this);
        body.addView(YtTheme.text(this,
                "将退出当前 Google 账号并清空本机 YouTube 网页数据。YouTube 服务端的订阅、历史不会删除。",
                8.5f, YtTheme.SUB));
        TextView ok = YtTheme.bold(this, "确认退出并清除", 9.5f, YtTheme.TEXT);
        ok.setGravity(Gravity.CENTER);
        ok.setBackground(YtTheme.round(YtTheme.RED, 9, this));
        ok.setOnClickListener(v -> {
            final CookieManager cm = CookieManager.getInstance();
            cm.removeAllCookies(cleared -> {
                cm.flush();
                try {
                    android.webkit.WebStorage.getInstance().deleteAllData();
                } catch (Throwable ignored) {
                }
                panel(false);
                toast("已清除登录状态");
                web.loadUrl(HOME);
            });
        });
        body.addView(ok, YtTheme.top(this, 7));
        TextView cancel = YtTheme.text(this, "取消", 9, YtTheme.SUB);
        cancel.setGravity(Gravity.CENTER);
        cancel.setOnClickListener(v -> panel(false));
        body.addView(cancel, YtTheme.top(this, 4));
        showPanel("清除 Cookie", body);
    }

    private void copyCurrent() {
        String u = web == null ? null : web.getUrl();
        if (u == null || u.trim().isEmpty()) {
            toast("当前没有可复制的链接");
            return;
        }
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("YouTube", u));
        toast("链接已复制");
    }

    private void showAbout() {
        LinearLayout body = YtTheme.col(this);
        body.addView(YtTheme.bold(this, "YouTube 扩展 1.0", 11, YtTheme.TEXT));
        TextView t = YtTheme.text(this,
                "这是 BiliWatch 的可选扩展包，不内置在主安装包。内容、播放、评论、回复、点赞、订阅、"
                        + "播放列表、通知、历史、账号与创作者工作室均由 YouTube 官方网页提供；扩展负责手表导航、"
                        + "搜索、Cookie 管理与全屏视频。\n\n"
                        + "YouTube 官方没有的功能（例如网页版视频下载）本扩展也不提供。\n\n"
                        + "非官方客户端，与 Google / YouTube 无关联；请遵守 YouTube 服务条款。",
                8.5f, YtTheme.SUB);
        t.setLineSpacing(YtTheme.dp(this, 1), 1.18f);
        body.addView(t, YtTheme.top(this, 5));
        action(body, "打开 YouTube 服务条款", "在浏览器查看官方条款", YtTheme.TEXT,
                () -> openExternal(Uri.parse("https://www.youtube.com/t/terms")));
        showPanel("关于", body);
    }

    /* ---------------- 面板 ---------------- */

    private void showPanel(String heading, View content) {
        panel(false);
        overlay = new FrameLayout(this);
        overlay.setBackgroundColor(0xCC000000);
        LinearLayout card = YtTheme.col(this);
        card.setBackground(YtTheme.stroke(YtTheme.BG, YtTheme.LINE, 12, this));
        card.setPadding(YtTheme.dp(this, 8), YtTheme.dp(this, 7),
                YtTheme.dp(this, 8), YtTheme.dp(this, 8));
        LinearLayout head = YtTheme.row(this);
        TextView h = YtTheme.bold(this, heading, 11, YtTheme.TEXT);
        head.addView(h, YtTheme.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView close = YtTheme.text(this, "关闭", 8.5f, YtTheme.ACCENT);
        close.setPadding(YtTheme.dp(this, 8), 0, YtTheme.dp(this, 2), 0);
        close.setOnClickListener(v -> panel(false));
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

    private void panel(boolean show) {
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

    private int importCookie(String raw) {
        String s = raw.trim();
        if (s.toLowerCase().startsWith("cookie:")) s = s.substring(7);
        s = s.replace('\n', ';').replace('\r', ';');
        int n = 0;
        for (String part : s.split(";")) {
            String p = part.trim();
            if (p.isEmpty()) continue;
            int eq = p.indexOf('=');
            if (eq <= 0 || eq == p.length() - 1) continue;
            String name = p.substring(0, eq).trim();
            String value = p.substring(eq + 1).trim();
            if (name.isEmpty() || value.isEmpty()) continue;
            CookieManager cm = CookieManager.getInstance();
            cm.setCookie("https://www.youtube.com",
                    name + "=" + value + "; Path=/; Domain=.youtube.com; Secure");
            cm.setCookie("https://accounts.google.com",
                    name + "=" + value + "; Path=/; Domain=.google.com; Secure");
            n++;
        }
        CookieManager.getInstance().flush();
        return n;
    }

    private boolean isLogged(String cookie) {
        if (cookie == null) return false;
        return cookie.contains("SID=") || cookie.contains("SAPISID=")
                || cookie.contains("__Secure-3PSID=");
    }

    private int count(String cookie) {
        if (cookie == null || cookie.trim().isEmpty()) return 0;
        int n = 0;
        for (String p : cookie.split(";")) if (!p.trim().isEmpty()) n++;
        return n;
    }

    private void hideCustom() {
        if (customView == null) return;
        try {
            root.removeView(customView);
        } catch (Throwable ignored) {
        }
        customView = null;
        fullscreen = false;
        main.setVisibility(View.VISIBLE);
        if (customCb != null) customCb.onCustomViewHidden();
        customCb = null;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    /* ---------------- 生命周期 ---------------- */

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (customView != null) {
            hideCustom();
            return;
        }
        if (overlay != null) {
            panel(false);
            return;
        }
        if (searchBar.getVisibility() == View.VISIBLE) {
            toggleSearch();
            return;
        }
        if (web.canGoBack()) {
            web.goBack();
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUi();
        CookieManager.getInstance().flush();
    }

    @Override
    protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override
    protected void onDestroy() {
        if (overlay != null) overlay = null;
        if (web != null) {
            web.stopLoading();
            web.setWebChromeClient(null);
            web.setWebViewClient(null);
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == 7001 && upload != null) {
            Uri[] result = null;
            if (res == RESULT_OK && data != null && data.getData() != null) {
                result = new Uri[]{data.getData()};
            }
            upload.onReceiveValue(result);
            upload = null;
        }
    }
}
