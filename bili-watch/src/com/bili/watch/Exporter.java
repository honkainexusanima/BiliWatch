package com.bili.watch;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.DocumentsContract;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 已下载文件「导出到别处」。
 *
 * 两条路：
 * 1. Android 5.0+（API 21）走系统的选目录界面（SAF），用户自己挑目标，可长期授权；
 * 2. Android 4.4（lite 的 minSdk 19）没有 SAF，退到 应用外部目录/导出，
 *    这样电脑接数据线、或文件管理器都能直接拿走。
 *
 * 复制全程在后台线程，期间只发 toast，不弹模态框；重名自动加 (2)。
 */
final class Exporter {
    static final int REQ_TREE = 0x51;
    /** 台账：同一目标目录下已用过的文件名，避免一次导出多个同名文件时互相覆盖。 */
    private static final Set<String> USED = new HashSet<>();

    private Exporter() {
    }

    static Intent pickTree(Activity act) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        return i;
    }

    static boolean canTree() {
        return Build.VERSION.SDK_INT >= 21;
    }

    /** 复制到用户选的目录；返回成功项数。SAF 相关调用全在 Saf 里，4.4 不会加载。 */
    static int toTree(Activity act, Uri tree, List<File> src) {
        return Saf.toTree(act, tree, src);
    }

    /** 老系统兜底：复制到 应用外部目录/导出/<来源目录名>/。 */
    static int toAppDir(Activity act, List<File> src) {
        File base = null;
        try {
            File ext = act.getExternalFilesDir(null);
            base = ext == null ? new File(act.getFilesDir(), "导出") : new File(ext, "导出");
        } catch (Throwable ignored) {
        }
        if (base == null) return 0;
        int ok = 0;
        for (File f : src) {
            try {
                if (copyFileTree(f, base)) ok++;
            } catch (Throwable ignored) {
            }
        }
        return ok;
    }

    static File appDir(Activity act) {
        try {
            File ext = act.getExternalFilesDir(null);
            return ext == null ? new File(act.getFilesDir(), "导出") : new File(ext, "导出");
        } catch (Throwable t) {
            return new File(act.getFilesDir(), "导出");
        }
    }

    private static boolean copyFileTree(File src, File dstDir) {
        if (src == null || !src.exists()) return false;
        if (!dstDir.isDirectory() && !dstDir.mkdirs()) return false;
        if (src.isDirectory()) {
            File sub = new File(dstDir, src.getName());
            if (!sub.isDirectory() && !sub.mkdirs()) return false;
            File[] kids = src.listFiles();
            boolean any = true;
            if (kids != null) for (File k : kids) any &= copyFileTree(k, sub);
            return any;
        }
        File dst = uniqueFile(dstDir, src.getName());
        InputStream in = null;
        OutputStream out = null;
        try {
            in = new FileInputStream(src);
            out = new java.io.FileOutputStream(dst);
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            close(in);
            close(out);
        }
    }

    private static File uniqueFile(File dir, String name) {
        File f = new File(dir, name);
        if (!f.exists()) return f;
        String base = name;
        String ext = "";
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            base = name.substring(0, dot);
            ext = name.substring(dot);
        }
        for (int i = 1; i < 200; i++) {
            f = new File(dir, base + " (" + i + ")" + ext);
            if (!f.exists()) return f;
        }
        return new File(dir, base + "_" + System.currentTimeMillis() + ext);
    }

    private static String disambiguate(String name, int i) {
        if (i == 0 && USED.add(name)) return name;
        String base = name;
        String ext = "";
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            base = name.substring(0, dot);
            ext = name.substring(dot);
        }
        for (int k = Math.max(1, i); k < 400; k++) {
            String cand = base + " (" + k + ")" + ext;
            if (USED.add(cand)) return cand;
        }
        String cand = base + "_" + System.currentTimeMillis() + ext;
        USED.add(cand);
        return cand;
    }

    private static String mime(String name) {
        String n = name == null ? "" : name.toLowerCase(java.util.Locale.ROOT);
        if (n.endsWith(".mp4") || n.endsWith(".m4v")) return "video/mp4";
        if (n.endsWith(".mkv")) return "video/x-matroska";
        if (n.endsWith(".webm")) return "video/webm";
        if (n.endsWith(".ts")) return "video/mp2t";
        if (n.endsWith(".flv")) return "video/x-flv";
        if (n.endsWith(".mov")) return "video/quicktime";
        if (n.endsWith(".avi")) return "video/x-msvideo";
        if (n.endsWith(".mp3")) return "audio/mpeg";
        if (n.endsWith(".m4a")) return "audio/mp4";
        if (n.endsWith(".aac")) return "audio/aac";
        if (n.endsWith(".ogg") || n.endsWith(".opus")) return "audio/ogg";
        if (n.endsWith(".wav")) return "audio/wav";
        if (n.endsWith(".flac")) return "audio/flac";
        if (n.endsWith(".lrc") || n.endsWith(".txt")) return "text/plain";
        if (n.endsWith(".jpg") || n.endsWith(".jpeg")) return "image/jpeg";
        if (n.endsWith(".png")) return "image/png";
        return "application/octet-stream";
    }

    private static void close(Object o) {
        try {
            if (o instanceof InputStream) ((InputStream) o).close();
            else if (o instanceof OutputStream) ((OutputStream) o).close();
        } catch (Throwable ignored) {
        }
    }

    /** Android 5.0+ 的选目录写入。单独成类：4.4 上不会加载到 DocumentsContract 的这些方法。 */
    private static final class Saf {
        /** 选完目录后写权限要留住，不然进程被杀回来就写不了。 */
        static void keepPermission(ContentResolver cr, Uri tree) {
            try {
                cr.takePersistableUriPermission(tree,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            } catch (Throwable ignored) {
            }
        }

        /** 复制到用户选的目录；返回成功项数。 */
        static int toTree(Activity act, Uri tree, List<File> src) {
            ContentResolver cr = act.getContentResolver();
            keepPermission(cr, tree);
            USED.clear();
            String rootId;
            try {
                rootId = DocumentsContract.getTreeDocumentId(tree);
            } catch (Throwable t) {
                return 0;
            }
            Uri root = DocumentsContract.buildDocumentUriUsingTree(tree, rootId);
            int ok = 0;
            for (File f : src) {
                try {
                    if (copyTree(cr, tree, root, f)) ok++;
                } catch (Throwable ignored) {
                }
            }
            return ok;
        }

        private static boolean copyTree(ContentResolver cr, Uri tree, Uri parent, File src) {
            if (src == null || !src.exists()) return false;
            if (src.isDirectory()) {
                Uri dir = create(cr, tree, parent, src.getName(), DocumentsContract.Document.MIME_TYPE_DIR);
                if (dir == null) return false;
                File[] kids = src.listFiles();
                boolean any = true;
                if (kids != null) for (File k : kids) any &= copyTree(cr, tree, dir, k);
                return any;
            }
            Uri doc = create(cr, tree, parent, src.getName(), mime(src.getName()));
            if (doc == null) return false;
            InputStream in = null;
            OutputStream out = null;
            try {
                in = new FileInputStream(src);
                out = cr.openOutputStream(doc, "w");
                if (out == null) return false;
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                out.flush();
                return true;
            } catch (Throwable t) {
                return false;
            } finally {
                close(in);
                close(out);
            }
        }

        private static Uri create(ContentResolver cr, Uri tree, Uri parent, String name, String mime) {
            String safe = name == null || name.trim().isEmpty() ? "未命名" : name;
            Uri doc = null;
            for (int i = 0; i < 60; i++) {
                String tryName = disambiguate(safe, i);
                try {
                    doc = DocumentsContract.createDocument(cr, parent, mime, tryName);
                } catch (Throwable t) {
                    doc = null;
                }
                if (doc != null) return doc;
            }
            return null;
        }
    }
}
