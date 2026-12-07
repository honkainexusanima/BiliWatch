package com.bili.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.net.Uri;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** 图片上传、动图/静图显示。 */
public final class Media {
    public static final String UPLOAD = "https://api.bilibili.com/x/dynamic/feed/draw/upload_bfs";

    public static byte[] readBytes(Context c, Uri uri, int max) throws IOException {
        InputStream is = c.getContentResolver().openInputStream(uri);
        if (is == null) throw new IOException("打不开文件");
        try {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > max) throw new IOException("图片太大（上限 8MB）");
            }
            return out.toByteArray();
        } finally {
            try {
                is.close();
            } catch (Throwable ignored) {
            }
        }
    }

    public static String mimeOf(String name, String url) {
        String s = (name == null ? "" : name) + " " + (url == null ? "" : url);
        s = s.toLowerCase();
        if (s.contains(".gif")) return "image/gif";
        if (s.contains(".webp")) return "image/webp";
        if (s.contains(".png")) return "image/png";
        return "image/jpeg";
    }

    /** 上传一张图片到 B 站图床（动态/评论/私信共用）。 */
    public static JSONObject upload(Activity a, Uri uri, String fileName) throws IOException {
        byte[] data = readBytes(a, uri, 8 * 1024 * 1024);
        if (data.length < 64) throw new IOException("图片为空");
        String name = fileName == null || fileName.isEmpty()
                ? "img_" + System.currentTimeMillis() + (mimeOf(null, uri.toString()).equals("image/gif") ? ".gif" : ".png")
                : fileName;
        Map<String, String> fields = new HashMap<>();
        fields.put("biz", "new_dyn");
        fields.put("category", "daily");
        fields.put("csrf", Prefs.get("bili_jct"));
        String url = UPLOAD + "?csrf=" + Net.enc(Prefs.get("bili_jct"));
        JSONObject r = Net.postMultipart(url, fields, "file_up", name, data, mimeOf(name, uri.toString()));
        JSONObject d = r.optJSONObject("data");
        if (d == null) throw new IOException("上传返回为空");
        if (d.optString("image_url", d.optString("url", "")).isEmpty()) {
            throw new IOException("上传没有拿到图片地址");
        }
        return d;
    }

    public static String picUrl(JSONObject d) {
        return d.optString("image_url", d.optString("url", d.optString("img_src", "")));
    }

    /** 转成动态 pics 元素。 */
    public static JSONObject dynamicPic(JSONObject d) {
        try {
            return new JSONObject()
                    .put("img_src", picUrl(d))
                    .put("img_width", d.optInt("image_width", d.optInt("width", 0)))
                    .put("img_height", d.optInt("image_height", d.optInt("height", 0)))
                    .put("img_size", d.optLong("image_size", d.optLong("size", 0)));
        } catch (Throwable t) {
            return new JSONObject();
        }
    }

    /** 转成评论 pictures 元素。 */
    public static JSONObject commentPic(JSONObject d) {
        try {
            return new JSONObject()
                    .put("img_src", picUrl(d))
                    .put("img_width", d.optInt("image_width", d.optInt("width", 0)))
                    .put("img_height", d.optInt("image_height", d.optInt("height", 0)));
        } catch (Throwable t) {
            return new JSONObject();
        }
    }

    /** 转成私信图片 content。 */
    public static String chatPicContent(JSONObject d) {
        try {
            return new JSONObject()
                    .put("url", picUrl(d))
                    .put("width", d.optInt("image_width", d.optInt("width", 0)))
                    .put("height", d.optInt("image_height", d.optInt("height", 0)))
                    .toString();
        } catch (Throwable t) {
            return "{}";
        }
    }

    public static boolean isGif(String url) {
        return url != null && url.toLowerCase().contains(".gif");
    }

    /** 静图/动图都能显示的视图。 */
    public static android.view.View imageView(Context c, String url, int w, int h) {
        FrameLayout box = new FrameLayout(c);
        box.setBackground(Ui.round(0x22000000, 6, c));
        if (isGif(url)) {
            GifView gif = new GifView(c);
            gif.setLayoutParams(new FrameLayout.LayoutParams(w, h));
            gif.load(url);
            box.addView(gif);
        } else {
            ImageView iv = new ImageView(c);
            iv.setLayoutParams(new FrameLayout.LayoutParams(w, h));
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            ImageLoader.load(url, iv, Math.max(w, h));
            box.addView(iv);
        }
        box.setLayoutParams(new LinearLayout.LayoutParams(w, h));
        return box;
    }

    public static void showImage(Activity a, String url) {
        if (url == null || url.isEmpty()) {
            Ui.toast(a, "图片地址为空");
            return;
        }
        int w = Ui.availWidth(a) - Ui.dp(a, 18);
        int h = w * 3 / 4;
        FrameLayout wrap = new FrameLayout(a);
        wrap.setPadding(Ui.dp(a, 6), Ui.dp(a, 6), Ui.dp(a, 6), Ui.dp(a, 6));
        android.view.View v = imageView(a, url, w, h);
        wrap.addView(v, new FrameLayout.LayoutParams(w, h, Gravity.CENTER));
        new AlertDialog.Builder(a).setView(wrap).setPositiveButton("关闭", null).show();
    }
}
