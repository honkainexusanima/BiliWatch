package bw;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 字幕 / 歌词解析：LRC（音乐歌词）、SRT、VTT、ASS/SSA、纯文本。
 * 时间统一成毫秒，供面板滚动高亮；LRC 还能转成 SRT 交给 mpv 直接当字幕显示。
 */
final class Lyrics {
    static final class Line {
        final long ms;
        final String text;

        Line(long ms, String text) {
            this.ms = ms;
            this.text = text;
        }
    }

    final List<Line> lines = new ArrayList<>();
    final String kind;
    private final File source;

    private Lyrics(File f, String kind) {
        this.source = f;
        this.kind = kind;
    }

    File source() {
        return source;
    }

    boolean timed() {
        return !lines.isEmpty() && lines.get(0).ms > 0;
    }

    static Lyrics parse(File f) throws Exception {
        String name = f.getName().toLowerCase();
        byte[] raw = Files.readAllBytes(f.toPath());
        String text = decode(raw);
        if (name.endsWith(".lrc")) return fromLrc(f, text);
        if (name.endsWith(".srt")) return fromSrt(f, text);
        if (name.endsWith(".vtt")) return fromVtt(f, text);
        if (name.endsWith(".ass") || name.endsWith(".ssa")) return fromAss(f, text);
        // 不认识的扩展名：按内容猜
        if (text.contains("-->")) return name.endsWith(".vtt") ? fromVtt(f, text) : fromSrt(f, text);
        if (text.matches("(?s).*\\[\\d{1,2}:\\d{2}[.:]\\d{2}\\].*")) return fromLrc(f, text);
        if (text.contains("[Events]")) return fromAss(f, text);
        return fromPlain(f, text);
    }

    private static String decode(byte[] raw) {
        String s = new String(raw, StandardCharsets.UTF_8);
        if (s.indexOf('\uFFFD') >= 0) {
            for (String cs : new String[]{"GB18030", "GBK", "BIG5"}) {
                try {
                    String t = new String(raw, Charset.forName(cs));
                    if (t.indexOf('\uFFFD') < 0) return t;
                } catch (Throwable ignored) {
                }
            }
        }
        return s.replace("\uFEFF", "");
    }

    private static final Pattern LRC = Pattern.compile("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?\\]");

    /** LRC：一行可以有多个时间戳，元信息标签（[ti:]/[ar:]）跳过。 */
    private static Lyrics fromLrc(File f, String text) {
        Lyrics ly = new Lyrics(f, "LRC 歌词");
        for (String raw : text.split("\\r?\\n")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            Matcher m = LRC.matcher(line);
            List<Long> stamps = new ArrayList<>();
            int end = 0;
            while (m.find()) {
                long min = Long.parseLong(m.group(1));
                long sec = Long.parseLong(m.group(2));
                String frac = m.group(3);
                long ms = 0;
                if (frac != null) {
                    if (frac.length() == 1) ms = Long.parseLong(frac) * 100;
                    else if (frac.length() == 2) ms = Long.parseLong(frac) * 10;
                    else ms = Long.parseLong(frac.substring(0, 3));
                }
                stamps.add(min * 60000 + sec * 1000 + ms);
                end = m.end();
            }
            if (stamps.isEmpty()) continue;
            String body = line.substring(end).trim();
            if (body.isEmpty()) continue;
            for (long t : stamps) ly.lines.add(new Line(t, body));
        }
        Collections.sort(ly.lines, (a, b) -> Long.compare(a.ms, b.ms));
        return ly;
    }

    private static final Pattern SRT_TIME = Pattern.compile(
            "(\\d{1,2}):(\\d{2}):(\\d{2})[,.](\\d{1,3})\\s*-->\\s*(\\d{1,2}):(\\d{2}):(\\d{2})[,.](\\d{1,3})");

    private static Lyrics fromSrt(File f, String text) {
        Lyrics ly = new Lyrics(f, "SRT 字幕");
        parseBlocks(ly, text);
        return ly;
    }

