package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/**
 * YouTube 可选扩展：主安装包只放入口与下载器，扩展 APK 按需下载、校验、安装。
 * 下载/安装方式与扫码助手扩展一致，扩展与主应用使用同一签名证书。
 */
public class YoutubeExtActivity extends Activity {
    private static final String EXT_URL = "https://aka.doubaocdn.com/s/d38YOKkwrw";
    private static final String EXT_NAME = "BiliWatch-YouTube-ext-1.5.apk";
    private static final long EXT_SIZE = 54782L;
    private static final String EXT_SHA =
            "0b9330fed5d833de43955a516fb94b266955ed2da560ea551dff05074ca85d01";
    private static final String EXT_PKG = "com.bili.watch.youtube";
    private static final long EXT_VERSION = 6L;
    private static final String EXT_ACT = "com.bili.watch.youtube.YouTubeActivity";
    private static final String APK_MIME = "application/vnd.android.package-archive";

    private LinearLayout body;
    private TextView status;
    private volatile boolean busy;
    private volatile boolean alive = true;

    public static Intent intent(Activity a) {
        return new Intent(a, YoutubeExtActivity.class);
    }

    /** 已安装且签名一致时直接进入扩展页；未安装才落到下载/管理页。 */
    public static void open(Activity a) {
        open(a, null);
    }

    /** 带视频 ID 打开扩展：扩展内部会用原生播放器直接播，不再走 WebView。 */
    public static void open(Activity a, String videoId) {
        if (installed(a) && signaturesMatch(a)) {
            launch(a, videoId);
        } else {
            a.startActivity(intent(a));
        }
    }

