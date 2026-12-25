package com.bili.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.text.method.ScrollingMovementMethod;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/** 检查更新：读 GitHub 上的公开 update.json，比版本号，下载后校验大小/SHA-256 交给安装器。 */
public final class Update {
    private static final String API =
            "https://api.github.com/repos/honkainexusanima/BiliWatch-update/contents/update.json?ref=main";
    private static final String RAW =
            "https://raw.githubusercontent.com/honkainexusanima/BiliWatch-update/main/update.json";
    private static final String PROJECT = "https://github.com/honkainexusanima/BiliWatch";
    private static final long INTERVAL = 3L * 24 * 3600 * 1000;

    private Update() {
    }

    public interface Callback {
        void onResult(Info info, String error);
    }

    public static final class Info {
        public int code;
        public String name = "";
        public String github = "";
        public String doubao = "";
        public String notes = "";
        public String sha = "";
        public long size;
    }

    /** 拿到当前安装包的 versionCode。 */
    public static int myCode(Activity a) {
        try {
            return a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionCode;
        } catch (Throwable t) {
            return 0;
        }
    }

    public static String myName(Activity a) {
        try {
            return a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "0";
        }
    }

    public static void check(Activity a, Callback cb) {
        Ui.bg(() -> {
            Info info = null;
            String error = null;
            try {
                String body = null;
                Exception first = null;
                try {
                    // raw 直链走 CDN，不走 API 限额；加时间戳绕过 CDN 缓存
                    body = fetch(RAW + "?t=" + System.currentTimeMillis(), "application/json");
                } catch (Exception e) {
                    first = e;
                }
                if (body == null || !body.trim().startsWith("{")) {
                    try {
                        body = fetch(API, "application/vnd.github.raw+json");
                    } catch (Exception e) {
                        if (first != null) throw first;
                        throw e;
                    }
                }
                JSONObject o = new JSONObject(body);
                info = new Info();
                info.code = o.optInt("versionCode", 0);
                info.name = o.optString("versionName", "");
                String legacy = o.optString("apkUrl", "");
                info.github = apkUrl(o.optString("apkUrlGithub", legacy));
                info.doubao = apkUrl(o.optString("apkUrlDoubao", legacy));
                info.notes = o.optString("notes", "");
                info.size = o.optLong("size", 0);
                info.sha = o.optString("sha256", "");
                // 低安卓版本（< 7.0）用 minSdk 21 的兼容包，避免下载到装不上的常规包
                if (Build.VERSION.SDK_INT < 24) {
                    String lg = o.optString("apkLiteUrlGithub", o.optString("apkLiteUrl", ""));
                    String ld = o.optString("apkLiteUrlDoubao", o.optString("apkLiteUrl", ""));
                    if (!lg.isEmpty() || !ld.isEmpty()) {
                        if (!lg.isEmpty()) info.github = lg;
                        if (!ld.isEmpty()) info.doubao = ld;
                        long ls = o.optLong("sizeLite", 0);
                        String lh = o.optString("sha256Lite", "");
                        if (ls > 0) info.size = ls;
                        if (!lh.isEmpty()) info.sha = lh;
                    }
                }
                if (info.code <= 0 || info.name.isEmpty()
                        || (info.github.isEmpty() && info.doubao.isEmpty())) {
                    throw new Exception("更新清单字段不完整");
                }
            } catch (Exception e) {
                error = e.getMessage() == null ? e.toString() : e.getMessage();
            }
            final Info fi = info;
            final String fe = error;
            Ui.ui(() -> cb.onResult(fi, fe));
        });
    }

    /** 清单里偶尔会写成 /releases/tag/download/…（GitHub 上不存在，只会返回 404 网页），顺手纠正。 */
    private static String apkUrl(String u) {
        if (u == null || u.isEmpty()) return "";
        String s = u.trim();
        if (s.contains("/releases/tag/download/")) s = s.replace("/releases/tag/download/", "/releases/download/");
        if (s.startsWith("http://github.com/")) s = "https://" + s.substring(7);
        return s;
    }

    /** 启动时静默检查，3 天内只查一次；有新版本才弹窗。 */
    public static void auto(final Activity a) {
        long at = 0;
        try {
            at = Long.parseLong(Prefs.get("update_at", "0"));
        } catch (Throwable ignored) {
        }
        if (System.currentTimeMillis() - at < INTERVAL) return;
        Prefs.set("update_at", String.valueOf(System.currentTimeMillis()));
        check(a, (info, error) -> {
            if (info == null || info.code <= myCode(a)) return;
            dialog(a, info, false);
        });
    }

