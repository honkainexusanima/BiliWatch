package com.bili.watch;

import java.io.BufferedInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 本机 HTTP 中转：MediaPlayer 不会带 Referer/UA，直接吃 CDN 链接会被 403。
 * 这里在 127.0.0.1 起一个小服务，把请求补上头再边收边吐给播放器，
 * 顺带支持 Range（拖动进度条时按需取一段，不用整段下载）。
 * 同时把整段视频后台缓存到本地，下次播放同一视频直接读磁盘。
 */
public final class StreamServer {

    private static final Map<String, String> URLS = new ConcurrentHashMap<>();
    /** 每个 token 最后一次请求的起始字节，用来判定"大跨度 seek"。 */
    private static final Map<String, Long> LAST_POS = new ConcurrentHashMap<>();
    private static final Map<String, Socket> LIVE = new ConcurrentHashMap<>();
    /** 被大跳取消的整段缓存，别再重下（否则会一直跟播放抢带宽）。 */
    private static final java.util.Set<String> CANCEL_CACHE =
            java.util.Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static final Map<String, java.io.File> CACHE_DEST = new ConcurrentHashMap<>();
    private static final long SEEK_JUMP = 4L * 1024L * 1024L;
    private static final java.util.Set<String> RUNNING =
            java.util.Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static ServerSocket server;
    private static int port;

    public static synchronized String publish(String url) {
        ensure();
        if (port <= 0) return null;
        String token = UUID.randomUUID().toString().replace("-", "");
        java.io.File hit = CacheClean.playCacheOn()
                ? CacheClean.playCacheFile(App.get(), url) : null;
        if (hit != null && hit.exists() && hit.length() > 1024) {
            // 本地已有整段缓存，直接从磁盘按 Range 喂给播放器
            URLS.put(token, "file:" + hit.getAbsolutePath());
        } else {
            URLS.put(token, url);
            if (hit != null) cache(url, hit);
        }
        return "http://127.0.0.1:" + port + "/s/" + token;
    }

    private static void ensure() {
        if (server != null && !server.isClosed()) return;
        try {
            server = new ServerSocket(0, 16, InetAddress.getByName("0.0.0.0"));
            port = server.getLocalPort();
            Thread t = new Thread(() -> {
                while (!server.isClosed()) {
                    try {
                        Socket s = server.accept();
                        Thread c = new Thread(() -> handle(s));
                        c.setDaemon(true);
                        c.start();
                    } catch (IOException e) {
                        break;
                    }
                }
            }, "bw-stream");
            t.setDaemon(true);
            t.start();
        } catch (IOException ignored) {
        }
    }

