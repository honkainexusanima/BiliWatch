package com.bili.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;

import java.util.List;

/** 关注动态：图文流，支持表情与图片（含动图）。 */
public class DynamicsActivity extends Activity {
    private static final int REQ_PUB_PIC = 0x2101;
    private LinearLayout list;
    private ScrollView scroll;
    private TextView more;
    private int page = 1;
    private boolean loading;

    private EditText pubEdit;
    private JSONArray pubPics;
    private TextView pubLabel;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        Ui.bg(Emotes::ensure);
        load(1);
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);

        TextView post = Ui.chip(this, "发动态");
        post.setOnClickListener(v -> showPublish());
        body.addView(Ui.topBar(this, "关注动态", v -> finish(), post));

        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 10));
        scroll.addView(list);
        body.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        more = Ui.button(this, "加载更多动态");
        more.setOnClickListener(v -> load(page + 1));
        body.addView(more, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 28)));
        root.addView(body, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void load(final int p) {
        if (loading) return;
        loading = true;
        more.setText("加载中…");
        Ui.bg(() -> {
            List<Models.Dynamic> got = null;
            String err = null;
            try {
                got = BiliApi.dynamicFeed(p);
            } catch (Throwable t) {
                err = t.getMessage() == null ? "动态加载失败" : t.getMessage();
            }
            final List<Models.Dynamic> items = got;
            final String fe = err;
            Ui.ui(() -> {
                loading = false;
                more.setText("加载更多动态");
                if (items == null) {
                    if (list.getChildCount() == 0) list.addView(Cards.empty(this, fe));
                    Ui.toast(this, fe);
                    return;
                }
                if (p == 1) list.removeAllViews();
                if (items.isEmpty()) {
                    if (list.getChildCount() == 0) list.addView(Cards.empty(this, "关注的人还没发动态"));
                    return;
                }
                page = p;
                for (Models.Dynamic d : items) list.addView(card(d), Cards.fullWidth(this, 5));
            });
        });
    }

    private View card(final Models.Dynamic d) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));

        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView face = new Cards.RoundImageView(this, 10);
        face.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(d.face, face, Ui.dp(this, 18));
        head.addView(face, Ui.lp(Ui.dp(this, 18), Ui.dp(this, 18)));
        TextView name = Ui.text(this, d.name, 9, Ui.ACCENT2);
        name.setSingleLine(true);
        name.setPadding(Ui.dp(this, 5), 0, 0, 0);
        head.addView(name, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        head.addView(Ui.text(this, ago(d.ctime), 7.5f, Ui.SUB));
        card.addView(head);

        TextView text = Ui.text(this, "", 9, Ui.TEXT);
        text.setPadding(0, Ui.dp(this, 4), 0, 0);
        Emotes.apply(text, d.text);
        card.addView(text);

        if (!d.pics.isEmpty()) {
            LinearLayout pics = Ui.row(this);
            pics.setPadding(0, Ui.dp(this, 4), 0, 0);
            int n = 0;
            for (final String url : d.pics) {
                if (n++ >= 3) break;
                View iv = Media.imageView(this, url, Ui.dp(this, 62), Ui.dp(this, 48));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        Ui.dp(this, 62), Ui.dp(this, 48));
                lp.rightMargin = Ui.dp(this, 3);
                pics.addView(iv, lp);
                iv.setOnClickListener(v -> Media.showImage(this, url));
            }
            card.addView(pics);
        }

        LinearLayout stat = Ui.row(this);
        stat.setPadding(0, Ui.dp(this, 4), 0, 0);
        stat.addView(Ui.text(this, "赞 " + Ui.num(d.likes) + "  评 " + Ui.num(d.comments)
                + "  转 " + Ui.num(d.forwards), 7.5f, Ui.SUB), Ui.lp(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        if (d.mid > 0) {
            TextView up = Ui.chip(this, "TA 的主页");
            up.setOnClickListener(v -> startActivity(
                    FeedActivity.intent(this, "up", d.name, d.mid, "")));
            stat.addView(up);
        }
        card.addView(stat);
        card.setOnClickListener(v -> startActivity(DynamicDetailActivity.intent(this, d.id)));
        return card;
    }

    private String ago(long sec) {
        if (sec <= 0) return "";
        long now = System.currentTimeMillis() / 1000;
        long d = now - sec;
        if (d < 60) return "刚刚";
        if (d < 3600) return (d / 60) + " 分钟前";
        if (d < 86400) return (d / 3600) + " 小时前";
        if (d < 86400 * 30) return (d / 86400) + " 天前";
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("MM-dd");
        return f.format(new java.util.Date(sec * 1000));
    }

    /* ---------------- 发动态 ---------------- */

    private void showPublish() {
        if (!Net.logged()) {
            Ui.toast(this, "请先登录");
            return;
        }
        final EditText et = new EditText(this);
        et.setHint("这一刻的想法…支持表情与图片");
        et.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.sp(this, 10));
        et.setTextColor(Ui.TEXT);
        et.setHintTextColor(Ui.SUB);
        et.setBackground(Ui.stroke(0x14FFFFFF, 0x33FFFFFF, 10, this));
        et.setMinLines(3);
        et.setGravity(Gravity.TOP | Gravity.START);
        et.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        pubEdit = et;
        pubPics = new JSONArray();

        LinearLayout wrap = Ui.col(this);
        wrap.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), 0);
        wrap.addView(et);

        LinearLayout tools = Ui.row(this);
        tools.setPadding(0, Ui.dp(this, 4), 0, 0);
        TextView emo = Ui.chip(this, "表情");
        emo.setOnClickListener(v -> Emotes.showPanel(this, et));
        tools.addView(emo);
        TextView pic = Ui.chip(this, "加图");
        pic.setOnClickListener(v -> pickPubPic());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(this, 4);
        tools.addView(pic, lp);
        pubLabel = Ui.text(this, "", 7.5f, Ui.SUB);
        pubLabel.setPadding(Ui.dp(this, 5), 0, 0, 0);
        tools.addView(pubLabel, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        wrap.addView(tools);

        Sheet.confirmView(this, "发动态", wrap, "发布", this::publishNow);
    }

    private void pickPubPic() {
        if (pubPics != null && pubPics.length() >= 3) {
            Ui.toast(this, "最多 3 张图");
            return;
        }
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivityForResult(i, REQ_PUB_PIC);
        } catch (Throwable t) {
            Ui.toast(this, "系统不支持选图");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_PUB_PIC || res != RESULT_OK || data == null || data.getData() == null) return;
        final android.net.Uri uri = data.getData();
        Ui.toast(this, "上传中…");
        Ui.bg(() -> {
            try {
                org.json.JSONObject up = Media.upload(this, uri, null);
                Ui.ui(() -> {
                    if (pubPics == null) pubPics = new JSONArray();
                    pubPics.put(Media.dynamicPic(up));
                    if (pubLabel != null) pubLabel.setText("已附 " + pubPics.length() + " 图");
                    Ui.toast(this, "图片已就绪");
                });
            } catch (Throwable t) {
                Ui.ui(() -> Ui.toast(this, "上传失败：" + t.getMessage()));
            }
        });
    }

    private void publishNow() {
        final String text = pubEdit == null ? "" : pubEdit.getText().toString().trim();
        final JSONArray pics = pubPics == null || pubPics.length() == 0 ? null : pubPics;
        if (text.isEmpty() && pics == null) {
            Ui.toast(this, "写点内容或加张图");
            return;
        }
        Ui.toast(this, "发布中…");
        Ui.bg(() -> {
            try {
                BiliApi.publishDynamic(text, pics);
                Ui.ui(() -> {
                    Ui.toast(this, "动态已发布");
                    load(1);
                });
            } catch (Throwable t) {
                Ui.ui(() -> Ui.toast(this, "发布失败：" + t.getMessage()));
            }
        });
    }
}
