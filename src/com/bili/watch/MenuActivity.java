package com.bili.watch;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 菜单页：首页标题栏「⌄ 推荐」进入，对齐参考端 1.2.7 的下拉菜单。 */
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
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        page.addView(Ui.topBar(this, "菜单", v -> finish(), null));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 12));
        scroll.addView(list, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        list.addView(accountCard(), Cards.fullWidth(this, 4));

        list.addView(Cards.section(this, "浏览"));
        list.addView(entry("推荐", "首页信息流", () -> {
            Intent i = new Intent(this, MainActivity.class);
            i.putExtra("tab", 0);
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(i);
            finish();
        }));
        list.addView(entry("热门", "全站热门视频", () ->
                startActivity(FeedActivity.intent(this, "popular", "热门", 0, ""))));
        list.addView(entry("排行榜", "全站 / 分区榜，按名次排列", () ->
                startActivity(new Intent(this, RankActivity.class))));
        list.addView(entry("动态（图文）", "关注的人发的动态，可发图发动态", () ->
                startActivity(new Intent(this, DynamicsActivity.class))));
        list.addView(entry("关注动态", "已关注 UP 的新投稿", () -> {
            Intent i = new Intent(this, MainActivity.class);
            i.putExtra("tab", 2);
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(i);
            finish();
        }));
        list.addView(entry("推荐直播", "正在直播的房间", () ->
                startActivity(FeedActivity.intent(this, "live", "推荐直播", 0, ""))));
        list.addView(entry("入站必刷", "55 个经典视频", () ->
                startActivity(FeedActivity.intent(this, "precious", "入站必刷", 0, ""))));

        list.addView(Cards.section(this, "我的"));
        list.addView(entry("个人主页", "账号资料与数据", () -> {
            Intent i = new Intent(this, MainActivity.class);
            i.putExtra("tab", 3);
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(i);
            finish();
        }));
        list.addView(entry("消息中心", "回复 / ＠我 / 点赞 / 私信", () ->
                startActivity(new Intent(this, MessagesActivity.class))));
        list.addView(entry("收藏夹", "收藏的视频与合集", () ->
                startActivity(FeedActivity.intent(this, "favfolders", "收藏夹", mid(), ""))));
        list.addView(entry("追番 / 追剧", "订阅的番剧与剧集", () ->
                startActivity(FeedActivity.intent(this, "bangumi", "追番", mid(), "1"))));
        list.addView(entry("稍后再看", "待看清单", () ->
                startActivity(FeedActivity.intent(this, "watchlater", "稍后再看", 0, ""))));
        list.addView(entry("观看历史", "最近看过的视频", () ->
                startActivity(new Intent(this, HistoryActivity.class))));
        list.addView(entry("我的关注", "关注的 UP 主", () ->
                startActivity(FeedActivity.intent(this, "follow", "我的关注", mid(), ""))));
        list.addView(entry("我的粉丝", "关注我的人", () ->
                startActivity(FeedActivity.intent(this, "fans", "我的粉丝", mid(), ""))));
        list.addView(entry("关注分组", "按分组查看关注的人", () ->
                startActivity(FeedActivity.intent(this, "followtags", "关注分组", 0, ""))));

        list.addView(Cards.section(this, "工具"));
        list.addView(entry("创作中心", "投稿 / 播放 / 粉丝 / 获赞", () ->
                startActivity(new Intent(this, UpStatActivity.class))));
        list.addView(entry("离线缓存", "缓存文件与本地视频导入", () ->
                startActivity(new Intent(this, CacheActivity.class))));
        list.addView(entry("搜索", "视频 / UP 主", () ->
                startActivity(new Intent(this, SearchActivity.class))));
        list.addView(entry("设置 · 账号与备份", "播放器 / 界面 / 备份恢复", () ->
                startActivity(new Intent(this, SettingsActivity.class))));
        return root;
    }

    private long mid() {
        try {
            return Long.parseLong(Prefs.get("active_mid", "0"));
        } catch (Throwable t) {
            return 0;
        }
    }

    private View accountCard() {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 16));
        int pad = Ui.dp(this, 8);
        card.setPadding(pad, pad, pad, pad);
        card.setGravity(Gravity.CENTER_VERTICAL);

        ImageView face = new Cards.RoundImageView(this, 22);
        face.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(Prefs.get("active_avatar", ""), face, Ui.dp(this, 46));
        card.addView(face, Ui.lp(Ui.dp(this, 44), Ui.dp(this, 44)));

        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 9), 0, 0, 0);
        String name = Prefs.get("active_name", "");
        col.addView(Ui.bold(this, name.isEmpty() ? "未登录" : name, 12, Ui.TEXT));
        TextView sub = Ui.text(this, name.isEmpty() ? "点这里去登录" : "UID " + mid() + " · 点这里进个人主页", 8.5f, Ui.SUB);
        sub.setPadding(0, Ui.dp(this, 3), 0, 0);
        col.addView(sub);
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        card.setOnClickListener(v -> {
            if (name.isEmpty()) {
                startActivity(new Intent(this, LoginActivity.class));
            } else {
                Intent i = new Intent(this, MainActivity.class);
                i.putExtra("tab", 3);
                i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(i);
                finish();
            }
        });
        return card;
    }

    private View entry(String title, String sub, Runnable action) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.glass(this, 12));
        card.setPadding(Ui.dp(this, 9), Ui.dp(this, 7), Ui.dp(this, 9), Ui.dp(this, 7));
        card.addView(Ui.bold(this, title, 10.5f, Ui.TEXT));
        TextView s = Ui.text(this, sub, 8.5f, Ui.SUB);
        s.setPadding(0, Ui.dp(this, 2), 0, 0);
        card.addView(s);
        card.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, Ui.dp(this, 5), 0, 0);
        card.setLayoutParams(lp);
        return card;
    }
}
