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
        heroSub = Ui.text(this, "", 8f, Ui.SUB);
        heroSub.setPadding(0, Ui.dp(this, 2), 0, 0);
        heroSub.setMaxLines(2);
        hero.addView(heroSub);
        page.addView(hero, Cards.fullWidth(this, 6));

        ScrollView scroll = Ui.scrollView(this);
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

        list.addView(Cards.section(this, "容量上限"));
        list.addView(actRow("自动收口", Store.summary(this), 0, () -> Store.trimNow(this)),
                Cards.fullWidth(this, 4));
        renderTasks();
        list.addView(Cards.section(this, "缓存清理"));
        list.addView(actRow("图片缓存", "封面 / 头像 / 表情图", img, () -> CacheClean.clearImages(this)),
                Cards.fullWidth(this, 4));
        list.addView(actRow("临时文件", "接口图缓存", tmp, () -> CacheClean.clearTemp(this)),
                Cards.fullWidth(this, 4));
        list.addView(actRow("播放缓存", "看过的视频仍保留", vid, () -> CacheClean.clearVideos(this)),
                Cards.fullWidth(this, 4));
        list.addView(actRow("下载残片", "中断下载的 .part", part, () -> CacheClean.clearParts(this)),
                Cards.fullWidth(this, 4));

        autoInfo = Ui.text(this, "", 8f, Ui.SUB);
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
        if (!filter.isEmpty()) {
            List<File> keep = new java.util.ArrayList<>();
            for (File f : fs) if (f.getName().toLowerCase(java.util.Locale.US)
                    .contains(filter.toLowerCase(java.util.Locale.US))) keep.add(f);
            fs = keep;
        }
        if (sortMode == 1) {
            java.util.Collections.sort(fs, (a, b) -> Long.compare(b.length(), a.length()));
        } else if (sortMode == 2) {
            java.util.Collections.sort(fs, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        } else {
            java.util.Collections.sort(fs, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        }
        LinearLayout vTools = Ui.row(this);
        vTools.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
        TextView sortChip = Ui.chip(this, new String[]{"按时间", "按大小", "按名称"}[sortMode]);
        sortChip.setOnClickListener(v -> {
            sortMode = (sortMode + 1) % 3;
            render();
        });
        vTools.addView(sortChip);
        TextView findChip = Ui.chip(this, filter.isEmpty() ? "筛选" : "筛：" + Ui.ellipsis(filter, 6));
        findChip.setOnClickListener(v -> askFilter());
        vTools.addView(findChip);
        TextView expChip = Ui.chip(this, "导出清单");
        expChip.setOnClickListener(v -> exportList());
        vTools.addView(expChip);
        list.addView(vTools, Cards.fullWidth(this, 2));
        list.addView(Cards.section(this, "离线视频（" + fs.size() + " · " + CacheClean.text(dl) + "）"));
        if (fs.isEmpty()) {
            list.addView(Cards.empty(this, "点「存」下载"));
        } else {
            for (File f : fs) list.addView(fileRow(f), Cards.fullWidth(this, 4));
        }

        List<String[]> ls = locals();
        list.addView(Cards.section(this, "本地视频（" + ls.size() + "）"));
        TextView add = Ui.button(this, "导入本地视频");
        add.setOnClickListener(v -> pickLocal());
        list.addView(add, Cards.fullWidth(this, 4));
        for (String[] a : ls) list.addView(localRow(a), Cards.fullWidth(this, 4));

        TextView clear = Ui.button(this, "清空全部缓存");
        clear.setOnClickListener(v -> confirmClear());
        list.addView(clear, Cards.fullWidth(this, 10));
    }

    private int sortMode = 0;
    private String filter = "";

    /** 筛选离线视频文件名。 */
    private void askFilter() {
        LinearLayout box = Ui.col(this);
        final TextView field = Sheet.field(this, "输入关键字，留空表示不筛");
        field.setText(filter);
        box.addView(field, Ui.lp(android.widget.LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 36)));
        Sheet.confirmView(this, "筛选离线视频", box, "应用", () -> {
            filter = field.getText().toString().trim();
            render();
        });
    }

    /** 把离线视频清单（文件名、大小、路径）复制到剪贴板。 */
    private void exportList() {
        List<File> fs = downloads();
        StringBuilder b = new StringBuilder("BiliWatch 离线视频清单（" + fs.size() + "）\n");
        for (File f : fs) {
            b.append(f.getName()).append("\t").append(CacheClean.text(f.length()))
                    .append("\t").append(f.getAbsolutePath()).append('\n');
        }
        b.append("合计 ").append(CacheClean.text(CacheClean.downloads(this)));
        Ui.copyToClipboard(this, b.toString());
        Ui.toast(this, "清单已复制（" + fs.size() + " 个）");
    }

    /** 分项行：左标题+说明，右体积+清理。 */
    /** 下载任务：显示进度，可暂停/继续/重试/移除。 */
    private void renderTasks() {
        final java.util.List<Downloader.Task> ts;
        synchronized (Downloader.TASKS) {
            ts = new java.util.ArrayList<>(Downloader.TASKS);
        }
        if (ts.isEmpty()) return;
        list.addView(Cards.section(this, "下载任务"));
        for (final Downloader.Task t : ts) {
            LinearLayout card = Ui.row(this);
            card.setBackground(Ui.glass(this, 14));
            card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 6), Ui.dp(this, 7));
            LinearLayout col = Ui.col(this);
            col.addView(Ui.bold(this, t.title, 9.5f, Ui.TEXT));
            final boolean running = "下载中".equals(t.state);
            final TextView st = Ui.text(this,
                    t.state + (running || "已暂停".equals(t.state) ? " · " + t.pct + "%" : ""),
                    8f, Ui.SUB);
            st.setMaxLines(1);
            st.setEllipsize(android.text.TextUtils.TruncateAt.END);
            col.addView(st);
            card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            TextView act = Ui.chip(this, running ? "暂停" : ("已暂停".equals(t.state) ? "继续" : "重试"));
            act.setOnClickListener(v -> {
                if ("下载中".equals(t.state)) {
                    Downloader.pause(t);
                    st.setText("已暂停 · " + t.pct + "%");
                    act.setText(Lang.t("继续"));
                    return;
                }
                Downloader.resume(this, t, new Downloader.Cb() {
                    @Override
                    public void progress(int pct) {
                        st.setText("下载中 · " + pct + "%");
                    }

                    @Override
                    public void done(java.io.File file, String qualityName, long size) {
                        st.setText("完成 · " + Ui.sizeText(size));
                        act.setText(Lang.t("重试"));
                        render();
                    }

                    @Override
                    public void fail(String msg) {
                        st.setText("失败 · " + msg);
                        act.setText(Lang.t("重试"));
                    }
                });
                st.setText("下载中 · " + t.pct + "%");
                act.setText(Lang.t("暂停"));
            });
            card.addView(act);
            TextView rm = Ui.chip(this, "移除");
            rm.setOnClickListener(v -> {
                Downloader.TASKS.remove(t);
                render();
            });
            card.addView(rm);
            list.addView(card, Cards.fullWidth(this, 4));
        }
    }

    private View actRow(String title, String sub, long bytes, Cleaner cleaner) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        LinearLayout col = Ui.col(this);
        col.addView(Ui.bold(this, title, 9.5f, Ui.TEXT));
        TextView s = Ui.text(this, sub, 8f, Ui.SUB);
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
            Progress.Ticket tk = Progress.begin(this, "清理" + title);
            final long freed = cleaner.run();
            tk.done(freed > 0 ? "已清理 " + CacheClean.text(freed) : "没有可清理的");
            Ui.ui(() -> {
                Ui.toast(this, freed > 0 ? "已清理 " + CacheClean.text(freed) : "没有可清理的");
                render();
            });
        }));
        card.addView(chip);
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
        String full = f.getName();
        String base = full.endsWith(".mp4") ? full.substring(0, full.length() - 4) : full;
        String title = base;
        String quality = "";
        String[] seg = base.split("_");
        if (seg.length >= 3) {
            quality = seg[seg.length - 1];
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < seg.length - 2; i++) {
                if (i > 0) sb.append('_');
                sb.append(seg[i]);
            }
            title = sb.toString();
        }
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        LinearLayout col = Ui.col(this);
        TextView name = Ui.bold(this, title, 9, Ui.TEXT);
        name.setMaxLines(1);
        name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        col.addView(name);
        File side = f.getParentFile();
        StringBuilder tags = new StringBuilder();
        if (side != null) {
            if (new File(side, base + ".dm.json").isFile()) tags.append(" · 弹幕");
            if (new File(side, base + ".subs.json").isFile()) tags.append(" · 字幕");
            if (new File(side, base + ".jpg").isFile()) tags.append(" · 封面");
        }
        TextView sub = Ui.text(this, (quality.isEmpty() ? "" : quality + " · ")
                + CacheClean.text(f.length()) + tags + " · 点击播放", 8f, Ui.SUB);
        sub.setPadding(0, Ui.dp(this, 1), 0, 0);
        col.addView(sub);
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        FrameLayout del = Ui.iconChip(this, "删"); del.setMinimumWidth(Ui.dp(this, 30)); del.setMinimumHeight(Ui.dp(this, 22));
        card.addView(del);
        card.setOnClickListener(v -> playFile(f));
        Ui.longPress(card, v -> {
            Sheet.list(this, "离线视频", new String[]{"重命名", "删除"}, -1, which -> {
                if (which == 0) rename(f);
                else confirmDelete(f);
            });
            return true;
        });
        del.setOnClickListener(v -> confirmDelete(f));
        return card;
    }

    private void playFile(File f) {
        String full = f.getName();
        String base = full.toLowerCase(java.util.Locale.ROOT).endsWith(".mp4") ? full.substring(0, full.length() - 4) : full;
        String title = base;
        String[] seg = base.split("_");
        if (seg.length >= 3) {
            StringBuilder sb = new StringBuilder();
            for (int k = 0; k < seg.length - 2; k++) {
                if (k > 0) sb.append('_');
                sb.append(seg[k]);
            }
            if (sb.length() > 0) title = sb.toString();
        }
        Intent i = new Intent(this, PlayerActivity.class);
        i.putExtra("title", title);
        i.putExtra("local_uri", "file://" + f.getAbsolutePath());
        startActivity(i);
    }

    private void confirmDelete(final File f) {
        Sheet.confirm(this, "删除离线视频", f.getName() + " · " + CacheClean.text(f.length()), "删除", () -> {
            deleteSidecars(f);
            if (f.delete()) {
                Ui.toast(this, "已删除");
                render();
            }
        });
    }

    /** 删视频时把同名封面/弹幕/字幕一起删，别留孤儿文件。 */
    private void deleteSidecars(File mp4) {
        File dir = mp4.getParentFile();
        if (dir == null) return;
        String base = mp4.getName().replaceAll("(?i)\\.mp4$", "");
        File[] fs = dir.listFiles();
        if (fs == null) return;
        for (File f : fs) {
            if (f.isFile() && f.getName().startsWith(base + ".") && !f.getName().endsWith(".mp4")) {
                f.delete();
            }
        }
    }

    private void rename(final File f) {
        android.widget.EditText et = new android.widget.EditText(this);
        et.setText(f.getName());
        et.setTextSize(9);
        et.setBackground(Ui.stroke(0x14FFFFFF, 0x33FFFFFF, 10, this));
        et.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        Sheet.confirmView(this, "重命名文件", et, "保存", () -> {
            String n = et.getText().toString().trim();
            if (!n.endsWith(".mp4")) n = n + ".mp4";
            n = n.replaceAll("[\\\\/:*?\"<>|]", "_");
            File to = new File(f.getParentFile(), n);
            if (to.exists()) {
                Ui.toast(this, "同名文件已存在");
                return;
            }
            if (f.renameTo(to)) {
                Ui.toast(this, "已重命名");
                render();
            } else {
                Ui.toast(this, "重命名失败");
            }
        });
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
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        LinearLayout col = Ui.col(this);
        col.addView(Ui.bold(this, Ui.ellipsis(a[1], 24), 9, Ui.TEXT));
        TextView sub = Ui.text(this, "本机文件", 8f, Ui.SUB);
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
                "删除 " + CacheClean.text(size) + " 缓存，含离线视频", "清空", () -> Ui.bg(() -> {
                    Progress.Ticket tk = Progress.begin(this, "清空全部缓存");
                    final long freed = CacheClean.clearAll(this);
                    tk.done("已清理 " + CacheClean.text(freed));
                    Ui.ui(() -> {
                        render();
                        Ui.toast(this, "已清理 " + CacheClean.text(freed));
                    });
                }));
    }
}
