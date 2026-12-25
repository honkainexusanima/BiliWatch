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

/**
 * 媒体中心：收音机 / 电视直播 / 在线音乐，三块全部是原生页面，跟应用其它页面同一套玻璃皮肤。
 * 以前这里是 WebView 承载 JS 模块，界面由脚本注入的 CSS 决定；现在数据在 assets/media 下，
 * 界面交给 RadioActivity / TvActivity / MusicActivity，播放交给应用自带播放器。
 */
public class MediaActivity extends Activity {
    public static final String EXTRA_MOD = "mod"; // radio / tv / music

    public static Intent intent(Context c, String mod) {
        Intent i = new Intent(c, MediaActivity.class);
        if (mod != null) i.putExtra(EXTRA_MOD, mod);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        String mod = getIntent() == null ? "" : getIntent().getStringExtra(EXTRA_MOD);
        // 带模块名进来（收藏栏「媒」按钮）就直接进对应页面，少点一次
        if ("radio".equals(mod)) {
            startActivity(RadioActivity.intent(this));
            finish();
            return;
        }
        if ("tv".equals(mod)) {
            startActivity(TvActivity.intent(this));
            finish();
            return;
        }
        if ("music".equals(mod)) {
            startActivity(MusicActivity.intent(this));
            finish();
            return;
        }
        setContentView(build());
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        body.addView(Ui.topBar(this, "媒体", v -> finish(), null));

        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 6));

        int radios = MediaData.stationCount(this);
        int channels = MediaData.channelCount(this);

        list.addView(Ui.actionRow(this, "radio", "收音机",
                radios + " 个台 · 国内 + 世界", v -> startActivity(RadioActivity.intent(this))));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 5);
        list.addView(Ui.actionRow(this, "tv", "电视直播",
                channels + " 个频道 · 每条带备用源", v -> startActivity(TvActivity.intent(this))), lp);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp2.topMargin = Ui.dp(this, 5);
        list.addView(Ui.actionRow(this, "play", "在线音乐",
                "网易云 / QQ / 酷狗 · B 站音源兜底",
                v -> startActivity(MusicActivity.intent(this))), lp2);

        TextView tip = Ui.text(this, "播放都走应用自带的播放器：后台继续放、可拖进度、画面能缩到小窗；"
                + "电视直播长按频道可换源。", 8f, Ui.SUB);
        tip.setPadding(0, Ui.dp(this, 8), 0, 0);
        tip.setLineSpacing(0, 1.35f);
        list.addView(tip);

        scroll.addView(list);
        body.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(body, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }
}
