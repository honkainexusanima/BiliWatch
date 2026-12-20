package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** 全部本地视频笔记：按稿件聚合，点开视频复习，长按复制笔记。 */
public class NotesActivity extends Activity {
    private LinearLayout list;

    public static Intent intent(Context c) {
        return new Intent(c, NotesActivity.class);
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
        TextView refresh = Ui.pill(this, "刷新", false);
        refresh.setOnClickListener(v -> render());
        page.addView(Ui.topBar(this, "全部笔记", v -> finish(), refresh));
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

    private void render() {
        list.removeAllViews();
        List<String[]> vs = Notes.videos();
        if (vs.isEmpty()) {
            list.addView(Cards.empty(this, "还没有视频笔记\n\n在播放页暂停后点「记笔记」就会出现在这里"));
            return;
        }
        list.addView(Ui.text(this, vs.size() + " 个视频有笔记 · 点开复习，长按复制", 8, Ui.SUB),
                Cards.fullWidth(this, 6));
        for (String[] row : vs) {
            final String bvid = row[0];
            final int n;
            final long at;
            try {
                n = Integer.parseInt(row[1]);
                at = Long.parseLong(row[2]);
            } catch (Throwable t) {
                continue;
            }
            String tx = Notes.title(bvid);
            final String t = (tx == null || tx.isEmpty()) ? bvid : tx;
            List<Notes.Note> ns = Notes.list(bvid);
            String snippet = ns.isEmpty() ? "" : ns.get(0).text;
            LinearLayout card = Ui.col(this);
            card.setBackground(Ui.glass(this, 12));
            card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
            LinearLayout head = Ui.row(this);
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.addView(Ui.bold(this, Ui.ellipsis(t, 20), 9.5f, Ui.TEXT),
                    Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            head.addView(Ui.pill(this, n + " 条", true));
            card.addView(head);
            TextView sub = Ui.text(this, bvid + " · " + Ui.date(at), 7.5f, Ui.SUB);
            sub.setPadding(0, Ui.dp(this, 2), 0, 0);
            card.addView(sub);
            if (snippet != null && !snippet.isEmpty()) {
                TextView sn = Ui.text(this, "“" + Ui.ellipsis(snippet, 40) + "”", 8, Ui.SUB);
                sn.setPadding(0, Ui.dp(this, 3), 0, 0);
                card.addView(sn);
            }
            card.addView(Ui.text(this, "点开视频 · 长按复制全部笔记", 7, Ui.ACCENT2));
            card.setOnClickListener(v -> {
                Intent i = new Intent(this, VideoDetailActivity.class);
                i.putExtra("bvid", bvid);
                i.putExtra("title", t);
                startActivity(i);
            });
            card.setOnLongClickListener(v -> {
                StringBuilder sb = new StringBuilder(t).append('\n');
                for (Notes.Note note : ns) {
                    sb.append(Ui.dur(note.sec)).append(' ').append(note.text).append('\n');
                }
                Ui.copyToClipboard(this, sb.toString());
                Ui.toast(this, "已复制 " + n + " 条笔记");
                return true;
            });
            list.addView(card, Cards.fullWidth(this, 4));
        }
        list.addView(Ui.text(this, "笔记只保存在这台设备，卸载前记得备份", 7.5f, Ui.SUB),
                Cards.fullWidth(this, 10));
    }
}
