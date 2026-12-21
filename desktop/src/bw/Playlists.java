package bw;

import com.bili.watch.Prefs;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 多个命名播放列表：每个列表一个 tsv（data/playlists/名称.tsv），
 * 条目格式与旧版 playlist.tsv 一致，旧文件会自动迁移成「默认」列表。
 */
final class Playlists {
    static final String DEFAULT = "默认";

    private Playlists() {
    }

    static File dir() {
        File d = new File(Main.dataDir(), "playlists");
        d.mkdirs();
        return d;
    }

    /** 现有列表名（「默认」永远排第一，其余按名称）。 */
    static List<String> names() {
        List<String> out = new ArrayList<>();
        File[] fs = dir().listFiles();
        if (fs != null) {
            for (File f : fs) {
                String n = f.getName();
                if (!n.endsWith(".tsv")) continue;
                out.add(n.substring(0, n.length() - 4));
            }
        }
        Collections.sort(out);
        out.remove(DEFAULT);
        out.add(0, DEFAULT);
        if (!out.contains(currentName())) out.add(currentName());
        return out;
    }

    static String currentName() {
        String n = Prefs.get("pl_current", DEFAULT);
        return n == null || n.trim().isEmpty() ? DEFAULT : n.trim();
    }

    static void setCurrent(String name) {
        Prefs.set("pl_current", name);
    }

    private static File file(String name) {
        String safe = name.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        if (safe.isEmpty()) safe = DEFAULT;
        return new File(dir(), safe + ".tsv");
    }

    static String encode(MediaTrack t) {
        return esc(t.title) + "\t" + esc(t.url) + "\t" + esc(t.author) + "\t"
                + esc(t.cover) + "\t" + esc(t.localPath) + "\t" + esc(t.referer);
    }

    static MediaTrack decode(String line) {
        String[] p = line.split("\t", -1);
        if (p.length < 5) return null;
        MediaTrack t = new MediaTrack();
        t.title = unesc(p[0]);
        t.url = unesc(p[1]);
        t.author = unesc(p[2]);
        t.cover = unesc(p[3]);
        t.localPath = unesc(p[4]);
        if (p.length > 5 && !unesc(p[5]).isEmpty()) t.referer = unesc(p[5]);
        if (t.url.isEmpty()) return null;
        return t;
    }

    static List<MediaTrack> load(String name) {
        migrate();
        List<MediaTrack> out = new ArrayList<>();
        File f = file(name);
        if (!f.isFile()) return out;
        try {
            java.util.HashSet<String> seen = new java.util.HashSet<>();
            for (String line : Files.readAllLines(f.toPath(), StandardCharsets.UTF_8)) {
                MediaTrack t = decode(line);
                if (t == null || !seen.add(t.url)) continue;
                out.add(t);
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    static void save(String name, List<MediaTrack> items) {
        StringBuilder sb = new StringBuilder();
        for (MediaTrack t : items) sb.append(encode(t)).append('\n');
        try {
            Files.write(file(name).toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Throwable ignored) {
        }
    }

    static boolean create(String name) {
        String n = name == null ? "" : name.trim();
        if (n.isEmpty()) return false;
        File f = file(n);
        if (f.isFile()) return false;
        try {
            Files.write(f.toPath(), new byte[0]);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    static boolean rename(String from, String to) {
        String n = to == null ? "" : to.trim();
        if (n.isEmpty() || n.equals(from)) return false;
        File a = file(from), b = file(n);
        if (!a.isFile() || b.isFile()) return false;
        return a.renameTo(b);
    }

    static void delete(String name) {
        if (DEFAULT.equals(name)) return;
        File f = file(name);
        if (f.isFile()) f.delete();
        if (name.equals(currentName())) setCurrent(DEFAULT);
    }

    /** 旧版单列表 playlist.tsv → 默认列表。 */
    private static void migrate() {
        File legacy = new File(Main.dataDir(), "playlist.tsv");
        File modern = file(DEFAULT);
        if (!legacy.isFile() || modern.isFile()) return;
        try {
            Files.copy(legacy.toPath(), modern.toPath());
        } catch (Throwable ignored) {
        }
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n");
    }

    private static String unesc(String s) {
        return s.replace("\\t", "\t").replace("\\n", "\n").replace("\\\\", "\\");
    }
}
