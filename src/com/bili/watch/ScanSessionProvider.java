package com.bili.watch;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Binder;
import android.os.Bundle;

import org.json.JSONObject;

/**
 * 扫码登录扩展包（com.bili.watch.scan）的会话入口。
 * 使用 signature 级权限，只有同一证书签名的扩展包能读写；只交换当前账号与账号 JSON，不含任何密码。
 */
public class ScanSessionProvider extends ContentProvider {
    public static final String AUTHORITY = "com.bili.watch.session";
    public static final String PERMISSION = "com.bili.watch.READ_SESSION";

    private static final String[] COLUMNS = {"account_json", "name", "mid", "logged"};

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        MatrixCursor c = new MatrixCursor(COLUMNS);
        String json = "";
        String name = "";
        String mid = "0";
        String logged = "";
        try {
            Accounts.Account a = Accounts.current();
            if (a != null) {
                json = a.toJson().toString();
                name = a.name == null ? "" : a.name;
                mid = String.valueOf(a.mid);
                if (a.cookies != null && !a.cookies.trim().isEmpty()) logged = "1";
            }
        } catch (Throwable ignored) {
        }
        c.addRow(new Object[]{json, name, mid, logged});
        return c;
    }

    /** method=import：把扩展包扫到的账号写进账号表并切成当前登录。 */
    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        Bundle out = new Bundle();
        if (!sameSigner()) {
            out.putBoolean("ok", false);
            out.putString("msg", "调用方签名不一致");
            return out;
        }
        if (!"import".equals(method)) {
            out.putBoolean("ok", false);
            out.putString("msg", "不支持的调用");
            return out;
        }
        String json = extras == null ? "" : extras.getString("account", "");
        try {
            Accounts.Account a = Accounts.Account.fromJson(new JSONObject(json));
            if (a == null || a.cookies == null || a.cookies.trim().isEmpty() || a.mid <= 0) {
                out.putBoolean("ok", false);
                out.putString("msg", "缺 Cookie 或 UID");
                return out;
            }
            Accounts.add(a);
            Accounts.rememberCurrent();
            String name = a.name == null || a.name.isEmpty() ? "UID:" + a.mid : a.name;
            out.putBoolean("ok", true);
            out.putString("msg", "已登录为 " + name);
            return out;
        } catch (Throwable e) {
            String m = e.getMessage();
            out.putBoolean("ok", false);
            out.putString("msg", "写入失败：" + (m == null || m.isEmpty() ? "数据格式错误" : m));
            return out;
        }
    }

    /** call() 不受 readPermission 保护，必须自己校验调用方与主应用同一证书。 */
    private boolean sameSigner() {
        try {
            int uid = Binder.getCallingUid();
            if (uid == android.os.Process.myUid()) return true;
            PackageManager pm = getContext().getPackageManager();
            String[] pkgs = pm.getPackagesForUid(uid);
            if (pkgs == null) return false;
            Signature[] mine = pm.getPackageInfo(getContext().getPackageName(),
                    PackageManager.GET_SIGNATURES).signatures;
            for (String pkg : pkgs) {
                Signature[] theirs = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES).signatures;
                if (theirs == null || mine == null || theirs.length != mine.length) continue;
                boolean same = true;
                for (int i = 0; i < mine.length; i++) {
                    if (!mine[i].equals(theirs[i])) { same = false; break; }
                }
                if (same) return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    @Override
    public String getType(Uri uri) {
        return "vnd.android.cursor.item/vnd.bili.watch.session";
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
