package com.bili.watch.youtube;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 把 InnerTube 的渲染树拍平成列表。
 * <p>
 * YouTube 同一份数据在网页 / 移动 / TV 客户端里叫法不同（videoRenderer、gridVideoRenderer、
 * compactVideoRenderer、reelItemRenderer……），这里用「命中即收、包裹层下钻」的方式统一处理，
 * 不依赖具体的 contents[0].itemSectionRenderer[3] 之类易变路径。
 */
final class YtFeed {
    final List<YtItem> items = new ArrayList<>();
    String cont;

    static YtFeed of(JSONObject resp) {
        YtFeed f = new YtFeed();
        if (resp == null) return f;
        f.scan(resp);
        return f;
    }

    /** 只看某个键底下的内容（例如详情页的 related、评论区的 continuationItems）。 */
    static YtFeed under(JSONObject resp, String key) {
        YtFeed f = new YtFeed();
        if (resp == null) return f;
        Object sub = resp;
        JSONObject found = Yt.find(resp, key);
        if (found != null) sub = found;
        f.scan(sub);
        return f;
    }

    static YtFeed ofArray(JSONArray arr) {
        YtFeed f = new YtFeed();
        f.scan(arr);
        f.cont = null;
        return f;
    }

    void scan(Object node) {
        if (node == null) return;
        if (node instanceof JSONArray) {
            JSONArray a = (JSONArray) node;
            for (int i = 0; i < a.length(); i++) scan(a.opt(i));
            return;
        }
        if (!(node instanceof JSONObject)) return;
        JSONObject o = (JSONObject) node;

        if (o.has("videoRenderer")) {
            addVideo(o.optJSONObject("videoRenderer"));
            return;
        }
        if (o.has("gridVideoRenderer")) {
            addVideo(o.optJSONObject("gridVideoRenderer"));
            return;
        }
        if (o.has("compactVideoRenderer")) {
            addVideo(o.optJSONObject("compactVideoRenderer"));
            return;
        }
        if (o.has("videoWithContextRenderer")) {
            addVideo(o.optJSONObject("videoWithContextRenderer"));
            return;
        }
        if (o.has("reelItemRenderer")) {
            addReel(o.optJSONObject("reelItemRenderer"));
            return;
        }
        if (o.has("playlistRenderer")) {
            addPlaylist(o.optJSONObject("playlistRenderer"));
            return;
        }
        if (o.has("gridPlaylistRenderer")) {
            addPlaylist(o.optJSONObject("gridPlaylistRenderer"));
            return;
        }
        if (o.has("channelRenderer")) {
            addChannel(o.optJSONObject("channelRenderer"));
            return;
        }
        if (o.has("gridChannelRenderer")) {
            addChannel(o.optJSONObject("gridChannelRenderer"));
            return;
        }
        if (o.has("commentThreadRenderer")) {
            addCommentThread(o.optJSONObject("commentThreadRenderer"));
            return;
        }
        if (o.has("continuationItemRenderer")) {
            JSONObject c = o.optJSONObject("continuationItemRenderer");
            String t = token(c);
            if (t != null) cont = t;
            return;
        }
        // 包裹层：richItemRenderer / itemSectionRenderer / shelfRenderer / gridRenderer ...
        java.util.Iterator<String> it = o.keys();
        while (it.hasNext()) {
            Object v = o.opt(it.next());
            if (v instanceof JSONObject || v instanceof JSONArray) scan(v);
        }
    }

    static String token(JSONObject continuationItem) {
        if (continuationItem == null) return null;
        JSONObject cmd = Yt.find(continuationItem, "continuationCommand");
        if (cmd == null) return null;
        String t = cmd.optString("token", "");
        return t.isEmpty() ? null : t;
    }

