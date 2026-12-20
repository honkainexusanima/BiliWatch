package bw;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** 桌面版更新检查：读 BiliWatch-update 的 update.json，比对 desktop.versionName。 */
final class Updater {
    static final String VERSION = "2.9.212";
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
        String macX64 = "";
        String macArm64 = "";
        String jarUrl = "";
        String jarSha256 = "";
        boolean newer;

        static boolean isMac() {
            return System.getProperty("os.name", "").toLowerCase().contains("mac");
        }

        static boolean isArm() {
            String a = System.getProperty("os.arch", "").toLowerCase();
            return a.contains("aarch64") || a.contains("arm");
        }

        /** 当前系统对应的安装包直链。 */
        String forThisPlatform() {
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("win") && !windows.isEmpty()) return windows;
            if (os.contains("mac")) {
                String want = isArm() ? macArm64 : macX64;
                if (!want.isEmpty()) return want;
                String other = isArm() ? macX64 : macArm64;
                if (!other.isEmpty()) return other;
            }
            if (os.contains("linux") && !debian.isEmpty()) return debian;
            return portable.isEmpty() ? releaseUrl : portable;
        }

        String platformName() {
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("win")) return "Windows x64";
            if (os.contains("linux")) return "Debian/Ubuntu";
            if (os.contains("mac")) return isArm() ? "macOS（Apple 芯片）" : "macOS（Intel）";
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
        info.macX64 = d.optString("macX64", "");
        info.macArm64 = d.optString("macArm64", "");
        info.jarUrl = d.optString("jarUrl", "");
        info.jarSha256 = d.optString("jarSha256", "");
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
        boolean canSelf = canSelfUpdate() && !info.jarUrl.isEmpty();
        String[] opts = canSelf
                ? new String[]{"一键更新", "下载安装包", "打开发布页", "稍后"}
                : new String[]{"下载安装包", "打开发布页", "稍后"};
        int r = javax.swing.JOptionPane.showOptionDialog(parent, box, "BiliWatch 更新",
                javax.swing.JOptionPane.DEFAULT_OPTION, javax.swing.JOptionPane.INFORMATION_MESSAGE,
                null, opts, opts[0]);
        int base = canSelf ? 1 : 0;
        if (canSelf && r == 0) selfUpdate(parent, info);
        else if (r == base) Shell.browse(info.forThisPlatform());
        else if (r == base + 1) Shell.browse(info.releaseUrl);
    }

    /** 运行时 jar 的路径；不是从可写文件启动的（比如 jshell/IDE）返回 null。 */
    static java.io.File jarFile() {
        try {
            java.security.CodeSource cs = Updater.class.getProtectionDomain().getCodeSource();
            if (cs == null || cs.getLocation() == null) return null;
            java.io.File f = new java.io.File(cs.getLocation().toURI());
            return f.isFile() && f.getName().endsWith(".jar") ? f : null;
        } catch (Throwable t) {
            return null;
        }
    }

    static boolean canSelfUpdate() {
        java.io.File f = jarFile();
        return f != null && f.canWrite();
    }

    /** 下载新版 jar，校验后原地替换并重启。失败只提示，不影响继续用旧版。 */
    static void selfUpdate(java.awt.Component parent, Info info) {
        final java.io.File jar = jarFile();
        if (jar == null) {
            javax.swing.JOptionPane.showMessageDialog(parent, "当前不是从 jar 启动的，请手动下载安装包。",
                    "更新", javax.swing.JOptionPane.WARNING_MESSAGE);
            return;
        }
        javax.swing.JDialog dlg = new javax.swing.JDialog();
        dlg.setTitle("正在更新到 " + info.version);
        dlg.setModal(false);
        javax.swing.JPanel box = U.col();
        box.add(U.bold("正在下载 " + info.version + " …", 14, U.TEXT));
        box.add(javax.swing.Box.createVerticalStrut(6));
        box.add(U.label("完成后会自动重启，旧版保留为 .bak", 11, U.SUB));
        dlg.setContentPane(box);
        dlg.pack();
        dlg.setLocationRelativeTo(parent);
        dlg.setVisible(true);
        new Thread(() -> {
            String err = null;
            try {
                java.io.File tmp = new java.io.File(jar.getParentFile(), "BiliWatch-" + info.version + ".jar.tmp");
                download(info.jarUrl, tmp);
                if (!info.jarSha256.isEmpty()) {
                    String got = sha256(tmp);
                    if (!got.equalsIgnoreCase(info.jarSha256)) throw new Exception("sha256 不匹配（" + got + "）");
                }
                java.io.File bak = new java.io.File(jar.getPath() + ".bak");
                if (bak.exists()) bak.delete();
                if (!jar.renameTo(bak)) {
                    java.nio.file.Files.copy(jar.toPath(), bak.toPath(),
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
                java.nio.file.Files.copy(tmp.toPath(), jar.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                tmp.delete();
            } catch (Throwable t) {
                err = t.getMessage() == null ? t.toString() : t.getMessage();
            }
            final String fail = err;
            javax.swing.SwingUtilities.invokeLater(() -> {
                dlg.dispose();
                if (fail != null) {
                    javax.swing.JOptionPane.showMessageDialog(parent,
                            "自动更新失败：" + fail + "\n可以从发布页手动下载安装包。",
                            "更新", javax.swing.JOptionPane.WARNING_MESSAGE);
                    Shell.browse(info.forThisPlatform());
                    return;
                }
                int r = javax.swing.JOptionPane.showConfirmDialog(parent,
                        "已更新到 " + info.version + "，现在重启？", "更新完成",
                        javax.swing.JOptionPane.YES_NO_OPTION);
                if (r == javax.swing.JOptionPane.YES_OPTION) relaunch(jar);
            });
        }, "bw-update").start();
    }

    private static void relaunch(java.io.File jar) {
        try {
            String os = System.getProperty("os.name", "").toLowerCase();
            java.util.List<String> cmd = new java.util.ArrayList<>();
            if (os.contains("mac")) {
                // .app 包里：Contents/Java/BiliWatch.jar -> 往上找到 .app
                java.io.File p = jar.getParentFile();
                while (p != null && !p.getName().endsWith(".app")) p = p.getParentFile();
                if (p != null) {
                    cmd.add("open");
                    cmd.add("-n");
                    cmd.add(p.getAbsolutePath());
                }
            }
            if (cmd.isEmpty()) {
                cmd.add(new java.io.File(System.getProperty("java.home"), "bin/java").getAbsolutePath());
                cmd.add("-Dbw.home=" + System.getProperty("bw.home", System.getProperty("user.home") + "/.biliwatch"));
                cmd.add("-jar");
                cmd.add(jar.getAbsolutePath());
            }
            new ProcessBuilder(cmd).start();
            System.exit(0);
        } catch (Throwable t) {
            javax.swing.JOptionPane.showMessageDialog(null,
                    "请手动重新打开 BiliWatch。", "更新完成", javax.swing.JOptionPane.INFORMATION_MESSAGE);
            System.exit(0);
        }
    }

    private static void download(String url, java.io.File out) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", "BiliWatch-Desktop/" + VERSION);
        try (java.io.InputStream in = c.getInputStream();
             java.io.FileOutputStream fo = new java.io.FileOutputStream(out)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) fo.write(buf, 0, n);
        } finally {
            c.disconnect();
        }
    }

    private static String sha256(java.io.File f) throws Exception {
        java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
        try (java.io.InputStream in = new java.io.FileInputStream(f)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format("%02x", b));
        return sb.toString();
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
