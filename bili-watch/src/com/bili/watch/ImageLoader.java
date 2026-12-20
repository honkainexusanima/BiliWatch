package com.bili.watch;

import android.content.ComponentCallbacks2;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 图片加载：内存 + 磁盘缓存，按目标宽度降采样，适配手表小内存。 */
public final class ImageLoader {
    private static final int MEM_LIMIT;
    private static final LruCache<String, Bitmap> MEM;

    static {
        long heap = Runtime.getRuntime().maxMemory();
        MEM_LIMIT = (int) Math.max(1536L * 1024, Math.min(2560L * 1024, heap / 32));
        MEM = new LruCache<String, Bitmap>(MEM_LIMIT) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount();
            }
        };
    }

    private static final ExecutorService POOL = Executors.newFixedThreadPool(2);
    private static int writes;

    private ImageLoader() {}

    /** 进播放页前清掉图片缓存，把内存让给解码器。 */
    public static void clear() {
        MEM.evictAll();
    }

    /** 系统内存紧张时释放缓存，图片下次按需重载。 */
    public static void trimLater() {
        App app = App.get();
        if (app == null) return;
        app.registerComponentCallbacks(new ComponentCallbacks2() {
            @Override
            public void onTrimMemory(int level) {
                if (level >= 5) MEM.evictAll();
            }

            @Override
            public void onLowMemory() {
                MEM.evictAll();
            }

            @Override
            public void onConfigurationChanged(android.content.res.Configuration newConfig) {
            }
        });
    }

    public static void load(String url, ImageView iv, int targetPx) {
        if (iv == null) return;
        if (url == null || url.isEmpty()) {
            iv.setImageDrawable(null);
            return;
        }
        if (url.startsWith("//")) url = "https:" + url;
        final int px = Math.max(1, targetPx);
        final String key = url + "#" + px;
        Bitmap cached = MEM.get(key);
        if (cached != null && !cached.isRecycled()) {
            iv.setImageBitmap(cached);
            return;
        }
        iv.setImageDrawable(null);
        iv.setTag(key);
        final String u = url;
        POOL.execute(() -> {
            Bitmap bmp = loadBitmap(u, px);
            if (bmp != null) {
                MEM.put(key, bmp);
                final Bitmap b = bmp;
                Ui.ui(() -> {
                    if (key.equals(iv.getTag())) iv.setImageBitmap(b);
                });
            }
        });
    }

    private static Bitmap loadBitmap(String url, int target) {
        File raw = null;
        File jpg = null;
        try {
            File dir = App.get().getCacheDir();
            File cache = new File(dir, "i_" + Net.md5(url) + "_" + target);
            if (cache.isFile()) {
                Bitmap b = decode(cache, target);
                if (b != null) return b;
                cache.delete();
            }
            raw = File.createTempFile("img-", ".raw", dir);
            downloadTo(url, raw);
            if (raw.length() <= 0) return null;
            Bitmap b = decode(raw, target);
            if (b == null) return null;
            jpg = File.createTempFile("img-", ".jpg", dir);
            FileOutputStream fos = new FileOutputStream(jpg);
            b.compress(Bitmap.CompressFormat.JPEG, 80, fos);
            fos.close();
            if (cache.exists()) cache.delete();
            jpg.renameTo(cache);
            if (++writes % 60 == 0) {
                Context app = App.get();
                if (app != null) POOL.execute(() -> Store.trimImages(app));
            }
            return b;
        } catch (Throwable t) {
            return null;
        } finally {
            if (raw != null) raw.delete();
            if (jpg != null) jpg.delete();
        }
    }

    private static Bitmap decode(File file, int target) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
        int sample = 1;
        int w = bounds.outWidth <= 0 ? target : bounds.outWidth;
        while (w / sample > target * 2 && sample < 8) sample *= 2;

        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        return BitmapFactory.decodeFile(file.getAbsolutePath(), o);
    }

    private static void downloadTo(String url, File out) throws IOException {
        if (url.startsWith("/") || url.startsWith("file:")) {
            String path = url.startsWith("file:") ? url.replaceFirst("file://", "").replaceFirst("file:", "") : url;
            java.io.File src = new java.io.File(path);
            java.io.FileInputStream in = new java.io.FileInputStream(src);
            java.io.FileOutputStream fo = new java.io.FileOutputStream(out);
            try {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) fo.write(buf, 0, n);
                fo.flush();
            } finally {
                try { fo.close(); } catch (IOException ignored) {}
                try { in.close(); } catch (IOException ignored) {}
            }
            return;
        }
        HttpURLConnection conn = null;
        InputStream is = null;
        FileOutputStream fos = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(9000);
            conn.setReadTimeout(18000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", Net.ua());
            conn.setRequestProperty("Referer", Net.WEB);
            conn.setRequestProperty("Accept-Encoding", "identity");
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) throw new IOException("图片 HTTP " + code);
            is = conn.getInputStream();
            fos = new FileOutputStream(out);
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) fos.write(buf, 0, n);
            fos.flush();
        } finally {
            if (fos != null) try { fos.close(); } catch (IOException ignored) {}
            if (is != null) try { is.close(); } catch (IOException ignored) {}
            if (conn != null) conn.disconnect();
        }
    }
}
