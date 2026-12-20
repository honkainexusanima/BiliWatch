package bw;

import com.bili.watch.Prefs;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 系统集成：
 * 1) Linux 用随包带的 bwmpris 注册 MPRIS2，桌面媒体小组件 / 键盘媒体键 / 蓝牙耳机按键都能控制；
 * 2) Windows / macOS 走 mpv 自带的系统媒体键支持（--input-media-keys）；
 * 3) 注册/取消“作为系统音乐、视频播放器打开”（Linux 写 .desktop + xdg-mime，Windows 写 HKCU 文件关联，macOS 给 duti 或 Finder 指引）。
 */
final class SysMedia {
    interface Hooks {
        void onPlay();

        void onPause();

        void onPlayPause();

        void onStop();

        void onNext();

        void onPrev();

        void onSeek(long relMicros);

        void onSetPos(long absMicros);

        void onRaise();

        void onOpen(String uri);
    }

    private static Process bridge;
    private static BufferedWriter toBridge;
    private static Thread reader;
    private static volatile boolean attached;
    private static String lastError = "";

    private SysMedia() {
    }

    // ------------------------------------------------------------ MPRIS（Linux）

    static boolean mprisSupported() {
        return System.getProperty("os.name", "").toLowerCase().contains("linux")
                && helper() != null
                && (System.getenv("DBUS_SESSION_BUS_ADDRESS") != null || System.getenv("DISPLAY") != null);
    }

    static File helper() {
        java.util.ArrayList<String> dirs = new java.util.ArrayList<>();
        try {
            java.io.File jar = new java.io.File(SysMedia.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            java.io.File dir = jar.isDirectory() ? jar : jar.getParentFile();
            if (dir != null) {
                dirs.add(dir.getAbsolutePath());
                if (dir.getParentFile() != null) dirs.add(dir.getParentFile().getAbsolutePath());
            }
        } catch (Throwable ignored) {
        }
        dirs.add(System.getProperty("bw.home", "."));
        dirs.add("/opt/biliwatch");
        dirs.add("/usr/lib/biliwatch");
        for (String d : dirs) {
            for (String c : new String[]{d + "/bwmpris", d + "/bin/bwmpris"}) {
                File f = new File(c);
                if (f.isFile() && f.canExecute()) return f;
            }
        }
        return null;
    }

    /** 起 MPRIS 桥；重复调用无副作用（并发安全，只允许一个实例）。 */
    static synchronized boolean attach(Hooks hooks) {
        if (attached) return true;
        File h = helper();
        if (h == null) {
            lastError = "缺少 bwmpris 组件（仅 Linux 包内提供）";
            return false;
        }
        try {
            bridge = new ProcessBuilder(h.getAbsolutePath())
                    .redirectErrorStream(false)
                    .redirectError(ProcessBuilder.Redirect.INHERIT).start();
            toBridge = new BufferedWriter(new OutputStreamWriter(bridge.getOutputStream(), StandardCharsets.UTF_8));
            reader = new Thread(() -> {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(bridge.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        String cmd = line;
                        U.now(() -> dispatch(hooks, cmd));
                    }
                } catch (Throwable ignored) {
                }
            }, "mpris-reader");
            reader.setDaemon(true);
            reader.start();
            try {
                Thread.sleep(180);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
            }
            if (!bridge.isAlive()) {
                lastError = "系统控件已被另一个 BiliWatch 实例占用";
                attached = false;
                return false;
            }
            attached = true;
            lastError = "";
            if (DEBUG) System.out.println("[mpris] attached " + h + " pid=" + bridge.pid() + " alive=" + bridge.isAlive());
            return true;
        } catch (Throwable t) {
            lastError = String.valueOf(t.getMessage());
            attached = false;
            return false;
        }
    }

