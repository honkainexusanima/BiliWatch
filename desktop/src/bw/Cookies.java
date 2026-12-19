package bw;

import com.bili.watch.Prefs;

import java.util.LinkedHashMap;
import java.util.Map;

/** 把浏览器里整段 Cookie 拆成手机端同名的键。 */
final class Cookies {
    private Cookies() {
    }

    static int importTo(String raw) {
        if (raw == null) return 0;
        Map<String, String> kv = new LinkedHashMap<>();
        for (String part : raw.replace("\n", ";").replace("\r", ";").split(";")) {
            int eq = part.indexOf('=');
            if (eq <= 0) continue;
            String k = part.substring(0, eq).trim();
            String v = part.substring(eq + 1).trim();
            if (k.isEmpty() || v.isEmpty()) continue;
            kv.put(k, v);
        }
        int n = 0;
        String[] keys = {"SESSDATA", "bili_jct", "DedeUserID", "buvid3", "buvid4",
                "buvid4", "b_nut", "bili_ticket", "sid", "DedeUserID__ckMd5"};
        for (String k : keys) {
            String v = kv.get(k);
            if (v == null) continue;
            Prefs.set(k, v);
            n++;
        }
        return kv.containsKey("SESSDATA") ? Math.max(1, n) : 0;
    }
}
