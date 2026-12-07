package com.bili.watch;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import io.nayuki.qrcodegen.QrCode;

/** 电视端扫码登录：手表出码，手机哔哩哔哩扫码确认。 */
public class LoginActivity extends Activity {
    private ImageView qrView;
    private TextView status;
    private TextView refresh;
    private String authCode = "";
    private boolean running;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            if (!running || authCode.isEmpty()) return;
            Ui.bg(() -> {
                try {
                    final int code = BiliApi.tvPoll(authCode);
                    Ui.ui(() -> {
                        if (code == 0) {
                            running = false;
                            status.setText("登录成功");
                            Ui.toast(LoginActivity.this, "已登录：" + Prefs.get("DedeUserID"));
                            handler.postDelayed(LoginActivity.this::finish, 900);
                            return;
                        }
                        status.setText(BiliApi.tvCodeText(code));
                        if (code == 86038) {
                            refresh.setText("二维码已失效 · 点此刷新");
                        }
                        handler.postDelayed(poll, 2200);
                    });
                } catch (Throwable t) {
                    Ui.ui(() -> {
                        status.setText("网络异常，稍后重试");
                        handler.postDelayed(poll, 3200);
                    });
                }
            });
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        newCode();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.addView(Ui.topBar(this, "扫码登录", v -> finish(), null));

        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.glass(this, 18));
        card.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        card.setGravity(Gravity.CENTER_HORIZONTAL);

        int size = Math.min(Ui.availWidth(this) - Ui.dp(this, 46), Ui.height(this) - Ui.dp(this, 150));
        qrView = new ImageView(this);
        qrView.setBackgroundColor(Color.WHITE);
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(Math.max(90, size), Math.max(90, size));
        card.addView(qrView, qlp);

        status = Ui.text(this, "正在生成二维码…", 9, Ui.SUB);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, Ui.dp(this, 8), 0, 0);
        card.addView(status);

        refresh = Ui.text(this, "刷新二维码", 10, Ui.ACCENT);
        refresh.setGravity(Gravity.CENTER);
        refresh.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 2));
        refresh.setOnClickListener(v -> newCode());
        card.addView(refresh);

        page.addView(card, Cards.fullWidth(this, 4));

        TextView hint = Ui.text(this,
                "1. 手机哔哩哔哩首页右上角「扫一扫」\n2. 扫描上方二维码并在手机上确认\n3. 登录态只保存在本机，可随时退出",
                9, Ui.SUB);
        hint.setPadding(Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6), 0);
        page.addView(hint);

        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void newCode() {
        running = false;
        handler.removeCallbacks(poll);
        authCode = "";
        status.setText("正在获取二维码…");
        qrView.setImageDrawable(null);
        Ui.bg(() -> {
            try {
                final String[] data = BiliApi.tvAuthCode();
                final Bitmap bmp = qr(data[1]);
                authCode = data[0];
                Ui.ui(() -> {
                    if (bmp != null) qrView.setImageBitmap(bmp);
                    status.setText("等待使用手机客户端扫码");
                    refresh.setText("刷新二维码");
                    running = true;
                    handler.removeCallbacks(poll);
                    handler.postDelayed(poll, 1200);
                });
            } catch (Throwable t) {
                final String msg = t.getMessage() == null ? "获取二维码失败" : t.getMessage();
                Ui.ui(() -> status.setText("获取失败：" + msg));
            }
        });
    }

    /** 白底黑块 + 2 格静区，手表小屏也能扫到。 */
    private Bitmap qr(String text) {
        try {
            QrCode code = QrCode.encodeText(text, QrCode.Ecc.MEDIUM);
            int n = code.size;
            int quiet = 2;
            int total = n + quiet * 2;
            int px = Math.max(1, (int) (Math.min(Ui.availWidth(this), Ui.height(this)) / total));
            int[] row = new int[total];
            Bitmap bmp = Bitmap.createBitmap(total, total, Bitmap.Config.ARGB_8888);
            int[] pixels = new int[total * total];
            for (int y = 0; y < total; y++) {
                for (int x = 0; x < total; x++) {
                    boolean black = false;
                    int xx = x - quiet;
                    int yy = y - quiet;
                    if (xx >= 0 && yy >= 0 && xx < n && yy < n) {
                        black = code.getModule(xx, yy);
                    }
                    row[x] = black ? 0xFF000000 : 0xFFFFFFFF;
                }
                for (int k = 0; k < total; k++) pixels[y * total + k] = row[k];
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
        if (authCode != null && !authCode.isEmpty() && !running) {
            running = true;
            handler.postDelayed(poll, 1500);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        running = false;
        handler.removeCallbacks(poll);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(poll);
        super.onDestroy();
    }
}
