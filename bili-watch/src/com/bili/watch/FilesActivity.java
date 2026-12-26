package com.bili.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 本地文件：正在下载 / 视频 / 音乐 / 录制 / 全部。
 *
 * 真实目录在这几个地方（都能进电脑/文件管理器直接看）：
 *   Android/data/com.bili.watch/files/downloads   下载的视频
 *   Android/data/com.bili.watch/files/Music       下载的音乐与同名 .lrc
 *   Android/data/com.bili.watch/files/recordings  电台/电视/直播录下来的音视频
 *
 * 支持多级文件夹自建、批量选择后删除/移动/导出/置顶/重命名，文件夹也能改名和删。
 * 导出：Android 5.0+ 弹系统选目录界面，用户自己挑路径（照片/下载/内存卡都行）；
 *       4.4 没有选目录，退到 应用外部目录/导出，数据线接电脑即可拷走。
 */
public class FilesActivity extends Activity {
    private static final String PIN_KEY = "files_pin";
    private static final String DOWNLOAD = "正在下载";
    private static final String[] TABS = {DOWNLOAD, "视频", "音乐", "录制", "全部"};
    private static final String[] MEDIA_EXT = {
            ".mp4", ".mkv", ".webm", ".ts", ".flv", ".mov", ".avi", ".m4v",
            ".mp3", ".m4a", ".aac", ".ogg", ".opus", ".wav", ".flac"
    };

    private int tab = 1;
    private File cur;
    private final LinkedHashMap<String, File> sel = new LinkedHashMap<>();
    private LinearLayout tabsRow;
    private HorizontalScrollView crumbScroll;
    private LinearLayout crumbs;
    private LinearLayout list;
    private LinearLayout selBar;
    private TextView selInfo;
    private TextView selBtn;
    private boolean rendering;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        try {
            if (getIntent() != null && getIntent().hasExtra("tab")) {
                tab = Math.max(0, Math.min(TABS.length - 1, getIntent().getIntExtra("tab", 1)));
            }
        } catch (Throwable ignored) {
        }
        try {
            cur = rootOf(tab);
        } catch (Throwable t) {
            cur = null;
        }
        setContentView(build());
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    /* ---------------- 目录 ---------------- */

    private File base() {
        File b = getExternalFilesDir(null);
        if (b == null) b = getFilesDir();
        return b;
    }

    private File rootOf(int t) {
        switch (t) {
            case 0:
            case 1:
                return Downloader.dir(this);
            case 2:
                File m = new File(base(), "Music");
                if (!m.exists()) m.mkdirs();
                return m;
            case 3:
                return Recorder.dir(this);
            default:
                return base();
        }
    }

