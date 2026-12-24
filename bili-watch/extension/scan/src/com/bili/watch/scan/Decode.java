package com.bili.watch.scan;

import android.graphics.Bitmap;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.GlobalHistogramBinarizer;
import com.google.zxing.common.HybridBinarizer;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 解码内核：一条码走「全帧 → 中央裁剪 → 反色」三档，每第三帧放开全码制。
 * 只认 QR 的旧实现在小码、贴太近、屏幕上反色码、手抖这些场景经常死活认不出。
 */
final class Decode {
    private static final List<BarcodeFormat> QR_ONLY = new ArrayList<>();
    private static final List<BarcodeFormat> ALL = new ArrayList<>();
    private static int frame;

    static {
        QR_ONLY.add(BarcodeFormat.QR_CODE);
        ALL.add(BarcodeFormat.QR_CODE);
        ALL.add(BarcodeFormat.DATA_MATRIX);
        ALL.add(BarcodeFormat.AZTEC);
        ALL.add(BarcodeFormat.PDF_417);
        ALL.add(BarcodeFormat.CODE_128);
        ALL.add(BarcodeFormat.CODE_39);
        ALL.add(BarcodeFormat.CODE_93);
        ALL.add(BarcodeFormat.CODABAR);
        ALL.add(BarcodeFormat.EAN_13);
        ALL.add(BarcodeFormat.EAN_8);
        ALL.add(BarcodeFormat.UPC_A);
        ALL.add(BarcodeFormat.UPC_E);
        ALL.add(BarcodeFormat.ITF);
        ALL.add(BarcodeFormat.RSS_14);
    }

    private Decode() {}

    private static Map<DecodeHintType, Object> hints(boolean all) {
        Map<DecodeHintType, Object> h = new EnumMap<>(DecodeHintType.class);
        h.put(DecodeHintType.POSSIBLE_FORMATS, all ? ALL : QR_ONLY);
        h.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        h.put(DecodeHintType.CHARACTER_SET, "UTF-8");
        return h;
    }

    /** 相机 NV21 帧；frame 用来让全码制扫描隔几帧跑一次，别拖慢预览。 */
    static String yuv(byte[] data, int w, int h) {
        if (data == null || w <= 0 || h <= 0) return null;
        final boolean all = (frame++ % 3 == 0);
        String r = planar(data, w, h, 0, 0, w, h, false, all);
        if (r != null) return r;
        int cw = (int) (w * 0.66f), ch = (int) (h * 0.66f);
        int left = (w - cw) / 2, top = (h - ch) / 2;
        r = planar(data, w, h, left, top, cw, ch, false, all);
        if (r != null) return r;
        r = planar(data, w, h, left, top, cw, ch, true, all);
        if (r != null) return r;
        return planar(data, w, h, 0, 0, w, h, true, all);
    }

    private static String planar(byte[] data, int w, int h, int left, int top, int cw, int ch,
                                 boolean invert, boolean all) {
        try {
            com.google.zxing.LuminanceSource src = new PlanarYUVLuminanceSource(
                    data, w, h, left, top, cw, ch, false);
            if (invert) src = src.invert();
            String s = decode(new BinaryBitmap(new HybridBinarizer(src)), all);
            if (s != null) return s;
            return decode(new BinaryBitmap(new GlobalHistogramBinarizer(src)), all);
        } catch (Throwable t) {
            return null;
        }
    }

    private static String decode(BinaryBitmap bb, boolean all) {
        try {
            Result r = new MultiFormatReader().decode(bb, hints(all));
            String t = r == null ? null : r.getText();
            return t == null || t.trim().isEmpty() ? null : t;
        } catch (Throwable t) {
            return null;
        }
    }

    /** 静态图片：两种二值化 × 四个方向 × 正反色，截图/照片都能捞回来。 */
    static String bitmap(Bitmap bmp) {
        if (bmp == null) return null;
        int w = bmp.getWidth(), h = bmp.getHeight();
        if (w <= 0 || h <= 0) return null;
        int[] px = new int[w * h];
        try {
            bmp.getPixels(px, 0, w, 0, 0, w, h);
        } catch (Throwable t) {
            return null;
        }
        com.google.zxing.LuminanceSource base = new RGBLuminanceSource(w, h, px);
        String s = decode(new BinaryBitmap(new HybridBinarizer(base)), true);
        if (s != null) return s;
        s = decode(new BinaryBitmap(new GlobalHistogramBinarizer(base)), true);
        if (s != null) return s;
        s = decode(new BinaryBitmap(new HybridBinarizer(base.invert())), true);
        if (s != null) return s;
        int cw = (int) (w * 0.7f), ch = (int) (h * 0.7f);
        try {
            com.google.zxing.LuminanceSource mid = new RGBLuminanceSource(cw, ch, crop(px, w, h,
                    (w - cw) / 2, (h - ch) / 2, cw, ch));
            s = decode(new BinaryBitmap(new HybridBinarizer(mid)), true);
            if (s != null) return s;
        } catch (Throwable ignored) {
        }
        // 竖着扫的截图/横躺的照片：转 90/270 再试
        for (int deg : new int[]{90, 270, 180}) {
            Bitmap r0 = null;
            try {
                android.graphics.Matrix m = new android.graphics.Matrix();
                m.postRotate(deg);
                r0 = Bitmap.createBitmap(bmp, 0, 0, w, h, m, false);
                int rw = r0.getWidth(), rh = r0.getHeight();
                int[] rp = new int[rw * rh];
                r0.getPixels(rp, 0, rw, 0, 0, rw, rh);
                com.google.zxing.LuminanceSource rs = new RGBLuminanceSource(rw, rh, rp);
                s = decode(new BinaryBitmap(new HybridBinarizer(rs)), true);
                if (s != null) return s;
            } catch (Throwable ignored) {
            } finally {
                if (r0 != null && r0 != bmp) r0.recycle();
            }
        }
        return null;
    }

    private static int[] crop(int[] px, int w, int h, int left, int top, int cw, int ch) {
        int[] out = new int[cw * ch];
        for (int y = 0; y < ch; y++) {
            int sy = y + top;
            if (sy < 0 || sy >= h) continue;
            System.arraycopy(px, sy * w + left, out, y * cw, cw);
        }
        return out;
    }
}