    private static boolean installed(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(EXT_PKG, 0).versionCode >= EXT_VERSION;
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean signaturesMatch(Context c) {
        try {
            return c.getPackageManager().checkSignatures(c.getPackageName(), EXT_PKG)
                    == PackageManager.SIGNATURE_MATCH;
        } catch (Throwable t) {
            return false;
        }
    }

    private static void launch(Activity a) {
        launch(a, null);
    }

    private static void launch(Activity a, String videoId) {
        Intent i = new Intent();
        i.setClassName(EXT_PKG, EXT_ACT);
        i.putExtra("host_package", a.getPackageName());
        if (videoId != null && !videoId.isEmpty()) i.putExtra("youtube_id", videoId);
        a.startActivity(i);
        a.overridePendingTransition(0, 0);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        android.widget.FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        page.addView(Ui.topBar(this, "YouTube 扩展", v -> finish(), null));
        ScrollView sc = Ui.scrollView(this);
        sc.setVerticalScrollBarEnabled(false);
        body = Ui.col(this);
        body.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 16));
        sc.addView(body);
        page.addView(sc, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    @Override
    protected void onDestroy() {
        alive = false;
        super.onDestroy();
    }

    private File apkFile() {
        return new File(new File(getFilesDir(), "ext"), EXT_NAME);
    }

    private boolean packagePresent() {
        try {
            getPackageManager().getPackageInfo(EXT_PKG, 0);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean installed() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(EXT_PKG, 0);
            return pi.versionCode >= EXT_VERSION;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean signaturesMatch() {
        try {
            return getPackageManager().checkSignatures(getPackageName(), EXT_PKG)
                    == PackageManager.SIGNATURE_MATCH;
        } catch (Throwable t) {
            return false;
        }
    }

    private void render() {
        if (body == null) return;
        body.removeAllViews();

        LinearLayout hero = Ui.col(this);
        hero.setBackground(Ui.glass(this, 14));
        hero.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
        LinearLayout head = Ui.row(this);
        head.addView(Ui.bold(this, "YouTube", 14, Ui.TEXT), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        head.addView(Ui.text(this, "扩展包 1.3", 8, Ui.ACCENT));
        hero.addView(head);
        TextView desc = Ui.text(this, "原生界面 + 官方 InnerTube 接口，播放走系统播放器，不依赖 WebView。", 8.5f, Ui.SUB);
        desc.setLineSpacing(Ui.dp(this, 1), 1.2f);
        desc.setPadding(0, Ui.dp(this, 4), 0, 0);
        hero.addView(desc);
        body.addView(hero, Cards.fullWidth(this, 4));

        status = Ui.text(this, "", 9, Ui.SUB);
        status.setPadding(Ui.dp(this, 2), Ui.dp(this, 6), Ui.dp(this, 2), Ui.dp(this, 2));
        body.addView(status);

        if (installed() && signaturesMatch()) {
            body.addView(Cards.section(this, "扩展已安装"));
            action("打开 YouTube", "首页 / 热门 / 订阅 / 我的", Ui.ACCENT, this::openExtension);
            action("卸载 YouTube 扩展", "只卸载扩展，不影响 B 站账号与数据", Ui.RED,
                    () -> startActivity(new Intent(Intent.ACTION_DELETE,
                            Uri.parse("package:" + EXT_PKG))));
            status.setText("扩展包已安装，可直接打开。");
        } else {
            body.addView(Cards.section(this, "安装扩展包"));
            body.addView(packCard());
            status.setText(packagePresent()
                    ? (signaturesMatch() ? "扩展版本过旧，请重新下载覆盖安装" : "扩展签名不一致，请卸载后重装")
                    : "YouTube 不内置在主安装包，按需下载扩展后使用。");
        }

        body.addView(Ui.text(this,
                "下载会校验大小与 SHA-256；Cookie 只留在扩展目录。1.3 起不再用 WebView，界面与播放都在扩展内完成。",
                8, Ui.SUB), Cards.fullWidth(this, 6));
    }

    private View packCard() {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.glass(this, 12));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        LinearLayout head = Ui.row(this);
        head.addView(Ui.bold(this, "YouTube 扩展 1.3", 10.5f, Ui.TEXT),
                Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        head.addView(Ui.text(this, size(EXT_SIZE), 8, Ui.SUB));
        card.addView(head);
        TextView sub = Ui.text(this, "APK · 按需下载 · 校验大小与 SHA-256", 8, Ui.SUB);
        sub.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 4));
        card.addView(sub);

        File f = apkFile();
        boolean ready = f.isFile() && f.length() == EXT_SIZE;
        card.addView(Ui.text(this, ready ? "安装包已下载 · " + size(f.length()) : "安装包未下载",
                8, ready ? Ui.GREEN : Ui.SUB));

        TextView dl = Ui.accentButton(this, ready ? "重新下载扩展包" : "下载 YouTube 扩展");
        dl.setOnClickListener(v -> startDownload());
        card.addView(dl, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 29)));
        if (ready) {
            actionIn(card, "安装已下载扩展包", "使用系统安装器安装", Ui.GREEN, v -> installApk(f));
            actionIn(card, "删除已下载安装包", "只删 APK，不影响已安装扩展", Ui.RED, v -> {
                if (f.delete()) {
                    Ui.toast(this, "已删除安装包");
                    render();
                }
            });
        }
        return card;
    }

    private void action(String label, String desc, int color, final Runnable r) {
        actionIn(body, label, desc, color, v -> r.run());
    }

    private void actionIn(LinearLayout parent, String label, String desc, int color,
                          View.OnClickListener click) {
        LinearLayout row = Ui.col(this);
        row.setBackground(Ui.stroke(Ui.BG2, Ui.LINE, 10, this));
        row.setPadding(Ui.dp(this, 9), Ui.dp(this, 7), Ui.dp(this, 9), Ui.dp(this, 7));
        row.setLayoutParams(Cards.fullWidth(this, 4));
        row.addView(Ui.bold(this, label, 10, color));
        TextView d = Ui.text(this, desc, 8, Ui.SUB);
        d.setPadding(0, Ui.dp(this, 2), 0, 0);
        row.addView(d);
        row.setOnClickListener(click);
        parent.addView(row);
    }

