package com.bili.watch;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import io.nayuki.qrcodegen.QrCode;

/**
 * 出示当前账号的设备登录码（BWLOGIN1），另一台 BiliWatch 用扫码助手扫一下即可登录。
 * 二维码铺满可用高度、静区 4 格、屏幕亮度拉满，240×320 的小屏也能被摄像头读到。
 */
public class QrShareActivity extends Activity {
    private static final int QUIET = 4;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private ImageView qrView;
    private TextView nameTv, subTv;
    private FrameLayout stage;
    private Bitmap lastQr;
    private float oldBrightness = -1f;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        keepBright();

        LinearLayout root = ScanTheme.col(this);
        root.setBackgroundColor(ScanTheme.BG);
        root.addView(ScanTheme.topBar(this, "扫码登录其他设备", "刷新", v -> refresh()));

        nameTv = ScanTheme.bold(this, "正在读取账号…", 11, ScanTheme.TEXT);
        nameTv.setGravity(Gravity.CENTER);
        nameTv.setPadding(0, ScanTheme.dp(this, 2), 0, ScanTheme.dp(this, 2));
        root.addView(nameTv);

        stage = new FrameLayout(this);
        root.addView(stage, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        subTv = ScanTheme.text(this, "", 8, ScanTheme.SUB);
        subTv.setGravity(Gravity.CENTER);
        subTv.setPadding(ScanTheme.dp(this, 8), ScanTheme.dp(this, 3),
                ScanTheme.dp(this, 8), ScanTheme.dp(this, 3));
        root.addView(subTv);

        LinearLayout bar = ScanTheme.row(this);
        bar.setPadding(ScanTheme.dp(this, 8), ScanTheme.dp(this, 2),
                ScanTheme.dp(this, 8), ScanTheme.dp(this, 8));
        TextView scan = ScanTheme.btn(this, "扫一扫 · 登录本机", v ->
                startActivity(ScanBridgeActivity.intent(this)));
        scan.setTextColor(ScanTheme.TEXT);
        scan.setBackground(ScanTheme.round(ScanTheme.ACCENT, 10, this));
        bar.addView(scan, new LinearLayout.LayoutParams(0, ScanTheme.dp(this, 36), 1));
        View gap = new View(this);
        bar.addView(gap, new LinearLayout.LayoutParams(ScanTheme.dp(this, 6), 1));
        TextView close = ScanTheme.btn(this, "关闭", v -> finish());
        bar.addView(close, new LinearLayout.LayoutParams(0, ScanTheme.dp(this, 36), 0.55f));
        root.addView(bar);

        setContentView(root);
        stage.post(this::refresh);
    }

    private void keepBright() {
        Window w = getWindow();
        if (w == null) return;
        WindowManager.LayoutParams lp = w.getAttributes();
        if (oldBrightness < 0) oldBrightness = lp.screenBrightness;
        lp.screenBrightness = 1f;
        w.setAttributes(lp);
    }

    private void refresh() {
        if (stage == null) return;
        nameTv.setText("正在读取账号…");
        qrView = null;
        stage.removeAllViews();
        subTv.setText("");
        new Thread(() -> {
            Accounts.Account a = Accounts.current();
            boolean logged = a != null && a.cookies != null && !a.cookies.trim().isEmpty()
                    && !Accounts.cookieValue(a.cookies, "SESSDATA").isEmpty();
            String name = logged && a.name != null && !a.name.isEmpty() ? a.name : "";
            Bitmap bmp = null;
            String err = null;
            int modules = 0;
            if (!logged) {
                err = "未登录，先登录账号";
            } else {
                String text = null;
                try {
                    text = QrPayload.encodeFor(a);
                } catch (Throwable e) {
                    err = e.getMessage() == null ? "账号数据编码失败" : e.getMessage();
                }
                QrCode code = text == null ? null : encode(text);
                if (text != null) {
                    if (code == null) {
                        err = "数据过大，生不了码";
                    } else {
                        modules = code.size;
                        bmp = render(code, sideFor(code.size));
                    }
                }
            }
            final String fName = name;
            final Bitmap fBmp = bmp;
            final String fErr = err;
            final int fModules = modules;
            ui.post(() -> show(fName, fBmp, fErr, fModules));
        }).start();
    }

