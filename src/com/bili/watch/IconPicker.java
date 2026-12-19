package com.bili.watch;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;

/**
 * 应用图标：内置四套（靠 activity-alias 切换，任何桌面都认），
 * 另加“导入图片”——桌面不支持动态图标，只能以快捷键方式请求固定到桌面。
 */
public final class IconPicker {
    public static final String[] KEYS = {"default", "dark", "ice", "mono"};
    public static final String[] NAMES = {"粉电视（默认）", "暗夜", "冰蓝", "线稿"};
    private static final String[] ALIASES = {".IconDefault", ".IconDark", ".IconIce", ".IconMono"};
    private static final String KEY = "icon_style";

    private IconPicker() {}

    public static String current() {
        return Prefs.get(KEY);
    }

    public static String label(Context c) {
        String k = current();
        for (int i = 0; i < KEYS.length; i++) if (KEYS[i].equals(k)) return NAMES[i];
        return k.equals("custom") && savedIcon(c).exists() ? "自定义图片" : NAMES[0];
    }

    /** 切换内置图标：启用目标别名、关闭其余，桌面刷新即可见。 */
    public static void apply(Context c, String key) {
        PackageManager pm = c.getPackageManager();
        // 先开新的再关旧的，避免中途出现“没有任何入口”的空档
        for (String alias : ALIASES) {
            if (!alias.endsWith(cap(key))) continue;
            pm.setComponentEnabledSetting(target(c, alias),
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
        }
        for (String alias : ALIASES) {
            if (alias.endsWith(cap(key))) continue;
            pm.setComponentEnabledSetting(target(c, alias),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
        }
        Prefs.set(KEY, key);
    }

    private static ComponentName target(Context c, String alias) {
        return new ComponentName(c.getPackageName(), c.getPackageName() + alias);
    }

    private static String cap(String key) {
        switch (key) {
            case "dark": return "Dark";
            case "ice": return "Ice";
            case "mono": return "Mono";
            default: return "Default";
        }
    }

    /** 自定义文件位置：应用私有目录，随应用卸载一起没。 */
    private static File iconFile(Context c) {
        return new File(c.getFilesDir(), "icon.png");
    }

    public static File savedIcon(Context c) {
        return iconFile(c);
    }

    /** 把用户选的图存下来并请求桌面固定一个自定义图标捷径。返回给用户看的说明。 */
    public static String useCustom(Activity a, Bitmap src) {
        if (src == null) return "图片读不出来";
        Bitmap out = square(src, 144);
        try {
            FileOutputStream fo = new FileOutputStream(iconFile(a));
            out.compress(Bitmap.CompressFormat.PNG, 100, fo);
            fo.close();
        } catch (Throwable t) {
            return "保存失败：" + Ui.msg(t, "写入受限");
        }
        Prefs.set(KEY, "custom");
        return pin(a, out);
    }

    private static String pin(Activity a, Bitmap bmp) {
        if (Build.VERSION.SDK_INT < 26) return "已保存，当前系统不支持自定义桌面图标";
        try {
            ShortcutManager sm = (ShortcutManager) a.getSystemService(Context.SHORTCUT_SERVICE);
            if (sm == null) return "已保存，桌面图标服务不可用";
            if (!sm.isRequestPinShortcutSupported()) return "已保存，桌面不支持固定自定义图标";
            ShortcutInfo si = new ShortcutInfo.Builder(a, "custom_icon")
                    .setShortLabel("BiliWatch")
                    .setIcon(Icon.createWithBitmap(bmp))
                    .setIntent(new Intent(a, MainActivity.class)
                            .setAction(Intent.ACTION_MAIN)
                            .addCategory(Intent.CATEGORY_LAUNCHER))
                    .build();
            sm.requestPinShortcut(si, null);
            return "已请求把自定义图标放到桌面，同意后即可见";
        } catch (Throwable t) {
            return "已保存，请求桌面固定失败：" + Ui.msg(t, "桌面不认");
        }
    }

    /** 居中裁成正方形再缩放，避免图标被拉扁。 */
    public static Bitmap square(Bitmap src, int size) {
        int w = src.getWidth(), h = src.getHeight();
        int edge = Math.min(w, h);
        Bitmap crop = Bitmap.createBitmap(src, (w - edge) / 2, (h - edge) / 2, edge, edge);
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawBitmap(crop, null, new android.graphics.Rect(0, 0, size, size), null);
        if (crop != src) crop.recycle();
        return out;
    }

    public static Intent pickIntent() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        return Intent.createChooser(i, "选择图标图片");
    }

    public static Bitmap load(Context c, Uri uri) {
        try {
            java.io.InputStream in = c.getContentResolver().openInputStream(uri);
            if (in == null) return null;
            Bitmap b = android.graphics.BitmapFactory.decodeStream(in);
            in.close();
            return b;
        } catch (Throwable t) {
            return null;
        }
    }
}
