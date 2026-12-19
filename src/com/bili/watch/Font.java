package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.TextView;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 自定义 TTF/OTF 字体：文件放在应用私有目录 font/custom.ttf，
 * 在 Ui.text 创建文本时就套上，现有界面靠 attach 递归补一遍。
 */
public final class Font {
    private static final Object HOOK = new Object();
    private static Typeface cached;
    private static String cachedPath = "";
    private static boolean applying;
    private static final Map<TextView, String> APPLIED = new WeakHashMap<>();

    private Font() {}

    static File dir(Context c) {
        File d = new File(c.getFilesDir(), "font");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** 已下载/导入的字体文件列表（字体目录里所有可通过校验的 .ttf）。 */
    static java.util.List<File> installed(Context c) {
        java.util.List<File> out = new java.util.ArrayList<>();
        File[] fs = dir(c).listFiles();
        if (fs == null) return out;
        for (File f : fs) {
            if (f.isFile() && f.getName().toLowerCase(java.util.Locale.US).endsWith(".ttf")
                    && isFont(f)) out.add(f);
        }
        java.util.Collections.sort(out, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        return out;
    }

    /** 清单里的字体名落成字体目录里的文件名。 */
    static File fileFor(Context c, String name) {
        return fileFor(c, name, false);
    }

    /** lite=true 落到「名字-lite.ttf」，与完整版可同时存在、互不覆盖。 */
    static File fileFor(Context c, String name, boolean lite) {
        return new File(dir(c), safe(name) + (lite ? "-lite" : "") + ".ttf");
    }

    static String safe(String name) {
        StringBuilder b = new StringBuilder();
        for (char ch : (name == null ? "font" : name).toCharArray()) {
            if (Character.isLetterOrDigit(ch) || ch == '-' || ch == '_') b.append(ch);
            else b.append('_');
        }
        String s = b.toString();
        return s.isEmpty() ? "font" : s;
    }

    /** 把已经落到磁盘上的字体文件设为当前字体。 */
    static void use(File f, String name) {
        Prefs.set("font_path", f.getAbsolutePath());
        Prefs.set("font_name", name == null || name.isEmpty() ? f.getName() : name);
        clearCache();
    }

    /** 删除某个字体文件；删的是正在用的那个就顺手回系统默认。 */
    static void delete(File f) {
        if (f == null || !f.isFile()) return;
        boolean current = f.getAbsolutePath().equals(path());
        if (current) {
            Prefs.set("font_path", "");
            Prefs.set("font_name", "");
            clearCache();
        }
        try {
            f.delete();
        } catch (Throwable ignored) {
        }
    }

    /** 下载字体，边下边回调百分比；结束后校验大小与 SHA-256。 */
    static void fetch(String url, File tmp, long expectSize, String expectSha,
                      final Prog prog) throws Exception {
        java.net.HttpURLConnection conn = null;
        InputStream in = null;
        FileOutputStream os = null;
        try {
            conn = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "BiliWatch/2.9");
            int code = conn.getResponseCode();
            if (code != 200) throw new RuntimeException("服务器返回 HTTP " + code);
            in = conn.getInputStream();
            os = new FileOutputStream(tmp);
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[16384];
            long total = 0;
            long lastUi = 0;
            int n;
            while ((n = in.read(buf)) > 0) {
                os.write(buf, 0, n);
                md.update(buf, 0, n);
                total += n;
                long now = System.currentTimeMillis();
                if (now - lastUi >= 300) {
                    lastUi = now;
                    if (prog != null) prog.on(expectSize <= 0 ? -1
                            : (int) Math.min(99, total * 100 / expectSize));
                }
            }
            os.flush();
            if (expectSize > 0 && total != expectSize) {
                throw new RuntimeException("文件大小不符：收到 " + total + "，应为 " + expectSize);
            }
            if (expectSha != null && !expectSha.isEmpty()) {
                StringBuilder sb = new StringBuilder();
                for (byte x : md.digest()) sb.append(String.format(java.util.Locale.US, "%02x", x));
                if (!sb.toString().equalsIgnoreCase(expectSha)) {
                    throw new RuntimeException("SHA-256 校验失败，文件可能被改动");
                }
            }
        } finally {
            try {
                if (in != null) in.close();
            } catch (Throwable ignored) {
            }
            try {
                if (os != null) os.close();
            } catch (Throwable ignored) {
            }
            if (conn != null) conn.disconnect();
        }
    }

    interface Prog {
        void on(int pct);
    }

    static String path() {
        return Prefs.get("font_path", "");
    }

    static String name() {
        String n = Prefs.get("font_name", "");
        return n == null || n.isEmpty() ? "系统默认" : n;
    }

    /** 当前生效字体；没导入或文件丢了就返回 null，走系统默认。 */
    static Typeface typeface() {
        String p = path();
        if (p.isEmpty()) return null;
        if (cached != null && p.equals(cachedPath)) return cached;
        try {
            File f = new File(p);
            if (!f.isFile()) return null;
            cached = Typeface.createFromFile(f);
            cachedPath = p;
            return cached;
        } catch (Throwable t) {
            return null;
        }
    }

    static void clearCache() {
        cached = null;
        cachedPath = "";
        // 换字体后路径可能不变（始终写 custom.ttf），必须清掉已套用记录
        APPLIED.clear();
    }

    /** 给单个文本控件套字体，保留原来的粗体/斜体。 */
    static void apply(TextView tv) {
        if (tv == null) return;
        Typeface tf = typeface();
        if (tf == null) return;
        Typeface old = tv.getTypeface();
        int style = old == null ? Typeface.NORMAL : old.getStyle();
        String key = path() + "#" + style;
        if (key.equals(APPLIED.get(tv))) return;
        APPLIED.put(tv, key);
        tv.setTypeface(tf, style);
    }

    static void apply(View root) {
        if (root == null || applying) return;
        applying = true;
        try {
            walk(root);
        } catch (Throwable ignored) {
        } finally {
            applying = false;
        }
    }

    private static void walk(View v) {
        if (v == null) return;
        if (v instanceof TextView) apply((TextView) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i));
        }
    }

    /** 页面显示时补一遍，并盯着之后异步加上来的控件。 */
    static void attach(Activity a) {
        if (a == null) return;
        View decor = a.getWindow() == null ? null : a.getWindow().getDecorView();
        if (decor == null) return;
        apply(decor);
        if (HOOK.equals(decor.getTag())) return;
        decor.setTag(HOOK);
        decor.getViewTreeObserver().addOnGlobalLayoutListener(
                new ViewTreeObserver.OnGlobalLayoutListener() {
                    @Override
                    public void onGlobalLayout() {
                        apply(decor);
                    }
                });
    }

    /** 认文件头：TTF/OTF/TTC 都放行，其它一律当无效。 */
    static boolean isFont(File f) {
        if (f == null || !f.isFile() || f.length() < 64 || f.length() > 40L * 1024 * 1024) return false;
        FileInputStream in = null;
        try {
            in = new FileInputStream(f);
            byte[] h = new byte[4];
            if (in.read(h) != 4) return false;
            String s = new String(h, "ISO-8859-1");
            return "OTTO".equals(s) || "ttcf".equals(s) || "true".equals(s) || "typ1".equals(s)
                    || (h[0] == 0 && h[1] == 1 && h[2] == 0 && h[3] == 0);
        } catch (Throwable t) {
            return false;
        } finally {
            try {
                if (in != null) in.close();
            } catch (Throwable ignored) {
            }
        }
    }

    /** 把外部 uri 导入成字体文件；失败抛异常，错误信息可直接提示给用户。 */
    static File importFrom(Context c, android.net.Uri uri, String label) throws Exception {
        File dir = dir(c);
        File tmp = new File(dir, "import.tmp");
        File out = fileFor(c, label == null || label.isEmpty() ? "本地导入" : label);
        InputStream in = null;
        FileOutputStream os = null;
        try {
            in = c.getContentResolver().openInputStream(uri);
            if (in == null) throw new RuntimeException("读不到字体文件");
            os = new FileOutputStream(tmp);
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            os.flush();
        } finally {
            try {
                if (in != null) in.close();
            } catch (Throwable ignored) {
            }
            try {
                if (os != null) os.close();
            } catch (Throwable ignored) {
            }
        }
        if (!isFont(tmp)) {
            tmp.delete();
            throw new RuntimeException("不是有效的 TTF/OTF 字体");
        }
        if (Typeface.createFromFile(tmp) == null) {
            tmp.delete();
            throw new RuntimeException("这个字体文件解析不了");
        }
        if (out.exists() && !out.delete()) {
            tmp.delete();
            throw new RuntimeException("旧字体文件删不掉");
        }
        if (!tmp.renameTo(out)) throw new RuntimeException("保存字体失败");
        use(out, label);
        return out;
    }

    /** 恢复系统默认字体，顺手把文件删掉。 */
    static void reset() {
        String p = path();
        Prefs.set("font_path", "");
        Prefs.set("font_name", "");
        clearCache();
        try {
            if (!p.isEmpty()) {
                File f = new File(p);
                if (f.isFile()) f.delete();
            }
        } catch (Throwable ignored) {
        }
    }
}
