package com.bili.watch.youtube;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 详情页（/youtubei/v1/next）里与手表有关的那几块数据。 */
final class YtDetail {
    String title = "";
    String views = "";
    String date = "";
    String desc = "";
    String owner = "";
    String channelId = "";
    String ownerSub = "";
    String likeCount = "";
    boolean subscribed;
    String commentsToken;
    String commentsCount = "";
    String createCommentParams;
    String relatedTitle = "相关视频";
    YtFeed related = new YtFeed();

    static YtDetail of(JSONObject resp) {
        YtDetail d = new YtDetail();
        if (resp == null) return d;
        JSONObject prim = Yt.find(resp, "videoPrimaryInfoRenderer");
        if (prim != null) {
            d.title = Yt.txt(prim, "title");
            d.date = Yt.txt(prim, "dateText");
            if (d.date.isEmpty()) d.date = Yt.txt(prim, "relativeDateText");
            JSONObject vc = Yt.find(prim, "videoViewCountRenderer");
            if (vc != null) d.views = Yt.txt(vc, "viewCount");
            if (d.views.isEmpty()) d.views = Yt.txt(prim, "viewCount");
            List<String> lk = new ArrayList<>();
            Yt.findAll(prim, "likeCountNotliked", lk);
            if (lk.isEmpty()) Yt.findAll(prim, "likeCountLiked", lk);
            if (!lk.isEmpty()) d.likeCount = lk.get(0);
        }
        JSONObject sec = Yt.find(resp, "videoSecondaryInfoRenderer");
        if (sec != null) {
            JSONObject ad = sec.optJSONObject("attributedDescription");
            if (ad != null) d.desc = ad.optString("content", "");
            if (d.desc.isEmpty()) d.desc = Yt.txt(sec, "description");
            JSONObject own = Yt.find(sec, "videoOwnerRenderer");
            if (own != null) {
                d.owner = Yt.txt(own, "title");
                d.ownerSub = Yt.txt(own, "subscriberCountText");
                JSONObject nav = own.optJSONObject("navigationEndpoint");
                if (nav != null) {
                    JSONObject be = Yt.find(nav, "browseEndpoint");
                    if (be != null) d.channelId = be.optString("browseId", "");
                }
            }
            JSONObject sb = Yt.find(sec, "subscribeButtonRenderer");
            if (sb != null) d.subscribed = sb.optBoolean("subscribed", false);
        }
        JSONObject chead = Yt.find(resp, "commentsHeaderRenderer");
        if (chead != null) {
            d.commentsCount = Yt.txt(chead, "countText");
            String p = chead.optString("createCommentParams", "");
            if (p.isEmpty()) {
                JSONObject cc = Yt.find(chead, "createCommentEndpoint");
                if (cc != null) p = cc.optString("createCommentParams", "");
            }
            d.createCommentParams = p.isEmpty() ? null : p;
        }
        d.commentsToken = commentToken(resp);
        // 相关视频：单独取 secondaryResults 子树，避免把侧栏播放列表混进来
        JSONObject secResults = Yt.find(resp, "secondaryResults");
        if (secResults != null) d.related = YtFeed.of(secResults);
        // 移动版布局没有 secondaryResults，退化为全量扫描（会稍微混入侧栏条目，但总比空着强）
        if (d.related.items.isEmpty()) d.related = YtFeed.of(resp);
        return d;
    }

    /** 评论区分页 token：优先 comment-item-section，其次 engagementPanel。 */
    static String commentToken(JSONObject resp) {
        JSONObject section = findCommentSection(resp);
        if (section != null) {
            YtFeed f = YtFeed.of(section);
            if (f.cont != null) return f.cont;
        }
        return null;
    }

    private static JSONObject findCommentSection(Object node) {
        if (node instanceof JSONObject) {
            JSONObject j = (JSONObject) node;
            String sid = j.optString("sectionIdentifier", "");
            String pid = j.optString("panelIdentifier", "");
            if ("comment-item-section".equals(sid) || "comments-section".equals(sid)
                    || "comment-item-section".equals(pid)) return j;
            String target = j.optString("targetId", "");
            if (target.startsWith("comments-section")) {
                JSONObject c = j.optJSONObject("content");
                return c == null ? j : c;
            }
            java.util.Iterator<String> it = j.keys();
            while (it.hasNext()) {
                JSONObject r = findCommentSection(j.opt(it.next()));
                if (r != null) return r;
            }
        } else if (node instanceof org.json.JSONArray) {
            org.json.JSONArray a = (org.json.JSONArray) node;
            for (int i = 0; i < a.length(); i++) {
                JSONObject r = findCommentSection(a.opt(i));
                if (r != null) return r;
            }
        }
        return null;
    }

    /** 评论响应里的条目 + 下一页 token。 */
    static YtFeed comments(JSONObject resp) {
        YtFeed f = new YtFeed();
        if (resp == null) return f;
        f.collectPayloads(resp, 0);
        Object root = resp.opt("onResponseReceivedEndpoints");
        if (root == null) root = resp;
        f.scan(root);
        JSONObject more = Yt.find(resp, "continuationItemRenderer");
        if (more != null) {
            String t = YtFeed.token(more);
            if (t != null) f.cont = t;
        }
        return f;
    }

    String head() {
        StringBuilder sb = new StringBuilder();
        if (!views.isEmpty()) sb.append(views);
        if (!date.isEmpty()) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(date);
        }
        if (!owner.isEmpty()) {
            if (sb.length() > 0) sb.append("\n");
            sb.append(owner);
            if (!ownerSub.isEmpty()) sb.append(" · ").append(ownerSub);
            if (!likeCount.isEmpty()) sb.append(" · 赞 ").append(likeCount);
        }
        return sb.toString();
    }
}
