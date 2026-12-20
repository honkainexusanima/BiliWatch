package com.bili.watch.scan;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;

/** 通过主应用的 signature 级 Provider 读取当前账号，并把扫码得到的账号写回主应用。 */
final class SessionClient {
    static final String AUTHORITY = "com.bili.watch.session";

    static final class Session {
        String accountJson = "";
        String name = "";
        String mid = "";
        boolean ok = false;

        boolean loggedIn() {
            return ok && accountJson != null && !accountJson.trim().isEmpty();
        }
    }

    private SessionClient() {}

    static Uri uri() {
        return Uri.parse("content://" + AUTHORITY + "/session");
    }

    static Session load(Context c) {
        Session s = new Session();
        Cursor cur = null;
        try {
            cur = c.getContentResolver().query(uri(), null, null, null, null);
            if (cur == null || !cur.moveToFirst()) throw new IllegalStateException("no session");
            s.accountJson = value(cur, "account_json");
            s.name = value(cur, "name");
            s.mid = value(cur, "mid");
            s.ok = !value(cur, "logged").isEmpty();
        } catch (Throwable e) {
            s.ok = false;
        } finally {
            if (cur != null) cur.close();
        }
        return s;
    }

    /** 把账号写进主应用；返回主应用给的提示文本，失败时抛出。 */
    static String importAccount(Context c, String accountJson) throws Exception {
        Bundle args = new Bundle();
        args.putString("account", accountJson);
        Bundle out = c.getContentResolver().call(uri(), "import", null, args);
        if (out == null) throw new IllegalException("主应用没有响应");
        if (!out.getBoolean("ok", false)) {
            String msg = out.getString("msg", "导入失败");
            throw new IllegalException(msg == null || msg.isEmpty() ? "导入失败" : msg);
        }
        return out.getString("msg", "已登录");
    }

    static final class IllegalException extends Exception {
        IllegalException(String m) { super(m); }
    }

    private static String value(Cursor c, String name) {
        int i = c.getColumnIndex(name);
        if (i < 0 || c.isNull(i)) return "";
        String v = c.getString(i);
        return v == null ? "" : v;
    }
}
