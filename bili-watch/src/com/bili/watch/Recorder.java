package com.bili.watch;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 电台 / 电视直播 / B 站直播的录音录像。
 *
 * 做法是直接对着播放用的流地址抓字节写文件，不依赖系统录屏，也不额外要权限：
 * 普通音频流（mp3/aac/ogg）→ 原样存成音频文件；HLS（m3u8）→ 按播放列表把 ts 分片依次追加；
 * FLV → 存 flv。这样录下来的东西本身就能播，还能丢给本地文件页管理。
 */
public final class Recorder {

    public interface Cb {
        void tick(long bytes, int sec);

        void done(File f, long bytes);

        void fail(String msg);
    }

    /** 单次最长 6 小时，防呆。 */
    private static final long MAX_MS = 6L * 3600 * 1000;
    private static final long MAX_BYTES = 3L * 1024 * 1024 * 1024;

    private static volatile boolean running;
    private static volatile boolean stopFlag;
    private static volatile long startedAt;
    private static volatile long written;
    private static volatile File out;
    private static volatile String title = "";
    private static volatile String phase = "";
    private static volatile Cb cb;

    private Recorder() {
    }

    public static boolean running() {
        return running;
    }

    public static String phase() {
        return phase;
    }

    public static long bytes() {
        return written;
    }

    public static int secs() {
        return startedAt <= 0 ? 0 : (int) ((System.currentTimeMillis() - startedAt) / 1000);
    }

    public static File current() {
        return out;
    }

    public static String title() {
        return title;
    }

