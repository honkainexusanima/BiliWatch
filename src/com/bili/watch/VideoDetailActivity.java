package com.bili.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** 视频详情：封面、统计、互动、分P、简介、评论。 */
public class VideoDetailActivity extends Activity {
    private String bvid;
    private long aid;
    private long cid;
    private String title = "";
    private int pageIndex = 0;

    private LinearLayout list;
    private ScrollView scroll;
    private Models.Detail detail;
    private Models.CommentPage comments;
    private LinearLayout commentBox;
    private long playCid = 0;
    private TextView pageLabel;
    private TextView likeBtn;
    private TextView coinBtn;
    private TextView favBtn;
    private boolean liked;
    private boolean coined;
    private boolean faved;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        bvid = getIntent().getStringExtra("bvid");
        cid = getIntent().getLongExtra("cid", 0);
        String t = getIntent().getStringExtra("title");
        if (t != null) title = t;
        setContentView(build());
        load();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.addView(Ui.topBar(this, "视频详情", v -> finish(), null));

        scroll = new ScrollView(this);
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
        list.addView(Cards.empty(this, "正在读取视频信息…"));
        Ui.bg(() -> {
            try {
                final Models.Detail d = BiliApi.detail(bvid);
                detail = d;
                aid = d.base.aid;
                if (cid == 0 && !d.pages.isEmpty()) cid = d.pages.get(0).cid;
                if (cid == 0) {
                    try {
                        java.util.List<Models.Page> ps = BiliApi.pages(bvid);
                        if (!ps.isEmpty()) cid = ps.get(0).cid;
                    } catch (Throwable ignored) {
                    }
                }
                playCid = cid;
                Ui.ui(this::renderHead);
                loadComments();
                loadRelated();
            } catch (Throwable t) {
                final String msg = t.getMessage() == null ? "读取失败" : t.getMessage();
                Ui.ui(() -> {
                    list.removeAllViews();
                    list.addView(Cards.empty(this, "加载失败：" + msg));
                });
            }
        });
    }

    private void renderHead() {
        if (detail == null) return;
        list.removeAllViews();
        Models.Video v = detail.base;

        FrameLayout coverBox = Cards.coverBox(this, Ui.availWidth(this), Ui.availWidth(this) * 9 / 16,
                Ui.dur(v.duration));
        coverBox.setLayoutParams(new LinearLayout.LayoutParams(
                Ui.availWidth(this), Ui.availWidth(this) * 9 / 16));
        ImageLoader.load(v.cover, Cards.coverOf(coverBox), Ui.availWidth(this));
        list.addView(coverBox);

        TextView t = Ui.bold(this, v.title, 12, Ui.TEXT);
        t.setPadding(0, Ui.dp(this, 7), 0, 0);
        list.addView(t);

        String meta = v.owner + " · " + Ui.date(v.pubdate) + (detail.tname.isEmpty() ? "" : " · " + detail.tname);
        TextView sub = Ui.text(this, meta, 9, Ui.SUB);
        sub.setPadding(0, Ui.dp(this, 3), 0, 0);
        sub.setOnClickListener(x -> openUp());
        list.addView(sub);

        LinearLayout stats = Ui.row(this);
        stats.setBackground(Ui.glass(this, 12));
        stats.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        stats.addView(statCell("播放", Ui.num(v.view)), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        stats.addView(statCell("弹幕", Ui.num(v.danmaku)), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        stats.addView(statCell("点赞", Ui.num(v.like)), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        stats.addView(statCell("投币", Ui.num(detail.coin)), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        list.addView(stats, Cards.fullWidth(this, 6));

        LinearLayout actions = Ui.row(this);
        TextView play = Ui.accentButton(this, "▶ 播放");
        play.setOnClickListener(x -> pickQuality());
        actions.addView(play, Ui.lp(0, Ui.dp(this, 30), 2f));
        likeBtn = Ui.button(this, liked ? "已赞" : "点赞");
        likeBtn.setOnClickListener(x -> toggleLike());
        actions.addView(likeBtn, Ui.lp(0, Ui.dp(this, 30), 1f));
        coinBtn = Ui.button(this, coined ? "已投币" : "投币");
        coinBtn.setOnClickListener(x -> doCoin());
        actions.addView(coinBtn, Ui.lp(0, Ui.dp(this, 30), 1f));
        favBtn = Ui.button(this, faved ? "已收藏" : "收藏");
        favBtn.setOnClickListener(x -> doFav());
        actions.addView(favBtn, Ui.lp(0, Ui.dp(this, 30), 1f));
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 30));
        al.topMargin = Ui.dp(this, 6);
        list.addView(actions, al);
        for (int i = 1; i < actions.getChildCount(); i++) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) actions.getChildAt(i).getLayoutParams();
            lp.leftMargin = Ui.dp(this, 4);
            actions.getChildAt(i).setLayoutParams(lp);
        }

        LinearLayout chips = Ui.row(this);
        TextView later = Ui.chip(this, "＋稍后再看");
        later.setOnClickListener(x -> addLater());
        chips.addView(later);
        TextView up = Ui.chip(this, "UP主页");
        up.setOnClickListener(x -> openUp());
        chips.addView(up);
        TextView share = Ui.chip(this, "复制链接");
        share.setOnClickListener(x -> copyLink());
        chips.addView(share);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 5);
        list.addView(chips, clp);

        if (detail.pages.size() > 1) {
            list.addView(Cards.section(this, "分P（" + detail.pages.size() + "）"));
            LinearLayout wrap = Ui.row(this);
            for (int i = 0; i < detail.pages.size(); i++) {
                final int idx = i;
                Models.Page p = detail.pages.get(i);
                TextView chip = Ui.chip(this, "P" + p.page + (p.part.isEmpty() ? "" : " " + Ui.ellipsis(p.part, 8)));
                chip.setOnClickListener(x -> {
                    pageIndex = idx;
                    cid = p.cid;
                    pickQuality();
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.setMargins(0, Ui.dp(this, 3), Ui.dp(this, 4), 0);
                wrap.addView(chip, lp);
            }
            list.addView(wrap);
        }

        list.addView(Cards.section(this, "简介"));
        View descCard = Ui.text(this, v.desc.isEmpty() ? "暂无简介" : v.desc, 9, Ui.TEXT);
        descCard.setBackground(Ui.glass(this, 12));
        descCard.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        ((TextView) descCard).setMaxLines(8);
        ((TextView) descCard).setEllipsize(android.text.TextUtils.TruncateAt.END);
        descCard.setOnClickListener(x -> Sheet.msg(this, "简介", v.desc.isEmpty() ? "暂无简介" : v.desc));
        list.addView(descCard, Cards.fullWidth(this, 3));

        LinearLayout cHead = Ui.row(this);
        cHead.setGravity(Gravity.CENTER_VERTICAL);
        TextView sect = Ui.text(this, "评论", 11, Ui.SUB);
        cHead.addView(sect, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView write = Ui.chip(this, "写评论");
        write.setOnClickListener(x -> writeReply());
        cHead.addView(write);
        list.addView(cHead);
        commentBox = Ui.col(this);
        list.addView(commentBox);
    }

    private View statCell(String label, String value) {
        LinearLayout col = Ui.col(this);
        col.setGravity(Gravity.CENTER);
        col.addView(Ui.bold(this, value, 11, Ui.TEXT));
        TextView l = Ui.text(this, label, 8, Ui.SUB);
        l.setGravity(Gravity.CENTER);
        col.addView(l);
        return col;
    }

    private void loadRelated() {
        Ui.bg(() -> {
            try {
                final java.util.List<Models.Video> rel = BiliApi.related(bvid);
                Ui.ui(() -> {
                    if (rel.isEmpty()) return;
                    list.addView(Cards.section(this, "相关推荐"));
                    int n = 0;
                    for (Models.Video v : rel) {
                        if (n++ >= 8) break;
                        View row = Cards.video(this, v, x -> {
                            PlayQueue.items = null;
                            PlayQueue.index = -1;
                            Intent i = new Intent(this, VideoDetailActivity.class);
                            i.putExtra("bvid", v.bvid);
                            i.putExtra("cid", v.cid);
                            i.putExtra("title", v.title);
                            startActivity(i);
                        });
                        list.addView(row, Cards.fullWidth(this, 5));
                    }
                });
            } catch (Throwable ignored) {
            }
        });
    }

    private void loadComments() {
        Ui.bg(() -> {
            try {
                Models.CommentPage cp = BiliApi.comments(aid, 0);
                comments = cp;
                Ui.ui(this::renderComments);
            } catch (Throwable t) {
                Ui.ui(() -> list.addView(Cards.empty(this, "评论读取失败")));
            }
        });
    }

    private void renderComments() {
        if (comments == null) return;
        LinearLayout box = commentBox == null ? list : commentBox;
        if (comments.list.isEmpty()) {
            box.addView(Cards.empty(this, "还没有评论"));
            return;
        }
        for (Models.Comment c : comments.list) {
            View row = Cards.comment(this, c);
            final Models.Comment cm = c;
            row.setOnLongClickListener(v -> {
                startActivity(ReplyInfoActivity.intent(this, cm.oid, cm.rpid, cm.name));
                return true;
            });
            box.addView(row, Cards.fullWidth(this, 4));
        }
        if (!comments.end && comments.next > 0) {
            TextView more = Ui.button(this, "查看更多评论");
            more.setOnClickListener(v -> loadMoreComments());
            box.addView(more, Cards.fullWidth(this, 6));
        }
    }

    private void loadMoreComments() {
        final int next = comments == null ? 0 : comments.next;
        if (next <= 0) return;
        Ui.bg(() -> {
            try {
                final Models.CommentPage cp = BiliApi.comments(aid, next);
                Ui.ui(() -> {
                    if (comments == null) comments = new Models.CommentPage();
                    comments.next = cp.next;
                    comments.end = cp.end;
                    LinearLayout box = commentBox == null ? list : commentBox;
                    int start = box.getChildCount();
                    // 去掉旧的“查看更多”按钮
                    if (start > 0 && box.getChildAt(start - 1) instanceof TextView
                            && ((TextView) box.getChildAt(start - 1)).getText().toString().startsWith("查看更多")) {
                        box.removeViewAt(start - 1);
                    }
                    for (Models.Comment c : cp.list) {
                        comments.list.add(c);
                        box.addView(Cards.comment(this, c), Cards.fullWidth(this, 4));
                    }
                    if (!comments.end && comments.next > 0) {
                        TextView more = Ui.button(this, "查看更多评论");
                        more.setOnClickListener(v -> loadMoreComments());
                        box.addView(more, Cards.fullWidth(this, 6));
                    }
                });
            } catch (Throwable ignored) {
            }
        });
    }

    /* ---------------- 播放 ---------------- */

    private void pickQuality() {
        if (detail == null) return;
        final int[] values = {16, 32, 64};
        String[] items = {"360P 省流", "480P 均衡", "720P 清晰"};
        int def = Prefs.getInt("quality", 32);
        int checked = def <= 16 ? 0 : (def <= 32 ? 1 : 2);
        Ui.choose(this, "选择清晰度", items, checked, which -> {
            Prefs.setInt("quality", values[which]);
            play(values[which]);
        });
    }

    private void play(int qn) {
        Intent i = new Intent(this, PlayerActivity.class);
        i.putExtra("aid", aid);
        i.putExtra("cid", playCid > 0 ? playCid : cid);
        i.putExtra("bvid", bvid);
        i.putExtra("qn", qn);
        i.putExtra("queueIndex", PlayQueue.index);
        i.putExtra("title", detail == null ? title : detail.base.title);
        startActivity(i);
    }

    /* ---------------- 互动 ---------------- */

    private void toggleLike() {
        if (!Net.logged()) {
            needLogin();
            return;
        }
        likeBtn.setText("处理中…");
        Ui.bg(() -> {
            try {
                BiliApi.like(aid, !liked);
                liked = !liked;
                Ui.ui(() -> {
                    likeBtn.setText(liked ? "已赞" : "点赞");
                    Ui.toast(this, liked ? "已点赞" : "已取消点赞");
                });
            } catch (Throwable t) {
                Ui.ui(() -> {
                    likeBtn.setText(liked ? "已赞" : "点赞");
                    Ui.toast(this, "操作失败：" + t.getMessage());
                });
            }
        });
    }

    private void doCoin() {
        if (!Net.logged()) {
            needLogin();
            return;
        }
        if (coined) {
            Ui.toast(this, "已经投过币了");
            return;
        }
        coinBtn.setText("处理中…");
        Ui.bg(() -> {
            try {
                BiliApi.coin(aid);
                coined = true;
                Ui.ui(() -> {
                    coinBtn.setText("已投币");
                    Ui.toast(this, "投币成功");
                });
            } catch (Throwable t) {
                Ui.ui(() -> {
                    coinBtn.setText("投币");
                    Ui.toast(this, "投币失败：" + t.getMessage());
                });
            }
        });
    }

    private void doFav() {
        if (!Net.logged()) {
            needLogin();
            return;
        }
        if (faved) {
            Ui.toast(this, "已经在收藏夹里了");
            return;
        }
        if (!Net.logged()) {
            needLogin();
            return;
        }
        favBtn.setText("读取收藏夹…");
        Ui.bg(() -> {
            long mid = 0;
            try {
                mid = Long.parseLong(Prefs.get("DedeUserID"));
            } catch (Throwable ignored) {
            }
            java.util.List<Models.Item> folders = null;
            String err = null;
            try {
                folders = BiliApi.favoriteFolders(mid);
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final java.util.List<Models.Item> fs = folders;
            final String e = err;
            Ui.ui(() -> {
                favBtn.setText(faved ? "已收藏" : "收藏");
                if (e != null) {
                    Ui.toast(this, "读取失败：" + e);
                    return;
                }
                if (fs == null || fs.isEmpty()) {
                    askNewFolder(null);
                    return;
                }
                String[] names = new String[fs.size() + 1];
                for (int i = 0; i < fs.size(); i++) {
                    names[i] = fs.get(i).title + "（" + fs.get(i).count + "）";
                }
                names[fs.size()] = "＋ 新建收藏夹";
                Sheet.list(this, "收藏到哪个收藏夹", names, -1, which -> {
                    if (which == fs.size()) {
                        askNewFolder(fs);
                    } else {
                        favToFolder(fs.get(which));
                    }
                });
            });
        });
    }

    private void favToFolder(Models.Item folder) {
        final long fid = folder.id;
        final String name = folder.title;
        Ui.bg(() -> {
            String err = null;
            try {
                BiliApi.favTo(aid, fid);
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final String e = err;
            Ui.ui(() -> {
                if (e != null) {
                    Ui.toast(this, "收藏失败：" + e);
                    return;
                }
                faved = true;
                favBtn.setText("已收藏");
                Ui.toast(this, "已收藏到「" + name + "」");
            });
        });
    }

    private void askNewFolder(final java.util.List<Models.Item> exist) {
        final android.widget.EditText et = (android.widget.EditText) Sheet.field(this, "新建收藏夹名称");
        LinearLayout wrap = Ui.col(this);
        wrap.setPadding(Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2), 0);
        wrap.addView(et, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 34)));
        Sheet.confirmView(this, "新建收藏夹", wrap, "创建", () -> {
            final String title = et.getText().toString().trim();
            if (title.isEmpty()) {
                Ui.toast(this, "名称不能为空");
                return;
            }
            Ui.bg(() -> {
                long id = 0;
                String err = null;
                try {
                    id = BiliApi.addFavFolder(title);
                } catch (Throwable t) {
                    err = t.getMessage();
                }
                final long fid = id;
                final String e = err;
                Ui.ui(() -> {
                    if (e != null || fid <= 0) {
                        Ui.toast(this, "新建失败：" + (e == null ? "未知错误" : e));
                        return;
                    }
                    Models.Item it = new Models.Item();
                    it.id = fid;
                    it.title = title;
                    favToFolder(it);
                });
            });
        });
    }

    private static final int REQ_REPLY_PIC = 0x2001;
    private android.widget.EditText replyEdit;
    private org.json.JSONArray replyPics;
    private TextView replyPicLabel;

    private void writeReply() {
        if (!Net.logged()) {
            needLogin();
            return;
        }
        final android.widget.EditText et = new android.widget.EditText(this);
        et.setHint("说点什么…（可加表情或图片）");
        et.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.sp(this, 10));
        et.setTextColor(Ui.TEXT);
        et.setHintTextColor(Ui.SUB);
        et.setBackground(Ui.stroke(0x14FFFFFF, 0x33FFFFFF, 10, this));
        et.setMinLines(3);
        et.setGravity(Gravity.TOP | Gravity.START);
        et.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        replyEdit = et;
        replyPics = new org.json.JSONArray();

        LinearLayout wrap = Ui.col(this);
        wrap.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), 0);
        wrap.addView(et);

        LinearLayout tools = Ui.row(this);
        tools.setPadding(0, Ui.dp(this, 4), 0, 0);
        TextView emo = Ui.chip(this, "表情");
        emo.setOnClickListener(v -> Emotes.showPanel(this, et));
        tools.addView(emo);
        TextView pic = Ui.chip(this, "图片/动图");
        pic.setOnClickListener(v -> pickReplyPic());
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        plp.leftMargin = Ui.dp(this, 4);
        tools.addView(pic, plp);
        replyPicLabel = Ui.text(this, "", 7.5f, Ui.SUB);
        replyPicLabel.setPadding(Ui.dp(this, 5), 0, 0, 0);
        tools.addView(replyPicLabel, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        wrap.addView(tools);

        Sheet.confirmView(this, "发表评论", wrap, "发送", this::sendReplyNow);
    }

    private void pickReplyPic() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivityForResult(i, REQ_REPLY_PIC);
        } catch (Throwable t) {
            Ui.toast(this, "系统不支持选图");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_REPLY_PIC || res != RESULT_OK || data == null || data.getData() == null) return;
        final android.net.Uri uri = data.getData();
        Ui.toast(this, "上传图片中…");
        Ui.bg(() -> {
            try {
                org.json.JSONObject up = Media.upload(this, uri, null);
                Ui.ui(() -> {
                    if (replyPics == null) replyPics = new org.json.JSONArray();
                    replyPics.put(Media.commentPic(up));
                    if (replyPicLabel != null) {
                        replyPicLabel.setText("已附 " + replyPics.length() + " 图");
                    }
                    Ui.toast(this, "图片已就绪");
                });
            } catch (Throwable t) {
                Ui.ui(() -> Ui.toast(this, "上传失败：" + t.getMessage()));
            }
        });
    }

    private void sendReplyNow() {
        final String msg = replyEdit == null ? "" : replyEdit.getText().toString().trim();
        final String picsJson = replyPics == null || replyPics.length() == 0 ? null : replyPics.toString();
        if (msg.isEmpty() && picsJson == null) {
            Ui.toast(this, "写点内容或加张图");
            return;
        }
        Ui.toast(this, "发送中…");
        Ui.bg(() -> {
            try {
                BiliApi.sendReply(aid, msg, picsJson);
                Ui.ui(() -> {
                    Ui.toast(this, "评论成功");
                    reloadComments();
                });
            } catch (Throwable t) {
                Ui.ui(() -> Ui.toast(this, "发送失败：" + t.getMessage()));
            }
        });
    }

    private void reloadComments() {
        comments = null;
        loadComments();
    }

    private void addLater() {
        if (!Net.logged()) {
            needLogin();
            return;
        }
        Ui.bg(() -> {
            try {
                BiliApi.addWatchLater(aid);
                Ui.ui(() -> Ui.toast(this, "已加入稍后再看"));
            } catch (Throwable t) {
                Ui.ui(() -> Ui.toast(this, "添加失败：" + t.getMessage()));
            }
        });
    }

    private void openUp() {
        if (detail == null || detail.base.mid <= 0) {
            Ui.toast(this, "没有 UP 主信息");
            return;
        }
        startActivity(FeedActivity.intent(this, "up", detail.base.owner, detail.base.mid, ""));
    }

    private void copyLink() {
        String link = "https://www.bilibili.com/video/" + (bvid.isEmpty() ? "av" + aid : bvid);
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("bilibili", link));
            Ui.toast(this, "链接已复制：" + link);
        } catch (Throwable t) {
            Ui.toast(this, link);
        }
    }

    private void needLogin() {
        Sheet.confirm(this, "需要登录", "点赞、投币、收藏需要 B 站账号登录。", "去登录",
                () -> startActivity(new Intent(this, LoginActivity.class)));
    }
}
