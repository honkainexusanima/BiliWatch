package com.watch.feedback;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

/** 反馈助手：页面完全内置，米游社手表版与哔哩哔哩手表版共用同一份实现。 */
public class FeedbackAssistantActivity extends Activity {
    private static final String STORE = "feedback_ext";
    private static final String[][] HOSTS = {
            {"com.bili.watch", "哔哩哔哩手表版"},
            {"com.miyoushe.watch", "米游社手表版"}
    };
    private WebView web;
}