    public static void manual(Activity a) {
        Ui.toast(a, "检查更新中…");
        check(a, (info, error) -> {
            if (info == null) {
                alert(a, "检查更新失败", (error == null ? "无法读取更新清单" : error)
                        + "\n\n请联网后重试。");
                return;
            }
            if (info.code <= myCode(a)) {
                alert(a, "已是最新版本", "当前版本 " + myName(a)
                        + "\nGitHub 最新版本 " + info.name
                        + "\n\n" + (info.notes == null ? "" : info.notes.trim()));
                return;
            }
            dialog(a, info, true);
        });
    }

    private static void dialog(final Activity a, final Info info, boolean manual) {
        String notes = info.notes == null ? "" : info.notes.trim();
        if (notes.isEmpty()) notes = "含问题修复与改进";
        String text = "当前 " + myName(a) + " → " + info.name
                + "\n\n新功能：\n" + notes
                + (info.size > 0 ? "\n\n安装包 " + (info.size / 1024) + " KB" : "");
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.sp(a, 9));
        tv.setTextColor(Ui.TEXT);
        tv.setPadding(Ui.dp(a, 8), Ui.dp(a, 4), Ui.dp(a, 8), Ui.dp(a, 4));
        tv.setMovementMethod(new ScrollingMovementMethod());
        Sheet.show(a, "发现新版本 " + info.name, tv, "下载", () -> download(a, info), "稍后", null);
    }

    private static void alert(Activity a, String title, String msg) {
        TextView tv = new TextView(a);
        tv.setText(msg);
        tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.sp(a, 9));
        tv.setTextColor(Ui.TEXT);
        tv.setPadding(Ui.dp(a, 8), Ui.dp(a, 4), Ui.dp(a, 8), Ui.dp(a, 4));
        tv.setMovementMethod(new ScrollingMovementMethod());
        Sheet.view(a, title, tv, "知道了", null);
    }


    private static void download(final Activity a, final Info info) {
        Ui.toast(a, "开始下载 " + info.name + " 安装包…");
        final Progress.Ticket tk = Progress.begin(a, "下载新版本 " + info.name);
        tk.update("正在取安装包 " + (info.size > 0 ? "· " + info.size / 1024 + " KB" : ""), -1);
        Ui.bg(() -> {
            String err = null;
            File apk = null;
            try {
                byte[] data = null;
                Exception first = null;
                // 网络抖一下/半路断流很常见，整体再试一轮
                for (int attempt = 0; attempt < 2 && data == null; attempt++) {
                    if (!info.github.isEmpty()) {
                        try {
                            data = fetchBytes(info.github);
                        } catch (Exception e) {
                            first = e;
                        }
                    }
                    if (data == null && !info.doubao.isEmpty()) {
                        try {
                            data = fetchBytes(info.doubao);
                        } catch (Exception e) {
                            err = first == null ? e.getMessage() : "下载失败，备用源也不行：" + e.getMessage();
                        }
                    }
                    if (data == null && attempt == 0) {
                        try {
                            Thread.sleep(800);
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                            throw new Exception("已取消");
                        }
                    }
                }
                if (data == null) throw new Exception(err == null ? "下载链接为空" : err);
                // 字节数只是参考值：清单里的 size 可能比 CDN 上的包旧，或被中转改写；
                // 真正作数的是 SHA-256 与安装包本身。只有两个都没有时才拿大小兜底。
                if (!info.sha.isEmpty()) {
                    String got = sha256(data);
                    if (!got.equalsIgnoreCase(info.sha)) {
                        throw new Exception("安装包校验失败：SHA-256 不一致（收到 "
                                + data.length + " 字节）");
                    }
                } else if (info.size > 0 && Math.abs(data.length - info.size) > 4096) {
                    throw new Exception("安装包大小不符（" + data.length + " / " + info.size + "）");
                }
                File dir = new File(a.getFilesDir(), "ext");
                if (!dir.exists() && !dir.mkdirs()) throw new Exception("无法创建下载目录");
                File out = new File(dir, "BiliWatch-" + info.name.replaceAll("[^0-9A-Za-z._-]", "_") + ".apk");
                FileOutputStream fos = new FileOutputStream(out);
                fos.write(data);
                fos.close();
                // 落地后再确认一遍：包名要对、版本号不能倒退，否则安装器会拒装
                android.content.pm.PackageInfo pi = a.getPackageManager()
                        .getPackageArchiveInfo(out.getAbsolutePath(), 0);
                if (pi == null) throw new Exception("安装包解析失败，文件可能不完整");
                if (!a.getPackageName().equals(pi.packageName)) {
                    throw new Exception("安装包包名不对（" + pi.packageName + "）");
                }
                if (info.code > 0 && pi.versionCode < info.code) {
                    throw new Exception("安装包版本号比清单低（" + pi.versionCode + " < " + info.code + "）");
                }
                apk = out;
            } catch (Exception e) {
                err = e.getMessage() == null ? e.toString() : e.getMessage();
            }
            final File f = apk;
            final String fe = err;
            Ui.ui(() -> {
                if (f == null) {
                    tk.fail("下载失败：" + (fe == null ? "未知错误" : fe));
                    alert(a, "下载失败", fe == null ? "未知错误" : fe);
                    return;
                }
                tk.done("安装包已下载，正在校验安装");
                install(a, f);
            });
        });
    }

    private static void install(Activity a, File apk) {
        if (android.os.Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) {
            Ui.toast(a, "允许装未知应用再试");
            try {
                a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + a.getPackageName())));
            } catch (Throwable ignored) {
            }
            return;
        }
        try {
            Uri uri = ExtFileProvider.uriFor(apk);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
        } catch (Throwable t) {
            Ui.toast(a, "打不开安装器，用文件管理器" + apk.getName());
        }
    }

    /**
     * 取安装包字节。自己跟 302（CDN 短链会跳到签名地址，个别老 ROM 的
     * HttpURLConnection 跟丢跳转，会把 2 字节的跳转体当成品），
     * 显式要求不压缩，按 Content-Length 判断有没有被截断，最后确认是 APK 的 zip 头。
     */
    private static byte[] fetchBytes(String url) throws Exception {
        String cur = url;
        for (int hop = 0; hop < 6; hop++) {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(cur).openConnection();
                conn.setConnectTimeout(12000);
                conn.setReadTimeout(45000);
                conn.setInstanceFollowRedirects(false);
                conn.setRequestProperty("User-Agent", "BiliWatch-Updater");
                conn.setRequestProperty("Accept", "application/vnd.android.package-archive,*/*");
                conn.setRequestProperty("Accept-Encoding", "identity");
                int code = conn.getResponseCode();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    String loc = conn.getHeaderField("Location");
                    if (loc == null || loc.isEmpty()) throw new Exception("跳转地址为空");
                    cur = new URL(new URL(cur), loc).toString();
                    continue;
                }
                if (code != 200 && code != 206) {
                    throw new Exception("下载 HTTP " + code + "（" + host(cur) + "）");
                }
                long expect = conn.getContentLengthLong();
                InputStream in = conn.getInputStream();
                java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream(
                        expect > 0 && expect < 8 * 1024 * 1024 ? (int) expect : 8192);
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                in.close();
                byte[] data = bos.toByteArray();
                if (expect > 0 && data.length != expect) {
                    throw new Exception("下载中断：收到 " + data.length + " / " + expect + " 字节");
                }
                if (data.length < 4 || data[0] != 'P' || data[1] != 'K') {
                    throw new Exception("下载到的不是安装包（" + data.length
                            + " 字节，来自 " + host(cur) + "）");
                }
                return data;
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        throw new Exception("跳转次数过多");
    }

    private static String host(String url) {
        try {
            String h = new URL(url).getHost();
            return h == null ? url : h;
        } catch (Throwable t) {
            return url;
        }
    }

    private static String fetch(String url, String accept) throws Exception {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(12000);
            conn.setReadTimeout(12000);
            conn.setRequestProperty("Accept", accept);
            conn.setRequestProperty("User-Agent", "BiliWatch-Update");
            conn.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
            int code = conn.getResponseCode();
            if (code != 200) throw new Exception("GitHub HTTP " + code);
            InputStream in = conn.getInputStream();
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            in.close();
            return new String(bos.toByteArray(), "UTF-8");
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String sha256(byte[] data) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] d = md.digest(data);
        StringBuilder sb = new StringBuilder();
        for (byte b : d) sb.append(String.format(java.util.Locale.US, "%02x", b & 0xff));
        return sb.toString();
    }
}
