package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 直播：关注 / 推荐 / 各分区一张页，顶部横滑切换，右侧切人气/最新。 */
public class LiveAreaActivity extends Activity {
    private static final String[] NAMES = {"预约", "关注", "推荐", "网游", "手游", "单机", "娱乐", "电台", "虚拟", "生活"};
    /** -2 = 本地预约列表，-1 = 关注，其余为分区 id。 */
    private static final int[] PIDS = {-2, -1, 0, 1, 2, 3, 4, 5, 6, 9};

    private int picked = 0;
    private String sort = "online";
    private int page = 1;
    private boolean loading = false;
    private boolean end = false;

    private LinearLayout list;
    private ScrollView scroll;
    private TextView more;
    private TextView sortTv;
    private LinearLayout bar;
    private final List<TextView> chips = new ArrayList<>();
    /** 切分区/切排序时丢弃过期回包，避免把上一批房间塞进新列表。 */
    private int seq = 0;

    public static Intent intent(Context c) {
        return new Intent(c, LiveAreaActivity.class);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        load(1);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (PIDS.length > 0 && picked < PIDS.length && PIDS[picked] == -2) renderReserved();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        body.addView(Ui.topBar(this, "直播", v -> finish(), null));

        LinearLayout chipRow = Ui.row(this);
        chipRow.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 3));
        for (int i = 0; i < NAMES.length; i++) {
            final int idx = i;
            TextView c = Ui.pill(this, NAMES[i], i == 0);
            c.setOnClickListener(v -> {
                if (picked == idx) return;
                picked = idx;
                page = 1;
                end = false;
                loading = false;
                list.removeAllViews();
                for (int k = 0; k < chips.size(); k++) Ui.pillSet(chips.get(k), k == picked);
                if (bar != null) bar.setVisibility(PIDS[picked] < 0 ? View.GONE : View.VISIBLE);
                load(1);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 22));
            lp.setMargins(0, 0, Ui.dp(this, 5), 0);
            chipRow.addView(c, lp);
            chips.add(c);
        }
        android.widget.HorizontalScrollView chipScroll = new android.widget.HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.addView(chipRow);
        body.addView(chipScroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 28)));

        bar = Ui.row(this);
        bar.setVisibility(PIDS[picked] < 0 ? View.GONE : View.VISIBLE);
        TextView tip = Ui.text(this, "点分区按热度排", 8, Ui.SUB);
        bar.addView(tip, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        sortTv = Ui.chip(this, "人气");
        sortTv.setOnClickListener(v -> {
            sort = "online".equals(sort) ? "live_time" : "online";
            sortTv.setText("online".equals(sort) ? "人气" : "最新");
            page = 1;
            end = false;
            loading = false;
            list.removeAllViews();
            load(1);
        });
        bar.addView(sortTv);
        body.addView(bar);

        scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 1), 0, Ui.dp(this, 2));
        scroll.addView(list);
        body.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        more = Ui.pill(this, "加载更多", false);
        more.setOnClickListener(v -> load(page + 1));
        body.addView(more, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 28)));
        root.addView(body, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    /** 本地预约列表：数据只在本机，不联网；每行可加进系统日程。 */
    private void renderReserved() {
        list.removeAllViews();
        more.setText("");
        more.setVisibility(View.GONE);
        List<LiveReserve.Room> rooms = LiveReserve.list();
        if (rooms.isEmpty()) {
            list.addView(Cards.empty(this, "还没有预约的直播，进直播间点「预约」就有了"));
            return;
        }
        for (final LiveReserve.Room r : rooms) {
            LinearLayout row = Ui.row(this);
            row.setBackground(Ui.glass(this, 14));
            row.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
            LinearLayout col = Ui.col(this);
            col.addView(Ui.bold(this, Ui.ellipsis(r.title.isEmpty() ? ("房间 " + r.id) : r.title, 18),
                    10, Ui.TEXT));
            String when = r.start > 0 ? (" · " + LiveTime.label(r.start) + " 开播") : "";
            col.addView(Ui.text(this, (r.live ? "直播中" : "未开播") + " · 房间 " + r.id + when, 8,
                    r.live ? Ui.ACCENT : Ui.SUB));
            row.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            TextView cal = Ui.pill(this, "日程", false);
            cal.setOnClickListener(v -> {
                if (r.start > 0) CalendarAdd.add(this, r.title, r.id, r.start, 60);
                else CalendarAdd.addResolved(this, r.title, r.id, 60);
            });
            row.addView(cal, Ui.lp(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 24)));
            row.setOnClickListener(v -> startActivity(LiveRoomActivity.intent(this, r.id, r.title)));
            Ui.longPress(row, v -> {
                Sheet.list(this, Ui.ellipsis(r.title.isEmpty() ? ("房间 " + r.id) : r.title, 14),
                        new String[]{"进入直播间", "加入系统日程", "取消预约"}, -1, w -> {
                            if (w == 0) startActivity(LiveRoomActivity.intent(this, r.id, r.title));
                            else if (w == 1) {
                                if (r.start > 0) CalendarAdd.add(this, r.title, r.id, r.start, 60);
                                else CalendarAdd.addResolved(this, r.title, r.id, 60);
                            }
                            else {
                                LiveReserve.remove(r.id);
                                renderReserved();
                                Ui.toast(this, "已取消预约");
                            }
                        });
                return true;
            });
            list.addView(row, Cards.fullWidth(this, 4));
        }
        fillStartTimes(rooms);
    }

    /** 后台把还不知道开播时间的预约补上（最多 6 个，避免一次打太多请求）。 */
    private void fillStartTimes(final java.util.List<LiveReserve.Room> rooms) {
        final java.util.List<LiveReserve.Room> todo = new java.util.ArrayList<>();
        for (LiveReserve.Room r : rooms) if (r.start <= 0 && !r.live) todo.add(r);
        if (todo.isEmpty()) return;
        Ui.bg(() -> {
            boolean changed = false;
            for (int i = 0; i < todo.size() && i < 6; i++) {
                LiveReserve.Room r = todo.get(i);
                try {
                    long t = LiveTime.resolve(r.id).start;
                    if (t > 0) {
                        LiveReserve.setStart(r.id, t);
                        changed = true;
                    }
                } catch (Throwable ignored) {
                }
            }
            if (changed) Ui.ui(this::renderReserved);
        });
    }

    private void load(int p) {
        if (PIDS[picked] == -2) {
            loading = false;
            end = true;
            more.setVisibility(View.GONE);
            renderReserved();
            return;
        }
        more.setVisibility(View.VISIBLE);
        if (loading || end) return;
        loading = true;
        more.setText(Lang.t("加载中…"));
        final int target = p;
        final int my = ++seq;
        final int pid = PIDS[picked];
        final String order = sort;
        Ui.bg(() -> {
            List<Models.Item> got = null;
            String err = null;
            try {
                got = pid < 0 ? BiliApi.followLive(target) : BiliApi.liveArea(pid, order, target);
            } catch (Throwable t) {
                err = Ui.msg(t, "加载失败");
            }
            final List<Models.Item> rooms = got;
            final String error = err;
            Ui.ui(() -> {
                if (my != seq) return;
                loading = false;
                if (rooms == null || rooms.isEmpty()) {
                    if (list.getChildCount() == 0) list.addView(Cards.empty(this, error == null ? "这个分区没人播" : error));
                    end = true;
                    more.setText(Lang.t("没有更多了"));
                    return;
                }
                page = target;
                for (Models.Item it : rooms) {
                    final Models.Item room = it;
                    LinearLayout row = Ui.row(this);
                    row.setBackground(Ui.glass(this, 14));
                    row.setPadding(Ui.dp(this, 6), Ui.dp(this, 5), Ui.dp(this, 6), Ui.dp(this, 5));
                    android.widget.ImageView img = new Cards.RoundImageView(this, 8);
                    ImageLoader.load(it.cover, img, Ui.dp(this, 34));
                    row.addView(img, Ui.lp(Ui.dp(this, 44), Ui.dp(this, 30)));
                    LinearLayout col = Ui.col(this);
                    col.setPadding(Ui.dp(this, 6), 0, 0, 0);
                    col.addView(Ui.bold(this, Ui.ellipsis(it.title, 20), 10, Ui.TEXT));
                    col.addView(Ui.text(this, Ui.ellipsis(it.sub, 22), 8, Ui.SUB));
                    row.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                    row.setOnClickListener(v -> startActivity(
                            LiveRoomActivity.intent(this, room.id, room.title)));
                    Ui.longPress(row, v -> {
                        Sheet.list(this, Ui.ellipsis(room.title, 14),
                                new String[]{"进入直播间", "复制主播名", "复制直播间链接"}, -1, w -> {
                                    if (w == 0) startActivity(LiveRoomActivity.intent(this, room.id, room.title));
                                    else if (w == 1) Ui.copyToClipboard(this, room.title);
                                    else Ui.copyToClipboard(this, "https://live.bilibili.com/" + room.id);
                                });
                        return true;
                    });
                    list.addView(row, Cards.fullWidth(this, 4));
                }
                more.setText(Lang.t("加载更多"));
            });
        });
    }
}
