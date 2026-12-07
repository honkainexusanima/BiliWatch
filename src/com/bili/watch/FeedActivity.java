package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 通用二级列表页，覆盖两个参考客户端里能点进去的页面：
 * 热门 / 入站必刷 / 直播 / 历史 / 稍后再看 / 关注 / UP主投稿 / 收藏夹 / 追番 / 消息 / 私信。
 * 数据来源全部走 BiliApi，翻页用底部"加载更多"。
 */
public class FeedActivity extends Activity {
    public static final String EXTRA_MODE = "mode";
    public static final String EXTRA_TITLE = "title";
    public static final String EXTRA_ID = "id";
    public static final String EXTRA_KIND = "kind";

    private String mode = "popular";
    private String title = "";
    private long id = 0;
    private String kind = "";

    private LinearLayout list;
    private ScrollView scroll;
    private TextView more;
    private int page = 1;
    private boolean loading = false;
    private boolean end = false;

    public static Intent intent(Context c, String mode, String title, long id, String kind) {
        Intent i = new Intent(c, FeedActivity.class);
        i.putExtra(EXTRA_MODE, mode);
        i.putExtra(EXTRA_TITLE, title);
        i.putExtra(EXTRA_ID, id);
        i.putExtra(EXTRA_KIND, kind);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        mode = getIntent().getStringExtra(EXTRA_MODE);
        title = getIntent().getStringExtra(EXTRA_TITLE);
        id = getIntent().getLongExtra(EXTRA_ID, 0);
        kind = getIntent().getStringExtra(EXTRA_KIND);
        if (mode == null) mode = "popular";
        if (title == null || title.isEmpty()) title = titleOf(mode);
        Ui.applyMetrics(this);
        setContentView(build());
        load(1);
    }

