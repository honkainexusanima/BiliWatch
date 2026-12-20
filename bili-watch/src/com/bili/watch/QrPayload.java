package com.bili.watch;

import android.util.Base64;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * 设备间登录码协议：BWLOGIN1:&lt;秒级时间戳&gt;:&lt;base64url(gzip(账号JSON))&gt;:&lt;签名&gt;
 * 签名防篡改，时间戳限制 10 分钟内有效；账号 JSON 与主应用的 rebili.accounts 结构一致。
 */
final class QrPayload {
    static final String PREFIX = "BWLOGIN1";
    static final long TTL_SECONDS = 600;
    private static final String KEY = "biliwatch-scan-login-v1";

    private QrPayload() {}

    static String encode(String accountJson) throws Exception {
        long ts = System.currentTimeMillis() / 1000;
        String body = Base64.encodeToString(gzip(accountJson), Base64.URL_SAFE | Base64.NO_WRAP);
        return PREFIX + ":" + ts + ":" + body + ":" + sign(ts + ":" + body);
    }

    /**
     * 只打包登录必需的三条 Cookie：SESSDATA / bili_jct / DedeUserID。
     * buvid3、buvid4、b_nut 是设备指纹，导入后 Net.ensureDevice() 会重新申请，
     * 头像和昵称改由 nav() 回填，这样二维码能从 85 格降到 61 格左右，小屏才扫得到。
     */
    static String encodeFor(Accounts.Account a) throws Exception {
        if (a == null) throw new Exception("账号为空");
        org.json.JSONObject o = new org.json.JSONObject();
        o.put("mid", a.mid);
        if (a.name != null && !a.name.isEmpty()) o.put("name", a.name);
        o.put("cookies", coreCookies(a.cookies));
        if (a.refreshToken != null && !a.refreshToken.isEmpty()) o.put("refresh_token", a.refreshToken);
        return encode(o.toString());
    }

    /** 三条必需 Cookie，按 B 站顺序拼接。 */
    static String coreCookies(String cookies) {
        StringBuilder sb = new StringBuilder();
        String sess = Accounts.cookieValue(cookies, "SESSDATA");
        String csrf = Accounts.cookieValue(cookies, "bili_jct");
        String mid = Accounts.cookieValue(cookies, "DedeUserID");
        if (!sess.isEmpty()) sb.append("SESSDATA=").append(sess);
        if (!csrf.isEmpty()) sb.append(sb.length() > 0 ? "; " : "").append("bili_jct=").append(csrf);
        if (!mid.isEmpty()) sb.append(sb.length() > 0 ? "; " : "").append("DedeUserID=").append(mid);
        return sb.toString();
    }

    /** 直接解成账号对象；不是本协议、过期或签名不对时返回 null。 */
    static Accounts.Account decodeAccount(String raw) {
        String json = decode(raw);
        if (json == null) return null;
        try {
            Accounts.Account a = Accounts.Account.fromJson(new org.json.JSONObject(json));
            if (a == null || Accounts.cookieValue(a.cookies, "SESSDATA").isEmpty()) return null;
            return a;
        } catch (Throwable e) {
            return null;
        }
    }

    /** 内容看着像本协议（可能已过期），用于区分“过期”和“根本不是登录码”。 */
    static boolean looks(String raw) {
        return raw != null && raw.trim().startsWith(PREFIX);
    }

    /** 返回账号 JSON；不是本协议或校验失败时返回 null。 */
    static String decode(String raw) {
        if (raw == null) return null;
        String text = raw.trim();
        String[] p = text.split(":");
        if (p.length != 4 || !PREFIX.equals(p[0])) return null;
        long ts;
        try {
            ts = Long.parseLong(p[1]);
        } catch (Throwable e) {
            return null;
        }
        long now = System.currentTimeMillis() / 1000;
        if (Math.abs(now - ts) > TTL_SECONDS) return null;
        try {
            if (!sign(p[1] + ":" + p[2]).equals(p[3])) return null;
            return unzip(Base64.decode(p[2], Base64.URL_SAFE | Base64.NO_WRAP));
        } catch (Throwable e) {
            return null;
        }
    }

    private static byte[] gzip(String s) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        GZIPOutputStream gz = new GZIPOutputStream(bo);
        gz.write(s.getBytes("UTF-8"));
        gz.finish();
        gz.close();
        return bo.toByteArray();
    }

    private static String unzip(byte[] b) throws Exception {
        GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(b));
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[2048];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return new String(bo.toByteArray(), "UTF-8");
    }

    private static String sign(String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(KEY.getBytes("UTF-8"), "HmacSHA256"));
        byte[] out = mac.doFinal(data.getBytes("UTF-8"));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            sb.append(Character.forDigit((out[i] >> 4) & 0xF, 16));
            sb.append(Character.forDigit(out[i] & 0xF, 16));
        }
        return sb.toString();
    }

}
