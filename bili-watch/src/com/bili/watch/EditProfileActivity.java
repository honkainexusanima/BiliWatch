package com.bili.watch;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 个人资料：改昵称、换头像（头像走图床后再提交），签名走独立页。 */
public class EditProfileActivity extends Activity {

    public static Intent intent(Activity a) {
        return new Intent(a, EditProfileActivity.class);
    }

    private static final int REQ_FACE = 7401;

    private ImageView faceView;
    private TextView nameView;
    private TextView statusView;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        body.addView(Ui.topBar(this, "个人资料", v -> finish(), null));

        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 22));

        LinearLayout head = Ui.row(this);
        head.setBackground(Ui.glass(this, 14));
        head.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));

        faceView = new Cards.RoundImageView(this, 16);
        faceView.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        faceView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        head.addView(faceView, Ui.lp(Ui.dp(this, 52), Ui.dp(this, 52)));

        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 8), 0, 0, 0);
        nameView = Ui.bold(this, Prefs.get("active_name", "未登录"), 11.5f, Ui.TEXT);
        nameView.setSingleLine(true);
        col.addView(nameView);
        statusView = Ui.text(this, "UID " + Prefs.get("active_mid", "0"), 8.5f, Ui.SUB);
        statusView.setPadding(0, Ui.dp(this, 2), 0, 0);
        col.addView(statusView);
        head.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        list.addView(head, Cards.fullWidth(this, 4));

        list.addView(row("改昵称", "半年内可改有限次数", v -> editName()));
        list.addView(row("换头像", "从本机相册选一张方图", v -> pickFace()));
        list.addView(row("刷新资料", "重新拉一次昵称头像", v -> loadProfile()));

        scroll.addView(list, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        body.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(body, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        loadProfile();
        return root;
    }

    private View row(String title, String sub, View.OnClickListener click) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.glass(this, 12));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        card.addView(Ui.bold(this, title, 10f, Ui.TEXT));
        TextView s = Ui.text(this, sub, 8f, Ui.SUB);
        s.setPadding(0, Ui.dp(this, 2), 0, 0);
        card.addView(s);
        card.setOnClickListener(click);
        return card;
    }

    private void loadProfile() {
        final long mid = mid();
        if (mid <= 0) {
            statusView.setText(Lang.t("未登录，先扫码登录"));
            return;
        }
        Ui.bg(() -> {
            Models.User u = null;
            String err = null;
            try {
                u = BiliApi.spaceInfo(mid);
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final Models.User got = u;
            final String error = err;
            Ui.ui(() -> {
                if (got != null) {
                    if (got.name != null && !got.name.isEmpty()) {
                        Prefs.set("active_name", got.name);
                        nameView.setText(got.name);
                    }
                    ImageLoader.load(got.face, faceView, Ui.dp(this, 52));
                } else if (error != null) {
                    Ui.toast(this, "读取资料失败：" + error);
                }
            });
        });
    }

    private void editName() {
        android.widget.EditText et = (android.widget.EditText) Sheet.field(this, "昵称（最多 20 字）");
        et.setText(Prefs.get("active_name", ""));
        LinearLayout wrap = Ui.col(this);
        wrap.addView(et, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));
        Sheet.confirmView(this, "修改昵称", wrap, "保存", () -> {
            final String name = et.getText().toString().trim();
            if (name.isEmpty()) {
                Ui.toast(this, "昵称不能为空");
                return;
            }
            if (name.length() > 20) {
                Ui.toast(this, "最多 20 个字");
                return;
            }
            Ui.toast(this, "提交中…");
            Ui.bg(() -> {
                String err = null;
                try {
                    BiliApi.updateName(name);
                } catch (Throwable t) {
                    err = t.getMessage();
                }
                final String error = err;
                Ui.ui(() -> {
                    if (error != null) {
                        Ui.toast(this, "改名失败：" + error);
                        return;
                    }
                    Prefs.set("active_name", name);
                    nameView.setText(name);
                    Ui.toast(this, "已改好");
                });
            });
        });
    }

    private void pickFace() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        try {
            startActivityForResult(i, REQ_FACE);
        } catch (Throwable t) {
            Ui.toast(this, "打不开相册");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_FACE || res != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        Ui.toast(this, "上传中…");
        Ui.bg(() -> {
            String err = null;
            String url = null;
            try {
                org.json.JSONObject up = Media.upload(this, uri, null);
                url = Media.picUrl(up);
                BiliApi.updateFace(url);
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final String error = err;
            final String face = url;
            Ui.ui(() -> {
                if (error != null) {
                    Ui.toast(this, "换头像失败：" + error);
                    return;
                }
                if (face != null) ImageLoader.load(face, faceView, Ui.dp(this, 52));
                Ui.toast(this, "头像已更换");
            });
        });
    }

    private long mid() {
        try {
            return Long.parseLong(Prefs.get("active_mid", "0"));
        } catch (Throwable t) {
            return 0;
        }
    }
}
