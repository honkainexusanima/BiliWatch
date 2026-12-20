package com.bili.watch;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 排行榜：全站 / 分区切换，直接在本页列出。 */
public class RankActivity extends Activity {
    /** 只放 ranking/v2 真正回数据的普通分区；番剧/电影/电视剧/纪录片归「番剧影视榜」，不再重复。 */
    private static final String[] NAMES = {"全站", "动画", "音乐", "游戏", "娱乐", "影视", "知识",
            "科技", "生活", "美食", "动物圈", "鬼畜", "时尚", "资讯", "运动", "汽车", "舞蹈", "国创"};
    private static final int[] RIDS = {0, 1, 3, 4, 5, 181, 36, 188, 160, 211, 217, 119, 155,
            202, 234, 223, 129, 168};
    private int picked = 0;
    private final List<TextView> chipViews = new ArrayList<>();
    private LinearLayout list;
    private ScrollView scroll;
    private boolean loading;
    /** 分区切换可能发生在请求途中，用序号丢弃过期回包。 */
    private int seq = 0;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        load();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        page.addView(Ui.topBar(this, "排行榜", v -> finish(), null));

        LinearLayout chipRow = Ui.row(this);
        chipRow.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 3));
        for (int i = 0; i < NAMES.length; i++) {
            final int idx = i;
            TextView c = Ui.pill(this, NAMES[i], i == 0);
            c.setOnClickListener(v -> {
                picked = idx;
                for (int k = 0; k < chipViews.size(); k++) Ui.pillSet(chipViews.get(k), k == picked);
                load();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 22));
            lp.setMargins(0, 0, Ui.dp(this, 5), 0);
            chipRow.addView(c, lp);
            chipViews.add(c);
        }
        android.widget.HorizontalScrollView chipScroll = new android.widget.HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.addView(chipRow);
        page.addView(chipScroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 28)));

        scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 10));
        scroll.addView(list);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void load() {
        loading = true;
        final int rid = RIDS[picked];
        final int my = ++seq;
        list.removeAllViews();
        list.addView(Cards.empty(this, "正在加载排行…"));
        Ui.bg(() -> {
            List<Models.Video> got = null;
            String err = null;
            try {
                got = BiliApi.ranking(rid);
            } catch (Throwable t) {
                err = Ui.msg(t, "加载失败");
            }
            final List<Models.Video> vs = got;
            final String error = err;
            Ui.ui(() -> {
                if (my != seq) return;
                loading = false;
                list.removeAllViews();
                if (vs == null || vs.isEmpty()) {
                    list.addView(Cards.empty(this, error == null ? "没有排行数据" : error));
                    return;
                }
                int rank = 0;
                for (Models.Video v : vs) {
                    rank++;
                    final Models.Video video = v;
                    LinearLayout row = Ui.row(this);
                    row.setBackground(Ui.glass(this, 14));
                    row.setPadding(Ui.dp(this, 7), Ui.dp(this, 6), Ui.dp(this, 7), Ui.dp(this, 6));
                    TextView no = Ui.bold(this, String.valueOf(rank), 13, rank <= 3 ? Ui.ACCENT : Ui.SUB);
                    no.setGravity(android.view.Gravity.CENTER);
                    row.addView(no, Ui.lp(Ui.dp(this, 22), Ui.dp(this, 38)));
                    android.widget.ImageView img = new Cards.RoundImageView(this, 10);
                    ImageLoader.load(v.cover, img, Ui.dp(this, 34));
                    row.addView(img, Ui.lp(Ui.dp(this, 44), Ui.dp(this, 32)));
                    LinearLayout col = Ui.col(this);
                    col.setPadding(Ui.dp(this, 7), 0, 0, 0);
                    col.addView(Ui.bold(this, Ui.ellipsis(v.title, 22), 10, Ui.TEXT));
                    col.addView(Ui.text(this, v.owner + " · " + Ui.num(v.view) + " 播放", 8, Ui.SUB));
                    row.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                    row.setOnClickListener(x -> open(video));
                    Ui.longPress(row, x -> {
                        VideoActions.menu(this, video);
                        return true;
                    });
                    list.addView(row, Cards.fullWidth(this, 5));
                }
            });
        });
    }

    private void open(Models.Video v) {
        Intent i = new Intent(this, VideoDetailActivity.class);
        i.putExtra("bvid", v.bvid);
        i.putExtra("cid", v.cid);
        i.putExtra("title", v.title);
        i.putExtra("cover", v.cover);
        i.putExtra("owner", v.owner);
        startActivity(i);
    }
}