    private String titleOf(String m) {
        switch (m) {
            case "popular": return "热门";
            case "ranking": return "排行榜";
            case "fans": return "粉丝";
            case "precious": return "入站必刷";
            case "live": return "推荐直播";
            case "history": return "历史记录";
            case "watchlater": return "稍后再看";
            case "follow": return "我的关注";
            case "followtags": return "关注分组";
            case "up": return "UP主投稿";
            case "fav": return "收藏夹";
            case "favfolders": return "收藏夹";
            case "bangumi": return kind.equals("2") ? "追剧" : "追番";
            case "msg": return "消息";
            case "sessions": return "私信";
            default: return "列表";
        }
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        body.addView(Ui.topBar(this, title, v -> finish(), null));
        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 10));
        scroll.addView(list, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        body.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        more = Ui.pill(this, "加载更多", false);
        more.setOnClickListener(v -> load(page + 1));
        body.addView(more, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 28)));
        root.addView(body, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void load(int p) {
        if (loading || end) return;
        loading = true;
        more.setText("加载中…");
        final int target = p;
        Ui.bg(() -> {
            List<Object> got = new ArrayList<>();
            String err = null;
            try {
                switch (mode) {
                    case "popular": got.addAll(BiliApi.popular(target)); break;
                    case "ranking": {
                        int rid = 0;
                        try {
                            rid = Integer.parseInt(kind == null || kind.isEmpty() ? "0" : kind);
                        } catch (Throwable ignored) {
                        }
                        got.addAll(BiliApi.ranking(rid));
                        break;
                    }
                    case "fans": got.addAll(BiliApi.fans(id, target)); break;
                    case "precious": got.addAll(BiliApi.precious(target)); break;
                    case "live": got.addAll(BiliApi.liveList(target)); break;
                    case "history": got.addAll(BiliApi.history()); break;
                    case "watchlater": got.addAll(BiliApi.watchLater()); break;
                    case "follow": {
                        long tag = 0;
                        try {
                            tag = Long.parseLong(kind == null || kind.isEmpty() ? "0" : kind);
                        } catch (Throwable ignored) {
                        }
                        got.addAll(BiliApi.followings(id, target, tag));
                        break;
                    }
                    case "followtags": got.addAll(BiliApi.followTags()); break;
                    case "up": got.addAll(BiliApi.userVideos(id, target)); break;
                    case "fav": got.addAll(BiliApi.favoriteVideos(id, target)); break;
                    case "favfolders": got.addAll(BiliApi.favoriteFolders(id)); break;
                    case "bangumi": got.addAll(BiliApi.bangumi(id, "2".equals(kind) ? 2 : 1, target)); break;
                    case "msg": got.addAll(BiliApi.messages(kind, target)); break;
                    case "sessions": got.addAll(BiliApi.sessions()); break;
                    default: break;
                }
            } catch (Throwable t) {
                err = t.getMessage() == null ? "加载失败" : t.getMessage();
            }
            final List<Object> items = got;
            final String error = err;
            Ui.ui(() -> {
                loading = false;
                if (error != null && items.isEmpty()) {
                    if (list.getChildCount() == 0) list.addView(Cards.empty(this, error));
                    more.setText("重试");
                    Ui.toast(this, error);
                    return;
                }
                page = target;
                if (items.isEmpty()) {
                    if (list.getChildCount() == 0) list.addView(Cards.empty(this, "这里还没有内容"));
                    end = true;
                    more.setText("没有更多了");
                    return;
                }
                boolean appended = list.getChildCount() > 0 && target > 1;
                for (Object o : items) {
                    if (o instanceof Models.Video) {
                        Models.Video v = (Models.Video) o;
                        View card = Cards.video(this, v, x -> openVideo(v));
                        list.addView(card, Cards.fullWidth(this, 5));
                    } else if (o instanceof Models.Item) {
                        list.addView(row((Models.Item) o), Cards.fullWidth(this, 5));
                    }
                }
                if (appended) scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
                more.setText("加载更多");
            });
        });
    }

    private View row(Models.Item it) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        ImageView img = new Cards.RoundImageView(this, 10);
        img.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(it.cover, img, Ui.dp(this, 40));
        card.addView(img, Ui.lp(Ui.dp(this, 38), Ui.dp(this, 38)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 8), 0, 0, 0);
        TextView t = Ui.bold(this, Ui.ellipsis(it.title, 24), 10.5f, Ui.TEXT);
        col.addView(t);
        TextView s = Ui.text(this, Ui.ellipsis(it.sub == null ? "" : it.sub.replace('\n', ' '), 34), 8.5f, Ui.SUB);
        s.setPadding(0, Ui.dp(this, 3), 0, 0);
        col.addView(s);
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.setOnClickListener(v -> onItem(it));
        return card;
    }

    private void onItem(Models.Item it) {
        switch (mode) {
            case "live":
                startActivity(LiveRoomActivity.intent(this, it.id, it.title));
                break;
            case "follow":
                startActivity(intent(this, "up", it.title, it.id, ""));
                break;
            case "followtags": {
                long mid = 0;
                try {
                    mid = Long.parseLong(Prefs.get("active_mid", "0"));
                } catch (Throwable ignored) {
                }
                startActivity(intent(this, "follow", it.title, mid, String.valueOf(it.id)));
                break;
            }
            case "favfolders":
                startActivity(intent(this, "fav", it.title, it.id, ""));
                break;
            case "msg":
                showMessage(it);
                break;
            case "bangumi":
                startActivity(BangumiDetailActivity.intent(this, it.id, it.title));
                break;
            case "fans":
                startActivity(intent(this, "up", it.title, it.id, ""));
                break;
            case "sessions":
                startActivity(ChatActivity.intent(this, it.id, it.title));
                break;
            default:
                Ui.toast(this, it.title);
                break;
        }
    }

    private void showMessage(Models.Item it) {
        Sheet.msg(this, it.title, it.sub);
    }

    private void openVideo(Models.Video v) {
        Intent i = new Intent(this, VideoDetailActivity.class);
        i.putExtra("bvid", v.bvid);
        i.putExtra("cid", v.cid);
        i.putExtra("title", v.title);
        startActivity(i);
    }
}
