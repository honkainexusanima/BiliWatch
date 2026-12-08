package com.watch.feedback;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 反馈助手：页面完全内置，米游社手表版与哔哩哔哩手表版共用同一份实现。
 * 只读取宿主的版本信息用于反馈记录，不访问宿主数据。
 */
public class FeedbackAssistantActivity extends Activity {
    private static final String STORE = "feedback_ext";

    /** 顺序即默认优先：谁装着就把谁当默认产品线。 */
    private static final String[][] HOSTS = {
            {"com.bili.watch", "哔哩哔哩手表版"},
            {"com.miyoushe.watch", "米游社手表版"}
    };

    private WebView web;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFFF2F3F5);
        web = new WebView(this);
        web.setBackgroundColor(0xFFF2F3F5);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowFileAccessFromFileURLs(true);
        s.setAllowUniversalAccessFromFileURLs(false);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setTextZoom(100);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return url == null || !(url.startsWith("file://") || url.startsWith("about:"));
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                String target = getIntent() == null ? null : getIntent().getStringExtra("view");
                if (target == null || target.isEmpty()) return;
                if (target.matches("[a-zA-Z]+")) {
                    view.evaluateJavascript("try{go('" + target + "');}catch(e){}", null);
                }
            }
        });
        web.addJavascriptInterface(new HostBridge(), "AndroidHost");
        root.addView(web, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
        web.loadUrl("file:///android_asset/feedback/index.html");
    }

    @Override
    public void onBackPressed() {
        finish();
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            try { web.removeJavascriptInterface("AndroidHost"); } catch (Throwable ignored) {}
            try { web.loadUrl("about:blank"); } catch (Throwable ignored) {}
            try { web.destroy(); } catch (Throwable ignored) {}
            web = null;
        }
        super.onDestroy();
    }

    private final class HostBridge {
        @JavascriptInterface
        public String deviceInfo() {
            try {
                JSONObject o = new JSONObject();
                JSONArray apps = new JSONArray();
                String appName = "";
                String appVersion = "";
                int appCode = 0;
                for (String[] host : HOSTS) {
                    JSONObject h = new JSONObject();
                    h.put("pkg", host[0]);
                    h.put("name", host[1]);
                    String ver = "";
                    int code = 0;
                    boolean installed = false;
                    try {
                        android.content.pm.PackageInfo pi =
                                getPackageManager().getPackageInfo(host[0], 0);
                        installed = true;
                        ver = pi.versionName == null ? "" : pi.versionName;
                        code = pi.versionCode;
                    } catch (Throwable ignored) {
                    }
                    h.put("installed", installed);
                    h.put("version", ver);
                    h.put("code", code);
                    apps.put(h);
                    if (installed && appName.isEmpty()) {
                        appName = host[1];
                        appVersion = ver;
                        appCode = code;
                    }
                }
                o.put("apps", apps);
                o.put("app", appName);
                o.put("version", appVersion);
                o.put("code", appCode);
                o.put("android", Build.VERSION.RELEASE == null ? "" : Build.VERSION.RELEASE);
                o.put("model", Build.MODEL == null ? "Watch" : Build.MODEL);
                String abi = "";
                if (Build.VERSION.SDK_INT >= 21) {
                    if (Build.SUPPORTED_ABIS != null && Build.SUPPORTED_ABIS.length > 0) {
                        abi = Build.SUPPORTED_ABIS[0];
                    }
                } else {
                    abi = Build.CPU_ABI == null ? "" : Build.CPU_ABI;
                }
                o.put("abi", abi);
                o.put("ext", extVersion());
                return o.toString();
            } catch (Throwable e) {
                return "{}";
            }
        }

        @JavascriptInterface
        public String readStore(String key) {
            if (key == null) return "";
            return getSharedPreferences(STORE, MODE_PRIVATE).getString(key, "");
        }

        @JavascriptInterface
        public void writeStore(String key, String value) {
            if (key == null) return;
            getSharedPreferences(STORE, MODE_PRIVATE).edit()
                    .putString(key, value == null ? "" : value).commit();
        }

        @JavascriptInterface
        public void copyText(final String text) {
            runOnUiThread(() -> {
                try {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("反馈数据", text));
                    Toast.makeText(FeedbackAssistantActivity.this, "已复制到剪贴板", Toast.LENGTH_SHORT).show();
                } catch (Throwable e) {
                    Toast.makeText(FeedbackAssistantActivity.this, "复制失败", Toast.LENGTH_SHORT).show();
                }
            });
        }

        @JavascriptInterface
        public void closePage() {
            runOnUiThread(FeedbackAssistantActivity.this::finish);
        }

        @JavascriptInterface
        public void toast(final String text) {
            runOnUiThread(() -> Toast.makeText(FeedbackAssistantActivity.this,
                    text == null ? "" : text, Toast.LENGTH_SHORT).show());
        }
    }

    private String extVersion() {
        try {
            android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return pi.versionName == null ? "" : pi.versionName;
        } catch (Throwable e) {
            return "";
        }
    }
}
