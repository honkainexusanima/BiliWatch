package bw;

import com.bili.watch.BiliApi;
import com.bili.watch.Models;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JButton;
import javax.swing.JLabel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 对照 bilibili.com 补齐的页面：每周必看、入站必刷、稍后再看、追番、关注/粉丝、
 * 关注分组、我的空间、消息、黑名单、勋章、硬币/经验记录、大会员、专栏榜、番剧索引、
 * 话题广场、漫画、会员购、直播分区与关注直播、充电榜。
 * 全部直接调用手机端同一套 BiliApi，不额外造接口。
 */
final class ExplorePages {
    private ExplorePages() {
    }

    private static List<Models.Video> one(List<Models.Video> v) {
        return v == null ? new ArrayList<>() : v;
    }

    private static List<Models.Item> emptyItems() {
        return Collections.emptyList();
    }

    /* ---------------- 视频类 ---------------- */

    static JPanel precious(Shell shell) {
        return new FeedPanel(shell, new FeedPanel.Source() {
            public String title() {
                return "入站必刷";
            }

            public List<Models.Video> page(int p) throws Exception {
                return BiliApi.precious(p);
            }
        });
    }

    static JPanel watchLater(Shell shell) {
        return new FeedPanel(shell, new FeedPanel.Source() {
            public String title() {
                return "稍后再看";
            }

            public List<Models.Video> page(int p) throws Exception {
                return p == 1 ? one(BiliApi.watchLater()) : new ArrayList<Models.Video>();
            }
        });
    }

    /** 每周必看：先列期数，点进去看当期视频。 */
    static JPanel weekly(Shell shell) {
        return new ItemPanel(shell, "每周必看", p -> p == 1 ? BiliApi.weeklyList() : emptyItems(), it -> {
            final int number = it.count;
            shell.setContent(new FeedPanel(shell, new FeedPanel.Source() {
                public String title() {
                    return "每周必看 · " + (number > 0 ? "第" + number + "期" : "当期");
                }

                public List<Models.Video> page(int p) throws Exception {
                    return p == 1 ? BiliApi.weeklyOne(number) : new ArrayList<Models.Video>();
                }
            }));
        });
    }

    /* ---------------- 番剧 / 影视 ---------------- */

    /** 追番页：顶部一排切换「全部番剧 / 我的追番 / 国创 / 电影 / 纪录片 / 综艺」。 */
    static JPanel bangumiHome(Shell shell) {
        JPanel page = new JPanel(new BorderLayout(0, 8));
        page.setBackground(U.BG);
        page.setBorder(BorderFactory.createEmptyBorder(12, 14, 8, 14));
        JPanel bar = U.row();
        String[][] tabs = {{"全部番剧", "index", "1"}, {"我的追番", "mine", "1"}, {"国创", "index", "4"},
                {"电影", "index", "2"}, {"电视剧", "index", "5"}, {"纪录片", "index", "3"}};
        for (String[] t : tabs) {
            JButton b = U.button(t[0]);
            b.addActionListener(e -> {
                int type = Integer.parseInt(t[2]);
                if ("index".equals(t[1])) {
                    shell.setContent(new ItemPanel(shell, "番剧索引 · " + t[0],
                            p -> BiliApi.bangumiIndex(type, 3, 0, p),
                            it -> shell.setContent(bangumiEpisodes(shell, it.id, it.title))));
                } else {
                    shell.setContent(myBangumi(shell, type, t[0]));
                }
            });
            bar.add(b);
            bar.add(Box.createHorizontalStrut(6));
        }
        page.add(bar, BorderLayout.NORTH);
        page.add(new ItemPanel(shell, "番剧索引 · 全部番剧",
                p -> BiliApi.bangumiIndex(1, 3, 0, p),
                it -> shell.setContent(bangumiEpisodes(shell, it.id, it.title))), BorderLayout.CENTER);
        return page;
    }

    static JPanel bangumiIndex(Shell shell) {
        return new ItemPanel(shell, "番剧索引 · 全部", p -> BiliApi.bangumiIndex(1, 3, 0, p), it -> {
            shell.setContent(bangumiEpisodes(shell, it.id, it.title));
        });
    }

    /** 追番/追剧：按类型列自己收藏的作品。 */
    static JPanel myBangumi(Shell shell, int type, String title) {
        return new ItemPanel(shell, title, p -> BiliApi.bangumi(BiliApi.selfUid(), type, p),
                it -> shell.setContent(bangumiEpisodes(shell, it.id, it.title)));
    }

