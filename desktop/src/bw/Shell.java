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
    private final JLabel titleLab = U.bold("首页推荐", 15, U.TEXT);
    private final JLabel avatar = new JLabel();
    private final JTextField search = new JTextField();
    private final Deque<Runnable> history = new ArrayDeque<>();
    private final List<JButton> navs = new ArrayList<>();
    private final java.util.Map<JButton, String> navKeys = new java.util.HashMap<>();
    private String nav = "";
    private Models.User me;
    private JScrollPane sideSp;
    private JButton sideToggle;
    private boolean sideCollapsed = Prefs.getInt("ui_side_collapsed", 0) == 1;

    Shell() {
        super("BiliWatch 桌面版 2.9.221");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1040, 700));
        setSize(1280, 820);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());
        getContentPane().setBackground(U.BG);

        add(west(), BorderLayout.WEST);
        add(main(), BorderLayout.CENTER);
        refreshUser();
        checkUpdateQuietly();
        show("home");
        applySideCollapse();
    }

    /** 左侧导航 + 最左边一条可折叠窄按钮（收起后只剩它）。 */
    private JPanel west() {
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setBackground(new Color(0x10, 0x10, 0x13));
        JPanel strip = new JPanel();
        strip.setBackground(new Color(0x10, 0x10, 0x13));
        strip.setLayout(new BoxLayout(strip, BoxLayout.Y_AXIS));
        strip.setBorder(BorderFactory.createEmptyBorder(10, 2, 10, 2));
        sideToggle = U.flat("<");
        sideToggle.setToolTipText("折叠 / 展开左侧功能面板");
        sideToggle.setMaximumSize(new Dimension(24, 28));
        sideToggle.setPreferredSize(new Dimension(24, 28));
        sideToggle.addActionListener(e -> {
            sideCollapsed = !sideCollapsed;
            Prefs.setInt("ui_side_collapsed", sideCollapsed ? 1 : 0);
            applySideCollapse();
        });
        strip.add(sideToggle);
        strip.add(Box.createVerticalStrut(8));
        JLabel v = U.label("菜\n单", 10, new Color(0x7A, 0x7A, 0x86));
        v.setAlignmentX(CENTER_ALIGNMENT);
        strip.add(v);
        wrap.add(strip, BorderLayout.WEST);
        wrap.add(sidebar(), BorderLayout.CENTER);
        return wrap;
    }

    private void applySideCollapse() {
        if (sideToggle == null) return;
        sideToggle.setText(sideCollapsed ? ">" : "<");
        if (sideSp != null) {
            sideSp.setVisible(!sideCollapsed);
            sideSp.setPreferredSize(sideCollapsed ? new Dimension(0, 0) : new Dimension(196, 0));
        }
        revalidate();
        repaint();
    }

    private JPanel sidebar() {
        JPanel inner = new JPanel();
        inner.setBackground(new Color(0x10, 0x10, 0x13));
        inner.setLayout(new BoxLayout(inner, BoxLayout.Y_AXIS));
        inner.setBorder(BorderFactory.createEmptyBorder(14, 10, 12, 10));

        JLabel logo = U.bold("BiliWatch", 20, U.ACCENT);
        logo.setAlignmentX(LEFT_ALIGNMENT);
        inner.add(logo);
        JLabel ver = U.label("桌面版 2.9.221", 11, U.SUB);
        ver.setAlignmentX(LEFT_ALIGNMENT);
        inner.add(ver);
        inner.add(Box.createVerticalStrut(10));

        JPanel discover = section(inner, "discover", "发现");
        navItem(discover, "home", "首页推荐");
        navItem(discover, "popular", "热门");
        navItem(discover, "rank", "排行榜");
        navItem(discover, "channel", "分区");
        navItem(discover, "weekly", "每周必看");
        navItem(discover, "precious", "入站必刷");
        navItem(discover, "pgrank", "番剧影视榜");
        navItem(discover, "bangumiidx", "番剧索引");
        navItem(discover, "articlerank", "专栏榜");
        navItem(discover, "manga", "漫画");
        navItem(discover, "show", "会员购");
        navItem(discover, "topics", "话题广场");

        JPanel mine = section(inner, "mine", "我的");
        navItem(mine, "dynamic", "动态");
        navItem(mine, "history", "观看历史");
        navItem(mine, "later", "稍后再看");
        navItem(mine, "fav", "收藏夹");
        navItem(mine, "bangumi", "追番");
        navItem(mine, "follow", "关注");
        navItem(mine, "fans", "粉丝");
        navItem(mine, "tags", "关注分组");
        navItem(mine, "space", "我的空间");
        navItem(mine, "message", "消息");
        navItem(mine, "black", "黑名单");
        navItem(mine, "medals", "勋章");
        navItem(mine, "coin", "硬币记录");
        navItem(mine, "exp", "经验记录");
        navItem(mine, "loginlog", "登录记录");
        navItem(mine, "vip", "大会员");

        JPanel live = section(inner, "live", "直播");
        navItem(live, "live", "直播推荐");
        navItem(live, "livefollow", "关注直播");
        navItem(live, "livearea", "直播分区");

        JPanel media = section(inner, "media", "媒体");
        mediaItem(media, "收音机", "radio");
        mediaItem(media, "电视直播", "tv");
        mediaItem(media, "在线音乐", "music");

        JPanel sys = section(inner, "system", "系统");
        navItem(sys, "player", "播放器");
        navItem(sys, "settings", "设置");

        inner.add(Box.createVerticalStrut(14));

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
        login.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        login.addActionListener(e -> new LoginDialog(this).setVisible(true));
        who.add(login);
        who.add(Box.createVerticalStrut(4));
        JButton out = U.flat("退出登录");
        out.setAlignmentX(LEFT_ALIGNMENT);
        out.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        out.addActionListener(e -> {
            BiliApi.logout();
            refreshUser();
            setStatus("已退出登录");
        });
        who.add(out);
        inner.add(who);

        JScrollPane sp = new JScrollPane(inner);
        sp.setBorder(null);
        sp.setPreferredSize(new Dimension(196, 0));
        sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.getViewport().setBackground(new Color(0x10, 0x10, 0x13));
        sp.getVerticalScrollBar().setUnitIncrement(28);
        sideSp = sp;

        JPanel side = new JPanel(new BorderLayout());
        side.setBackground(new Color(0x10, 0x10, 0x13));
        side.add(sp, BorderLayout.CENTER);
        if (sideCollapsed) sp.setVisible(false);
        return side;
    }

    /** 分组头：点一下折叠 / 展开，状态记在偏好里。 */
    private JPanel section(JPanel side, String key, String text) {
        boolean collapsed = Prefs.getInt("sec_" + key, 0) == 1;
        JPanel box = new JPanel();
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setAlignmentX(LEFT_ALIGNMENT);
        box.setVisible(!collapsed);

        JButton head = U.flat((collapsed ? "＋ " : "－ ") + text);
        head.setFont(U.F.deriveFont(11f));
        head.setForeground(new Color(0x8A, 0x8A, 0x96));
        head.setHorizontalAlignment(JButton.LEFT);
        head.setBorder(BorderFactory.createEmptyBorder(8, 4, 2, 0));
        head.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        head.setAlignmentX(LEFT_ALIGNMENT);
        head.setToolTipText("折叠 / 展开「" + text + "」分组");
        head.addActionListener(e -> {
            boolean nowHidden = box.isVisible();
            box.setVisible(!nowHidden);
            head.setText((nowHidden ? "＋ " : "－ ") + text);
            Prefs.setInt("sec_" + key, nowHidden ? 1 : 0);
            side.revalidate();
        });
        side.add(head);
        side.add(box);
        return box;
    }

    private void navItem(JPanel side, String key, String text) {
        JButton b = navButton(text);
        b.addActionListener(e -> show(key));
        side.add(b);
        side.add(Box.createVerticalStrut(3));
        navKeys.put(b, key);
    }

    /** 媒体三件套：点了在系统浏览器里开（页面由 MediaWeb 的本地小服务提供）。 */
    private void mediaItem(JPanel side, String text, String mod) {
        U.RoundButton b = new U.RoundButton(text, new Color(0x18, 0x18, 0x1E), U.TEXT);
        b.setFont(U.F.deriveFont(14f));
        b.setHorizontalAlignment(JButton.LEFT);
        b.setBorder(BorderFactory.createEmptyBorder(7, 12, 7, 10));
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        b.setAlignmentX(LEFT_ALIGNMENT);
        b.addActionListener(e -> {
            setStatus(MediaWeb.open(mod));
        });
        side.add(b);
        side.add(Box.createVerticalStrut(3));
    }

    private JButton navButton(String text) {
        U.RoundButton b = new U.RoundButton(text, new Color(0x18, 0x18, 0x1E), U.TEXT);
        b.setFont(U.F.deriveFont(14f));
        b.setHorizontalAlignment(JButton.LEFT);
        b.setBorder(BorderFactory.createEmptyBorder(7, 12, 7, 10));
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        b.setAlignmentX(LEFT_ALIGNMENT);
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
        left.add(titleLab);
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
        JLabel tip = U.label("播放器支持本地音视频 / 网络串流 / 字幕歌词", 11, U.SUB);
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
            case "player": return "播放器";
            case "search": return "搜索";
            case "weekly": return "每周必看";
            case "precious": return "入站必刷";
            case "bangumiidx": return "番剧索引";
            case "articlerank": return "专栏榜";
            case "manga": return "漫画";
            case "show": return "会员购";
            case "topics": return "话题广场";
            case "later": return "稍后再看";
            case "bangumi": return "追番";
            case "follow": return "关注";
            case "fans": return "粉丝";
            case "tags": return "关注分组";
            case "space": return "我的空间";
            case "message": return "消息";
            case "black": return "黑名单";
            case "medals": return "勋章";
            case "coin": return "硬币记录";
            case "exp": return "经验记录";
            case "loginlog": return "登录记录";
            case "vip": return "大会员";
            case "livefollow": return "关注直播";
            case "livearea": return "直播分区";
            default: return "首页推荐";
        }
    }

    void show(String key) {
        nav = key;
        titleLab.setText(navTitle());
        for (JButton b : navs) {
            boolean on = key.equals(navKeys.get(b));
            U.fill(b, on ? new Color(0x33, 0x22, 0x2B) : new Color(0x18, 0x18, 0x1E));
            b.setForeground(on ? U.ACCENT : U.TEXT);
        }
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
            case "weekly": setContent(ExplorePages.weekly(this)); break;
            case "precious": setContent(ExplorePages.precious(this)); break;
            case "later": setContent(ExplorePages.watchLater(this)); break;
            case "bangumiidx": setContent(ExplorePages.bangumiIndex(this)); break;
            case "articlerank": setContent(ExplorePages.articles(this)); break;
            case "manga": setContent(ExplorePages.manga(this)); break;
            case "show": setContent(ExplorePages.shows(this)); break;
            case "topics": setContent(ExplorePages.topics(this)); break;
            case "bangumi": setContent(ExplorePages.bangumiHome(this)); break;
            case "follow": setContent(ExplorePages.followings(this)); break;
            case "fans": setContent(ExplorePages.fans(this)); break;
            case "tags": setContent(ExplorePages.followTags(this)); break;
            case "space": openSelf(); break;
            case "message": setContent(ExplorePages.messages(this)); break;
            case "black": setContent(ExplorePages.blackList(this)); break;
            case "medals": setContent(ExplorePages.medals(this)); break;
            case "coin": setContent(ExplorePages.coinLog(this)); break;
            case "exp": setContent(ExplorePages.expLog(this)); break;
            case "loginlog": setContent(ExplorePages.loginRecords(this)); break;
            case "vip": setContent(ExplorePages.vip(this)); break;
            case "livefollow": setContent(ExplorePages.followLive(this)); break;
            case "livearea": setContent(ExplorePages.liveAreas(this)); break;
            case "player":
                PlayerWindow w = PlayerWindow.instance();
                PlayerWindow.open(this, null);
                setStatus("播放器已打开：打开文件 / 打开串流 / 拖入文件即可播放");
                break;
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

    /** 追番 / 追剧 / 追国创：先选类型，再列自己的收藏。 */
    private void chooseBangumi() {
        String[] names = {"追番（动画）", "追剧（影视）", "国创", "纪录片", "综艺"};
        int[] types = {1, 2, 4, 3, 7};
        String s = (String) JOptionPane.showInputDialog(this, "选类型", "追番",
                JOptionPane.PLAIN_MESSAGE, null, names, names[0]);
        if (s == null) return;
        int idx = 0;
        for (int i = 0; i < names.length; i++) if (names[i].equals(s)) idx = i;
        setContent(ExplorePages.myBangumi(this, types[idx], names[idx]));
    }

    private void openSelf() {
        U.bg(() -> {
            Models.User u = null;
            try {
                u = BiliApi.nav();
            } catch (Throwable ignored) {
            }
            final Models.User got = u;
            U.now(() -> {
                if (got == null || !got.login) {
                    setStatus("先登录才能看自己的空间");
                    return;
                }
                setContent(ExplorePages.space(this, got.mid, got.name));
            });
        });
    }

    void openSpace(long mid, String name) {
        if (mid <= 0) {
            setStatus("这条没有 UID，打不开空间");
            return;
        }
        setContent(ExplorePages.space(this, mid, name));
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
