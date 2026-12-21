package bw;

import java.awt.Desktop;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.List;

/**
 * 媒体三件套（收音机 / 电视直播 / 在线音乐）的桌面外壳。
 * 三套页面是纯 JS，随 jar 打包在 /media 下；这里把它们解到 data/web/media，
 * 用 127.0.0.1 的极小 HTTP 服务提供（file:// 打开会被浏览器的同源策略挡掉），
 * 再交给系统默认浏览器显示。
 */
public final class MediaWeb {

    /** jar 内资源清单（相对 /media）。 */
    private static final String[] FILES = {
            "index.html", "watch-core.js",
            "radio/watch-radio.js", "radio/watch-radio.css",
            "music/watch-music.js", "music/watch-music.css",
            "tv/watch-tv.js", "tv/watch-tv.css", "tv/hls.min.js"
    };

    private static ServerSocket server;
    private static int port;
    private static File root;

    private MediaWeb() {
    }

    /** 打开媒体页；mod 取 radio / tv / music，空串则停在选择页。 */
    public static synchronized String open(String mod) {
        try {
            String base = base();
            String url = base + "media/index.html" + (mod == null || mod.isEmpty() ? "" : "?m=" + mod);
            browse(url);
            return "已在浏览器打开媒体页：" + url;
        } catch (Throwable t) {
            return "媒体页打不开：" + (t.getMessage() == null ? t.toString() : t.getMessage());
        }
    }

    private static void browse(String url) throws IOException {
        try {
            if (Desktop.isDesktopSupported()
                    && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(url));
                return;
            }
        } catch (Throwable ignored) {
        }
        try {
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("win")) {
                new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", url).start();
            } else if (os.contains("mac")) {
                new ProcessBuilder("open", url).start();
            } else {
                new ProcessBuilder("xdg-open", url).start();
            }
        } catch (IOException e) {
            throw new IOException("系统没有可用的浏览器");
        }
    }

    private static synchronized String base() throws IOException {
        if (server == null || server.isClosed()) {
            root = extract();
            server = new ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"));
            port = server.getLocalPort();
            Thread t = new Thread(() -> {
                while (true) {
                    Socket s;
                    try {
                        s = server.accept();
                    } catch (IOException e) {
                        return;
                    }
                    try {
                        serve(s);
                    } catch (Throwable ignored) {
                    } finally {
                        try {
                            s.close();
                        } catch (IOException ignored) {
                        }
                    }
                }
            }, "bw-media-web");
            t.setDaemon(true);
            t.start();
        }
        return "http://127.0.0.1:" + port + "/";
    }

    /** 把 jar 里的 /media 页解到 data/web/media，已存在且大小一致就跳过。 */
    private static File extract() throws IOException {
        File web = new File(Main.dataDir(), "web");
        File dir = new File(web, "media");
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("无法创建 " + dir);
        for (String rel : FILES) {
            File out = new File(dir, rel);
            InputStream in = MediaWeb.class.getResourceAsStream("/media/" + rel);
            if (in == null) continue;
            try {
                File parent = out.getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                OutputStream os = new BufferedOutputStream(new FileOutputStream(out));
                try {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                } finally {
                    os.close();
                }
            } finally {
                in.close();
            }
        }
        return web;
    }

    private static void serve(Socket s) throws IOException {
        InputStream in = s.getInputStream();
        ByteArrayOutputStream head = new ByteArrayOutputStream();
        int prev = -1;
        while (head.size() < 8192) {
            int c = in.read();
            if (c < 0) break;
            head.write(c);
            if (c == '\n' && (prev == '\n' || (prev == '\r' && head.size() >= 2))) break;
            prev = c;
        }
        String text = head.toString("UTF-8");
        String[] lines = text.split("\r?\n");
        if (lines.length == 0) return;
        String[] parts = lines[0].split(" ");
        if (parts.length < 2) return;
        String path = parts[1];
        long from = 0;
        for (String line : lines) {
            if (line.toLowerCase().startsWith("range:")) {
                String v = line.substring(6).trim();
                int eq = v.indexOf('=');
                int dash = v.indexOf('-', eq + 1);
                try {
                    from = Long.parseLong(v.substring(eq + 1, dash).trim());
                } catch (Throwable ignored) {
                    from = 0;
                }
                break;
            }
        }
        int q = path.indexOf('?');
        if (q >= 0) path = path.substring(0, q);
        try {
            path = URLDecoder.decode(path, "UTF-8");
        } catch (Throwable ignored) {
        }
        if (path.endsWith("/")) path = path + "index.html";
        File f = resolve(path);
        OutputStream os = s.getOutputStream();
        if (f == null || !f.isFile()) {
            byte[] body = "404".getBytes("UTF-8");
            os.write(("HTTP/1.0 404 Not Found\r\nContent-Type: text/plain; charset=utf-8\r\n"
                    + "Content-Length: " + body.length + "\r\n\r\n").getBytes("UTF-8"));
            os.write(body);
            return;
        }
        long len = f.length();
        long start = Math.min(from, len);
        byte[] body = readRange(f, start, len - start);
        String type = contentType(f.getName());
        boolean partial = from > 0;
        String header = "HTTP/1.0 " + (partial ? "206 Partial Content" : "200 OK") + "\r\n"
                + "Content-Type: " + type + "\r\n"
                + "Content-Length: " + body.length + "\r\n"
                + "Accept-Ranges: bytes\r\n"
                + (partial ? "Content-Range: bytes " + start + "-" + (len - 1) + "/" + len + "\r\n" : "")
                + "Cache-Control: no-store\r\n\r\n";
        os.write(header.getBytes("UTF-8"));
        os.write(body);
        os.flush();
    }

    private static File resolve(String path) {
        List<String> safe = new ArrayList<>();
        for (String seg : path.split("/")) {
            if (seg.isEmpty() || ".".equals(seg)) continue;
            if ("..".equals(seg)) return null;
            safe.add(seg);
        }
        File f = root;
        for (String seg : safe) f = new File(f, seg);
        return f;
    }

    private static byte[] readRange(File f, long start, long count) throws IOException {
        java.io.RandomAccessFile raf = new java.io.RandomAccessFile(f, "r");
        try {
            raf.seek(start);
            byte[] out = new byte[(int) Math.max(0, count)];
            int done = 0;
            while (done < out.length) {
                int n = raf.read(out, done, out.length - done);
                if (n <= 0) break;
                done += n;
            }
            if (done == out.length) return out;
            byte[] cut = new byte[done];
            System.arraycopy(out, 0, cut, 0, done);
            return cut;
        } finally {
            raf.close();
        }
    }

    private static String contentType(String name) {
        String n = name.toLowerCase();
        if (n.endsWith(".html")) return "text/html; charset=utf-8";
        if (n.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (n.endsWith(".css")) return "text/css; charset=utf-8";
        if (n.endsWith(".json")) return "application/json; charset=utf-8";
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".svg")) return "image/svg+xml";
        return "application/octet-stream";
    }
}
