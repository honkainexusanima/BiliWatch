package com.bili.watch;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 数据存储策略：给各类缓存定上限，超了按"最久未用"先删。
 * 只处理可再生的数据（封面小图、播放缓存、播放进度记忆），离线下载与账号永不自动删。
 */
public final class Store {
    /** 封面/头像小图磁盘缓存上限。 */
    public static final long IMG_CAP = 24L * 1024 * 1024;
    /** 播放缓存（v_*.mp4）上限，超出按最旧删。 */
    public static final long PLAY_CAP = 240L * 1024 * 1024;
    /** 播放进度记忆最多保留条数。 */
    public static final int POS_KEEP = 40;
    /** 接口临时文件保留天数。 */
    public static final int TEMP_DAYS = 7;

    private Store() {}

    /** 整文件读出（不用 java.nio.file，兼容 Android 5.0 起的低版本系统）。 */
    public static byte[] read(File f) throws IOException {
        if (f == null) throw new IOException("文件无效");
        long len = f.length();
        ByteArrayOutputStream out = new ByteArrayOutputStream(len > 0 && len < (1 << 26) ? (int) len : 8192);
        FileInputStream in = new FileInputStream(f);
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            try {
                in.close();
            } catch (Throwable ignored) {
            }
        }
        return out.toByteArray();
    }

    /** 启动时后台整理一次，不阻塞首屏。 */
    public static void boot(Context c) {
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            try {
                trimImages(app);
                trimPlay(app);
                trimTemp(app);
                Prefs.prunePositions(POS_KEEP);
            } catch (Throwable ignored) {
            }
        }, "bw-store").start();
    }

    /** 设置页/缓存页点"立即整理"时的入口，返回释放字节数。 */
    public static long trimNow(Context c) {
        long freed = trimImages(c) + trimPlay(c) + trimTemp(c);
        Prefs.prunePositions(POS_KEEP);
        return freed;
    }

    public static String summary(Context c) {
        return "图片 ≤ " + CacheClean.text(IMG_CAP) + " · 播放缓存 ≤ " + CacheClean.text(PLAY_CAP)
                + " · 进度记忆 " + POS_KEEP + " 条";
    }

    public static long trimImages(Context c) {
        return trim(c.getCacheDir(), IMG_CAP, new FileFilter() {
            @Override
            public boolean accept(File f) {
                return f.getName().startsWith("i_");
            }
        });
    }

    public static long trimPlay(Context c) {
        return trim(c.getCacheDir(), PLAY_CAP, new FileFilter() {
            @Override
            public boolean accept(File f) {
                return f.getName().startsWith("v_") && f.getName().endsWith(".mp4");
            }
        });
    }

    /** 接口缓存临时文件：超过 7 天的一律清。 */
    public static long trimTemp(Context c) {
        File dir = c.getCacheDir();
        if (dir == null) return 0;
        long line = System.currentTimeMillis() - TEMP_DAYS * 24L * 3600 * 1000;
        long freed = 0;
        File[] fs = dir.listFiles();
        if (fs == null) return 0;
        for (File f : fs) {
            if (!f.isFile()) continue;
            String n = f.getName();
            if (n.startsWith("i_") || n.startsWith("v_")) continue;
            if (f.lastModified() < line) {
                long len = f.length();
                if (f.delete()) freed += len;
            }
        }
        return freed;
    }

    private static long trim(File dir, long cap, FileFilter filter) {
        if (dir == null) return 0;
        File[] fs = dir.listFiles();
        if (fs == null) return 0;
        List<File> files = new ArrayList<>();
        long total = 0;
        for (File f : fs) {
            if (f.isFile() && filter.accept(f)) {
                files.add(f);
                total += f.length();
            }
        }
        if (total <= cap) return 0;
        Collections.sort(files, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
        long over = total - cap * 7 / 10;
        long freed = 0;
        for (File f : files) {
            if (freed >= over) break;
            long len = f.length();
            if (f.delete()) freed += len;
        }
        return freed;
    }

    interface FileFilter {
        boolean accept(File f);
    }
}
