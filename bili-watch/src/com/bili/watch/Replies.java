package com.bili.watch;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 楼中楼通用一行 + 回复输入框：视频、动态、专栏共用，避免三处各写一套。 */
public final class Replies {

    private Replies() {}

    private static String when(long ts) {
        if (ts <= 0) return "";
        return new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(new Date(ts * 1000L));
    }

    /** 一条楼中楼：头像/名字进主页，右侧点赞和「回复」，点正文也进回复。 */
    public static View row(final Activity a, final long oid, final int type, final long root,
                           final Models.Comment r, final Runnable after) {
        LinearLayout one = Ui.col(a);
        int left = Ui.dp(a, 12);
        one.setPadding(left, Ui.dp(a, 3), 0, Ui.dp(a, 3));

        LinearLayout top = Ui.row(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView face = new Cards.RoundImageView(a, 8);
        face.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(r.face, face, Ui.dp(a, 14));
        top.addView(face, Ui.lp(Ui.dp(a, 14), Ui.dp(a, 14)));
        TextView name = Ui.text(a, r.name, 8.2f, Ui.ACCENT2);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setPadding(Ui.dp(a, 4), 0, 0, 0);
        Ui.noCopy(name);
        top.addView(name, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView time = Ui.text(a, when(r.ctime), 6.8f, Ui.SUB);
        time.setPadding(0, 0, Ui.dp(a, 2), 0);
        Ui.noCopy(time);
        top.addView(time);

        TextView like = Ui.iconText(a, "heart", Ui.num(r.like), 7.5f, Ui.SUB);
        like.setPadding(Ui.dp(a, 4), 0, Ui.dp(a, 3), 0);
        Ui.noCopy(like);
        top.addView(like);
        TextView reply = Ui.text(a, "回复", 7.5f, Ui.ACCENT);
        reply.setPadding(Ui.dp(a, 2), 0, Ui.dp(a, 2), 0);
        Ui.noCopy(reply);
        top.addView(reply);
        one.addView(top);

        TextView msg = Ui.text(a, "", 8.5f, Ui.TEXT);
        msg.setPadding(Ui.dp(a, 17), Ui.dp(a, 1), 0, 0);
        Emotes.apply(msg, r.message);
        one.addView(msg);

        if (r.mid > 0) {
            View.OnClickListener space = v -> a.startActivity(SpaceActivity.intent(a, r.mid, r.name));
            face.setOnClickListener(space);
            name.setOnClickListener(space);
        }
        msg.setOnClickListener(v -> compose(a, oid, type, root, r.rpid, r.name, after));
        reply.setOnClickListener(v -> compose(a, oid, type, root, r.rpid, r.name, after));

        final boolean[] on = {false};
        like.setOnClickListener(v -> {
            if (!Net.logged()) {
                Ui.toast(a, "点赞要先登录");
                return;
            }
            on[0] = !on[0];
            like.setText(Ui.num(r.like + (on[0] ? 1 : 0)));
            Ui.setIconColor(like, "heart", on[0] ? Ui.ACCENT : Ui.SUB);
            like.setTextColor(on[0] ? Ui.ACCENT : Ui.SUB);
            final boolean want = on[0];
            Ui.bg(() -> {
                try {
                    BiliApi.replyLike(oid, r.rpid, want, type);
                } catch (Throwable t) {
                    Ui.ui(() -> {
                        on[0] = !want;
                        like.setText(Ui.num(r.like));
                        Ui.setIconColor(like, "heart", Ui.SUB);
                        like.setTextColor(Ui.SUB);
                        Ui.toast(a, "点赞失败：" + Ui.msg(t, ""));
                    });
                }
            });
        });
        return one;
    }

    /** 回复某条评论：root 是楼中楼根 rpid，parent 是点中的那条 rpid。 */
    public static void compose(final Activity a, final long oid, final int type, final long root,
                               final long parent, final String name, final Runnable after) {
        if (!Net.logged()) {
            Ui.toast(a, "请先登录");
            return;
        }
        EditText et = (EditText) Sheet.field(a, "回复 " + name);
        LinearLayout wrap = Ui.col(a);
        wrap.addView(et, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 44)));
        Sheet.confirmView(a, "回复 @" + name, wrap, "发送", () -> {
            final String msg = et.getText().toString().trim();
            if (msg.isEmpty()) {
                Ui.toast(a, "还没写内容");
                return;
            }
            Ui.bg(() -> {
                String err = null;
                try {
                    BiliApi.replyTo(oid, root, parent, msg, type);
                } catch (Throwable t) {
                    err = Ui.msg(t, "发送失败");
                }
                final String e = err;
                Ui.ui(() -> {
                    if (e != null) {
                        Ui.toast(a, e);
                        return;
                    }
                    Ui.toast(a, "已回复");
                    if (after != null) after.run();
                });
            });
        });
    }
}
