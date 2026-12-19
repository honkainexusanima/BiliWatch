package com.bili.watch;

/** 桌面端替身：手机端的账号列表依赖 ContentResolver，桌面只保留当前登录。 */
public final class Accounts {
    public static void rememberCurrent() {
        Prefs.set("accounts_json", "[]");
    }

    private Accounts() {
    }
}
