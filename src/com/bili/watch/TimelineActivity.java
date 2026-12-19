package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/** 追番日历：前 7 天到后 7 天，按天列出更新时间，点一集进番剧详情。 */
public class TimelineActivity extends Activity {
    private LinearLayout list;

    public static Intent intent(Context c) {
        return new Intent(c, TimelineActivity.class);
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
        TextView refresh = Ui.pill(this, "刷新", false);
        refresh.setOnClickListener(v -> load());
        page.addView(Ui.topBar(this, "追番日历", v -> finish(), refresh));
        android.widget.ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 20));
        scroll.addView(list);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void load() {
        list.removeAllViews();
        list.addView(Ui.text(this, "正在读取追番日历…", 8.5f, Ui.SUB));
        Ui.bg(() -> {
            JSONArray got = null;
            String err = null;
            try {
                got = BiliApi.timeline(7, 7);
            } catch (Throwable t) {
                err = Ui.msg(t, "读取失败");
            }
            final JSONArray data = got;
            final String e = err;
            Ui.ui(() -> {
                list.removeAllViews();
                if (data == null) {
                    TextView retry = Cards.empty(this, "追番日历加载失败：" + e + "\n\n点这里重试");
                    retry.setOnClickListener(v -> load());
                    list.addView(retry);
                    return;
                }
                int days = 0, eps = 0;
                for (int i = 0; i < data.length(); i++) {
                    JSONObject day = data.optJSONObject(i);
                    if (day == null) continue;
                    JSONArray es = day.optJSONArray("episodes");
                    if (es == null || es.length() == 0) continue;
                    days++;
                    String date = day.optString("date", "");
                    boolean today = day.optInt("is_today", 0) == 1;
                    int dow = day.optInt("day_of_week", 0);
                    String head = date + "  周" + "日一二三四五六".charAt(Math.max(0, Math.min(6, dow)));
                    LinearLayout h = Ui.row(this);
                    h.setGravity(Gravity.CENTER_VERTICAL);
                    h.addView(Ui.bold(this, head, 9.5f, today ? Ui.ACCENT : Ui.TEXT),
                            Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                    if (today) h.addView(Ui.pill(this, "今天", true));
                    else h.addView(Ui.text(this, es.length() + " 部", 8, Ui.SUB));
                    list.addView(h, Cards.fullWidth(this, 8));
                    for (int j = 0; j < es.length(); j++) {
                        JSONObject ep = es.optJSONObject(j);
                        if (ep == null) continue;
                        eps++;
                        LinearLayout card = Ui.row(this);
                        card.setBackground(Ui.glass(this, 12));
                        card.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
                        ImageView cover = Cards.cover(this, 30, 40);
                        ImageLoader.load(ep.optString("square_cover", ep.optString("cover", "")),
                                cover, Ui.dp(this, 30));
                        card.addView(cover);
                        LinearLayout col = Ui.col(this);
                        col.setPadding(Ui.dp(this, 8), 0, 0, 0);
                        String title = ep.optString("title", "番剧");
                        TextView t = Ui.bold(this, Ui.ellipsis(title, 18), 10, Ui.TEXT);
                        col.addView(t);
                        String idx = ep.optString("pub_index", "");
                        String time = ep.optString("pub_time", "");
                        String sub = (idx.isEmpty() ? "" : idx + " · ") + time
                                + (ep.optInt("published", 0) == 0 ? " · 待更新" : " · 已更新");
                        TextView s = Ui.text(this, sub, 7.5f, Ui.SUB);
                        s.setPadding(0, Ui.dp(this, 2), 0, 0);
                        col.addView(s);
                        String follows = ep.optString("follows", "");
                        if (!follows.isEmpty()) {
                            TextView f = Ui.text(this, follows + " 人追番", 7, Ui.SUB);
                            col.addView(f);
                        }
                        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                        int delay = ep.optInt("delay", 0);
                        if (delay == 1) card.addView(Ui.pill(this, "延期", true));
                        else card.addView(Ui.text(this, "›", 13, Ui.SUB));
                        final long sid = ep.optLong("season_id", 0);
                        final String name = title;
                        card.setOnClickListener(v -> {
                            if (sid <= 0) {
                                Ui.toast(this, "这一集没有番剧信息");
                                return;
                            }
                            startActivity(BangumiDetailActivity.intent(this, sid, name));
                        });
                        card.setOnLongClickListener(v -> {
                            Ui.copyToClipboard(this, name);
                            Ui.toast(this, "已复制番剧名");
                            return true;
                        });
                        list.addView(card, Cards.fullWidth(this, 3));
                    }
                }
                if (days == 0) {
                    list.addView(Cards.empty(this, "最近两周没有追番更新"));
                    return;
                }
                list.addView(Ui.text(this, days + " 天 · " + eps + " 部番剧 · 点一部看详情", 8, Ui.SUB),
                        Cards.fullWidth(this, 8));
            });
        });
    }
}
