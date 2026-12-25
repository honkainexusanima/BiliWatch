package com.bili.watch;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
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
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import io.nayuki.qrcodegen.QrCode;

/**
 * 登录中心：账号状态自检 / 出示登录码 / 粘贴登录信息登录 / 退出登录。
 * 扫码二维码 3 分钟有效，带倒计时与到期自动换码。
 */
public class LoginActivity extends Activity {
    private static final int QR_LIFE = 170;

    private ImageView qrView;
    private TextView status;
    private TextView refresh;
    private TextView ticker;
    private LinearLayout stateCard;
    private String authCode = "";
    /** true = 网页扫码（默认），false = TV 扫码兜底。 */
    private boolean webQr = true;
    private Bitmap lastQr;
    private long deadline = 0;
    private boolean running;
    private boolean logged = false;
    private String shownMid = "";
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (deadline <= 0) return;
            int left = (int) ((deadline - System.currentTimeMillis()) / 1000);
            if (left <= 0) {
                ticker.setText(Lang.t("已过期，换新二维码"));
                newCode();
                return;
            }
            ticker.setText("二维码 " + left + " 秒后失效");
            handler.postDelayed(this, 1000);
        }
    };

    /** 手机上是否已经点过确认：确认后码再过期就不要自动换码了。 */
    private boolean seenConfirm;

    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            if (!running || authCode.isEmpty()) return;
            Ui.bg(() -> {
                try {
                    final int code = webQr ? BiliApi.webQrPoll(authCode) : BiliApi.tvPoll(authCode);
                    Ui.ui(() -> {
                        if (code == 0) {
                            running = false;
                            handler.removeCallbacks(tick);
                            status.setText(Lang.t("登录成功"));
                            ticker.setText(Lang.t("已写入，可在账号页切换"));
                            refresh.setText(Lang.t("换一张"));
                            Ui.toast(LoginActivity.this, "已登录：" + Prefs.get("active_name"));
                            loadState();
                            return;
                        }
                        if (code == 86090) seenConfirm = true;
                        status.setText(webQr ? BiliApi.webQrText(code) : BiliApi.tvCodeText(code));
                        if (code == 86038) {
                            // 手机上确认得稍晚时，码会先过期而登录态其实已经生效：
                            // 先探一次登录，别急着刷一张新码让人重扫
                            if (BiliApi.loginNow()) {
                                running = false;
                                handler.removeCallbacks(tick);
                                status.setText(Lang.t("登录成功"));
                                ticker.setText(Lang.t("已写入，可在账号页切换"));
                                refresh.setText(Lang.t("换一张"));
                                Ui.toast(LoginActivity.this, "已登录：" + Prefs.get("active_name"));
                                loadState();
                                return;
                            }
                            if (seenConfirm) {
                                running = false;
                                ticker.setText(Lang.t("登录没完成，点「换一张」重扫"));
                                status.setText(Lang.t("手机已确认，但没拿到登录态"));
                                return;
                            }
                            ticker.setText(Lang.t("已失效，换新二维码"));
                            newCode();
                            return;
                        }
                        handler.postDelayed(poll, 2200);
                    });
                } catch (Throwable t) {
                    Ui.ui(() -> {
                        status.setText(Lang.t("网络异常，稍后重试"));
                        handler.postDelayed(poll, 3200);
                    });
                }
            });
        }
    };

    /** 外部（扫码助手桥）把二维码内容带进来，直接走登录校验。 */
    public static Intent intentWithText(Context c, String text) {
        Intent i = new Intent(c, LoginActivity.class);
        i.putExtra("login_text", text);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        if (getIntent().getBooleanExtra("paste_login", false)) pasteLogin();
        String lt = getIntent().getStringExtra("login_text");
        if (lt != null && !lt.trim().isEmpty()) applyLoginText(lt);
        shownMid = Prefs.get("DedeUserID");
        loadState();
        newCode();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.addView(Ui.topBar(this, "登录", v -> finish(), null));

        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout body = Ui.col(this);
        body.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 12));
        scroll.addView(body);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        stateCard = Ui.col(this);
        stateCard.setBackground(Ui.glass(this, 16));
        stateCard.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
        body.addView(stateCard, Cards.fullWidth(this, 4));

        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 18));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));

        int size = Math.max(84, Math.min(Ui.availWidth(this) - Ui.dp(this, 96), 104));
        qrView = new ImageView(this);
        qrView.setBackgroundColor(Color.WHITE);
        qrView.setOnClickListener(v -> openQrFull());
        card.addView(qrView, new LinearLayout.LayoutParams(size, size));

        LinearLayout side = Ui.col(this);
        side.setPadding(Ui.dp(this, 8), 0, 0, 0);
        status = Ui.text(this, "正在生成二维码…", 9.5f, Ui.TEXT);
        side.addView(status);
        ticker = Ui.text(this, "", 8, Ui.SUB);
        ticker.setPadding(0, Ui.dp(this, 6), 0, 0);
        side.addView(ticker);
        refresh = Ui.text(this, "换一张", 9.5f, Ui.ACCENT);
        refresh.setPadding(0, Ui.dp(this, 10), 0, 0);
        refresh.setOnClickListener(v -> newCode());
        side.addView(refresh);
        TextView paste = Ui.text(this, "粘贴登录信息", 9.5f, Ui.ACCENT);
        paste.setPadding(0, Ui.dp(this, 10), 0, 0);
        paste.setOnClickListener(v -> pasteLogin());
        side.addView(paste);
        card.addView(side, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        body.addView(card, Cards.fullWidth(this, 5));

        LinearLayout scanRow = Ui.row(this);
        TextView scanBtn = Ui.pill(this, "扫一扫", false);
        scanBtn.setOnClickListener(v -> startActivity(ScanBridgeActivity.intent(this)));
        scanRow.addView(scanBtn, Ui.lp(0, Ui.dp(this, 26), 1));
        View scanGap = new View(this);
        scanRow.addView(scanGap, Ui.lp(Ui.dp(this, 6), 1));
        TextView shareBtn = Ui.pill(this, "出示登录码", false);
        shareBtn.setOnClickListener(v -> startActivity(new android.content.Intent(this, QrShareActivity.class)));
        scanRow.addView(shareBtn, Ui.lp(0, Ui.dp(this, 26), 1));
        LinearLayout.LayoutParams slp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 26));
        slp.setMargins(0, Ui.dp(this, 6), 0, 0);
        scanRow.setLayoutParams(slp);
        body.addView(scanRow);

        TextView acc = Ui.button(this, "账号管理与切换");
        acc.setOnClickListener(v -> startActivity(new android.content.Intent(this, AccountsActivity.class)));
        LinearLayout.LayoutParams alp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 28));
        alp.setMargins(0, Ui.dp(this, 6), 0, 0);
        acc.setLayoutParams(alp);
        body.addView(acc);

        TextView hint = Ui.text(this, "手机 B 站扫码，或用扫码助手、粘贴登录", 8, Ui.SUB);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, Ui.dp(this, 4), 0, 0);
        body.addView(hint);

        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    /** 刷新顶部账号状态卡：未登录 / 已登录 / 已失效。 */
    private void loadState() {
        populate(Accounts.current(), 0);
        if (Prefs.get("SESSDATA").isEmpty()) return;
        Ui.bg(() -> {
            final int st;
            try {
                st = BiliApi.sessionState();
            } catch (Throwable t) {
                return;
            }
            Ui.ui(() -> populate(Accounts.current(), st));
        });
    }

    private void populate(Accounts.Account a, int state) {
        stateCard.removeAllViews();
        logged = a != null && !Prefs.get("SESSDATA").isEmpty();
        if (!logged) {
            stateCard.addView(Ui.text(this, "当前未登录", 10.5f, Ui.TEXT));
            TextView sub = Ui.text(this, "登录后可看动态/弹幕/投币", 8, Ui.SUB);
            sub.setPadding(0, Ui.dp(this, 2), 0, 0);
            stateCard.addView(sub);
            return;
        }
        LinearLayout row = Ui.row(this);
        ImageView face = new Cards.RoundImageView(this, 16);
        face.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(a == null ? Prefs.get("active_avatar") : a.avatar, face, Ui.dp(this, 34));
        row.addView(face, Ui.lp(Ui.dp(this, 34), Ui.dp(this, 34)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 8), 0, 0, 0);
        String name = a == null || a.name.isEmpty() ? Prefs.get("active_name") : a.name;
        if (name.isEmpty()) name = "UID:" + Prefs.get("DedeUserID");
        col.addView(Ui.bold(this, name, 10.5f, Ui.TEXT));
        String line = "UID " + Prefs.get("DedeUserID");
        if (state == 1) line += " · 登录已失效";
        else if (state == 3) line += " · 状态未知（网络异常）";
        else if (state == 2) line += " · 登录有效";
        col.addView(Ui.text(this, line, 8, state == 1 ? 0xFFFF7A7A : Ui.SUB));
        row.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView out = Ui.pill(this, "退出", false);
        out.setOnClickListener(v -> confirmLogout());
        row.addView(out, Ui.lp(Ui.dp(this, 40), Ui.dp(this, 24)));
        stateCard.addView(row);
    }

    private void confirmLogout() {
        Sheet.confirm(this, "退出登录", "退出后功能需重新登录", "退出", () -> {
            Ui.bg(() -> {
                BiliApi.logout();
                Ui.ui(() -> {
                    Ui.toast(this, "已退出登录");
                    loadState();
                });
            });
        });
    }

    /** 粘贴登录信息（Cookie 串或账号 JSON）直接登录。 */
    private void pasteLogin() {
        EditText et = new EditText(this);
        et.setHint("SESSDATA=…; bili_jct=…; DedeUserID=…\nrefresh_token=…");
        et.setTextSize(9);
        et.setBackground(Ui.stroke(0x14FFFFFF, 0x33FFFFFF, 10, this));
        et.setGravity(Gravity.TOP | Gravity.START);
        et.setMinLines(4);
        et.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && cm.hasPrimaryClip()) {
            ClipData clip = cm.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0) {
                CharSequence cs = clip.getItemAt(0).coerceToText(this);
                if (cs != null && cs.toString().contains("SESSDATA")) et.setText(cs.toString());
            }
        }
        ScrollView sc = Ui.scrollView(this);
        sc.addView(et);
        Sheet.confirmView(this, "粘贴登录信息", sc, "登录", () ->
                applyLoginText(et.getText().toString().trim()));
    }

    /** 粘贴与扫码共用：识别 Cookie/JSON → 激活 → 调 nav 校验。 */
    private void applyLoginText(String text) {
        if (text == null || text.trim().isEmpty()) {
            Ui.toast(this, "内容为空");
            return;
        }
        String raw = text.trim();
        // 另一台设备出示的 BWLOGIN1 登录码，先本地解出来再走同一套校验
        if (QrPayload.looks(raw)) {
            Accounts.Account qr = QrPayload.decodeAccount(raw);
            if (qr == null) {
                Ui.toast(this, "登录码已过期或校验失败，让对方刷新后重扫");
                return;
            }
            finishLogin(qr);
            return;
        }
        Accounts.Account a = Accounts.fromText(raw);
        if (a == null || Accounts.cookieValue(a.cookies, "SESSDATA").isEmpty()) {
            Ui.toast(this, "没识别到 SESSDATA，检查内容");
            return;
        }
        finishLogin(a);
    }

    /** 激活账号 → nav 校验 → 回填昵称头像。 */
    private void finishLogin(Accounts.Account a) {
        Accounts.activate(a);
        Ui.toast(this, "已导入，正在校验…");
        Ui.bg(() -> {
            final Models.User u;
            try {
                u = BiliApi.nav();
            } catch (Throwable t) {
                Ui.ui(() -> {
                    Ui.toast(this, "已保存，但校验失败：" + Ui.msg(t, "网络异常"));
                    loadState();
                });
                return;
            }
            Ui.ui(() -> {
                if (!u.login) {
                    long bad = Long.parseLong(Prefs.get("DedeUserID").isEmpty() ? "0" : Prefs.get("DedeUserID"));
                    Net.logout();
                    Accounts.removeByMid(bad);
                    Ui.toast(this, "登录信息无效或已过期");
                    loadState();
                    return;
                }
                if (u.mid > 0) Prefs.set("DedeUserID", String.valueOf(u.mid));
                Prefs.set("active_name", u.name);
                Prefs.set("active_avatar", u.face);
                Accounts.rememberCurrent();
                Ui.toast(this, "登录成功：" + u.name);
                loadState();
            });
        });
    }

    private void newCode() {
        running = false;
        handler.removeCallbacks(poll);
        handler.removeCallbacks(tick);
        authCode = "";
        deadline = 0;
        status.setText(Lang.t("正在获取二维码…"));
        ticker.setText("");
        qrView.setImageDrawable(null);
        Ui.bg(() -> {
            try {
                String[] got = null;
                boolean w = true;
                try {
                    got = BiliApi.webQrGenerate();
                } catch (Throwable t) {
                    got = null;
                }
                if (got == null) {
                    w = false;
                    got = BiliApi.tvAuthCode();
                }
                final String[] data = got;
                final boolean qw = w;
                webQr = qw;
                final Bitmap bmp = qr(data[1]);
                authCode = data[0];
                lastQr = bmp;
                Ui.ui(() -> {
                    if (bmp != null) qrView.setImageBitmap(bmp);
                    status.setText(Lang.t("等待手机端扫码"));
                    refresh.setText(Lang.t("换一张"));
                    running = true;
                    deadline = System.currentTimeMillis() + QR_LIFE * 1000L;
                    handler.removeCallbacks(poll);
                    handler.removeCallbacks(tick);
                    handler.postDelayed(poll, 900);
                    handler.postDelayed(tick, 1000);
                });
            } catch (Throwable t) {
                final String msg = Ui.msg(t, "获取二维码失败");
                Ui.ui(() -> {
                    status.setText("获取失败：" + msg);
                    ticker.setText(Lang.t("点下方「刷新二维码」重试"));
                });
            }
        });
    }

    /** 白底黑块 + 2 格静区，小屏也能扫到。 */
    /** 把当前登录码放大到整屏，方便手表的摄像头或手机远一点扫；点任意处关闭。 */
    private void openQrFull() {
        if (lastQr == null) {
            Ui.toast(this, "二维码还没出来，稍等一下");
            return;
        }
        final android.app.Dialog d = new android.app.Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        ImageView big = new ImageView(this);
        big.setImageBitmap(lastQr);
        big.setBackgroundColor(Color.WHITE);
        big.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int pad = Ui.dp(this, 10);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT);
        lp.setMargins(pad, Ui.dp(this, 34), pad, Ui.dp(this, 30));
        big.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        root.addView(big, lp);
        TextView tip = Ui.text(this, "点任意处关闭", 8, 0xCCFFFFFF);
        tip.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 24));
        tlp.gravity = Gravity.BOTTOM;
        tlp.bottomMargin = Ui.dp(this, 6);
        root.addView(tip, tlp);
        root.setOnClickListener(v -> d.dismiss());
        big.setOnClickListener(v -> d.dismiss());
        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0xFF000000));
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT);
            w.setDimAmount(0f);
        }
        d.show();
        if (w != null) w.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT);
    }

    private Bitmap qr(String text) {
        try {
            QrCode code = QrCode.encodeText(text, QrCode.Ecc.MEDIUM);
            int n = code.size;
            int quiet = 4;
            int total = n + quiet * 2;
            int px = Math.max(1, (int) (Math.min(Ui.availWidth(this), Ui.height(this)) / total));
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
        // 从扫码 / 账号页回来：当前账号可能已经换了，状态卡要跟着变
        String mid = Prefs.get("DedeUserID");
        if (!mid.equals(shownMid)) {
            shownMid = mid;
            loadState();
            if (!mid.isEmpty()) {
                String who = Prefs.get("active_name");
                Ui.toast(this, "已切换到 " + (who.isEmpty() ? "UID " + mid : who));
                running = false;
                handler.removeCallbacks(poll);
                handler.removeCallbacks(tick);
                status.setText(Lang.t("登录成功"));
                ticker.setText(Lang.t("已写入，可在账号页切换"));
                return;
            }
        }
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
        handler.removeCallbacks(tick);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(poll);
        handler.removeCallbacks(tick);
        super.onDestroy();
    }
}
