package bw;

import com.bili.watch.BiliApi;
import com.bili.watch.Models;
import com.bili.watch.Prefs;

import javax.swing.JOptionPane;
import java.awt.Desktop;
import java.io.File;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/** 播放：优先抖音…不，优先本机已有的播放器（mpv / ffplay / VLC），否则交给系统默认程序。 */
final class Player {
    private Player() {
    }

    static void play(Shell shell, long aid, long cid, String title) {
        if (cid <= 0) {
            U.toast(shell, "这个视频还没拿到 cid，先刷新详情再播");
            return;
        }
        int qn = Prefs.getInt("desktop_qn", 80);
        U.bg(() -> {
            Models.PlayInfo info = null;
            String err = null;
            try {
                info = BiliApi.play(aid, cid, qn);
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final Models.PlayInfo pi = info;
            final String e = err;
            U.now(() -> {
                if (pi == null || pi.url == null || pi.url.isEmpty()) {
                    U.toast(shell, "取流失败：" + (e == null ? "没有地址" : e));
                    return;
                }
                shell.setStatus("已取到 " + pi.qualityName() + " · " + (pi.size > 0 ? pi.size / 1048576 + " MB" : "在线"));
                launch(shell, pi, title);
            });
        });
    }

    private static void launch(Shell shell, Models.PlayInfo info, String title) {
        List<String> cmd = new ArrayList<>();
        String exe = pickPlayer();
        if (exe != null) {
            cmd.add(exe);
            if (exe.toLowerCase().contains("mpv")) {
                cmd.add("--force-window=yes");
                cmd.add("--title=" + title);
                cmd.add("--referrer=https://www.bilibili.com/");
                cmd.add("--user-agent=" + com.bili.watch.Net.ua());
                cmd.add("--ytdl=no");
            } else if (exe.toLowerCase().contains("vlc")) {
                cmd.add("--meta-title=" + title);
            } else if (exe.toLowerCase().contains("ffplay")) {
                cmd.add("-window_title");
                cmd.add(title);
                cmd.add("-headers");
                cmd.add("Referer: https://www.bilibili.com/\r\nUser-Agent: " + com.bili.watch.Net.ua() + "\r\n");
            }
            cmd.add(info.url);
            try {
                new ProcessBuilder(cmd).redirectErrorStream(true)
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
                shell.setStatus("已用 " + new File(exe).getName() + " 播放：" + title);
                return;
            } catch (Throwable ignored) {
            }
        }
        // 没有本机播放器：把地址交给系统默认处理，同时把地址放进剪贴板。
        try {
            java.awt.Toolkit.getDefaultToolkit().getSystemClipboard()
                    .setContents(new java.awt.datatransfer.StringSelection(info.url), null);
        } catch (Throwable ignored) {
        }
        boolean opened = false;
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(URI.create(info.url));
                opened = true;
            }
        } catch (Throwable ignored) {
        }
        shell.setStatus(opened ? "没有本机播放器，已在浏览器打开，地址也复制好了"
                : "没有本机播放器，播放地址已复制到剪贴板");
        if (!opened) U.toast(shell, "没找到 mpv / ffplay / VLC。\n安装其中一个，或在设置里指定播放器路径。\n地址已复制。");
    }

    /** 设置里的自定义路径优先，其次按平台常见位置找。 */
    static String pickPlayer() {
        String custom = Prefs.get("player_path", "");
        if (!custom.isEmpty() && new File(custom).canExecute()) return custom;
        String os = System.getProperty("os.name", "").toLowerCase();
        List<String> names = new ArrayList<>();
        if (os.contains("win")) {
            names.add("mpv.exe");
            names.add("C:\\Program Files\\mpv\\mpv.exe");
            names.add("C:\\Program Files\\VideoLAN\\VLC\\vlc.exe");
            names.add("C:\\Program Files (x86)\\VideoLAN\\VLC\\vlc.exe");
        } else if (os.contains("mac")) {
            names.add("/opt/homebrew/bin/mpv");
            names.add("/usr/local/bin/mpv");
            names.add("/Applications/VLC.app/Contents/MacOS/VLC");
        } else {
            names.add("/usr/bin/mpv");
            names.add("/usr/local/bin/mpv");
            names.add("/usr/bin/ffplay");
            names.add("/usr/bin/vlc");
        }
        for (String n : names) {
            if (n.contains("/") || n.contains("\\")) {
                if (new File(n).canExecute()) return n;
            } else {
                String path = which(n);
                if (path != null) return path;
            }
        }
        return null;
    }

    private static String which(String name) {
        String p = System.getenv("PATH");
        if (p == null) return null;
        String os = System.getProperty("os.name", "").toLowerCase();
        for (String dir : p.split(File.pathSeparator)) {
            File f = new File(dir, name);
            if (f.canExecute()) return f.getAbsolutePath();
            if (os.contains("win")) {
                File exe = new File(dir, name + ".exe");
                if (exe.canExecute()) return exe.getAbsolutePath();
            }
        }
        return null;
    }

    static void notice(Shell shell) {
        JOptionPane.showMessageDialog(shell,
                "播放依赖本机的 mpv / ffplay / VLC 之一。\nDebian: sudo apt install mpv\nWindows: 把 mpv.exe 放到程序目录或在设置里填路径",
                "播放器", JOptionPane.INFORMATION_MESSAGE);
    }
}