    private void startDownload() {
        if (busy) {
            Ui.toast(this, "扩展包正在下载，请稍候");
            return;
        }
        busy = true;
        final Progress.Ticket tk = Progress.begin(this, "YouTube 扩展下载");
        new Thread(() -> {
            Throwable err = null;
            File dir = new File(getFilesDir(), "ext");
            File tmp = new File(dir, "youtube-ext.tmp");
            File out = apkFile();
            try {
                if (!dir.exists() && !dir.mkdirs()) throw new RuntimeException("无法创建扩展目录");
                if (tmp.exists() && !tmp.delete()) throw new RuntimeException("无法清理临时文件");
                downloadTo(tmp, tk);
                PackageInfo pi = getPackageManager().getPackageArchiveInfo(tmp.getAbsolutePath(), 0);
                if (pi == null || !EXT_PKG.equals(pi.packageName)) throw new RuntimeException("安装包包名不符");
                if (out.exists() && !out.delete()) throw new RuntimeException("无法替换旧安装包");
                if (!tmp.renameTo(out)) throw new RuntimeException("保存扩展包失败");
            } catch (Throwable t) {
                err = t;
                if (tmp.isFile()) tmp.delete();
            }
            final Throwable failed = err;
            Ui.ui(() -> {
                busy = false;
                if (!alive) {
                    if (tk != null) tk.fail("页面已关闭");
                    return;
                }
                if (failed != null) {
                    String msg = failed.getMessage() == null ? failed.toString() : failed.getMessage();
                    tk.fail("下载失败：" + msg);
                    Ui.toast(this, "下载失败：" + msg);
                    render();
                    status.setText("下载失败：" + msg);
                    return;
                }
                tk.done("扩展包已下载，正在打开安装器");
                Ui.toast(this, "扩展包下载完成");
                installApk(apkFile());
            });
        }, "yt-ext-download").start();
    }

    private void downloadTo(File out, Progress.Ticket tk) throws Exception {
        HttpURLConnection conn = null;
        InputStream in = null;
        FileOutputStream os = null;
        try {
            conn = (HttpURLConnection) new URL(EXT_URL).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "BiliWatch-YouTube-Ext");
            int code = conn.getResponseCode();
            if (code != 200 && code != 206) throw new RuntimeException("服务器返回 HTTP " + code);
            long total = conn.getContentLength();
            in = conn.getInputStream();
            os = new FileOutputStream(out);
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[16384];
            long got = 0;
            int n;
            while ((n = in.read(buf)) > 0) {
                os.write(buf, 0, n);
                md.update(buf, 0, n);
                got += n;
                if (tk != null && total > 0) tk.update("已下载 " + (got * 100 / total) + "%",
                        (int) (got * 100 / total));
            }
            os.flush();
            if (got != EXT_SIZE) throw new RuntimeException("文件大小不符：收到 " + got + "，应为 " + EXT_SIZE);
            String sha = hex(md.digest());
            if (!sha.equalsIgnoreCase(EXT_SHA)) throw new RuntimeException("SHA-256 校验失败");
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) {}
            try { if (os != null) os.close(); } catch (Throwable ignored) {}
            if (conn != null) conn.disconnect();
        }
    }

    private void installApk(File f) {
        if (!f.isFile()) {
            Ui.toast(this, "安装包不存在，请先下载");
            return;
        }
        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            Ui.toast(this, "请允许安装未知应用后再点一次安装");
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getPackageName())));
            } catch (Throwable ignored) {
            }
            return;
        }
        try {
            Uri uri = ExtFileProvider.uriFor(f);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, APK_MIME);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable t) {
            Ui.toast(this, "打不开安装器：" + (t.getMessage() == null ? t.toString() : t.getMessage()));
        }
    }

    private void openExtension() {
        if (!signaturesMatch()) {
            Ui.toast(this, "扩展签名不一致，请卸载后重装");
            return;
        }
        try {
            launch(this);
        } catch (Throwable t) {
            Ui.toast(this, "无法打开 YouTube 扩展：" + (t.getMessage() == null ? t.toString() : t.getMessage()));
        }
    }

    private static String size(long bytes) {
        return String.format(java.util.Locale.CHINA, "%.1f KB", bytes / 1024.0);
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }
}
