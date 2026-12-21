package bw;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * 播放器小窗：置顶的小条，播放时把主窗口收起，只留标题 / 进度 / 上一 / 播放 / 下一 / 展开。
 */
final class MiniPlayer extends JFrame {
    private final PlayerWindow owner;
    private final JLabel titleLab = U.bold("未在播放", 13, U.TEXT);
    private final JLabel timeLab = U.label("00:00 / 00:00", 11, U.SUB);
    private final JButton playBtn = U.accent("播放");
    private final PlayerWindow.SeekBar bar = new PlayerWindow.SeekBar();

    MiniPlayer(PlayerWindow owner) {
        super("BiliWatch 小窗");
        this.owner = owner;
        setDefaultCloseOperation(HIDE_ON_CLOSE);
        setAlwaysOnTop(true);
        setResizable(false);
        setSize(430, 138);
        java.awt.Rectangle r = U.bounds("mini_window");
        if (r != null) setBounds(r);
        else setLocationRelativeTo(null);
        setBackground(new Color(0x10, 0x10, 0x13));
        getContentPane().setBackground(new Color(0x10, 0x10, 0x13));
        setLayout(new BorderLayout());

        JPanel wrap = new JPanel(new BorderLayout(0, 8));
        wrap.setBackground(new Color(0x10, 0x10, 0x13));
        wrap.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        JPanel head = U.row();
        head.add(titleLab);
        head.add(U.spacer());
        head.add(timeLab);
        wrap.add(head, BorderLayout.NORTH);

        bar.setPreferredSize(new Dimension(380, 18));
        bar.onSeek = ms -> Mpv.seekAbs(ms / 1000.0);
        wrap.add(bar, BorderLayout.CENTER);

        JPanel ops = U.row();
        JButton prev = U.flat("上一");
        prev.addActionListener(e -> owner.prevTrack());
        playBtn.setPreferredSize(new Dimension(84, 30));
        playBtn.addActionListener(e -> owner.toggle());
        JButton next = U.flat("下一");
        next.addActionListener(e -> owner.nextTrack());
        JButton up = U.flat("展开");
        up.addActionListener(e -> owner.toggleMini());
        JButton close = U.flat("收起");
        close.setToolTipText("只收起小窗，播放继续");
        close.addActionListener(e -> setVisible(false));
        ops.add(prev);
        ops.add(playBtn);
        ops.add(next);
        ops.add(Box.createHorizontalStrut(8));
        ops.add(up);
        ops.add(close);
        wrap.add(ops, BorderLayout.SOUTH);

        add(wrap, BorderLayout.CENTER);

        // 双击标题回到主窗口；拖动空白处移动小窗
        MouseAdapter drag = new MouseAdapter() {
            int dx, dy;
            boolean down;

            public void mousePressed(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    owner.toggleMini();
                    return;
                }
                dx = e.getX();
                dy = e.getY();
                down = true;
            }

            public void mouseReleased(MouseEvent e) {
                down = false;
                U.saveBounds("mini_window", MiniPlayer.this);
            }

            public void mouseDragged(MouseEvent e) {
                if (!down) return;
                setLocation(getLocation().x + e.getX() - dx, getLocation().y + e.getY() - dy);
            }
        };
        head.addMouseListener(drag);
        head.addMouseMotionListener(drag);
        titleLab.addMouseListener(drag);
        titleLab.addMouseMotionListener(drag);

        Mpv.addListener(this::onState);
    }

    private void onState(Mpv.State s) {
        if (!isVisible()) return;
        String t = s == null || s.title == null || s.title.isEmpty() ? "未在播放" : s.title;
        titleLab.setText(elide(t, 30));
        timeLab.setText(PlayerWindow.fmt(s == null ? 0 : s.posMs) + " / " + PlayerWindow.fmt(s == null ? 0 : s.durMs));
        playBtn.setText(s != null && !s.pause && !s.idle ? "暂停" : "播放");
        if (s != null && s.durMs > 0) {
            bar.max = s.durMs;
            bar.value = s.posMs;
            bar.repaint();
        }
    }

    private static String elide(String s, int n) {
        return s.length() <= n ? s : s.substring(0, n - 1) + "…";
    }
}