    /** 录制目录：Android/data/com.bili.watch/files/recordings。 */
    public static File dir(Context c) {
        File base = c.getExternalFilesDir(null);
        if (base == null) base = c.getFilesDir();
        File d = new File(base, "recordings");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static void stop() {
        if (!running) return;
        stopFlag = true;
        phase = "收尾中";
    }

    /** 开始录一路流；已经在录的先停掉再开新的。 */
    public static void start(final Context ctx, final String url, final String referer,
                             final String name, final Cb back) {
        if (url == null || url.isEmpty()) {
            if (back != null) back.fail("没有可录的地址");
            return;
        }
        stop();
        waitIdle(1500);
        final Context c = ctx.getApplicationContext();
        stopFlag = false;
        running = true;
        startedAt = System.currentTimeMillis();
        written = 0;
        out = null;
        cb = back;
        title = name == null || name.isEmpty() ? "录制" : name;
        phase = "连接中";
        RecService.start(c, title);
        Thread t = new Thread(() -> {
            FileOutputStream fos = null;
            File f = null;
            String err = null;
            try {
                Conn probe = open(url, referer);
                String ct = probe.type == null ? "" : probe.type;
                boolean hls = isHls(ct, url) || isHls(ct, probe.finalUrl);
                String ext = hls ? ".ts" : extOf(ct, url);
                String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
                f = new File(dir(c), safeName(title) + "_" + stamp + ext);
                out = f;
                fos = new FileOutputStream(f, true);
                if (hls) {
                    // 探测用的连接没用了，hls 走播放列表
                    close(probe.in);
                    close(probe.conn);
                    recordHls(fos, url, referer, c);
                } else {
                    phase = "录制中";
                    copy(probe.in, fos, c);
                    close(probe.in);
                    close(probe.conn);
                }
            } catch (Throwable ex) {
                err = ex.getMessage() == null ? ex.toString() : ex.getMessage();
            } finally {
                close(fos);
                running = false;
                stopFlag = false;
                long n = written;
                File done = out;
                phase = "";
                RecService.stop(c);
                if (err != null) {
                    // 已经有内容就当成功，报错只在一点没录到时说
                    if (n > 2048 && done != null && done.isFile()) {
                        final Cb b2 = cb;
                        if (b2 != null) Ui.ui(() -> b2.done(done, n));
                    } else {
                        if (done != null && done.isFile() && done.length() < 2048) done.delete();
                        final String m = err;
                        final Cb b2 = cb;
                        if (b2 != null) Ui.ui(() -> b2.fail(m));
                    }
                } else if (done != null) {
                    final Cb b2 = cb;
                    if (b2 != null) Ui.ui(() -> b2.done(done, n));
                }
                startedAt = 0;
                cb = null;
            }
        }, "bw-rec");
        t.setDaemon(true);
        t.start();
    }

    private static void waitIdle(int ms) {
        long end = System.currentTimeMillis() + ms;
        while (running && System.currentTimeMillis() < end) {
            try {
                Thread.sleep(80L);
            } catch (InterruptedException ignored) {
                return;
            }
        }
    }

    /* ---------------- 抓流 ---------------- */

    private static final class Conn {
        HttpURLConnection conn;
        InputStream in;
        String type;
        String finalUrl;
    }

    private static Conn open(String url, String referer) throws IOException {
        HttpURLConnection conn = null;
        for (int hop = 0; hop < 5; hop++) {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(25000);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("User-Agent", ua());
            conn.setRequestProperty("Accept", "*/*");
            conn.setRequestProperty("Icy-MetaData", "0");
            if (referer != null && !referer.isEmpty()) conn.setRequestProperty("Referer", referer);
            int code = conn.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null) throw new IOException("跳转没有目标");
                url = resolve(url, loc);
                continue;
            }
            if (code >= 400) {
                String m = "服务器回了 " + code;
                conn.disconnect();
                throw new IOException(m);
            }
            Conn c = new Conn();
            c.conn = conn;
            c.type = conn.getContentType();
            c.finalUrl = url;
            c.in = conn.getInputStream();
            return c;
        }
        throw new IOException("跳转次数太多");
    }

    private static String ua() {
        try {
            String u = Net.ua();
            if (u != null && !u.isEmpty()) return u;
        } catch (Throwable ignored) {
        }
        return "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/131 Mobile Safari/537.36";
    }

    private static void copy(InputStream in, OutputStream out, Context c) throws IOException {
        byte[] buf = new byte[16384];
        long last = 0;
        int n;
        while (!stopFlag && in != null && (n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            written += n;
            long now = System.currentTimeMillis();
            if (now - last > 900) {
                last = now;
                tick();
            }
            if (written > MAX_BYTES || now - startedAt > MAX_MS) break;
        }
        out.flush();
    }

    private static void recordHls(FileOutputStream fos, String url, String referer, Context c)
            throws IOException {
        String pl = url;
        // 主播放列表 → 挑一条子清单（一般第一条就是最高码率的 H.264）
        for (int i = 0; i < 3; i++) {
            String text = text(pl, referer);
            String next = null;
            String[] lines = text.split("\\r?\\n");
            for (int k = 0; k < lines.length; k++) {
                if (!lines[k].trim().startsWith("#EXT-X-STREAM-INF")) continue;
                for (int m = k + 1; m < lines.length; m++) {
                    String s = lines[m].trim();
                    if (s.isEmpty() || s.startsWith("#")) continue;
                    next = resolve(pl, s);
                    break;
                }
                if (next != null) break;
            }
            if (next == null) break;
            pl = next;
        }
        Set<String> seen = new HashSet<>();
        phase = "录制中";
        int rounds = 0;
        while (!stopFlag) {
            String text;
            try {
                text = text(pl, referer);
            } catch (IOException e) {
                if (rounds > 2) throw e;
                sleep(1200);
                rounds++;
                continue;
            }
            rounds = 0;
            boolean end = text.contains("#EXT-X-ENDLIST");
            int dur = 4;
            for (String raw : text.split("\\r?\\n")) {
                String L = raw.trim();
                if (L.isEmpty()) continue;
                if (L.startsWith("#EXT-X-TARGETDURATION")) {
                    int p = L.indexOf(':');
                    if (p > 0) {
                        try {
                            dur = Integer.parseInt(L.substring(p + 1).trim());
                        } catch (Throwable ignored) {
                        }
                    }
                    continue;
                }
                if (L.startsWith("#")) continue;
                String seg = resolve(pl, L);
                if (seen.contains(seg)) continue;
                seen.add(seg);
                if (seen.size() > 600) seen.clear();
                try {
                    byte[] b = bytes(seg, referer);
                    fos.write(b);
                    written += b.length;
                    tick();
                } catch (IOException ignored) {
                    // 单个分片失败不影响整段录制
                }
                if (stopFlag || written > MAX_BYTES
                        || System.currentTimeMillis() - startedAt > MAX_MS) break;
            }
            fos.flush();
            if (end) break;
            sleep(Math.max(800L, dur * 350L));
        }
    }

    private static void tick() {
        final Cb b = cb;
        if (b == null) return;
        final long n = written;
        final int s = secs();
        Ui.ui(() -> b.tick(n, s));
    }

    private static String text(String url, String referer) throws IOException {
        Conn c = open(url, referer);
        try {
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n, total = 0;
            while ((n = c.in.read(buf)) > 0) {
                bo.write(buf, 0, n);
                total += n;
                if (total > 512 * 1024) break;
            }
            return new String(bo.toByteArray(), "UTF-8");
        } finally {
            close(c.in);
            close(c.conn);
        }
    }

    private static byte[] bytes(String url, String referer) throws IOException {
        Conn c = open(url, referer);
        try {
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = c.in.read(buf)) > 0) {
                bo.write(buf, 0, n);
                if (bo.size() > 32 * 1024 * 1024) break;
            }
            return bo.toByteArray();
        } finally {
            close(c.in);
            close(c.conn);
        }
    }

    /* ---------------- 小工具 ---------------- */

    private static boolean isHls(String type, String url) {
        String t = type == null ? "" : type.toLowerCase(Locale.ROOT);
        String u = url == null ? "" : url.toLowerCase(Locale.ROOT);
        return t.contains("mpegurl") || u.contains(".m3u8");
    }

    private static String extOf(String type, String url) {
        String t = type == null ? "" : type.toLowerCase(Locale.ROOT);
        String u = url == null ? "" : url.toLowerCase(Locale.ROOT);
        if (t.contains("mpegurl") || u.contains(".m3u8")) return ".ts";
        if (t.contains("flv") || u.contains(".flv")) return ".flv";
        if (t.contains("mp4") || t.contains("m4a") || u.contains(".m4a")) return ".m4a";
        if (t.contains("aac") || u.contains(".aac")) return ".aac";
        if (t.contains("ogg") || t.contains("opus") || u.contains(".ogg")) return ".ogg";
        if (t.contains("mpeg") || u.contains(".mp3")) return ".mp3";
        if (t.contains("webm")) return ".webm";
        return ".ts";
    }

    static String resolve(String base, String rel) {
        if (rel == null) return base;
        if (rel.startsWith("http://") || rel.startsWith("https://")) return rel;
        try {
            return new URL(new URL(base), rel).toString();
        } catch (Throwable t) {
            return rel;
        }
    }

    static String safeName(String s) {
        String n = s == null ? "" : s.replaceAll("[\\\\/:*?\"<>|\\r\\n]", "_").trim();
        if (n.isEmpty()) n = "录制";
        if (n.length() > 40) n = n.substring(0, 40);
        return n;
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
        }
    }

    private static void close(Object o) {
        try {
            if (o instanceof InputStream) ((InputStream) o).close();
            else if (o instanceof OutputStream) ((OutputStream) o).close();
            else if (o instanceof HttpURLConnection) ((HttpURLConnection) o).disconnect();
        } catch (Throwable ignored) {
        }
    }
}
