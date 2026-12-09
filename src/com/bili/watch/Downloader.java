package com.bili.watch;

import android.app.Activity;
import android.content.Context;

import java.io.File;
import java.io.IOException;

/**
 * 离线下载统一入口：取流 → 落 .part → 校验改名 → 成品放 downloads/。
 * 文件名沿用「标题_aid_清晰度.mp4」，缓存页据此列表与播放。
 */
public final class Downloader {

    public interface Cb {
        /** 进度 0–100，回调在主线程。 */
        void progress(int pct);

        void done(File file, String qualityName, long size);

        void fail(String msg);
    }

    private Downloader() {}

    public static File dir(Context c) {
        File base = c.getExternalFilesDir(null);
        if (base == null) base = c.getFilesDir();
        File dir = new File(base, "downloads");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    /** 已下载的同 aid 同清晰度文件，没有则 null。 */
    public static File existing(Context c, long aid, String qualityName) {
        File dir = dir(c);
        File[] fs = dir.listFiles();
        if (fs == null) return null;
        for (File f : fs) {
            String n = f.getName();
            if (n.endsWith(".mp4") && n.contains("_" + aid + "_" + qualityName)) return f;
        }
        return null;
    }

    public static void start(final Activity a, final long aid, final long cid,
                             final int qn, final String title, final Cb cb) {
        Ui.bg(() -> {
            Models.PlayInfo pi;
            try {
                pi = BiliApi.play(aid, cid, qn);
            } catch (Throwable t) {
                String m = t.getMessage();
                Ui.ui(() -> cb.fail(m == null || m.isEmpty() ? "取流失败" : m));
                return;
            }
            final Models.PlayInfo got = pi;
            File dir = dir(a);
            String name = (title == null ? "" : title).replaceAll("[\\/:*?\"<>|]", "_");
            if (name.isEmpty()) name = "视频" + aid;
            if (name.length() > 32) name = name.substring(0, 32);
            final File out = new File(dir, name + "_" + aid + "_" + got.qualityName() + ".mp4");
            if (out.isFile() && out.length() > 1024) {
                Ui.ui(() -> cb.done(out, got.qualityName(), out.length()));
                return;
            }
            final File part = new File(dir, out.getName() + ".part");
            final int[] last = {-1};
            try {
                long size = StreamServer.download(safe(got.url), part, (done, total) -> {
                    if (total <= 0) return;
                    int pct = (int) (done * 100 / total);
                    if (pct / 10 == last[0]) return;
                    last[0] = pct / 10;
                    final int p = pct;
                    Ui.ui(() -> cb.progress(p));
                });
                if (!part.renameTo(out)) throw new IOException("写不进 " + out.getName());
                final long sz = size;
                Ui.ui(() -> cb.done(out, got.qualityName(), sz));
            } catch (Throwable t) {
                if (part.exists()) part.delete();
                if (out.exists() && out.length() < 1024) out.delete();
                String m = t.getMessage();
                Ui.ui(() -> cb.fail(m == null || m.isEmpty() ? "下载中断" : m));
            }
        });
    }

    private static String safe(String url) {
        if (url == null) return "";
        if (url.startsWith("//")) return "https:" + url;
        return url;
    }
}
