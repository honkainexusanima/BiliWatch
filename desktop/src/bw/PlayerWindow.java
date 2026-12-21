package bw;

import com.bili.watch.Prefs;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * BiliWatch 播放器：本地音视频、网络串流、B 站视频统一在这里播。
 * 画面由 mpv 渲染，这个窗口负责列表、进度、字幕/歌词、倍速、系统控件与各种入口。
 */
final class PlayerWindow extends JFrame implements SysMedia.Hooks {
    private static PlayerWindow instance;

    private final Shell shell;
    private final List<MediaTrack> playlist = new ArrayList<>();
    private int index = -1;

    private Lyrics lyrics;
    private File lyricSource;
    private File pendingLocalVideo;

    private final JLabel titleLab = U.bold("未在播放", 18, U.TEXT);
    private final JLabel subLab = U.label("打开文件、网络串流，或在 B 站页面点播放", 12, U.SUB);
    private final JLabel timeLab = U.label("00:00 / 00:00", 12, U.SUB);
    private final JLabel stateLab = U.label("", 11, U.SUB);
    private final JLabel sysLab = U.label("", 11, U.SUB);
    private final JLabel coverLab = new JLabel();
    private final JLabel engineLab = U.label("", 11, U.SUB);
    private final JLabel countLab = U.label("0 项", 11, U.SUB);
    private final SeekBar seek = new SeekBar();
    private final SeekBar volume = new SeekBar();
    private final JButton playBtn = U.accent("播放");
    private final JCheckBox topBox = check("置顶");
    private final JCheckBox subBox = check("字幕");
    private final JComboBox<String> speed = new JComboBox<>(new String[]{"0.5×", "0.75×", "1×", "1.25×", "1.5×", "1.75×", "2×", "2.5×", "3×"});
    private final LyricsPane lyricPane = new LyricsPane();
    private final DefaultListModel<MediaTrack> model = new DefaultListModel<>();
    private final JList<MediaTrack> list = new JList<>(model);
    private final JPanel playPane = new JPanel(new BorderLayout());
    private final JButton foldBtn = U.flat("»");
    private final JComboBox<String> plBox = new JComboBox<>();
    private final JButton miniBtn = U.flat("小窗");
    private String plName = Playlists.currentName();
    private MiniPlayer mini;
    private boolean switching;
    private boolean listCollapsed = Prefs.getInt("pl_collapsed", 0) == 1;
    private long draggingSeek = -1;

    static synchronized void open(Shell shell, MediaTrack track) {
        if (instance == null || !instance.isDisplayable()) {
            instance = new PlayerWindow(shell);
            instance.setVisible(true);
        } else if (shell != null) {
            instance.shellRef(shell);
        }
        instance.toFront();
        instance.setState(JFrame.NORMAL);
        if (track != null) instance.add(track, true);
    }

    static synchronized PlayerWindow instance() {
        return instance;
    }

    private static JCheckBox check(String text) {
        JCheckBox c = new JCheckBox(text);
        c.setOpaque(false);
        c.setForeground(U.TEXT);
        c.setFont(U.F);
        c.setFocusPainted(false);
        return c;
    }

