package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 扫码桥：相机与解码交给外接扫码助手，本应用只负责确认登录。
 * 三种结果都能兜住：助手直接写入账号、助手回传登录码文本（本地自己解）、
 * 助手被拒/没装时给出可点的补救入口，不再只弹一个 toast 就结束。
 */
public class ScanBridgeActivity extends Activity {
    /** 扫码助手新版 action。 */
    private static final String ACTION_SCAN = "com.bili.watch.scan.action.SCAN";
    /** 旧版助手 action，仍兼容。 */
    private static final String ACTION_SCAN_OLD = "com.miyoushe.watch.scan.action.SCAN";
    private static final String PKG_SCAN = "com.bili.watch.scan";
    private static final String PKG_SCAN_OLD = "com.miyoushe.watch.scan";
    private static final String API_SCAN = "com.bili.watch.scan.ScanApiActivity";
    /** 扫码助手 APK 下载页，与「米游社手表版开发」外接工具同一份。 */
    private static final String SCAN_URL = "https://aka.doubaocdn.com/s/xnnyZyHsHN";
    private static final int REQ_SCAN = 76;

    public static Intent intent(Context c) {
        return new Intent(c, ScanBridgeActivity.class);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        // 被回收后重建：不要在这里 finish，否则助手回传的结果会丢。
        if (b == null) openScanner();
    }

    /** 助手是否已安装（优先查包名，避免部分 ROM 不返回隐式 action 解析）。 */
    static boolean hasScanner(Context c) {
        return scannerPackage(c) != null;
    }

    private static String scannerPackage(Context c) {
        PackageManager pm = c.getPackageManager();
        for (String pkg : new String[]{PKG_SCAN, PKG_SCAN_OLD}) {
            try {
                pm.getPackageInfo(pkg, 0);
                return pkg;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private void openScanner() {
        String pkg = scannerPackage(this);
        if (pkg == null) {
            guide("没装扫码助手");
            return;
        }
        // 先点名启动：部分 ROM 的隐式解析会漏掉带 DEFAULT 的导出 Activity
        if (PKG_SCAN.equals(pkg)) {
            try {
                Intent i = new Intent(ACTION_SCAN);
                i.setClassName(PKG_SCAN, API_SCAN);
                i.putExtra("mode", "bili");
                startActivityForResult(i, REQ_SCAN);
                return;
            } catch (Throwable ignored) {
            }
        }
        for (String action : new String[]{ACTION_SCAN, ACTION_SCAN_OLD}) {
            Intent i = new Intent(action);
            i.setPackage(pkg);
            i.putExtra("mode", "bili");
            try {
                startActivityForResult(i, REQ_SCAN);
                return;
            } catch (Throwable ignored) {
            }
        }
        guide("助手打不开");
    }

    /** 缺助手 / 授权被拒时的引导：重启助手、看授权、下载、粘贴登录兜底。 */
    private void guide(String why) {
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2));
        TextView text = Ui.text(this,
                ("没装扫码助手".equals(why)
                        ? "相机取景和解码都由「扫码助手」完成，BiliWatch 只接收结果并确认登录，不额外申请相机权限。\n"
                        : "助手没有返回结果。若之前点过“拒绝”，要到助手的「授权管理」里把 BiliWatch 改回允许。\n"),
                9, Ui.TEXT);
        text.setLineSpacing(Ui.dp(this, 2), 1f);
        body.addView(text);

        if (hasScanner(this)) {
            TextView open = Ui.accentButton(this, "打开扫码助手");
            open.setOnClickListener(v -> {
                Sheet.close(this);
                openHelper();
            });
            body.addView(open, top(6));

            TextView retry = Ui.button(this, "重试扫码");
            retry.setOnClickListener(v -> {
                Sheet.close(this);
                openScanner();
            });
            body.addView(retry, top(4));
        } else {
            TextView dl = Ui.accentButton(this, "下载扫码助手");
            dl.setOnClickListener(v -> openUrl());
            body.addView(dl, top(6));

            TextView copy = Ui.button(this, "复制下载链接");
            copy.setOnClickListener(v -> {
                Ui.copyToClipboard(this, SCAN_URL);
                Ui.toast(this, "下载链接已复制");
            });
            body.addView(copy, top(4));

            TextView retry = Ui.button(this, "我已安装，重试");
            retry.setOnClickListener(v -> {
                Sheet.close(this);
                openScanner();
            });
            body.addView(retry, top(4));
        }

        TextView paste = Ui.text(this, "没有相机？改用粘贴登录信息", 9, Ui.ACCENT);
        paste.setGravity(Gravity.CENTER);
        paste.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 2));
        paste.setOnClickListener(v -> {
            Sheet.close(this);
            Intent i = new Intent(this, LoginActivity.class);
            i.putExtra("paste_login", true);
            startActivity(i);
            finish();
        });
        body.addView(paste);

