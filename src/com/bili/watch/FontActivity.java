package com.bili.watch;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.List;

/**
 * 字体页：导入本地 TTF/OTF、在线下载、在已下载的字体之间切换、删除、回系统字体。
 * 做法与「米游社手表版」一致：字体不进 APK，下载/导入都落到 files/font/ 下，
 * 校验文件头 + Typeface 能否解析，再写 font_path 让全局立即生效。
 */
public class FontActivity extends Activity {

    private static final int REQ_FONT = 2101;

    private TextView current;
    private TextView status;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        page.addView(Ui.topBar(this, "字体", v -> finish(), null));

        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 20));
        scroll.addView(list, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        current = Ui.text(this, "当前字体：" + Font.name(), 9, Ui.SUB);
        list.addView(box(current), Cards.fullWidth(this, 2));

        status = Ui.text(this, "", 8, Ui.ACCENT);
        status.setVisibility(View.GONE);
        list.addView(status, Cards.fullWidth(this, 2));

        LinearLayout demo = Ui.col(this);
        demo.addView(Ui.bold(this, "哔哩哔哩 手表版", 11, Ui.TEXT));
        demo.addView(Ui.text(this, "The quick brown fox 0123456789", 9, Ui.SUB));
        demo.addView(Ui.text(this, "字体预览：中文、English、数字 12345", 9, Ui.ACCENT));
        demo.addView(Ui.text(this, "BiliWatch · 240×320", 8, Ui.SUB));
        list.addView(box(demo), Cards.fullWidth(this, 4));

        final List<File> fs = Font.installed(this);
        LinearLayout head = Ui.col(this);
        head.addView(Ui.bold(this, "已下载（" + fs.size() + "）", 9, Ui.TEXT));
        head.addView(Ui.text(this, "点一下切换，长按可删除；换字体不用重新下载", 8, Ui.SUB));
        list.addView(head, Cards.fullWidth(this, 6));
        if (fs.isEmpty()) {
            list.addView(Ui.text(this, "还没有字体，先导入或从下面下载一款", 8, Ui.SUB),
                    Cards.fullWidth(this, 2));
        } else {
            for (final File f : fs) {
                final String fname = displayNameOf(f);
                boolean active = f.getAbsolutePath().equals(Font.path());
                View row = Ui.actionRow(this, "体", fname,
                        size(f.length()) + (active ? " · 使用中" : " · 点击切换"),
                        v -> {
                            Font.use(f, fname);
                            Ui.toast(this, "已切换：" + fname);
                            recreate();
                        });
                Ui.longPress(row, v -> {
                    Sheet.list(this, fname, new String[]{"应用这个字体", "删除"}, -1, w -> {
                        if (w == 0) {
                            Font.use(f, fname);
                            recreate();
                        } else {
                            Font.delete(f);
                            Ui.toast(this, "已删除：" + fname);
                            recreate();
                        }
                    });
                    return true;
                });
                list.addView(row, Cards.fullWidth(this, 3));
            }
        }

        list.addView(Ui.actionRow(this, "字", "导入 TTF / OTF", "从文件管理里挑一个字体装上",
                v -> pickFile()), Cards.fullWidth(this, 4));
        list.addView(Ui.actionRow(this, "回", "恢复系统字体", "删掉当前字体，回默认",
                v -> resetFont()), Cards.fullWidth(this, 4));
        list.addView(Ui.actionRow(this, "大", "字体大小（" + Math.round(Ui.getFontScale(this) * 100) + "%）",
                "在设置→界面里调，这里也能快速改",
                v -> startActivity(new Intent(this, SettingsActivity.class))), Cards.fullWidth(this, 4));

        LinearLayout online = Ui.col(this);
        online.addView(Ui.bold(this, "在线字体", 9, Ui.TEXT));
        online.addView(Ui.text(this, "点一下下载并应用；已下过的直接切换", 8, Ui.SUB));
        list.addView(online, Cards.fullWidth(this, 6));

        for (final FontCatalog.Item it : FontCatalog.ITEMS) {
            final File full = Font.fileFor(this, it.name);
            final File lite = Font.fileFor(this, it.name, true);
            String sub;
            boolean hasFull = complete(full, it.size);
            boolean hasLite = complete(lite, it.liteSize);
            if (hasFull && hasLite) {
                sub = "两版已下 · 点选切换";
            } else if (hasFull) {
                sub = "完整已下 · 精简 " + size(it.liteSize);
            } else if (hasLite) {
                sub = "精简已下 · 完整 " + size(it.size);
            } else {
                sub = "精简 " + size(it.liteSize) + " · 完整 " + size(it.size);
            }
            String mark = Font.fileFor(this, it.name).getAbsolutePath().equals(Font.path()) ? "完整 · 使用中"
                    : (Font.fileFor(this, it.name, true).getAbsolutePath().equals(Font.path()) ? "精简 · 使用中"
                    : sub);
            list.addView(Ui.actionRow(this, "体", it.name, mark, v -> pickSize(it)),
                    Cards.fullWidth(this, 3));
        }
        list.addView(Ui.text(this, "精简版只留常用字与界面用字，体积比完整版小很多；"
                + "完整版是 GitHub 原始大字体，字形最全。两版可同时装，长按已下载的字体可删除", 8, Ui.SUB),
                Cards.fullWidth(this, 8));
        return root;
    }

    private View box(View inner) {
        LinearLayout wrap = Ui.col(this);
        wrap.setBackground(Ui.glass(this, 12));
        wrap.setPadding(Ui.dp(this, 7), Ui.dp(this, 6), Ui.dp(this, 7), Ui.dp(this, 6));
        wrap.addView(inner, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        return wrap;
    }

    private void setStatus(String text) {
        runOnUiThread(() -> {
            if (status == null) return;
            status.setText(text);
            status.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
        });
    }

    private void pickFile() {
        try {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("*/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            String[] mimes = {"font/ttf", "font/otf", "application/x-font-ttf",
                    "application/x-font-opentype", "application/octet-stream"};
            i.putExtra(Intent.EXTRA_MIME_TYPES, mimes);
            startActivityForResult(Intent.createChooser(i, "选择字体文件"), REQ_FONT);
        } catch (Throwable t) {
            Ui.toast(this, "打不开文件选择器");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_FONT || res != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        final String label = displayName(uri);
        setStatus("正在导入…");
        final Progress.Ticket tk = Progress.begin(this, "导入字体 " + label);
        Ui.bg(() -> {
            String err = null;
            try {
                Font.importFrom(this, uri, label);
            } catch (Throwable e) {
                err = e.getMessage() == null ? "字体文件无效或格式不支持" : e.getMessage();
            }
            final String e2 = err;
            if (e2 == null) tk.done("已导入 " + label);
            else tk.fail("导入失败：" + e2);
            runOnUiThread(() -> {
                if (e2 != null) {
                    setStatus("");
                    current.setText("当前字体：" + Font.name());
                    Ui.toast(this, "导入失败：" + e2);
                } else {
                    Ui.toast(this, "已应用：" + Font.name());
                    recreate();
                }
            });
        });
    }

    private void resetFont() {
        if (Font.path().isEmpty()) {
            Ui.toast(this, "现在就是系统字体");
            return;
        }
        Sheet.confirm(this, "恢复系统字体", "当前字体会被删除，确认恢复？", "恢复", () -> {
            String p = Font.path();
            Font.delete(new File(p));
            Ui.toast(this, "已恢复系统字体");
            recreate();
        });
    }

    /** 选精简版还是完整版，已下载的直接切换。 */
    private void pickSize(final FontCatalog.Item it) {
        final File full = Font.fileFor(this, it.name);
        final File lite = Font.fileFor(this, it.name, true);
        String[] opts = {
                "精简版 · " + size(it.liteSize) + (complete(lite, it.liteSize) ? " · 已下载" : ""),
                "完整版 · " + size(it.size) + (complete(full, it.size) ? " · 已下载" : "")
        };
        Sheet.list(this, it.name, opts, -1, w -> download(it, w == 0));
    }

    private void download(final FontCatalog.Item it, boolean lite) {
        final File out = Font.fileFor(this, it.name, lite);
        final String label = it.name + (lite ? " 精简版" : " 完整版");
        final long sz = lite ? it.liteSize : it.size;
        final String sha = lite ? it.liteSha : it.sha256;
        final String url = lite ? it.liteUrl : it.url;
        if (complete(out, sz) && Font.isFont(out)) {
            Font.use(out, label);
            Ui.toast(this, "已切换：" + label);
            recreate();
            return;
        }
        String ask = "下载 " + size(sz) + " 的字体并立即应用？";
        if (out.isFile()) ask = "现有旧版将替换为 " + size(sz) + " 的完整字体，下载后立即应用？";
        Sheet.confirm(this, label, ask, "下载", () -> {
            setStatus("正在下载 " + label + "…");
            final Progress.Ticket tk = Progress.begin(this, "字体 " + label);
            Ui.bg(() -> {
                String err = null;
                File tmp = new File(Font.dir(this), lite ? "download-lite.tmp" : "download.tmp");
                try {
                    if (tmp.exists()) tmp.delete();
                    Font.fetch(url, tmp, sz, sha, pct -> {
                        tk.update("下载字体 " + pct + "%", pct);
                        setStatus("正在下载 " + label + " " + pct + "%");
                    });
                    if (!Font.isFont(tmp)) throw new RuntimeException("下载到的不是字体文件");
                    if (TypefaceCheck.bad(tmp)) throw new RuntimeException("这个字体解析不了");
                    if (out.exists() && !out.delete()) throw new RuntimeException("旧字体删不掉");
                    if (!tmp.renameTo(out)) throw new RuntimeException("保存字体失败");
                    Font.use(out, label);
                } catch (Throwable e) {
                    err = e.getMessage() == null ? "下载失败" : e.getMessage();
                    try {
                        if (tmp.isFile()) tmp.delete();
                    } catch (Throwable ignored) {
                    }
                }
                final String e2 = err;
                if (e2 == null) tk.done("已下载 " + label);
                else tk.fail("字体下载失败：" + e2);
                runOnUiThread(() -> {
                    if (e2 != null) {
                        setStatus("");
                        Ui.toast(this, "下载失败：" + e2);
                    } else {
                        Ui.toast(this, "已应用：" + label);
                        recreate();
                    }
                });
            });
        });
    }

    private static final class TypefaceCheck {
        static boolean bad(File f) {
            try {
                return android.graphics.Typeface.createFromFile(f) == null;
            } catch (Throwable t) {
                return true;
            }
        }
    }

    static String sha256(File f) {
        InputStream in = null;
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            in = new FileInputStream(f);
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            byte[] d = md.digest();
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format(java.util.Locale.US, "%02x", b));
            return sb.toString();
        } catch (Throwable t) {
            return "";
        } finally {
            try {
                if (in != null) in.close();
            } catch (Throwable ignored) {
            }
        }
    }

    /** 已下载字体显示名：优先用清单里的名字，认不出来就用文件名。 */
    private String displayNameOf(File f) {
        for (FontCatalog.Item it : FontCatalog.ITEMS) {
            if (Font.fileFor(this, it.name).getAbsolutePath().equals(f.getAbsolutePath())) {
                return it.name;
            }
            if (Font.fileFor(this, it.name, true).getAbsolutePath().equals(f.getAbsolutePath())) {
                return it.name + " 精简版";
            }
        }
        String n = f.getName();
        return n.endsWith(".ttf") ? n.substring(0, n.length() - 4) : n;
    }

    private String displayName(Uri uri) {
        Cursor c = null;
        try {
            c = getContentResolver().query(uri, null, null, null, null);
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    String n = c.getString(idx);
                    if (n != null && !n.isEmpty()) {
                        int dot = n.lastIndexOf('.');
                        return dot > 0 ? n.substring(0, dot) : n;
                    }
                }
            }
        } catch (Throwable ignored) {
        } finally {
            try {
                if (c != null) c.close();
            } catch (Throwable ignored) {
            }
        }
        String last = uri.getLastPathSegment();
        return last == null ? "本地导入" : last;
    }

    /** 文件大小转成人话，清单里用。 */
    /** 文件存在且长度与清单一致，旧版压缩字体不算已下载。 */
    private static boolean complete(File f, long expect) {
        return f.isFile() && (expect <= 0 || f.length() == expect);
    }

    static String size(long bytes) {
        if (bytes <= 0) return "未知大小";
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return (bytes / 1024) + " KB";
        return String.format(java.util.Locale.US, "%.1f MB", bytes / 1048576.0);
    }
}
