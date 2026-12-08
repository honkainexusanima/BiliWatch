package com.bili.watch;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** 存储与缓存：分项占用、分项清理、自动清理策略、离线视频管理。 */
public class CacheActivity extends Activity {
    private LinearLayout list;
    private TextView heroNum;
    private TextView heroSub;
    private TextView autoInfo;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
        CacheClean.auto(this);
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        page.addView(Ui.topBar(this, "存储与缓存", v -> finish(), null));

        LinearLayout hero = Ui.col(this);
        hero.setBackground(Ui.glass(this, 14));
        hero.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 7));
        hero.addView(Ui.text(this, "缓存总占用", 8, Ui.SUB));
        heroNum = Ui.bold(this, "", 18, Ui.TEXT);
        heroNum.setPadding(0, Ui.dp(this, 1), 0, 0);
        hero.addView(heroNum);
        heroSub = Ui.text(this, "", 7.5f, Ui.SUB);
        heroSub.setPadding(0, Ui.dp(this, 2), 0, 0);
        heroSub.setMaxLines(2);
        hero.addView(heroSub);
        page.addView(hero, Cards.fullWidth(this, 6));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 8));
        scroll.addView(list);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));


        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private interface Cleaner {
        long run();
    }

    private void render() {
        list.removeAllViews();
        long img = CacheClean.images(this);
        long tmp = CacheClean.temp(this);
        long vid = CacheClean.videos(this);
        long dl = CacheClean.downloads(this);
        long part = CacheClean.parts(this);
        long total = img + tmp + vid + dl + part;

        heroNum.setText(CacheClean.text(total));
        heroSub.setText("图片 " + CacheClean.text(img) + " · 临时 " + CacheClean.text(tmp)
                + "\n播放缓存 " + CacheClean.text(vid) + " · 离线视频 " + CacheClean.text(dl)
                + (part > 0 ? " · 残片 " + CacheClean.text(part) : ""));

        list.addView(Cards.section(this, "缓存清理"));
        list.addView(actRow("图片缓存", "封面 / 头像 / 表情图", img, () -> CacheClean.clearImages(this)),
                Cards.fullWidth(this, 4));
        list.addView(actRow("临时文件", "接口与接口图缓存", tmp, () -> CacheClean.clearTemp(this)),
                Cards.fullWidth(this, 4));
        list.addView(actRow("播放缓存", "看过的视频，退出后仍保留", vid, () -> CacheClean.clearVideos(this)),
                Cards.fullWidth(this, 4));
        list.addView(actRow("下载残片", "中断下载留下的 .part", part, () -> CacheClean.clearParts(this)),
                Cards.fullWidth(this, 4));

        autoInfo = Ui.text(this, "", 7.5f, Ui.SUB);
        autoInfo.setMaxLines(1);
        autoInfo.setEllipsize(android.text.TextUtils.TruncateAt.END);
        autoInfo.setText(CacheClean.shortLabel() + " · " + CacheClean.lastText());
        LinearLayout auto = Ui.row(this);
        auto.setBackground(Ui.glass(this, 14));
        auto.setPadding(Ui.dp(this, 9), Ui.dp(this, 6), Ui.dp(this, 9), Ui.dp(this, 6));
        LinearLayout autoCol = Ui.col(this);
        autoCol.addView(Ui.bold(this, "自动清理", 9.5f, Ui.TEXT));
        autoInfo.setPadding(0, Ui.dp(this, 1), 0, 0);
        autoCol.addView(autoInfo);
        auto.addView(autoCol, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView autoChip = Ui.chip(this, "更改");
        autoChip.setOnClickListener(v -> pickClean());
        auto.addView(autoChip);
        auto.setOnClickListener(v -> pickClean());
        list.addView(auto, Cards.fullWidth(this, 4));

        List<File> fs = downloads();
        list.addView(Cards.section(this, "离线视频（" + fs.size() + " · " + CacheClean.text(dl) + "）"));
        if (fs.isEmpty()) {
            list.addView(Cards.empty(this, "还没有离线视频，播放页点「存」下载"));
        } else {
            for (File f : fs) list.addView(fileRow(f), Cards.fullWidth(this, 4));
        }

        List<String[]> ls = locals();
        list.addView(Cards.section(this, "本地视频（" + ls.size() + "）"));
        TextView add = Ui.button(this, "＋ 导入本地视频");
        add.setOnClickListener(v -> pickLocal());
        list.addView(add, Cards.fullWidth(this, 4));
        for (String[] a : ls) list.addView(localRow(a), Cards.fullWidth(this, 4));

        TextView clear = Ui.button(this, "清空全部缓存");
        clear.setOnClickListener(v -> confirmClear());
        list.addView(clear, Cards.fullWidth(this, 10));
    }

    /** 分项行：左标题+说明，右体积+清理。 */
    private View actRow(String title, String sub, long bytes, Cleaner cleaner) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 9), Ui.dp(this, 6), Ui.dp(this, 9), Ui.dp(this, 6));
        LinearLayout col = Ui.col(this);
        col.addView(Ui.bold(this, title, 9.5f, Ui.TEXT));
        TextView s = Ui.text(this, sub, 7.5f, Ui.SUB);
        s.setPadding(0, Ui.dp(this, 1), 0, 0);
        s.setMaxLines(1);
        s.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(s);
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView size = Ui.text(this, CacheClean.text(bytes), 8.5f, Ui.SUB);
        size.setPadding(0, 0, Ui.dp(this, 4), 0);
        card.addView(size);
        TextView chip = Ui.chip(this, "清理");
        chip.setOnClickListener(v -> Ui.bg(() -> {
            final long freed = cleaner.run();
            Ui.ui(() -> {
                Ui.toast(this, freed > 0 ? "已清理 " + CacheClean.text(freed) : "没有可清理的");
                render();
            });
        }));
        card.addView(chip);
        return card;
    }

    private View lineRow(String title, TextView sub, String action, View.OnClickListener click) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 9), Ui.dp(this, 6), Ui.dp(this, 9), Ui.dp(this, 6));
        card.addView(Ui.bold(this, title, 9.5f, Ui.TEXT),
                Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.addView(sub);
        TextView chip = Ui.chip(this, action);
        chip.setOnClickListener(click);
        card.addView(chip);
        card.setOnClickListener(click);
        return card;
    }

    private void pickClean() {
        Sheet.list(this, "自动清理缓存", CacheClean.labels(), CacheClean.indexOf(CacheClean.mode()), which -> {
            int m = CacheClean.modeAt(which);
            Prefs.setInt("auto_clean", m);
            if (m != CacheClean.OFF) CacheClean.auto(this);
            Ui.toast(this, m == CacheClean.OFF ? "已关闭自动清理" : "已开启：" + CacheClean.label(m));
            render();
        });
    }

    private File dlDir() {
        File base = getExternalFilesDir(null);
        if (base == null) base = getFilesDir();
        return base == null ? null : new File(base, "downloads");
    }

    private List<File> downloads() {
        List<File> out = new ArrayList<>();
        File dir = dlDir();
        File[] ds = dir == null ? null : dir.listFiles();
        if (ds != null) {
            for (File f : ds) {
                if (f.isFile() && f.getName().endsWith(".mp4") && f.length() > 1024) out.add(f);
            }
        }
        java.util.Collections.sort(out, (x, y) -> Long.compare(y.lastModified(), x.lastModified()));
        return out;
    }

    private View fileRow(File f) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 9), Ui.dp(this, 6), Ui.dp(this, 9), Ui.dp(this, 6));
        LinearLayout col = Ui.col(this);
        TextView name = Ui.bold(this, f.getName(), 9, Ui.TEXT);
        name.setMaxLines(1);
        name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        col.addView(name);
        TextView sub = Ui.text(this, CacheClean.text(f.length()) + " · 点击播放", 7.5f, Ui.SUB);
        sub.setPadding(0, Ui.dp(this, 1), 0, 0);
        col.addView(sub);
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView del = Ui.chip(this, "删除");
        card.addView(del);
        card.setOnClickListener(v -> {
            Intent i = new Intent(this, PlayerActivity.class);
            i.putExtra("title", f.getName());
            i.putExtra("local_uri", "file://" + f.getAbsolutePath());
            startActivity(i);
        });
        del.setOnClickListener(v -> {
            if (f.delete()) {
                Ui.toast(this, "已删除");
                render();
            }
        });
        return card;
    }

    // ---------- 本地视频 ----------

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

    private View localRow(final String[] a) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 9), Ui.dp(this, 6), Ui.dp(this, 9), Ui.dp(this, 6));
        LinearLayout col = Ui.col(this);
        col.addView(Ui.bold(this, Ui.ellipsis(a[1], 24), 9, Ui.TEXT));
        TextView sub = Ui.text(this, "本机文件 · 点击播放", 7.5f, Ui.SUB);
        sub.setPadding(0, Ui.dp(this, 1), 0, 0);
        col.addView(sub);
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView del = Ui.chip(this, "移除");
        card.addView(del);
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

    private void confirmClear() {
        long size = CacheClean.total(this);
        if (size <= 0) {
            Ui.toast(this, "没有缓存可清");
            return;
        }
        Sheet.confirm(this, "清空全部缓存",
                "删除 " + CacheClean.text(size) + " 缓存，含离线视频；本地导入视频不受影响", "清空", () -> {
                    long freed = CacheClean.clearAll(this);
                    render();
                    Ui.toast(this, "已清理 " + CacheClean.text(freed));
                });
    }
}
