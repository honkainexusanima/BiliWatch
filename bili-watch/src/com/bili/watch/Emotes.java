package com.bili.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.text.SpannableString;
import android.text.style.ImageSpan;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** B 站表情：文字代码 ↔ 图片，渲染到评论/动态/私信，并提供输入面板。 */
public final class Emotes {
    private static final Pattern PAT = Pattern.compile("\\[[^\\[\\]\\s]{1,12}\\]");
    private static Map<String, String> map;
    private static boolean booting;
    private static final List<Object[]> PENDING = new ArrayList<>();
    private static final HashMap<String, Bitmap> CACHE = new HashMap<>();
    private static final HashMap<String, Integer> FAILED = new HashMap<>();

    public static synchronized Map<String, String> map() {
        if (map != null && !map.isEmpty()) return map;
        Map<String, String> m = new LinkedHashMap<>();
        try {
            String raw = Prefs.get("emote_map");
            if (raw == null || raw.isEmpty()) return m;
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String code = o.optString("code", "");
                String url = o.optString("url", "");
                if (!code.isEmpty() && !url.isEmpty()) m.put(code, url);
            }
            map = m;
        } catch (Throwable ignored) {
        }
        return map == null ? new HashMap<>() : map;
    }

    /** 拉取表情面板并缓存到本地（耗时操作，请在后台线程调用）。 */
    public static synchronized void ensure() {
        long at = 0;
        try {
            at = Long.parseLong(Prefs.get("emote_at", "0"));
        } catch (Throwable ignored) {
        }
        if (System.currentTimeMillis() - at < 3L * 24 * 3600 * 1000 && !map().isEmpty()) return;
        try {
            JSONObject r = Net.get("https://api.bilibili.com/x/emote/user/panel/web?business=reply",
                    Net.baseHeaders("https://www.bilibili.com/"));
            JSONObject data = r.optJSONObject("data");
            JSONArray packs = data == null ? null : data.optJSONArray("packages");
            JSONArray out = new JSONArray();
            Map<String, String> m = new LinkedHashMap<>();
            for (int p = 0; packs != null && p < packs.length(); p++) {
                JSONObject pack = packs.optJSONObject(p);
                JSONArray es = pack == null ? null : pack.optJSONArray("emote");
                if (es == null) es = pack == null ? null : pack.optJSONArray("emotes");
                for (int i = 0; es != null && i < es.length(); i++) {
                    JSONObject e = es.optJSONObject(i);
                    if (e == null) continue;
                    String code = e.optString("text", "");
                    String url = e.optString("url", "");
                    if (code.isEmpty() || url.isEmpty()) continue;
                    if (!url.startsWith("http")) url = "https:" + url;
                    m.put(code, url);
                    out.put(new JSONObject().put("code", code).put("url", url));
                }
            }
            if (!m.isEmpty()) {
                map = m;
                Prefs.set("emote_map", out.toString());
                Prefs.set("emote_at", String.valueOf(System.currentTimeMillis()));
            }
        } catch (Throwable ignored) {
        }
    }

    private static void flush() {
        List<Object[]> list = new ArrayList<>(PENDING);
        PENDING.clear();
        for (Object[] o : list) apply((TextView) o[0], (String) o[1]);
    }

    public static void refresh() {
        Prefs.set("emote_at", "0");
        map = null;
        ensure();
    }

    private static Bitmap cached(String url, int px) {
        return CACHE.get(url + "#" + px);
    }

    private static void fetch(String url, int px) {
        String key = url + "#" + px;
        if (CACHE.containsKey(key) || FAILED.containsKey(key)) return;
        try {
            byte[] data = Net.bytes(url, Net.baseHeaders("https://www.bilibili.com/"));
            Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length);
            if (b == null) {
                if (FAILED.size() >= 300) FAILED.clear();
                FAILED.put(key, 1);
                return;
            }
            int h = Math.max(12, px);
            int w = Math.max(12, b.getWidth() * h / Math.max(1, b.getHeight()));
            if (CACHE.size() >= 96) CACHE.clear();
            CACHE.put(key, Bitmap.createScaledBitmap(b, w, h, true));
        } catch (Throwable t) {
            FAILED.put(key, 1);
        }
    }

    /** 把文字里的 [表情] 换成内联小图。 */
    public static void apply(final TextView tv, final String text) {
        if (text == null) {
            tv.setText("");
            return;
        }
        final Map<String, String> m = map();
        if (m.isEmpty()) {
            tv.setText(text);
            for (Object[] o : PENDING) if (o[0] == tv) return;
            if (PENDING.size() >= 40) PENDING.clear();
            PENDING.add(new Object[]{tv, text});
            if (!booting) {
                booting = true;
                Ui.bg(() -> {
                    ensure();
                    booting = false;
                    Ui.ui(Emotes::flush);
                });
            }
            return;
        }
        final int px = Math.max(14, (int) (tv.getTextSize() * 1.25f));
        final SpannableString ss = new SpannableString(text);
        Matcher matcher = PAT.matcher(text);
        final ArrayList<String> need = new ArrayList<>();
        while (matcher.find()) {
            String code = matcher.group();
            String url = m.get(code);
            if (url == null) continue;
            Bitmap bmp = cached(url, px);
            if (bmp == null) {
                need.add(url);
                continue;
            }
            try {
                ss.setSpan(new ImageSpan(tv.getContext(), bmp, ImageSpan.ALIGN_BOTTOM),
                        matcher.start(), matcher.end(), SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
            } catch (Throwable ignored) {
            }
        }
        tv.setText(ss);
        if (!need.isEmpty()) {
            Ui.bg(() -> {
                for (String u : need) fetch(u, px);
                Ui.ui(() -> apply(tv, text));
            });
        }
    }

    /** 表情选择面板：点一下把 [代码] 插到光标处。 */
    public static void showPanel(final Activity a, final EditText et) {
        final Map<String, String> m = map();
        if (m.isEmpty()) {
            Ui.toast(a, "表情包加载中…");
            Ui.bg(() -> {
                ensure();
                Ui.ui(() -> showPanel(a, et));
            });
            return;
        }
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(a, 6), Ui.dp(a, 4), Ui.dp(a, 6), Ui.dp(a, 4));
        int cell = Ui.dp(a, 30);
        LinearLayout row = null;
        int col = 0;
        int n = 0;
        for (Map.Entry<String, String> e : m.entrySet()) {
            if (n++ >= 72) break;
            if (col == 0) {
                row = new LinearLayout(a);
                row.setOrientation(LinearLayout.HORIZONTAL);
                box.addView(row);
            }
            final String code = e.getKey();
            ImageView iv = new ImageView(a);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setPadding(Ui.dp(a, 2), Ui.dp(a, 2), Ui.dp(a, 2), Ui.dp(a, 2));
            ImageLoader.load(e.getValue(), iv, cell);
            iv.setOnClickListener(v -> {
                int start = Math.max(et.getSelectionStart(), 0);
                et.getText().insert(start, code);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(cell, cell);
            row.addView(iv, lp);
            if (++col >= 7) col = 0;
        }
        ScrollView sc = Ui.scrollView(a);
        sc.setVerticalScrollBarEnabled(false);
        sc.addView(box);
        Sheet.show(a, "表情 · 点一下插入", sc, "清空输入", () -> et.setText(""),
                "关闭", null);
    }

    /** 给面板/外部用的 URL 列表。 */
    public static List<Models.Item> items() {
        List<Models.Item> out = new ArrayList<>();
        for (Map.Entry<String, String> e : map().entrySet()) {
            Models.Item it = new Models.Item();
            it.title = e.getKey();
            it.cover = e.getValue();
            out.add(it);
        }
        return out;
    }
}