    private void addVideo(JSONObject v) {
        if (v == null) return;
        String id = v.optString("videoId", "");
        if (id.isEmpty()) return;
        YtItem it = new YtItem();
        it.type = YtItem.VIDEO;
        it.id = id;
        it.title = Yt.txt(v, "title");
        if (it.title.isEmpty()) it.title = Yt.txt(v, "headline");
        it.dur = Yt.txt(v, "lengthText");
        if (it.dur.isEmpty()) {
            long s = v.optLong("lengthSeconds", 0);
            if (s > 0) it.dur = mmss(s);
        }
        it.sub = Yt.txt(v, "shortViewCountText");
        if (it.sub.isEmpty()) it.sub = Yt.txt(v, "viewCountText");
        String pub = Yt.txt(v, "publishedTimeText");
        String owner = Yt.txt(v, "shortBylineText");
        if (owner.isEmpty()) owner = Yt.txt(v, "longBylineText");
        if (owner.isEmpty()) owner = Yt.txt(v, "ownerText");
        StringBuilder sb = new StringBuilder();
        if (!owner.isEmpty()) sb.append(owner);
        if (!pub.isEmpty()) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(pub);
        }
        if (it.sub.isEmpty() && sb.length() > 0) {
            it.sub = sb.toString();
        } else if (!sb.toString().isEmpty()) {
            it.sub = it.sub + " · " + sb;
        }
        it.thumb = thumb(v);
        items.add(it);
    }

    private void addReel(JSONObject v) {
        if (v == null) return;
        String id = v.optString("videoId", "");
        if (id.isEmpty()) return;
        YtItem it = new YtItem();
        it.type = YtItem.VIDEO;
        it.id = id;
        it.title = Yt.txt(v, "headline");
        it.sub = "Shorts";
        it.thumb = thumb(v);
        items.add(it);
    }

    private void addPlaylist(JSONObject v) {
        if (v == null) return;
        String id = v.optString("playlistId", "");
        if (id.isEmpty()) return;
        YtItem it = new YtItem();
        it.type = YtItem.PLAYLIST;
        it.id = id;
        it.title = Yt.txt(v, "title");
        String n = Yt.txt(v, "videoCountText");
        if (n.isEmpty()) n = Yt.txt(v, "videoCountShortText");
        it.sub = n.isEmpty() ? "播放列表" : ("播放列表 · " + n);
        it.thumb = thumb(v);
        items.add(it);
    }

    private void addChannel(JSONObject v) {
        if (v == null) return;
        String id = v.optString("channelId", "");
        if (id.isEmpty()) return;
        YtItem it = new YtItem();
        it.type = YtItem.CHANNEL;
        it.id = id;
        it.title = Yt.txt(v, "title");
        it.sub = Yt.txt(v, "subscriberCountText");
        if (it.sub.isEmpty()) it.sub = Yt.txt(v, "videoCountText");
        it.thumb = thumb(v);
        items.add(it);
    }

    private void addCommentThread(JSONObject t) {
        if (t == null) return;
        JSONObject c = t.optJSONObject("comment");
        JSONObject cr = c == null ? null : c.optJSONObject("commentRenderer");
        YtItem it = new YtItem();
        it.type = YtItem.COMMENT;
        if (cr != null) {
            it.author = Yt.txt(cr, "authorText");
            it.text = Yt.txt(cr, "contentText");
            it.sub = Yt.txt(cr, "publishedTimeText");
            String lk = Yt.txt(cr, "voteCount");
            it.likes = num(lk);
            it.thumb = thumb(cr);
            items.add(it);
            return;
        }
        // 新版网页/移动：commentViewModel → commentEntityPayload
        JSONObject payload = Yt.find(t, "commentEntityPayload");
        if (payload != null) {
            JSONObject prop = payload.optJSONObject("properties");
            if (prop != null) {
                String body = Yt.txt(prop, "content");
                if (body.isEmpty()) body = Yt.txt(prop, "body");
                it.text = body;
                String a11y = Yt.txt(prop, "authorButtonA11y");
                it.author = a11y.replace("Comment by ", "").replace("的评论", "").trim();
                it.sub = Yt.txt(prop, "publishedTime");
            }
            JSONObject author = payload.optJSONObject("author");
            if (author != null) it.thumb = author.optString("avatarThumbnailUrl", "");
            JSONObject tb = payload.optJSONObject("toolbar");
            if (tb != null) {
                it.likes = num(Yt.txt(tb, "likeCountNotliked"));
                if (it.likes == 0) it.likes = num(Yt.txt(tb, "likeCountLiked"));
            }
            if (!it.text.isEmpty()) items.add(it);
        }
    }

    static int num(String s) {
        if (s == null) return 0;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') sb.append(c);
        }
        if (sb.length() == 0) return 0;
        try {
            return Integer.parseInt(sb.toString());
        } catch (Throwable t) {
            return 0;
        }
    }

    static String thumb(JSONObject v) {
        JSONObject t = v.optJSONObject("thumbnail");
        if (t == null) t = v.optJSONObject("thumbnailOverlays");
        String url = pick(t);
        if (url.isEmpty()) {
            JSONObject ch = v.optJSONObject("channelThumbnail");
            url = pick(ch);
        }
        if (url.startsWith("//")) url = "https:" + url;
        return url;
    }

    private static String pick(JSONObject holder) {
        if (holder == null) return "";
        JSONArray arr = holder.optJSONArray("thumbnails");
        if (arr == null) return "";
        String best = "";
        int bestW = -1;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            int w = o.optInt("width", 0);
            String u = o.optString("url", "");
            if (!u.isEmpty() && w >= bestW) {
                bestW = w;
                best = u;
            }
        }
        if (best.isEmpty()) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String u = o.optString("url", "");
                if (!u.isEmpty()) best = u;
            }
        }
        return best;
    }

    static String mmss(long s) {
        if (s <= 0) return "";
        long h = s / 3600, m = (s % 3600) / 60, sec = s % 60;
        if (h > 0) return String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, sec);
        return String.format(java.util.Locale.US, "%d:%02d", m, sec);
    }
}
