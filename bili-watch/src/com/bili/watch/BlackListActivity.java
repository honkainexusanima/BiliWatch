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

import java.util.ArrayList;
import java.util.List;

/** 黑名单管理：头像 + 昵称 + UID，点「解除」逐条拉回来。 */
public class BlackListActivity extends Activity {

    public static Intent intent(Context c) {
        return new Intent(c, BlackListActivity.class);
    }

    private LinearLayout list;
    private int page = 0;
    private boolean end = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        load();
    }

    private View build() {
        Ui.Page g = Ui.page(this, "黑名单", null, 2, 22);
        list = g.list;
        return g.root;
    }

    private void load() {
        if (end) return;
        final int target = page + 1;
        Ui.bg(() -> {
            List<Models.Item> got = new ArrayList<>();
            String err = null;
            try {
                got = BiliApi.blacks(target);
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final List<Models.Item> items = got;
            final String error = err;
            Ui.ui(() -> {
                if (error != null && list.getChildCount() == 0) {
                    list.addView(Cards.empty(this, "黑名单读取失败：" + error));
                    return;
                }
                page = target;
                for (Models.Item it : items) list.addView(row(it), Cards.fullWidth(this, 5));
                if (items.isEmpty()) {
                    end = true;
                    if (list.getChildCount() == 0) list.addView(Cards.empty(this, "黑名单是空的"));
                }
            });
        });
    }

    private View row(Models.Item it) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));

        ImageView face = new Cards.RoundImageView(this, 12);
        face.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(it.cover, face, Ui.dp(this, 38));
        card.addView(face, Ui.lp(Ui.dp(this, 36), Ui.dp(this, 36)));

        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 8), 0, 0, 0);
        TextView name = Ui.bold(this, it.title.isEmpty() ? "UID " + it.id : Ui.ellipsis(it.title, 14), 10f, Ui.TEXT);
        name.setSingleLine(true);
        col.addView(name);
        TextView uid = Ui.text(this, "UID " + it.id, 8.5f, Ui.SUB);
        uid.setPadding(0, Ui.dp(this, 2), 0, 0);
        col.addView(uid);
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView un = Ui.chip(this, "解除");
        un.setOnClickListener(v -> Sheet.confirm(this, "解除拉黑", "对方可重新关注你", "解除", () -> Ui.bg(() -> {
            try {
                BiliApi.blockUser(it.id, false);
                Ui.ui(() -> {
                    Ui.toast(this, "已解除");
                    ((LinearLayout) card.getParent()).removeView(card);
                });
            } catch (Throwable t) {
                Ui.ui(() -> Ui.toast(this, "失败：" + t.getMessage()));
            }
        })));
        card.addView(un);
        card.setOnClickListener(v -> startActivity(SpaceActivity.intent(this, it.id,
                it.title.isEmpty() ? "UID " + it.id : it.title)));
        return card;
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (page > 0 && !end) load();
    }
}
