package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** 我的数据看板：等级经验、硬币、粉丝关注、播放获赞、收藏与内容入口一页汇总。 */
public class DashboardActivity extends Activity {
    private LinearLayout body;
    private TextView status;
    private Models.User lastUser;
    private long[] lastStats;

    public static Intent intent(Context c) {
        return new Intent(c, DashboardActivity.class);
    }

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
        LinearLayout tools = Ui.row(this);
        TextView copy = Ui.pill(this, "复制", false);
        copy.setOnClickListener(v -> copySummary());
        TextView share = Ui.pill(this, "分享", false);
        share.setOnClickListener(v -> shareSummary());
        tools.addView(copy);
        tools.addView(share);
        page.addView(Ui.topBar(this, "数据看板", v -> finish(), tools));
        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        body = Ui.col(this);
        body.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 16));
        scroll.addView(body);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void load() {
        body.removeAllViews();
        status = Ui.text(this, "正在读取账号数据…", 8.5f, Ui.SUB);
        body.addView(status);
        Ui.bg(() -> {
            Models.User user = null;
            long[] stat = null;
            int favs = -1;
            String err = null;
            try {
                user = BiliApi.nav();
            } catch (Throwable t) {
                err = Ui.msg(t, "账号读取失败");
            }
            if (user != null && user.login) {
                try {
                    stat = BiliApi.upStat(user.mid);
                } catch (Throwable ignored) {
                }
                try {
                    List<Models.Item> fs = BiliApi.favoriteFolders(user.mid);
                    favs = fs == null ? -1 : fs.size();
                } catch (Throwable ignored) {
                }
            }
            final Models.User u = user;
            final long[] st = stat;
            final int fv = favs;
            final String e = err;
            Ui.ui(() -> {
                body.removeAllViews();
                lastUser = u;
                lastStats = st;
                if (u == null || !u.login) {
                    TextView empty = Cards.empty(this, e == null ? "还没登录，先扫码或粘贴登录" : e);
                    empty.setOnClickListener(v -> startActivity(new Intent(this, LoginActivity.class)));
                    body.addView(empty);
                    return;
                }
                body.addView(hero(u), Cards.fullWidth(this, 4));
                body.addView(metrics(u, st), Cards.fullWidth(this, 4));
                body.addView(progress(u), Cards.fullWidth(this, 4));
                body.addView(links(u, st, fv), Cards.fullWidth(this, 4));
                body.addView(quick(), Cards.fullWidth(this, 6));
                body.addView(Ui.text(this, "数据来自公开空间接口，不含收益与商单；点上方卡片可进对应页面。",
                        7.5f, Ui.SUB), Cards.fullWidth(this, 8));
            });
        });
    }

    private View hero(Models.User u) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
        LinearLayout row = Ui.row(this);
        ImageView face = new Cards.RoundImageView(this, 16);
        face.setBackgroundColor(Ui.BG2);
        ImageLoader.load(u.face, face, Ui.dp(this, 44));
        row.addView(face, Ui.lp(Ui.dp(this, 44), Ui.dp(this, 44)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 8), 0, 0, 0);
        col.addView(Ui.bold(this, Ui.ellipsis(u.name.isEmpty() ? "未命名" : u.name, 16), 12, Ui.TEXT));
        col.addView(Ui.text(this, "UID " + u.mid + " · Lv" + u.level
                + (u.vip ? " · 大会员" : ""), 8.5f, Ui.SUB));
        col.addView(Ui.text(this, "硬币 " + Ui.num(u.coin) + " · B币 " + Ui.num(u.bcoin), 8, Ui.GOLD));
        row.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.addView(row);
        card.setOnClickListener(v -> startActivity(SpaceActivity.intent(this, u.mid, u.name)));
        Ui.longPress(card, v -> {
            Sheet.list(this, "账号信息", new String[]{"复制昵称", "复制 UID", "复制空间链接"}, -1, w -> {
                if (w == 0) Ui.copyToClipboard(this, u.name);
                else if (w == 1) Ui.copyToClipboard(this, String.valueOf(u.mid));
                else Ui.copyToClipboard(this, "https://space.bilibili.com/" + u.mid);
            });
            return true;
        });
        return card;
    }

    private View metrics(Models.User u, long[] s) {
        LinearLayout grid = Ui.col(this);
        LinearLayout[] rows = new LinearLayout[2];
        for (int i = 0; i < 2; i++) {
            rows[i] = Ui.row(this);
            grid.addView(rows[i]);
        }
        String[] labels = {"粉丝", "关注", "播放", "获赞"};
        String[] values = {
                s == null || s[1] < 0 ? "-" : Ui.num(s[1]),
                s == null || s[2] < 0 ? "-" : Ui.num(s[2]),
                s == null || s[3] < 0 ? "-" : Ui.num(s[3]),
                s == null || s[4] < 0 ? "-" : Ui.num(s[4])
        };
        for (int i = 0; i < 4; i++) {
            rows[i / 2].addView(statCard(labels[i], values[i]), Ui.lp(0, Ui.dp(this, 46), 1));
        }
        return grid;
    }

    private View statCard(String label, String value) {
        LinearLayout col = Ui.col(this);
        col.setGravity(Gravity.CENTER);
        col.setBackground(Ui.glass(this, 12));
        col.addView(Ui.bold(this, value, 13, Ui.ACCENT));
        col.addView(Ui.text(this, label, 8, Ui.SUB));
        return col;
    }

    private View progress(Models.User u) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.glass(this, 12));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        LinearLayout head = Ui.row(this);
        head.addView(Ui.bold(this, "等级经验 Lv" + u.level, 9.5f, Ui.TEXT),
                Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        head.addView(Ui.text(this, Ui.num(u.exp) + " / " + Ui.num(u.expNext), 8, Ui.SUB));
        card.addView(head);
        ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        int pct = u.expNext <= 0 ? 100 : (int) Math.min(100, u.exp * 100 / u.expNext);
        pb.setProgress(pct);
        if (Build.VERSION.SDK_INT >= 21) {
            pb.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
        }
        card.addView(pb, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 3)));
        return card;
    }

    private View quick() {
        LinearLayout box = Ui.col(this);
        box.addView(Ui.text(this, "快捷入口", 8.5f, Ui.SUB), Cards.fullWidth(this, 3));
        String[] keys = {"popular", "rank", "livearea", "bangumi", "articlerank", "search",
                "explore", "settings", "about", "message"};
        LinearLayout row = null;
        for (int i = 0; i < keys.length; i++) {
            if (i % 3 == 0) {
                row = Ui.row(this);
                box.addView(row, Cards.fullWidth(this, 3));
            }
            TextView chip = Ui.button(this, Menu.label(keys[i]));
            final String k = keys[i];
            chip.setOnClickListener(v -> Menu.open(this, k));
            row.addView(chip, Ui.lp(0, Ui.dp(this, 28), 1));
        }
        return box;
    }

    private String summaryText() {
        return "BiliWatch 数据看板\n等级 Lv" + lastUser.level + " · 经验 " + lastUser.exp + "/" + lastUser.expNext
                + "\n硬币 " + lastUser.coin + " · B币 " + lastUser.bcoin
                + "\n粉丝 " + (lastStats == null ? "-" : lastStats[1])
                + " · 关注 " + (lastStats == null ? "-" : lastStats[2])
                + "\n播放 " + (lastStats == null ? "-" : lastStats[3])
                + " · 获赞 " + (lastStats == null ? "-" : lastStats[4])
                + "\nhttps://space.bilibili.com/" + lastUser.mid;
    }

    private void copySummary() {
        if (lastUser == null || lastUser.mid == 0) {
            Ui.toast(this, "先登录");
            return;
        }
        Ui.copyToClipboard(this, summaryText());
    }

    private void shareSummary() {
        if (lastUser == null || lastUser.mid == 0) {
            Ui.toast(this, "先登录");
            return;
        }
        android.content.Intent send = new android.content.Intent(android.content.Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(android.content.Intent.EXTRA_TEXT, summaryText());
        startActivity(android.content.Intent.createChooser(send, "分享数据"));
    }

    private View links(Models.User u, long[] s, int favs) {
        LinearLayout box = Ui.col(this);
        String[][] rows = {
                {"创作中心", "投稿 " + (s == null || s[0] < 0 ? "-" : Ui.num(s[0])) + " 个", "edit"},
                {"收藏夹", favs < 0 ? "读取失败" : favs + " 个", "star"},
                {"稍后再看", "离线队列同样可看", "clock"},
                {"观看历史", "继续上次进度", "clock"},
                {"我的关注", "含分组与批量管理", "user"},
                {"我的粉丝", "粉丝列表与空间", "user"},
                {"粉丝勋章", "等级与亲密度", "star"},
                {"充电榜", "本月支持者", "good"},
                {"我的动态", "投稿与图文", "spark"},
                {"账号切换", "多账号并行", "user"}
        };
        for (String[] r : rows) {
            LinearLayout row = Ui.row(this);
            row.setBackground(Ui.stroke(Ui.BG2, Ui.LINE, 10, this));
            row.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
            row.setLayoutParams(Cards.fullWidth(this, 3));
            row.addView(Ui.text(this, r[0], 9.5f, Ui.TEXT), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            row.addView(Ui.text(this, r[1], 8, Ui.SUB));
            row.addView(Ui.text(this, "›", 12, Ui.SUB));
            row.setOnClickListener(v -> open(r[0], u));
            box.addView(row);
        }
        return box;
    }

    private void open(String label, Models.User u) {
        switch (label) {
            case "创作中心":
                startActivity(CreatorActivity.intent(this));
                break;
            case "收藏夹":
                startActivity(FeedActivity.intent(this, "favfolders", "收藏夹", u.mid, ""));
                break;
            case "稍后再看":
                startActivity(FeedActivity.intent(this, "watchlater", "稍后再看", 0, ""));
                break;
            case "观看历史":
                startActivity(FeedActivity.intent(this, "history", "观看历史", 0, ""));
                break;
            case "我的关注":
                startActivity(FeedActivity.intent(this, "follow", "我的关注", u.mid, ""));
                break;
            case "我的粉丝":
                startActivity(FeedActivity.intent(this, "fans", "我的粉丝", u.mid, ""));
                break;
            case "粉丝勋章":
                startActivity(MedalActivity.intent(this));
                break;
            case "充电榜":
                startActivity(ElectricActivity.intent(this, u.mid, u.name));
                break;
            case "我的动态":
                startActivity(SpaceActivity.intent(this, u.mid, u.name));
                break;
            case "账号切换":
                startActivity(new Intent(this, AccountsActivity.class));
                break;
            default:
                break;
        }
    }
}