    private static void dispatch(Hooks h, String line) {
        if (DEBUG) System.out.println("[mpris] recv " + line);
        try {
            if (line.startsWith("PLAYPAUSE")) h.onPlayPause();
            else if (line.startsWith("PLAY")) h.onPlay();
            else if (line.startsWith("PAUSE")) h.onPause();
            else if (line.startsWith("STOP")) h.onStop();
            else if (line.startsWith("NEXT")) h.onNext();
            else if (line.startsWith("PREV")) h.onPrev();
            else if (line.startsWith("RAISE")) h.onRaise();
            else if (line.startsWith("SEEK\t")) h.onSeek(Long.parseLong(line.substring(5).trim()));
            else if (line.startsWith("SETPOS\t")) h.onSetPos(Long.parseLong(line.substring(7).trim()));
            else if (line.startsWith("OPEN\t")) h.onOpen(line.substring(5).trim());
        } catch (Throwable ignored) {
        }
    }

    static void push(String title, String artist, String status, long posMs, long durMs,
                     double volume01, boolean canNext, boolean canPrev) {
        if (DEBUG) System.out.println("[mpris] push " + status + " " + title + " " + posMs + " attached=" + attached);
        if (!attached || toBridge == null) return;
        try {
            toBridge.write("M\t" + clean(title) + "\t" + clean(artist) + "\t\t\t" + "\n");
            toBridge.write("S\t" + status + "\n");
            toBridge.write("P\t" + (posMs * 1000) + "\n");
            toBridge.write("D\t" + (durMs * 1000) + "\n");
            toBridge.write("V\t" + volume01 + "\n");
            toBridge.write(("C\t" + (canNext ? "1" : "0") + (canPrev ? "1" : "0")) + "\n");
            toBridge.flush();
        } catch (Throwable t) {
            if (DEBUG) t.printStackTrace();
            attached = false;
        }
    }

    private static final boolean DEBUG = System.getenv("BW_DEBUG") != null;

    private static String clean(String s) {
        if (s == null) return "";
        return s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
    }

    static void detach() {
        attached = false;
        try {
            if (toBridge != null) {
                toBridge.write("Q\n");
                toBridge.flush();
            }
        } catch (Throwable ignored) {
        }
        if (bridge != null) {
            try {
                bridge.waitFor(300, java.util.concurrent.TimeUnit.MILLISECONDS);
            } catch (Throwable ignored) {
            }
            bridge.destroy();
        }
        bridge = null;
        toBridge = null;
    }

    static boolean attached() {
        return attached;
    }

    static String statusText() {
        if (attached) return "系统控件已接入（MPRIS：媒体键 / 桌面媒体面板）";
        if (!System.getProperty("os.name", "").toLowerCase().contains("linux"))
            return "系统媒体键由 mpv 处理（Windows/macOS）";
        return lastError.isEmpty() ? "系统控件未接入" : "系统控件未接入：" + lastError;
    }

    // ------------------------------------------------------------ 默认播放器注册

    static final String[] EXTENSIONS = {
            "mp4", "mkv", "webm", "avi", "mov", "flv", "ts", "m4v", "wmv", "mpg", "mpeg", "3gp",
            "mp3", "flac", "wav", "m4a", "aac", "ogg", "opus", "wma", "ape", "alac",
            "srt", "ass", "vtt", "lrc"
    };

    static final String[] MIME_TYPES = {
            "video/mp4", "video/x-matroska", "video/webm", "video/x-msvideo", "video/quicktime",
            "video/mpeg", "video/x-flv", "video/mp2t", "video/3gpp", "video/x-ms-wmv",
            "audio/mpeg", "audio/flac", "audio/x-wav", "audio/mp4", "audio/aac", "audio/ogg",
            "audio/x-ms-wma", "application/ogg"
    };

    /** 当前程序怎么被系统调用（deb 用 /usr/bin/biliwatch，压缩包用 run.sh，兜底 java -jar）。 */
    static String launcher() {
        File deb = new File("/usr/bin/biliwatch");
        if (deb.isFile()) return deb.getAbsolutePath();
        String appDir = System.getProperty("bw.home", ".");
        File sh = new File(appDir, "run.sh");
        if (sh.isFile()) return sh.getAbsolutePath();
        File bat = new File(appDir, "BiliWatch.bat");
        if (bat.isFile()) return bat.getAbsolutePath();
        String jar = new File(appDir, "BiliWatch.jar").isFile()
                ? new File(appDir, "BiliWatch.jar").getAbsolutePath()
                : new File(System.getProperty("java.class.path")).getAbsolutePath();
        return System.getProperty("java.home") + File.separator + "bin" + File.separator + "java"
                + " -jar \"" + jar + "\"";
    }

