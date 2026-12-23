package com.bili.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.List;

/**
 * 账号中心：多账号切换、Cookie 导入、扫码登录、全应用备份与恢复。
 * 备份文件同时兼容通用 rebili.accounts(v1) 结构，可直接互相导入导出。
 */
public class AccountsActivity extends Activity {
    private LinearLayout list;
    private LinearLayout dataBox;
    private LinearLayout acctBox;
    /** 每个账号的公开概况：等级 / 关注 / 粉丝，按 mid 缓存。 */
    private final java.util.Map<Long, long[]> stats = new java.util.HashMap<>();
    private boolean statsOpen;
    private boolean statsLoading;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        Backup.bootstrap(this);
        setContentView(build());
        statsOpen = Prefs.getInt("acct_stats_open", 1) == 1;
        render();
        hydrate();
        loadStats();
        loadData();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        page.addView(Ui.topBar(this, "我的账号", v -> finish(), null));
        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 22));
        dataBox = Ui.col(this);
        list.addView(dataBox);
        acctBox = Ui.col(this);
        list.addView(acctBox);
        scroll.addView(list, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    /** 一行概括：Lv5 · 关注 12 · 粉丝 34；没读到就显示读取中。 */
    private String statLine(long mid) {
        long[] st = stats.get(mid);
        if (st == null) return statsLoading ? "读取中…" : "Lv- · 关注 - · 粉丝 -";
        return (st[0] >= 0 ? "Lv" + st[0] : "Lv-")
                + (st[1] >= 0 ? " · 关注 " + Ui.num(st[1]) : " · 关注 -")
                + (st[2] >= 0 ? " · 粉丝 " + Ui.num(st[2]) : " · 粉丝 -");
    }

    /** 逐个拉各账号的公开概况（不需要切 Cookie），拉完刷新列表。 */
    private void loadStats() {
        if (statsLoading) return;
        statsLoading = true;
        Ui.bg(() -> {
            List<Accounts.Account> all = Accounts.list();
            Accounts.Account cur = Accounts.current();
            if (cur != null) {
                boolean in = false;
                for (Accounts.Account a : all) if (a.mid == cur.mid) in = true;
                if (!in) all.add(0, cur);
            }
            boolean got = false;
            for (Accounts.Account a : all) {
                if (a.mid <= 0 || stats.containsKey(a.mid)) continue;
                long[] st = BiliApi.briefStat(a.mid);
                if (st[0] >= 0 || st[1] >= 0 || st[2] >= 0) {
                    stats.put(a.mid, st);
                    got = true;
                }
            }
            final boolean changed = got;
            Ui.ui(() -> {
                statsLoading = false;
                if (isFinishing()) return;
                if (changed) render();
                else render();
            });
        });
    }

    /** 补齐缺失的昵称/头像，回来后再刷一遍列表。 */
    private void hydrate() {
        Ui.bg(() -> {
            Accounts.hydrateAll();
            Ui.ui(this::render);
        });
    }

    private void render() {
        acctBox.removeAllViews();
        Accounts.Account cur = Accounts.current();
        acctBox.addView(Cards.section(this, cur == null ? "当前：未登录" : "当前：" + cur.name));
        acctBox.addView(multiCard());

        // 一键展开/折叠各账号的等级、关注、粉丝
        LinearLayout foldBar = Ui.row(this);
        foldBar.setPadding(0, Ui.dp(this, 4), 0, 0);
        TextView who = Ui.text(this, statsLoading ? "正在读取账号数据…" : "等级 / 关注 / 粉丝",
                8.5f, Ui.SUB);
        foldBar.addView(who, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView fold = Ui.pill(this, statsOpen ? "一键折叠" : "一键展开", false);
        fold.setOnClickListener(v -> {
            statsOpen = !statsOpen;
            Prefs.setInt("acct_stats_open", statsOpen ? 1 : 0);
            render();
        });
        foldBar.addView(fold, Ui.lp(Ui.dp(this, 58), Ui.dp(this, 22)));
        acctBox.addView(foldBar, Cards.fullWidth(this, 4));

        List<Accounts.Account> all = Accounts.list();
        if (cur != null) {
            boolean inList = false;
            for (Accounts.Account a : all) if (a.mid == cur.mid) inList = true;
            if (!inList) all.add(0, cur);
        }
        for (int i = 0; i < all.size(); i++) {
            final int idx = i;
            Accounts.Account a = all.get(i);
            LinearLayout card = Ui.row(this);
            card.setBackground(Ui.glass(this, 14));
            card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
            ImageView face = new Cards.RoundImageView(this, 12);
            face.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
            ImageLoader.load(a.avatar, face, Ui.dp(this, 40));
            card.addView(face, Ui.lp(Ui.dp(this, 38), Ui.dp(this, 38)));
            LinearLayout col = Ui.col(this);
            col.setPadding(Ui.dp(this, 8), 0, 0, 0);
            col.addView(Ui.bold(this, a.name, 10.5f, Ui.TEXT));
            col.addView(Ui.text(this, "UID " + a.mid, 8.5f, Ui.SUB));
            final TextView stv = Ui.text(this, statLine(a.mid), 8.5f, Ui.SUB);
            stv.setPadding(0, Ui.dp(this, 2), 0, 0);
            stv.setVisibility(statsOpen ? View.VISIBLE : View.GONE);
            stv.setOnClickListener(v -> stv.setVisibility(
                    stv.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
            col.addView(stv);
            card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            boolean active = cur != null && cur.mid == a.mid;
            if (Multi.on()) {
                boolean pri = a.mid == Multi.primary() && a.mid > 0;
                if (pri) col.addView(Ui.text(this, "主账号 · 首页推荐按此账号", 8, Ui.ACCENT));
                TextView tag = Ui.pill(this, Multi.picked(a.mid) ? "已选" : "选", Multi.picked(a.mid));
                tag.setOnClickListener(v -> {
                    Multi.pick(a.mid);
                    render();
                });
                card.addView(tag, Ui.lp(Ui.dp(this, 44), Ui.dp(this, 24)));
                card.setOnClickListener(v -> {
                    Multi.setPrimary(a.mid);
                    Ui.toast(this, "主账号：" + a.name);
                    render();
                });
            } else {
                TextView tag = Ui.pill(this, active ? "当前" : "切换", active);
                if (!active) {
                    tag.setOnClickListener(v -> {
                        Accounts.active(idx);
                        Ui.toast(this, "已切换到 " + a.name);
                        recreate();
                    });
                } else {
                    tag.setOnClickListener(v -> Ui.toast(this, "已经是当前账号"));
                }
                card.addView(tag, Ui.lp(Ui.dp(this, 44), Ui.dp(this, 24)));
            }
            Ui.longPress(card, v -> {
                confirmRemove(idx, a.name);
                return true;
            });
            acctBox.addView(card, Cards.fullWidth(this, 5));
        }
        if (all.isEmpty()) acctBox.addView(Cards.empty(this, "还没有账号，往下扫码或粘贴"));

        acctBox.addView(button("全部账号签到",
                v -> startActivity(CheckinActivity.intent(this))));
        acctBox.addView(button("一键互关（已关注跳过）", v -> confirmMutualFollow()));
        acctBox.addView(Cards.section(this, "登录与导入"));
        acctBox.addView(button("登录中心",
                v -> startActivity(new Intent(this, LoginActivity.class))));
        acctBox.addView(button("网页登录（账号密码）",
                v -> startActivity(new Intent(this, WebLoginActivity.class))));
        if (!Prefs.get("SESSDATA").isEmpty()) {
            acctBox.addView(button("查看登录信息", v -> showLoginInfo()));
            acctBox.addView(button("退出当前账号", v -> confirmLogout()));
        }
        acctBox.addView(button("粘贴 Cookie 或 JSON",
                v -> showImportDialog()));
        acctBox.addView(button("从剪贴板恢复", v -> restoreClipboard()));

        acctBox.addView(Cards.section(this, "备份与恢复"));
        acctBox.addView(button("备份账号与设置", v -> {
            String r = Backup.doBackup();
            Ui.toast(this, r);
            render();
        }));
        acctBox.addView(button("导出账号表（JSON）", v -> {
            Ui.toast(this, Backup.doAccountBackup());
            render();
        }));
        acctBox.addView(button("从备份文件恢复", v -> pickBackupFile()));
        acctBox.addView(button("备份目录说明", v -> Ui.toast(this,
                "备份保存在：" + Backup.dir().getAbsolutePath()
                        + "\n可复制到其它设备恢复。")));

        TextView foot = Ui.text(this, "长按删 · 勿外传", 8, Ui.SUB);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, Ui.dp(this, 10), 0, 0);
        acctBox.addView(foot);
    }

    /** 当前账号的等级 / 硬币 / 粉丝等数据，直接铺在账号列表上方。 */
    private void loadData() {
        if (dataBox == null) return;
        dataBox.addView(Cards.section(this, "账号数据"));
        Ui.bg(() -> {
            Models.User nav = null;
            Models.User acc = null;
            long[] stat = null;
            String err = null;
            try {
                nav = BiliApi.nav();
            } catch (Throwable t) {
                err = Ui.msg(t, "账号数据读取失败");
            }
            if (nav != null && nav.login) {
                try {
                    acc = BiliApi.account();
                } catch (Throwable ignored) {
                }
                try {
                    stat = BiliApi.upStat(nav.mid);
                } catch (Throwable ignored) {
                }
            }
            final Models.User fn = nav;
            final Models.User fa = acc;
            final long[] fs = stat;
            final String fe = err;
            Ui.ui(() -> {
                dataBox.removeAllViews();
                if (fn == null || !fn.login) {
                    dataBox.setVisibility(View.GONE);
                    return;
                }
                dataBox.setVisibility(View.VISIBLE);
                dataBox.addView(Cards.section(this, "账号数据"));
                renderData(fn, fa, fs);
            });
        });
    }

    /** 每日经验：进页面自动领一次，点卡片可重领/重试。 */
    private void addDaily(LinearLayout dataBox) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.glass(this, 12));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        LinearLayout head = Ui.row(this);
        head.addView(Ui.bold(this, "每日经验", 10, Ui.TEXT), Ui.lp(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        final TextView state = Ui.text(this, "领取中…", 8.5f, Ui.SUB);
        head.addView(state);
        card.addView(head);
        final TextView tasks = Ui.text(this, "登录/观看/投币/分享/邮箱", 8, Ui.SUB);
        tasks.setPadding(0, Ui.dp(this, 3), 0, 0);
        card.addView(tasks);
        card.setOnClickListener(v -> pullDaily(state, tasks));
        dataBox.addView(card, Cards.fullWidth(this, 5));
        pullDaily(state, tasks);
    }

    private void pullDaily(TextView state, TextView tasks) {
        if (!Net.logged()) {
            state.setText(Lang.t("未登录"));
            return;
        }
        state.setText(Lang.t("领取中…"));
        state.setTextColor(Ui.SUB);
        Ui.bg(() -> {
            String text = null;
            int count = 0;
            String err = null;
            try {
                BiliApi.ExpTask t = BiliApi.expReward();
                count = t.count();
                text = t.text();
            } catch (Throwable e) {
                err = Ui.msg(e, "领取失败");
            }
            final String body = text;
            final int n = count;
            final String msg = err;
            Ui.ui(() -> {
                if (isFinishing()) return;
                if (msg != null) {
                    state.setText(Lang.t("点我重试"));
                    state.setTextColor(Ui.SUB);
                    tasks.setText(msg);
                    return;
                }
                state.setText(n >= 6 ? "今日已领完" : "已领 " + n + "/6");
                state.setTextColor(n >= 6 ? Ui.GOLD : Ui.ACCENT);
                tasks.setText(body);
            });
        });
    }

    private void renderData(Models.User u, Models.User acc, long[] stat) {
        LinearLayout hero = Ui.row(this);
        hero.setBackground(Ui.glass(this, 14));
        hero.setPadding(Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9));
        ImageView face = new Cards.RoundImageView(this, 22);
        face.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(u.face, face, Ui.dp(this, 24));
        hero.addView(face, Ui.lp(Ui.dp(this, 42), Ui.dp(this, 42)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 8), 0, 0, 0);
        col.addView(Ui.bold(this, u.name, 11.5f, Ui.TEXT));
        col.addView(Ui.text(this, "UID " + u.mid
                + (acc != null && !acc.rank.isEmpty() ? " · " + acc.rank : ""), 8, Ui.SUB));
        LinearLayout tags = Ui.row(this);
        tags.setPadding(0, Ui.dp(this, 3), 0, 0);
        TextView lvTag = Ui.text(this, "LV" + u.level, 8, 0xFFFFFFFF);
        lvTag.setGravity(Gravity.CENTER);
        lvTag.setBackground(Ui.round(Ui.ACCENT, 8, this));
        lvTag.setPadding(Ui.dp(this, 6), Ui.dp(this, 2), Ui.dp(this, 6), Ui.dp(this, 2));
        tags.addView(lvTag);
        TextView vip = Ui.text(this, u.vip ? "大会员" : "非大会员", 8, u.vip ? Ui.GOLD : Ui.SUB);
        vip.setPadding(Ui.dp(this, 6), Ui.dp(this, 2), Ui.dp(this, 6), Ui.dp(this, 2));
        vip.setBackground(Ui.stroke(0x14FFFFFF, u.vip ? 0x66F3C56B : 0x33FFFFFF, 8, this));
        tags.addView(vip);
        col.addView(tags);
        hero.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        dataBox.addView(hero, Cards.fullWidth(this, 4));

        LinearLayout expCard = Ui.col(this);
        expCard.setBackground(Ui.glass(this, 12));
        expCard.setPadding(Ui.dp(this, 9), Ui.dp(this, 7), Ui.dp(this, 9), Ui.dp(this, 7));
        LinearLayout expHead = Ui.row(this);
        expHead.addView(Ui.bold(this, "等级经验", 10, Ui.TEXT), Ui.lp(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        expHead.addView(Ui.text(this, u.exp + " / " + u.expNext, 9, Ui.ACCENT));
        expCard.addView(expHead);
        LinearLayout track = Ui.row(this);
        track.setBackground(Ui.round(0x26FFFFFF, 4, this));
        View fill = new View(this);
        fill.setBackground(Ui.round(Ui.ACCENT, 4, this));
        float ratio = u.expNext <= 0 ? 0f : (float) u.exp / (float) u.expNext;
        ratio = Math.max(0.02f, Math.min(1f, ratio));
        track.addView(fill, Ui.lp(0, Ui.dp(this, 5), ratio));
        View rest = new View(this);
        track.addView(rest, Ui.lp(0, Ui.dp(this, 5), 1f - ratio));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 5));
        tlp.setMargins(0, Ui.dp(this, 4), 0, 0);
        expCard.addView(track, tlp);
        long gap = u.expNext - u.exp;
        expCard.addView(Ui.text(this, "距离 LV" + (u.level + 1) + " 还差 " + (gap > 0 ? gap : 0) + " 经验",
                8, Ui.SUB));
        dataBox.addView(expCard, Cards.fullWidth(this, 5));
        addDaily(dataBox);

        LinearLayout grid = Ui.row(this);
        grid.addView(statCell("硬币", String.valueOf(u.bcoin), "个"));
        grid.addView(statCell("B币", String.valueOf(u.coin), "元"));
        grid.addView(statCell("粉丝", stat != null && stat[1] >= 0 ? String.valueOf(stat[1]) : "-", "人"));
        grid.addView(statCell("关注", stat != null && stat[2] >= 0 ? String.valueOf(stat[2]) : "-", "人"));
        dataBox.addView(grid, Cards.fullWidth(this, 5));

        if (acc != null) {
            LinearLayout info = Ui.col(this);
            info.setBackground(Ui.glass(this, 12));
            info.setPadding(Ui.dp(this, 9), Ui.dp(this, 7), Ui.dp(this, 9), Ui.dp(this, 7));
            info.addView(Ui.bold(this, "资料", 10, Ui.TEXT));
            info.addView(kv("签名", acc.sign.isEmpty() ? "（空）" : acc.sign));
            info.addView(kv("生日", acc.birthday.isEmpty() ? "未设置" : acc.birthday));
            info.addView(kv("会员", u.vip ? "大会员 · 到期 " + date(u.vipDue) : "未开通大会员"));
            dataBox.addView(info, Cards.fullWidth(this, 5));
        }
    }

    private LinearLayout statCell(String label, String value, String unit) {
        LinearLayout c = Ui.col(this);
        c.setBackground(Ui.glass(this, 10));
        c.setPadding(Ui.dp(this, 5), Ui.dp(this, 6), Ui.dp(this, 5), Ui.dp(this, 6));
        c.setGravity(Gravity.CENTER);
        TextView v = Ui.bold(this, value, 12.5f, Ui.TEXT);
        v.setGravity(Gravity.CENTER);
        c.addView(v);
        TextView l = Ui.text(this, label + "（" + unit + "）", 8f, Ui.SUB);
        l.setGravity(Gravity.CENTER);
        c.addView(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(this, 2), 0, Ui.dp(this, 2), 0);
        c.setLayoutParams(lp);
        return c;
    }

    private View kv(String k, String v) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 3), 0, 0);
        row.addView(Ui.text(this, k, 8, Ui.SUB), Ui.lp(Ui.dp(this, 32),
                LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView tv = Ui.text(this, v, 8.5f, Ui.TEXT);
        row.addView(tv, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private String date(long ms) {
        if (ms <= 0) return "未知";
        return new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.CHINA)
                .format(new java.util.Date(ms));
    }

    /** 多账号模式开关：选主账号 + 参与批量操作的账号。 */
    private View multiCard() {
        final boolean on = Multi.on();
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.glass(this, 12));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        LinearLayout head = Ui.row(this);
        head.addView(Ui.bold(this, "多账号模式", 10, Ui.TEXT), Ui.lp(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView sw = Ui.pill(this, on ? "已开启" : "关闭", on);
        sw.setOnClickListener(v -> {
            Multi.setOn(!on);
            render();
        });
        head.addView(sw, Ui.lp(Ui.dp(this, 52), Ui.dp(this, 24)));
        card.addView(head);
        String tip;
        if (!on) {
            tip = "开启后，点赞/评论/收藏/分享/关注会同时作用于选中的账号";
        } else {
            Accounts.Account p = null;
            for (Accounts.Account a : Accounts.list()) if (a.mid == Multi.primary()) p = a;
            tip = "主账号：" + (p == null ? "未选" : p.name)
                    + " · 已选 " + Multi.targets().size() + " 个\n点账号行设主账号，点右侧勾选参与账号";
        }
        TextView tv = Ui.text(this, tip, 8, Ui.SUB);
        tv.setPadding(0, Ui.dp(this, 3), 0, 0);
        card.addView(tv);
        if (on) card.addView(opGrid());
        return card;
    }

    /** 批量功能开关：两列一组，点一下开/关该功能是否同时作用于所有选中账号。 */
    private View opGrid() {
        LinearLayout box = Ui.col(this);
        TextView head = Ui.text(this, "参与批量的功能（点一下切换）", 8, Ui.SUB);
        head.setPadding(0, Ui.dp(this, 5), 0, 0);
        box.addView(head);
        LinearLayout row = null;
        int n = 0;
        String[] ops = Multi.OPS;
        for (int i = 0; i < ops.length; i += 2) {
            final String key = ops[i], label = ops[i + 1];
            if (n % 2 == 0) {
                row = Ui.row(this);
                row.setPadding(0, Ui.dp(this, 2), 0, 0);
                box.addView(row);
            }
            final boolean on = Multi.opOn(key);
            TextView pill = Ui.pill(this, label + (on ? " 开" : " 关"), on);
            pill.setOnClickListener(v -> {
                Multi.opSet(key, !on);
                render();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 22), 1f);
            if (n % 2 == 0) lp.rightMargin = Ui.dp(this, 3);
            row.addView(pill, lp);
            n++;
        }
        return box;
    }

    /** 账号之间互相关注：只补没关注的，逐对限速，可中途取消。 */
    private void confirmMutualFollow() {
        final List<Accounts.Account> all = Accounts.list();
        int n = 0;
        for (Accounts.Account a : all) if (a.mid > 0 && a.cookies != null && !a.cookies.isEmpty()) n++;
        if (n < 2) {
            Ui.toast(this, "至少要有 2 个已登录账号");
            return;
        }
        final int total = n * (n - 1);
        new AlertDialog.Builder(this)
                .setTitle("一键互关")
                .setMessage("共 " + n + " 个已登录账号，需要判断 " + total + " 对关系。\n"
                        + "已经关注（含互关）的会跳过，只关注没关注的。\n"
                        + "逐对之间有约 1 秒间隔，耗时约 " + Math.max(1, total) + " 秒，可随时取消。")
                .setPositiveButton("开始", (d, w) -> startMutualFollow())
                .setNegativeButton("取消", null)
                .show();
    }

    private void startMutualFollow() {
        final TextView msg = Ui.text(this, "准备中…", 9.5f, Ui.TEXT);
        msg.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        final boolean[] stop = {false};
        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("互关中")
                .setView(msg)
                .setNegativeButton("中断", (d, w) -> stop[0] = true)
                .setCancelable(false)
                .create();
        dlg.show();
        final long[] last = {0};
        new Thread(() -> {
            MutualFollow.Result r = MutualFollow.run(new MutualFollow.Progress() {
                @Override
                public void onProgress(String line, int done, int total) {
                    if (System.currentTimeMillis() - last[0] < 260 && done < total) return;
                    last[0] = System.currentTimeMillis();
                    final String s = done + "/" + total + "\n" + line;
                    Ui.ui(() -> msg.setText(s));
                }

                @Override
                public boolean cancelled() {
                    return stop[0];
                }
            });
            Ui.ui(() -> {
                if (dlg.isShowing()) dlg.dismiss();
                new AlertDialog.Builder(this)
                        .setTitle("互关完成")
                        .setMessage(r.summary())
                        .setPositiveButton("好", null)
                        .show();
                render();
            });
        }, "mutual-follow").start();
    }

    private View button(String text, View.OnClickListener click) {
        TextView b = Ui.accentButton(this, text);
        b.setOnClickListener(click);
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 30));
        lp.setMargins(0, Ui.dp(this, 5), 0, 0);
        b.setLayoutParams(lp);
        return b;
    }

    private void confirmRemove(int index, String name) {
        Sheet.confirm(this, "删除账号", "从本机移除「" + name + "」的登录信息？", "删除", () -> {
            Accounts.remove(index);
            if (Accounts.list().isEmpty()) Net.logout();
            render();
        });
    }

    private void showImportDialog() {
        EditText et = new EditText(this);
        et.setHint("贴 JSON 或整串 Cookie");
        et.setTextSize(9);
        et.setBackground(Ui.stroke(0x14FFFFFF, 0x33FFFFFF, 10, this));
        et.setGravity(Gravity.TOP | Gravity.START);
        et.setMinLines(3);
        et.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && cm.hasPrimaryClip()) {
            ClipData clip = cm.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0) {
                CharSequence cs = clip.getItemAt(0).coerceToText(this);
                if (cs != null && cs.length() > 20) et.setText(cs.toString());
            }
        }
        ScrollView sc = Ui.scrollView(this);
        sc.addView(et);
        Sheet.confirmView(this, "导入账号", sc, "导入", () -> {
            String r = Backup.restore(et.getText().toString());
            Ui.toast(this, r);
            render();
        });
    }

    private void showLoginInfo() {
        TextView tv = new TextView(this);
        tv.setTextSize(8.5f);
        tv.setTextColor(Ui.TEXT);
        Ui.selectable(tv);
        tv.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        tv.setText(BiliApi.loginInfo()
                + "\n\n本页含登录凭证，仅自己可见。");
        ScrollView sc = Ui.scrollView(this);
        sc.addView(tv);
        Sheet.view(this, "登录信息", sc, "复制", () -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("login", BiliApi.loginInfo()));
            Ui.toast(this, "已复制到剪贴板");
        });
    }

    private void confirmLogout() {
        Sheet.confirm(this, "退出登录", "退出后需重登", "退出", () -> {
            Ui.bg(() -> {
                BiliApi.logout();
                Ui.ui(() -> {
                    Ui.toast(this, "已退出登录");
                    render();
                });
            });
        });
    }

    private void restoreClipboard() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null || !cm.hasPrimaryClip()) {
            Ui.toast(this, "剪贴板为空");
            return;
        }
        ClipData clip = cm.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) {
            Ui.toast(this, "剪贴板为空");
            return;
        }
        CharSequence cs = clip.getItemAt(0).coerceToText(this);
        String r = Backup.restore(cs == null ? "" : cs.toString());
        Ui.toast(this, r);
        render();
    }

    private void pickBackupFile() {
        final List<File> files = Backup.files();
        if (files.isEmpty()) {
            Ui.toast(this, "还没有备份文件：" + Backup.dir().getAbsolutePath());
            return;
        }
        String[] names = new String[files.size()];
        for (int i = 0; i < files.size(); i++) names[i] = files.get(i).getName();
        Sheet.list(this, "选择备份", names, -1, i -> {
            String text = Backup.read(files.get(i));
                    String r = Backup.restore(text);
                    Ui.toast(this, r);
            render();
        });
    }
}