    /* ---------------- 界面 ---------------- */

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 6), Ui.statusH(this), Ui.dp(this, 6), 0);

        page.addView(Ui.topBar(this, "本地文件", v -> {
            if (sel.isEmpty()) finish();
            else clearSel();
        }, buildRight()));

        tabsRow = Ui.row(this);
        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabsRow.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
        tabScroll.addView(tabsRow);
        page.addView(tabScroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        crumbScroll = new HorizontalScrollView(this);
        crumbScroll.setHorizontalScrollBarEnabled(false);
        crumbs = Ui.row(this);
        crumbScroll.addView(crumbs);
        page.addView(crumbScroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 6));
        scroll.addView(list);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        selBar = Ui.row(this);
        selBar.setVisibility(View.GONE);
        selBar.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 4));
        selInfo = Ui.text(this, "已选 0", 9f, Ui.SUB);
        selBar.addView(selInfo, Ui.lp(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT, 0f));
        // 按钮多了，窄屏会挤成一坨：放进横向滚动条，宽度不够就左右滑
        HorizontalScrollView actScroll = new HorizontalScrollView(this);
        actScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout actRow = Ui.row(this);
        actRow.addView(action("导出", v -> doExport()));
        actRow.addView(action("移动", v -> doMove()));
        actRow.addView(action("删除", v -> doDelete()));
        actRow.addView(action("置顶", v -> doPin()));
        actRow.addView(action("改名", v -> doRename()));
        actRow.addView(action("全选", v -> selectAll()));
        actScroll.addView(actRow);
        selBar.addView(actScroll, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        page.addView(selBar);

        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private View buildRight() {
        LinearLayout r = Ui.row(this);
        TextView mk = Ui.chip(this, "新建");
        mk.setOnClickListener(v -> doMkdir());
        r.addView(mk);
        selBtn = Ui.chip(this, "选择");
        selBtn.setOnClickListener(v -> {
            if (sel.isEmpty()) {
                // 进选择模式：先选第一个
                Ui.toast(this, "点条目开始选，再点取消选择");
            } else clearSel();
        });
        r.addView(selBtn);
        return r;
    }

    private TextView action(String label, View.OnClickListener click) {
        TextView t = Ui.chip(this, label);
        t.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
        t.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 22));
        lp.setMargins(Ui.dp(this, 2), 0, Ui.dp(this, 2), 0);
        t.setLayoutParams(lp);
        return t;
    }

    /* ---------------- 渲染 ---------------- */

    private void render() {
        if (list == null || rendering) return;
        rendering = true;
        try {
            renderTabs();
            renderCrumbs();
            list.removeAllViews();
            if (tab == 0) {
                renderTasks();
                return;
            }
            if (tab == 4) {
                renderAll();
                return;
            }
            File d = cur == null ? rootOf(tab) : cur;
            if (d == null || !d.isDirectory()) d = rootOf(tab);
            cur = d;
            File[] fs = null;
            try {
                fs = d.listFiles();
            } catch (Throwable ignored) {
            }
            List<File> dirs = new ArrayList<>(), files = new ArrayList<>();
            if (fs != null) {
                for (File f : fs) {
                    try {
                        if (f == null || f.getName().startsWith(".")) continue;
                        if (f.isDirectory()) dirs.add(f);
                        else if (f.length() > 0 && !f.getName().endsWith(".part")) files.add(f);
                    } catch (Throwable ignored) {
                    }
                }
            }
            final List<String> pins = pins();
            Comparator<File> cmp = (a, b) -> {
                if (a == null || b == null) return 0;
                boolean pa = pins.contains(a.getAbsolutePath()), pb = pins.contains(b.getAbsolutePath());
                if (pa != pb) return pa ? -1 : 1;
                return a.getName().compareToIgnoreCase(b.getName());
            };
            Collections.sort(dirs, cmp);
            Collections.sort(files, cmp);
            if (dirs.isEmpty() && files.isEmpty()) {
                list.addView(empty("这个文件夹是空的\n新建文件夹整理，或去下点视频/录点东西"));
                return;
            }
            int i = 0;
            for (File f : dirs) list.addView(row(f, true), rowLp(i++));
            for (File f : files) list.addView(row(f, false), rowLp(i++));
        } catch (Throwable t) {
            Ui.toast(this, "列表刷新失败：" + Ui.msg(t, "未知原因"));
        } finally {
            rendering = false;
        }
    }

    private void renderTabs() {
        tabsRow.removeAllViews();
        for (int i = 0; i < TABS.length; i++) {
            final int k = i;
            String label = TABS[i];
            if (i == 0 && !Downloader.TASKS.isEmpty()) label += " " + Downloader.TASKS.size();
            TextView t = Ui.pill(this, label, i == tab);
            t.setOnClickListener(v -> {
                if (tab == k) return;
                tab = k;
                cur = rootOf(tab);
                clearSel();
                render();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 23));
            lp.setMargins(0, 0, Ui.dp(this, 3), 0);
            tabsRow.addView(t, lp);
        }
    }

    private void renderCrumbs() {
        crumbs.removeAllViews();
        crumbScroll.setVisibility(tab == 4 ? View.GONE : View.VISIBLE);
        File root = rootOf(tab);
        final List<File> chain = new ArrayList<>();
        File f = cur == null ? root : cur;
        while (f != null && f.getAbsolutePath().startsWith(root.getAbsolutePath())) {
            chain.add(0, f);
            if (f.equals(root)) break;
            f = f.getParentFile();
        }
        for (int i = 0; i < chain.size(); i++) {
            final File target = chain.get(i);
            String name = i == 0 ? TABS[tab] : target.getName();
            TextView t = Ui.pill(this, name, i == chain.size() - 1);
            t.setOnClickListener(v -> {
                cur = target;
                clearSel();
                render();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 21));
            lp.setMargins(0, 0, Ui.dp(this, 2), 0);
            crumbs.addView(t, lp);
        }
    }

    private void renderTasks() {
        List<Downloader.Task> tasks = new ArrayList<>(Downloader.TASKS);
        if (tasks.isEmpty()) {
            list.addView(empty("没有正在下载的任务\n去视频详情页点下载，任务会出现在这里"));
        }
        int i = 0;
        for (final Downloader.Task t : tasks) {
            LinearLayout r = Ui.col(this);
            r.setBackground(Ui.glass(this, 10));
            r.setPadding(Ui.dp(this, 7), Ui.dp(this, 5), Ui.dp(this, 7), Ui.dp(this, 5));
            TextView name = Ui.bold(this, Ui.ellipsis(t.title, 22), 10f, Ui.TEXT);
            r.addView(name);
            TextView sub = Ui.text(this, t.state + " · " + t.pct + "%", 8f, Ui.SUB);
            r.addView(sub);
            LinearLayout btns = Ui.row(this);
            TextView pause = Ui.chip(this, "暂停");
            pause.setOnClickListener(v -> {
                Downloader.pause(t);
                render();
            });
            final Activity a = this;
            TextView resume = Ui.chip(this, "继续");
            resume.setOnClickListener(v -> Downloader.resume(a, t, new Downloader.Cb() {
                @Override
                public void progress(int pct) {
                    render();
                }

                @Override
                public void done(File file, String qualityName, long size) {
                    render();
                }

                @Override
                public void fail(String msg) {
                    Ui.toast(a, msg);
                    render();
                }
            }));
            TextView cancel = Ui.chip(this, "取消");
            cancel.setOnClickListener(v -> {
                Downloader.pause(t);
                Downloader.TASKS.remove(t);
                render();
            });
            btns.addView(pause);
            btns.addView(resume);
            btns.addView(cancel);
            r.addView(btns);
            list.addView(r, rowLp(i++));
        }
        File d = Downloader.dir(this);
        File[] fs = d.listFiles();
        List<File> parts = new ArrayList<>();
        if (fs != null) for (File f : fs) if (f.getName().endsWith(".part")) parts.add(f);
        for (File f : parts) {
            list.addView(row(f, false), rowLp(i++));
        }
    }

    private void renderAll() {
        List<File> all = new ArrayList<>();
        collect(Downloader.dir(this), all, 0);
        collect(new File(base(), "Music"), all, 0);
        collect(Recorder.dir(this), all, 0);
        Collections.sort(all, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        if (all.isEmpty()) {
            list.addView(empty("还没有本地文件\n下载的视频、音乐和录制的东西都会汇总到这里"));
            return;
        }
        final List<String> pins = pins();
        Collections.sort(all, (a, b) -> {
            boolean pa = pins.contains(a.getAbsolutePath()), pb = pins.contains(b.getAbsolutePath());
            if (pa != pb) return pa ? -1 : 1;
            return Long.compare(b.lastModified(), a.lastModified());
        });
        int i = 0;
        for (File f : all) list.addView(row(f, false), rowLp(i++));
    }

    private void collect(File dir, List<File> out, int depth) {
        if (dir == null || depth > 8 || out.size() > 3000) return;
        File[] fs = null;
        try {
            fs = dir.listFiles();
        } catch (Throwable ignored) {
        }
        if (fs == null) return;
        for (File f : fs) {
            if (out.size() > 3000) return;
            try {
                if (f == null || f.getName().startsWith(".")) continue;
                if (f.isDirectory()) collect(f, out, depth + 1);
                else if (f.length() > 0 && !f.getName().endsWith(".part")) out.add(f);
            } catch (Throwable ignored) {
            }
        }
    }

    private LinearLayout.LayoutParams rowLp(int i) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        if (i > 0) lp.topMargin = Ui.dp(this, 3);
        return lp;
    }

    private View empty(String msg) {
        LinearLayout box = Ui.col(this);
        box.setPadding(0, Ui.dp(this, 26), 0, 0);
        TextView t = Ui.text(this, msg, 9f, Ui.SUB);
        t.setGravity(Gravity.CENTER);
        t.setLineSpacing(Ui.dp(this, 2), 1f);
        box.addView(t);
        return box;
    }

    private View row(final File f, final boolean isDir) {
        final boolean picked = sel.containsKey(f.getAbsolutePath());
        final boolean pinned = pins().contains(f.getAbsolutePath());
        LinearLayout r = Ui.row(this);
        r.setBackground(Ui.glass(this, 10));
        r.setPadding(Ui.dp(this, 6), Ui.dp(this, 5), Ui.dp(this, 6), Ui.dp(this, 5));
        r.setGravity(Gravity.CENTER_VERTICAL);

        if (!sel.isEmpty()) {
            TextView box = Ui.text(this, picked ? "☑" : "☐", 12f, picked ? Ui.ACCENT : Ui.SUB);
            box.setMinWidth(Ui.dp(this, 18));
            r.addView(box);
        }

        LinearLayout col = Ui.col(this);
        String name = f.getName();
        if (pinned) name = "★ " + name;
        TextView n = Ui.bold(this, Ui.ellipsis(name, tab == 4 ? 26 : 22), 10f, Ui.TEXT);
        n.setSingleLine(true);
        col.addView(n);
        TextView sub = Ui.text(this, info(f, isDir), 8f, Ui.SUB);
        sub.setSingleLine(true);
        col.addView(sub);
        r.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        if (isDir) {
            TextView go = Ui.iconText(this, "next", "", 13, Ui.SUB);
            r.addView(go, new LinearLayout.LayoutParams(Ui.dp(this, 20), Ui.dp(this, 20)));
        }

        r.setTag(f);
        r.setOnClickListener(v -> {
            if (!sel.isEmpty()) {
                toggleSel(f);
                render();
                return;
            }
            if (isDir) {
                cur = f;
                render();
            } else {
                openFile(f);
            }
        });
        Ui.longPress(r, v -> {
            toggleSel(f);
            render();
            return true;
        });
        return r;
    }

    private String info(File f, boolean isDir) {
        try {
            if (isDir) {
                File[] fs = f.listFiles();
                return "文件夹" + (fs == null ? "" : " · " + fs.length + " 项");
            }
            String s = Ui.sizeText(f.length()) + " · " + Ui.dateMs(f.lastModified());
        if (tab == 4) {
            String p = f.getAbsolutePath();
            if (p.contains("/recordings/")) s += " · 录制";
            else if (p.contains("/Music/")) s += " · 音乐";
            else if (p.contains("/downloads/")) s += " · 视频";
            }
            return s;
        } catch (Throwable t) {
            return isDir ? "文件夹" : "读取失败";
        }
    }

    /* ---------------- 打开 ---------------- */

    private void openFile(File f) {
        try {
            if (f == null || !f.isFile()) {
                Ui.toast(this, "文件不存在了，刷新看看");
                return;
            }
            String n = f.getName().toLowerCase(Locale.ROOT);
            boolean media = false;
            for (String e : MEDIA_EXT) if (n.endsWith(e)) media = true;
            if (n.endsWith(".lrc") || n.endsWith(".txt") || n.endsWith(".json")) {
                View v = Ui.text(this, readText(f), 9f, Ui.TEXT);
                new AlertDialog.Builder(this).setTitle(f.getName()).setView(v)
                        .setPositiveButton("关闭", null).show();
                return;
            }
            if (!media) {
                Ui.toast(this, "这个格式不认识，可以用文件管理器打开");
                return;
            }
            Intent i = new Intent(this, PlayerActivity.class);
            i.putExtra("title", f.getName().replaceAll("(?i)\\.[a-z0-9]{2,5}$", ""));
            // 交给 Uri.fromFile 做百分号编码，中文/空格/# 的文件名也能播
            i.putExtra("local_uri", android.net.Uri.fromFile(f).toString());
            startActivity(i);
        } catch (Throwable t) {
            Ui.toast(this, "打不开这个文件：" + Ui.msg(t, "未知原因"));
        }
    }

    private String readText(File f) {
        try {
            byte[] b = new byte[(int) Math.min(f.length(), 64 * 1024)];
            if (b.length == 0) return "（空文件）";
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            int n;
            try {
                n = in.read(b);
            } finally {
                in.close();
            }
            if (n <= 0) return "（空文件）";
            return new String(b, 0, n, "UTF-8");
        } catch (Throwable t) {
            return "读不出来：" + Ui.msg(t, "未知原因");
        }
    }

    /* ---------------- 选择与批量 ---------------- */

    private void toggleSel(File f) {
        String k = f.getAbsolutePath();
        if (sel.containsKey(k)) sel.remove(k);
        else sel.put(k, f);
        updateSelBar();
    }

    private void clearSel() {
        sel.clear();
        updateSelBar();
    }

    private void selectAll() {
        for (int i = 0; i < list.getChildCount(); i++) {
            View v = list.getChildAt(i);
            if (v.getTag() instanceof File) {
                File f = (File) v.getTag();
                sel.put(f.getAbsolutePath(), f);
            }
        }
        // 标签没用上时，退化成当前目录全选
        if (sel.isEmpty()) {
            File d = cur == null ? rootOf(tab) : cur;
            File[] fs = d.listFiles();
            if (fs != null) for (File f : fs) if (!f.getName().startsWith(".")) sel.put(f.getAbsolutePath(), f);
        }
        updateSelBar();
        render();
    }

    private void updateSelBar() {
        if (selBar == null) return;
        selBar.setVisibility(sel.isEmpty() ? View.GONE : View.VISIBLE);
        if (!sel.isEmpty()) selInfo.setText("已选 " + sel.size() + " 项");
        if (selBtn != null) selBtn.setText(sel.isEmpty() ? "选择" : "取消");
    }

    private List<File> picked() {
        return new ArrayList<>(sel.values());
    }

    private boolean gone() {
        return isFinishing() || (android.os.Build.VERSION.SDK_INT >= 17 && isDestroyed());
    }

    /** 批量操作统一兜底：任一步出异常只提示，不让整个页面闪退。 */
    private void guard(String what, Runnable r) {
        try {
            r.run();
        } catch (Throwable t) {
            Ui.toast(this, what + "失败：" + Ui.msg(t, "未知原因"));
        }
    }

    private void doDelete() {
        final List<File> fs = picked();
        if (fs.isEmpty() || gone()) return;
        new AlertDialog.Builder(this)
                .setMessage("删掉这 " + fs.size() + " 项？文件会真的从手机里消失")
                .setPositiveButton("删除", (d, w) -> guard("删除", () -> {
                    int n = 0;
                    for (File f : fs) if (del(f)) n++;
                    Ui.toast(this, "已删 " + n + " 项");
                    clearSel();
                    render();
                }))
                .setNegativeButton("算了", null)
                .show();
    }

    private boolean del(File f) {
        return del(f, 0);
    }

    private boolean del(File f, int depth) {
        if (f == null) return false;
        try {
            if (depth < 16 && f.isDirectory()) {
                File[] fs = f.listFiles();
                if (fs != null) for (File c : fs) del(c, depth + 1);
            }
            return f.delete();
        } catch (Throwable t) {
            return false;
        }
    }

    /* ---------------- 导出到别处 ---------------- */

    private void doExport() {
        final List<File> fs = picked();
        if (fs.isEmpty() || gone()) return;
        if (!Exporter.canTree()) {
            // 4.4 没有系统选目录，只能导到应用外部目录
            final File dir = Exporter.appDir(this);
            new AlertDialog.Builder(this)
                    .setMessage("Android 4.4 不支持自己挑目录，会导到：\n" + dir.getAbsolutePath()
                            + "\n接数据线到电脑就能拷走。继续？")
                    .setPositiveButton("导出", (d, w) -> runExportAppDir(fs))
                    .setNegativeButton("算了", null)
                    .show();
            return;
        }
        try {
            startActivityForResult(Exporter.pickTree(this), Exporter.REQ_TREE);
        } catch (Throwable t) {
            // 个别精简系统把 DocumentsUI 删了
            Ui.toast(this, "这台设备没有选目录界面，改导到应用目录");
            runExportAppDir(fs);
        }
    }

    private void runExportAppDir(final List<File> fs) {
        Ui.toast(this, "开始导出 " + fs.size() + " 项…");
        final File dir = Exporter.appDir(this);
        Ui.bg(() -> {
            final int ok = Exporter.toAppDir(FilesActivity.this, fs);
            Ui.ui(() -> {
                if (gone()) return;
                Ui.toast(FilesActivity.this, ok == fs.size()
                        ? "已导出 " + ok + " 项到 " + dir.getName()
                        : "导出完成 " + ok + "/" + fs.size() + " 项，失败的可能是空间不够");
                clearSel();
                render();
            });
        });
    }

    private void runExportTree(final android.net.Uri tree, final List<File> fs) {
        Ui.toast(this, "开始导出 " + fs.size() + " 项…");
        Ui.bg(() -> {
            final int ok = Exporter.toTree(FilesActivity.this, tree, fs);
            Ui.ui(() -> {
                if (gone()) return;
                Ui.toast(FilesActivity.this, ok == fs.size()
                        ? "已导出 " + ok + " 项"
                        : "导出完成 " + ok + "/" + fs.size() + " 项，失败的可能是空间不够");
                clearSel();
                render();
            });
        });
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != Exporter.REQ_TREE) return;
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        final android.net.Uri tree = data.getData();
        final List<File> fs = picked();
        if (fs.isEmpty()) {
            Ui.toast(this, "选的文件已经不在了，重新选一次");
            return;
        }
        runExportTree(tree, fs);
    }

    private void doMove() {
        final List<File> fs = picked();
        if (fs.isEmpty() || gone()) return;
        final List<File> targets = new ArrayList<>();
        final List<String> names = new ArrayList<>();
        File root = rootOf(tab == 4 || tab == 0 ? 1 : tab);
        targets.add(root);
        names.add("根目录 · " + (tab == 2 ? "音乐" : tab == 3 ? "录制" : "视频"));
        walkDirs(root, targets, names, 0, "");
        String[] items = names.toArray(new String[0]);
        new AlertDialog.Builder(this)
                .setTitle("移到哪里")
                .setItems(items, (d, which) -> guard("移动", () -> {
                    if (which < 0 || which >= targets.size()) return;
                    File to = targets.get(which);
                    int n = 0;
                    for (File f : fs) if (move(f, to)) n++;
                    Ui.toast(this, "已移动 " + n + " 项");
                    clearSel();
                    render();
                }))
                .setNegativeButton("取消", null)
                .show();
    }

    private void walkDirs(File dir, List<File> targets, List<String> names, int depth, String prefix) {
        if (depth > 3 || names.size() > 300) return;
        File[] fs = null;
        try {
            fs = dir.listFiles();
        } catch (Throwable ignored) {
        }
        if (fs == null) return;
        for (File f : fs) {
            if (names.size() > 300) return;
            if (!f.isDirectory() || f.getName().startsWith(".")) continue;
            targets.add(f);
            names.add(prefix + f.getName());
            walkDirs(f, targets, names, depth + 1, prefix + f.getName() + " / ");
        }
    }

    private boolean move(File f, File to) {
        if (to.getAbsolutePath().equals(f.getAbsolutePath())) return false;
        if (f.isDirectory() && to.getAbsolutePath().startsWith(f.getAbsolutePath() + "/")) return false;
        File dst = new File(to, f.getName());
        int n = 1;
        while (dst.exists()) {
            String base = f.getName();
            String ext = "";
            int dot = base.lastIndexOf('.');
            if (dot > 0 && !f.isDirectory()) {
                ext = base.substring(dot);
                base = base.substring(0, dot);
            }
            dst = new File(to, base + "(" + (++n) + ")" + ext);
        }
        if (!f.renameTo(dst)) {
            // 跨分区 renameTo 会失败，退化成复制+删
            try {
                copy(f, dst);
                del(f);
            } catch (Throwable t) {
                return false;
            }
        }
        String oldPin = f.getAbsolutePath();
        List<String> ps = pins();
        if (ps.remove(oldPin)) {
            ps.add(dst.getAbsolutePath());
            savePins(ps);
        }
        return true;
    }

    private void copy(File src, File dst) throws java.io.IOException {
        if (src.isDirectory()) {
            if (!dst.exists() && !dst.mkdirs()) throw new java.io.IOException("建不了目录");
            File[] fs = src.listFiles();
            if (fs != null) for (File c : fs) copy(c, new File(dst, c.getName()));
            return;
        }
        java.io.FileInputStream in = new java.io.FileInputStream(src);
        java.io.FileOutputStream out = new java.io.FileOutputStream(dst);
        try {
            byte[] buf = new byte[32768];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            try {
                in.close();
            } catch (Throwable ignored) {
            }
            try {
                out.close();
            } catch (Throwable ignored) {
            }
        }
    }

    private void doPin() {
        List<File> fs = picked();
        if (fs.isEmpty() || gone()) return;
        List<String> ps = pins();
        boolean allPinned = true;
        for (File f : fs) if (!ps.contains(f.getAbsolutePath())) allPinned = false;
        for (File f : fs) {
            String k = f.getAbsolutePath();
            if (allPinned) ps.remove(k);
            else if (!ps.contains(k)) ps.add(k);
        }
        savePins(ps);
        Ui.toast(this, allPinned ? "已取消置顶" : "已置顶");
        clearSel();
        render();
    }

    private void doRename() {
        List<File> fs = picked();
        if (gone()) return;
        if (fs.size() != 1) {
            Ui.toast(this, "一次只能改一个名字");
            return;
        }
        final File f = fs.get(0);
        final EditText e = new EditText(this);
        e.setText(f.getName());
        e.setSelection(e.getText().length());
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        e.setTextColor(Ui.TEXT);
        new AlertDialog.Builder(this)
                .setTitle("改名")
                .setView(e)
                .setPositiveButton("保存", (d, w) -> guard("改名", () -> {
                    String name = e.getText().toString().trim().replaceAll("[\\\\/:*?\"<>|]", "_");
                    if (name.isEmpty()) return;
                    File dst = new File(f.getParentFile(), name);
                    if (dst.exists()) {
                        Ui.toast(this, "这个名字已经有了");
                        return;
                    }
                    if (f.renameTo(dst)) {
                        List<String> ps = pins();
                        if (ps.remove(f.getAbsolutePath())) {
                            ps.add(dst.getAbsolutePath());
                            savePins(ps);
                        }
                        Ui.toast(this, "改好了");
                    } else {
                        Ui.toast(this, "改名失败");
                    }
                    clearSel();
                    render();
                }))
                .setNegativeButton("取消", null)
                .show();
    }

    private void doMkdir() {
        if (gone()) return;
        final EditText e = new EditText(this);
        e.setHint("文件夹名");
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        e.setTextColor(Ui.TEXT);
        new AlertDialog.Builder(this)
                .setTitle("新建文件夹")
                .setView(e)
                .setPositiveButton("创建", (d, w) -> guard("新建文件夹", () -> {
                    String name = e.getText().toString().trim().replaceAll("[\\\\/:*?\"<>|]", "_");
                    if (name.isEmpty()) return;
                    File parent = tab == 4 ? rootOf(1) : (cur == null ? rootOf(tab) : cur);
                    if (parent == null || !parent.isDirectory()) {
                        Ui.toast(this, "当前目录不可写");
                        return;
                    }
                    File dst = new File(parent, name);
                    if (dst.isDirectory()) {
                        Ui.toast(this, "已经有这个文件夹");
                        return;
                    }
                    if (dst.mkdirs()) {
                        if (tab == 4) {
                            tab = 1;
                            cur = parent;
                        }
                        Ui.toast(this, "建好了");
                    } else Ui.toast(this, "创建失败");
                    render();
                }))
                .setNegativeButton("取消", null)
                .show();
    }

    /* ---------------- 置顶 ---------------- */

    private List<String> pins() {
        List<String> out = new ArrayList<>();
        String s = Prefs.get(PIN_KEY, "");
        if (s == null || s.isEmpty()) return out;
        for (String line : s.split("\\n")) if (!line.trim().isEmpty()) out.add(line.trim());
        return out;
    }

    private void savePins(List<String> ps) {
        StringBuilder sb = new StringBuilder();
        for (String p : ps) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(p);
        }
        Prefs.set(PIN_KEY, sb.toString());
    }
}
