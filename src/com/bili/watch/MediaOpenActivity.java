package com.bili.watch;

import android.app.Activity;
import android.content.Intent;
import android.content.ClipData;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;

/**
 * 系统"打开方式"入口：其它应用/文件管理器把视频或音频交给本应用时，
 * 把 content:// 或 file:// 的 Uri 转交给内置播放器（PlayerActivity 的本地播放分支）。
 */
public class MediaOpenActivity extends Activity {

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        go(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        go(i);
    }

    private void go(Intent it) {
        Uri u = it == null ? null : it.getData();
        if (u == null && it != null && it.getExtras() != null) {
            Object raw = it.getExtras().get(Intent.EXTRA_STREAM);
            if (raw instanceof Uri) {
                u = (Uri) raw;
            } else if (raw instanceof java.util.List) {
                java.util.List<?> list = (java.util.List<?>) raw;
                if (!list.isEmpty() && list.get(0) instanceof Uri) u = (Uri) list.get(0);
            }
        }
        if (u == null) {
            Ui.toast(this, "没认出这个链接");
            finish();
            return;
        }
        String name = null;
        Cursor c = null;
        try {
            c = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME},
                    null, null, null);
            if (c != null && c.moveToFirst()) name = c.getString(0);
        } catch (Throwable ignored) {
        } finally {
            if (c != null) {
                try {
                    c.close();
                } catch (Throwable ignored) {
                }
            }
        }
        if (name == null || name.isEmpty()) name = u.getLastPathSegment();
        String mime = null;
        try {
            mime = getContentResolver().getType(u);
        } catch (Throwable ignored) {
        }
        Intent p = new Intent(this, PlayerActivity.class);
        if (mime != null && mime.startsWith("audio/")) p.putExtra("audio_first", true);
        p.putExtra("local_uri", u.toString());
        if (name != null && !name.isEmpty()) p.putExtra("title", name);
        // 外部应用给的 content:// 读取授权只在 data/clipData 上随 Intent 传递，
        // 只放在 extra 字符串里会让播放器 setDataSource 抛 SecurityException。
        p.setData(u);
        p.setClipData(ClipData.newRawUri("", u));
        p.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(p);
        overridePendingTransition(0, 0);
        finish();
    }
}
