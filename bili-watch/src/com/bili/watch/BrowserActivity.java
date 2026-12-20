package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/**
 * 内置极简浏览器：本应用被选为「浏览器」时，非 B 站链接在这里打开，
 * B 站链接仍然交给原生页面。手表上没有 WebView 时自动退回系统浏览器。
 */
public class BrowserActivity extends Activity {
    private static final String EXTRA_URL = "url";

    private WebView web;
    private TextView titleTv;
    private ProgressBar bar;
    private String pendingUrl;
    private boolean failed;

    public static Intent intent(Context c, String url) {
        Intent i = new Intent(c, BrowserActivity.class);
        i.putExtra(EXTRA_URL, url);
        return i;
    }

    /** 系统里有没有能装网页的 WebView。 */
    static boolean hasWebView(Context c) {
        try {
            return c.getPackageManager().hasSystemFeature("android.software.webview");
        } catch (Throwable t) {
            return false;
        }
    }

    /** 菜单里的“浏览器”：手输网址或粘链接，再决定走原生页还是内置网页。 */
    public static void ask(final Activity a) {
        LinearLayout body = Ui.col(a);
        TextView tip = Ui.text(a, "输入网址；B 站链接会自动走原生页面", 8.5f, Ui.SUB);
        body.addView(tip);
        final EditText in = new EditText(a);
        in.setHint("https://");
        in.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.sp(a, 9));
        in.setTextColor(Ui.TEXT);
        in.setHintTextColor(Ui.SUB);
        in.setBackground(null);
        in.setSingleLine(true);
        in.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 4));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = Ui.dp(a, 4);
        body.addView(in, ilp);
        try {
            String clip = Ui.clipText(a);
            if (clip != null && clip.toLowerCase(java.util.Locale.ROOT).startsWith("http")) {
                in.setText(Links.stripText(clip));
            }
        } catch (Throwable ignored) {
        }
        Sheet.view(a, "浏览器", body, "打开", () -> {
            String s = Links.canonical(Links.stripText(in.getText().toString()));
            if (s.isEmpty()) {
                Ui.toast(a, "先填个网址");
                return;
            }
            if (!s.toLowerCase(java.util.Locale.ROOT).startsWith("http")) s = "https://" + s;
            if (Links.looks(s)) {
                a.startActivity(LinkActivity.intent(a).setData(Uri.parse(s)));
            } else {
                a.startActivity(intent(a, s));
            }
        });
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        String url = getUrl(getIntent());
        if (b != null) {
            url = b.getString("last_url", url);
            if (web != null) web.restoreState(b);
        }
        setContentView(build());
        if (url == null || url.isEmpty()) {
            Ui.toast(this, "没有网址");
            finish();
            return;
        }
        load(url);
    }

    private String getUrl(Intent it) {
        if (it == null) return null;
        if (it.getDataString() != null) return it.getDataString();
        String u = it.getStringExtra(EXTRA_URL);
        if (u != null && !u.isEmpty()) return u;
        String t = it.getStringExtra(Intent.EXTRA_TEXT);
        if (t == null) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("https?://[^\\s\u4e00-\u9fa5]+", java.util.regex.Pattern.CASE_INSENSITIVE)
                .matcher(t);
        return m.find() ? m.group() : t.trim();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 6), Ui.statusH(this), Ui.dp(this, 6), 0);

        LinearLayout top = Ui.row(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = Ui.chip(this, "‹");
        back.setOnClickListener(v -> goBack());
        top.addView(back);
        titleTv = Ui.text(this, "加载中…", 8.5f, Ui.TEXT);
        titleTv.setSingleLine(true);
        titleTv.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        top.addView(titleTv, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView more = Ui.chip(this, "⋯");
        more.setOnClickListener(v -> menu());
        top.addView(more);
        page.addView(top);

        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setVisibility(View.GONE);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 2));
        blp.topMargin = Ui.dp(this, 2);
        page.addView(bar, blp);

        FrameLayout holder = new FrameLayout(this);
        page.addView(holder, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        if (!hasWebView(this)) {
            TextView tip = Ui.text(this,
                    "这台设备没有系统 WebView，网页无法内嵌显示。\n可以复制链接，交给系统浏览器打开。",
                    9, Ui.SUB);
            tip.setGravity(Gravity.CENTER);
            tip.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
            holder.addView(tip);
        } else {
            try {
                web = new WebView(this);
                tune(web);
                holder.addView(web, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            } catch (Throwable t) {
                web = null;
                TextView tip = Ui.text(this, "WebView 初始化失败，可复制链接用系统浏览器打开。", 9, Ui.SUB);
                tip.setGravity(Gravity.CENTER);
                holder.addView(tip);
            }
        }

        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void tune(WebView v) {
        WebSettings s = v.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadsImagesAutomatically(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setSupportZoom(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setSupportMultipleWindows(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        try {
            s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        } catch (Throwable ignored) {
        }
        v.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                return route(req.getUrl() == null ? null : req.getUrl().toString());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return route(url);
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                failed = false;
                bar.setVisibility(View.VISIBLE);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                bar.setVisibility(View.GONE);
                String t = view.getTitle();
                titleTv.setText(t == null || t.trim().isEmpty() ? hostOf(url) : t.trim());
            }

            @Override
            public void onReceivedError(WebView view, int code, String desc, String url) {
                failed = true;
                bar.setVisibility(View.GONE);
                titleTv.setText("打不开：" + (desc == null ? "网络异常" : desc));
            }
        });
        v.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int p) {
                bar.setProgress(p);
                bar.setVisibility(p >= 100 ? View.GONE : View.VISIBLE);
            }
        });
        v.setOnLongClickListener(x -> {
            menu();
            return true;
        });
    }

    /** B 站链接回原生页面，其他交给 WebView；非 http 交给系统。 */
    private boolean route(String url) {
        if (url == null || url.isEmpty()) return true;
        String low = url.toLowerCase(java.util.Locale.ROOT);
        if (low.startsWith("http") && Links.looks(url)) {
            if (web != null) web.stopLoading();
            startActivity(LinkActivity.intent(this).setData(Uri.parse(url)));
            finish();
            return true;
        }
        if (low.startsWith("http")) return false;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            return true;
        } catch (Throwable t) {
            Ui.toast(this, "系统处理不了这个链接");
            return true;
        }
    }

    private String hostOf(String url) {
        try {
            String h = Uri.parse(url).getHost();
            return h == null ? url : h;
        } catch (Throwable t) {
            return url == null ? "" : url;
        }
    }

    private void load(String url) {
        pendingUrl = url;
        String low = url.toLowerCase(java.util.Locale.ROOT);
        if (!low.startsWith("http")) url = "https://" + url;
        titleTv.setText(hostOf(url));
        if (web == null) {
            menu();
            return;
        }
        web.loadUrl(url);
    }

    private String currentUrl() {
        if (web != null && web.getUrl() != null) return web.getUrl();
        return pendingUrl == null ? "" : pendingUrl;
    }

    private void goBack() {
        if (web != null && web.canGoBack()) {
            web.goBack();
            return;
        }
        finish();
    }

    private void menu() {
        String url = currentUrl();
        LinearLayout body = Ui.col(this);
        TextView who = Ui.text(this, hostOf(url), 8, Ui.SUB);
        who.setSingleLine(true);
        body.addView(who);

        boolean has = web != null;
        TextView reload = Ui.button(this, failed ? "重新加载" : "刷新");
        reload.setOnClickListener(v -> {
            Sheet.close(this);
            if (has) web.reload();
            else load(url);
        });
        body.addView(reload, gap(6));
        if (has) {
            TextView fwd = Ui.button(this, "前进");
            fwd.setOnClickListener(v -> {
                Sheet.close(this);
                if (web.canGoForward()) web.goForward();
                else Ui.toast(this, "没有下一页");
            });
            body.addView(fwd, gap(4));
        }
        TextView copy = Ui.button(this, "复制链接");
        copy.setOnClickListener(v -> {
            Ui.copyToClipboard(this, url);
            Ui.toast(this, "链接已复制");
            Sheet.close(this);
        });
        body.addView(copy, gap(4));
        TextView out = Ui.button(this, "用系统浏览器打开");
        out.setOnClickListener(v -> {
            Sheet.close(this);
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (Throwable t) {
                Ui.copyToClipboard(this, url);
                Ui.toast(this, "没有其他浏览器，链接已复制");
            }
        });
        body.addView(out, gap(4));
        TextView save = Ui.button(this, "分享此链接");
        save.setOnClickListener(v -> {
            Sheet.close(this);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_TEXT, url);
            try {
                startActivity(Intent.createChooser(send, "分享链接"));
            } catch (Throwable t) {
                Ui.copyToClipboard(this, url);
                Ui.toast(this, "链接已复制");
            }
        });
        body.addView(save, gap(4));
        Sheet.view(this, "网页", body, "关闭", null);
    }

    private LinearLayout.LayoutParams gap(int dp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 30));
        lp.topMargin = Ui.dp(this, dp);
        return lp;
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("last_url", currentUrl());
        if (web != null) web.saveState(out);
    }

    @Override
    public void onBackPressed() {
        goBack();
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            try {
                web.stopLoading();
                web.setWebChromeClient(null);
                web.destroy();
            } catch (Throwable ignored) {
            }
            web = null;
        }
        super.onDestroy();
    }
}
