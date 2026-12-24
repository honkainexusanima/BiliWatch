package com.bili.watch;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.List;

/**
 * 浏览器扫 B 站登录码后的「确认登录」入口。
 *
 * 电脑/别的设备上显示网页登录二维码，手机系统相机或扫码助手扫出
 * https://passport.bilibili.com/h5-app-passport/qrcode/confirm?qrcode_key=xxx
 * 这类链接，点「用其他应用打开」选本应用即可：这里列出本机已登录的账号，
 * 选哪个就用哪个账号替网页确认，网页端随即登录。
 *
 * 只把 qrcode_key 发给 passport 官方确认接口，账号 Cookie 只在本机使用。
 */
public class LoginConfirmActivity extends Activity {
    private String key;
    private String rawUrl;
    private LinearLayout listBox;
    private TextView statusTv;
    private boolean busy;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        rawUrl = urlOf(getIntent());
        key = keyOf(rawUrl);
        setContentView(build());
        if (key == null || key.isEmpty()) {
            statusTv.setText("这个链接里没有二维码凭据。\n若是粘贴的文本，把整条链接贴进来再点识别。");
        } else {
            statusTv.setText("选一个账号，替浏览器确认登录");
        }
        renderAccounts();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        rawUrl = urlOf(intent);
        key = keyOf(rawUrl);
        if (key != null && !key.isEmpty()) {
            statusTv.setText("选一个账号，替浏览器确认登录");
        }
        renderAccounts();
    }

    /* ---------------- 解析 ---------------- */

    private static String urlOf(Intent i) {
        if (i == null) return "";
        Uri u = i.getData();
        if (u != null) return u.toString();
        String s = i.getStringExtra(Intent.EXTRA_TEXT);
        if (s == null) s = i.getStringExtra("url");
        return s == null ? "" : s.trim();
    }

    /** 从链接里抠 qrcode_key：查询参数优先，其次路径最后一段。 */
    static String keyOf(String url) {
        if (url == null) return null;
        String s = url.trim();
        if (s.isEmpty()) return null;
        try {
            Uri u = Uri.parse(s);
            String k = u.getQueryParameter("qrcode_key");
            if (k != null && !k.isEmpty()) return k;
            List<String> seg = u.getPathSegments();
            if (seg != null && !seg.isEmpty()) {
                String last = seg.get(seg.size() - 1);
                if (last != null && last.length() >= 8 && last.matches("[A-Za-z0-9]+")) return last;
            }
        } catch (Throwable ignored) {
        }
        int at = s.indexOf("qrcode_key=");
        if (at >= 0) {
            String rest = s.substring(at + "qrcode_key=".length());
            int end = rest.length();
            for (int i = 0; i < rest.length(); i++) {
                char c = rest.charAt(i);
                if (c == '&' || c == '#' || c == ' ' || c == '\n') {
                    end = i;
                    break;
                }
            }
            rest = rest.substring(0, end);
            if (!rest.isEmpty()) return rest;
        }
        return null;
    }

    /* ---------------- 界面 ---------------- */

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 6), Ui.statusH(this), Ui.dp(this, 6), 0);
        page.addView(Ui.topBar(this, "确认登录", v -> finish(), null));

        statusTv = Ui.text(this, "正在解析二维码…", 9f, Ui.SUB);
        statusTv.setLineSpacing(Ui.dp(this, 2), 1f);
        statusTv.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
        page.addView(statusTv);

        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        listBox = Ui.col(this);
        listBox.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 6));
        scroll.addView(listBox);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bar = Ui.row(this);
        bar.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 5));
        TextView paste = Ui.button(this, "粘贴链接");
        paste.setOnClickListener(v -> paste());
        bar.addView(paste, Ui.lp(0, Ui.dp(this, 26), 1f));
        View gap = new View(this);
        bar.addView(gap, Ui.lp(Ui.dp(this, 4), 1, 0));
        TextView open = Ui.button(this, "网页打开");
        open.setOnClickListener(v -> openInBrowser());
        bar.addView(open, Ui.lp(0, Ui.dp(this, 26), 1f));
        page.addView(bar);

        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void renderAccounts() {
        if (listBox == null) return;
        listBox.removeAllViews();
        List<Accounts.Account> all;
        try {
            all = Accounts.list();
        } catch (Throwable t) {
            all = null;
        }
        if (all == null || all.isEmpty()) {
            TextView t = Ui.text(this, "本机还没有登录账号\n先在「账号」里登录一个，再来确认", 9f, Ui.SUB);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(this, 20), 0, 0);
            t.setLineSpacing(Ui.dp(this, 2), 1f);
            listBox.addView(t);
            return;
        }
        long now = 0;
        try {
            now = Accounts.current() == null ? 0 : Accounts.current().mid;
        } catch (Throwable ignored) {
        }
        int i = 0;
        for (final Accounts.Account a : all) {
            if (a == null || a.cookies == null || a.cookies.trim().isEmpty()) continue;
            LinearLayout r = Ui.row(this);
            r.setBackground(Ui.glass(this, 10));
            r.setPadding(Ui.dp(this, 7), Ui.dp(this, 6), Ui.dp(this, 7), Ui.dp(this, 6));
            r.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout col = Ui.col(this);
            String plain = a.name == null || a.name.trim().isEmpty() ? "UID:" + a.mid : a.name.trim();
            final String name = a.mid == now ? "★ " + plain : plain;
            TextView n = Ui.bold(this, Ui.ellipsis(name, 20), 10f, Ui.TEXT);
            n.setSingleLine(true);
            col.addView(n);
            TextView sub = Ui.text(this,
                    "UID " + a.mid + (a.cookies.contains("SESSDATA") ? "" : " · 登录已失效"), 8f, Ui.SUB);
            sub.setSingleLine(true);
            col.addView(sub);
            r.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            r.setOnClickListener(v -> confirm(a, name));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i++ > 0) lp.topMargin = Ui.dp(this, 3);
            listBox.addView(r, lp);
        }
        if (listBox.getChildCount() == 0) {
            TextView t = Ui.text(this, "账号列表里没有可用于确认的登录态", 9f, Ui.SUB);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(this, 18), 0, 0);
            listBox.addView(t);
        }
    }

    private void paste() {
        final EditText e = new EditText(this);
        e.setHint("https://passport.bilibili.com/h5-app-passport/qrcode/confirm?qrcode_key=…");
        e.setTextIsSelectable(true);
        e.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        e.setTextColor(Ui.TEXT);
        e.setTextSize(9f);
        if (rawUrl != null && !rawUrl.isEmpty()) e.setText(rawUrl);
        new android.app.AlertDialog.Builder(this)
                .setTitle("识别登录链接")
                .setView(e)
                .setPositiveButton("识别", (d, w) -> {
                    String s = e.getText() == null ? "" : e.getText().toString().trim();
                    rawUrl = s;
                    key = keyOf(s);
                    if (key == null || key.isEmpty()) {
                        Ui.toast(this, "没找到 qrcode_key，确认复制的是完整链接");
                        statusTv.setText("这个链接里没有二维码凭据。");
                    } else {
                        statusTv.setText("选一个账号，替浏览器确认登录");
                        renderAccounts();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void openInBrowser() {
        String u = rawUrl == null ? "" : rawUrl.trim();
        if (u.isEmpty()) {
            Ui.toast(this, "没有可打开的链接");
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u)));
        } catch (Throwable t) {
            Ui.toast(this, "没有可用的浏览器");
        }
    }

    /* ---------------- 确认 ---------------- */

    private void confirm(final Accounts.Account a, final String name) {
        if (busy) return;
        if (key == null || key.isEmpty()) {
            Ui.toast(this, "没有二维码凭据，先粘贴链接");
            return;
        }
        busy = true;
        statusTv.setText("正在用「" + name + "」确认…");
        final String k = key;
        Ui.bg(() -> {
            String msg;
            boolean ok = false;
            try {
                String[] r = query(a, k);
                ok = "0".equals(r[0]);
                msg = r[1];
            } catch (Throwable t) {
                msg = "网络出错：" + Ui.msg(t, "请检查连接");
            }
            final boolean done = ok;
            final String text = msg;
            Ui.ui(() -> {
                busy = false;
                statusTv.setText(done ? "已确认 · " + name : text);
                if (done) {
                    Ui.toast(this, "已确认，浏览器那边会自动登录");
                    setResult(RESULT_OK);
                    finish();
                } else {
                    Ui.toast(this, text);
                }
            });
        });
    }

    /** 返回 {是否成功, 提示}。 */
    private String[] query(Accounts.Account a, String key) throws Exception {
        String csrf = a.csrf == null ? "" : a.csrf.trim();
        String cookies = a.cookies == null ? "" : a.cookies.trim();
        if (csrf.isEmpty()) csrf = cookieValue(cookies, "bili_jct");
        String body = "qrcode_key=" + URLEncoder.encode(key, "UTF-8")
                + "&csrf=" + URLEncoder.encode(csrf, "UTF-8");
        JSONObject r = post("https://passport.bilibili.com/x/passport-login/web/qrcode/confirm", body, cookies);
        if (r == null) return new String[]{"0", "服务器没有返回内容"};
        int code = r.optInt("code", -1);
        JSONObject d = r.optJSONObject("data");
        int inner = d == null ? -1 : d.optInt("code", -1);
        String message = d == null ? r.optString("message", "") : d.optString("message", "");
        if (code == 0 && inner == 0) return new String[]{"0", "已确认登录"};
        if (code == -101) return new String[]{"-101", "这个账号的登录已失效，换一个账号"};
        if (inner == 86038) return new String[]{"86038", "二维码已过期，让对方刷新后再扫"};
        if (inner == 86090 || code == 86090) return new String[]{"0", "此前已确认过"};
        if (inner == 86101) return new String[]{"86101", "对方还没扫这个码"};
        String m = message == null || message.trim().isEmpty() || "0".equals(message)
                ? "确认失败（" + (inner >= 0 ? inner : code) + "）" : message;
        return new String[]{String.valueOf(inner >= 0 ? inner : code), m};
    }

    private static String cookieValue(String cookies, String name) {
        if (cookies == null || name == null) return "";
        String[] parts = cookies.split(";");
        for (String p : parts) {
            String s = p.trim();
            int eq = s.indexOf('=');
            if (eq <= 0) continue;
            if (s.substring(0, eq).trim().equals(name)) return s.substring(eq + 1).trim();
        }
        return "";
    }

    private static JSONObject post(String url, String body, String cookies) throws Exception {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setRequestMethod("POST");
            c.setConnectTimeout(10000);
            c.setReadTimeout(12000);
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36"
                    + " (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36");
            c.setRequestProperty("Referer", "https://www.bilibili.com/");
            c.setRequestProperty("Origin", "https://www.bilibili.com");
            c.setRequestProperty("Cookie", cookies);
            OutputStream out = c.getOutputStream();
            out.write(body.getBytes("UTF-8"));
            out.flush();
            out.close();
            InputStream in = c.getResponseCode() >= 400 ? c.getErrorStream() : c.getInputStream();
            if (in == null) return null;
            StringBuilder sb = new StringBuilder();
            BufferedReader br = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();
            return new JSONObject(sb.toString());
        } finally {
            if (c != null) {
                try {
                    c.disconnect();
                } catch (Throwable ignored) {
                }
            }
        }
    }
}
