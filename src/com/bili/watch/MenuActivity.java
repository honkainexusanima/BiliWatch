package com.bili.watch;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 菜单：四类，圆形图标磁贴三列排布（240x320 小屏减少滚动）。 */
public class MenuActivity extends Activity {

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 7), Ui.statusH(this), Ui.dp(this, 7), 0);
        page.addView(Ui.topBar(this, "菜单", v -> finish(), null));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 22));
        scroll.addView(list, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        list.addView(accountRow(), Cards.fullWidth(this, 2));

        list.addView(Cards.section(this, "发现"));
        grid(list,
                tile("热", "热门", () -> startActivity(FeedActivity.intent(this, "popular", "热门", 0, ""))),
                tile("搜", "搜索", () -> startActivity(new Intent(this, SearchActivity.class))),
                tile("播", "直播", () -> startActivity(FeedActivity.intent(this, "live", "推荐直播", 0, ""))));

        list.addView(Cards.section(this, "内容"));
        grid(list,
                tile("动", "动态", () -> startActivity(new Intent(this, DynamicsActivity.class))),
                tile("组", "关注分组", () -> startActivity(FeedActivity.intent(this, "followtags", "关注分组", 0, ""))),
                tile("番", "时间表", () -> startActivity(new Intent(this, TimelineActivity.class))));
        grid(list,
                tile("必", "入站必刷", () -> startActivity(FeedActivity.intent(this, "precious", "入站必刷", 0, ""))),
                tile("短", "短视频", () -> startActivity(FeedActivity.intent(this, "shortvideo", "短视频", 0, ""))),
                tile("聊", "消息", () -> startActivity(new Intent(this, MessagesActivity.class))));

        list.addView(Cards.section(this, "我的"));
        grid(list,
                tile("关", "我的关注", () -> startActivity(FeedActivity.intent(this, "follow", "我的关注", mid(), ""))),
                tile("粉", "粉丝", () -> startActivity(FeedActivity.intent(this, "fans", "我的粉丝", mid(), ""))),
                tile("史", "历史", () -> startActivity(FeedActivity.intent(this, "history", "观看历史", 0, ""))));
        grid(list,
                tile("迟", "稍后再看", () -> startActivity(FeedActivity.intent(this, "watchlater", "稍后再看", 0, ""))),
                tile("藏", "收藏夹", () -> startActivity(FeedActivity.intent(this, "favfolders", "收藏夹", mid(), ""))),
                tile("追", "追番追剧", () -> startActivity(FeedActivity.intent(this, "bangumi", "追番", mid(), "1"))));
        grid(list,
                tile("勋", "勋章墙", () -> startActivity(new Intent(this, MedalWallActivity.class))),
                tile("账", "账号", () -> startActivity(new Intent(this, AccountsActivity.class))),
                tile("验", "每日经验", () -> startActivity(ExpTaskActivity.intent(this))));

        list.addView(Cards.section(this, "工具"));
        grid(list,
                tile("创", "我的空间", () -> startActivity(SpaceActivity.intent(this, mid(), "我"))),
                tile("存", "缓存清理", () -> startActivity(new Intent(this, CacheActivity.class))),
                tile("算", "计算器", () -> startActivity(new Intent(this, CalculatorActivity.class))));
        grid(list,
                tile("币", "投币记录", () -> startActivity(new Intent(this, CoinLogActivity.class))),
                tile("列", "播放队列", () -> startActivity(new Intent(this, QueueActivity.class))),
                tile("签", "个性签名", () -> startActivity(new Intent(this, EditSignActivity.class))));
        grid(list,
                tile("链", "打开链接", () -> startActivity(LinkActivity.intent(this))),
                tile("设", "设置", () -> startActivity(new Intent(this, SettingsActivity.class))),
                tile("教", "使用说明", () -> startActivity(new Intent(this, TutorialActivity.class))));
        grid(list,
                tile("详", "关于", () -> startActivity(AboutActivity.intent(this))), null, null);

        TextView foot = Ui.text(this, "BiliWatch · 非官方客户端", 8, Ui.SUB);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, Ui.dp(this, 8), 0, 0);
        list.addView(foot);
        return root;
    }

    private void grid(LinearLayout parent, View a, View b, View c) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
        View[] vs = {a, b, c};
        for (int i = 0; i < 3; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = Ui.dp(this, 2);
            if (vs[i] != null) row.addView(vs[i], lp);
            else row.addView(new View(this), lp);
        }
        parent.addView(row);
    }

    private View tile(String glyph, String label, Runnable action) {
        return Ui.tile(this, glyph, label, v -> action.run());
    }

    private void openTab(int tab) {
        Intent i = new Intent(this, MainActivity.class);
        i.putExtra("tab", tab);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(i);
        finish();
    }

    private long mid() {
        try {
            return Long.parseLong(Prefs.get("active_mid", "0"));
        } catch (Throwable t) {
            return 0;
        }
    }

    private View accountRow() {
        String name = Prefs.get("active_name", "");
        return Ui.actionRow(this, "我", name.isEmpty() ? "未登录" : name,
                name.isEmpty() ? "点这里扫码或粘贴登录信息" : "UID " + mid() + " · 进个人主页",
                v -> {
                    if (name.isEmpty()) startActivity(new Intent(this, LoginActivity.class));
                    else openTab(3);
                });
    }
}
