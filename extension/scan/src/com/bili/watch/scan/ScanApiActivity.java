package com.bili.watch.scan;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** 外部应用唯一的扫码入口：先按调用包名做授权，再打开扫码页。 */
public class ScanApiActivity extends Activity {
    private static final int REQ_AUTH = 1001;
    private static final int REQ_SCAN = 1002;

    private String caller;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        caller = getCallingPackage();
        if (caller == null || caller.trim().isEmpty()) {
            finishError("caller_required", "请由外部应用通过 startActivityForResult 调用");
            return;
        }

        int state = AuthStore.state(this, caller);
        if (state == AuthStore.ALLOW) {
            openScanner();
        } else if (state == AuthStore.DENY) {
            finishError("denied", "该应用已被拒绝使用扫码助手");
        } else {
            Intent i = new Intent(this, ScanAuthActivity.class);
            i.putExtra("caller", caller);
            i.putExtra("label", AuthStore.label(this, caller));
            startActivityForResult(i, REQ_AUTH);
        }
    }

    private void openScanner() {
        if (!ScanSessionAccess.mainInstalled(this)) {
            finishError("main_missing", "需要先安装 BiliWatch 主应用才能导入账号");
            return;
        }
        Intent i = new Intent(this, ScanActivity.class);
        i.putExtra("external", true);
        i.putExtra("source_package", caller);
        String mode = getIntent().getStringExtra(ScanApiContract.EXTRA_MODE);
        if (mode != null) i.putExtra(ScanApiContract.EXTRA_MODE, mode);
        startActivityForResult(i, REQ_SCAN);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_AUTH) {
            String decision = data == null ? "" : data.getStringExtra("decision");
            if (res == RESULT_OK && "always".equals(decision)) {
                AuthStore.set(this, caller, AuthStore.ALLOW);
                openScanner();
            } else if (res == RESULT_OK && "once".equals(decision)) {
                openScanner();
            } else {
                if ("deny".equals(decision)) AuthStore.set(this, caller, AuthStore.DENY);
                finishError("denied", "用户未授权该应用使用扫码助手");
            }
        } else if (req == REQ_SCAN) {
            if (data == null) {
                finishError("cancelled", "扫码已取消");
            } else {
                setResult(res, data);
                finish();
            }
        }
    }

    private void finishError(String code, String message) {
        Intent d = new Intent();
        d.putExtra(ScanApiContract.EXTRA_ERROR, code);
        d.putExtra(ScanApiContract.EXTRA_MESSAGE, message);
        setResult(RESULT_CANCELED, d);
        finish();
    }
}
