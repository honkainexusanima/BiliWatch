package com.bili.watch;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** 观看历史。 */
public class HistoryActivity extends Activity {
    private LinearLayout list;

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
        page.addView(Ui.topBar(this, "观看历史", v -> finish(), null));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), Ui.dp(this, 12));
        scroll.addView(list);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void load() {
        list.addView(Cards.empty(this, "正在读取历史…"));
        Ui.bg(() -> {
            try {
                final List<Models.Video> data = BiliApi.history();
                Ui.ui(() -> {
                    list.removeAllViews();
                    if (data.isEmpty()) {
                        list.addView(Cards.empty(this, "还没有观看记录"));
                        return;
                    }
                    for (Models.Video v : data) {
                        View row = Cards.video(this, v, x -> {
                            Intent i = new Intent(this, VideoDetailActivity.class);
                            i.putExtra("bvid", v.bvid);
                            i.putExtra("cid", v.cid);
                            i.putExtra("title", v.title);
                            startActivity(i);
                        });
                        list.addView(row, Cards.fullWidth(this, 5));
                    }
                });
            } catch (Throwable t) {
                final String msg = t.getMessage() == null ? "读取失败" : t.getMessage();
                Ui.ui(() -> {
                    list.removeAllViews();
                    TextView tv = Cards.empty(this, "历史读取失败：" + msg + "\n点这里重试");
                    tv.setOnClickListener(v -> load());
                    list.addView(tv);
                });
            }
        });
    }
}
