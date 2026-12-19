package android.net;

/** 桌面端最小替身：BiliApi 只用 Uri.encode 做 URL 编码。 */
public final class Uri {
    public static String encode(String s) {
        if (s == null) return "";
        try {
            return java.net.URLEncoder.encode(s, "UTF-8").replace("+", "%20");
        } catch (Exception e) {
            return s;
        }
    }

    private Uri() {
    }
}
