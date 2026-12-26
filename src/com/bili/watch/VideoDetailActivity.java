package com.bili.watch;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 视频详情：左右翻四页 —— 详情与操作 / 评论 / 推荐 / UP 主。 */
public class VideoDetailActivity extends Activity {
    private String bvid;
    private String ytId;
    private String ytUrl;
    private long aid;
    private long cid;
    private String title = "";
    private int pageIndex = 0;
    private long season = 0;
    private int epIndex = -1;

    private SwipePager pager;
    private java.util.List<String> tags = new java.util.ArrayList<>();
    private TextView pageTag;
    private LinearLayout list;
    private LinearLayout cmtBox;
    private LinearLayout relBox;
    private LinearLayout upBox;
    private TextView commentCount;
    private TextView sortChip;
    private TextView viewChip;

    private Models.Detail detail;
    private Models.CommentPage comments;
    private long playCid = 0;
    private TextView likeBtn;
    private TextView coinBtn;
    private TextView favBtn;
    private boolean liked;
    private boolean coined;
    private boolean faved;

    private int sortMode = Prefs.getBool("reply_hot", true) ? 3 : 2;   // 2 时间，3 热度
    /** 只看自己发的评论。 */
    private boolean onlyMine = false;
    /** 刚发出、还没进服务端列表的评论，先本地置顶显示。 */
    private final java.util.List<Models.Comment> pendingMine = new java.util.ArrayList<>();
    /** 只看 UP 主本人的评论，热闹视频里先看他有没有回话。 */
    private boolean onlyUp = Prefs.getBool("reply_only_up", false);
    private int viewMode = 0;   // 0 标准，1 精简
    private Models.User upUser;
    private boolean following = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        bvid = getIntent().getStringExtra("bvid");
        ytId = getIntent().getStringExtra("youtube_id");
        ytUrl = getIntent().getStringExtra("youtube_url");
        if (ytId != null && !ytId.isEmpty()) bvid = ytId;
        cid = getIntent().getLongExtra("cid", 0);
        season = getIntent().getLongExtra("season", 0);
        epIndex = getIntent().getIntExtra("epIndex", -1);
        String t = getIntent().getStringExtra("title");
        if (t != null) title = t;
        setContentView(build());
        if (ytId != null && !ytId.isEmpty()) loadYoutube();
        else load();
    }

    /** YouTube 只换数据源，页面仍复用本详情的标题、封面、统计、操作区与四页滑动。 */
    private void loadYoutube() {
        list.addView(Cards.empty(this, "正在读取 YouTube 信息…"));
        cmtBox.addView(Cards.empty(this, "YouTube 评论需要登录，先复用本页评论容器"));
        Ui.bg(() -> {
            try {
                final Models.Detail d = YoutubeMeta.detail(ytId);
                detail = d;
                Ui.ui(safe(() -> {
                    renderHead();
                    cmtBox.removeAllViews();
                    cmtBox.addView(Cards.empty(this, "YouTube 评论暂未接入，可点下方在 YouTube 打开"));
                    relBox.removeAllViews();
                    relBox.addView(Cards.empty(this, "相关视频请在 YouTube 页面查看"));
                    upBox.removeAllViews();
                    upBox.addView(Cards.empty(this, "频道主页请在 YouTube 页面查看"));
                }));
            } catch (Throwable t) {
                final String msg = Ui.msg(t, "读取失败");
                Ui.ui(() -> {
                    list.removeAllViews();
                    list.addView(Cards.empty(this, "YouTube 加载失败：" + msg));
                });
            }
        });
    }

    @Override
    public void onBackPressed() {
        if (pager != null && pager.page() > 0) {
            pager.go(0);
            return;
        }
        super.onBackPressed();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        pageTag = Ui.text(this, "1/4", 8, Ui.SUB);
        pageTag.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        LinearLayout nav = Ui.row(this);
        nav.setGravity(Gravity.CENTER_VERTICAL);
        View prev = Ui.iconChip(this, "prev", Ui.SUB);
        prev.setOnClickListener(v -> pager.go(pager.page() - 1));
        nav.addView(prev, Ui.lp(Ui.dp(this, 22), Ui.dp(this, 22)));
        nav.addView(pageTag);
        View next = Ui.iconChip(this, "next", Ui.SUB);
        next.setOnClickListener(v -> pager.go(pager.page() + 1));
        nav.addView(next, Ui.lp(Ui.dp(this, 22), Ui.dp(this, 22)));
        page.addView(Ui.topBar(this, "视频详情", v -> onBackPressed(), nav));

        pager = new SwipePager(this);
        pager.setOnPage(i -> pageTag.setText((i + 1) + "/" + pager.pageCount()));

        list = pageList();
        cmtBox = pageList();
        relBox = pageList();
        upBox = pageList();
        pager.addPage(wrapScroll(list));
        pager.addPage(wrapScroll(cmtBox));
        pager.addPage(wrapScroll(relBox));
        pager.addPage(wrapScroll(upBox));

        page.addView(pager, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private LinearLayout pageList() {
        LinearLayout l = Ui.col(this);
        l.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), Ui.dp(this, 12));
        return l;
    }

    private ScrollView wrapScroll(LinearLayout content) {
        ScrollView s = Ui.scrollView(this);
        s.setVerticalScrollBarEnabled(false);
        s.addView(content);
        return s;
    }

    /** 渲染兜底：数据畸形（缺字段、null 消息、空列表）只让当前页显示提示，不再整页闪退。 */
    private Runnable safe(final Runnable r) {
        return () -> {
            try {
                r.run();
            } catch (Throwable t) {
                final String msg = Ui.msg(t, t.getClass().getSimpleName());
                try {
                    list.removeAllViews();
                    list.addView(Cards.empty(this, "这一页数据异常：" + msg + "（可返回重进或下拉刷新）"));
                } catch (Throwable ignored) {
                }
            }
        };
    }

    private void load() {
        list.addView(Cards.empty(this, "正在读取视频信息…"));
        cmtBox.addView(Cards.empty(this, "正在读取评论…"));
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
                liked = d.liked;
                coined = d.coined;
                faved = d.faved;
                try {
                    tags = BiliApi.tags(bvid);
                } catch (Throwable ignored) {
                }
                Ui.ui(safe(this::renderHead));
                loadComments();
                loadRelated();
                loadUp();
            } catch (Throwable t) {
                final String msg = Ui.msg(t, "读取失败");
                Ui.ui(() -> {
                    list.removeAllViews();
                    list.addView(Cards.empty(this, "加载失败：" + msg));
                });
            }
        });
    }

    /* ---------------- 第一页：详情与基础操作 ---------------- */

    private void renderHead() {
        if (detail == null) return;
        list.removeAllViews();
        Models.Video v = detail.base;

        FrameLayout coverBox = Cards.coverBox(this, Ui.availWidth(this), Ui.availWidth(this) * 9 / 16,
                Ui.dur(v.duration));
        coverBox.setLayoutParams(new LinearLayout.LayoutParams(
                Ui.availWidth(this), Ui.availWidth(this) * 9 / 16));
        ImageLoader.load(v.cover, Cards.coverOf(coverBox), Ui.availWidth(this));
        coverBox.setOnClickListener(x -> {
            if (!v.cover.isEmpty()) startActivity(ImageViewerActivity.intent(this, v.cover));
        });
        list.addView(coverBox);

        LinearLayout titleRow = Ui.row(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = Ui.bold(this, v.title, 12, Ui.TEXT);
        t.setPadding(0, Ui.dp(this, 7), 0, 0);
        t.setOnLongClickListener(x -> {
            Ui.copyToClipboard(this, v.title);
            Ui.toast(this, "已复制标题");
            return true;
        });
        titleRow.addView(t, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        if (detail.interactive) {
            TextView tag = Ui.pill(this, "互动", true);
            titleRow.addView(tag, Ui.lp(Ui.dp(this, 32), Ui.dp(this, 17)));
        }
        list.addView(titleRow);

        String meta = ytId == null
                ? v.owner + " · " + Ui.date(v.pubdate) + (detail.tname.isEmpty() ? "" : " · " + detail.tname)
                : v.owner + " · YouTube";
        TextView sub = Ui.text(this, meta, 9, Ui.SUB);
        sub.setPadding(0, Ui.dp(this, 3), 0, 0);
        sub.setOnClickListener(x -> pager.go(3));
        list.addView(sub);

        LinearLayout stats = Ui.row(this);
        stats.setBackground(Ui.glass(this, 12));
        stats.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        stats.addView(statCell("播放", Ui.num(v.view)), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        stats.addView(statCell("弹幕", Ui.num(v.danmaku)), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        stats.addView(statCell("点赞", Ui.num(v.like)), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        stats.addView(statCell("投币", Ui.num(detail.coin)), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        list.addView(stats, Cards.fullWidth(this, 6));

        LinearLayout extra = Ui.row(this);
        extra.setPadding(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), 0);
        TextView ext = Ui.text(this, "收藏 " + Ui.num(detail.fav) + " · 评论 " + Ui.num(detail.reply)
                + " · 转发 " + Ui.num(detail.share), 8, Ui.SUB);
        extra.addView(ext, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView bv = Ui.text(this, ytId == null ? "BV " + bvid : "YouTube", 8, Ui.ACCENT);
        bv.setOnClickListener(x -> {
            Ui.copyToClipboard(this, bvid);
            Ui.toast(this, "已复制 BV 号");
        });
        Ui.longPress(bv, x -> {
            Sheet.list(this, "复制哪个", new String[]{"BV 号", "av 号", "cid", "短链", "网页链接"},
                    0, w -> {
                        String out;
                        if (w == 0) out = bvid;
                        else if (w == 1) out = "av" + aid;
                        else if (w == 2) out = String.valueOf(cid);
                        else if (w == 3) out = "https://b23.tv/" + bvid;
                        else out = "https://www.bilibili.com/video/" + bvid;
                        Ui.copyToClipboard(this, out);
                        Ui.toast(this, "已复制");
                    });
            return true;
        });
        extra.addView(bv);
        list.addView(extra);

        LinearLayout actions = Ui.row(this);
        TextView play = Ui.accentButton(this, "播放");
        play.setOnClickListener(x -> pickQuality());
        actions.addView(play, Ui.lp(0, Ui.dp(this, 30), 2f));
        likeBtn = Ui.button(this, liked ? "已赞" : "点赞");
        likeBtn.setOnClickListener(x -> toggleLike());
        if (ytId != null) {
            play.setText("播放");
            TextView open = Ui.button(this, "YouTube");
            open.setOnClickListener(x -> openYoutube());
            actions.addView(open, Ui.lp(0, Ui.dp(this, 30), 1f));
        } else {
            actions.addView(likeBtn, Ui.lp(0, Ui.dp(this, 30), 1f));
            coinBtn = Ui.button(this, coined ? "已投币" : "投币");
            coinBtn.setOnClickListener(x -> doCoin());
            actions.addView(coinBtn, Ui.lp(0, Ui.dp(this, 30), 1f));
            favBtn = Ui.button(this, faved ? "已收藏" : "收藏");
            favBtn.setOnClickListener(x -> doFav());
            actions.addView(favBtn, Ui.lp(0, Ui.dp(this, 30), 1f));
        }
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 30));
        al.topMargin = Ui.dp(this, 6);
        list.addView(actions, al);
        for (int i = 1; i < actions.getChildCount(); i++) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) actions.getChildAt(i).getLayoutParams();
            lp.leftMargin = Ui.dp(this, 4);
            actions.getChildAt(i).setLayoutParams(lp);
        }

        LinearLayout more = Ui.row(this);
        final TextView dl = Ui.button(this, ytId == null ? "下载" : "打开网页");
        dl.setOnClickListener(x -> {
            if (ytId == null) pickDownload(dl);
            else openYoutube();
        });
        more.addView(dl, Ui.lp(0, Ui.dp(this, 28), 1f));
        TextView share = Ui.button(this, "分享");
        share.setOnClickListener(x -> {
            if (ytId == null) doShare();
            else openYoutube();
        });
        more.addView(share, Ui.lp(0, Ui.dp(this, 28), 1f));
        TextView later = Ui.button(this, "稍后再看");
        later.setOnClickListener(x -> {
            if (ytId == null) addLater();
            else Ui.toast(this, "YouTube 稍后再看请在 YouTube 页面操作");
        });
        more.addView(later, Ui.lp(0, Ui.dp(this, 28), 1f));
        TextView triple = Ui.button(this, "三连");
        triple.setOnClickListener(x -> {
            if (ytId == null) doTriple();
            else Ui.toast(this, "YouTube 没有三连");
        });
        more.addView(triple, Ui.lp(0, Ui.dp(this, 28), 1f));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 28));
        mlp.topMargin = Ui.dp(this, 5);
        for (int i = 1; i < more.getChildCount(); i++) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) more.getChildAt(i).getLayoutParams();
            lp.leftMargin = Ui.dp(this, 4);
            more.getChildAt(i).setLayoutParams(lp);
        }
        list.addView(more, mlp);

        LinearLayout chips = Ui.row(this);
        TextView up = Ui.chip(this, "UP主页");
        up.setOnClickListener(x -> openUp());
        chips.addView(up);

        View report = Ui.iconChip(this, "warn");
        report.setVisibility(Prefs.getBool("show_report", true) ? View.VISIBLE : View.GONE);
        report.setMinimumWidth(Ui.dp(this, 26));
        report.setMinimumHeight(Ui.dp(this, 20));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                Ui.dp(this, 26), Ui.dp(this, 20));
        rlp.leftMargin = Ui.dp(this, 4);
        report.setOnClickListener(x -> doReport());
        chips.addView(report, rlp);
        if (Net.logged() && Prefs.getBool("ai_summary", true)) {
            TextView ai = Ui.chip(this, "AI总结");
            ai.setOnClickListener(x -> openSummary());
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            alp.leftMargin = Ui.dp(this, 4);
            chips.addView(ai, alp);
        }
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 5);
        list.addView(chips, clp);

        if (ytId != null) {
            up.setVisibility(View.GONE);
            report.setVisibility(View.GONE);
        }
        if (detail.pages.size() > 1) {
            final boolean opened = Prefs.getBool("parts_open", true);
            final TextView head = Cards.section(this,
                    "分P（" + detail.pages.size() + "）" + (opened ? " 收起 ▴" : " 展开 ▾"));
            list.addView(head);
            final LinearLayout wrap = Ui.row(this);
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
            wrap.setVisibility(opened ? View.VISIBLE : View.GONE);
            head.setOnClickListener(x -> {
                boolean show = wrap.getVisibility() != View.VISIBLE;
                wrap.setVisibility(show ? View.VISIBLE : View.GONE);
                Prefs.setBool("parts_open", show);
                head.setText("分P（" + detail.pages.size() + "）" + (show ? " 收起 ▴" : " 展开 ▾"));
            });
            list.addView(wrap);
        }

        if (detail.seasonId > 0) {
            TextView season = Ui.accentButton(this,
                    "合集：" + (detail.seasonTitle.isEmpty() ? "查看全部" : Ui.ellipsis(detail.seasonTitle, 10)) + " ›");
            season.setOnClickListener(x -> startActivity(
                    CollectionActivity.intent(this, v.mid, detail.seasonId, detail.seasonTitle)));
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 28));
            slp.topMargin = Ui.dp(this, 6);
            list.addView(season, slp);
        }

        list.addView(Cards.section(this, "简介"));
        TextView descCard = Ui.text(this, v.desc.isEmpty() ? "暂无简介" : v.desc, 9, Ui.TEXT);
        descCard.setBackground(Ui.glass(this, 12));
        descCard.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        try {
            android.text.util.Linkify.addLinks(descCard, android.text.util.Linkify.WEB_URLS);
            descCard.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
            descCard.setLinkTextColor(Ui.ACCENT);
        } catch (Throwable ignored) {
        }
        descCard.setOnLongClickListener(x -> {
            descMenu(v.title, v.desc);
            return true;
        });
        list.addView(descCard, Cards.fullWidth(this, 3));
        int noteCount = Notes.count(bvid);
        if (noteCount > 0) {
            TextView note = Ui.pill(this, "视频笔记 " + noteCount + " 条", true);
            note.setOnClickListener(w -> startActivity(NotesActivity.intent(this)));
            LinearLayout noteRow = Ui.row(this);
            noteRow.addView(note);
            noteRow.addView(Ui.text(this, "播放页暂停后可随手记", 7.5f, Ui.SUB));
            list.addView(noteRow, Cards.fullWidth(this, 3));
        }

        if (!tags.isEmpty()) {
            android.widget.HorizontalScrollView hs2 = new android.widget.HorizontalScrollView(this);
            hs2.setHorizontalScrollBarEnabled(false);
            LinearLayout tagRow = Ui.row(this);
            for (String tg : tags) {
                TextView tc = Ui.chip(this, tg);
                tc.setOnClickListener(x -> startActivity(SearchActivity.intent(this, tg)));
                Ui.longPress(tc, x -> {
                    Ui.copyToClipboard(this, tg);
                    return true;
                });
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 24));
                tlp.rightMargin = Ui.dp(this, 5);
                tagRow.addView(tc, tlp);
            }
            hs2.addView(tagRow);
            LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            hlp.topMargin = Ui.dp(this, 6);
            list.addView(hs2, hlp);
        }

        LinearLayout hint = Ui.row(this);
        hint.setPadding(0, Ui.dp(this, 8), 0, 0);
        TextView hs = Ui.text(this, "← 评论 / 推荐 →", 8, Ui.SUB);
        hint.addView(hs, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        list.addView(hint);
    }

    private static final int[] DL_QNS = {16, 32, 64, 80, 112, 116, 120, 127};
    private java.util.List<Integer> availQns = new java.util.ArrayList<>();
    private boolean qualLoaded = false;

    private void pickDownload(final TextView chip) {
        loadQuals(() -> {
            if (availQns.isEmpty()) {
                Ui.toast(this, "拿不到清晰度列表");
                return;
            }
            java.util.List<String> names = new java.util.ArrayList<>();
            final java.util.List<Integer> targets = new java.util.ArrayList<>();
            for (int i = 0; i < DL_QNS.length; i++) {
                int q = DL_QNS[i];
                if (!availQns.contains(q)) continue;   // 该片源 / 账号没有的档位直接不列出
                String n = Models.qnName(q) + "（" + (q > 80 ? "DASH 合成" : "单文件") + "）";
                names.add(n);
                targets.add(q);
            }
            if (names.isEmpty()) {
                Ui.toast(this, "片源没有可下载档");
                return;
            }
            Sheet.list(this, "离线缓存", names.toArray(new String[0]), -1,
                    which -> startDownload(chip, targets.get(which)));
        });
    }

    /** 取当前分 P 的 accept_quality，缓存一次，供播放/下载两处过滤。 */
    private void loadQuals(final Runnable then) {
        if (qualLoaded) {
            then.run();
            return;
        }
        final long c = playCid > 0 ? playCid : cid;
        if (aid <= 0 || c <= 0) {
            then.run();
            return;
        }
        Ui.toast(this, "读取可用清晰度…");
        new Thread(() -> {
            // 旧路子只问 durl，列表天然止步 1080P；现在把 DASH 的 accept_quality 也算进来
            java.util.List<Integer> got = new java.util.ArrayList<>();
            try {
                got.addAll(BiliApi.qualities(aid, c));
            } catch (Throwable ignored) {
            }
            if (got.isEmpty()) {
                try {
                    Models.PlayInfo pi = BiliApi.play(aid, c, Prefs.getInt("quality", 32));
                    if (pi != null && pi.qual != null) got.addAll(pi.qual);
                } catch (Throwable ignored) {
                }
            }
            final java.util.List<Integer> f = got;
            runOnUiThread(() -> {
                if (!f.isEmpty()) {
                    availQns = f;
                    qualLoaded = true;
                }
                then.run();
            });
        }).start();
    }

    private void startDownload(final TextView chip, final int qn) {
        if (aid <= 0) {
            Ui.toast(this, "视频信息还没读到");
            return;
        }
        chip.setText(Lang.t("下载中 0%"));
        Downloader.start(this, aid, playCid > 0 ? playCid : cid, qn, detail == null ? title : detail.base.title,
                new Downloader.Cb() {
                    @Override
                    public void progress(int pct) {
                        chip.setText("下载中 " + pct + "%");
                    }

                    @Override
                    public void done(java.io.File file, String qualityName, long size) {
                        chip.setText(Lang.t("⇩ 已下载"));
                        Ui.toast(VideoDetailActivity.this, "已存 " + qualityName + " · "
                                + (size / 1048576) + "MB，可在离线缓存页播放");
                    }

                    @Override
                    public void fail(String msg) {
                        chip.setText(Lang.t("⇩ 下载"));
                        Ui.toast(VideoDetailActivity.this, "下载失败：" + msg);
                    }
                });
    }

    /** 简介长按：可以整段复制，也可以只抄前几十个字。 */
    private void descMenu(final String title, final String desc) {
        if (desc == null || desc.isEmpty()) {
            Ui.toast(this, "暂无简介");
            return;
        }
        String[] acts = {"复制全文", "复制前 50 字", "复制标题+简介"};
        Sheet.list(this, "简介", acts, -1, w -> {
            if (w == 0) {
                Ui.copyToClipboard(this, desc);
                Ui.toast(this, "已复制全文");
            } else if (w == 1) {
                Ui.copyToClipboard(this, desc.length() > 50 ? desc.substring(0, 50) + "…" : desc);
                Ui.toast(this, "已复制前 50 字");
            } else {
                Ui.copyToClipboard(this, title + "\n" + desc);
                Ui.toast(this, "已复制标题和简介");
            }
        });
    }

    private View statCell(String label, String value) {
        LinearLayout col = Ui.col(this);
        col.setGravity(Gravity.CENTER);
        col.addView(Ui.bold(this, value, 11, Ui.TEXT));
        TextView l = Ui.text(this, label, 8, Ui.SUB);
        l.setGravity(Gravity.CENTER);
        col.addView(l);
        col.setOnClickListener(x -> Ui.toast(VideoDetailActivity.this,
                label + " " + value + (value.length() <= 4 ? "" : "（约 " + value + "）")));
        return col;
    }

    /* ---------------- 第三页：推荐 ---------------- */

    /** 视频 AI 总结：拿不到就如实提示，不硬编造。 */
    private void openSummary() {
        if (!Net.logged()) {
            needLogin();
            return;
        }
        Ui.toast(this, "正在生成总结…");
        final long c = playCid > 0 ? playCid : cid;
        final long up = detail == null ? 0 : detail.base.mid;
        Ui.bg(() -> {
            String got = null;
            String err = null;
            try {
                got = BiliApi.aiSummary(aid, c, up);
            } catch (Throwable t) {
                err = Ui.msg(t, "取总结失败");
            }
            final String g = got;
            final String e = err;
            Ui.ui(() -> {
                if (e != null) {
                    Ui.toast(this, e);
                    return;
                }
                if (g == null || g.trim().isEmpty()) {
                    Ui.toast(this, "这个视频还没生成 AI 总结");
                    return;
                }
                TextView body = Ui.text(this, g, 9, Ui.TEXT);
                body.setPadding(Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2));
                body.setLineSpacing(0, 1.25f);
                ScrollView sc = Ui.scrollView(this);
                sc.setVerticalScrollBarEnabled(false);
                sc.addView(body);
                Sheet.show(this, "AI 总结", sc, "关闭", null, null, null);
            });
        });
    }

    private void loadRelated() {
        if (ytId != null) return;
        Ui.bg(() -> {
            try {
                final java.util.List<Models.Video> rel = BiliApi.related(bvid);
                Ui.ui(() -> {
                    relBox.removeAllViews();
                    relBox.addView(Cards.section(this, "相关推荐"));
                    if (rel.isEmpty()) {
                        relBox.addView(Cards.empty(this, "暂无推荐"));
                        return;
                    }
                    int n = 0;
                    for (Models.Video v : rel) {
                        if (n++ >= 12) break;
                        View row = Cards.video(this, v, x -> openVideo(v));
                        relBox.addView(row, Cards.fullWidth(this, 5));
                    }
                });
            } catch (Throwable ignored) {
            }
        });
    }

    private void openVideo(Models.Video v) {
        PlayQueue.items = null;
        PlayQueue.index = -1;
        Intent i = new Intent(this, VideoDetailActivity.class);
        i.putExtra("bvid", v.bvid);
        i.putExtra("cid", v.cid);
        i.putExtra("title", v.title);
        startActivity(i);
    }

    /* ---------------- 第四页：UP 主 ---------------- */

    private void loadUp() {
        if (ytId != null) return;
        if (detail == null || detail.base.mid <= 0) {
            upBox.addView(Cards.empty(this, "没有 UP 主信息"));
            return;
        }
        final long mid = detail.base.mid;
        Ui.bg(() -> {
            Models.User u = null;
            java.util.List<Models.Video> vs = new java.util.ArrayList<>();
            try {
                u = BiliApi.spaceInfo(mid);
            } catch (Throwable ignored) {
            }
            try {
                vs = BiliApi.spaceVideos(mid, 1);
            } catch (Throwable ignored) {
            }
            boolean fl = false;
            if (Net.logged()) fl = BiliApi.isFollowing(mid);
            final Models.User fu = u;
            final java.util.List<Models.Video> fvs = vs;
            final boolean ff = fl;
            Ui.ui(() -> renderUp(fu, fvs, ff));
        });
    }

    private void renderUp(Models.User u, java.util.List<Models.Video> vs, boolean ff) {
        following = ff;
        upBox.removeAllViews();
        upBox.addView(Cards.section(this, "UP 主"));
        if (u == null && (detail == null || detail.base.mid <= 0)) {
            upBox.addView(Cards.empty(this, "没有 UP 主信息"));
            return;
        }
        upUser = u;
        LinearLayout head = Ui.row(this);
        head.setBackground(Ui.glass(this, 12));
        head.setPadding(Ui.dp(this, 7), Ui.dp(this, 7), Ui.dp(this, 7), Ui.dp(this, 7));
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView face = new Cards.RoundImageView(this, 10);
        face.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(u == null ? "" : u.face, face, Ui.dp(this, 38));
        face.setOnClickListener(v -> openUp());
        head.addView(face, Ui.lp(Ui.dp(this, 38), Ui.dp(this, 38)));
        LinearLayout mid = Ui.col(this);
        mid.setPadding(Ui.dp(this, 7), 0, 0, 0);
        String name = u == null || u.name.isEmpty()
                ? (detail == null ? "未知 UP" : detail.base.owner) : u.name;
        mid.addView(Ui.bold(this, name, 10, Ui.TEXT));
        String fans = u == null || u.follower <= 0 ? "" : "粉丝 " + Ui.num(u.follower);
        String lvl = u == null || u.level <= 0 ? "" : "Lv" + u.level;
        mid.addView(Ui.text(this, (fans + " " + lvl).trim(), 8, Ui.SUB));
        head.addView(mid, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView follow = Ui.accentButton(this, following ? "已关注" : "关注");
        follow.setOnClickListener(v -> toggleFollow(follow));
        head.addView(follow, Ui.lp(Ui.dp(this, 40), Ui.dp(this, 26)));
        upBox.addView(head, Cards.fullWidth(this, 2));

        String sign = u == null || u.sign.isEmpty() ? "这个 UP 主什么都没写" : u.sign;
        TextView sg = Ui.text(this, sign, 8.5f, Ui.SUB);
        sg.setPadding(Ui.dp(this, 7), Ui.dp(this, 5), Ui.dp(this, 7), Ui.dp(this, 5));
        sg.setBackground(Ui.glass(this, 10));
        upBox.addView(sg, Cards.fullWidth(this, 4));

        TextView enter = Ui.button(this, "UP 主主页 ›");
        enter.setOnClickListener(v -> openUp());
        upBox.addView(enter, Cards.fullWidth(this, 5));

        upBox.addView(Cards.section(this, "TA 的视频"));
        if (vs.isEmpty()) {
            upBox.addView(Cards.empty(this, "读不到 TA 的投稿"));
            return;
        }
        for (Models.Video v : vs) {
            upBox.addView(Cards.video(this, v, x -> openVideo(v)), Cards.fullWidth(this, 5));
        }
    }

    private void toggleFollow(final TextView btn) {
        if (!Net.logged()) {
            needLogin();
            return;
        }
        if (detail == null || detail.base.mid <= 0) return;
        final long mid = detail.base.mid;
        btn.setText(Lang.t("处理中…"));
        Ui.bg(() -> {
            String err = null;
            String ex = "";
            try {
                ex = Multi.run("follow", () -> BiliApi.modifyRelation(mid, !following));
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final String e = err;
            final String x = ex;
            Ui.ui(() -> {
                if (e != null) {
                    btn.setText(following ? "已关注" : "关注");
                    Ui.toast(this, "操作失败：" + e);
                    return;
                }
                following = !following;
                btn.setText(following ? "已关注" : "关注");
                Ui.toast(this, (following ? "已关注" : "已取消关注")
                        + (x.isEmpty() ? "" : " · " + x));
            });
        });
    }

    /* ---------------- 第二页：评论 ---------------- */

    private long repliedTotal = 0;

    private void loadComments() {
        if (ytId != null) return;
        final int mode = sortMode;
        if (repliedTotal <= 0) {
            Ui.bg(() -> {
                final long total = BiliApi.replyCount(aid);
                Ui.ui(() -> {
                    repliedTotal = total;
                    if (commentCount != null && comments != null && sortMode == mode) {
                        commentCount.setText("共 " + Ui.num(repliedTotal) + " 条 · 已载 "
                                + comments.list.size());
                    }
                });
            });
        }
        Ui.bg(() -> {
            try {
                Models.CommentPage cp = BiliApi.comments(aid, 0, mode);
                Ui.ui(() -> {
                    if (mode != sortMode) return;
                    comments = cp;
                    try { renderComments(); } catch (Throwable ignored) { }
                });
            } catch (Throwable t) {
                Ui.ui(() -> {
                    cmtBox.removeAllViews();
                    buildCommentHead();
                    cmtBox.addView(Cards.empty(this, "评论读取失败"));
                });
            }
        });
    }

    private void buildCommentHead() {
        cmtBox.addView(Cards.section(this, "评论"));
        LinearLayout tools = Ui.row(this);
        String head = repliedTotal > 0
                ? "共 " + Ui.num(repliedTotal) + " 条 · 已载 " + (comments == null ? 0 : comments.list.size())
                : (comments == null ? "" : "已载 " + comments.list.size() + " 条");
        commentCount = Ui.text(this, head, 8, Ui.SUB);
        tools.addView(commentCount, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        sortChip = Ui.chip(this, sortMode == 2 ? "按时间" : "按热度");
        sortChip.setOnClickListener(v -> {
            sortMode = sortMode == 3 ? 2 : 3;
            sortChip.setText(sortMode == 2 ? "按时间" : "按热度");
            Ui.chipIcon(sortChip, sortChip.getText().toString(), Ui.SUB);
            reloadComments();
        });
        tools.addView(sortChip);
        TextView upChip = Ui.chip(this, onlyUp ? "只在UP" : "只看UP");
        upChip.setOnClickListener(v -> {
            onlyUp = !onlyUp;
            Prefs.setBool("reply_only_up", onlyUp);
            try { renderComments(); } catch (Throwable ignored) { }
        });
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ulp.leftMargin = Ui.dp(this, 4);
        tools.addView(upChip, ulp);
        TextView mineChip = Ui.chip(this, "我的");
        mineChip.setOnClickListener(v -> {
            onlyMine = !onlyMine;
            mineChip.setText(onlyMine ? "只看我" : "我的");
            mineChip.setTextColor(onlyMine ? Ui.ACCENT : Ui.SUB);
            try { renderComments(); } catch (Throwable ignored) { }
        });
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mlp.leftMargin = Ui.dp(this, 4);
        tools.addView(mineChip, mlp);
        viewChip = Ui.chip(this, viewMode == 0 ? "标准" : "精简");
        viewChip.setOnClickListener(v -> {
            viewMode = viewMode == 0 ? 1 : 0;
            viewChip.setText(viewMode == 0 ? "标准" : "精简");
            Ui.chipIcon(viewChip, viewChip.getText().toString(), Ui.SUB);
            try { renderComments(); } catch (Throwable ignored) { }
        });
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        vlp.leftMargin = Ui.dp(this, 4);
        tools.addView(viewChip, vlp);
        cmtBox.addView(tools, Cards.fullWidth(this, 3));

        LinearLayout writeRow = Ui.row(this);
        TextView write = Ui.chip(this, "写评论");
        write.setOnClickListener(v -> writeReply());
        writeRow.addView(write);
        TextView refresh = Ui.chip(this, "刷新");
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.leftMargin = Ui.dp(this, 4);
        refresh.setOnClickListener(v -> reloadComments());
        writeRow.addView(refresh, rlp);
        cmtBox.addView(writeRow, Cards.fullWidth(this, 4));
    }

    private void renderComments() {
        cmtBox.removeAllViews();
        buildCommentHead();
        if (comments == null || comments.list.isEmpty()) {
            cmtBox.addView(Cards.empty(this, "还没有评论"));
            return;
        }
        long up = detail == null ? 0 : detail.base.mid;
        long me = Prefs.getLong("active_mid", 0);

        // 服务端列表里已经有这条了就把本地副本撤掉（按 mid + 正文比对，rpid 只有服务端有）
        for (int i = pendingMine.size() - 1; i >= 0; i--) {
            Models.Comment p = pendingMine.get(i);
            for (Models.Comment c : comments.list) {
                String cm = c.message == null ? "" : c.message.trim();
                String pm = p.message == null ? "" : p.message.trim();
                if (!pm.isEmpty() && cm.equals(pm)) {
                    pendingMine.remove(i);
                    break;
                }
            }
        }

        int shown = 0;
        int hidden = 0;
        // 自己刚发的先顶上，避免热评/缓存里一时半会儿找不到
        for (Models.Comment p : pendingMine) {
            if (onlyUp && up > 0 && p.mid != up) continue;
            shown++;
            cmtBox.addView(commentCard(p), Cards.fullWidth(this, 4));
        }
        for (Models.Comment c : comments.list) {
            if (onlyUp && up > 0 && c.mid != up) continue;
            if (onlyMine && me > 0 && c.mid != me) continue;
            if (CommentFilter.hide(c, up)) {
                hidden++;
                continue;
            }
            if (c.mid > 0 && c.mid == me) c.mine = true;
            shown++;
            cmtBox.addView(commentCard(c), Cards.fullWidth(this, 4));
        }
        if (onlyMine && shown == 0) {
            cmtBox.addView(Cards.empty(this, pendingMine.isEmpty()
                    ? "这一页没有你的评论 · 点「按时间」再翻翻" : "只有刚发的那条"));
        }
        if (onlyUp) {
            if (commentCount != null) commentCount.setText("UP 主 " + shown + " 条 / 共 "
                    + comments.list.size() + " 条");
            if (shown == 0) cmtBox.addView(Cards.empty(this, "UP 主还没说话"));
        } else if (commentCount != null) {
            commentCount.setText("共 " + comments.list.size() + " 条已载入");
        }
        if (!comments.end && comments.next > 0) {
            TextView more = Ui.button(this, "查看更多评论");
            more.setOnClickListener(v -> loadMoreComments());
            cmtBox.addView(more, Cards.fullWidth(this, 6));
        }
    }

    private void hateReply(final Models.Comment cm) {
        if (!Net.logged()) {
            needLogin();
            return;
        }
        Sheet.list(this, "点踩这条评论", new String[]{"点踩（减少推荐）", "取消点踩"}, -1, w -> {
            Ui.bg(() -> {
                String err = null;
                try {
                    BiliApi.replyHate(cm.oid > 0 ? cm.oid : aid, cm.rpid, w == 0);
                } catch (Throwable t) {
                    err = Ui.msg(t, "操作失败");
                }
                final String e = err;
                Ui.ui(() -> Ui.toast(this, e == null ? (w == 0 ? "已点踩" : "已取消点踩") : e));
            });
        });
    }

    private void reportReply(final Models.Comment cm) {
        String[] reasons = {"垃圾广告", "人身攻击", "色情低俗", "剧透/引战", "违法违规", "其他"};
        Sheet.list(this, "举报理由", reasons, -1, which -> {
            android.widget.EditText et = (android.widget.EditText) Sheet.field(this, "补充说明（可留空）");
            LinearLayout wrap = Ui.col(this);
            wrap.addView(et, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 36)));
            Sheet.confirmView(this, "举报评论", wrap, "提交", () -> Ui.bg(() -> {
                String err = null;
                try {
                    BiliApi.reportReply(cm.oid > 0 ? cm.oid : aid, cm.rpid, which + 1,
                            et.getText().toString().trim());
                } catch (Throwable t) {
                    err = Ui.msg(t, "举报失败");
                }
                final String e = err;
                Ui.ui(() -> Ui.toast(this, e == null ? "举报已提交" : e));
            }));
        });
    }

    /** 单条评论：头像进主页、长文折叠、楼中楼可展开。 */
    private View commentCard(final Models.Comment cm) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.glass(this, 12));
        int pad = Ui.dp(this, 7);
        card.setPadding(pad, Ui.dp(this, 6), pad, Ui.dp(this, 6));

        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView face = new Cards.RoundImageView(this, 9);
        face.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(cm.face, face, Ui.dp(this, 18));
        if (cm.mid > 0) {
            face.setOnClickListener(v -> startActivity(SpaceActivity.intent(this, cm.mid, cm.name)));
        }
        head.addView(face, Ui.lp(Ui.dp(this, 18), Ui.dp(this, 18)));
        TextView name = Ui.text(this, cm.name, 9, Ui.ACCENT2);
        name.setSingleLine(true);
        name.setPadding(Ui.dp(this, 5), 0, 0, 0);
        if (cm.mid > 0) {
            name.setOnClickListener(v -> startActivity(SpaceActivity.intent(this, cm.mid, cm.name)));
        }
        head.addView(name, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        if (cm.mine || (cm.mid > 0 && cm.mid == Prefs.getLong("active_mid", 0))) {
            cm.mine = true;
            TextView me = Ui.chip(this, "我");
            me.setTextColor(Ui.ACCENT);
            head.addView(me);
        }
        final boolean[] liked = {false};
        final TextView likeTv = Ui.iconText(this, "heart", Ui.num(cm.like), 8, Ui.SUB);
        likeTv.setPadding(Ui.dp(this, 5), 0, 0, 0);
        likeTv.setOnClickListener(v -> {
            if (!Net.logged()) {
                needLogin();
                return;
            }
            liked[0] = !liked[0];
            likeTv.setText(Ui.num(cm.like + (liked[0] ? 1 : 0)));
            Ui.setIconColor(likeTv, "heart", liked[0] ? Ui.ACCENT : Ui.SUB);
            final boolean on = liked[0];
            Ui.bg(() -> {
                try {
                    BiliApi.replyLike(cm.oid > 0 ? cm.oid : aid, cm.rpid, on);
                } catch (Throwable t) {
                    Ui.ui(() -> {
                        liked[0] = !on;
                        likeTv.setText(Ui.num(cm.like));
                        Ui.setIconColor(likeTv, "heart", Ui.SUB);
                        Ui.toast(this, "点赞失败：" + t.getMessage());
                    });
                }
            });
        });
        head.addView(likeTv);
        TextView ops = Ui.text(this, "⋯", 10, Ui.SUB);
        ops.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 2), 0);
        ops.setOnClickListener(v -> commentOps(cm));
        head.addView(ops);
        card.addView(head);

        final TextView msg = Ui.text(this, "", 9, Ui.TEXT);
        msg.setPadding(0, Ui.dp(this, 4), 0, 0);
        Emotes.apply(msg, cm.message);
        card.addView(msg);

        final ThreadBox thread = new ThreadBox(cm);
        for (Models.Comment r : cm.subs) {
            thread.items.add(r);
            thread.seen.add(r.rpid);
        }
        TextView reply = Ui.text(this, "回复", 8, Ui.ACCENT2);
        reply.setPadding(0, Ui.dp(this, 4), 0, 0);
        reply.setOnClickListener(v -> Replies.compose(this, aid, 1, cm.rpid, cm.rpid, cm.name,
                () -> refreshThread(thread)));
        card.addView(reply);

        if (viewMode == 0 && cm.pics != null && !cm.pics.isEmpty()) {
            LinearLayout pics = Ui.row(this);
            pics.setPadding(0, Ui.dp(this, 4), 0, 0);
            int n = 0;
            for (final String url : cm.pics) {
                if (n++ >= 3) break;
                View iv = Media.imageView(this, url, Ui.dp(this, 54), Ui.dp(this, 40));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        Ui.dp(this, 54), Ui.dp(this, 40));
                lp.rightMargin = Ui.dp(this, 3);
                pics.addView(iv, lp);
                iv.setOnClickListener(v -> Media.showImage(this, url));
            }
            card.addView(pics);
        }

        if (cm.replies > 0 || !cm.subs.isEmpty()) {
            thread.expand = Ui.text(this, "查看 " + Math.max(cm.replies, cm.subs.size()) + " 条回复",
                    8, Ui.ACCENT);
            thread.expand.setPadding(0, Ui.dp(this, 4), 0, 0);
            thread.box = Ui.col(this);
            thread.box.setVisibility(View.GONE);
            thread.expand.setOnClickListener(v -> {
                boolean vis = thread.box.getVisibility() == View.VISIBLE;
                if (vis) {
                    thread.box.setVisibility(View.GONE);
                    thread.expand.setText("查看 " + Math.max(thread.root.replies, thread.items.size())
                            + " 条回复");
                    return;
                }
                thread.opened = true;
                thread.box.setVisibility(View.VISIBLE);
                thread.expand.setText("收起 " + Math.max(thread.root.replies, thread.items.size())
                        + " 条回复");
                syncThread(thread);
                if (!thread.end && thread.items.size() < thread.root.replies) {
                    // 主接口只带了前 3 条，第一次展开补第一页（20 条）
                    loadThreadPage(thread, true);
                }
            });
            card.addView(thread.expand);
            card.addView(thread.box);
        }

        return card;
    }

    /** 评论操作面板：点卡片头部的小「⋯」打开，不再用长按，避免滑动误触。 */
    private void commentOps(final Models.Comment cm) {
        String mine = Prefs.get("active_mid", "0");
        final boolean own = cm.mid > 0 && String.valueOf(cm.mid).equals(mine);
        String[] ops = own
                ? new String[]{"复制评论", "分享评论", "看回复", "回复 TA", "看 TA 主页", "点踩", "举报", "删除这条"}
                : new String[]{"复制评论", "分享评论", "看回复", "回复 TA", "看 TA 主页", "点踩", "举报"};
        Sheet.list(this, "评论操作", ops, -1, w -> {
            if (w == 0) {
                android.content.ClipboardManager cb =
                        (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                cb.setPrimaryClip(android.content.ClipData.newPlainText("c", cm.message));
                Ui.toast(this, "评论已复制");
            } else if (w == 1) {
                android.content.Intent send = new android.content.Intent(android.content.Intent.ACTION_SEND);
                send.setType("text/plain");
                send.putExtra(android.content.Intent.EXTRA_TEXT,
                        cm.name + "：" + cm.message + "\nhttps://www.bilibili.com/video/" + bvid);
                startActivity(android.content.Intent.createChooser(send, "分享评论"));
            } else if (w == 2) {
                startActivity(ReplyInfoActivity.intent(this, aid, 1, cm.rpid, cm.name, cm.message));
            } else if (w == 3) {
                Replies.compose(this, aid, 1, cm.rpid, cm.rpid, cm.name, null);
            } else if (w == 5) {
                hateReply(cm);
            } else if (w == 6) {
                reportReply(cm);
            } else if (w == 7 && own) {
                Sheet.confirm(this, "删除评论", cm.message, "删除", () -> Ui.bg(() -> {
                    String err = null;
                    try {
                        BiliApi.delReply(cm.oid, cm.rpid);
                    } catch (Throwable t) {
                        err = Ui.msg(t, "删除失败");
                    }
                    final String e = err;
                    Ui.ui(() -> {
                        if (e != null) {
                            Ui.toast(this, e);
                            return;
                        }
                        Ui.toast(this, "已删除");
                        reloadComments();
                    });
                }));
            } else if (w == 4 && cm.mid > 0) {
                startActivity(SpaceActivity.intent(this, cm.mid, cm.name));
            } else {
                Ui.toast(this, "拿不到 TA 的 UID");
            }
        });
    }

    /** 楼中楼状态：根评论、已拿到的回复、已翻到第几页。 */
    private static class ThreadBox {
        final Models.Comment root;
        LinearLayout box;
        final java.util.List<Models.Comment> items = new java.util.ArrayList<>();
        final java.util.Set<Long> seen = new java.util.HashSet<>();
        TextView expand;
        int next = 1;
        boolean end = false, loading = false, opened = false;

        ThreadBox(Models.Comment root) {
            this.root = root;
        }
    }

    /** 按当前已拿到的回复重建楼中楼，底部保留「加载更多 / 打开回复页」。 */
    private void syncThread(final ThreadBox t) {
        if (t.box == null) return;
        t.box.removeAllViews();
        for (Models.Comment r : t.items) {
            t.box.addView(Replies.row(this, aid, 1, t.root.rpid, r, () -> refreshThread(t)));
        }
        int total = Math.max(t.root.replies, t.items.size());
        if (!t.end && t.items.size() < total) {
            TextView more = Ui.text(this, "加载更多回复", 8, Ui.ACCENT);
            more.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), 0, Ui.dp(this, 3));
            more.setOnClickListener(v -> {
                t.box.removeView(more);
                loadThreadPage(t, false);
            });
            t.box.addView(more);
        }
        TextView all = Ui.text(this, "打开回复页 · 共 " + total + " 条", 7.5f, Ui.SUB);
        all.setPadding(Ui.dp(this, 12), Ui.dp(this, 2), 0, Ui.dp(this, 2));
        all.setOnClickListener(v -> startActivity(ReplyInfoActivity.intent(this, aid, 1,
                t.root.rpid, t.root.name, t.root.message)));
        t.box.addView(all);
    }

    /** 拉一页楼中楼并去重；first 为 true 时用于补齐主接口没带回来的部分。 */
    private void loadThreadPage(final ThreadBox t, final boolean first) {
        if (t.loading || t.end) return;
        t.loading = true;
        final int pn = t.next;
        Ui.bg(() -> {
            Models.CommentPage got = null;
            String err = null;
            try {
                got = BiliApi.commentReplies(aid, t.root.rpid, pn, 1, sortMode);
            } catch (Throwable e) {
                err = Ui.msg(e, "回复读取失败");
            }
            final Models.CommentPage page = got;
            final java.util.List<Models.Comment> cs = page == null
                    ? new java.util.ArrayList<>() : page.list;
            final String e = err;
            Ui.ui(() -> {
                t.loading = false;
                if (e != null) {
                    Ui.toast(this, e);
                    return;
                }
                if (first && pn == 1) {
                    // 首次展开按接口顺序重排，主接口预览的 2 条可能不是热评前二
                    t.items.clear();
                    t.seen.clear();
                }
                for (Models.Comment r : cs) {
                    if (t.seen.add(r.rpid)) t.items.add(r);
                }
                t.next = pn + 1;
                t.end = page.end;
                syncThread(t);
                t.expand.setText("收起 " + Math.max(t.root.replies, t.items.size()) + " 条回复");
            });
        });
    }

    /** 发完回复后把这一串重新拉一遍第一页，新回复会带回来；不清空已看的楼层。 */
    private void refreshThread(final ThreadBox t) {
        if (!t.opened) {
            t.root.replies++;
            if (t.expand != null) {
                t.expand.setText("查看 " + Math.max(t.root.replies, t.items.size()) + " 条回复");
            }
            return;
        }
        t.root.replies++;
        t.next = 1;
        t.end = false;
        t.loading = false;
        loadThreadPage(t, false);
    }

    private void loadMoreComments() {
        final int next = comments == null ? 0 : comments.next;
        if (next <= 0) return;
        Ui.bg(() -> {
            try {
                final Models.CommentPage cp = BiliApi.comments(aid, next, sortMode);
                Ui.ui(() -> {
                    if (comments == null) comments = new Models.CommentPage();
                    comments.next = cp.next;
                    comments.end = cp.end;
                    int before = cmtBox.getChildCount();
                    if (before > 0 && cmtBox.getChildAt(before - 1) instanceof TextView
                            && ((TextView) cmtBox.getChildAt(before - 1)).getText().toString().startsWith("查看更多")) {
                        cmtBox.removeViewAt(before - 1);
                    }
                    long up = detail == null ? 0 : detail.base.mid;
                    for (Models.Comment c : cp.list) {
                        comments.list.add(c);
                        if (CommentFilter.hide(c, up)) continue;
                        cmtBox.addView(commentCard(c), Cards.fullWidth(this, 4));
                    }
                    if (commentCount != null) {
                        commentCount.setText("共 " + comments.list.size() + " 条已载入");
                    }
                    if (!comments.end && comments.next > 0) {
                        TextView more = Ui.button(this, "查看更多评论");
                        more.setOnClickListener(v -> loadMoreComments());
                        cmtBox.addView(more, Cards.fullWidth(this, 6));
                    }
                });
            } catch (Throwable ignored) {
            }
        });
    }

    /* ---------------- 播放 ---------------- */

    private static final int[] PLAY_QNS = {16, 32, 64, 80, 112, 116, 120};
    private static final String[] PLAY_NAMES = {"360P 省流", "480P 均衡", "720P 清晰",
            "1080P 高清", "1080P+ 高码率", "1080P60 高帧率", "4K 超清"};

    private void openYoutube() {
        try {
            String url = ytUrl == null || ytUrl.isEmpty()
                    ? "https://www.youtube.com/watch?v=" + ytId : ytUrl;
            startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)));
        } catch (Throwable t) {
            Ui.toast(this, "没有浏览器可打开 YouTube");
        }
    }

    private void openYoutubePlayer() {
        Intent i = new Intent(this, PlayerActivity.class);
        i.putExtra("youtube_id", ytId);
        i.putExtra("title", detail == null ? "YouTube" : detail.base.title);
        startActivity(i);
    }

    private void pickQuality() {
        if (ytId != null) {
            openYoutubePlayer();
            return;
        }
        if (detail == null) return;
        loadQuals(() -> {
            java.util.List<String> names = new java.util.ArrayList<>();
            final java.util.List<Integer> targets = new java.util.ArrayList<>();
            for (int i = 0; i < PLAY_QNS.length; i++) {
                int q = PLAY_QNS[i];
                if (!availQns.contains(q)) continue;   // 空列表也按「无可用」处理，不列虚档
                names.add(PLAY_NAMES[i]);
                targets.add(q);
            }
            if (names.isEmpty()) {
                Ui.toast(this, "默认档播放");
                return;
            }
            int def = Prefs.getInt("quality", 32);
            int checked = -1;
            for (int i = 0; i < targets.size(); i++) if (targets.get(i) == def) checked = i;
            Sheet.list(this, "选择清晰度（可用档）", names.toArray(new String[0]),
                    checked, which -> {
                        Prefs.setInt("quality", targets.get(which));
                        play(targets.get(which));
                    });
        });
    }

    private void play(int qn) {
        if (ytId != null) {
            openYoutubePlayer();
            return;
        }
        Intent i = new Intent(this, PlayerActivity.class);
        i.putExtra("aid", aid);
        i.putExtra("cid", playCid > 0 ? playCid : cid);
        i.putExtra("bvid", bvid);
        if (season > 0) {
            i.putExtra("season", season);
            i.putExtra("ep", epIndex);
        }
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
        likeBtn.setText(Lang.t("处理中…"));
        Ui.bg(() -> {
            try {
                String ex = Multi.run("like", () -> BiliApi.like(aid, !liked));
                liked = !liked;
                Ui.ui(() -> {
                    likeBtn.setText(liked ? "已赞" : "点赞");
                    Ui.toast(this, (liked ? "已点赞" : "已取消点赞") + (ex.isEmpty() ? "" : " · " + ex));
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
        final int[] coins = {1};
        Sheet.list(this, "投几枚硬币", new String[]{"投 1 枚", "投 2 枚"}, 0, i -> {
            coins[0] = i + 1;
            doCoin(coins[0]);
        });
    }

    private void doCoin(final int count) {
        coinBtn.setText(Lang.t("处理中…"));
        Ui.bg(() -> {
            try {
                String ex = Multi.run("coin", () -> BiliApi.coin(aid, count));
                coined = true;
                Ui.ui(() -> {
                    coinBtn.setText(Lang.t("已投币"));
                    Ui.toast(this, (count == 2 ? "投了 2 枚硬币" : "投币成功")
                            + (ex.isEmpty() ? "" : " · " + ex));
                });
            } catch (Throwable t) {
                Ui.ui(() -> {
                    coinBtn.setText(Lang.t("投币"));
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
        favBtn.setText(Lang.t("收藏…"));
        Favs.pick(this, aid, () -> {
            faved = true;
            favBtn.setText(Lang.t("已收藏"));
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
        et.setHint("说点什么…");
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
        replyPicLabel = Ui.text(this, "", 8f, Ui.SUB);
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
                String ex = Multi.run("reply", () -> BiliApi.sendReply(aid, msg, picsJson));
                Ui.ui(() -> {
                    Ui.toast(this, "已发表" + (ex.isEmpty() ? "" : " · " + ex)
                            + " · 已置顶显示");
                    // 热度排序经常不带新评论，发完自动切到按时间，自己那条才找得到
                    if (sortMode != 2) {
                        sortMode = 2;
                        Prefs.setBool("reply_hot", false);
                    }
                    Models.Comment mine = new Models.Comment();
                    Accounts.Account acc = Accounts.current();
                    mine.mine = true;
                    mine.message = msg;
                    mine.ctime = System.currentTimeMillis() / 1000;
                    mine.mid = Prefs.getLong("active_mid", 0);
                    if (mine.mid <= 0 && acc != null) mine.mid = acc.mid;
                    mine.name = acc == null || acc.name.isEmpty() ? "我" : acc.name;
                    mine.face = acc == null ? "" : acc.avatar;
                    mine.oid = aid;
                    mine.type = 1;
                    if (!msg.isEmpty()) pendingMine.add(0, mine);
                    while (pendingMine.size() > 5) pendingMine.remove(pendingMine.size() - 1);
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
        startActivity(SpaceActivity.intent(this, detail.base.mid, detail.base.owner));
    }

    private void doTriple() {
        if (!Net.logged()) {
            needLogin();
            return;
        }
        Ui.toast(this, "正在三连…");
        Ui.bg(() -> {
            String out;
            try {
                String ex = Multi.run("triple", () -> BiliApi.triple(aid));
                out = ex.isEmpty() ? "已三连" : "各账号已三连 · " + ex;
            } catch (Throwable t) {
                out = "失败：" + (Ui.msg(t, "未知错误"));
            }
            final String msg = out;
            Ui.ui(() -> {
                Ui.toast(this, msg);
                likeBtn.setText(Lang.t("已赞"));
                coinBtn.setText(Lang.t("已投币"));
                faved = true;
                favBtn.setText(Lang.t("已收藏"));
            });
        });
    }

    /** 分享：先复制链接，再到官方接口登记一次分享，计数 +1。 */
    private void doShare() {
        copyLink();
        Share.register(this, aid);
    }

    private void doReport() {
        final String[] reasons = {"引战/人身攻击", "垃圾广告", "色情低俗", "违法违规", "内容质量差", "其他"};
        Sheet.list(this, "举报原因", reasons, 0, which -> {
            final int type = which + 1;
            android.widget.EditText et = (android.widget.EditText) Sheet.field(this, "补充说明（可留空）");
            LinearLayout wrap = Ui.col(this);
            wrap.addView(et, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));
            Sheet.confirmView(this, "举报「" + reasons[which] + "」", wrap, "提交", () -> {
                String note = et.getText().toString().trim();
                Ui.bg(() -> {
                    String err = null;
                    try {
                        BiliApi.reportVideo(aid > 0 ? aid : (detail == null ? 0 : detail.base.aid), type, note);
                    } catch (Throwable t) {
                        err = t.getMessage();
                    }
                    final String e = err;
                    Ui.ui(() -> Ui.toast(this, e == null ? "举报已提交" : "提交失败：" + e));
                });
            });
        });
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
        Sheet.confirm(this, "需要登录", "点赞投币收藏分享需登录", "去登录",
                () -> startActivity(new Intent(this, LoginActivity.class)));
    }
}
