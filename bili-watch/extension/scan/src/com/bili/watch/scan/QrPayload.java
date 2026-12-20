package com.bili.watch.scan;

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

    static String nameOf(String accountJson) {
        try {
            return new org.json.JSONObject(accountJson).optString("name", "");
        } catch (Throwable e) {
            return "";
        }
    }
}
