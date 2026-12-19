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
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 投票详情：标题、发起人、截止时间、选项列表（投票本身需登录）。 */
public class VoteActivity extends Activity {
    private long voteId;
    private LinearLayout body;
    private TextView stateTv;
    private boolean loading;

    public static Intent intent(Context c, long id, String title) {
        Intent i = new Intent(c, VoteActivity.class);
        i.putExtra("vote_id", id);
        i.putExtra("title", title);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        voteId = getIntent() == null ? 0 : getIntent().getLongExtra("vote_id", 0);
        setContentView(build());
        load();
    }

    private View build() {
        Ui.Page g = Ui.page(this, "投票", null, 0, 0);
        body = g.list;
        return g.root;
    }

    private void load() {
        if (loading) return;
        loading = true;
        body.removeAllViews();
        body.addView(Cards.empty(this, "正在加载投票…"));
        Ui.bg(() -> {
            String err = null;
            JSONObject info = null;
            try {
                info = BiliApi.vote(voteId);
            } catch (Throwable t) {
                err = Ui.msg(t, "投票信息读取失败");
            }
            final JSONObject fi = info;
            final String fe = err;
            Ui.ui(() -> {
                loading = false;
                body.removeAllViews();
                if (fe != null || fi == null) {
                    body.addView(Cards.empty(this, fe == null ? "投票不存在或已删" : fe));
                    return;
                }
                render(fi);
            });
        });
    }

    private void render(JSONObject info) {
        LinearLayout hero = Ui.col(this);
        hero.setBackground(Ui.glass(this, 14));
        hero.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
        hero.addView(Ui.bold(this, info.optString("title", "投票"), 12, Ui.TEXT));
        LinearLayout who = Ui.row(this);
        who.setPadding(0, Ui.dp(this, 5), 0, 0);
        ImageView face = new Cards.RoundImageView(this, 9);
        face.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(info.optString("face", ""), face, Ui.dp(this, 16));
        who.addView(face, Ui.lp(Ui.dp(this, 16), Ui.dp(this, 16)));
        TextView name = Ui.text(this, info.optString("name", "UP主"), 8.5f, Ui.ACCENT2);
        name.setPadding(Ui.dp(this, 5), 0, 0, 0);
        who.addView(name, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        hero.addView(who);

        long end = info.optLong("end_time", 0);
        String endText = end <= 0 ? "不限时" : new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)
                .format(new Date(end * 1000L));
        TextView meta = Ui.text(this, "截止 " + endText + " · 共 " + info.optInt("choice_cnt",
                info.optInt("options_cnt", 0)) + " 个选项", 8, Ui.SUB);
        meta.setPadding(0, Ui.dp(this, 4), 0, 0);
        hero.addView(meta);
        body.addView(hero, Cards.fullWidth(this, 0));

        JSONArray opts = info.optJSONArray("options");
        for (int i = 0; opts != null && i < opts.length(); i++) {
            JSONObject o = opts.optJSONObject(i);
            if (o == null) continue;
            LinearLayout row = Ui.row(this);
            row.setBackground(Ui.glass(this, 12));
            row.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
            TextView idx = Ui.text(this, String.valueOf((char) ('A' + i)), 10, Ui.ACCENT);
            idx.setGravity(Gravity.CENTER);
            row.addView(idx, Ui.lp(Ui.dp(this, 20), Ui.dp(this, 20)));
            TextView desc = Ui.text(this, o.optString("opt_desc", ""), 9, Ui.TEXT);
            desc.setPadding(Ui.dp(this, 4), 0, 0, 0);
            row.addView(desc, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.setOnClickListener(v -> Ui.toast(this, "投票需要先登录"));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, Ui.dp(this, 6), 0, 0);
            body.addView(row, lp);
        }

        TextView foot = Ui.text(this, "未登录只能查看", 8, Ui.SUB);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        body.addView(foot);
    }
}
