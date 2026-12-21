package com.bili.watch;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** 私信会话：显示/发送文字、表情、图片与动图。 */
public class ChatActivity extends Activity {
    private static final int REQ_CHAT_PIC = 0x2201;
    private long talker;
    private String name = "私信";
    private LinearLayout list;
    private ScrollView scroll;
    private EditText input;

    public static Intent intent(Activity a, long talker, String name) {
        Intent i = new Intent(a, ChatActivity.class);
        i.putExtra("talker", talker);
        i.putExtra("name", name);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        talker = getIntent().getLongExtra("talker", 0);
        String n = getIntent().getStringExtra("name");
        if (n != null && !n.isEmpty()) name = n;
        setContentView(build());
        Ui.bg(Emotes::ensure);
        load();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        body.addView(Ui.topBar(this, name, v -> finish(), null));

        scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 6));
        scroll.addView(list);
        body.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout bar = Ui.row(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 3));
        input = new EditText(this);
        input.setHint("发消息…");
        input.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.sp(this, 10));
        input.setTextColor(Ui.TEXT);
        input.setHintTextColor(Ui.SUB);
        input.setBackground(null);
        input.setSingleLine(true);
        bar.addView(input, Ui.lp(0, Ui.dp(this, 26), 1));

        TextView emo = Ui.chip(this, "表情");
        emo.setOnClickListener(v -> Emotes.showPanel(this, input));
        bar.addView(emo);
        FrameLayout pic = Ui.iconChip(this, "图"); pic.setMinimumWidth(Ui.dp(this, 30)); pic.setMinimumHeight(Ui.dp(this, 22));
        pic.setOnClickListener(v -> pickPic());
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        plp.leftMargin = Ui.dp(this, 3);
        bar.addView(pic, plp);
        TextView send = Ui.accentButton(this, "发送");
        send.setOnClickListener(v -> sendText());
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                Ui.dp(this, 40), Ui.dp(this, 26));
        slp.leftMargin = Ui.dp(this, 3);
        bar.addView(send, slp);
        body.addView(bar, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 32)));

        root.addView(body, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void load() {
        Ui.bg(() -> {
            List<Models.Msg> got = null;
            String err = null;
            try {
                got = BiliApi.chatHistory(talker);
            } catch (Throwable t) {
                err = Ui.msg(t, "消息加载失败");
            }
            final List<Models.Msg> msgs = got;
            final String fe = err;
            Ui.ui(() -> {
                list.removeAllViews();
                if (msgs == null) {
                    list.addView(Cards.empty(this, fe));
                    return;
                }
                if (msgs.isEmpty()) {
                    list.addView(Cards.empty(this, "还没聊过"));
                    return;
                }
                java.util.Collections.sort(msgs, (a, b) -> Long.compare(a.ts, b.ts));
                for (Models.Msg m : msgs) addBubble(m);
                scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
            });
        });
    }

    private void addBubble(final Models.Msg m) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
        row.setGravity(m.mine ? Gravity.END : Gravity.START);

        LinearLayout bubble = Ui.col(this);
        bubble.setBackground(m.mine ? Ui.round(0x33FB7299, 10, this) : Ui.glass(this, 10));
        bubble.setPadding(Ui.dp(this, 7), Ui.dp(this, 5), Ui.dp(this, 7), Ui.dp(this, 5));
        if (!m.img.isEmpty()) {
            View iv = Media.imageView(this, m.img, Ui.dp(this, 86), Ui.dp(this, 64));
            bubble.addView(iv);
            iv.setOnClickListener(v -> Media.showImage(this, m.img));
        }
        if (!m.text.isEmpty()) {
            TextView tv = Ui.text(this, "", 9, Ui.TEXT);
            Emotes.apply(tv, m.text);
            bubble.addView(tv);
        }
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        blp.leftMargin = Ui.dp(this, 40);
        blp.rightMargin = Ui.dp(this, 40);
        row.addView(bubble, blp);
        list.addView(row, Cards.fullWidth(this, 1));
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    private void sendText() {
        final String text = input == null ? "" : input.getText().toString().trim();
        if (text.isEmpty()) return;
        input.setText("");
        Models.Msg local = new Models.Msg();
        local.mine = true;
        local.text = text;
        local.ts = System.currentTimeMillis() / 1000;
        addBubble(local);
        Ui.bg(() -> {
            try {
                JSONObject c = new JSONObject().put("content", text);
                BiliApi.sendChat(talker, 1, c.toString());
            } catch (Throwable t) {
                final String msg = Ui.msg(t, "发送失败");
                Ui.ui(() -> {
                    Ui.toast(this, "发送失败：" + msg);
                    if (input != null && input.getText().toString().trim().isEmpty()) input.setText(text);
                });
            }
        });
    }

    private void pickPic() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivityForResult(i, REQ_CHAT_PIC);
        } catch (Throwable t) {
            Ui.toast(this, "系统不支持选图");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_CHAT_PIC || res != RESULT_OK || data == null || data.getData() == null) return;
        final android.net.Uri uri = data.getData();
        Ui.toast(this, "上传图片中…");
        Ui.bg(() -> {
            try {
                JSONObject up = Media.upload(this, uri, null);
                String content = Media.chatPicContent(up);
                BiliApi.sendChat(talker, 2, content);
                final Models.Msg m = new Models.Msg();
                m.mine = true;
                m.type = 2;
                m.img = Media.picUrl(up);
                m.ts = System.currentTimeMillis() / 1000;
                Ui.ui(() -> addBubble(m));
            } catch (Throwable t) {
                Ui.ui(() -> Ui.toast(this, "发送失败：" + t.getMessage()));
            }
        });
    }
}