    static String registerAsPlayer() {
        String os = System.getProperty("os.name", "").toLowerCase();
        try {
            if (os.contains("linux")) return registerLinux();
            if (os.contains("win")) return registerWindows();
            if (os.contains("mac")) return registerMac();
        } catch (Throwable t) {
            return "注册失败：" + t.getMessage();
        }
        return "当前系统不支持自动注册";
    }

    static String unregisterPlayer() {
        String os = System.getProperty("os.name", "").toLowerCase();
        try {
            if (os.contains("linux")) {
                File f = new File(System.getProperty("user.home"),
                        ".local/share/applications/biliwatch-player.desktop");
                boolean ok = f.delete();
                run(Arrays.asList("update-desktop-database",
                        System.getProperty("user.home") + "/.local/share/applications"));
                return ok ? "已取消默认播放器注册" : "没有找到注册项";
            }
            if (os.contains("win")) {
                runSilent(Arrays.asList("reg", "delete", "HKCU\\Software\\Classes\\BiliWatch.Media", "/f"));
                for (String ext : EXTENSIONS) {
                    runSilent(Arrays.asList("reg", "delete",
                            "HKCU\\Software\\Classes\\." + ext + "\\OpenWithProgids", "/v", "BiliWatch.Media", "/f"));
                }
                return "已取消文件关联（打开方式里可能还留着旧记录，重启资源管理器后消失）";
            }
            return "macOS 请在 Finder 里改回默认应用";
        } catch (Throwable t) {
            return "取消失败：" + t.getMessage();
        }
    }