    /** 局域网 IPv4（投屏给电视用），取不到返回 null。 */
    public static String lanIp() {
        try {
            java.util.Enumeration<java.net.NetworkInterface> it =
                    java.net.NetworkInterface.getNetworkInterfaces();
            while (it.hasMoreElements()) {
                java.net.NetworkInterface ni = it.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                java.util.Enumeration<java.net.InetAddress> as = ni.getInetAddresses();
                while (as.hasMoreElements()) {
                    java.net.InetAddress a = as.nextElement();
                    if (a instanceof java.net.Inet4Address && a.isSiteLocalAddress()) {
                        return a.getHostAddress();
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** 发布到局域网：返回电视可访问的 URL；未联网返回 null。 */
    public static String publishLan(String url) {
        ensure();
        String ip = lanIp();
        if (port <= 0 || ip == null) return null;
        String token = UUID.randomUUID().toString().replace("-", "");
        URLS.put(token, url);
        return "http://" + ip + ":" + port + "/s/" + token;
    }

    public static synchronized void release() {
        for (Socket s : LIVE.values()) {
            try {
                s.close();
            } catch (Throwable ignored) {
            }
        }
        LIVE.clear();
        URLS.clear();
        LAST_POS.clear();
        try {
            if (server != null) server.close();
        } catch (Throwable ignored) {
        }
        server = null;
        port = 0;
    }

    /**
     * 后台把整段视频拉到 dest（播放器只看中转流，缓存独立下载，退出播放不影响）。
     * 下完才把 .part 改名成 dest，避免半截文件被当成可播缓存。
     */
    public static void cache(final String url, final java.io.File dest) {
        if (url == null || dest == null || dest.exists() || !url.contains(".mp4")) return;
        if (CANCEL_CACHE.contains(url)) return;
        final String key = dest.getAbsolutePath();
        if (!RUNNING.add(key)) return;
        CACHE_DEST.put(url, dest);
        Thread t = new Thread(() -> {
            java.io.File tmp = new java.io.File(key + ".part");
            try {
                long n = download(url, tmp, null, true);
                if (n > 1024 && !CANCEL_CACHE.contains(url)) {
                    if (!tmp.renameTo(dest)) tmp.delete();
                } else {
                    tmp.delete();
                }
            } catch (Throwable e) {
                tmp.delete();
            } finally {
                RUNNING.remove(key);
            }
        }, "bw-cache");
        t.setDaemon(true);
        t.start();
    }

    private static HttpURLConnection open(String url, String range) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(12000);
        c.setReadTimeout(15000);
        c.setRequestProperty("Accept-Encoding", "identity");
        for (Map.Entry<String, String> e : headers().entrySet()) {
            c.setRequestProperty(e.getKey(), e.getValue());
        }
        if (range != null) c.setRequestProperty("Range", range);
        return c;
    }

    private static Map<String, String> headers() {
        Map<String, String> h = new HashMap<>();
        h.put("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36");
        h.put("Referer", "https://www.bilibili.com/");
        h.put("Origin", "https://www.bilibili.com");
        return h;
    }

    private static void handle(Socket s) {
        HttpURLConnection c = null;
        try {
            s.setSoTimeout(15000);
            InputStream in = new BufferedInputStream(s.getInputStream());
            String line = readLine(in);
            if (line == null) return;
            String range = null;
            while (true) {
                String h = readLine(in);
                if (h == null || h.isEmpty()) break;
                int p = h.indexOf(':');
                if (p > 0 && h.substring(0, p).trim().equalsIgnoreCase("Range")) {
                    range = h.substring(p + 1).trim();
                }
            }
            String[] parts = line.split(" ");
            String method = parts.length > 0 ? parts[0].toUpperCase(java.util.Locale.ROOT) : "GET";
            String path = parts.length > 1 ? parts[1] : "/";
            if ("OPTIONS".equals(method)) {
                OutputStream o0 = s.getOutputStream();
                o0.write(("HTTP/1.1 200 OK\r\nAllow: GET, HEAD, OPTIONS\r\n"
                        + "DLNA.ORG_PN=MP4\r\nContent-Length: 0\r\nConnection: close\r\n\r\n").getBytes());
                o0.flush();
                return;
            }
            String token = path.startsWith("/s/") ? path.substring(3) : "";
            String url = URLS.get(token);
            OutputStream out = s.getOutputStream();
            if (url != null && url.startsWith("file:")) {
                serveFile(new java.io.File(url.substring(5)), range, out);
                return;
            }
            if (url == null) {
                out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".getBytes());
                out.flush();
                return;
            }
            long start = 0;
            if (range != null && range.startsWith("bytes=")) {
                String spec = range.substring(6).split(",")[0].trim();
                try {
                    start = Long.parseLong(spec.split("-")[0]);
                } catch (NumberFormatException ignored) {
                }
            }
            if (noted(token, s, start)) cancelCache(url);
            c = open(url, start > 0 ? range : null);
            int code = c.getResponseCode();
            long total = c.getContentLength();
            String cr = c.getHeaderField("Content-Range");
            boolean upstreamPartial = code == 206 && cr != null;
            if (code < 200 || code >= 300 || (start > 0 && !upstreamPartial)) {
                // 有的 CDN 节点拒绝 Range，退回整段请求，再按 start 自己跳过
                if (code >= 200 && code < 300 && start > 0) {
                    c.disconnect();
                    c = open(url, null);
                    code = c.getResponseCode();
                    total = c.getContentLength();
                    cr = null;
                    upstreamPartial = false;
                }
            }
            if (code < 200 || code >= 300) {
                out.write(("HTTP/1.1 403 Forbidden\r\nContent-Length: 0\r\nConnection: close\r\n\r\n").getBytes());
                out.flush();
                return;
            }
            long bodyStart = 0;
            long bodyLen = total;
            if (upstreamPartial) {
                bodyStart = start;
                bodyLen = total;
            } else if (start > 0 && total > start) {
                bodyStart = start;
                bodyLen = total - start;
            }
            StringBuilder head = new StringBuilder();
            if (upstreamPartial) {
                head.append("HTTP/1.1 206 Partial Content\r\n");
                head.append("Content-Range: ").append(cr).append("\r\n");
                if (total > 0) head.append("Content-Length: ").append(total).append("\r\n");
            } else if (bodyStart > 0) {
                head.append("HTTP/1.1 206 Partial Content\r\n");
                head.append("Content-Range: bytes ").append(bodyStart).append("-").append(bodyLen + bodyStart - 1)
                        .append("/").append(bodyLen + bodyStart).append("\r\n");
                head.append("Content-Length: ").append(bodyLen).append("\r\n");
            } else {
                head.append("HTTP/1.1 200 OK\r\n");
                if (total > 0) head.append("Content-Length: ").append(total).append("\r\n");
            }
            String ct = null;
            try {
                ct = c.getContentType();
            } catch (Throwable ignored) {
            }
            if (ct == null || ct.trim().isEmpty()) ct = "video/mp4";
            head.append("Content-Type: ").append(ct).append("\r\n");
            head.append("Accept-Ranges: bytes\r\n");
            head.append("Connection: close\r\n\r\n");
            out.write(head.toString().getBytes());
            out.flush();
            if ("HEAD".equals(method)) return;   // 电视投屏前常先发 HEAD 探长度，回体会被当成协议错
            InputStream body = c.getInputStream();
            long skip = upstreamPartial ? 0 : start;
            byte[] buf = new byte[16384];
            while (skip > 0) {
                long k = body.skip(skip);
                if (k <= 0) {
                    int n = body.read(buf, 0, (int) Math.min(buf.length, skip));
                    if (n <= 0) break;
                    skip -= n;
                } else {
                    skip -= k;
                }
            }
            int n;
            long sent = 0;
            while ((n = body.read(buf)) > 0) {
                out.write(buf, 0, n);
                sent += n;      // 不要再逐块 flush：每 8KB 一次 flush 会把吞吐拖死，导致播放器反复断流重连
            }
            out.flush();
            body.close();
        } catch (Throwable t) {
            android.util.Log.e("BW", "proxy err " + t);
        } finally {
            if (c != null) c.disconnect();
            try {
                s.close();
            } catch (IOException ignored) {
            }
        }
    }

    /**
     * 记录本次请求的起始字节。若和上一次相差超过 4MB（典型的大跨度拖动），
     * 就把旧连接断开：旧连接还在从被跳过的区段往外吐数据，只会白占带宽。
     */
    private static boolean noted(String token, Socket s, long start) {
        Long old = LAST_POS.put(token, start);
        Socket prev = LIVE.put(token, s);
        boolean jump = old != null && Math.abs(start - old) > SEEK_JUMP;
        if (jump && prev != null && prev != s) {
            try {
                prev.close();
            } catch (IOException ignored) {
            }
        }
        return jump;
    }

    /** 大跳之后停掉整段缓存：只留播放器真正要的目标段。 */
    /** 退出播放器时用：停掉这个链接的后台整段缓存，并标记别再重下。 */
    public static void cancel(String url) {
        if (url == null) return;
        cancelCache(url);
    }

    /** 恢复下载前清掉取消标记，否则同链接会立刻被中断。 */
    public static void allow(String url) {
        if (url != null) CANCEL_CACHE.remove(url);
    }

    private static void cancelCache(String url) {
        if (url == null || !url.startsWith("http")) return;
        if (!CANCEL_CACHE.add(url)) return;
        java.io.File dest = CACHE_DEST.get(url);
        if (dest != null) {
            java.io.File part = new java.io.File(dest.getAbsolutePath() + ".part");
            if (part.exists()) part.delete();
        }
    }

    /** 本地缓存文件按 Range 输出，支持拖动。 */
    private static void serveFile(java.io.File f, String range, OutputStream out) throws IOException {
        long len = f.length();
        long start = 0;
        long end = len - 1;
        boolean partial = false;
        if (range != null && range.startsWith("bytes=")) {
            partial = true;
            String spec = range.substring(6).split(",")[0].trim();
            String[] seg = spec.split("-", -1);
            try {
                if (!seg[0].isEmpty()) start = Long.parseLong(seg[0]);
                if (seg.length > 1 && !seg[1].isEmpty()) end = Long.parseLong(seg[1]);
            } catch (NumberFormatException ignored) {
            }
            if (start < 0 || start >= len) start = 0;
            if (end < start || end >= len) end = len - 1;
        }
        long bodyLen = end - start + 1;
        StringBuilder head = new StringBuilder();
        if (partial) {
            head.append("HTTP/1.1 206 Partial Content\r\n");
            head.append("Content-Range: bytes ").append(start).append("-").append(end)
                    .append("/").append(len).append("\r\n");
            head.append("Content-Length: ").append(bodyLen).append("\r\n");
        } else {
            head.append("HTTP/1.1 200 OK\r\n");
            head.append("Content-Length: ").append(len).append("\r\n");
        }
        head.append("Content-Type: video/mp4\r\n");
        head.append("Accept-Ranges: bytes\r\n");
        head.append("Connection: close\r\n\r\n");
        out.write(head.toString().getBytes());
        out.flush();
        java.io.RandomAccessFile raf = new java.io.RandomAccessFile(f, "r");
        raf.seek(start);
        byte[] buf = new byte[8192];
        long left = bodyLen;
        while (left > 0) {
            int n = raf.read(buf, 0, (int) Math.min(buf.length, left));
            if (n <= 0) break;
            out.write(buf, 0, n);
            out.flush();
            left -= n;
        }
        raf.close();
    }

    private static String readLine(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') return sb.toString().trim();
            if (b != '\r') sb.append((char) b);
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    /** 走同一个中转下载整段文件（也算一次“边收边写”）。 */
    public static long download(String url, java.io.File out, Progress p) throws IOException {
        return download(url, out, p, false);
    }

    /**
     * watchCancel=true 时每读一块都看是否被"大跨度 seek"取消：
     * 快进/快退只保目标段，被跳过的区间不再继续往磁盘灌。
     */
    public static long download(String url, java.io.File out, Progress p,
                                boolean watchCancel) throws IOException {
        long resume = out.isFile() ? out.length() : 0;
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        for (Map.Entry<String, String> e : headers().entrySet()) {
            c.setRequestProperty(e.getKey(), e.getValue());
        }
        if (resume > 0) c.setRequestProperty("Range", "bytes=" + resume + "-");
        int code = c.getResponseCode();
        if (code < 200 || code >= 300) throw new IOException("HTTP " + code);
        boolean part = code == 206;
        InputStream in = c.getInputStream();
        long total = part ? resume + c.getContentLength() : c.getContentLength();
        FileOutputStream fo = new FileOutputStream(out, part);
        byte[] buf = new byte[16 * 1024];
        long done = part ? resume : 0;
        if (p != null && part) p.onProgress(done, total);
        int n;
        while ((n = in.read(buf)) > 0) {
            if (watchCancel && CANCEL_CACHE.contains(url)) break;
            fo.write(buf, 0, n);
            done += n;
            if (p != null) p.onProgress(done, total);
        }
        fo.close();
        in.close();
        return done;
    }

    public interface Progress {
        void onProgress(long done, long total);
    }
}
