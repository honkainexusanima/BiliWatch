package bw;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** 桌面版更新检查：读 BiliWatch-update 的 update.json，比对 desktop.versionName。 */
final class Updater {
    static final String VERSION = "2.9.206";
    static final String MANIFEST =
            "https://raw.githubusercontent.com/honkainexusanima/BiliWatch-update/main/update.json";
    static final String FALLBACK_RELEASE =
            "https://github.com/honkainexusanima/BiliWatch-update/releases";

    private Updater() {
    }

    static final class Info {
        String version = "";
        String notes = "";
        String releaseUrl = FALLBACK_RELEASE;
        String windows = "";
        String debian = "";
        String portable = "";
        boolean newer;

        /** 当前系统对应的安装包直链。 */
        String forThisPlatform() {
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("win") && !windows.isEmpty()) return windows;
            if (os.contains("linux") && !debian.isEmpty()) return debian;
            return portable.isEmpty() ? releaseUrl : portable;
        }

        String platformName() {
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("win")) return "Windows x64";
            if (os.contains("linux")) return "Debian/Ubuntu";
            if (os.contains("mac")) return "便携包（macOS 未单独打包）";
            return "便携包";
        }
    }

    /** 网络失败会抛异常，调用方决定是否提示。 */
    static Info check() throws Exception {
        String body = fetch(MANIFEST + "?t=" + System.currentTimeMillis() / 60000L);
        JSONObject root = new JSONObject(body);
        Info info = new Info();
        JSONObject d = root.optJSONObject("desktop");
        if (d == null) {
            info.version = VERSION;
            info.notes = "清单里还没有桌面版条目";
            return info;
        }
        info.version = d.optString("versionName", "");
        info.notes = d.optString("notes", "");
        info.releaseUrl = d.optString("releaseUrl", FALLBACK_RELEASE);
        info.windows = d.optString("windows", "");
        info.debian = d.optString("debian", "");
        info.portable = d.optString("portable", "");
        info.newer = compare(info.version, VERSION) > 0;
        return info;
    }

    static int compare(String a, String b) {
        String[] x = a.split("[.\\-]");
        String[] y = b.split("[.\\-]");
        int n = Math.max(x.length, y.length);
        for (int i = 0; i < n; i++) {
            long p = i < x.length ? num(x[i]) : 0;
            long q = i < y.length ? num(y[i]) : 0;
            if (p != q) return p > q ? 1 : -1;
        }
        return 0;
    }

    private static long num(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') b.append(c);
            else break;
        }
        return b.length() == 0 ? 0 : Long.parseLong(b.toString());
    }

    /** 结果对话框：有新版本给下载/发布页按钮，没有就一句话。 */
    static void showDialog(java.awt.Component parent, Info info, String error) {
        if (error != null) {
            javax.swing.JOptionPane.showMessageDialog(parent, "检查更新失败：" + error,
                    "检查更新", javax.swing.JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (!info.newer) {
            javax.swing.JOptionPane.showMessageDialog(parent,
                    "已是最新版 " + VERSION, "检查更新", javax.swing.JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        javax.swing.JPanel box = U.col();
        box.add(U.bold("发现新版本 " + info.version, 15, U.TEXT));
        box.add(javax.swing.Box.createVerticalStrut(6));
        box.add(U.html("当前 " + VERSION + " · 目标平台 " + info.platformName()
                + (info.notes.isEmpty() ? "" : "\n" + info.notes), 12, U.SUB, 460, false));
        box.add(javax.swing.Box.createVerticalStrut(8));
        box.add(U.label("下载直链：" + info.forThisPlatform(), 11, U.ACCENT));
        String[] opts = {"下载安装包", "打开发布页", "稍后"};
        int r = javax.swing.JOptionPane.showOptionDialog(parent, box, "BiliWatch 更新",
                javax.swing.JOptionPane.DEFAULT_OPTION, javax.swing.JOptionPane.INFORMATION_MESSAGE,
                null, opts, opts[0]);
        if (r == 0) Shell.browse(info.forThisPlatform());
        else if (r == 1) Shell.browse(info.releaseUrl);
    }

    private static String fetch(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(10000);
        c.setRequestProperty("User-Agent", "BiliWatch-Desktop/" + VERSION);
        c.setRequestProperty("Cache-Control", "no-cache");
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
            return sb.toString();
        } finally {
            c.disconnect();
        }
    }
}
