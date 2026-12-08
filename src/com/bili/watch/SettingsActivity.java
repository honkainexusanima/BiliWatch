package com.bili.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** 全应用设置：播放、界面、评论、网络、账号（含备份/恢复）、关于。 */
public class SettingsActivity extends Activity {
    private LinearLayout list;

    @Override
    protected void onResume() {
        super.onResume();
        if (Ui.scaleDirty(this)) recreate();
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        render();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        page.addView(Ui.topBar(this, "设置", v -> finish(), null));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 12));
        scroll.addView(list, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void render() {
        list.removeAllViews();
        list.addView(Cards.section(this, "账号"));

        LinearLayout acc = Ui.col(this);
        acc.setBackground(Ui.glass(this, 14));
        acc.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
        Accounts.Account cur = Accounts.current();
        acc.addView(Ui.bold(this, cur == null ? "未登录" : cur.name, 11.5f, Ui.TEXT));
        acc.addView(Ui.text(this, cur == null ? "登录后可同步关注/历史/收藏" :
                ("UID " + cur.mid + " · 已保存 " + Accounts.list().size() + " 个账号"), 8.5f, Ui.SUB));
        acc.setOnClickListener(v -> startActivity(new Intent(this, AccountsActivity.class)));
        list.addView(acc, Cards.fullWidth(this, 4));

        list.addView(row("账号与备份", Accounts.list().size() + " 个账号 · 备份/恢复",
                v -> startActivity(new Intent(this, AccountsActivity.class))));
        list.addView(row("扫码登录", "用手机端哔哩哔哩扫二维码",
                v -> startActivity(new Intent(this, LoginActivity.class))));

        list.addView(Cards.section(this, "播放器"));
        list.addView(row("默认清晰度", qualityLabel(), v -> pickQuality()));
        list.addView(toggleRow("洗脑循环", "loop_play", false));
        list.addView(row("默认倍速", Prefs.get("speed", "1.0") + "×", v -> pickSpeed()));
        list.addView(toggle("长按倍速（2×）", "speed_longpress", true));
        list.addView(toggle("从上次进度继续", "resume_play", true));
        list.addView(toggle("播放器自动横屏", "auto_landscape", true));
        list.addView(toggle("线路失败自动换线", "auto_backup", true));
        list.addView(toggle("后台播放（息屏继续）", "bg_play", false));
        list.addView(row("跳过片头", Prefs.getInt("skip_start", 0) == 0 ? "关闭"
                : Prefs.getInt("skip_start", 0) + " 秒", v -> pickNumber("skip_start", "跳过片头",
                new int[]{0, 3, 5, 10}, "秒")));
        list.addView(row("跳过片尾", Prefs.getInt("skip_end", 0) == 0 ? "关闭"
                : Prefs.getInt("skip_end", 0) + " 秒", v -> pickNumber("skip_end", "跳过片尾",
                new int[]{0, 5, 10, 15}, "秒")));

        list.addView(Cards.section(this, "弹幕"));
        list.addView(row("弹幕行数", Prefs.getInt("dm_lines", 8) + " 行",
                v -> pickNumber("dm_lines", "弹幕行数", new int[]{6, 8, 10, 12}, "行")));
        list.addView(row("弹幕速度", Prefs.getInt("dm_speed", 100) + "%",
                v -> pickNumber("dm_speed", "弹幕速度", new int[]{60, 80, 100, 120}, "%")));
        list.addView(row("弹幕不透明度", Prefs.getInt("dm_alpha", 100) + "%",
                v -> pickNumber("dm_alpha", "弹幕不透明度", new int[]{40, 60, 80, 100}, "%")));
        list.addView(row("弹幕字号", "第 " + Prefs.getInt("dm_size", 8) + " 级",
                v -> pickNumber("dm_size", "弹幕字号", new int[]{7, 8, 9, 10}, "号")));

        list.addView(Cards.section(this, "界面"));
        list.addView(row("界面大小", Math.round(Ui.getUiScale(this) * 100) + "%", v -> pickUiScale()));
        list.addView(row("字体大小", Math.round(Ui.getFontScale(this) * 100) + "%", v -> pickFontScale()));
        list.addView(toggle("圆屏适配", "round_screen", false));
        list.addView(row("界面边距", "横向 " + Prefs.getInt("pad_h", 0) + "% / 纵向 "
                + Prefs.getInt("pad_v", 0) + "%", v -> pickPadding()));
        list.addView(row("显示密度", Prefs.get("density_mode", "跟随系统"), v -> pickDensity()));
        list.addView(row("主题", Ui.isLight() ? "浅色" : "深色", v -> {
            Prefs.setBool("light", !Ui.isLight());
            Ui.applyMetrics(this);
            recreate();
        }));

        list.addView(Cards.section(this, "评论区"));
        list.addView(toggle("显示评论 IP 属地", "show_ip", false));
        list.addView(toggle("举报入口（举报神力）", "show_report", true));
        list.addView(toggle("热评排序（否则按时间）", "reply_hot", true));

        list.addView(Cards.section(this, "存储"));
        list.addView(row("存储与缓存", CacheClean.text(CacheClean.total(this))
                + " · 自动：" + CacheClean.shortLabel(),
                v -> startActivity(new android.content.Intent(this, CacheActivity.class))));

        list.addView(Cards.section(this, "网络"));
        list.addView(toggle("强制 HTTPS", "https_only", true));
        list.addView(row("清空接口缓存", "wbi 签名 / 指纹会重新获取", v -> {
            Prefs.remove("wbi_key");
            Prefs.remove("buvid3");
            Prefs.remove("buvid4");
            Ui.toast(this, "已清空，下次请求会重新获取");
            render();
        }));

        list.addView(Cards.section(this, "关于"));
        list.addView(row("版本", "BiliWatch " + Update.myName(this) + " · " + apkSize(), v ->
                Ui.toast(this, "BiliWatch " + Update.myName(this) + " · 评论/动态/私信可发图与表情")));
        list.addView(row("检查更新", "通过 GitHub 读版本清单，有新版可直接下载安装",
                v -> Update.manual(this)));
        list.addView(row("参考项目", "jiabenguiyin / cyq114514", v -> Ui.toast(this,
                "接口参考：\nBiliTerminal-Revival v1.2.7\nRe-BiliTerminal v1.4.9\n均为非官方客户端")));
        list.addView(row("清除全部本地数据", "设置 + 账号，不可恢复", v -> confirmWipe()));

        LinearLayout menu = Ui.col(this);
        TextView foot = Ui.text(this, "非官方客户端 · 仅用于自用设备", 8, Ui.SUB);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, Ui.dp(this, 10), 0, 0);
        list.addView(foot);
    }


    private View toggleRow(String title, String key, boolean def) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.glass(this, 12));
        card.setPadding(Ui.dp(this, 9), Ui.dp(this, 7), Ui.dp(this, 9), Ui.dp(this, 7));
        LinearLayout head = Ui.row(this);
        head.addView(Ui.bold(this, title, 10.5f, Ui.TEXT), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        final TextView state = Ui.text(this, Prefs.getBool(key, def) ? "开" : "关", 9, Ui.ACCENT);
        head.addView(state);
        card.addView(head);
        card.setOnClickListener(v -> {
            boolean on = !Prefs.getBool(key, def);
            Prefs.setBool(key, on);
            state.setText(on ? "开" : "关");
        });
        LinearLayout wrap = Ui.col(this);
        wrap.addView(card, Cards.fullWidth(this, 0));
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, Ui.dp(this, 4), 0, 0);
        wrap.setLayoutParams(lp);
        return wrap;
    }

    private View row(String title, String sub, View.OnClickListener click) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.glass(this, 12));
        card.setPadding(Ui.dp(this, 9), Ui.dp(this, 5), Ui.dp(this, 9), Ui.dp(this, 5));
        TextView t = Ui.bold(this, title, 9.5f, Ui.TEXT);
        t.setMaxLines(1);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        card.addView(t);
        if (sub != null && !sub.isEmpty()) {
            TextView s = Ui.text(this, sub, 7.5f, Ui.SUB);
            s.setPadding(0, Ui.dp(this, 1), 0, 0);
            s.setMaxLines(2);
            s.setEllipsize(android.text.TextUtils.TruncateAt.END);
            card.addView(s);
        }
        if (click != null) card.setOnClickListener(click);
        LinearLayout wrap = Ui.col(this);
        wrap.addView(card, Cards.fullWidth(this, 0));
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, Ui.dp(this, 4), 0, 0);
        wrap.setLayoutParams(lp);
        return wrap;
    }

    private View toggle(String title, String key, boolean def) {
        boolean on = Prefs.getBool(key, def);
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 12));
        card.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
        TextView t = Ui.bold(this, title, 10.5f, Ui.TEXT);
        card.addView(t, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView sw = Ui.pill(this, on ? "开" : "关", on);
        sw.setOnClickListener(v -> {
            Prefs.setBool(key, !Prefs.getBool(key, def));
            render();
        });
        card.addView(sw, Ui.lp(Ui.dp(this, 40), Ui.dp(this, 24)));
        LinearLayout wrap = Ui.col(this);
        wrap.addView(card);
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, Ui.dp(this, 4), 0, 0);
        wrap.setLayoutParams(lp);
        return wrap;
    }

    private String qualityLabel() {
        int q = Prefs.getInt("quality", 32);
        switch (q) {
            case 16: return "360P";
            case 32: return "480P";
            case 64: return "720P";
            default: return "自动";
        }
    }

    private void pickNumber(String key, String title, int[] vals, String unit) {
        int current = Prefs.getInt(key, vals.length > 1 ? vals[1] : vals[0]);
        String[] items = new String[vals.length];
        for (int i = 0; i < vals.length; i++) {
            items[i] = vals[i] == 0 ? "关闭" : vals[i] + " " + unit
                    + (vals[i] == current ? "（当前）" : "");
        }
        int cur = 0;
        for (int i = 0; i < vals.length; i++) if (vals[i] == current) cur = i;
        Ui.choose(this, title, items, cur, i -> {
            Prefs.setInt(key, vals[i]);
            render();
            Ui.toast(this, title + " 已设为 " + items[i].replace("（当前）", ""));
        });
    }

    private void pickQuality() {
        String[] items = {"自动（按网络）", "360P", "480P", "720P"};
        int[] qn = {32, 16, 32, 64};
        int cur = 0;
        for (int i = 0; i < qn.length; i++) if (qn[i] == Prefs.getInt("quality", 32)) cur = i;
        Ui.choose(this, "默认清晰度", items, cur, i -> {
            Prefs.setInt("quality", qn[i]);
            render();
            Ui.toast(this, "已设为 " + items[i]);
        });
    }

    private void pickSpeed() {
        String[] items = {"0.5×", "0.75×", "1.0×", "1.25×", "1.5×", "2.0×"};
        Ui.choose(this, "默认倍速", items, 2, i -> {
            Prefs.set("speed", items[i].replace("×", ""));
            render();
        });
    }

    private void pickUiScale() {
        final float[] vals = {0.7f, 0.8f, 0.9f, 1.0f, 1.1f, 1.2f, 1.3f};
        String[] items = new String[vals.length];
        int cur = 3;
        for (int i = 0; i < vals.length; i++) {
            items[i] = Math.round(vals[i] * 100) + "%"
                    + (Math.abs(vals[i] - 1.0f) < 0.01f ? "（默认）" : "");
            if (Math.abs(vals[i] - Ui.getUiScale(this)) < 0.02f) cur = i;
        }
        Ui.choose(this, "界面大小", items, cur, i -> {
            Ui.setScale(this, vals[i], Ui.getFontScale(this));
            Ui.applyMetrics(this);
            recreate();
        });
    }

    private void pickFontScale() {
        final float[] vals = {0.8f, 0.9f, 1.0f, 1.1f, 1.2f, 1.3f, 1.4f};
        String[] items = new String[vals.length];
        int cur = 2;
        for (int i = 0; i < vals.length; i++) {
            items[i] = Math.round(vals[i] * 100) + "%"
                    + (Math.abs(vals[i] - 1.0f) < 0.01f ? "（默认）" : "");
            if (Math.abs(vals[i] - Ui.getFontScale(this)) < 0.02f) cur = i;
        }
        Ui.choose(this, "字体大小", items, cur, i -> {
            Ui.setScale(this, Ui.getUiScale(this), vals[i]);
            Ui.applyMetrics(this);
            recreate();
        });
    }

    private void pickPadding() {
        Ui.choose(this, "界面边距（圆屏建议 4%~8%）",
                new String[]{"0%", "2%", "4%", "6%", "8%"}, Prefs.getInt("pad_h", 0) / 2, i -> {
                    int v = i * 2;
                    Prefs.setInt("pad_h", v);
                    Prefs.setInt("pad_v", v);
                    Ui.applyMetrics(this);
                    render();
                });
    }

    private void pickDensity() {
        Ui.choose(this, "显示密度（手表建议 160）",
                new String[]{"160（默认）", "120", "140", "200", "跟随系统"}, 0, i -> {
                    String[] names = {"160（默认）", "120", "140", "200", "跟随系统"};
                    Prefs.set("density_mode", names[i]);
                    Ui.toast(this, "已设置为 " + names[i] + "（部分系统需重启应用生效）");
                    render();
                });
    }

    private void confirmWipe() {
        Sheet.confirm(this, "清除全部本地数据？", "会删除账号、备份索引与全部设置，不可恢复。", "清除", () -> {
            for (String k : Prefs.all().keySet()) Prefs.remove(k);
            Ui.toast(this, "已清除");
            recreate();
        });
    }

    private String apkSize() {
        try {
            long n = new java.io.File(getPackageManager().getApplicationInfo(getPackageName(), 0).sourceDir).length();
            return (n / 1024) + "KB";
        } catch (Throwable t) {
            return "";
        }
    }
}
