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

import java.util.List;

/** UP 主空间：资料、关注按钮、投稿列表。 */
public class SpaceActivity extends Activity {
    private static final String EXTRA_MID = "mid";
    private static final String EXTRA_NAME = "name";
    private static final String EXTRA_ORDER = "order";
    private static final String EXTRA_KW = "kw";
    private static final String[] ORDERS = {"pubdate", "click", "stow"};
    private static final String[] ORDER_NAMES = {"最新发布", "播放最多", "收藏最多"};

    private long mid;
    private String name = "";
    private Models.User info;
    private LinearLayout list;
    private ScrollView scroll;
    private TextView more;
    private TextView followBtn;
    private LinearLayout seasonsBox;
    private int pageNo = 1;
    private boolean loading = false;
    private boolean following = false;
    private String order = "pubdate";
    private String keyword = "";

    public static Intent intent(Context c, long mid, String name) {
        Intent i = new Intent(c, SpaceActivity.class);
        i.putExtra(EXTRA_MID, mid);
        i.putExtra(EXTRA_NAME, name);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        mid = getIntent().getLongExtra(EXTRA_MID, 0);
        name = getIntent().getStringExtra(EXTRA_NAME);
        if (name == null) name = "";
        order = getIntent().getStringExtra(EXTRA_ORDER);
        if (order == null || order.isEmpty()) order = "pubdate";
        String kw = getIntent().getStringExtra(EXTRA_KW);
        keyword = kw == null ? "" : kw;
        Ui.applyMetrics(this);
        setContentView(build());
        loadInfo();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        TextView sortBtn = Ui.pill(this, orderName(order), false);
        sortBtn.setOnClickListener(v -> pickOrder());
        TextView kwBtn = Ui.pill(this, keyword.isEmpty() ? "搜" : "×", false);
        kwBtn.setOnClickListener(v -> pickKeyword());
        LinearLayout right = Ui.row(this);
        right.setGravity(Gravity.CENTER_VERTICAL);
        right.addView(kwBtn);
        right.addView(sortBtn);
        page.addView(Ui.topBar(this, name.isEmpty() ? "UP 主" : name, v -> finish(), right));
        scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 10));
        scroll.addView(list, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        more = Ui.pill(this, "加载更多投稿", false);
        more.setOnClickListener(v -> loadVideos(pageNo + 1));
        more.setVisibility(View.GONE);
        page.addView(more, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 28)));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void loadInfo() {
        Ui.bg(() -> {
            Models.User u = null;
            String err = null;
            boolean fl = false;
            try {
                u = BiliApi.spaceInfo(mid);
            } catch (Throwable t) {
                err = Ui.msg(t, "读取失败");
            }
            if (Net.logged() && u != null) fl = BiliApi.isFollowing(mid);
            final Models.User got = u;
            final boolean ff = fl;
            final String e = err;
            Ui.ui(() -> {
                if (got == null) {
                    list.addView(Cards.empty(this, "资料加载失败：" + e));
                    loadVideos(1);
                    return;
                }
                info = got;
                following = ff;
                renderHead();
                loadVideos(1);
                loadSeasons();
            });
        });
    }

    private void renderHead() {
        if (info == null) return;
        list.removeAllViews();

        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 16));
        card.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        ImageView face = new Cards.RoundImageView(this, 22);
        face.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(info.face, face, Ui.dp(this, 46));
        card.addView(face, Ui.lp(Ui.dp(this, 44), Ui.dp(this, 44)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 9), 0, 0, 0);
        col.addView(Ui.bold(this, info.name, 12, Ui.TEXT));
        TextView sign = Ui.text(this, info.sign.isEmpty() ? "TA 什么都没写" : info.sign, 8, Ui.SUB);
        sign.setPadding(0, Ui.dp(this, 2), 0, 0);
        col.addView(sign);
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        list.addView(card, Cards.fullWidth(this, 2));

        LinearLayout stats = Ui.row(this);
        stats.setBackground(Ui.glass(this, 14));
        stats.setPadding(Ui.dp(this, 6), Ui.dp(this, 7), Ui.dp(this, 6), Ui.dp(this, 7));
        stats.addView(cell("投稿", Ui.num(info.videoCount)), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        stats.addView(cell("粉丝", Ui.num(info.follower)), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        stats.addView(cell("播放", info.view > 0 ? Ui.num(info.view) : "—"),
                Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        stats.addView(cell("获赞", info.likes > 0 ? Ui.num(info.likes) : "—"),
                Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        list.addView(stats, Cards.fullWidth(this, 6));

        LinearLayout acts = Ui.row(this);
        followBtn = Ui.button(this, following ? "已关注" : "关注");
        followBtn.setOnClickListener(v -> toggleFollow());
        acts.addView(followBtn, Ui.lp(0, Ui.dp(this, 28), 1));
        TextView up = Ui.button(this, "投稿");
        up.setOnClickListener(v -> scrollToVideos());
        LinearLayout.LayoutParams lp = Ui.lp(0, Ui.dp(this, 28), 1);
        lp.leftMargin = Ui.dp(this, 6);
        acts.addView(up, lp);
        TextView dyn = Ui.button(this, "动态");
        dyn.setOnClickListener(v -> startActivity(
                DynamicsActivity.intent(this, mid, name.isEmpty() ? info.name : name)));
        LinearLayout.LayoutParams dlp = Ui.lp(0, Ui.dp(this, 28), 1);
        dlp.leftMargin = Ui.dp(this, 6);
        acts.addView(dyn, dlp);
        Ui.longPress(followBtn, v -> {
            Sheet.list(this, "关系操作", new String[]{"拉黑 TA", "取消拉黑", "取消关注"}, -1, which -> {
                if (which == 0) block(true);
                else if (which == 1) block(false);
                else toggleFollow();
            });
            return true;
        });
        list.addView(acts, Cards.fullWidth(this, 6));

        LinearLayout more = Ui.row(this);
        TextView bg = Ui.chip(this, "追番");
        bg.setOnClickListener(v -> startActivity(FeedActivity.intent(this, "bangumi", "TA 的追番",
                mid, "1")));
        more.addView(bg);
        TextView fw = Ui.chip(this, "关注");
        fw.setOnClickListener(v -> startActivity(FeedActivity.intent(this, "follow", "TA 的关注",
                mid, "")));
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        flp.leftMargin = Ui.dp(this, 4);
        more.addView(fw, flp);
        TextView fs = Ui.chip(this, "粉丝");
        fs.setOnClickListener(v -> startActivity(FeedActivity.intent(this, "fans", "TA 的粉丝",
                mid, "")));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.leftMargin = Ui.dp(this, 4);
        more.addView(fs, slp);
        if (info != null && info.liveRoom > 0) {
            TextView live = Ui.chip(this, info.living ? "直播中" : "直播间");
            live.setOnClickListener(v -> startActivity(LiveRoomActivity.intent(this, info.liveRoom, info.name)));
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            llp.leftMargin = Ui.dp(this, 4);
            more.addView(live, llp);
        }
        LinearLayout more2 = Ui.row(this);
        TextView chat = Ui.chip(this, "私信");
        chat.setOnClickListener(v -> {
            if (!Net.logged()) {
                Ui.toast(this, "私信要先登录");
                return;
            }
            startActivity(ChatActivity.intent(this, mid, info == null ? "私信" : info.name));
        });
        more2.addView(chat);
        TextView art = Ui.chip(this, "专栏");
        art.setOnClickListener(v -> startActivity(ArticleListActivity.space(this, mid,
                info == null ? "" : info.name)));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        alp.leftMargin = Ui.dp(this, 4);
        more2.addView(art, alp);
        TextView elec = Ui.chip(this, "充电");
        elec.setOnClickListener(v -> startActivity(ElectricActivity.intent(this, mid,
                info == null ? "" : info.name)));
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        elp.leftMargin = Ui.dp(this, 4);
        more2.addView(elec, elp);
        TextView notice = Ui.chip(this, "公告");
        notice.setOnClickListener(v -> loadNotice());
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        nlp.leftMargin = Ui.dp(this, 4);
        more.addView(notice, nlp);
        list.addView(more, Cards.fullWidth(this, 6));
        list.addView(more2, Cards.fullWidth(this, 2));

        seasonsBox = Ui.col(this);
        list.addView(seasonsBox);

        list.addView(Cards.section(this, "投稿"));
    }

    private void loadNotice() {
        Ui.bg(() -> {
            String n = null;
            try {
                n = BiliApi.spaceNotice(mid);
            } catch (Throwable ignored) {
            }
            final String text = n;
            Ui.ui(() -> {
                if (text == null || text.trim().isEmpty()) {
                    Ui.toast(this, "TA 没有写公告");
                    return;
                }
                TextView body = Ui.text(this, text, 9, Ui.TEXT);
                body.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
                android.widget.ScrollView sc = Ui.scrollView(this);
                sc.addView(body);
                Sheet.confirmView(this, "TA 的公告", sc, "复制", () -> {
                    Ui.copyToClipboard(this, text);
                    Ui.toast(this, "已复制公告");
                });
            });
        });
    }

    private void loadSeasons() {
        if (mid <= 0) return;
        Ui.bg(() -> {
            try {
                final java.util.List<Models.Item> ss = BiliApi.seasons(mid);
                Ui.ui(() -> {
                    if (seasonsBox == null || ss.isEmpty()) return;
                    seasonsBox.addView(Cards.section(this, "合集与系列（" + ss.size() + "）"));
                    LinearLayout wrap = Ui.row(this);
                    for (Models.Item it : ss) {
                        TextView chip = Ui.chip(this, Ui.ellipsis(it.title, 12)
                                + (it.count > 0 ? " " + it.count + "集" : ""));
                        chip.setOnClickListener(v -> startActivity(
                                CollectionActivity.intent(this, mid, it.id, it.title, it.key)));
                        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                        lp.setMargins(0, Ui.dp(this, 3), Ui.dp(this, 4), 0);
                        wrap.addView(chip, lp);
                    }
                    seasonsBox.addView(wrap);
                });
            } catch (Throwable ignored) {
            }
        });
    }

    private void block(boolean on) {
        if (!Net.logged()) {
            Ui.toast(this, "请先登录");
            return;
        }
        Ui.bg(() -> {
            try {
                BiliApi.blockUser(mid, on);
                Ui.ui(() -> Ui.toast(this, on ? "已拉黑，不再推荐" : "已取消拉黑"));
            } catch (Throwable t) {
                Ui.ui(() -> Ui.toast(this, "操作失败：" + t.getMessage()));
            }
        });
    }

    private void scrollToVideos() {
        if (scroll != null) scroll.smoothScrollTo(0, Ui.dp(this, 150));
    }

    private View cell(String label, String value) {
        LinearLayout col = Ui.col(this);
        col.setGravity(Gravity.CENTER);
        col.addView(Ui.bold(this, value, 11, Ui.TEXT));
        TextView l = Ui.text(this, label, 8, Ui.SUB);
        l.setGravity(Gravity.CENTER);
        col.addView(l);
        return col;
    }

    private void toggleFollow() {
        if (!Net.logged()) {
            Ui.toast(this, "请先登录");
            startActivity(new Intent(this, LoginActivity.class));
            return;
        }
        final boolean was = following;
        followBtn.setText(Lang.t("处理中…"));
        Ui.bg(() -> {
            String err = null;
            String ex = "";
            try {
                ex = Multi.run("follow", () -> BiliApi.modifyRelation(mid, !was));
            } catch (Throwable t) {
                err = Ui.msg(t, "操作失败");
            }
            final String e = err;
            final String x = ex;
            Ui.ui(() -> {
                if (e != null) {
                    followBtn.setText(was ? "已关注" : "关注");
                    Ui.toast(this, e);
                    return;
                }
                following = !was;
                followBtn.setText(was ? "关注" : "已关注");
                Ui.toast(this, (was ? "已取消关注" : "已关注")
                        + (x.isEmpty() ? "" : " · " + x));
            });
        });
    }

    private static String orderName(String o) {
        for (int i = 0; i < ORDERS.length; i++) if (ORDERS[i].equals(o)) return ORDER_NAMES[i];
        return ORDER_NAMES[0];
    }

    /** 换一个排序：重建页面，避免把已加载的旧行逐个摘掉。 */
    private void pickOrder() {
        int cur = 0;
        for (int i = 0; i < ORDERS.length; i++) if (ORDERS[i].equals(order)) cur = i;
        Sheet.list(this, "投稿排序", ORDER_NAMES, cur, i -> {
            if (ORDERS[i].equals(order)) return;
            Intent again = intent(this, mid, name);
            again.putExtra(EXTRA_ORDER, ORDERS[i]);
            finish();
            startActivity(again);
        });
    }

    /** 在当前空间里搜关键词，选完重启本页。 */
    private void pickKeyword() {
        android.widget.EditText et = (android.widget.EditText) Sheet.field(this, "输入关键词，留空清除");
        et.setText(keyword);
        Sheet.confirmView(this, "搜 TA 的投稿", et, "搜索", () -> {
            String kw = et.getText().toString().trim();
            Intent again = intent(this, mid, name);
            again.putExtra(EXTRA_ORDER, order);
            if (!kw.isEmpty()) again.putExtra(EXTRA_KW, kw);
            finish();
            startActivity(again);
        });
    }

    private void loadVideos(int p) {
        if (loading || mid <= 0) return;
        loading = true;
        more.setVisibility(View.VISIBLE);
        more.setText(Lang.t("加载中…"));
        final int target = p;
        Ui.bg(() -> {
            List<Models.Video> got = null;
            String err = null;
            try {
                got = BiliApi.spaceVideos(mid, target, order, keyword);
            } catch (Throwable t) {
                err = Ui.msg(t, "读取失败");
            }
            final List<Models.Video> data = got;
            final String e = err;
            Ui.ui(() -> {
                loading = false;
                if (data == null) {
                    more.setText(Lang.t("重试"));
                    if (target == 1) list.addView(Cards.empty(this, "投稿读取失败：" + e));
                    Ui.toast(this, e);
                    return;
                }
                if (target == 1 && data.isEmpty()) {
                    list.addView(Cards.empty(this, "还没有投稿"));
                    more.setVisibility(View.GONE);
                    return;
                }
                for (Models.Video v : data) {
                    View row = Cards.video(this, v, x -> {
                        PlayQueue.items = data;
                        PlayQueue.index = data.indexOf(v);
                        Intent i = new Intent(this, VideoDetailActivity.class);
                        i.putExtra("bvid", v.bvid);
                        i.putExtra("cid", v.cid);
                        i.putExtra("title", v.title);
                        startActivity(i);
                    });
                    list.addView(row, Cards.fullWidth(this, 4));
                }
                pageNo = target;
                if (data.size() >= 20) more.setText(Lang.t("加载更多投稿"));
                else more.setVisibility(View.GONE);
            });
        });
    }
}
