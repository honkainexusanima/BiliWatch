package bw;

import com.bili.watch.BiliApi;
import com.bili.watch.Models;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.List;

/** 视频详情：信息、分P、互动、评论（含楼中楼），数据全部走手机的 BiliApi。 */
class DetailPanel extends JPanel {
    private final Shell shell;
    private final String bvid;
    private final String titleHint;
    private long cidHint;
    private Models.Detail detail;
    private long aid;
    private long cid;
    private final JPanel body = U.col();
    private final JLabel status = U.label("正在打开…", 12, U.SUB);
    private final JPanel commentBox = U.col();
    private int nextComment = 0;
    private boolean loading;

    DetailPanel(Shell shell, String bvid, String titleHint, long cidHint) {
        this.shell = shell;
        this.bvid = bvid;
        this.titleHint = titleHint == null ? "" : titleHint;
        this.cidHint = cidHint;
        setLayout(new BorderLayout(0, 8));
        setBackground(U.BG);
        setBorder(BorderFactory.createEmptyBorder(10, 14, 8, 14));

        JPanel head = U.row();
        JButton back = U.flat("← 返回");
        back.addActionListener(e -> shell.back());
        head.add(back);
        head.add(Box.createHorizontalStrut(8));
        head.add(U.bold(U.ellipsis(titleHint, 46), 16, U.TEXT));
        head.add(U.spacer());
        head.add(status);
        add(head, BorderLayout.NORTH);

        JPanel holder = new U.ScrollCol();
        holder.add(body, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(holder);
        sp.setBorder(null);
        sp.getViewport().setBackground(U.BG);
        sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.getVerticalScrollBar().setUnitIncrement(26);
        add(sp, BorderLayout.CENTER);

        load();
    }

    private void load() {
        U.bg(() -> {
            Models.Detail d = null;
            String err = null;
            try {
                d = BiliApi.detail(bvid);
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final Models.Detail got = d;
            final String e = err;
            U.now(() -> {
                if (e != null || got == null) {
                    status.setText("打开失败：" + e);
                    body.add(U.wrap("视频打不开：" + e, 13, U.SUB));
                    revalidate();
                    return;
                }
                detail = got;
                aid = got.base.aid;
                cid = cidHint > 0 ? cidHint : got.base.cid;
                status.setText("aid " + aid + (cid > 0 ? " · cid " + cid : ""));
                renderHead();
                renderPages();
                renderCommentsHead();
                loadComments();
                revalidate();
                repaint();
            });
        });
    }

    private void renderHead() {
        Models.Video v = detail.base;
        JPanel card = U.card();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        JPanel top = U.row();
        JPanel left = U.col();
        JLabel cover = U.cover(v.cover, 300, 170, 12);
        cover.setAlignmentX(javax.swing.JComponent.LEFT_ALIGNMENT);
        left.add(cover);
        left.add(Box.createVerticalStrut(8));
        JPanel acts = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        acts.setOpaque(false);
        JButton play = U.accent("▶ 播放");
        play.addActionListener(e -> shell.play(aid, cid, v.title));
        JButton like = U.button(detail.liked ? "已点赞" : "点赞");
        like.addActionListener(e -> act("点赞", () -> BiliApi.like(aid, true)));
        JButton coin = U.button("投币");
        coin.addActionListener(e -> act("投币", () -> BiliApi.coin(aid, 1)));
        JButton fav = U.button("收藏");
        fav.addActionListener(e -> act("收藏", () -> BiliApi.fav(aid, BiliApi.selfUid())));
        JButton web = U.button("网页");
        web.addActionListener(e -> Shell.browse("https://www.bilibili.com/video/" + v.bvid));
        acts.add(play);
        acts.add(like);
        acts.add(coin);
        acts.add(fav);
        acts.add(web);
        left.add(acts);
        left.setMaximumSize(new Dimension(320, Integer.MAX_VALUE));
        top.add(left);
        top.add(Box.createHorizontalStrut(14));

        JPanel info = U.col();
        info.add(U.html(v.title, 19, U.TEXT, shell.getWidth() - 660, true));
        info.add(Box.createVerticalStrut(6));
        info.add(U.label((v.owner.isEmpty() ? "未知 UP" : v.owner) + " · " + U.time(v.pubdate)
                + " · " + (detail.tname.isEmpty() ? "分区 -" : detail.tname), 12, U.SUB));
        info.add(Box.createVerticalStrut(4));
        info.add(U.label("播放 " + U.num(v.view) + " · 弹幕 " + U.num(v.danmaku)
                + " · 点赞 " + U.num(v.like), 12, U.SUB));
        info.add(U.label("评论 " + U.num(detail.reply) + " · 收藏 " + U.num(detail.fav)
                + " · 投币 " + U.num(detail.coin), 12, U.SUB));
        if (!detail.tags.isEmpty()) {
            info.add(Box.createVerticalStrut(8));
            JPanel tags = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
            tags.setOpaque(false);
            for (String tg : detail.tags) tags.add(U.tag(tg, U.ACCENT));
            info.add(tags);
        }
        JPanel infoWrap = new JPanel(new BorderLayout());
        infoWrap.setOpaque(false);
        infoWrap.add(info, BorderLayout.NORTH);
        top.add(infoWrap);
        card.add(top);

        if (!v.desc.isEmpty()) {
            card.add(Box.createVerticalStrut(8));
            final int dw = shell.getWidth() - 280;
            JLabel desc = U.html(v.desc.length() > 400 ? v.desc.substring(0, 400) + "…" : v.desc, 12, U.SUB, dw, false);
            card.add(desc);
            if (v.desc.length() > 400) {
                JButton more = U.flat("展开简介");
                more.addActionListener(e -> {
                    desc.setText(U.html(v.desc, 12, U.SUB, dw, false).getText());
                    more.setVisible(false);
                    revalidate();
                });
                card.add(more);
            }
        }
        body.add(card);
        body.add(Box.createVerticalStrut(10));
    }

    private void renderPages() {
        if (detail.pages.size() <= 1) return;
        JPanel card = U.card();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.add(U.bold("分P（" + detail.pages.size() + "）", 14, U.TEXT));
        for (Models.Page p : detail.pages) {
            JPanel row = U.row();
            row.add(U.label("P" + p.page, 12, U.SUB));
            row.add(Box.createHorizontalStrut(8));
            row.add(U.label(U.ellipsis(p.part, 34) + "  " + U.dur(p.duration), 13, U.TEXT));
            final long pcid = p.cid;
            U.click(row, () -> shell.play(aid, pcid, detail.base.title + " P" + p.page));
            card.add(Box.createVerticalStrut(5));
            card.add(row);
        }
        body.add(card);
        body.add(Box.createVerticalStrut(10));
    }

    private void renderCommentsHead() {
        JPanel head = U.row();
        head.add(U.bold("评论", 16, U.TEXT));
        head.add(Box.createHorizontalStrut(8));
        head.add(U.label(detail.reply > 0 ? "共 " + detail.reply + " 条" : "", 12, U.SUB));
        head.add(U.spacer());
        JButton load = U.flat("加载更多评论");
        load.addActionListener(e -> loadComments());
        head.add(load);
        body.add(head);
        body.add(Box.createVerticalStrut(6));
        body.add(commentBox);
    }

    private void loadComments() {
        if (loading) return;
        loading = true;
        final int n = nextComment;
        U.bg(() -> {
            Models.CommentPage cp = null;
            String err = null;
            try {
                cp = BiliApi.comments(aid, n);
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final Models.CommentPage got = cp;
            final String e = err;
            U.now(() -> {
                loading = false;
                if (e != null || got == null) {
                    commentBox.add(U.label("评论读取失败：" + e, 12, U.SUB));
                    return;
                }
                nextComment = got.next;
                for (Models.Comment c : got.list) commentBox.add(commentRow(c, false));
                if (got.end) commentBox.add(U.label("没有更多评论了", 11, U.SUB));
                revalidate();
            });
        });
    }

    private JPanel commentRow(Models.Comment c, boolean sub) {
        JPanel card = U.card();
        card.setBackground(sub ? U.CARD2 : U.CARD);
        card.setLayout(new BorderLayout(10, 4));
        card.add(U.cover(c.face, 34, 34, 17), BorderLayout.WEST);
        JPanel col = U.col();
        JPanel meta = U.row();
        meta.add(U.bold(c.name, 12, sub ? U.SUB : U.TEXT));
        meta.add(Box.createHorizontalStrut(8));
        meta.add(U.label(U.time(c.ctime), 11, U.SUB));
        meta.add(U.spacer());
        meta.add(U.label(sub ? "回复" : "赞 " + c.like, 11, U.SUB));
        card.putClientProperty("metaDone", Boolean.TRUE);
        col.add(meta);
        col.add(Box.createVerticalStrut(2));
        col.add(U.html(shorten(c.message), 12, U.TEXT, shell.getWidth() - 330, false));
        JPanel acts = U.row();
        if (c.replies > 0) {
            JButton show = U.flat(sub ? "查看回复(" + c.replies + ")" : "回复(" + c.replies + ")");
            show.addActionListener(e -> openReplies(c, card));
            acts.add(show);
            acts.add(Box.createHorizontalStrut(8));
        }
        JButton reply = U.flat("回复");
        reply.addActionListener(e -> shell.setStatus("回复功能开发中"));
        acts.add(reply);
        col.add(acts);
        card.add(col, BorderLayout.CENTER);
        return card;
    }

    private static String shorten(String msg) {
        return msg.length() > 600 ? msg.substring(0, 600) + "…" : msg;
    }

    private void openReplies(Models.Comment root, JPanel host) {
        JPanel box = U.col();
        host.add(box, BorderLayout.SOUTH);
        U.bg(() -> {
            Models.CommentPage cp = null;
            try {
                cp = BiliApi.commentReplies(aid, root.rpid, 1, 2);
            } catch (Throwable ignored) {
            }
            final Models.CommentPage got = cp;
            U.now(() -> {
                if (got == null || got.list.isEmpty()) {
                    box.add(U.label("没有更多回复", 11, U.SUB));
                    return;
                }
                for (Models.Comment s : got.list) box.add(commentRow(s, true));
                revalidate();
            });
        });
    }

    private void act(String name, ThrowingRunnable r) {
        U.bg(() -> {
            String err = null;
            try {
                r.run();
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final String e = err;
            U.now(() -> status.setText(e == null ? name + "成功" : name + "失败：" + e));
        });
    }

    interface ThrowingRunnable {
        void run() throws Exception;
    }
}
