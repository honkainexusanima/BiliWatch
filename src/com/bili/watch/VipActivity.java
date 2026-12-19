package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 大会员中心：状态、到期时间、成长值进度与权益说明。 */
public class VipActivity extends Activity {
    private LinearLayout body;

    public static Intent intent(Context c) {
        return new Intent(c, VipActivity.class);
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
        page.addView(Ui.topBar(this, "大会员", v -> finish(), null));
        android.widget.ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        body = Ui.col(this);
        body.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 20));
        scroll.addView(body);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void load() {
        body.removeAllViews();
        body.addView(Ui.text(this, "正在读取会员状态…", 8.5f, Ui.SUB));
        Ui.bg(() -> {
            String[] info = null;
            String err = null;
            try {
                info = BiliApi.vipInfo();
            } catch (Throwable t) {
                err = Ui.msg(t, "读取失败");
            }
            final String[] d = info;
            final String e = err;
            Ui.ui(() -> {
                body.removeAllViews();
                if (d == null) {
                    TextView retry = Cards.empty(this, "会员信息读取失败：" + e + "\n\n点这里重试");
                    retry.setOnClickListener(v -> load());
                    body.addView(retry);
                    return;
                }
                boolean vip = "1".equals(d[0]);
                String type = "0".equals(d[1]) ? "月度" : "1".equals(d[1]) ? "年度" : "大会员";
                long due = 0;
                try {
                    due = Long.parseLong(d[2]);
                } catch (Throwable ignored) {
                }
                long cur = num(d[3]), next = num(d[4]);
                LinearLayout hero = Ui.col(this);
                GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                        new int[]{0xFF2B1F1A, 0xFF3B2620});
                g.setCornerRadius(Ui.dp(this, 14));
                g.setStroke(Ui.dp(this, 1), vip ? 0x88F3C56B : 0x33FFFFFF);
                hero.setBackground(g);
                hero.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
                LinearLayout head = Ui.row(this);
                head.setGravity(Gravity.CENTER_VERTICAL);
                head.addView(Ui.bold(this, vip ? "大会员" : "未开通大会员", 16,
                        vip ? Ui.GOLD : Ui.TEXT), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                head.addView(Ui.pill(this, vip ? type : "立即了解", true));
                hero.addView(head);
                hero.addView(Ui.text(this, vip
                                ? "有效期至 " + Ui.date(due) + " · 到期前记得续费"
                                : "开通后可看 4K、抢先看番剧、领会员购券",
                        8.5f, Ui.SUB));
                body.addView(hero, Cards.fullWidth(this, 6));

                LinearLayout exp = Ui.col(this);
                exp.setBackground(Ui.glass(this, 12));
                exp.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
                exp.addView(Ui.bold(this, "成长值", 9.5f, Ui.TEXT));
                exp.addView(Ui.text(this, Ui.num(cur) + " / " + (next <= 0 ? "已满级" : Ui.num(next)),
                        8, Ui.SUB));
                View track = new View(this);
                GradientDrawable tg = new GradientDrawable();
                tg.setColor(0x22FFFFFF);
                tg.setCornerRadius(Ui.dp(this, 3));
                track.setBackground(tg);
                int pct = next <= 0 ? 100 : (int) Math.max(0, Math.min(100, cur * 100 / next));
                LinearLayout wrap = Ui.row(this);
                wrap.setPadding(0, Ui.dp(this, 4), 0, 0);
                View fill = new View(this);
                GradientDrawable fg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                        new int[]{0xFFF3C56B, 0xFFFF9A5A});
                fg.setCornerRadius(Ui.dp(this, 3));
                fill.setBackground(fg);
                FrameLayout bar = new FrameLayout(this);
                bar.addView(track, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 5)));
                bar.addView(fill, new FrameLayout.LayoutParams(0, Ui.dp(this, 5)));
                wrap.addView(bar, Ui.lp(0, Ui.dp(this, 5), 1));
                TextView p = Ui.text(this, pct + "%", 8, Ui.GOLD);
                p.setPadding(Ui.dp(this, 6), 0, 0, 0);
                wrap.addView(p);
                bar.post(() -> {
                    int w = bar.getWidth();
                    if (w > 0) {
                        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) fill.getLayoutParams();
                        lp.width = w * pct / 100;
                        fill.setLayoutParams(lp);
                    }
                });
                exp.addView(wrap);
                body.addView(exp, Cards.fullWidth(this, 6));

                body.addView(Ui.bold(this, "会员权益", 9.5f, Ui.TEXT), Cards.fullWidth(this, 8));
                String[][] rights = {
                        {"4K 画质", "会员专享高清片源"},
                        {"抢先看", "番剧更新提前看"},
                        {"免费番剧", "部分番剧免费看"},
                        {"专属装扮", "头像挂件与卡片"},
                        {"评论表情", "大会员专属表情"},
                        {"每月领券", "会员购优惠券"}
                };
                for (int i = 0; i < rights.length; i += 2) {
                    LinearLayout row = Ui.row(this);
                    row.addView(rightCard(rights[i][0], rights[i][1]),
                            Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                    View gap = new View(this);
                    gap.setLayoutParams(Ui.lp(Ui.dp(this, 6), 1));
                    row.addView(gap);
                    if (i + 1 < rights.length) {
                        row.addView(rightCard(rights[i + 1][0], rights[i + 1][1]),
                                Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                    } else {
                        View blank = new View(this);
                        row.addView(blank, Ui.lp(0, 1, 1));
                    }
                    body.addView(row, Cards.fullWidth(this, 4));
                }
                body.addView(Ui.text(this, "权益与价格以哔哩哔哩官方为准，本页只做展示", 7.5f, Ui.SUB),
                        Cards.fullWidth(this, 10));
            });
        });
    }

    private View rightCard(String title, String sub) {
        LinearLayout c = Ui.col(this);
        c.setBackground(Ui.glass(this, 12));
        c.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        c.addView(Ui.bold(this, title, 9.5f, Ui.GOLD));
        c.addView(Ui.text(this, sub, 7.5f, Ui.SUB));
        return c;
    }

    private static long num(String s) {
        try {
            return Long.parseLong(s);
        } catch (Throwable t) {
            return 0;
        }
    }
}
