package com.bili.watch;

import android.app.Activity;
import android.net.Uri;
import android.os.Bundle;

/**
 * 浏览器入口：让本应用出现在“打开方式 / 浏览器”里。
 * 只做转发——B 站链接进原生页面，其他网址进内置浏览器；
 * 设置里可以关掉这个入口，关掉后只有 B 站链接会交给本应用。
 */
public class BrowserEntryActivity extends Activity {

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        Uri data = getIntent() == null ? null : getIntent().getData();
        String url = data == null ? null : data.toString();
        if (url == null || url.trim().isEmpty()) {
            String text = getIntent() == null ? null : getIntent().getStringExtra(android.content.Intent.EXTRA_TEXT);
            url = text == null ? "" : Links.stripText(text);
        }
        url = Links.canonical(url);
        if (url.isEmpty()) {
            finish();
            return;
        }
        startActivity(LinkActivity.intent(this).setData(Uri.parse(url)));
        finish();
    }
}
