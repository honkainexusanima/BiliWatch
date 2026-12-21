package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 媒体中心：收音机 / 电视直播 / 在线音乐。
 * 三个模块来自独立的手表媒体包（纯 JS，随 APK 打进 assets/media），这里用 WebView 承载，
 * 顶栏三个胶囊可在模块间直接切换，返回键先退出模块、再退出页面。
 */
public class MediaActivity extends Activity {
    public static final String EXTRA_MOD = "mod";

    private WebView web;
    private TextView radioTab, tvTab, musicTab;
    private String mod = "";
    private boolean ready;

    public static Intent intent(Context c, String mod) {
        Intent i = new Intent(c, MediaActivity.class);
        if (mod != null) i.putExtra(EXTRA_MOD, mod);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        mod = getIntent() == null ? "" : getIntent().getStringExtra(EXTRA_MOD);
        setContentView(build());
        openModule(mod);
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.addView(Ui.topBar(this, "媒体", v -> closeModuleOrFinish(), null));

        LinearLayout tabs = Ui.row(this);
        tabs.setPadding(Ui.dp(this, 2), Ui.dp(this, 1), Ui.dp(this, 2), Ui.dp(this, 3));
        radioTab = tab(tabs, "收音机", "radio");
        tvTab = tab(tabs, "电视", "tv");
        musicTab = tab(tabs, "音乐", "music");
        page.addView(tabs);

        FrameLayout holder = new FrameLayout(this);
        holder.setBackgroundColor(0xFF0B0F0E);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        // 三个模块都在 file:// 下运行，放开同源限制才能取到远程流/歌单
        try {
            s.setAllowFileAccessFromFileURLs(true);
            s.setAllowUniversalAccessFromFileURLs(true);
        } catch (Throwable ignored) {
        }
        if (Build.VERSION.SDK_INT >= 21) {
            s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        }
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(false);
        s.setSupportZoom(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        web.setBackgroundColor(0xFF0B0F0E);
        web.setVerticalScrollBarEnabled(false);
        web.setHorizontalScrollBarEnabled(false);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView v, String url) {
                ready = true;
                if (!mod.isEmpty()) {
                    v.evaluateJavascript("window.bwOpen && bwOpen('" + mod + "')", null);
                    mod = "";
                }
            }
        });
        web.setWebChromeClient(new WebChromeClient());
        // 电视直播交给系统播放器（MediaPlayer 原生吃 HLS），页面里就不用再带 hls.js
        web.addJavascriptInterface(new Host(), "BwHost");
        holder.addView(web, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        page.addView(holder, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        web.loadUrl("file:///android_asset/media/index.html");
        // 播媒体时别让屏幕黑掉
        root.setKeepScreenOn(true);
        return root;
    }

    /** 页面可调用的原生桥：只开一个播放入口。 */
    private class Host {
        @JavascriptInterface
        public boolean play(final String url, final String name) {
            if (url == null || url.isEmpty()) return false;
            runOnUiThread(() -> {
                try {
                    startActivity(PlayerActivity.streamIntent(MediaActivity.this, url, name));
                } catch (Throwable t) {
                    Ui.toast(MediaActivity.this, "打不开播放器");
                }
            });
            return true;
        }
    }

    private TextView tab(LinearLayout row, String label, final String key) {
        final TextView p = Ui.pill(this, label, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(this, 2), 0, Ui.dp(this, 2), 0);
        p.setGravity(Gravity.CENTER);
        p.setOnClickListener(v -> openModule(key));
        row.addView(p, lp);
        return p;
    }

    private void openModule(String key) {
        if (key == null) key = "";
        if (radioTab != null) mark(radioTab, "radio".equals(key));
        if (tvTab != null) mark(tvTab, "tv".equals(key));
        if (musicTab != null) mark(musicTab, "music".equals(key));
        if (!ready || web == null) {
            mod = key;
            return;
        }
        if (key.isEmpty()) {
            web.evaluateJavascript("window.bwClose && bwClose()", null);
        } else {
            web.evaluateJavascript("window.bwOpen && bwOpen('" + key + "')", null);
        }
    }

    private void mark(TextView v, boolean on) {
        // Ui.pill 的选中态靠背景/文字色区分，这里直接换一套配色
        v.setTextColor(on ? 0xFF10201B : Ui.TEXT);
        v.setBackground(Ui.stroke(on ? 0xFF8FD0B7 : 0x1FFFFFFF,
                on ? 0xFF8FD0B7 : 0x33FFFFFF, 9, this));
    }

    private void closeModuleOrFinish() {
        if (web == null) {
            finish();
            return;
        }
        web.evaluateJavascript("window.bwClose ? bwClose() : 0", value -> {
            boolean closed = value != null && value.replace("\"", "").trim().equals("1");
            if (!closed) finish();
            else openModule("");
        });
    }

    @Override
    public void onBackPressed() {
        closeModuleOrFinish();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (web != null) web.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            try {
                web.evaluateJavascript("window.bwStopAll && bwStopAll()", null);
                web.loadUrl("about:blank");
                web.destroy();
            } catch (Throwable ignored) {
            }
            web = null;
        }
        super.onDestroy();
    }
}