    private void show(String name, Bitmap bmp, String err, int modules) {
        if (isFinishing() || stage == null) return;
        stage.removeAllViews();
        if (bmp == null) {
            lastQr = null;
            nameTv.setText(err == null ? "生成失败" : err);
            subTv.setText("可回到主应用重新登录后再试");
            return;
        }
        lastQr = bmp;
        FrameLayout card = new FrameLayout(this);
        card.setBackground(ScanTheme.round(Color.WHITE, 8, this));
        qrView = new ImageView(this);
        qrView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        qrView.setImageBitmap(bmp);
        qrView.setOnClickListener(v -> openFull());
        card.addView(qrView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        int pad = ScanTheme.dp(this, 3);
        int side = bmp.getWidth() + pad * 2;
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(side, side);
        clp.gravity = Gravity.CENTER;
        stage.addView(card, clp);

        nameTv.setText(name);
        subTv.setText("10 分钟内有效 · " + modules + " 格 · 点二维码放大");
    }

    /** 屏幕短边能放下多少就画多大，避免小屏只剩 2 像素一格。 */
    private int sideFor(int modules) {
        int total = modules + QUIET * 2;
        int w = Ui.availWidth(this) - ScanTheme.dp(this, 16);
        int h = stage == null ? w : stage.getHeight() - ScanTheme.dp(this, 12);
        int target = Math.min(w, Math.max(h, ScanTheme.dp(this, 96)));
        int scale = Math.max(1, target / total);
        return total * scale;
    }

    private QrCode encode(String text) {
        try {
            return QrCode.encodeText(text, QrCode.Ecc.LOW);
        } catch (Throwable t) {
            return null;
        }
    }

    /** 整数倍放大 + 4 格静区，边缘不糊。 */
    private Bitmap render(QrCode code, int sidePx) {
        int n = code.size;
        int total = n + QUIET * 2;
        int scale = Math.max(1, sidePx / total);
        int dim = total * scale;
        int[] px = new int[dim * dim];
        for (int y = 0; y < dim; y++) {
            int my = y / scale - QUIET;
            for (int x = 0; x < dim; x++) {
                int mx = x / scale - QUIET;
                boolean black = mx >= 0 && my >= 0 && mx < n && my < n && code.getModule(mx, my);
                px[y * dim + x] = black ? 0xFF000000 : 0xFFFFFFFF;
            }
        }
        Bitmap bmp = Bitmap.createBitmap(dim, dim, Bitmap.Config.ARGB_8888);
        bmp.setPixels(px, 0, dim, 0, 0, dim, dim);
        return bmp;
    }

    /** 全屏白底放大，摄像头离得远、对焦慢也能读到。 */
    private void openFull() {
        if (lastQr == null) return;
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        FrameLayout box = new FrameLayout(this);
        box.setBackgroundColor(Color.WHITE);
        ImageView big = new ImageView(this);
        big.setImageBitmap(lastQr);
        big.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        int pad = ScanTheme.dp(this, 4);
        lp.setMargins(pad, pad, pad, pad);
        box.addView(big, lp);
        TextView tip = ScanTheme.text(this, "点任意处关闭", 8, 0xFF444444);
        tip.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, ScanTheme.dp(this, 20));
        tlp.gravity = Gravity.BOTTOM;
        box.addView(tip, tlp);
        box.setOnClickListener(v -> d.dismiss());
        d.setContentView(box);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.WHITE));
            WindowManager.LayoutParams wl = w.getAttributes();
            wl.screenBrightness = 1f;
            w.setAttributes(wl);
            w.setDimAmount(0f);
        }
        d.show();
        if (w != null) {
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT);
            WindowManager.LayoutParams wl = w.getAttributes();
            wl.screenBrightness = 1f;
            w.setAttributes(wl);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        keepBright();
        if (qrView == null) refresh();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        Window w = getWindow();
        if (w != null) {
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.screenBrightness = oldBrightness;
            w.setAttributes(lp);
        }
        lastQr = null;
    }
}
