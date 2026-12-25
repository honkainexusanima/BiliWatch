package com.bili.watch.youtube;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.List;
import java.util.Locale;

/**
 * YouTube 视频详情 + 评论。
 * <p>
 * 播放本身交给主程序（BiliWatch PlayerActivity 的串流模式），这里只做接口数据：
 * 简介、点赞/踩、订阅、评论翻页、写评论、相关视频。播放器代码一行都不重复。
 */
public class YtDetailActivity extends Activity {

    private final Yt yt = new Yt(this);
    private String vid, name;
    private final java.util.concurrent.ExecutorService io =
            java.util.concurrent.Executors.newFixedThreadPool(2);
    private final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());

    private TextView meta, subChip, likeChip, desc;
    private LinearLayout commentBox, relatedBox;
    private YtDetail detail;
    private boolean subscribed;
    private String createParams, commentCont;
    private boolean commentsLoading;
    private TextView loadingNote;
    private int token;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        vid = getIntent().getStringExtra("video_id");
        name = getIntent().getStringExtra("title");
        if (vid == null || vid.isEmpty()) {
            finish();
            return;
        }
        build();
        loadDetail();
    }

    private void build() {
        LinearLayout page = YtTheme.col(this);
        page.setBackgroundColor(YtTheme.BG);

        LinearLayout bar = YtTheme.row(this);
        bar.setPadding(YtTheme.dp(this, 5), YtTheme.dp(this, 4), YtTheme.dp(this, 5), YtTheme.dp(this, 4));
        TextView back = YtTheme.bold(this, "←", 11, YtTheme.TEXT);
        back.setPadding(YtTheme.dp(this, 4), 0, YtTheme.dp(this, 6), 0);
        back.setOnClickListener(v -> finish());
        bar.addView(back);
        TextView t = YtTheme.bold(this, TextUtils.isEmpty(name) ? "YouTube" : name, 9.5f, YtTheme.TEXT);
        t.setMaxLines(1);
        t.setEllipsize(TextUtils.TruncateAt.END);
        bar.addView(t, YtTheme.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        page.addView(bar);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout info = YtTheme.col(this);
        info.setPadding(YtTheme.dp(this, 6), 0, YtTheme.dp(this, 6), YtTheme.dp(this, 10));
        scroll.addView(info, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, YtTheme.lp(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        meta = YtTheme.text(this, "正在读取…", 7.5f, YtTheme.SUB);
        meta.setLineSpacing(YtTheme.dp(this, 1), 1.12f);
        info.addView(meta);

        android.widget.HorizontalScrollView chipScroll = new android.widget.HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.setPadding(0, YtTheme.dp(this, 5), 0, 0);
        LinearLayout chips = YtTheme.row(this);
        chips.addView(chip("播放", () -> YtPlay.open(this, vid, name), YtTheme.ACCENT));
        likeChip = chip("赞", () -> actLike(), YtTheme.TEXT);
        chips.addView(likeChip);
        chips.addView(chip("踩", this::actDislike, YtTheme.TEXT));
        subChip = chip("订阅", this::actSub, YtTheme.TEXT);
        chips.addView(subChip);
        chips.addView(chip("评论", () -> {
            if (commentCont == null && (detail == null || detail.commentsToken == null)) {
                toast("评论还没准备好");
            } else {
                loadComments(null);
            }
        }, YtTheme.TEXT));
        chips.addView(chip("分享", this::share, YtTheme.TEXT));
        chips.addView(chip("浏览器", this::openExternal, YtTheme.TEXT));
        chipScroll.addView(chips);
        info.addView(chipScroll);

        desc = YtTheme.text(this, "", 8, YtTheme.SUB);
        desc.setLineSpacing(YtTheme.dp(this, 1), 1.15f);
        desc.setPadding(0, YtTheme.dp(this, 5), 0, 0);
        desc.setMaxLines(6);
        desc.setEllipsize(TextUtils.TruncateAt.END);
        desc.setOnClickListener(v -> {
            if (desc.getMaxLines() == 6) desc.setMaxLines(80);
            else desc.setMaxLines(6);
        });
        info.addView(desc);

        commentBox = YtTheme.col(this);
        commentBox.setPadding(0, YtTheme.dp(this, 6), 0, 0);
        info.addView(commentBox);
        commentBox.addView(section("评论"));
        commentBox.addView(note("点上面的「评论」加载"));

        relatedBox = YtTheme.col(this);
        relatedBox.setPadding(0, YtTheme.dp(this, 6), 0, 0);
        info.addView(relatedBox);
        relatedBox.addView(section("相关视频"));

        setContentView(page);
    }

    private TextView section(String s) {
        TextView t = YtTheme.bold(this, s, 9, YtTheme.TEXT);
        t.setPadding(0, YtTheme.dp(this, 3), 0, YtTheme.dp(this, 2));
        return t;
    }

    private TextView note(String s) {
        TextView t = YtTheme.text(this, s, 8, YtTheme.SUB);
        t.setLineSpacing(YtTheme.dp(this, 1), 1.15f);
        t.setPadding(0, YtTheme.dp(this, 3), 0, 0);
        return t;
    }

    private TextView chip(String label, Runnable r, int color) {
        TextView t = YtTheme.bold(this, label, 8, color);
        t.setGravity(Gravity.CENTER);
        t.setPadding(YtTheme.dp(this, 6), YtTheme.dp(this, 3),
                YtTheme.dp(this, 6), YtTheme.dp(this, 3));
        t.setBackground(YtTheme.stroke(YtTheme.CARD, YtTheme.LINE, 8, this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = YtTheme.dp(this, 4);
        t.setLayoutParams(lp);
        t.setOnClickListener(v -> r.run());
        return t;
    }

    /* ---------------- 详情 ---------------- */

    private void loadDetail() {
        final int my = ++token;
        io.execute(() -> {
            JSONObject resp = null;
            try {
                resp = yt.next(vid, null);
            } catch (Throwable ignored) {
            }
            final JSONObject r = resp;
            ui.post(() -> {
                if (my != token || isFinishing()) return;
                if (r == null) {
                    meta.setText("详情加载失败，检查网络后重进这一页");
                    return;
                }
                detail = YtDetail.of(r);
                String h = detail.head();
                String base = h == null ? "" : h.replace("\n", " · ");
                StringBuilder sb = new StringBuilder();
                if (detail.title != null && !detail.title.isEmpty()) sb.append(detail.title);
                if (!base.isEmpty()) {
                    if (sb.length() > 0) sb.append("\n");
                    sb.append(base);
                }
                meta.setText(sb.length() == 0 ? "（没有信息）" : sb.toString());
                String d = detail.desc == null ? "" : detail.desc.trim();
                desc.setText(d.isEmpty() ? "（没有简介）" : d);
                subscribed = detail.subscribed;
                subChip.setText(subscribed ? "已订阅" : "订阅");
                subChip.setTextColor(subscribed ? YtTheme.SUB : YtTheme.ACCENT);
                createParams = detail.createCommentParams;
                addRelated(detail.related.items);
            });
        });
    }

    private void addRelated(List<YtItem> items) {
        if (relatedBox == null || items == null) return;
        while (relatedBox.getChildCount() > 1) relatedBox.removeViewAt(relatedBox.getChildCount() - 1);
        int n = 0;
        for (YtItem it : items) {
            if (it.type != YtItem.VIDEO || it.id.equals(vid)) continue;
            relatedBox.addView(videoRow(it));
            if (++n >= 12) break;
        }
        if (n == 0) relatedBox.addView(note("没有相关视频"));
    }

    private View videoRow(final YtItem it) {
        LinearLayout row = YtTheme.row(this);
        row.setPadding(0, YtTheme.dp(this, 3), 0, YtTheme.dp(this, 3));
        ImageView img = new ImageView(this);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setBackgroundColor(YtTheme.CARD2);
        row.addView(img, YtTheme.lp(YtTheme.dp(this, 62), YtTheme.dp(this, 35), 0));
        YtImg.load(img, it.thumb, 62, 35);
        LinearLayout col = YtTheme.col(this);
        col.setPadding(YtTheme.dp(this, 5), 0, 0, 0);
        TextView t = YtTheme.bold(this, it.title, 8, YtTheme.TEXT);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(t);
        if (!it.sub.isEmpty()) {
            TextView s = YtTheme.text(this, it.sub, 7, YtTheme.SUB);
            s.setMaxLines(1);
            s.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(s);
        }
        row.addView(col, YtTheme.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.setOnClickListener(v -> {
            Intent i = new Intent(this, YtDetailActivity.class);
            i.putExtra("video_id", it.id);
            i.putExtra("title", it.title);
            startActivity(i);
        });
        return row;
    }

    /* ---------------- 评论 ---------------- */

    private void loadComments(final String cont) {
        if (commentsLoading) return;
        String tk = cont != null ? cont : (detail == null ? null : detail.commentsToken);
        if (tk == null) {
            toast("这条视频没有开放评论（或需要登录）");
            return;
        }
        final boolean app = cont != null;
        commentsLoading = true;
        if (!app) {
            while (commentBox.getChildCount() > 1) {
                commentBox.removeViewAt(commentBox.getChildCount() - 1);
            }
        } else if (loadingNote != null) {
            commentBox.removeView(loadingNote);
        }
        loadingNote = note(app ? "正在加载更多评论…" : "正在加载评论…");
        commentBox.addView(loadingNote);
        final int my = ++token;
        io.execute(() -> {
            JSONObject resp = null;
            String err = null;
            try {
                resp = yt.next(null, tk);
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final YtFeed f = YtDetail.comments(resp);
            final String e = err;
            ui.post(() -> {
                if (my != token || isFinishing()) return;
                commentsLoading = false;
                if (loadingNote != null) {
                    commentBox.removeView(loadingNote);
                    loadingNote = null;
                }
                if (!app) {
                    commentBox.addView(section("评论"
                            + (detail != null && !detail.commentsCount.isEmpty()
                            ? " · " + detail.commentsCount : "")));
                    commentBox.addView(chip("写评论", this::writeComment, YtTheme.ACCENT));
                }
                if (e != null && f.items.isEmpty()) {
                    commentBox.addView(note("评论加载失败：" + e));
                } else if (f.items.isEmpty()) {
                    commentBox.addView(note("这一页没有更多评论"));
                }
                int n = 0;
                for (YtItem it : f.items) {
                    if (it.type != YtItem.COMMENT || it.text.isEmpty()) continue;
                    commentBox.addView(commentRow(it));
                    if (++n >= 20) break;
                }
                if (f.cont != null) {
                    commentCont = f.cont;
                    commentBox.addView(chip("加载更多评论", () -> loadComments(commentCont), YtTheme.TEXT));
                } else {
                    commentCont = null;
                }
            });
        });
    }

    private View commentRow(YtItem it) {
        LinearLayout col = YtTheme.col(this);
        col.setPadding(0, YtTheme.dp(this, 4), 0, YtTheme.dp(this, 4));
        LinearLayout head = YtTheme.row(this);
        head.addView(YtTheme.bold(this, it.author.isEmpty() ? "网友" : it.author, 8, YtTheme.TEXT));
        String tail = (it.sub.isEmpty() ? "" : " · " + it.sub) + (it.likes > 0 ? " · 赞 " + it.likes : "");
        head.addView(YtTheme.text(this, tail, 7, YtTheme.SUB));
        col.addView(head);
        TextView body = YtTheme.text(this, it.text, 8, 0xFFDCE3EE);
        body.setLineSpacing(YtTheme.dp(this, 1), 1.12f);
        body.setPadding(0, YtTheme.dp(this, 2), 0, 0);
        col.addView(body);
        return col;
    }

    private void writeComment() {
        if (createParams == null || createParams.isEmpty()) {
            toast("没有拿到发评论凭证，先在菜单里导入 Cookie");
            return;
        }
        final EditText in = new EditText(this);
        in.setTextSize(8.5f);
        in.setTextColor(YtTheme.TEXT);
        in.setHintTextColor(YtTheme.SUB);
        in.setHint("说点什么…");
        in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        in.setMinLines(3);
        in.setGravity(Gravity.TOP | Gravity.START);
        in.setBackground(YtTheme.stroke(YtTheme.CARD2, YtTheme.LINE, 8, this));
        in.setPadding(YtTheme.dp(this, 6), YtTheme.dp(this, 5),
                YtTheme.dp(this, 6), YtTheme.dp(this, 5));
        LinearLayout body = YtTheme.col(this);
        body.addView(in);
        TextView send = YtTheme.bold(this, "发送", 9.5f, YtTheme.TEXT);
        send.setGravity(Gravity.CENTER);
        send.setBackground(YtTheme.round(YtTheme.ACCENT, 9, this));
        send.setPadding(0, YtTheme.dp(this, 5), 0, YtTheme.dp(this, 5));
        send.setOnClickListener(v -> {
            String t = in.getText() == null ? "" : in.getText().toString().trim();
            if (t.isEmpty()) {
                toast("先写点内容");
                return;
            }
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(in.getWindowToken(), 0);
            final String text = t;
            toast("正在发送…");
            io.execute(() -> {
                final boolean ok = yt.comment(createParams, text);
                ui.post(() -> {
                    toast(ok ? "评论已发送（刷新可见）" : "发送失败，检查 Cookie 是否过期");
                    if (ok) {
                        createParams = null;
                        loadComments(null);
                    }
                });
            });
        });
        body.addView(send, YtTheme.top(this, 6));
        android.app.AlertDialog d = new android.app.AlertDialog.Builder(this)
                .setTitle("写评论")
                .setView(body)
                .setNegativeButton("取消", null)
                .create();
        d.show();
    }

    /* ---------------- 互动 ---------------- */

    private void actLike() {
        likeChip.setText("已赞");
        io.execute(() -> {
            final boolean ok = yt.like(vid, true);
            ui.post(() -> {
                if (!ok) {
                    likeChip.setText("赞");
                    toast("点赞失败，先导入 Cookie");
                } else {
                    toast("已点赞");
                }
            });
        });
    }

    private void actDislike() {
        io.execute(() -> {
            final boolean ok = yt.dislike(vid);
            ui.post(() -> toast(ok ? "已踩" : "操作失败，先导入 Cookie"));
        });
    }

    private void actSub() {
        final boolean target = !subscribed;
        String ch = detail == null ? "" : detail.channelId;
        if (ch == null || ch.isEmpty()) {
            toast("还没拿到频道信息，稍等再试");
            return;
        }
        io.execute(() -> {
            final boolean ok = yt.subscribe(ch, target);
            ui.post(() -> {
                if (!ok) {
                    toast("操作失败，先导入 Cookie");
                    return;
                }
                subscribed = target;
                subChip.setText(target ? "已订阅" : "订阅");
                subChip.setTextColor(target ? YtTheme.SUB : YtTheme.ACCENT);
                toast(target ? "已订阅" : "已取消订阅");
            });
        });
    }

    private void share() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("YouTube",
                    "https://www.youtube.com/watch?v=" + vid));
        }
        toast("链接已复制");
    }

    private void openExternal() {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://www.youtube.com/watch?v=" + vid));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable t) {
            toast("没有可打开链接的应用");
        }
    }

    private void toast(String s) {
        android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show();
    }

    static String mmss(long ms) {
        long s = Math.max(0, ms / 1000);
        long h = s / 3600, m = (s % 3600) / 60, sec = s % 60;
        if (h > 0) return String.format(Locale.US, "%d:%02d:%02d", h, m, sec);
        return String.format(Locale.US, "%d:%02d", m, sec);
    }

    @Override
    protected void onDestroy() {
        token++;
        io.shutdownNow();
        super.onDestroy();
    }
}
