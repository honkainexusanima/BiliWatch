package com.bili.watch.scan;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import io.nayuki.qrcodegen.QrCode;

/** 生成当前账号的设备登录码，另一台 BiliWatch 用扫一扫即可登录。 */
public class QrLoginActivity extends Activity {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private ImageView qrView;
    private TextView nameTv, subTv, refreshTv;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);

        LinearLayout root = Theme.col(this);
        root.setBackgroundColor(Theme.BG);
        refreshTv = Theme.text(this, "刷新", 10, Theme.ACCENT);
        refreshTv.setGravity(Gravity.CENTER);
        refreshTv.setPadding(Theme.dp(this, 8), Theme.dp(this, 4), Theme.dp(this, 8), Theme.dp(this, 4));
        refreshTv.setBackground(Theme.stroke(Theme.CARD2, Theme.LINE, 9, this));
        refreshTv.setOnClickListener(v -> refresh());
        root.addView(Theme.topBar(this, "扫码登录其他设备", "刷新", v -> refresh()));

        nameTv = Theme.bold(this, "正在读取账号…", 11, Theme.TEXT);
        nameTv.setGravity(Gravity.CENTER);
        nameTv.setPadding(0, Theme.dp(this, 2), 0, Theme.dp(this, 2));
        root.addView(nameTv);

        FrameLayout stage = new FrameLayout(this);
        LinearLayout card = Theme.col(this);
        card.setBackground(Theme.round(Color.WHITE, 10, this));
        card.setPadding(Theme.dp(this, 6), Theme.dp(this, 6), Theme.dp(this, 6), Theme.dp(this, 6));
        qrView = new ImageView(this);
        qrView.setBackgroundColor(Color.WHITE);
        card.addView(qrView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Theme.dp(this, 186));
        clp.gravity = Gravity.CENTER_HORIZONTAL;
        stage.addView(card, clp);
        root.addView(stage, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        subTv = Theme.text(this, "用另一台 BiliWatch 的「扫一扫」扫描", 8, Theme.SUB);
        subTv.setGravity(Gravity.CENTER);
        subTv.setPadding(Theme.dp(this, 8), Theme.dp(this, 3), Theme.dp(this, 8), Theme.dp(this, 3));
        root.addView(subTv);

        LinearLayout bar = Theme.row(this);
        bar.setPadding(Theme.dp(this, 8), Theme.dp(this, 2), Theme.dp(this, 8), Theme.dp(this, 8));
        TextView scan = Theme.btn(this, "扫一扫 · 登录本机", v ->
                startActivity(new Intent(this, ScanActivity.class)));
        scan.setTextColor(Theme.TEXT);
        scan.setBackground(Theme.round(Theme.ACCENT, 10, this));
        bar.addView(scan, new LinearLayout.LayoutParams(0, Theme.dp(this, 36), 1));
        View gap = new View(this);
        bar.addView(gap, new LinearLayout.LayoutParams(Theme.dp(this, 6), 1));
        TextView close = Theme.btn(this, "关闭", v -> finish());
        bar.addView(close, new LinearLayout.LayoutParams(0, Theme.dp(this, 36), 0.55f));
        root.addView(bar);

        TextView authLink = Theme.text(this, "外部应用授权管理", 8, Theme.SUB);
        authLink.setGravity(Gravity.CENTER);
        authLink.setPadding(0, 0, 0, Theme.dp(this, 3));
        authLink.setOnClickListener(v -> startActivity(
                new Intent(this, ScanAuthManagerActivity.class)));
        root.addView(authLink);

        setContentView(root);
        refresh();
    }

    private void refresh() {
        nameTv.setText("正在读取账号…");
        qrView.setImageDrawable(null);
        new Thread(() -> {
            SessionClient.Session s = SessionClient.load(this);
            String name = s.loggedIn() && !s.name.isEmpty() ? s.name : "";
            Bitmap bmp = null;
            String err = null;
            if (!s.loggedIn()) {
                err = "主应用还没有登录，请先在 BiliWatch 里登录账号";
            } else {
                String text = null;
                try {
                    text = QrPayload.encode(s.accountJson);
                } catch (Throwable e) {
                    err = "账号数据编码失败";
                }
                bmp = text == null ? null : qr(text);
                if (bmp == null && err == null) err = "账号数据过大，无法生成二维码";
            }
            final String fName = name;
            final Bitmap fBmp = bmp;
            final String fErr = err;
            ui.post(() -> {
                if (fBmp == null) {
                    nameTv.setText(fErr == null ? "生成失败" : fErr);
                    subTv.setText("可回到主应用重新登录后再试");
                    return;
                }
                nameTv.setText(fName);
                qrView.setImageBitmap(fBmp);
                subTv.setText("10 分钟内有效 · 只在本机显示");
            });
        }).start();
    }

    private Bitmap qr(String text) {
        try {
            QrCode code = QrCode.encodeText(text, QrCode.Ecc.LOW);
            int n = code.size;
            int quiet = 2;
            int total = n + quiet * 2;
            int px = Math.max(1, Theme.dp(this, 174) / total);
            Bitmap bmp = Bitmap.createBitmap(total, total, Bitmap.Config.ARGB_8888);
            int[] pixels = new int[total * total];
            for (int y = 0; y < total; y++) {
                for (int x = 0; x < total; x++) {
                    boolean black = false;
                    int xx = x - quiet;
                    int yy = y - quiet;
                    if (xx >= 0 && yy >= 0 && xx < n && yy < n) black = code.getModule(xx, yy);
                    pixels[y * total + x] = black ? 0xFF000000 : 0xFFFFFFFF;
                }
            }
            bmp.setPixels(pixels, 0, total, 0, 0, total, total);
            return Bitmap.createScaledBitmap(bmp, total * px, total * px, false);
        } catch (Throwable t) {
            return null;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (qrView != null && qrView.getDrawable() == null) refresh();
    }
}
