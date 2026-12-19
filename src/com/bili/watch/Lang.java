package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * 多语言：简体中文内置，其它语言全部按需下载到 files/lang/&lt;code&gt;.json。
 * 安装包里不再带语言包，词表格式与「米游社手表版」一致：
 * {"code":..,"name":..,"strings":{"简体原文":"译文"}}，key 以 * 结尾表示前缀规则。
 */
public final class Lang {

    private static String code = "zh";
    private static final Map<String, String> EXACT = new HashMap<>();
    private static final Map<Character, Character> S2T = new HashMap<>();
    private static final List<String[]> RULES = new ArrayList<>();

    private Lang() {}

    static {
        for (int i = 0; i < LangT.S.length(); i++) {
            Character v = S2T.put(LangT.S.charAt(i), LangT.T.charAt(i));
            if (v != null) break;
        }
    }

    public static void init(Context c) {
        String want = Prefs.get("lang", "zh");
        if ("auto".equals(want)) want = autoCode();
        code = ok(want) ? want : "zh";
        load(c);
    }

    /** 跟着系统语言走：认得的语言就用，认不得就回简体。 */
    public static String autoCode() {
        String raw = "";
        try {
            raw = java.util.Locale.getDefault().toString();
        } catch (Throwable ignored) {
        }
        String low = raw.toLowerCase(java.util.Locale.US);
        if (low.startsWith("zh")) {
            return low.contains("tw") || low.contains("hk") || low.contains("mo") ? "zh-TW" : "zh";
        }
        if (low.startsWith("ja")) return "ja";
        if (low.startsWith("ko")) return "ko";
        if (low.startsWith("en")) return "en";
        return "zh";
    }

    /** 这个语言能不能用：简体永远兜底，其它必须清单里认得。 */
    public static boolean ok(String c) {
        if (c == null || c.isEmpty()) return false;
        if ("zh".equals(c)) return true;
        return LangCatalog.byCode(c) != null;
    }

    /** 语言包是否已经在本地（简体不用下）。 */
    public static boolean downloaded(Context c, String c2) {
        if ("zh".equals(c2)) return true;
        return file(c, c2).isFile();
    }

    public static File file(Context c, String c2) {
        return new File(new File(c.getFilesDir(), "lang"), c2 + ".json");
    }

    public static String code() {
        return code;
    }

    public static String name() {
        if (isAuto()) return "跟随系统（" + title(code) + "）";
        return title(code);
    }

    static String title(String c) {
        LangCatalog.Item it = LangCatalog.byCode(c);
        return it == null ? "简体中文" : it.name;
    }

    public static void use(Context c, String newCode) {
        code = ok(newCode) ? newCode : "zh";
        Prefs.set("lang", code);
        load(c);
    }

    /** 跟随系统：偏好存 auto，每次启动按系统语言重新判断。 */
    public static void useAuto(Context c) {
        Prefs.set("lang", "auto");
        init(c);
    }

    public static boolean isAuto() {
        return "auto".equals(Prefs.get("lang", "zh"));
    }

    private static void load(Context c) {
        EXACT.clear();
        RULES.clear();
        if ("zh".equals(code)) return;
        File f = file(c, code);
        if (!f.isFile()) {
            // 词包被删了或没下全，退回中文，免得界面变成半截原文
            code = "zh";
            Prefs.set("lang", "zh");
            Prefs.setBool("lang_need_dl", true);
            return;
        }
        Map<String, String> m = new HashMap<>();
        FileInputStream fi = null;
        try {
            fi = new FileInputStream(f);
            read(m, fi);
        } catch (Throwable ignored) {
        } finally {
            try {
                if (fi != null) fi.close();
            } catch (Throwable ignored) {
            }
        }
        EXACT.putAll(m);
        if (!RULES.isEmpty()) {
            Collections.sort(RULES, (a, b) -> b[0].length() - a[0].length());
        }
    }

    private static void read(Map<String, String> out, InputStream in) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        in.close();
        JSONObject root = new JSONObject(new String(bos.toByteArray(), "UTF-8"));
        JSONObject strings = root.optJSONObject("strings");
        if (strings == null) return;
        Iterator<String> it = strings.keys();
        while (it.hasNext()) {
            String k = it.next();
            String v = strings.optString(k, "");
            if (k.isEmpty() || v.isEmpty()) continue;
            if (k.endsWith("*")) {
                String prefix = k.substring(0, k.length() - 1);
                if (!prefix.isEmpty()) RULES.add(new String[]{prefix, v});
            } else {
                out.put(k, v);
            }
        }
    }

    /** 先整句匹配，再按「前缀*」规则替换动态拼接的句子。 */
    public static String t(String s) {
        if (s == null || s.isEmpty() || "zh".equals(code)) return s;
        String hit = EXACT.get(s);
        if (hit != null) return hit;
        for (int i = 0; i < RULES.size(); i++) {
            String[] r = RULES.get(i);
            if (s.startsWith(r[0])) {
                String tail = s.substring(r[0].length());
                String th = EXACT.get(tail);
                return r[1] + (th == null ? tail : th);
            }
        }
        return "zh-TW".equals(code) ? plain2trad(s) : s;
    }

    /** 繁体：未收录整句时逐字转繁体。 */
    private static String plain2trad(String s) {
        StringBuilder b = null;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            Character v = S2T.get(c);
            if (v == null) {
                if (b != null) b.append(c);
                continue;
            }
            if (b == null) {
                b = new StringBuilder(s.length());
                b.append(s, 0, i);
            }
            b.append(v.charValue());
        }
        return b == null ? s : b.toString();
    }

    /** 切完语言回主页并重建界面。 */
    public static void restartApp(Activity a) {
        Intent i = new Intent(a, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        i.putExtra("restart_language", true);
        a.startActivity(i);
        a.finish();
    }
}
