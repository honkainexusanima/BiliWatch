package com.bili.watch;

import android.content.Context;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 缓存自动清理：只管 getCacheDir() 与下载目录的 .part 残片，成品离线视频永远不碰；播放缓存（v_）默认保留。 */
public final class CacheClean {

    public static final int OFF = 0;
    public static final int ON_START = 1;
    public static final int OVER_300 = 2;
    public static final int OVER_500 = 3;
    public static final int OVER_1G = 4;

    private static final long MB = 1024L * 1024L;
    private static final int[] MODES = {OFF, ON_START, OVER_300, OVER_500, OVER_1G};
    private static final String[] LABELS = {
            "仅手动清",
            "启动清 3 天前缓存",
            "超 300MB 清最旧",
            "超 500MB 清最旧",
            "超 1GB 清最旧"};

    private CacheClean() {
    }

    public static int mode() {
        return Prefs.getInt("auto_clean", ON_START);
    }

    public static String label(int mode) {
        for (int i = 0; i < MODES.length; i++) {
            if (MODES[i] == mode) return LABELS[i];
        }
        return LABELS[0];
    }

    private static final String[] SHORT = {"关闭", "启动清 3 天前", "超 300MB 清", "超 500MB 清", "超 1GB 清"};

    public static String shortLabel() {
        int m = mode();
        for (int i = 0; i < MODES.length; i++) if (MODES[i] == m) return SHORT[i];
        return SHORT[0];
    }

    public static String[] labels() {
        String[] out = new String[LABELS.length];
        System.arraycopy(LABELS, 0, out, 0, LABELS.length);
        return out;
    }

    public static int modeAt(int index) {
        return index >= 0 && index < MODES.length ? MODES[index] : OFF;
    }

    public static int indexOf(int mode) {
        for (int i = 0; i < MODES.length; i++) if (MODES[i] == mode) return i;
        return 0;
    }

    public static String summary() {
        return label(mode()) + " · 当前 " + text(size(App.get()));
    }

    // ---------- 分项体积 ----------

    /** 图片缓存：cacheDir 下 i_ 开头的文件。 */
    public static long images(Context c) {
        return sum(c.getCacheDir(), f -> f.getName().startsWith("i_"));
    }

    /** 播放缓存：看过的视频整段落盘在 cacheDir 的 v_*.mp4，退出播放器后仍保留。 */
    public static long videos(Context c) {
        return sum(c.getCacheDir(), f -> f.getName().startsWith("v_") && f.getName().endsWith(".mp4"));
    }

    /** 从取流链接推出播放缓存文件（链接形如 .../<aid>-1-<清晰度码>.mp4，同一个视频不同清晰度分开存）。 */
    public static File playCacheFile(Context c, String url) {
        if (url == null || c == null) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("/(\\d+)-1-(\\d+)\\.mp4").matcher(url);
        if (!m.find()) return null;
        return new File(c.getCacheDir(), "v_" + m.group(1) + "-" + m.group(2) + ".mp4");
    }

    public static boolean playCacheOn() {
        return Prefs.getBool("play_cache", true);
    }

    /** 退出播放器即删缓存（可选，默认关）。 */
    public static boolean dropOnExit() {
        return Prefs.getBool("cache_del_exit", false);
    }

    /** 删掉某个取流链接对应的播放缓存与 .part，返回删掉的个数。 */
    public static int dropPlayCache(Context c, String url) {
        java.io.File f = playCacheFile(c, url);
        if (f == null) return 0;
        int n = 0;
        if (f.exists() && f.delete()) n++;
        java.io.File part = new java.io.File(f.getAbsolutePath() + ".part");
        if (part.exists() && part.delete()) n++;
        return n;
    }

    /** 删掉同一视频（aid）所有清晰度的播放缓存，退出时用它兜底。 */
    public static int dropPlayCache(Context c, long aid) {
        if (c == null || aid <= 0) return 0;
        int n = 0;
        java.io.File[] fs = c.getCacheDir().listFiles();
        if (fs == null) return 0;
        String prefix = "v_" + aid + "-";
        for (java.io.File f : fs) {
            String name = f.getName();
            if (!name.startsWith(prefix)) continue;
            if (!name.endsWith(".mp4") && !name.endsWith(".mp4.part")) continue;
            if (f.delete()) n++;
        }
        return n;
    }

    /** 其余缓存文件（接口/封面小图等）。 */
    public static long temp(Context c) {
        return sum(c.getCacheDir(), f -> !f.getName().startsWith("i_") && !f.getName().startsWith("v_"));
    }

    public static long downloads(Context c) {
        return sum(dlDir(c), f -> !f.getName().endsWith(".part"));
    }

    public static long parts(Context c) {
        return sum(dlDir(c), f -> f.getName().endsWith(".part"));
    }

    public static long total(Context c) {
        return images(c) + videos(c) + temp(c) + downloads(c) + parts(c);
    }

    public static String lastText() {
        long at = Prefs.getLong("cache_clean_at", 0);
        if (at <= 0) return "还没自动清理过";
        long d = System.currentTimeMillis() - at;
        String ago = d < 3600_000L ? "刚刚" : d < 24 * 3600_000L ? (d / 3600_000L) + " 小时前"
                : (d / (24 * 3600_000L)) + " 天前";
        return ago + "清掉 " + text(Prefs.getLong("cache_clean_freed", 0));
    }

    // ---------- 清理动作 ----------

