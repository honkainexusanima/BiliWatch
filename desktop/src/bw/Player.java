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

/** 播放入口：统一交给内置播放器窗口（mpv 内核），找不到内核时才退回外部程序。 */
final class Player {
    private Player() {
    }

    /** B 站视频：取流后进播放器窗口。 */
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
                if (shell != null) {
                    shell.setStatus("已取到 " + pi.qualityName()
                            + (pi.size > 0 ? " · " + pi.size / 1048576 + " MB" : "") + "，正在播放");
                }
                MediaTrack t = MediaTrack.bili(pi.url, title, "", "", aid, cid);
                t.durationMs = pi.size;
                if (Mpv.findExe() == null) {
                    fallback(shell, t);
                    return;
                }
                PlayerWindow.open(shell, t);
            });
        });
    }

    /** 本地文件：命令行参数、拖拽、双击关联都走这里。 */
    static void playFile(Shell shell, File f) {
        if (f == null || !f.isFile()) {
            if (shell != null) shell.setStatus("文件不存在：" + f);
            return;
        }
        String n = f.getName().toLowerCase();
        if (n.endsWith(".srt") || n.endsWith(".ass") || n.endsWith(".vtt") || n.endsWith(".lrc")) {
            PlayerWindow w = PlayerWindow.instance();
            if (w != null) w.loadSubtitle(f, false);
            return;
        }
        if (Mpv.findExe() == null) {
            fallback(shell, MediaTrack.local(f));
            return;
        }
        PlayerWindow.open(shell, MediaTrack.local(f));
    }

    static void playUrl(Shell shell, String url) {
        if (Mpv.findExe() == null) {
            fallback(shell, MediaTrack.stream(url, url));
            return;
        }
        PlayerWindow.open(shell, MediaTrack.stream(url, url));
    }

    /** 没有 mpv：按老办法交给外部播放器 / 浏览器，并把地址复制好。 */
    private static void fallback(Shell shell, MediaTrack t) {
        String exe = pickPlayer();
        if (exe != null) {
            List<String> cmd = new ArrayList<>();
            cmd.add(exe);
            if (exe.toLowerCase().contains("mpv")) {
                cmd.add("--force-window=yes");
                cmd.add("--title=" + t.title);
                cmd.add("--referrer=" + t.referer);
                cmd.add("--user-agent=" + com.bili.watch.Net.ua());
                cmd.add("--ytdl=no");
            } else if (exe.toLowerCase().contains("vlc")) {
                cmd.add("--meta-title=" + t.title);
            } else if (exe.toLowerCase().contains("ffplay")) {
                cmd.add("-window_title");
                cmd.add(t.title);
                cmd.add("-headers");
                cmd.add("Referer: " + t.referer + "\r\nUser-Agent: " + com.bili.watch.Net.ua() + "\r\n");
            }
            cmd.add(t.url);
            try {
                new ProcessBuilder(cmd).redirectErrorStream(true)
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
                if (shell != null) shell.setStatus("没有内置内核，已用 " + new File(exe).getName() + " 播放");
                return;
            } catch (Throwable ignored) {
            }
        }
        SysMedia.copy(t.url);
        boolean opened = false;
        try {
            if (Desktop.isDesktopSupported() && t.isStream()) {
                Desktop.getDesktop().browse(URI.create(t.url));
                opened = true;
            } else if (Desktop.isDesktopSupported() && t.isLocal()) {
                Desktop.getDesktop().open(new File(t.localPath));
                opened = true;
            }
        } catch (Throwable ignored) {
        }
        if (shell != null) {
            shell.setStatus(opened ? "没有 mpv 内核，已交给系统程序打开，地址也复制好了" : "播放地址已复制");
        }
        notice(shell);
    }

    /** 设置里的自定义路径优先，其次按平台常见位置找。 */
    static String pickPlayer() {
        String mpv = Mpv.findExe();
        if (mpv != null) return mpv;
        String custom = Prefs.get("player_path", "");
        if (!custom.isEmpty() && new File(custom).canExecute()) return custom;
        String os = System.getProperty("os.name", "").toLowerCase();
        List<String> names = new ArrayList<>();
        if (os.contains("win")) {
            names.add("C:\\Program Files\\VideoLAN\\VLC\\vlc.exe");
            names.add("C:\\Program Files (x86)\\VideoLAN\\VLC\\vlc.exe");
            names.add("ffplay.exe");
        } else if (os.contains("mac")) {
            names.add("/Applications/VLC.app/Contents/MacOS/VLC");
            names.add("/opt/homebrew/bin/ffplay");
        } else {
            names.add("/usr/bin/ffplay");
            names.add("/usr/bin/vlc");
            names.add("/usr/local/bin/ffplay");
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

    static void notice(java.awt.Component parent) {
        String os = System.getProperty("os.name", "").toLowerCase();
        String how = os.contains("win")
                ? "Windows：winget install mpv  或把 mpv.exe 放到程序目录（与 BiliWatch.jar 同级），也可以在设置里填路径"
                : os.contains("mac")
                ? "macOS：brew install mpv"
                : "Debian / Ubuntu：sudo apt install mpv";
        JOptionPane.showMessageDialog(parent,
                "内置播放器需要 mpv 作为播放内核（开源、约 30MB，不塞进安装包以保持体积）。\n\n"
                        + how + "\n\n装好后本窗口自动启用：本地音视频、网络串流、B 站视频、字幕歌词、系统媒体键全部可用。\n"
                        + "没有 mpv 时仍可把地址交给系统播放器或浏览器播放。",
                "播放内核", JOptionPane.INFORMATION_MESSAGE);
    }
}
