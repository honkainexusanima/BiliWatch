package com.bili.watch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 直播地址解析：电视台给的常常是「主播放列表」（一个清单里列着 1080p/720p/480p 多个子清单，
 * 甚至同一台不同编码）。系统 MediaPlayer 对主列表、对相对路径、对 AV1/HEVC 的兼容程度
 * 各家 ROM 差异很大，播不动时往往连错误都不报，只是黑屏。这里先在应用里把主列表拆开，
 * 挑一条这台机器能吃、带宽又合适的子清单再交给播放器，剩下的交给自动换源。
 */
final class LiveUrl {
    private LiveUrl() {
    }

    /** 返回可以直接交给 MediaPlayer 的地址；解析不了就原样返回。 */
    static String best(String url, String referer) {
        try {
            String text = fetch(url, referer);
            if (text == null || !text.contains("#EXTM3U")) return url;
            if (!text.contains("#EXT-X-STREAM-INF")) return url; // 已经是子清单
            List<String[]> cands = variants(text);              // {uri, codecs, bandwidth}
            if (cands.isEmpty()) return url;
            String picked = pick(cands, url);
            return picked == null ? url : picked;
        } catch (Throwable t) {
            return url;
        }
    }

    /** 直播流的请求头：电视台大多按桌面浏览器 UA 放行，乱塞 Referer 反而会被判 403。 */
    static Map<String, String> liveHeaders(String referer) {
        Map<String, String> h = new HashMap<>();
        h.put("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
                + " (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36");
        if (referer != null && !referer.isEmpty()) h.put("Referer", referer);
        return h;
    }

    private static String fetch(String url, String referer) {
        try {
            Map<String, String> h = liveHeaders(referer);
            byte[] b = Net.bytes(url, h);
            return b == null ? null : new String(b, "UTF-8");
        } catch (Throwable t) {
            return null;
        }
    }

    /** 解析主列表里的 (地址, 编码, 带宽)。 */
    private static List<String[]> variants(String text) {
        List<String[]> out = new ArrayList<>();
        String[] lines = text.split("\n");
        String codecs = "";
        long bw = 0;
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("#EXT-X-STREAM-INF")) {
                codecs = attr(line, "CODECS");
                String b = attr(line, "BANDWIDTH");
                try {
                    bw = b.isEmpty() ? 0 : Long.parseLong(b.trim());
                } catch (Throwable ignored) {
                    bw = 0;
                }
            } else if (!line.startsWith("#")) {
                out.add(new String[]{line, codecs, String.valueOf(bw)});
                codecs = "";
                bw = 0;
            }
        }
        return out;
    }

    private static String attr(String line, String key) {
        int i = line.indexOf(key + "=");
        if (i < 0) return "";
        int j = i + key.length() + 1;
        if (j >= line.length()) return "";
        char c = line.charAt(j);
        if (c == '"') {
            int e = line.indexOf('"', j + 1);
            return e < 0 ? "" : line.substring(j + 1, e);
        }
        int e = j;
        while (e < line.length() && line.charAt(e) != ',') e++;
        return line.substring(j, e);
    }

    /** 挑一条：优先 H.264，别选 AV1（大部分设备解不了）；同编码里按 480p~720p 的带宽取。 */
    private static String pick(List<String[]> cands, String base) {
        String bestUri = null;
        long bestScore = Long.MAX_VALUE;
        for (String[] c : cands) {
            String codecs = c[1].toLowerCase();
            long bw;
            try {
                bw = Long.parseLong(c[2]);
            } catch (Throwable t) {
                bw = 0;
            }
            boolean av1 = codecs.contains("av01");
            boolean hevc = codecs.contains("hvc1") || codecs.contains("hev1");
            if (av1) continue;                       // AV1 基本放不了，直接跳过
            long score = bw;
            if (hevc) score += 5_000_000L;           // HEVC 排后面，实在没有 H.264 才用
            if (bw == 0) score += 3_000_000L;
            // 手表屏 240×320，优先 300k~1.2M 这一档
            if (bw > 1_300_000L) score += (bw - 1_300_000L) / 2;
            if (score < bestScore) {
                bestScore = score;
                bestUri = c[0];
            }
        }
        if (bestUri == null) {
            // 全是 AV1：退而求其次，用第一条（至少有的设备能软解）
            bestUri = cands.get(0)[0];
        }
        return absolute(base, bestUri);
    }

    /** 相对地址补全（有的台给 "/path/x.m3u8"，有的给 "480p/index.m3u8"）。 */
    static String absolute(String base, String uri) {
        try {
            if (uri.startsWith("http://") || uri.startsWith("https://")) return uri;
            java.net.URL b = new java.net.URL(base);
            String root = b.getProtocol() + "://" + b.getHost()
                    + (b.getPort() > 0 ? ":" + b.getPort() : "");
            if (uri.startsWith("/")) return root + uri;
            String path = b.getPath();
            int slash = path.lastIndexOf('/');
            String dir = slash >= 0 ? path.substring(0, slash + 1) : "/";
            return root + dir + uri;
        } catch (Throwable t) {
            return uri;
        }
    }
}
