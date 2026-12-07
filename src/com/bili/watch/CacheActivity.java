package com.bili.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** 离线缓存管理：播放器落盘的视频文件，可单删 / 全清。 */
public class CacheActivity extends Activity {
    private LinearLayout list;
    private TextView summary;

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
        page.addView(Ui.topBar(this, "离线缓存", v -> finish(), null));

        summary = Ui.text(this, "", 9, Ui.SUB);
        summary.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        page.addView(summary);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, 0, 0, Ui.dp(this, 10));
        scroll.addView(list);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        TextView clear = Ui.button(this, "清空全部缓存");
        clear.setOnClickListener(v -> confirmClear());
        page.addView(clear, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 30)));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private static final int REQ_LOCAL = 0x1111;

    private List<String[]> locals() {
        List<String[]> out = new ArrayList<>();
        String raw = Prefs.get("local_videos", "");
        if (raw.isEmpty()) return out;
        for (String line : raw.split("\\n")) {
            int i = line.indexOf('|');
            if (i <= 0) continue;
            out.add(new String[]{line.substring(0, i), line.substring(i + 1)});
        }
        return out;
    }

    private void saveLocals(List<String[]> l) {
        StringBuilder sb = new StringBuilder();
        for (String[] a : l) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(a[0]).append('|').append(a[1]);
        }
        Prefs.set("local_videos", sb.toString());
    }

    private void pickLocal() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("video/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(i, REQ_LOCAL);
        } catch (Throwable t) {
            Ui.toast(this, "系统不支持选择文件");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_LOCAL || res != RESULT_OK || data == null || data.getData() == null) return;
        android.net.Uri u = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Throwable ignored) {
        }
        String name = u.getLastPathSegment() == null ? "本地视频" : u.getLastPathSegment();
        List<String[]> l = locals();
        l.add(new String[]{u.toString(), name});
        saveLocals(l);
        Ui.toast(this, "已加入本地视频");
        render();
    }

    private List<File> files() {
        List<File> out = new ArrayList<>();
        File dir = getCacheDir();
        File[] all = dir == null ? null : dir.listFiles();
        if (all == null) return out;
        for (File f : all) {
            if (f.isFile() && f.getName().startsWith("v_") && f.getName().endsWith(".mp4")) out.add(f);
        }
        return out;
    }

    private void render() {
        list.removeAllViews();
        List<File> fs = files();
        long total = 0;
        for (File f : fs) total += f.length();
        summary.setText(fs.size() + " 个视频 · 共 " + sizeText(total));
        if (fs.isEmpty()) {
            list.addView(Cards.empty(this, "还没有离线缓存"));
            return;
        }
        list.addView(Cards.section(this, "已缓存（" + fs.size() + "）"));
        for (File f : fs) list.addView(row(f), Cards.fullWidth(this, 5));

        list.addView(Cards.section(this, "本地视频（" + locals().size() + "）"));
        TextView add = Ui.button(this, "＋ 导入本地视频");
        add.setOnClickListener(v -> pickLocal());
        list.addView(add, Cards.fullWidth(this, 4));
        List<String[]> ls = locals();
        if (ls.isEmpty()) {
            list.addView(Cards.empty(this, "可从本机导入视频直接播放"));
        } else {
            for (final String[] a : ls) list.addView(localRow(a), Cards.fullWidth(this, 5));
        }
    }

    private View localRow(final String[] a) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
        LinearLayout col = Ui.col(this);
        col.addView(Ui.bold(this, Ui.ellipsis(a[1], 24), 9.5f, Ui.TEXT));
        TextView sub = Ui.text(this, "本机文件 · 点击播放", 8, Ui.SUB);
        sub.setPadding(0, Ui.dp(this, 3), 0, 0);
        col.addView(sub);
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView del = Ui.chip(this, "移除");
        card.addView(del, Ui.lp(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        card.setOnClickListener(v -> {
            Intent i = new Intent(this, PlayerActivity.class);
            i.putExtra("title", a[1]);
            i.putExtra("local_uri", a[0]);
            startActivity(i);
        });
        del.setOnClickListener(v -> {
            List<String[]> l = locals();
            for (int i = 0; i < l.size(); i++) {
                if (l.get(i)[0].equals(a[0])) {
                    l.remove(i);
                    break;
                }
            }
            saveLocals(l);
            render();
        });
        return card;
    }

    private View row(File f) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
        LinearLayout col = Ui.col(this);
        col.addView(Ui.bold(this, f.getName(), 9.5f, Ui.TEXT));
        TextView sub = Ui.text(this, sizeText(f.length()) + " · 点击删除", 8, Ui.SUB);
        sub.setPadding(0, Ui.dp(this, 3), 0, 0);
        col.addView(sub);
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView del = Ui.chip(this, "删除");
        card.addView(del, Ui.lp(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        card.setOnClickListener(v -> {
            if (f.delete()) {
                Ui.toast(this, "已删除");
                render();
            } else Ui.toast(this, "删除失败");
        });
        del.setOnClickListener(v -> {
            if (f.delete()) {
                Ui.toast(this, "已删除");
                render();
            }
        });
        return card;
    }

    private void confirmClear() {
        List<File> fs = files();
        if (fs.isEmpty()) {
            Ui.toast(this, "没有缓存可清");
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("清空缓存")
                .setMessage("将删除 " + fs.size() + " 个离线视频文件")
                .setPositiveButton("清空", (d, w) -> {
                    for (File f : fs) f.delete();
                    render();
                    Ui.toast(this, "已清空");
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private String sizeText(long bytes) {
        if (bytes >= 1024L * 1024L) return String.format("%.1f MB", bytes / 1024.0 / 1024.0);
        if (bytes >= 1024L) return String.format("%.0f KB", bytes / 1024.0);
        return bytes + " B";
    }
}
