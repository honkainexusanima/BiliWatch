package com.bili.watch;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

/** YouTube 视频元数据：只走官方 oEmbed API，不复制一套详情页，交给现有 VideoDetailActivity 渲染。 */
public final class YoutubeMeta {
    private YoutubeMeta() {}

    public static Models.Detail detail(String id) throws IOException {
        String api = "https://www.youtube.com/oembed?format=json&url="
                + URLEncoder.encode("https://www.youtube.com/watch?v=" + id, "UTF-8");
        HttpURLConnection c = (HttpURLConnection) new URL(api).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36");
        c.setRequestProperty("Accept", "application/json");
        try {
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("YouTube 返回 " + code);
            String text = read(c.getInputStream());
            JSONObject o;
            try {
                o = new JSONObject(text);
            } catch (Throwable e) {
                throw new IOException("YouTube 返回格式异常");
            }
            Models.Detail d = new Models.Detail();
            d.base.bvid = id;
            d.base.title = o.optString("title", "YouTube 视频");
            d.base.owner = o.optString("author_name", "YouTube");
            String cover = o.optString("thumbnail_url", "");
            if (cover.startsWith("//")) cover = "https:" + cover;
            d.base.cover = cover;
            d.base.desc = "来自 YouTube；播放、评论与订阅在对应页面完成。";
            d.base.pubdate = 0;
            d.base.duration = 0;
            d.base.view = 0;
            d.base.like = 0;
            d.reply = 0;
            d.coin = 0;
            d.fav = 0;
            d.share = 0;
            d.interactive = false;
            d.tname = "YouTube";
            return d;
        } finally {
            c.disconnect();
        }
    }

    private static String read(InputStream in) throws IOException {
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) sb.append(line);
        r.close();
        return sb.toString();
    }
}
