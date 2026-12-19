package com.bili.watch;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 网页登录：在自带 WebView 里用账号密码登 B 站，成功后自动收下 Cookie。 */
public class WebLoginActivity extends Activity {
    private static final String LOGIN = "https://passport.bilibili.com/login";

    private TextView tip;
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean done;

    private final Runnable watch = new Runnable() {
        @Override
        public void run() {
            if (done) return;
            String ck = CookieManager.getInstance().getCookie("https://www.bilibili.com");
            if (ck != null && ck.contains("SESSDATA=") && ck.contains("DedeUserID=")) {
                grab(ck);
                return;
            }
            h.postDelayed(this, 800);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        android.widget.FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 5), Ui.dp(this, 4), Ui.dp(this, 5), 0);
        LinearLayout top = Ui.row(this);
        TextView quit = Ui.chip(this, "返回");
        quit.setOnClickListener(v -> finish());
        top.addView(quit);
        tip = Ui.text(this, "账号密码或短信登录", 8, Ui.SUB);
        tip.setPadding(Ui.dp(this, 6), 0, 0, 0);
        top.addView(tip, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        page.addView(top);

        WebView web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setUserAgentString("Mozilla/5.0 (Linux; Android 9; Watch) AppleWebKit/537.36"
                + " (KHTML, like Gecko) Chrome/86.0 Mobile Safari/537.36");
        web.setWebViewClient(new WebViewClient());
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);
        web.setBackgroundColor(0xFF121212);
        page.addView(web, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(page, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
        web.loadUrl(LOGIN);
        h.postDelayed(watch, 800);
    }

    /** 读到 Cookie 就并进账号表，再拉一次 nav 拿昵称。 */
    private void grab(String ck) {
        done = true;
        tip.setText(Lang.t("正在校验…"));
        Accounts.Account a = Accounts.fromText(ck);
        if (a == null || a.cookies == null || a.cookies.isEmpty()) {
            done = false;
            h.postDelayed(watch, 800);
            return;
        }
        Accounts.activate(a);
        Ui.bg(() -> {
            Models.User u = null;
            try {
                u = BiliApi.nav();
            } catch (Throwable ignored) {
            }
            final Models.User uu = u;
            Ui.ui(() -> {
                if (uu != null && uu.login) {
                    if (uu.mid > 0) Prefs.set("DedeUserID", String.valueOf(uu.mid));
                    Prefs.set("active_name", uu.name);
                    Prefs.set("active_avatar", uu.face);
                    Accounts.rememberCurrent();
                    Ui.toast(this, "已登录：" + uu.name);
                    finish();
                } else {
                    done = false;
                    tip.setText(Lang.t("登录态无效，请重新登录"));
                    h.postDelayed(watch, 800);
                }
            });
        });
    }
}
