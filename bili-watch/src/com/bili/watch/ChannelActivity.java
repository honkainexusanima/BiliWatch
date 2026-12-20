package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 分区总览：对着 bilibili.com 左侧那一列分区，点进去看最新与排行。 */
public class ChannelActivity extends Activity {

    /** 与网页版一致的分区名与 rid；番剧/电影/电视剧等 PGC 区也在里面。 */
    static final String[][] ZONES = {
            {"动画", "1"}, {"番剧", "13"}, {"国创", "168"}, {"音乐", "3"},
            {"舞蹈", "129"}, {"游戏", "4"}, {"知识", "36"}, {"科技", "188"},
            {"运动", "234"}, {"汽车", "223"}, {"生活", "160"}, {"美食", "211"},
            {"动物圈", "217"}, {"鬼畜", "119"}, {"时尚", "155"}, {"资讯", "202"},
            {"娱乐", "5"}, {"影视", "181"}, {"纪录片", "177"}, {"电影", "23"},
            {"电视剧", "11"}
    };

    /** 分区排行在服务端不可用的区（番剧、资讯），进去只给「最新」。 */
    private static final String RANK_DEAD = ",13,202,";
    /** 最新投稿为空的区（国创/运动/汽车/动物圈），直接开「排行」。 */
    private static final String NEW_EMPTY = ",168,234,223,217,";

    static boolean hasRank(String rid) {
        return !RANK_DEAD.contains("," + rid + ",");
    }

    static boolean hasNew(String rid) {
        return !NEW_EMPTY.contains("," + rid + ",");
    }

    /** 常用分区（长按置顶）存在本地，形如 ",1,36,"，方便判断包含关系。 */
    private static String pinKey() {
        return Prefs.get("pin_zones", "");
    }

    private static boolean pinned(String rid) {
        return pinKey().contains("," + rid + ",");
    }

    /** 置顶的排前面，其余保持网页版顺序。 */
    private static int[] order() {
        String pins = pinKey();
        int[] idx = new int[ZONES.length];
        int n = 0;
        for (int i = 0; i < ZONES.length; i++) {
            if (pins.contains("," + ZONES[i][1] + ",")) idx[n++] = i;
        }
        for (int i = 0; i < ZONES.length; i++) {
            if (!pins.contains("," + ZONES[i][1] + ",")) idx[n++] = i;
        }
        return idx;
    }

    private static void togglePin(String rid) {
        String pins = pinKey();
        String tag = "," + rid + ",";
        if (pins.contains(tag)) pins = pins.replace(tag, ",");
        else pins = pins + rid + ",";
        if (pins.length() > 200) pins = pins.substring(0, 200);
        Prefs.set("pin_zones", pins);
    }

    public static Intent intent(Context c) {
        return new Intent(c, ChannelActivity.class);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        page.addView(Ui.topBar(this, "分区", v -> finish(), null));

        ScrollView sc = Ui.scrollView(this);
        sc.setVerticalScrollBarEnabled(false);
        LinearLayout body = Ui.col(this);
        body.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 16));
        body.addView(Ui.text(this, "按网页版分区逛；长按分区可置顶常用区", 8, Ui.SUB),
                Cards.fullWidth(this, 4));

        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 5), Ui.dp(this, 5), Ui.dp(this, 5), Ui.dp(this, 5));
        LinearLayout row = null;
        int[] order = order();
        for (int i = 0; i < order.length; i++) {
            String[] z = ZONES[order[i]];
            if (i % 3 == 0) {
                row = Ui.row(this);
                card.addView(row, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT));
            }
            row.addView(cell(z[0], z[1]), cellLp(i % 3 > 0));
        }
        body.addView(card, Cards.fullWidth(this, 4));

        sc.addView(body);
        page.addView(sc, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private LinearLayout.LayoutParams cellLp(boolean gap) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        if (gap) lp.leftMargin = Ui.dp(this, 4);
        return lp;
    }

    private View cell(String name, String rid) {
        LinearLayout box = Ui.col(this);
        box.setBackground(Ui.round(0x14FFFFFF, 10, this));
        box.setGravity(Gravity.CENTER);
        box.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));

        FrameLayout icon = new FrameLayout(this);
        View glyph = Icons.view(this, "grid", Ui.ACCENT);
        if (glyph == null) glyph = Icons.generic(this, Ui.ACCENT);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(
                Ui.dp(this, 16), Ui.dp(this, 16));
        ilp.gravity = Gravity.CENTER;
        icon.addView(glyph, ilp);
        box.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18)));

        boolean pin = pinned(rid);
        TextView t = Ui.text(this, name, 9, pin ? Ui.ACCENT : Ui.TEXT);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(this, 3), 0, 0);
        box.addView(t);

        box.setOnClickListener(v -> startActivity(
                ChannelFeedActivity.intent(this, Integer.parseInt(rid), name)));
        box.setOnLongClickListener(v -> {
            togglePin(rid);
            Ui.toast(this, (pinned(rid) ? "已置顶 " : "已取消置顶 ") + name);
            recreate();
            return true;
        });
        return box;
    }
}
