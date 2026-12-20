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

import java.util.List;

/** 账号安全与隐私：登录设备、绑定、实名、注销、退出、缓存和数据入口。 */
public class SecurityActivity extends Activity {
    private LinearLayout body;
    private TextView status;

    public static Intent intent(Context c) {
        return new Intent(c, SecurityActivity.class);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        reload();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        TextView refresh = Ui.pill(this, "刷", false);
        refresh.setOnClickListener(v -> reload());
        page.addView(Ui.topBar(this, "账号安全", v -> finish(), refresh));
        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        body = Ui.col(this);
        body.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 16));
        scroll.addView(body);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void reload() {
        body.removeAllViews();
        status = Ui.text(this, "正在读取登录态…", 8, Ui.SUB);
        body.addView(status, Cards.fullWidth(this, 3));
        Ui.bg(() -> {
            Models.User u = null;
            String err = null;
            try {
                u = BiliApi.nav();
            } catch (Throwable t) {
                err = Ui.msg(t, "读取失败");
            }
            final Models.User user = u;
            final String e = err;
            Ui.ui(() -> {
                body.removeAllViews();
                if (user == null || !user.login) {
                    TextView empty = Cards.empty(this, e == null ? "还没登录" : e);
                    empty.setOnClickListener(v -> startActivity(new Intent(this, LoginActivity.class)));
                    body.addView(empty);
                } else {
                    body.addView(accountCard(user), Cards.fullWidth(this, 4));
                    body.addView(checks(user), Cards.fullWidth(this, 4));
                }
                body.addView(section("账号操作"));
                body.addView(row("切换账号", "扫码或粘贴，多账号并行", "user", v ->
                        startActivity(new Intent(this, AccountsActivity.class))));
                body.addView(row("扫码登录", "用扫码助手或截图识别", "qr", v ->
                        startActivity(new Intent(this, LoginActivity.class))));
                body.addView(row("网页登录", "内置 WebView 走官方登录", "server", v ->
                        startActivity(new Intent(this, WebLoginActivity.class))));
                body.addView(row("退出当前账号", "只退出当前登录", "exit", v -> logout()));
                body.addView(section("安全中心"));
                body.addView(link("登录设备管理", "查看并下线其他设备", "lock",
                        "https://passport.bilibili.com/account/home"));
                body.addView(link("修改密码", "跳转官方安全中心", "lock",
                        "https://passport.bilibili.com/account/home"));
                body.addView(link("绑定手机/邮箱", "换绑与验证", "sign",
                        "https://passport.bilibili.com/account/home"));
                body.addView(link("实名认证", "官方实名入口", "check",
                        "https://passport.bilibili.com/account/home"));
                body.addView(link("注销账号", "官方注销流程", "warn",
                        "https://passport.bilibili.com/account/home"));
                body.addView(link("隐私政策", "B 站隐私政策", "info",
                        "https://www.bilibili.com/blackboard/privacy-pc.html"));
                body.addView(link("用户协议", "B 站用户协议", "info",
                        "https://www.bilibili.com/blackboard/account-useragreement.html"));
                body.addView(link("社区规范", "社区规则与处罚说明", "info",
                        "https://www.bilibili.com/blackboard/activity-community-rules.html"));
                body.addView(section("本地清理"));
                body.addView(row("清空图片缓存", "封面/头像，不影响登录", "trash", v -> {
                    ImageLoader.clear();
                    Ui.toast(this, "图片缓存已清空");
                }));
                body.addView(row("清空接口缓存", "WBI 签名与指纹会重新获取", "refresh", v -> {
                    Prefs.remove("wbi_key");
                    Prefs.remove("buvid3");
                    Prefs.remove("buvid4");
                    Ui.toast(this, "接口缓存已清空");
                }));
                body.addView(row("清理临时文件", "下载残片与临时截图", "trash", v -> {
                    long n = CacheClean.clearTemp(this) + CacheClean.clearParts(this);
                    Ui.toast(this, "已清理 " + Ui.sizeText(n));
                }));
            });
        });
    }

    private View accountCard(Models.User u) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
        LinearLayout head = Ui.row(this);
        android.widget.ImageView face = new Cards.RoundImageView(this, 12);
        ImageLoader.load(u.face, face, Ui.dp(this, 36));
        head.addView(face, Ui.lp(Ui.dp(this, 36), Ui.dp(this, 36)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 8), 0, 0, 0);
        col.addView(Ui.bold(this, u.name.isEmpty() ? "未命名" : u.name, 11, Ui.TEXT));
        col.addView(Ui.text(this, "UID " + u.mid + " · Lv" + u.level + (u.vip ? " · 大会员" : ""), 8, Ui.SUB));
        col.addView(Ui.text(this, "硬币 " + Ui.num(u.coin) + " · B币 " + Ui.num(u.bcoin), 8, Ui.GOLD));
        head.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.addView(head);
        card.setOnClickListener(v -> startActivity(SpaceActivity.intent(this, u.mid, u.name)));
        return card;
    }

    private View checks(Models.User u) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.glass(this, 12));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        card.addView(Ui.bold(this, "安全检查", 9.5f, Ui.TEXT));
        java.util.List<Accounts.Account> as = Accounts.list();
        int stale = 0;
        for (Accounts.Account a : as) if (Accounts.stale(a)) stale++;
        int backups = Backup.files().size();
        long images = CacheClean.images(this);
        long total = CacheClean.total(this);
        long free = Downloader.freeBytes();
        boolean hasSession = Net.logged() && !Prefs.get("SESSDATA").isEmpty();
        boolean hasCsrf = !Prefs.get("bili_jct", "").isEmpty();
        checkRow(card, "登录态", u.login && hasSession ? "有效" : "缺失 SESSDATA，建议重登",
                u.login && hasSession);
        checkRow(card, "CSRF 令牌", hasCsrf ? "已就绪" : "缺失，写操作会失败", hasCsrf);
        checkRow(card, "账号数量", as.size() + " 个（失效 " + stale + "）", stale == 0);
        checkRow(card, "大会员", u.vip ? "有效 · " + date(u.vipDue) : "未开通或已到期", u.vip);
        checkRow(card, "本地备份", backups + " 份", backups > 0);
        checkRow(card, "图片缓存", Ui.sizeText(images), images < 30L * 1024 * 1024);
        checkRow(card, "全部缓存", Ui.sizeText(total), total < 200L * 1024 * 1024);
        checkRow(card, "剩余空间", Ui.sizeText(free), free > 500L * 1024 * 1024);
        checkRow(card, "当前版本", Update.myName(this), true);
        LinearLayout acts = Ui.row(this);
        TextView clean = Ui.button(this, "清理失效账号");
        clean.setOnClickListener(v -> cleanStale());
        acts.addView(clean, Ui.lp(0, Ui.dp(this, 26), 1));
        TextView tmp = Ui.button(this, "清缓存");
        tmp.setOnClickListener(v -> {
            long n = CacheClean.clearTemp(this) + CacheClean.clearParts(this) + CacheClean.clearImages(this);
            ImageLoader.clear();
            Ui.toast(this, "已清理 " + Ui.sizeText(n));
            reload();
        });
        acts.addView(tmp, Ui.lp(0, Ui.dp(this, 26), 1));
        card.addView(acts, Cards.fullWidth(this, 4));
        return card;
    }

    private void checkRow(LinearLayout card, String name, String value, boolean ok) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 3));
        row.addView(Ui.text(this, name, 8, Ui.SUB), Ui.lp(Ui.dp(this, 52), LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView v = Ui.text(this, value, 8, ok ? Ui.GREEN : Ui.RED);
        row.addView(v, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        row.addView(Ui.text(this, ok ? "✓" : "!", 9, ok ? Ui.GREEN : Ui.RED));
        card.addView(row);
    }

    private void cleanStale() {
        java.util.List<Accounts.Account> as = Accounts.list();
        int n = 0;
        for (int i = as.size() - 1; i >= 0; i--) {
            if (Accounts.stale(as.get(i))) {
                Accounts.remove(i);
                n++;
            }
        }
        Ui.toast(this, n == 0 ? "没有失效账号" : "已清理 " + n + " 个");
        reload();
    }

    private static String date(long ms) {
        if (ms <= 0) return "-";
        return new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(new java.util.Date(ms));
    }

    private View section(String title) {
        TextView t = Ui.text(this, title, 8.5f, Ui.SUB);
        t.setPadding(Ui.dp(this, 3), Ui.dp(this, 9), 0, Ui.dp(this, 3));
        return t;
    }

    private View row(String title, String sub, String icon, View.OnClickListener click) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 12));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        TextView ic = Ui.iconText(this, icon, "", 9, Ui.ACCENT);
        card.addView(ic, Ui.lp(Ui.dp(this, 22), Ui.dp(this, 22)));
        LinearLayout col = Ui.col(this);
        col.addView(Ui.bold(this, title, 9.5f, Ui.TEXT));
        if (sub != null && !sub.isEmpty()) col.addView(Ui.text(this, sub, 7.5f, Ui.SUB));
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.addView(Ui.text(this, "›", 12, Ui.SUB));
        card.setOnClickListener(click);
        return card;
    }

    private View link(String title, String sub, String icon, String url) {
        return row(title, sub, icon, v -> {
            try {
                Links.open(this, url);
            } catch (Throwable t) {
                Ui.copyToClipboard(this, url);
                Ui.toast(this, "没有浏览器，链接已复制");
            }
        });
    }


    private void logout() {
        Sheet.confirm(this, "退出当前账号", "只退出当前登录，其他账号保留", "退出", () -> {
            Ui.bg(() -> {
                try {
                    BiliApi.logout();
                } catch (Throwable ignored) {
                }
                Accounts.removeByMid(Prefs.getLong("active_mid", 0));
                Net.logout();
                Ui.ui(() -> {
                    Ui.toast(this, "已退出");
                    reload();
                });
            });
        });
    }

}