    /** 番剧详情：封面 + 简介 + 剧集，点剧集直接播（走同一套取流）。 */
    static JPanel bangumiEpisodes(Shell shell, long seasonId, String fallbackTitle) {
        JPanel page = new JPanel(new BorderLayout(0, 8));
        page.setBackground(U.BG);
        page.setBorder(BorderFactory.createEmptyBorder(12, 14, 8, 14));

        JPanel head = U.card();
        head.setLayout(new BorderLayout(12, 0));
        head.add(U.cover("", 96, 128, 10), BorderLayout.WEST);
        JPanel col = U.col();
        col.add(U.bold(fallbackTitle == null ? "番剧" : fallbackTitle, 17, U.TEXT));
        JLabel sub = U.label("正在读取剧集…", 12, U.SUB);
        col.add(Box.createVerticalStrut(4));
        col.add(sub);
        head.add(col, BorderLayout.CENTER);
        page.add(head, BorderLayout.NORTH);

        JPanel list = new JPanel();
        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        JPanel holder = new JPanel(new BorderLayout());
        holder.setOpaque(false);
        holder.add(list, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(holder);
        sp.setBorder(null);
        sp.getViewport().setBackground(U.BG);
        sp.getVerticalScrollBar().setUnitIncrement(24);
        page.add(sp, BorderLayout.CENTER);

        U.bg(() -> {
            Models.Item info = null;
            List<Models.Item> eps = null;
            String err = null;
            try {
                info = BiliApi.bangumiDetail(seasonId);
                eps = BiliApi.bangumiEpisodes(seasonId);
            } catch (Throwable t) {
                err = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
            }
            final Models.Item i = info;
            final List<Models.Item> e = eps;
            final String er = err;
            U.now(() -> {
                if (i != null) {
                    col.removeAll();
                    col.add(U.bold(i.title.isEmpty() ? fallbackTitle : i.title, 17, U.TEXT));
                    JLabel line = U.label(i.sub, 12, U.SUB);
                    col.add(Box.createVerticalStrut(4));
                    col.add(line);
                    head.removeAll();
                    head.add(U.cover(i.cover, 96, 128, 10), BorderLayout.WEST);
                    head.add(col, BorderLayout.CENTER);
                }
                if (er != null) sub.setText("读取失败：" + er);
                if (e == null || e.isEmpty()) return;
                sub.setText("共 " + e.size() + " 话");
                for (Models.Item ep : e) {
                    JPanel row = U.card();
                    row.setLayout(new BorderLayout(10, 0));
                    row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
                    row.add(U.bold("第 " + ep.count + " 话", 13, U.TEXT), BorderLayout.WEST);
                    JLabel t = U.label(U.ellipsis(ep.sub.isEmpty() ? ep.title : ep.sub, 42), 12, U.SUB);
                    row.add(t, BorderLayout.CENTER);
                    row.add(U.label("▶", 13, U.ACCENT), BorderLayout.EAST);
                    row.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 12));
                    U.click(row, () -> {
                        String[] parts = ep.key.split("\\|");
                        if (parts.length >= 2 && !parts[0].isEmpty()) {
                            long cid = 0;
                            try {
                                cid = Long.parseLong(parts[1]);
                            } catch (Throwable ignored) {
                            }
                            shell.openDetail(parts[0], ep.title, cid);
                        } else {
                            Shell.browse("https://www.bilibili.com/bangumi/play/ep" + ep.id);
                        }
                    });
                    list.add(row);
                    list.add(Box.createVerticalStrut(6));
                }
                page.revalidate();
                page.repaint();
            });
        });
        return page;
    }

    /* ---------------- 人 ---------------- */

    static JPanel followings(Shell shell) {
        return new ItemPanel(shell, "我的关注", p -> BiliApi.followings(BiliApi.selfUid(), p),
                it -> shell.openSpace(it.id, it.title));
    }

    static JPanel fans(Shell shell) {
        return new ItemPanel(shell, "我的粉丝", p -> BiliApi.fans(BiliApi.selfUid(), p),
                it -> shell.openSpace(it.id, it.title));
    }

    static JPanel followTags(Shell shell) {
        return new ItemPanel(shell, "关注分组", p -> p == 1 ? BiliApi.followTags() : emptyItems(), it -> {
            final long tagid = it.id;
            shell.setContent(new ItemPanel(shell, "分组 · " + it.title,
                    p -> BiliApi.tagMembers(tagid, p), u -> shell.openSpace(u.id, u.title)));
        });
    }

    static JPanel blackList(Shell shell) {
        return new ItemPanel(shell, "黑名单", p -> BiliApi.blacks(p),
                it -> shell.openSpace(it.id, it.title));
    }

    static JPanel messages(Shell shell) {
        return new ItemPanel(shell, "消息", p -> p == 1 ? BiliApi.sessions() : emptyItems(),
                it -> shell.openSpace(it.id, it.title.isEmpty() ? ("UID " + it.id) : it.title));
    }

    /* ---------------- 空间 ---------------- */

    static JPanel space(Shell shell, long mid, String name) {
        JPanel page = new JPanel(new BorderLayout(0, 8));
        page.setBackground(U.BG);
        page.setBorder(BorderFactory.createEmptyBorder(12, 14, 8, 14));

        JPanel head = U.card();
        head.setLayout(new BorderLayout(12, 0));
        JLabel face = U.cover("", 54, 54, 27);
        head.add(face, BorderLayout.WEST);
        JPanel col = U.col();
        col.add(U.bold(name == null || name.isEmpty() ? ("UID " + mid) : name, 17, U.TEXT));
        JLabel sub = U.label("UID " + mid, 12, U.SUB);
        col.add(Box.createVerticalStrut(3));
        col.add(sub);
        head.add(col, BorderLayout.CENTER);
        page.add(head, BorderLayout.NORTH);

        JPanel holder = new JPanel(new BorderLayout());
        holder.setOpaque(false);
        page.add(holder, BorderLayout.CENTER);
        holder.add(new FeedPanel(shell, new FeedPanel.Source() {
            public String title() {
                return "投稿";
            }

            public List<Models.Video> page(int p) throws Exception {
                return BiliApi.spaceVideos(mid, p);
            }
        }), BorderLayout.CENTER);

        U.bg(() -> {
            Models.User u = null;
            long[] stat = null;
            try {
                u = BiliApi.nav();
                stat = BiliApi.upStat(mid);
            } catch (Throwable ignored) {
            }
            final Models.User uu = u;
            final long[] st = stat;
            U.now(() -> {
                if (uu != null && uu.mid == mid && uu.face != null && !uu.face.isEmpty()) {
                    face.setIcon(U.cover(uu.face, 54, 54, 27).getIcon());
                }
                if (st != null && st.length >= 3) {
                    sub.setText("UID " + mid + " · 粉丝 " + U.num(st[1]) + " · 关注 " + U.num(st[2])
                            + " · 投稿 " + U.num(st[0]));
                }
            });
        });
        return page;
    }

    /* ---------------- 记录 / 权益 ---------------- */

    static JPanel medals(Shell shell) {
        return new ItemPanel(shell, "粉丝勋章", p -> BiliApi.medals(p), it -> {
        });
    }

    static JPanel coinLog(Shell shell) {
        return new ItemPanel(shell, "硬币记录", p -> p == 1 ? BiliApi.coinLog() : emptyItems(), it -> {
        });
    }

    static JPanel expLog(Shell shell) {
        return new ItemPanel(shell, "经验记录", p -> p == 1 ? BiliApi.expLog() : emptyItems(), it -> {
        });
    }

    static JPanel loginRecords(Shell shell) {
        return new ItemPanel(shell, "登录记录", p -> p == 1
                ? BiliApi.loginRecords(BiliApi.selfUid()) : emptyItems(), it -> {
        });
    }

    static JPanel vip(Shell shell) {
        JPanel page = new JPanel(new BorderLayout(0, 10));
        page.setBackground(U.BG);
        page.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        JPanel card = U.card();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.add(U.bold("大会员", 17, U.GOLD));
        card.add(Box.createVerticalStrut(6));
        JLabel body = U.label("正在读取…", 13, U.SUB);
        card.add(body);
        page.add(card, BorderLayout.NORTH);
        U.bg(() -> {
            String[] v = null;
            String err = null;
            try {
                v = BiliApi.vipInfo();
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final String[] vv = v;
            final String e = err;
            U.now(() -> {
                if (vv == null) {
                    body.setText("读取失败：" + e);
                    return;
                }
                boolean on = "1".equals(vv[0]);
                String due = "";
                try {
                    long ms = Long.parseLong(vv[2]);
                    if (ms > 0) due = new java.text.SimpleDateFormat("yyyy-MM-dd")
                            .format(new java.util.Date(ms));
                } catch (Throwable ignored) {
                }
                body.setText((on ? "大会员生效中" : "不是大会员") + (due.isEmpty() ? "" : " · 到期 " + due)
                        + " · 成长值 " + vv[3] + "/" + vv[4]);
            });
        });
        return page;
    }

    /* ---------------- 内容广场 ---------------- */

    static JPanel articles(Shell shell) {
        return new ItemPanel(shell, "专栏榜", p -> p == 1 ? BiliApi.articleRank() : emptyItems(),
                it -> Shell.browse("https://www.bilibili.com/read/cv" + it.id));
    }

    static JPanel topics(Shell shell) {
        return new ItemPanel(shell, "话题广场", p -> BiliApi.topics(p), it -> {
            if (it.key != null && it.key.startsWith("http")) Shell.browse(it.key);
        });
    }

    static JPanel manga(Shell shell) {
        return new ItemPanel(shell, "漫画", p -> BiliApi.mangaHome(p), it -> {
            if (it.key != null && it.key.startsWith("http")) Shell.browse(it.key);
        });
    }

    static JPanel shows(Shell shell) {
        return new ItemPanel(shell, "会员购", p -> BiliApi.showList(p), it -> {
            if (it.key != null && it.key.startsWith("http")) Shell.browse(it.key);
            else Shell.browse("https://show.bilibili.com/platform/home.html");
        });
    }

    /* ---------------- 直播 ---------------- */

    static JPanel followLive(Shell shell) {
        return new ItemPanel(shell, "关注直播", p -> BiliApi.followLive(p),
                it -> Shell.browse("https://live.bilibili.com/" + it.id));
    }

    static JPanel liveAreas(Shell shell) {
        return new ItemPanel(shell, "直播分区", p -> BiliApi.liveArea(0, "online", p),
                it -> Shell.browse("https://live.bilibili.com/" + it.id));
    }

}
