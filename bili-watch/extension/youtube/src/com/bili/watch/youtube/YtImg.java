package com.bili.watch.youtube;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 极简缩略图加载：内存 LRU + 磁盘缓存 + 受限并发，避免列表滚动时抖动。 */
final class YtImg {
    private static final ExecutorService POOL = Executors.newFixedThreadPool(4);
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> MEM = new LruCache<String, Bitmap>(6 * 1024 * 1024) {
        @Override
        protected int sizeOf(String k, Bitmap v) {
            return v.getByteCount();
        }
    };
    private static File dir;

    private YtImg() {
    }

    static void init(File cacheDir) {
        dir = new File(cacheDir, "ytimg");
        if (!dir.exists()) dir.mkdirs();
    }

    static void clear() {
        MEM.evictAll();
        try {
            File[] fs = dir == null ? null : dir.listFiles();
            if (fs != null) for (File f : fs) f.delete();
        } catch (Throwable ignored) {
        }
    }

    static void load(final ImageView v, final String url, final int w, final int h) {
        if (v == null) return;
        if (url == null || url.isEmpty()) {
            v.setImageDrawable(null);
            v.setTag(null);
            return;
        }
        v.setTag(url);
        Bitmap b = MEM.get(url);
        if (b != null) {
            v.setImageBitmap(b);
            return;
        }
        v.setImageDrawable(null);
        POOL.execute(() -> {
            Bitmap bm = fromDisk(url, w, h);
            if (bm == null) bm = fetch(url, w, h);
            final Bitmap got = bm;
            if (got != null) {
                MEM.put(url, got);
                UI.post(() -> {
                    if (url.equals(String.valueOf(v.getTag()))) v.setImageBitmap(got);
                });
            }
        });
    }

    private static File file(String url) {
        if (dir == null) return null;
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] d = md.digest(url.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte x : d) sb.append(String.format(Locale.US, "%02x", x));
            return new File(dir, sb.toString());
        } catch (Throwable t) {
            return null;
        }
    }

    private static Bitmap fromDisk(String url, int w, int h) {
        File f = file(url);
        if (f == null || !f.exists()) return null;
        try {
            return decode(f, w, h);
        } catch (Throwable t) {
            return null;
        }
    }

    private static Bitmap fetch(String url, int w, int h) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(10000);
            c.setRequestProperty("User-Agent", Yt.WEB.ua);
            c.setRequestProperty("Accept", "image/*");
            if (c.getResponseCode() != 200) return null;
            InputStream in = c.getInputStream();
            Bitmap b = BitmapFactory.decodeStream(in);
            try {
                in.close();
            } catch (Throwable ignored) {
            }
            if (b == null) return null;
            Bitmap small = b;
            int maxW = Math.max(w * 2, 160);
            if (b.getWidth() > maxW) {
                float r = maxW / (float) b.getWidth();
                small = Bitmap.createScaledBitmap(b, maxW, Math.max(1, (int) (b.getHeight() * r)), true);
            }
            File f = file(url);
            if (f != null) {
                try {
                    FileOutputStream fo = new FileOutputStream(f);
                    small.compress(Bitmap.CompressFormat.JPEG, 82, fo);
                    fo.close();
                } catch (Throwable ignored) {
                }
            }
            return small;
        } catch (Throwable t) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static Bitmap decode(File f, int w, int h) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        int target = Math.max(1, Math.max(w, h) * 2);
        int sample = 1;
        while (o.outWidth / (sample * 2) >= target) sample *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = sample;
        return BitmapFactory.decodeFile(f.getPath(), o2);
    }
}
