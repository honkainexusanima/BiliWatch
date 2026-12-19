package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 专栏（文章）：封面、标题、作者、数据、正文。正文按段落铺开，长按可复制。 */
public class ArticleActivity extends Activity {
    private LinearLayout list;
    private ScrollView scroll;
    private long cvId;
    private Models.Article data;
    private boolean showFull;
    private LinearLayout commentsBox;
    private int commentNext;
    private boolean commentsEnd, commentsLoading;

    public static Intent intent(Context c, long cvId) {
        Intent i = new Intent(c, ArticleActivity.class);
        i.putExtra("cv", cvId);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        cvId = getIntent().getLongExtra("cv", 0);
        setContentView(build());
        load();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.addView(Ui.topBar(this, "专栏", v -> finish(), null));

        scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), Ui.dp(this, 12));
        scroll.addView(list);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void load() {
        list.removeAllViews();
        if (cvId <= 0) {
            list.addView(Cards.empty(this, "没有拿到专栏号"));
            return;
        }
        list.addView(Cards.empty(this, "正在读取专栏…"));
        Ui.bg(() -> {
            try {
                final Models.Article a = BiliApi.article(cvId);
                data = a;
                Ui.ui(this::render);
            } catch (Throwable t) {
                final String msg = Ui.msg(t, "读取失败");
                Ui.ui(() -> {
                    list.removeAllViews();
                    list.addView(Cards.empty(this, "专栏读取失败：" + msg));
                    TextView retry = Ui.chip(this, "重试");
                    retry.setOnClickListener(v -> load());
                    TextView open = Ui.chip(this, "复制原文链接");
                    open.setOnClickListener(v -> Ui.copyToClipboard(this,
                            "https://www.bilibili.com/read/cv" + cvId));
                    LinearLayout wrap = Ui.row(this);
                    wrap.addView(retry);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    lp.leftMargin = Ui.dp(this, 5);
                    wrap.addView(open, lp);
                    list.addView(wrap, Cards.fullWidth(this, 6));
                });
            }
        });
    }

    private void render() {
        if (data == null) return;
        list.removeAllViews();
        Models.Article a = data;

        if (!a.cover.isEmpty()) {
            FrameLayout box = Cards.coverBox(this, Ui.availWidth(this), Ui.availWidth(this) * 9 / 16, "");
            box.setLayoutParams(new LinearLayout.LayoutParams(
                    Ui.availWidth(this), Ui.availWidth(this) * 9 / 16));
            ImageView img = Cards.coverOf(box);
            ImageLoader.load(a.cover, img, Ui.availWidth(this));
            box.setOnClickListener(x -> startActivity(ImageViewerActivity.intent(this, a.cover)));
            list.addView(box);
        }

        TextView t = Ui.bold(this, a.title, 12, Ui.TEXT);
        t.setPadding(0, Ui.dp(this, 7), 0, 0);
        list.addView(t);

        LinearLayout authorRow = Ui.row(this);
        authorRow.setGravity(Gravity.CENTER_VERTICAL);
        authorRow.setPadding(0, Ui.dp(this, 6), 0, 0);
        if (!a.face.isEmpty()) {
            ImageView face = new Cards.RoundImageView(this, 12);
            face.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
            ImageLoader.load(a.face, face, Ui.dp(this, 32));
            authorRow.addView(face, Ui.lp(Ui.dp(this, 24), Ui.dp(this, 24)));
        }
        LinearLayout who = Ui.col(this);
        who.setPadding(Ui.dp(this, 6), 0, 0, 0);
        who.addView(Ui.text(this, a.author.isEmpty() ? "未知作者" : a.author, 9.5f, Ui.TEXT));
        String meta = Ui.date(a.pubdate) + (a.view > 0 ? " · " + Ui.num(a.view) + " 阅读" : "");
        who.addView(Ui.text(this, meta, 8, Ui.SUB));
        authorRow.addView(who, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        if (a.mid > 0) {
            TextView space = Ui.chip(this, "空间");
            space.setOnClickListener(v -> startActivity(SpaceActivity.intent(this, a.mid, a.author)));
            authorRow.addView(space);
        }
        list.addView(authorRow);

        LinearLayout stats = Ui.row(this);
        stats.setBackground(Ui.glass(this, 12));
        stats.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        stats.addView(stat("点赞", a.like), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        stats.addView(stat("投币", a.coin), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        stats.addView(stat("收藏", a.favorite), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        stats.addView(stat("评论", a.reply), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(this, 6);
        list.addView(stats, slp);

        final TextView likeChip = Ui.pill(this, "点赞", false);
        final boolean[] liked = {false};
        likeChip.setOnClickListener(v -> {
            if (!Net.logged()) {
                Ui.toast(this, "点赞要先登录");
                return;
            }
            liked[0] = !liked[0];
            likeChip.setText((liked[0] ? "已赞 " : "点赞 ") + Ui.num(a.like + (liked[0] ? 1 : 0)));
            final boolean on = liked[0];
            Ui.bg(() -> {
                try {
                    BiliApi.articleLike(a.id, on);
                } catch (Throwable e) {
                    Ui.ui(() -> {
                        liked[0] = !on;
                        likeChip.setText((liked[0] ? "已赞 " : "点赞 ") + Ui.num(a.like + (liked[0] ? 1 : 0)));
                        Ui.toast(this, "点赞失败：" + Ui.msg(e, "网络错误"));
                    });
                }
            });
        });
        TextView shareChip = Ui.pill(this, "分享", false);
        shareChip.setOnClickListener(v -> {
            String link = "https://www.bilibili.com/read/cv" + a.id;
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_TEXT, a.title + "\n" + link);
            try {
                startActivity(Intent.createChooser(send, "分享专栏"));
            } catch (Throwable e) {
                Ui.copyToClipboard(this, a.title + "\n" + link);
            }
        });
        TextView followChip = Ui.pill(this, "关注", false);
        if (a.mid > 0) {
            Ui.bg(() -> {
                boolean f = BiliApi.isFollowing(a.mid);
                Ui.ui(() -> followChip.setText(f ? "已关注" : "关注"));
            });
            followChip.setOnClickListener(v -> {
                if (!Net.logged()) {
                    Ui.toast(this, "关注要先登录");
                    return;
                }
                Ui.bg(() -> {
                    try {
                        boolean f = BiliApi.isFollowing(a.mid);
                        BiliApi.modifyRelation(a.mid, !f);
                        Ui.ui(() -> {
                            followChip.setText(f ? "关注" : "已关注");
                            Ui.toast(this, f ? "已取消关注" : "已关注作者");
                        });
                    } catch (Throwable e) {
                        Ui.ui(() -> Ui.toast(this, "操作失败：" + Ui.msg(e, "网络错误")));
                    }
                });
            });
        }
        TextView webChip = Ui.pill(this, "网页", false);
        webChip.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        android.net.Uri.parse("https://www.bilibili.com/read/cv" + a.id)));
            } catch (Throwable e) {
                Ui.toast(this, "没有能打开网页的应用");
            }
        });
        LinearLayout acts = Ui.row(this);
        acts.addView(likeChip);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        alp.leftMargin = Ui.dp(this, 4);
        acts.addView(shareChip, alp);
        LinearLayout.LayoutParams alp2 = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        alp2.leftMargin = Ui.dp(this, 4);
        acts.addView(followChip, alp2);
        LinearLayout.LayoutParams alp3 = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        alp3.leftMargin = Ui.dp(this, 4);
        acts.addView(webChip, alp3);
        LinearLayout.LayoutParams actsLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        actsLp.topMargin = Ui.dp(this, 5);
        list.addView(acts, actsLp);

        list.addView(Cards.section(this, "正文"));
        String full = a.content.trim();
        String body = (!showFull && full.length() > 12000) ? full.substring(0, 12000) : full;
        if (body.isEmpty()) {
            list.addView(Cards.empty(this, "这篇专栏没有正文"));
        } else {
            for (String para : body.split("\n")) {
                if (para.trim().isEmpty()) continue;
                boolean pic = "[图片]".equals(para.trim());
                TextView p = Ui.text(this, para.trim(), pic ? fs() - 1.5f : fs(), pic ? Ui.SUB : Ui.TEXT);
                p.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 3));
                p.setLineSpacing(Ui.dp(this, 2), 1f);
                list.addView(p);
            }
        }

        if (full.length() > 12000 && !showFull) {
            TextView cut = Ui.chip(this, "展开全文（共 " + full.length() + " 字）");
            cut.setOnClickListener(v -> {
                showFull = true;
                render();
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            clp.topMargin = Ui.dp(this, 6);
            list.addView(cut, clp);
        }

        TextView size = Ui.chip(this, "字号 " + fsName());
        size.setOnClickListener(v -> {
            int n = (Prefs.getInt("article_fs", 1) + 1) % 3;
            Prefs.setInt("article_fs", n);
            render();
        });
        TextView copy = Ui.chip(this, "复制全文");
        copy.setOnClickListener(v -> Ui.copyToClipboard(this, a.title + "\n\n" + full));
        LinearLayout wrap = Ui.row(this);
        wrap.setPadding(0, Ui.dp(this, 8), 0, 0);
        wrap.addView(copy);
        LinearLayout.LayoutParams slp2 = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp2.leftMargin = Ui.dp(this, 5);
        wrap.addView(size, slp2);
        list.addView(wrap);

        list.addView(Cards.section(this, "评论"));
        final LinearLayout cmts = Ui.col(this);
        list.addView(cmts);
        cmts.addView(Cards.empty(this, "正在读取评论…"));
        Ui.bg(() -> {
            java.util.List<Models.Comment> rows = new java.util.ArrayList<>();
            String err = null;
            try {
                rows.addAll(BiliApi.comments(a.id, 12, 0, 3).list);
            } catch (Throwable e) {
                err = e.getMessage();
            }
            final java.util.List<Models.Comment> got = rows;
            final String bad = err;
            Ui.ui(() -> {
                if (isFinishing()) return;
                cmts.removeAllViews();
                if (bad != null) {
                    cmts.addView(Cards.empty(this, "评论读取失败：" + bad));
                    return;
                }
                if (got.isEmpty()) {
                    cmts.addView(Cards.empty(this, "还没有评论"));
                    return;
                }
                for (Models.Comment cm : got) {
                    LinearLayout one = Ui.col(this);
                    one.setBackground(Ui.glass(this, 12));
                    one.setPadding(Ui.dp(this, 7), Ui.dp(this, 6), Ui.dp(this, 7), Ui.dp(this, 6));
                    one.addView(Ui.text(this, cm.name, 9, Ui.ACCENT2));
                    TextView cmBody = Ui.text(this, "", 9, Ui.TEXT);
                    Emotes.apply(cmBody, cm.message);
                    one.addView(cmBody);
                    final boolean[] on = {false};
                    final TextView likeTv = Ui.iconText(this, "heart", Ui.num(cm.like), 8, Ui.SUB);
                    likeTv.setOnClickListener(v -> {
                        if (!Net.logged()) {
                            Ui.toast(this, "点赞要先登录");
                            return;
                        }
                        on[0] = !on[0];
                        likeTv.setText(Ui.num(cm.like + (on[0] ? 1 : 0)));
                        likeTv.setTextColor(on[0] ? Ui.ACCENT : Ui.SUB);
                        Ui.setIconColor(likeTv, "heart", on[0] ? Ui.ACCENT : Ui.SUB);
                        final boolean likedNow = on[0];
                        Ui.bg(() -> {
                            try {
                                BiliApi.replyLike(a.id, cm.rpid, likedNow, 12);
                            } catch (Throwable e) {
                                Ui.ui(() -> {
                                    on[0] = !likedNow;
                                    likeTv.setText(Ui.num(cm.like));
                                    likeTv.setTextColor(Ui.SUB);
                                    Ui.setIconColor(likeTv, "heart", Ui.SUB);
                                });
                            }
                        });
                    });
                    one.addView(likeTv);
                    TextView thread = Ui.text(this, cm.replies > 0
                            ? "回复 · 查看 " + cm.replies + " 条" : "回复", 8, Ui.ACCENT);
                    thread.setPadding(0, Ui.dp(this, 3), 0, 0);
                    thread.setOnClickListener(v -> startActivity(ReplyInfoActivity.intent(this,
                            a.id, 12, cm.rpid, cm.name, cm.message)));
                    one.addView(thread);
                    cmts.addView(one, Cards.fullWidth(this, 4));
                }
            });
        });

        scroll.post(() -> scroll.scrollTo(0, 0));
    }

    private float fs() {
        int n = Prefs.getInt("article_fs", 1);
        return n == 0 ? 8.5f : n == 2 ? 11.5f : 9.8f;
    }

    private String fsName() {
        int n = Prefs.getInt("article_fs", 1);
        return n == 0 ? "小" : n == 2 ? "大" : "中";
    }

    private View stat(String label, long v) {
        LinearLayout cell = Ui.col(this);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.addView(Ui.bold(this, Ui.num(v), 10.5f, Ui.TEXT));
        cell.addView(Ui.text(this, label, 8, Ui.SUB));
        return cell;
    }
}
