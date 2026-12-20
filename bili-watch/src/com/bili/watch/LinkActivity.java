package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 打开链接：粘贴 B 站链接或分享文案，识别后跳到对应页面。 */
public class LinkActivity extends Activity {
    private EditText input;
    private TextView hint;

    public static Intent intent(Context c) {
        return new Intent(c, LinkActivity.class);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        String fromView = null;
        Intent it = getIntent();
        if (it != null) {
            if (it.getData() != null) fromView = it.getData().toString();
            else if (it.getStringExtra(Intent.EXTRA_TEXT) != null)
                fromView = it.getStringExtra(Intent.EXTRA_TEXT);
        }
        if (fromView != null && !fromView.isEmpty()) {
            String s = Links.canonical(Links.stripText(fromView));
            input.setText(s);
            refresh();
            String low = s.toLowerCase(java.util.Locale.ROOT);
            if (low.startsWith("http") && !Links.looks(s)) {
                // 不是 B 站链接：既然用户让本应用打开，就用内置浏览器显示
                openInBrowser(s);
                return;
            }
            openNow();
        }
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        page.addView(Ui.topBar(this, "打开链接", v -> finish(), null));

        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = Ui.col(this);
        body.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 10));

        LinearLayout box = Ui.col(this);
        box.setBackground(Ui.glass(this, 12));
        box.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));

        input = new EditText(this);
        input.setHint("粘贴链接或分享文案");
        input.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.sp(this, 9));
        input.setTextColor(Ui.TEXT);
        input.setHintTextColor(Ui.SUB);
        input.setBackground(null);
        input.setMinLines(2);
        input.setMaxLines(4);
        input.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 3));
        input.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {
                refresh();
            }
        });
        box.addView(input, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        body.addView(box, Cards.fullWidth(this, 3));

        hint = Ui.text(this, "BV/av、ss/ep、cv、空间、直播、动态", 8, Ui.SUB);
        hint.setPadding(0, Ui.dp(this, 5), 0, 0);
        body.addView(hint, Cards.fullWidth(this, 2));

        LinearLayout acts = Ui.row(this);
        TextView paste = Ui.chip(this, "粘贴");
        paste.setOnClickListener(v -> pasteFromClip());
        acts.addView(paste);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(this, 4);
        TextView web = Ui.chip(this, "网页");
        web.setOnClickListener(v -> {
            String s = Links.canonical(Links.stripText(input.getText().toString()));
            if (!s.toLowerCase(java.util.Locale.ROOT).startsWith("http")) {
                Ui.toast(this, "先填一个网址");
                return;
            }
            openInBrowser(s);
        });
        acts.addView(web, lp);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        wlp.leftMargin = Ui.dp(this, 4);
        TextView open = Ui.accentButton(this, "打开");
        open.setOnClickListener(v -> openNow());
        acts.addView(open, wlp);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        alp.topMargin = Ui.dp(this, 6);
        body.addView(acts, alp);

        TextView note = Ui.text(this,
                "别的应用点链接选本应用，会跳对应页。", 8f, Ui.SUB);
        note.setPadding(0, Ui.dp(this, 8), 0, 0);
        body.addView(note, Cards.fullWidth(this, 2));

        scroll.addView(body);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void pasteFromClip() {
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null || cm.getPrimaryClip() == null || cm.getPrimaryClip().getItemCount() == 0) {
                Ui.toast(this, "剪贴板是空的");
                return;
            }
            CharSequence t = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
            String s = t == null ? "" : Links.stripText(t.toString());
            input.setText(s);
        } catch (Throwable e) {
            Ui.toast(this, "读不到剪贴板");
        }
    }

    private void refresh() {
        String raw = input.getText().toString().trim();
        if (raw.isEmpty()) {
            hint.setTextColor(Ui.SUB);
            hint.setText(Lang.t("BV/av、ss/ep、cv、空间、直播、动态"));
            return;
        }
        String s = Links.stripText(raw);
        Links.Hit h = Links.detect(s);
        hint.setTextColor(h.ok ? Ui.ACCENT2 : 0xFFE0575C);
        hint.setText(h.ok ? "识别为：" + h.label : "没找到能识别的 B 站链接");
    }

    private void openNow() {
        String raw = input.getText().toString().trim();
        if (raw.isEmpty()) {
            Ui.toast(this, "先粘贴一个链接");
            return;
        }
        String s = Links.canonical(Links.stripText(raw));
        if (!Links.looks(s)) {
            if (s.toLowerCase(java.util.Locale.ROOT).startsWith("http")) {
                openInBrowser(s);
                return;
            }
            Ui.toast(this, "没认出链接，B 站地址或普通网址都行");
            return;
        }
        if (Links.open(this, s)) {
            new android.os.Handler().postDelayed(this::finish, 500);
        }
    }

    /** 交给内置浏览器；系统没有 WebView 时浏览器面板里会给复制/外部打开的出口。 */
    private void openInBrowser(String url) {
        startActivity(BrowserActivity.intent(this, url));
        new android.os.Handler().postDelayed(this::finish, 400);
    }
}