        Sheet.view(this, "扫码未完成", body, "关闭", null);
    }

    /** 打开助手主页，里面能进「外部应用授权管理」。 */
    private void openHelper() {
        String pkg = scannerPackage(this);
        Intent i = pkg == null ? null : getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) {
            Ui.toast(this, "打不开扫码助手，请手动从桌面启动");
            return;
        }
        try {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable t) {
            Ui.toast(this, "打不开扫码助手，请手动从桌面启动");
        }
    }

    private LinearLayout.LayoutParams top(int dp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, dp);
        return lp;
    }

    private void openUrl() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(SCAN_URL)));
        } catch (Throwable t) {
            Ui.copyToClipboard(this, SCAN_URL);
            Ui.toast(this, "没有浏览器，链接已复制");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_SCAN) return;
        if (data == null) {
            guide("助手没有回传结果");
            return;
        }
        String err = data.getStringExtra("error");
        String resultType = data.getStringExtra("result_type");
        String appName = data.getStringExtra("app_name");
        String message = data.getStringExtra("message");
        boolean oldHelperOk = resultType == null && appName != null && !appName.trim().isEmpty()
                && message != null && (message.contains("登录") || message.contains("导入"));
        if ("bili_account".equals(resultType) || oldHelperOk) {
            String who = appName == null || appName.trim().isEmpty() ? "该账号" : appName.trim();
            Ui.toast(this, "已登录：" + who);
            refreshProfile();
            setResult(RESULT_OK, data);
            finish();
            return;
        }
        if (err != null && !err.isEmpty()) {
            guide(message == null || message.isEmpty() ? "扫码未完成" : message);
            return;
        }
        String text = data.getStringExtra("text");
        if (text == null || text.trim().isEmpty()) text = message;
        if (text == null || text.trim().isEmpty()) {
            guide("助手没返回内容");
            return;
        }
        handleText(text.trim());
    }

    /** 助手只回传文本时的本地兜底：登录码自己解，链接直接开，其余给明确提示。 */
    private void handleText(String content) {
        if (content.contains("SESSDATA")) {
            confirmLogin(content, Accounts.fromText(content));
            return;
        }
        Accounts.Account qr = QrPayload.decodeAccount(content);
        if (qr != null) {
            confirmLogin(content, qr);
            return;
        }
        if (QrPayload.looks(content)) {
            Sheet.confirm(this, "登录码已过期",
                    "这台设备上的二维码是一段时间前生成的。请在另一台设备上点“刷新”后再扫。",
                    "知道了", null);
            return;
        }
        if (Links.looks(content)) {
            Links.open(this, content);
            finish();
            return;
        }
        Sheet.confirm(this, "不是登录码", "识别到：" + Ui.ellipsis(content, 60), "知道了", null);
    }

    private void confirmLogin(final String content, final Accounts.Account account) {
        String who = account == null || account.name == null || account.name.isEmpty()
                ? "" : "\n账号：" + account.name;
        TextView preview = Ui.text(this,
                "已识别登录信息，确认后写入本机账号" + who + "\n" + Ui.ellipsis(content, 70), 8.5f, Ui.SUB);
        preview.setMaxLines(6);
        Sheet.confirmView(this, "扫码登录", preview, "确认登录", () -> {
            startActivity(LoginActivity.intentWithText(this, content));
            finish();
        });
    }

    /** 助手把账号写进来了，但名字/头像可能还是旧的，补一次 nav 回填。 */
    private void refreshProfile() {
        Ui.bg(() -> {
            try {
                Models.User u = BiliApi.nav();
                if (!u.login) return;
                if (u.mid > 0) Prefs.set("DedeUserID", String.valueOf(u.mid));
                if (u.name != null && !u.name.isEmpty()) Prefs.set("active_name", u.name);
                if (u.face != null && !u.face.isEmpty()) Prefs.set("active_avatar", u.face);
                Accounts.rememberCurrent();
            } catch (Throwable ignored) {
            }
        });
    }
}
