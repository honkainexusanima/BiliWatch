package com.bili.watch.scan;

import android.content.Context;

/** 外部调用前的宿主可用性检查。 */
final class ScanSessionAccess {
    private ScanSessionAccess() {}

    static boolean mainInstalled(Context c) {
        try {
            c.getPackageManager().getPackageInfo("com.bili.watch", 0);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }
}