    private static void parseBlocks(Lyrics ly, String text) {
        String[] blocks = text.split("\\r?\\n\\r?\\n");
        for (String block : blocks) {
            String[] rows = block.split("\\r?\\n");
            if (rows.length < 2) continue;
            long start = -1;
            StringBuilder body = new StringBuilder();
            for (String row : rows) {
                Matcher m = SRT_TIME.matcher(row);
                if (m.find() && start < 0) {
                    start = hms(m.group(1), m.group(2), m.group(3), m.group(4));
                } else if (start >= 0) {
                    String clean = row.replaceAll("<[^>]+>", "").trim();
                    if (!clean.isEmpty()) {
                        if (body.length() > 0) body.append('\n');
                        body.append(clean);
                    }
                }
            }
            if (start >= 0 && body.length() > 0) ly.lines.add(new Line(start, body.toString()));
        }
        Collections.sort(ly.lines, (a, b) -> Long.compare(a.ms, b.ms));
    }

    private static Lyrics fromVtt(File f, String text) {
        Lyrics ly = new Lyrics(f, "WebVTT 字幕");
        parseBlocks(ly, text);
        return ly;
    }

    /** ASS：只取 [Events] 里的 Dialogue 行，去掉 {\...} 样式标签和 \N 换行。 */
    private static Lyrics fromAss(File f, String text) {
        Lyrics ly = new Lyrics(f, "ASS/SSA 字幕");
        boolean events = false;
        for (String raw : text.split("\\r?\\n")) {
            String line = raw.trim();
            if (line.startsWith("[")) {
                events = line.equalsIgnoreCase("[Events]");
                continue;
            }
            if (!events || !line.startsWith("Dialogue:")) continue;
            String[] parts = line.substring("Dialogue:".length()).split(",", 10);
            if (parts.length < 10) continue;
            long start = assTime(parts[1].trim());
            String body = parts[9].replaceAll("\\{[^}]*}", "").replace("\\N", "\n").replace("\\n", "\n").trim();
            if (start >= 0 && !body.isEmpty()) ly.lines.add(new Line(start, body));
        }
        Collections.sort(ly.lines, (a, b) -> Long.compare(a.ms, b.ms));
        return ly;
    }

    private static Lyrics fromPlain(File f, String text) {
        Lyrics ly = new Lyrics(f, "文本歌词");
        for (String raw : text.split("\\r?\\n")) {
            String line = raw.trim();
            if (!line.isEmpty()) ly.lines.add(new Line(0, line));
        }
        return ly;
    }

    private static long hms(String h, String m, String s, String frac) {
        long ms = frac == null ? 0 : Long.parseLong(frac.length() == 1 ? frac + "00"
                : frac.length() == 2 ? frac + "0" : frac);
        return Long.parseLong(h) * 3600000 + Long.parseLong(m) * 60000 + Long.parseLong(s) * 1000 + ms;
    }

    private static long assTime(String v) {
        try {
            String[] a = v.split(":");
            if (a.length < 3) return -1;
            double sec = Double.parseDouble(a[2]);
            return (long) (Long.parseLong(a[0]) * 3600000 + Long.parseLong(a[1]) * 60000 + sec * 1000);
        } catch (Throwable t) {
            return -1;
        }
    }

    /** 当前时间点对应的行号（没有匹配返回 -1）。 */
    int indexAt(long posMs) {
        if (lines.isEmpty() || !timed()) return -1;
        int lo = 0, hi = lines.size() - 1, ans = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (lines.get(mid).ms <= posMs) {
                ans = mid;
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        return ans;
    }

    /** LRC/纯文本转成临时 SRT，交给 mpv 当字幕叠在画面上（不需要额外依赖）。 */
    String toSrt(File out) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            Line cur = lines.get(i);
            long start = cur.ms;
            long end = i + 1 < lines.size() ? lines.get(i + 1).ms : start + 4000;
            if (end <= start) end = start + 4000;
            sb.append(i + 1).append('\n');
            sb.append(srtTime(start)).append(" --> ").append(srtTime(end)).append('\n');
            sb.append(cur.text).append("\n\n");
        }
        try {
            Files.write(out.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
            return out.getAbsolutePath();
        } catch (Throwable t) {
            return null;
        }
    }

    private static String srtTime(long ms) {
        long h = ms / 3600000;
        long m = (ms % 3600000) / 60000;
        long s = (ms % 60000) / 1000;
        long f = ms % 1000;
        return String.format("%02d:%02d:%02d,%03d", h, m, s, f);
    }
}