    static boolean isRegistered() {
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("linux")) {
            return new File(System.getProperty("user.home"),
                    ".local/share/applications/biliwatch-player.desktop").isFile();
        }
        if (os.contains("win")) {
            String out = runCapture(Arrays.asList("reg", "query", "HKCU\\Software\\Classes\\BiliWatch.Media"));
            return out != null && out.contains("BiliWatch");
        }
        return false;
    }

    private static String registerLinux() throws Exception {
        String home = System.getProperty("user.home");
        File apps = new File(home, ".local/share/applications");
        apps.mkdirs();
        File desk = new File(apps, "biliwatch-player.desktop");
        String exec = launcher();
        StringBuilder mimes = new StringBuilder();
        for (String m : MIME_TYPES) mimes.append(m).append(';');
        String content = "[Desktop Entry]\n"
                + "Type=Application\n"
                + "Version=1.0\n"
                + "Name=BiliWatch 播放器\n"
                + "Name[en]=BiliWatch Player\n"
                + "GenericName=Music & Video Player\n"
                + "Comment=播放本地音视频与网络串流（BiliWatch）\n"
                + "Exec=\"" + exec + "\" %U\n"
                + "TryExec=" + exec + "\n"
                + "Icon=biliwatch\n"
                + "Terminal=false\n"
                + "Categories=AudioVideo;Player;Video;Audio;\n"
                + "MimeType=" + mimes + "\n"
                + "StartupWMClass=bw.Shell\n"
                + "Keywords=video;audio;player;bilibili;\n";
        Files.write(desk.toPath(), content.getBytes(StandardCharsets.UTF_8));
        runSilent(Arrays.asList("chmod", "755", desk.getAbsolutePath()));
        runSilent(Arrays.asList("update-desktop-database", apps.getAbsolutePath()));
        int ok = 0;
        for (String m : MIME_TYPES) {
            if (runSilent(Arrays.asList("xdg-mime", "default", "biliwatch-player.desktop", m)) == 0) ok++;
        }
        return ok > 0
                ? "已注册为系统播放器：双击 " + ok + " 类音视频文件会进 BiliWatch 播放器（" + exec + "）"
                : "已写入 .desktop，但没有 xdg-mime，需在文件管理器里手动选择“BiliWatch 播放器”";
    }

    private static String registerWindows() {
        String exec = launcher();
        String exe = exec.contains("BiliWatch.bat") ? exec : exec;
        runSilent(Arrays.asList("reg", "add", "HKCU\\Software\\Classes\\BiliWatch.Media", "/ve", "/d",
                "BiliWatch 媒体文件", "/f"));
        runSilent(Arrays.asList("reg", "add", "HKCU\\Software\\Classes\\BiliWatch.Media",
                "/v", "FriendlyTypeName", "/d", "BiliWatch 媒体文件", "/f"));
        runSilent(Arrays.asList("reg", "add", "HKCU\\Software\\Classes\\BiliWatch.Media\\DefaultIcon",
                "/ve", "/d", "\"" + exe + "\",0", "/f"));
        runSilent(Arrays.asList("reg", "add", "HKCU\\Software\\Classes\\BiliWatch.Media\\shell\\open\\command",
                "/ve", "/d", "\"" + exe + "\" \"%1\"", "/f"));
        runSilent(Arrays.asList("reg", "add",
                "HKCU\\Software\\Classes\\Applications\\BiliWatch.exe\\shell\\open\\command",
                "/ve", "/d", "\"" + exe + "\" \"%1\"", "/f"));
        for (String ext : EXTENSIONS) {
            runSilent(Arrays.asList("reg", "add", "HKCU\\Software\\Classes\\." + ext + "\\OpenWithProgids",
                    "/v", "BiliWatch.Media", "/t", "REG_NONE", "/d", "", "/f"));
        }
        runSilent(Arrays.asList("reg", "add",
                "HKCU\\Software\\BiliWatch\\Capabilities",
                "/v", "ApplicationName", "/d", "BiliWatch", "/f"));
        runSilent(Arrays.asList("reg", "add",
                "HKCU\\Software\\BiliWatch\\Capabilities",
                "/v", "ApplicationDescription", "/d", "BiliWatch 音乐 / 视频播放器", "/f"));
        runSilent(Arrays.asList("reg", "add",
                "HKCU\\Software\\BiliWatch\\Capabilities\\FileAssociations",
                "/v", ".mp4", "/d", "BiliWatch.Media", "/f"));
        runSilent(Arrays.asList("reg", "add",
                "HKCU\\Software\\RegisteredApplications",
                "/v", "BiliWatch", "/d", "Software\\BiliWatch\\Capabilities", "/f"));
        return "已登记到“打开方式”与默认应用候选（" + exe + "）；Win10/11 需在 设置 → 默认应用 里把 BiliWatch 选为播放器";
    }

    private static String registerMac() {
        if (whichExists("duti")) {
            runSilent(Arrays.asList("duti", "-s", "com.biliwatch.desktop", "public.movie", "all"));
            runSilent(Arrays.asList("duti", "-s", "com.biliwatch.desktop", "public.audio", "all"));
            return "已通过 duti 设为默认播放器";
        }
        return "macOS 需在 Finder 里：右键任一视频 → 显示简介 → 打开方式 → 选 BiliWatch → 全部更改";
    }

    private static boolean whichExists(String n) {
        String p = System.getenv("PATH");
        if (p == null) return false;
        for (String d : p.split(File.pathSeparator)) {
            if (new File(d, n).canExecute()) return true;
        }
        return false;
    }

    private static int runSilent(List<String> cmd) {
        try {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            return p.waitFor();
        } catch (Throwable t) {
            return -1;
        }
    }

    private static String runCapture(List<String> cmd) {
        try {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            p.waitFor();
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    private static void run(List<String> cmd) {
        runSilent(cmd);
    }

    /** 把媒体文件 / 链接交给系统默认程序（浏览器、其他播放器）。 */
    static void openExternal(String url) {
        try {
            if (java.awt.Desktop.isDesktopSupported()) {
                java.awt.Desktop.getDesktop().browse(java.net.URI.create(url));
                return;
            }
        } catch (Throwable ignored) {
        }
        copy(url);
    }

    static void copy(String text) {
        try {
            java.awt.Toolkit.getDefaultToolkit().getSystemClipboard()
                    .setContents(new java.awt.datatransfer.StringSelection(text), null);
        } catch (Throwable ignored) {
        }
    }

    static List<String> playingArgs() {
        return new ArrayList<>();
    }
}