    public static void auto(Context c) {
        final int m = mode();
        if (m == OFF) {
            sweepParts(c);
            return;
        }
        new Thread(() -> {
            try {
                long freed = clean(c, m);
                freed += sweepParts(c);
                if (freed > 0) recordFreed(freed);
            } catch (Throwable ignored) {
            }
        }, "bw-clean").start();
    }

    /** 立即全清缓存（不含成品离线视频），返回释放字节数。 */
    public static long now(Context c) {
        long freed = wipe(c.getCacheDir(), 0, Long.MAX_VALUE, null);
        freed += sweepParts(c);
        return recordFreed(freed);
    }

    public static long clearImages(Context c) {
        return recordFreed(wipe(c.getCacheDir(), 0, Long.MAX_VALUE, f -> f.getName().startsWith("i_"))
                + sweepParts(c));
    }

    public static long clearVideos(Context c) {
        return recordFreed(wipe(c.getCacheDir(), 0, Long.MAX_VALUE,
                f -> f.getName().startsWith("v_") && f.getName().endsWith(".mp4")));
    }

    public static long clearTemp(Context c) {
        return recordFreed(wipe(c.getCacheDir(), 0, Long.MAX_VALUE,
                f -> !f.getName().startsWith("i_") && !f.getName().startsWith("v_")));
    }

    public static long clearParts(Context c) {
        return sweepParts(c);
    }

    /** 清空全部缓存 + 离线视频（用户手动确认后才调）。 */
    public static long clearAll(Context c) {
        long freed = wipe(c.getCacheDir(), 0, Long.MAX_VALUE, null);
        freed += wipe(dlDir(c), 0, Long.MAX_VALUE, null);
        return recordFreed(freed);
    }

    private static long clean(Context c, int m) {
        File dir = c.getCacheDir();
        if (dir == null) return 0;
        if (m == ON_START) {
            // 只清图片/接口缓存，播放缓存留给用户下次秒开
            long line = System.currentTimeMillis() - 3L * 24 * 3600 * 1000;
            return wipe(dir, line, 0, f -> !f.getName().startsWith("v_"));
        }
        long limit = (m == OVER_1G ? 1024 : m == OVER_500 ? 500 : 300) * MB;
        long t = total(c);
        if (t <= limit) return 0;
        return wipe(dir, 0, t - limit * 6 / 10, null);
    }

    /** 删 lastModified 早于 before 的文件；needFree>0 时按最旧删到释放够为止。filter 可只清某类。 */
    private static long wipe(File dir, long before, long needFree, FileFilter filter) {
        if (dir == null) return 0;
        List<File> files = new ArrayList<>();
        walk(dir, files, 0);
        Collections.sort(files, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
        long freed = 0;
        for (File f : files) {
            if (!f.exists()) continue;
            if (filter != null && !filter.accept(f)) continue;
            if (needFree <= 0 && before > 0 && f.lastModified() >= before) continue;
            long len = f.length();
            if (f.delete()) {
                freed += len;
                if (needFree > 0 && freed >= needFree) break;
            }
        }
        pruneEmpty(dir, 0);
        return freed;
    }

    /** 下载目录里超过 1 天的 .part 是中断残片，直接清。 */
    private static long sweepParts(Context c) {
        File dl = dlDir(c);
        File[] fs = dl == null ? null : dl.listFiles();
        if (fs == null) return 0;
        long line = System.currentTimeMillis() - 24L * 3600 * 1000;
        long freed = 0;
        for (File f : fs) {
            if (f.isFile() && f.getName().endsWith(".part") && f.lastModified() < line) {
                long len = f.length();
                if (f.delete()) freed += len;
            }
        }
        if (freed > 0) recordFreed(freed);
        return freed;
    }

    private static long recordFreed(long freed) {
        if (freed > 0) {
            Prefs.setLong("cache_clean_at", System.currentTimeMillis());
            Prefs.setLong("cache_clean_freed", freed);
        }
        return freed;
    }

    private interface FileFilter {
        boolean accept(File f);
    }

    private static File dlDir(Context c) {
        File base = c.getExternalFilesDir(null);
        if (base == null) base = c.getFilesDir();
        return base == null ? null : new File(base, "downloads");
    }

    private static long sum(File dir, FileFilter filter) {
        if (dir == null) return 0;
        List<File> files = new ArrayList<>();
        walk(dir, files, 0);
        long n = 0;
        for (File f : files) if (filter == null || filter.accept(f)) n += f.length();
        return n;
    }

    private static void walk(File dir, List<File> out, int depth) {
        if (dir == null || depth > 3) return;
        File[] fs = dir.listFiles();
        if (fs == null) return;
        for (File f : fs) {
            if (f.isFile()) out.add(f);
            else if (f.isDirectory()) walk(f, out, depth + 1);
        }
    }

    private static void pruneEmpty(File dir, int depth) {
        if (dir == null || depth > 3) return;
        File[] fs = dir.listFiles();
        if (fs == null) return;
        for (File f : fs) {
            if (f.isDirectory()) pruneEmpty(f, depth + 1);
        }
        if (fs.length == 0 && depth > 0) dir.delete();
    }

    public static long size(Context c) {
        return total(c);
    }

    public static String text(long bytes) {
        if (bytes < 1024) return bytes + "B";
        if (bytes < MB) return (bytes / 1024) + "KB";
        if (bytes < 1024L * MB) return String.format(java.util.Locale.US, "%.1fMB", bytes / (double) MB);
        return String.format(java.util.Locale.US, "%.2fGB", bytes / (double) (1024 * MB));
    }
}
