package bw;

import com.bili.watch.BiliApi;
import com.bili.watch.Models;
import com.bili.watch.Prefs;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** 主窗口：左侧导航 + 内容区 + 底部状态栏，所有数据来自手机端同一套 BiliApi。 */
class Shell extends JFrame {
    private final JPanel content = new JPanel(new BorderLayout());
    private final JLabel status = U.label("就绪", 12, U.SUB);
    private final JLabel userLab = U.label("未登录", 12, U.SUB);
    private final JLabel avatar = new JLabel();
    private final JTextField search = new JTextField();
    private final Deque<Runnable> history = new ArrayDeque<>();
    private final List<JButton> navs = new ArrayList<>();
    private String nav = "";
    private Models.User me;

    Shell() {
        super("BiliWatch 桌面版 2.9.205");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1040, 700));
        setSize(1280, 820);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());
        getContentPane().setBackground(U.BG);

        add(sidebar(), BorderLayout.WEST);
        add(main(), BorderLayout.CENTER);
        refreshUser();
        checkUpdateQuietly();
        show("home");
    }

    private JPanel sidebar() {
        JPanel side = new JPanel();
        side.setBackground(new Color(0x10, 0x10, 0x13));
        side.setPreferredSize(new Dimension(188, 0));
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBorder(BorderFactory.createEmptyBorder(14, 10, 12, 10));

        JLabel logo = U.bold("BiliWatch", 20, U.ACCENT);
        logo.setAlignmentX(LEFT_ALIGNMENT);
        side.add(logo);
        JLabel ver = U.label("桌面版 2.9.205", 11, U.SUB);
        ver.setAlignmentX(LEFT_ALIGNMENT);
        side.add(ver);
        side.add(Box.createVerticalStrut(14));

        String[][] items = {
                {"home", "首页推荐"}, {"popular", "热门"}, {"rank", "排行榜"},
                {"channel", "分区"}, {"pgrank", "番剧影视榜"}, {"dynamic", "动态"},
                {"history", "观看历史"}, {"fav", "收藏夹"}, {"live", "直播"},
                {"settings", "设置"}};
        for (String[] it : items) {
            JButton b = navButton(it[1]);
            b.addActionListener(e -> show(it[0]));
            side.add(b);
            side.add(Box.createVerticalStrut(3));
        }
        side.add(Box.createVerticalGlue());

        JPanel who = U.col();
        who.setAlignmentX(LEFT_ALIGNMENT);
        JPanel row = U.row();
        avatar.setPreferredSize(new Dimension(30, 30));
        avatar.setIcon(U.placeholder(30, 30, 15));
        row.add(avatar);
        row.add(Box.createHorizontalStrut(8));
        row.add(userLab);
        row.add(U.spacer());
        who.add(row);
        who.add(Box.createVerticalStrut(6));
        JButton login = U.button("登录 / 切换");
        login.setAlignmentX(LEFT_ALIGNMENT);
        login.addActionListener(e -> new LoginDialog(this).setVisible(true));
        who.add(login);
        who.add(Box.createVerticalStrut(4));
        JButton out = U.flat("退出登录");
        out.setAlignmentX(LEFT_ALIGNMENT);
        out.addActionListener(e -> {
            BiliApi.logout();
            refreshUser();
            setStatus("已退出登录");
        });
        who.add(out);
        side.add(who);
        return side;
    }

    private JButton navButton(String text) {
        JButton b = new JButton(text);
        b.setFont(U.F.deriveFont(14f));
        b.setForeground(U.TEXT);
        b.setBackground(new Color(0x10, 0x10, 0x13));
        b.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        b.setHorizontalAlignment(JButton.LEFT);
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        b.setFocusPainted(false);
        b.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        navs.add(b);
        return b;
    }

    private JPanel main() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(U.BG);

        JPanel bar = new JPanel(new BorderLayout(10, 0));
        bar.setBackground(new Color(0x10, 0x10, 0x13));
        bar.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        JPanel left = U.row();
        left.add(U.bold(navTitle(), 15, U.TEXT));
        bar.add(left, BorderLayout.WEST);

        search.setPreferredSize(new Dimension(320, 32));
        search.setMinimumSize(new Dimension(320, 32));
        search.setBackground(U.CARD);
        search.setForeground(U.TEXT);
        search.setCaretColor(U.ACCENT);
        search.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        search.setToolTipText("回车搜索：视频，支持 BV 号直达");
        search.addActionListener(e -> doSearch());
        JPanel right = U.row();
        right.add(search);
        right.add(Box.createHorizontalStrut(8));
        JButton go = U.accent("搜索");
        go.addActionListener(e -> doSearch());
        right.add(go);
        right.add(Box.createHorizontalStrut(8));
        JButton hot = U.button("热搜");
        hot.addActionListener(e -> showHot());
        right.add(hot);
        bar.add(right, BorderLayout.EAST);
        root.add(bar, BorderLayout.NORTH);

        content.setBackground(U.BG);
        root.add(content, BorderLayout.CENTER);

        JPanel foot = new JPanel(new BorderLayout());
        foot.setBackground(new Color(0x10, 0x10, 0x13));
        foot.setBorder(BorderFactory.createEmptyBorder(5, 14, 5, 14));
        foot.add(status, BorderLayout.WEST);
        JLabel tip = U.label("mpv / ffplay / VLC 任一即可播", 11, U.SUB);
        foot.add(tip, BorderLayout.EAST);
        root.add(foot, BorderLayout.SOUTH);
        return root;
    }

    private String navTitle() {
        switch (nav) {
            case "popular": return "热门";
            case "rank": return "排行榜";
            case "channel": return "分区";
            case "pgrank": return "番剧影视榜";
            case "dynamic": return "动态";
            case "history": return "观看历史";
            case "fav": return "收藏夹";
            case "live": return "直播";
            case "settings": return "设置";
            case "search": return "搜索";
            default: return "首页推荐";
        }
    }

    void show(String key) {
        nav = key;
        for (JButton b : navs) b.setBackground(new Color(0x10, 0x10, 0x13));
        switch (key) {
            case "popular":
                setContent(new FeedPanel(this, new FeedPanel.Source() {
                    public String title() { return "热门"; }
                    public List<Models.Video> page(int p) throws Exception { return BiliApi.popular(p); }
                }));
                break;
            case "rank": chooseRank(); break;
            case "channel": chooseChannel(); break;
            case "pgrank": choosePg(); break;
            case "dynamic":
                setContent(new FeedPanel(this, new FeedPanel.Source() {
                    public String title() { return "关注动态"; }
                    public List<Models.Video> page(int p) throws Exception {
                        return p == 1 ? BiliApi.dynamics() : new ArrayList<>();
                    }
                }));
                break;
            case "history":
                setContent(new FeedPanel(this, new FeedPanel.Source() {
                    public String title() { return "观看历史"; }
                    public List<Models.Video> page(int p) throws Exception {
                        return p == 1 ? BiliApi.history() : new ArrayList<>();
                    }
                }));
                break;
            case "fav": openFav(); break;
            case "live": openLive(); break;
            case "settings": setContent(new SettingsPanel(this)); break;
            default:
                setContent(new FeedPanel(this, new FeedPanel.Source() {
                    private int fresh = 1;
                    public String title() { return "首页推荐"; }
                    public List<Models.Video> page(int p) throws Exception {
                        return BiliApi.recommend(fresh++);
                    }
                }));
                break;
        }
        repaint();
    }

    private void chooseRank() {
        String[] names = {"全站", "动画", "音乐", "游戏", "娱乐", "影视", "知识", "科技",
                "生活", "美食", "动物圈", "鬼畜", "时尚", "资讯", "运动", "汽车", "舞蹈", "国创"};
        int[] rids = {0, 1, 3, 4, 5, 181, 36, 188, 160, 211, 217, 119, 155, 202, 234, 223, 129, 168};
        String s = (String) JOptionPane.showInputDialog(this, "选分区", "排行榜",
                JOptionPane.PLAIN_MESSAGE, null, names, names[0]);
        if (s == null) return;
        int idx = 0;
        for (int i = 0; i < names.length; i++) if (names[i].equals(s)) idx = i;
        final int rid = rids[idx];
        setContent(new FeedPanel(this, new FeedPanel.Source() {
            public String title() { return "排行榜 · " + s; }
            public List<Models.Video> page(int p) throws Exception {
                return p == 1 ? BiliApi.ranking(rid) : new ArrayList<>();
            }
        }));
    }

    private void chooseChannel() {
        String[] names = new String[com.bili.watch.ChannelZones.NAMES.length];
        System.arraycopy(com.bili.watch.ChannelZones.NAMES, 0, names, 0, names.length);
        String s = (String) JOptionPane.showInputDialog(this, "选分区", "分区",
                JOptionPane.PLAIN_MESSAGE, null, names, names[0]);
        if (s == null) return;
        int rid = 1;
        for (int i = 0; i < names.length; i++) if (names[i].equals(s)) rid = com.bili.watch.ChannelZones.RIDS[i];
        final int frid = rid;
        setContent(new FeedPanel(this, new FeedPanel.Source() {
            public String title() { return "分区 · " + s; }
            public List<Models.Video> page(int p) throws Exception {
                List<Models.Video> newest = BiliApi.channelNew(frid, p);
                if (!newest.isEmpty() || !com.bili.watch.ChannelZones.hasRank(frid)) return newest;
                return p == 1 ? BiliApi.ranking(frid) : newest;
            }
        }));
    }

    private void choosePg() {
        String[] names = {"番剧", "国创", "电影", "纪录片", "电视剧"};
        int[] types = {1, 4, 2, 3, 5};
        String s = (String) JOptionPane.showInputDialog(this, "选榜单", "番剧影视榜",
                JOptionPane.PLAIN_MESSAGE, null, names, names[0]);
        if (s == null) return;
        int t = 1;
        for (int i = 0; i < names.length; i++) if (names[i].equals(s)) t = types[i];
        final int ft = t;
        setContent(new ItemPanel(this, "番剧影视榜 · " + s, p -> {
            List<Models.Item> out = BiliApi.pgRank(ft);
            return p == 1 ? out : new ArrayList<>();
        }, it -> browse("https://www.bilibili.com/bangumi/play/ss" + it.id)));
    }

    private void openFav() {
        U.bg(() -> {
            List<Models.Item> folders = null;
            String err = null;
            try {
                folders = BiliApi.favoriteFolders(BiliApi.selfUid());
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final List<Models.Item> fs = folders;
            final String e = err;
            U.now(() -> {
                if (fs == null || fs.isEmpty()) {
                    setContent(new ItemPanel(this, "收藏夹", p -> new ArrayList<>(),
                            it -> { }));
                    setStatus(e == null ? "没有收藏夹或未登录" : "读收藏夹失败：" + e);
                    return;
                }
                String[] names = new String[fs.size()];
                for (int i = 0; i < fs.size(); i++) names[i] = fs.get(i).title + "（" + fs.get(i).count + "）";
                String s = (String) JOptionPane.showInputDialog(this, "选收藏夹", "收藏夹",
                        JOptionPane.PLAIN_MESSAGE, null, names, names[0]);
                if (s == null) return;
                int idx = 0;
                for (int i = 0; i < names.length; i++) if (names[i].equals(s)) idx = i;
                final long fid = fs.get(idx).id;
                setContent(new FeedPanel(this, new FeedPanel.Source() {
                    public String title() { return "收藏夹 · " + s; }
                    public List<Models.Video> page(int p) throws Exception {
                        return BiliApi.favoriteVideos(fid, p);
                    }
                }));
            });
        });
    }

    private void openLive() {
        setContent(new ItemPanel(this, "直播 · 推荐", p -> {
            List<Models.Item> out = BiliApi.liveList(p);
            return out;
        }, it -> browse("https://live.bilibili.com/" + it.id)));
    }

    private void doSearch() {
        String kw = search.getText().trim();
        if (kw.isEmpty()) return;
        nav = "search";
        String direct = kw;
        if (kw.matches("(?i)^bv[0-9a-z]{10}$") || kw.matches("^av\\d+$")) {
            setContent(new DetailPanel(this, kw.toLowerCase(), kw, 0));
            return;
        }
        setContent(new FeedPanel(this, new FeedPanel.Source() {
            public String title() { return "搜索 · " + direct; }
            public List<Models.Video> page(int p) throws Exception { return BiliApi.search(direct, p); }
        }));
    }

    private void showHot() {
        U.bg(() -> {
            List<String[]> hot = null;
            try {
                hot = BiliApi.hotSearch(30);
            } catch (Throwable ignored) {
            }
            final List<String[]> h = hot;
            U.now(() -> {
                if (h == null || h.isEmpty()) {
                    setStatus("热搜没读到");
                    return;
                }
                String[] names = new String[h.size()];
                for (int i = 0; i < h.size(); i++) names[i] = h.get(i)[0];
                String s = (String) JOptionPane.showInputDialog(this, "热搜", "热搜榜",
                        JOptionPane.PLAIN_MESSAGE, null, names, names[0]);
                if (s == null) return;
                search.setText(s);
                doSearch();
            });
        });
    }

    void setContent(javax.swing.JComponent c) {
        content.removeAll();
        content.add(c, BorderLayout.CENTER);
        content.revalidate();
        content.repaint();
    }

    void openDetail(String bvid, String title, long cid) {
        if (bvid == null || bvid.isEmpty()) {
            browse("https://search.bilibili.com/all?keyword=" + java.net.URLEncoder.encode(title));
            return;
        }
        setContent(new DetailPanel(this, bvid, title, cid));
    }

    void play(long aid, long cid, String title) {
        Player.play(this, aid, cid, title);
    }

    /** 启动时静默检查，有新版本只在状态栏提示，不打断。 */
    private void checkUpdateQuietly() {
        U.bg(() -> {
            try {
                Updater.Info info = Updater.check();
                if (info.newer) {
                    U.now(() -> setStatus("发现新版本 " + info.version + "：设置 → 更新 可下载"));
                }
            } catch (Throwable ignored) {
            }
        });
    }

    void back() {
        show("home");
    }

    void setStatus(String s) {
        status.setText(s);
    }

    void refreshUser() {
        U.bg(() -> {
            Models.User u = null;
            try {
                u = BiliApi.nav();
            } catch (Throwable ignored) {
            }
            final Models.User got = u;
            U.now(() -> {
                me = got;
                if (got != null && got.login) {
                    userLab.setText(got.name + "  Lv" + got.level);
                    avatar.setIcon(U.placeholder(30, 30, 15));
                    if (got.face != null && !got.face.isEmpty()) {
                        avatar.setIcon(U.cover(got.face, 30, 30, 15).getIcon());
                    }
                } else {
                    userLab.setText("未登录");
                    avatar.setIcon(U.placeholder(30, 30, 15));
                }
            });
        });
    }

    static void browse(String url) {
        try {
            java.awt.Desktop.getDesktop().browse(java.net.URI.create(url));
        } catch (Throwable t) {
            java.awt.Toolkit.getDefaultToolkit().getSystemClipboard()
                    .setContents(new java.awt.datatransfer.StringSelection(url), null);
        }
    }

    static JScrollPane scroll(javax.swing.JComponent c) {
        JScrollPane sp = new JScrollPane(c);
        sp.setBorder(null);
        sp.getViewport().setBackground(U.BG);
        sp.getVerticalScrollBar().setUnitIncrement(24);
        return sp;
    }

    static JPanel grid() {
        JPanel p = new JPanel(new GridLayout(0, 3, 10, 10));
        p.setOpaque(false);
        return p;
    }
}