    PlayerWindow(Shell shell) {
        super("BiliWatch 播放器");
        this.shell = shell;
        setDefaultCloseOperation(HIDE_ON_CLOSE);
        setMinimumSize(new Dimension(880, 620));
        java.awt.Rectangle saved = U.bounds("pl_window");
        if (saved != null) {
            setBounds(saved);
        } else {
            setSize(1100, 760);
            setLocationRelativeTo(null);
        }
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosing(java.awt.event.WindowEvent e) {
                U.saveBounds("pl_window", PlayerWindow.this);
            }
        });
        setBackground(U.BG);
        getContentPane().setBackground(U.BG);
        setLayout(new BorderLayout());

        setJMenuBar(menus());
        add(header(), BorderLayout.NORTH);
        add(center(), BorderLayout.CENTER);
        add(controls(), BorderLayout.SOUTH);

        getRootPane().setTransferHandler(new DropHandler());
        bindKeys();
        loadPlaylist();
        Mpv.addListener(this::onState);
        refreshPlBoxes();
        Mpv.ensureStarted();
        refreshEngine();
        applyCollapse();
        if (SysMedia.mprisSupported()) {
            SysMedia.attach(this);
        }
        sysLab.setText(SysMedia.statusText());
    }

    private void shellRef(Shell s) {
    }

    // ------------------------------------------------------------- 顶部

    private JComponent header() {
        JPanel bar = new JPanel(new BorderLayout(10, 0));
        bar.setBackground(new Color(0x10, 0x10, 0x13));
        bar.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 10));

        JPanel info = U.col();
        info.add(titleLab);
        info.add(Box.createVerticalStrut(3));
        info.add(subLab);
        bar.add(info, BorderLayout.CENTER);

        JPanel actions = U.row();
        JButton openFile = U.button("打开文件");
        openFile.addActionListener(e -> chooseFiles());
        JButton openUrl = U.accent("打开串流");
        openUrl.addActionListener(e -> askStream());
        JButton copy = U.button("复制链接");
        copy.addActionListener(e -> copyLink());
        JButton subs = U.button("字幕/歌词");
        subs.addActionListener(e -> chooseSubtitle());
        actions.add(openFile);
        actions.add(openUrl);
        actions.add(copy);
        actions.add(subs);
        actions.add(miniBtn);
        miniBtn.setToolTipText("切换到置顶小窗播放");
        miniBtn.addActionListener(e -> toggleMini());
        actions.add(foldBtn);
        foldBtn.setToolTipText("折叠 / 展开右侧播放列表");
        foldBtn.addActionListener(e -> {
            listCollapsed = !listCollapsed;
            Prefs.setInt("pl_collapsed", listCollapsed ? 1 : 0);
            applyCollapse();
        });
        bar.add(actions, BorderLayout.EAST);
        return bar;
    }

    private void applyCollapse() {
        foldBtn.setText(listCollapsed ? "展开列表" : "折叠列表");
        playPane.setVisible(!listCollapsed);
        revalidate();
        repaint();
    }

    // ------------------------------------------------------------- 中间

    private JComponent center() {
        JPanel wrap = new JPanel(new BorderLayout(10, 0));
        wrap.setBackground(U.BG);
        wrap.setBorder(BorderFactory.createEmptyBorder(10, 14, 6, 10));

        JPanel now = U.card();
        now.setLayout(new BorderLayout(0, 8));
        JPanel head = U.row();
        coverLab.setPreferredSize(new Dimension(64, 64));
        coverLab.setIcon(U.placeholder(64, 64, 14));
        head.add(coverLab);
        head.add(Box.createHorizontalStrut(10));
        JPanel meta = U.col();
        meta.add(U.label("正在播放", 11, U.SUB));
        meta.add(Box.createVerticalStrut(2));
        meta.add(stateLab);
        head.add(meta);
        head.add(U.spacer());
        JButton shot = U.flat("截图");
        shot.addActionListener(e -> shot());
        JButton full = U.flat("全屏画面");
        full.addActionListener(e -> Mpv.fullscreen(true));
        JButton focus = U.flat("显示画面");
        focus.addActionListener(e -> Mpv.focusWindow());
        head.add(shot);
        head.add(full);
        head.add(focus);
        now.add(head, BorderLayout.NORTH);

        lyricPane.setPreferredSize(new Dimension(400, 260));
        now.add(lyricPane, BorderLayout.CENTER);
        now.add(sysLab, BorderLayout.SOUTH);

        wrap.add(now, BorderLayout.CENTER);
        wrap.add(playPane, BorderLayout.EAST);
        buildPlayPane();
        return wrap;
    }

    private void buildPlayPane() {
        playPane.setPreferredSize(new Dimension(300, 0));
        playPane.setBackground(U.BG);
        JPanel card = U.card();
        card.setLayout(new BorderLayout(0, 6));

        JPanel top = U.row();
        plBox.setMaximumRowCount(14);
        plBox.setPreferredSize(new Dimension(150, 26));
        plBox.setBackground(U.CARD2);
        plBox.setForeground(U.TEXT);
        plBox.setFont(U.F);
        plBox.addActionListener(e -> {
            Object v = plBox.getSelectedItem();
            if (v != null) switchPlaylist(String.valueOf(v));
        });
        top.add(plBox);
        JButton newPl = U.flat("＋");
        newPl.setToolTipText("新建播放列表");
        newPl.addActionListener(e -> newPlaylist());
        top.add(newPl);
        top.add(U.spacer());
        top.add(countLab);
        card.add(top, BorderLayout.NORTH);

        list.setBackground(U.CARD);
        list.setForeground(U.TEXT);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(new TrackRenderer());
        list.setFixedCellHeight(52);
        list.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int i = list.getSelectedIndex();
                    if (i >= 0) playIndex(i);
                }
            }
        });
        JScrollPane sp = new JScrollPane(list);
        sp.setBorder(null);
        sp.getViewport().setBackground(U.CARD);
        card.add(sp, BorderLayout.CENTER);

        JPanel ops = new JPanel(new GridLayout(2, 3, 6, 6));
        ops.setOpaque(false);
        JButton addFile = U.flat("添加文件");
        addFile.addActionListener(e -> chooseFiles());
        JButton addUrl = U.flat("添加串流");
        addUrl.addActionListener(e -> askStream());
        JButton del = U.flat("移除");
        del.addActionListener(e -> removeSelected());
        JButton up = U.flat("上移");
        up.addActionListener(e -> move(-1));
        JButton down = U.flat("下移");
        down.addActionListener(e -> move(1));
        JButton clear = U.flat("清空");
        clear.addActionListener(e -> {
            playlist.clear();
            model.clear();
            savePlaylist();
            updateCount();
        });
        ops.add(addFile);
        ops.add(addUrl);
        ops.add(del);
        ops.add(up);
        ops.add(down);
        ops.add(clear);
        card.add(ops, BorderLayout.SOUTH);
        playPane.add(card, BorderLayout.CENTER);
        updateCount();
    }

    private void updateCount() {
        countLab.setText(playlist.size() + " 项");
    }

    // ------------------------------------------------------------- 底部控制

    private JComponent controls() {
        JPanel bar = new JPanel(new BorderLayout(0, 4));
        bar.setBackground(new Color(0x10, 0x10, 0x13));
        bar.setBorder(BorderFactory.createEmptyBorder(6, 14, 10, 14));

        JPanel line = U.row();
        seek.setPreferredSize(new Dimension(400, 22));
        seek.onSeek = ms -> Mpv.seekAbs(ms / 1000.0);
        seek.onDrag = ms -> {
            draggingSeek = ms;
            timeLab.setText(fmt(ms) + " / " + fmt(Mpv.state().durMs));
        };
        line.add(seek);
        line.add(Box.createHorizontalStrut(10));
        line.add(timeLab);
        bar.add(line, BorderLayout.NORTH);

        JPanel buttons = U.row();
        JButton prev = U.flat("上一");
        prev.setToolTipText("上一个（P）");
        prev.addActionListener(e -> prevTrack());
        JButton back10 = U.flat("-10s");
        back10.addActionListener(e -> Mpv.seekRel(-10));
        playBtn.setPreferredSize(new Dimension(96, 34));
        playBtn.addActionListener(e -> toggle());
        JButton fwd10 = U.flat("+10s");
        fwd10.addActionListener(e -> Mpv.seekRel(10));
        JButton next = U.flat("下一");
        next.setToolTipText("下一个（N）");
        next.addActionListener(e -> nextTrack());
        buttons.add(prev);
        buttons.add(back10);
        buttons.add(playBtn);
        buttons.add(fwd10);
        buttons.add(next);
        buttons.add(Box.createHorizontalStrut(12));

        JButton mute = U.flat("静音");
        mute.addActionListener(e -> {
            boolean m = Prefs.getInt("media_mute", 0) != 1;
            Prefs.setInt("media_mute", m ? 1 : 0);
            Mpv.mute(m);
        });
        buttons.add(mute);
        volume.setPreferredSize(new Dimension(110, 20));
        volume.max = 130;
        volume.value = Prefs.getInt("media_volume", 100);
        volume.onSeek = v -> {
            int iv = (int) v;
            volume.value = iv;
            Prefs.setInt("media_volume", iv);
            Mpv.setVolume(iv);
        };
        buttons.add(volume);

        int sp100 = Prefs.getInt("media_speed100", 100);
        speed.setSelectedItem(trim(sp100 / 100.0) + "×");
        speed.addActionListener(e -> {
            String s = String.valueOf(speed.getSelectedItem()).replace("×", "");
            try {
                double v = Double.parseDouble(s);
                Mpv.setSpeed(v);
                Prefs.setInt("media_speed100", (int) Math.round(v * 100));
            } catch (Throwable ignored) {
            }
        });
        buttons.add(speed);

        JButton loop = U.flat("循环");
        loop.addActionListener(e -> {
            boolean on = Prefs.getInt("media_loop", 0) != 1;
            Prefs.setInt("media_loop", on ? 1 : 0);
            Mpv.loopFile(on ? "inf" : "no");
            loop.setText(on ? "循环中" : "循环");
        });
        buttons.add(loop);

        subBox.setSelected(Prefs.getInt("media_sub", 1) == 1);
        subBox.addActionListener(e -> {
            Mpv.subVisible(subBox.isSelected());
            Prefs.setInt("media_sub", subBox.isSelected() ? 1 : 0);
        });
        buttons.add(subBox);

        topBox.setSelected(Prefs.getInt("media_ontop", 0) == 1);
        topBox.addActionListener(e -> {
            Mpv.onTop(topBox.isSelected());
            Prefs.setInt("media_ontop", topBox.isSelected() ? 1 : 0);
        });
        buttons.add(topBox);

        buttons.add(U.spacer());
        engineLab.setName("engine");
        buttons.add(engineLab);
        bar.add(buttons, BorderLayout.CENTER);
        return bar;
    }

    private void refreshEngine() {
        String exe = Mpv.findExe();
        engineLab.setText(exe == null ? "引擎：未找到 mpv（点这里看安装方法）"
                : "引擎：mpv · " + new File(exe).getName());
        if (exe == null) {
            engineLab.setForeground(U.GOLD);
            engineLab.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            engineLab.addMouseListener(new MouseAdapter() {
                public void mouseClicked(MouseEvent e) {
                    Player.notice(PlayerWindow.this);
                }
            });
        } else {
            engineLab.setForeground(U.SUB);
        }
    }

    // ------------------------------------------------------------- 菜单

    private JMenuBar menus() {
        JMenuBar bar = new JMenuBar();
        bar.setBackground(new Color(0x10, 0x10, 0x13));
        bar.setBorder(null);

        JMenu file = menu("文件");
        file.add(item("打开文件…", KeyEvent.VK_O, () -> chooseFiles()));
        file.add(item("打开网络串流…", KeyEvent.VK_U, () -> askStream()));
        file.add(item("加载字幕 / 歌词…", KeyEvent.VK_L, () -> chooseSubtitle()));
        file.addSeparator();
        file.add(item("复制当前播放地址", 0, () -> copyLink()));
        file.add(item("复制带 Referer 的播放命令", 0, () -> copyCommand()));
        file.addSeparator();
        file.add(item("关闭播放器窗口", 0, () -> setVisible(false)));

        JMenu play = menu("播放");
        play.add(item("播放 / 暂停", KeyEvent.VK_SPACE, () -> toggle()));
        play.add(item("上一个", KeyEvent.VK_P, () -> prevTrack()));
        play.add(item("下一个", KeyEvent.VK_N, () -> nextTrack()));
        play.addSeparator();
        play.add(item("快退 5 秒", 0, () -> Mpv.seekRel(-5)));
        play.add(item("快进 5 秒", 0, () -> Mpv.seekRel(5)));
        play.add(item("快退 30 秒", 0, () -> Mpv.seekRel(-30)));
        play.add(item("快进 30 秒", 0, () -> Mpv.seekRel(30)));
        play.addSeparator();
        play.add(item("音量 +5", 0, () -> bumpVolume(5)));
        play.add(item("音量 -5", 0, () -> bumpVolume(-5)));
        play.add(item("全屏播放画面", KeyEvent.VK_F, () -> Mpv.fullscreen(true)));

        JMenu sub = menu("字幕");
        sub.add(item("显示 / 隐藏字幕", KeyEvent.VK_M, () -> {
            subBox.setSelected(!subBox.isSelected());
            Mpv.subVisible(subBox.isSelected());
            Prefs.setInt("media_sub", subBox.isSelected() ? 1 : 0);
        }));
        sub.add(item("字幕提前 0.5 秒", 0, () -> Mpv.subDelay(-0.5)));
        sub.add(item("字幕延后 0.5 秒", 0, () -> Mpv.subDelay(0.5)));
        sub.addSeparator();
        sub.add(item("字幕字号 +4", 0, () -> bumpSubSize(4)));
        sub.add(item("字幕字号 -4", 0, () -> bumpSubSize(-4)));
        sub.addSeparator();
        sub.add(item("加载字幕 / 歌词文件…", 0, () -> chooseSubtitle()));

        JMenu lists = menu("列表");
        lists.add(item("新建播放列表…", 0, this::newPlaylist));
        lists.add(item("重命名当前列表…", 0, this::renamePlaylist));
        lists.add(item("删除当前列表", 0, this::deletePlaylist));
        lists.addSeparator();
        JMenu addTo = menu("把当前播放加入…");
        addTo.addMenuListener(new javax.swing.event.MenuListener() {
            public void menuSelected(javax.swing.event.MenuEvent e) {
                addTo.removeAll();
                for (String n : Playlists.names()) {
                    JMenuItem it = new JMenuItem(n);
                    it.setForeground(U.TEXT);
                    it.setBackground(U.CARD);
                    it.setFont(U.F);
                    it.setEnabled(!n.equals(plName));
                    it.addActionListener(a -> addCurrentTo(n));
                    addTo.add(it);
                }
                if (addTo.getItemCount() == 0) addTo.setEnabled(false);
            }

            public void menuDeselected(javax.swing.event.MenuEvent e) {
            }

            public void menuCanceled(javax.swing.event.MenuEvent e) {
            }
        });
        lists.add(addTo);
        lists.addSeparator();
        lists.add(item("小窗播放 / 返回大窗", 0, this::toggleMini));

        JMenu media = menu("媒体");
        media.add(item("收音机", 0, () -> setStatus(MediaWeb.open("radio"))));
        media.add(item("电视直播", 0, () -> setStatus(MediaWeb.open("tv"))));
        media.add(item("在线音乐", 0, () -> setStatus(MediaWeb.open("music"))));
        media.addSeparator();
        media.add(item("媒体中心（三合一）", 0, () -> setStatus(MediaWeb.open(""))));

        JMenu tools = menu("工具");
        tools.add(item("系统媒体控件开关", 0, () -> toggleSystem()));
        tools.add(item("注册为系统播放器 / 打开方式", 0, () -> registerPlayer()));
        tools.add(item("取消注册", 0, () -> {
            String msg = SysMedia.unregisterPlayer();
            setStatus(msg);
        }));
        tools.addSeparator();
        tools.add(item("打开截图目录", 0, () -> openDir(new File(Main.dataDir(), "shots"))));
        tools.add(item("打开 mpv 日志", 0, () -> openDir(Main.dataDir())));

        JMenu help = menu("帮助");
        help.add(item("快捷键说明", 0, () -> JOptionPane.showMessageDialog(this,
                "空格 播放/暂停　← → 快退/快进 5 秒\nShift+← → 30 秒　↑ ↓ 音量\n"
                        + "P / N 上一个 / 下一个　M 字幕开关\nF 全屏　S 截图　Ctrl+O 打开文件　Ctrl+U 打开串流\n"
                        + "把文件或链接直接拖进窗口也能播。", "快捷键", JOptionPane.INFORMATION_MESSAGE)));
        help.add(item("播放器说明", 0, () -> JOptionPane.showMessageDialog(this,
                "画面由 mpv 渲染（BiliWatch 只负责控制与列表，包体积不变）。\n"
                        + "支持：本地 mp4/mkv/avi/mov/flv/ts、mp3/flac/wav/m4a/ogg/opus，\n"
                        + "网络 http/https 直链、m3u8(HLS)、mpd(DASH)、rtsp、rtmp。\n"
                        + "字幕：srt / ass / ssa / vtt / lrc（LRC 自动转成画面字幕）。",
                "播放器", JOptionPane.INFORMATION_MESSAGE)));

        bar.add(file);
        bar.add(play);
        bar.add(sub);
        bar.add(lists);
        bar.add(media);
        bar.add(tools);
        bar.add(help);
        return bar;
    }

    private JMenu menu(String name) {
        JMenu m = new JMenu(name);
        m.setForeground(U.TEXT);
        m.setFont(U.F);
        return m;
    }

    private JMenuItem item(String name, int key, Runnable r) {
        JMenuItem it = new JMenuItem(name);
        it.setForeground(U.TEXT);
        it.setBackground(U.CARD);
        it.setFont(U.F);
        if (key != 0) it.setAccelerator(KeyStroke.getKeyStroke(key,
                java.awt.Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()));
        it.addActionListener(e -> r.run());
        return it;
    }

    private void bindKeys() {
        JComponent root = getRootPane();
        int none = 0;
        bind(root, KeyEvent.VK_SPACE, none, () -> toggle());
        bind(root, KeyEvent.VK_LEFT, none, () -> Mpv.seekRel(-5));
        bind(root, KeyEvent.VK_RIGHT, none, () -> Mpv.seekRel(5));
        bind(root, KeyEvent.VK_LEFT, InputEvent.SHIFT_DOWN_MASK, () -> Mpv.seekRel(-30));
        bind(root, KeyEvent.VK_RIGHT, InputEvent.SHIFT_DOWN_MASK, () -> Mpv.seekRel(30));
        bind(root, KeyEvent.VK_UP, none, () -> bumpVolume(5));
        bind(root, KeyEvent.VK_DOWN, none, () -> bumpVolume(-5));
        bind(root, KeyEvent.VK_P, none, this::prevTrack);
        bind(root, KeyEvent.VK_N, none, this::nextTrack);
        bind(root, KeyEvent.VK_F, none, () -> Mpv.fullscreen(true));
        bind(root, KeyEvent.VK_S, none, this::shot);
        bind(root, KeyEvent.VK_M, none, () -> {
            subBox.setSelected(!subBox.isSelected());
            Mpv.subVisible(subBox.isSelected());
        });
    }

    private void bind(JComponent c, int key, int mods, Runnable r) {
        String name = "k" + key + mods + System.nanoTime();
        c.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(javax.swing.KeyStroke.getKeyStroke(key, mods), name);
        c.getActionMap().put(name, new javax.swing.AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                r.run();
            }
        });
    }

    // ------------------------------------------------------------- 播放控制

    void add(MediaTrack t, boolean playNow) {
        for (int i = 0; i < playlist.size(); i++) {
            if (playlist.get(i).url.equals(t.url)) {
                if (playNow) playIndex(i);
                else list.setSelectedIndex(i);
                return;
            }
        }
        playlist.add(t);
        model.addElement(t);
        updateCount();
        savePlaylist();
        if (playNow) playIndex(playlist.size() - 1);
        else if (index < 0) updatePlayBtn(false);
    }

    void openLocal(File f) {
        add(MediaTrack.local(f), true);
    }

    void openUrl(String url) {
        add(MediaTrack.stream(url, url), true);
    }

    private void playIndex(int i) {
        if (i < 0 || i >= playlist.size()) return;
        index = i;
        MediaTrack t = playlist.get(i);
        if (!Mpv.ensureStarted()) {
            Player.notice(this);
            return;
        }
        Mpv.title(t.title);
        Mpv.load(t.url);
        titleLab.setText(t.title);
        subLab.setText(t.subtitle());
        list.setSelectedIndex(i);
        list.ensureIndexIsVisible(i);
        setStatus("正在播放：" + t.title);
        lyrics = null;
        lyricSource = null;
        lyricPane.setLyrics(null);
        autoSubtitle(t);
        Mpv.seekAbs(0);
        if (t.cover != null && !t.cover.isEmpty()) {
            coverLab.setIcon(U.cover(t.cover, 64, 64, 14).getIcon());
        } else {
            coverLab.setIcon(U.placeholder(64, 64, 14));
        }
        Mpv.setVolume(Prefs.getInt("media_volume", 100));
    }

    private void autoSubtitle(MediaTrack t) {
        if (!t.isLocal()) return;
        File f = new File(t.localPath);
        String base = f.getName();
        int dot = base.lastIndexOf('.');
        if (dot > 0) base = base.substring(0, dot);
        for (String ext : new String[]{".srt", ".ass", ".ssa", ".vtt", ".lrc"}) {
            File cand = new File(f.getParentFile(), base + ext);
            if (cand.isFile()) {
                loadSubtitle(cand, true);
                return;
            }
        }
    }

    void loadSubtitle(File f, boolean fromAuto) {
        try {
            Lyrics ly = Lyrics.parse(f);
            lyrics = ly;
            lyricSource = f;
            lyricPane.setLyrics(ly);
            if (f.getName().toLowerCase().endsWith(".lrc")) {
                File srt = new File(Main.dataDir(), "lrc-sub.srt");
                String path = ly.toSrt(srt);
                if (path != null) Mpv.addSub(path);
            } else if (f.getName().toLowerCase().matches(".*\\.(srt|ass|ssa|vtt)$")) {
                Mpv.addSub(f.getAbsolutePath());
            }
            setStatus((fromAuto ? "已自动加载字幕：" : "已加载字幕：") + f.getName());
        } catch (Throwable t) {
            setStatus("字幕读取失败：" + t.getMessage());
        }
    }

    private void chooseSubtitle() {
        JFileChooser fc = new JFileChooser();
        fc.setFileFilter(new FileNameExtensionFilter("字幕 / 歌词 (*.srt,*.ass,*.ssa,*.vtt,*.lrc,*.txt)",
                "srt", "ass", "ssa", "vtt", "lrc", "txt"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        loadSubtitle(fc.getSelectedFile(), false);
    }

    private void chooseFiles() {
        JFileChooser fc = new JFileChooser();
        fc.setMultiSelectionEnabled(true);
        fc.setFileFilter(new FileNameExtensionFilter("音视频 (*.mp4,*.mkv,*.avi,*.mov,*.flv,*.ts,*.mp3,*.flac,*.wav,*.m4a,*.ogg)",
                "mp4", "mkv", "avi", "mov", "flv", "ts", "m4v", "webm", "wmv",
                "mp3", "flac", "wav", "m4a", "aac", "ogg", "opus", "ape"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File[] fs = fc.getSelectedFiles();
        for (int i = 0; i < fs.length; i++) add(MediaTrack.local(fs[i]), i == 0);
    }

    private void askStream() {
        String last = Prefs.get("last_stream", "");
        String url = (String) JOptionPane.showInputDialog(this,
                "粘贴 http/https 直链、m3u8 / mpd 播放列表、rtsp 或 rtmp 地址：",
                "播放网络串流", JOptionPane.PLAIN_MESSAGE, null, null, last);
        if (url == null) return;
        url = url.trim();
        if (url.isEmpty()) return;
        Prefs.set("last_stream", url);
        openUrl(url);
    }

    /** 主窗口 ↔ 置顶小窗。 */
    void toggleMini() {
        if (mini == null) mini = new MiniPlayer(this);
        if (mini.isVisible()) {
            mini.setVisible(false);
            setVisible(true);
            toFront();
            setState(JFrame.NORMAL);
            return;
        }
        mini.setVisible(true);
        mini.toFront();
        setVisible(false);
    }

    void toggle() {
        if (!Mpv.running()) {
            if (index >= 0) playIndex(index);
            else chooseFiles();
            return;
        }
        Mpv.toggle();
    }

    void nextTrack() {
        if (playlist.isEmpty()) return;
        playIndex((index + 1) % playlist.size());
    }

    void prevTrack() {
        if (playlist.isEmpty()) return;
        playIndex(index <= 0 ? playlist.size() - 1 : index - 1);
    }

    private void bumpVolume(int delta) {
        int v = Math.max(0, Math.min(130, Prefs.getInt("media_volume", 100) + delta));
        Prefs.setInt("media_volume", v);
        volume.value = v;
        volume.repaint();
        Mpv.setVolume(v);
        setStatus("音量 " + v + "%");
    }

    private void bumpSubSize(int delta) {
        int s = Math.max(20, Math.min(90, Prefs.getInt("sub_size", 46) + delta));
        Prefs.setInt("sub_size", s);
        setStatus("字幕字号 " + s + "（mpv 画面里生效，下次播放应用）");
    }

    private void shot() {
        File dir = new File(Main.dataDir(), "shots");
        dir.mkdirs();
        File out = new File(dir, "shot-" + System.currentTimeMillis() + ".png");
        Mpv.screenshot(out.getAbsolutePath());
        setStatus("已截图：" + out.getAbsolutePath());
    }

    private void copyLink() {
        MediaTrack t = current();
        if (t == null) {
            setStatus("没有正在播放的条目");
            return;
        }
        SysMedia.copy(t.url);
        setStatus("播放地址已复制（" + t.kindText() + "，"
                + (t.url.length() > 60 ? t.url.substring(0, 60) + "…" : t.url) + "）");
    }

    private void copyCommand() {
        MediaTrack t = current();
        if (t == null) {
            setStatus("没有正在播放的条目");
            return;
        }
        String cmd = "mpv --http-header-fields=\"Referer: " + (t.referer.isEmpty() ? "https://www.bilibili.com/"
                : t.referer) + ",User-Agent: " + com.bili.watch.Net.ua() + "\" \"" + t.url + "\"";
        SysMedia.copy(cmd);
        setStatus("已复制可直接在终端运行的 mpv 命令");
    }

    private MediaTrack current() {
        if (index >= 0 && index < playlist.size()) return playlist.get(index);
        return null;
    }

    private void removeSelected() {
        int i = list.getSelectedIndex();
        if (i < 0 || i >= playlist.size()) return;
        playlist.remove(i);
        model.remove(i);
        updateCount();
        if (i == index) {
            index = -1;
            Mpv.stopAll();
            Mpv.ensureStarted();
        } else if (i < index) {
            index--;
        }
        savePlaylist();
        setStatus("已从列表移除");
    }

    private void move(int dir) {
        int i = list.getSelectedIndex();
        int j = i + dir;
        if (i < 0 || j < 0 || j >= playlist.size()) return;
        MediaTrack a = playlist.get(i);
        playlist.set(i, playlist.get(j));
        playlist.set(j, a);
        MediaTrack cur = current();
        model.set(i, playlist.get(i));
        model.set(j, playlist.get(j));
        list.setSelectedIndex(j);
        index = playlist.indexOf(cur);
        savePlaylist();
    }

    private void toggleSystem() {
        if (SysMedia.attached()) {
            SysMedia.detach();
            sysLab.setText("系统控件已断开");
            setStatus("系统媒体控件已断开");
        } else {
            boolean ok = SysMedia.attach(this);
            sysLab.setText(SysMedia.statusText());
            setStatus(ok ? "系统媒体控件已接入，媒体键 / 桌面媒体面板可控制" : SysMedia.statusText());
        }
    }

    private void registerPlayer() {
        String msg = SysMedia.registerAsPlayer();
        setStatus(msg);
        JOptionPane.showMessageDialog(this, msg, "系统播放器", JOptionPane.INFORMATION_MESSAGE);
    }

    private void openDir(File d) {
        try {
            d.mkdirs();
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(d);
        } catch (Throwable ignored) {
        }
    }

    void setStatus(String s) {
        stateLab.setText(s);
        if (shell != null) shell.setStatus(s);
        else if (sysLab != null) sysLab.setText(s);
    }

    private void updatePlayBtn(boolean playing) {
        playBtn.setText(playing ? "暂停" : "播放");
    }

    // ------------------------------------------------------------- 状态刷新

    private void onState(Mpv.State s) {
        if (s.title != null && !s.title.isEmpty() && index >= 0) {
            MediaTrack t = current();
            if (t != null && (t.title == null || t.title.isEmpty())) titleLab.setText(s.title);
        }
        if (draggingSeek < 0) {
            seek.max = Math.max(1, s.durMs);
            seek.value = s.posMs;
            seek.repaint();
            timeLab.setText(fmt(s.posMs) + " / " + fmt(s.durMs) + (s.speed != 1 ? "　" + trim(s.speed) + "×" : ""));
        }
        updatePlayBtn(!s.pause && !s.idle);
        if (s.durMs > 0) {
            MediaTrack t = current();
            if (t != null) t.durationMs = s.durMs;
        }
        lyricPane.tick(s.posMs);
        if (s.eof && index >= 0 && Prefs.getInt("media_loop", 0) != 1 && playlist.size() > 1) {
            nextTrack();
        }
        if (SysMedia.attached()) {
            MediaTrack t = current();
            SysMedia.push(t == null ? "BiliWatch" : t.title,
                    t == null ? "" : (t.author.isEmpty() ? "BiliWatch" : t.author),
                    s.idle ? "Stopped" : (s.pause ? "Paused" : "Playing"),
                    s.posMs, s.durMs,
                    Math.max(0, Math.min(1, s.volume / 100.0)),
                    index + 1 < playlist.size(), index > 0);
        }
    }

    static String fmt(long ms) {
        if (ms < 0) ms = 0;
        long total = ms / 1000;
        long h = total / 3600, m = (total % 3600) / 60, s = total % 60;
        return h > 0 ? String.format("%d:%02d:%02d", h, m, s) : String.format("%02d:%02d", m, s);
    }

    private static String trim(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.format("%.2f", d).replaceAll("0+$", "");
    }

    // ------------------------------------------------------------- MPRIS 回调

    public void onPlay() {
        Mpv.play();
    }

    public void onPause() {
        Mpv.pause();
    }

    public void onPlayPause() {
        Mpv.toggle();
    }

    public void onStop() {
        Mpv.pause();
        Mpv.seekAbs(0);
    }

    public void onNext() {
        nextTrack();
    }

    public void onPrev() {
        prevTrack();
    }

    public void onSeek(long relMicros) {
        Mpv.seekRel(relMicros / 1_000_000.0);
    }

    public void onSetPos(long absMicros) {
        Mpv.seekAbs(absMicros / 1_000_000.0);
    }

    public void onRaise() {
        setVisible(true);
        toFront();
        setState(JFrame.NORMAL);
        requestFocus();
    }

    public void onOpen(String uri) {
        if (uri.startsWith("file://")) openLocal(new File(java.net.URI.create(uri)));
        else openUrl(uri);
    }

    // ------------------------------------------------------------- 播放列表（多个命名列表）

    private void savePlaylist() {
        Playlists.save(plName, playlist);
    }

    private void loadPlaylist() {
        playlist.clear();
        model.clear();
        playlist.addAll(Playlists.load(plName));
        for (MediaTrack t : playlist) model.addElement(t);
        updateCount();
        if (!playlist.isEmpty()) setStatus("已载入「" + plName + "」" + playlist.size() + " 项");
    }

    /** 切换列表：先存当前，再载入目标。 */
    void switchPlaylist(String name) {
        if (name == null || name.equals(plName) || switching) return;
        switching = true;
        try {
            savePlaylist();
            plName = name;
            Playlists.setCurrent(name);
            loadPlaylist();
            refreshPlBoxes();
            setStatus("已切换到播放列表「" + name + "」");
        } finally {
            switching = false;
        }
    }

    private void refreshPlBoxes() {
        switching = true;
        try {
            Object keep = plBox.getSelectedItem();
            plBox.removeAllItems();
            for (String n : Playlists.names()) plBox.addItem(n);
            plBox.setSelectedItem(plName);
            if (plBox.getSelectedItem() == null && keep != null) plBox.setSelectedItem(keep);
        } finally {
            switching = false;
        }
    }

    void newPlaylist() {
        String n = JOptionPane.showInputDialog(this, "新播放列表名称：", "新建播放列表",
                JOptionPane.PLAIN_MESSAGE);
        if (n == null) return;
        n = n.trim();
        if (n.isEmpty()) return;
        if (!Playlists.create(n)) {
            setStatus("列表「" + n + "」已存在或名称不可用");
            return;
        }
        refreshPlBoxes();
        switchPlaylist(n);
    }

    void renamePlaylist() {
        String n = JOptionPane.showInputDialog(this, "把「" + plName + "」改名为：", plName);
        if (n == null) return;
        n = n.trim();
        if (n.isEmpty() || n.equals(plName)) return;
        if (!Playlists.rename(plName, n)) {
            setStatus("改名失败：目标名称已存在或不可用");
            return;
        }
        plName = n;
        Playlists.setCurrent(n);
        refreshPlBoxes();
        setStatus("已改名为「" + n + "」");
    }

    void deletePlaylist() {
        if (Playlists.DEFAULT.equals(plName)) {
            setStatus("「默认」列表不能删除");
            return;
        }
        if (JOptionPane.showConfirmDialog(this, "删除播放列表「" + plName + "」？", "删除",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        Playlists.delete(plName);
        plName = Playlists.DEFAULT;
        Playlists.setCurrent(plName);
        refreshPlBoxes();
        loadPlaylist();
        setStatus("已删除，回到「默认」");
    }

    /** 把当前播放项加入另一个列表。 */
    void addCurrentTo(String target) {
        if (target == null || target.isEmpty()) return;
        MediaTrack cur = current();
        if (cur == null) {
            setStatus("当前没有在播放的条目");
            return;
        }
        List<MediaTrack> items = Playlists.load(target);
        for (MediaTrack t : items) {
            if (t.url.equals(cur.url)) {
                setStatus("「" + target + "」里已有这一条");
                return;
            }
        }
        items.add(cur);
        Playlists.save(target, items);
        setStatus("已加入「" + target + "」（共 " + items.size() + " 项）");
    }

    // ------------------------------------------------------------- 组件

    /** 深色进度条 / 音量条：单击跳转，拖动跟随。 */
    static final class SeekBar extends JComponent {
        long value;
        long max = 1000;
        java.util.function.LongConsumer onSeek;
        java.util.function.LongConsumer onDrag;

        SeekBar() {
            setOpaque(false);
            setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            MouseAdapter m = new MouseAdapter() {
                boolean press;

                public void mousePressed(MouseEvent e) {
                    press = true;
                    update(e);
                }

                public void mouseDragged(MouseEvent e) {
                    update(e);
                }

                public void mouseReleased(MouseEvent e) {
                    press = false;
                    long v = valueAt(e.getX());
                    if (onSeek != null) onSeek.accept(v);
                    if (onDrag != null) onDrag.accept(-1);
                }

                private void update(MouseEvent e) {
                    long v = valueAt(e.getX());
                    value = v;
                    repaint();
                    if (onDrag != null) onDrag.accept(v);
                }
            };
            addMouseListener(m);
            addMouseMotionListener(m);
        }

        private long valueAt(int x) {
            int w = Math.max(1, getWidth());
            return Math.max(0, Math.min(max, (long) (max * (x / (double) w))));
        }

        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            int bh = 6;
            int y = (h - bh) / 2;
            g.setColor(new Color(0x33, 0x33, 0x3B));
            g.fillRoundRect(0, y, w, bh, bh, bh);
            double f = max <= 0 ? 0 : Math.min(1, value / (double) max);
            g.setColor(U.ACCENT);
            g.fillRoundRect(0, y, (int) (w * f), bh, bh, bh);
            int kx = (int) (w * f);
            g.setColor(Color.WHITE);
            g.fillOval(Math.max(0, kx - 5), h / 2 - 5, 10, 10);
        }
    }

    /** 歌词 / 字幕面板：中间高亮当前行，上下淡显。 */
    static final class LyricsPane extends JComponent {
        private Lyrics lyrics;
        private int idx = -1;

        LyricsPane() {
            setOpaque(false);
        }

        void setLyrics(Lyrics l) {
            lyrics = l;
            idx = -1;
            repaint();
        }

        void tick(long posMs) {
            if (lyrics == null) return;
            int i = lyrics.indexAt(posMs);
            if (i != idx) {
                idx = i;
                repaint();
            }
        }

        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            if (lyrics == null || lyrics.lines.isEmpty()) {
                g.setFont(U.F.deriveFont(Font.PLAIN, 13f));
                g.setColor(U.SUB);
                String tip = "没有字幕 / 歌词：把 .srt .ass .vtt .lrc 拖进窗口，或用「字幕/歌词」按钮加载";
                g.drawString(tip, 4, h / 2);
                return;
            }
            int cur = idx;
            if (cur < 0) cur = 0;
            int lineH = Math.max(26, h / 5);
            int centerY = h / 2;
            for (int off = -2; off <= 2; off++) {
                int i = cur + off;
                if (i < 0 || i >= lyrics.lines.size()) continue;
                String text = lyrics.lines.get(i).text;
                boolean on = off == 0;
                g.setFont(U.F.deriveFont(on ? Font.BOLD : Font.PLAIN, on ? 19f : 14f));
                g.setColor(on ? U.TEXT : (Math.abs(off) == 1 ? U.SUB : new Color(0x6A, 0x6A, 0x76)));
                int tw = g.getFontMetrics().stringWidth(text);
                int x = Math.max(6, (w - tw) / 2);
                int y = centerY + off * lineH;
                g.drawString(text, x, y);
            }
            g.setFont(U.F.deriveFont(11f));
            g.setColor(new Color(0x77, 0x77, 0x84));
            g.drawString(lyrics.kind + (lyrics.timed() ? " · 已同步" : " · 无时间轴"), 6, h - 8);
        }
    }

    private final class TrackRenderer extends JPanel implements javax.swing.ListCellRenderer<MediaTrack> {
        private final JLabel t = U.label("", 13, U.TEXT);
        private final JLabel s = U.label("", 11, U.SUB);

        TrackRenderer() {
            setLayout(new BorderLayout(0, 2));
            setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
            add(t, BorderLayout.NORTH);
            add(s, BorderLayout.CENTER);
        }

        public Component getListCellRendererComponent(JList<? extends MediaTrack> l, MediaTrack v,
                                                      int i, boolean sel, boolean focus) {
            t.setText(U.ellipsis(v.title, 30));
            s.setText(U.ellipsis(v.subtitle(), 34));
            setBackground(sel ? new Color(0x33, 0x22, 0x2B) : U.CARD);
            t.setForeground(sel ? U.ACCENT : U.TEXT);
            return this;
        }
    }

    /** 拖入文件 / 链接即可播放。 */
    private final class DropHandler extends javax.swing.TransferHandler {
        public boolean canImport(TransferSupport s) {
            return s.isDataFlavorSupported(DataFlavor.javaFileListFlavor)
                    || s.isDataFlavorSupported(DataFlavor.stringFlavor);
        }

        public boolean importData(TransferSupport s) {
            try {
                if (s.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                    @SuppressWarnings("unchecked")
                    List<File> fs = (List<File>) s.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
                    for (int i = 0; i < fs.size(); i++) {
                        File f = fs.get(i);
                        String n = f.getName().toLowerCase();
                        if (n.endsWith(".srt") || n.endsWith(".ass") || n.endsWith(".ssa")
                                || n.endsWith(".vtt") || n.endsWith(".lrc")) {
                            loadSubtitle(f, false);
                        } else {
                            add(MediaTrack.local(f), i == 0);
                        }
                    }
                    return true;
                }
                String url = String.valueOf(s.getTransferable().getTransferData(DataFlavor.stringFlavor)).trim();
                if (url.startsWith("http")) {
                    openUrl(url);
                    return true;
                }
            } catch (Throwable ignored) {
            }
            return false;
        }
    }
}
