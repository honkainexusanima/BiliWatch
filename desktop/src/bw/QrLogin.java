package bw;

import com.bili.watch.BiliApi;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.image.BufferedImage;

/**
 * 扫码登录：
 * 主路是网页扫码（手机 B 站扫一扫 → 直接确认，不需要 TV appkey，风控也轻）；
 * 网页码申请不到时退回 TV 码，两者都是轮询后台线程 + 倒计时自动换码。
 */
class QrLogin extends JDialog {
    private static final int LIFE = 170;

    private final LoginDialog owner;
    private final Shell shell;
    private final JLabel pic = new JLabel("", JLabel.CENTER);
    private final JLabel status = U.label("正在获取二维码…", 13, U.TEXT);
    private final JLabel tip = U.label("", 11, U.SUB);
    private final JTextField link = new JTextField();
    private final JLabel codeLabel = U.label("", 20, U.ACCENT);

    private volatile String key = "";
    private volatile boolean web = true;
    private volatile boolean polling;
    private volatile int gen;
    private int left;
    private int auto = 0;
    private Timer tick;
    private Thread poller;

    QrLogin(LoginDialog owner, Shell shell) {
        super(owner, "扫码登录", false);
        this.owner = owner;
        this.shell = shell;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel p = U.col();
        p.setBackground(U.BG);
        p.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        p.add(U.bold("手机 B 站 → 扫一扫", 15, U.TEXT));
        p.add(Box.createVerticalStrut(2));
        p.add(U.wrap("扫到直接在手机上点「确认登录」即可，不用输密码。", 11, U.SUB));
        p.add(Box.createVerticalStrut(8));

        pic.setPreferredSize(new Dimension(248, 248));
        pic.setOpaque(true);
        pic.setBackground(java.awt.Color.WHITE);
        JPanel pbox = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        pbox.setOpaque(false);
        pbox.add(pic);
        p.add(pbox);
        p.add(Box.createVerticalStrut(8));

        codeLabel.setAlignmentX(JLabel.CENTER_ALIGNMENT);
        p.add(codeLabel);
        link.setEditable(false);
        link.setVisible(false);
        link.setBackground(U.CARD);
        link.setForeground(U.ACCENT);
        link.setFont(U.F);
        p.add(link);

        status.setAlignmentX(JLabel.CENTER_ALIGNMENT);
        tip.setAlignmentX(JLabel.CENTER_ALIGNMENT);
        p.add(status);
        p.add(tip);
        p.add(Box.createVerticalStrut(8));

        JPanel acts = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        acts.setOpaque(false);
        JButton again = U.button("换一张");
        again.addActionListener(e -> newCode(false));
        JButton close = U.button("关闭");
        close.addActionListener(e -> {
            polling = false;
            if (tick != null) tick.stop();
            dispose();
            owner.setVisible(true);
        });
        JButton copy = U.button("复制链接");
        copy.addActionListener(e -> {
            java.awt.Toolkit.getDefaultToolkit().getSystemClipboard()
                    .setContents(new java.awt.datatransfer.StringSelection(link.getText()), null);
            tip.setText("链接已复制，可用浏览器打开确认");
        });
        acts.add(again);
        acts.add(copy);
        acts.add(close);
        p.add(acts);

        add(p, BorderLayout.CENTER);
        setBackground(U.BG);
        pack();
        // 父窗口是模态的，子窗口不加这行会被压在下面
        setAlwaysOnTop(true);
        setLocationRelativeTo(owner);
    }

    void open() {
        owner.setVisible(false);
        setVisible(true);
        newCode(false);
    }

    /** 取一张新码：先网页码，失败退 TV 码。 */
    private void newCode(boolean autoNext) {
        if (!autoNext) auto = 0;
        final int my = ++gen;
        polling = false;
        key = "";
        status.setText("正在获取二维码…");
        tip.setText("");
        codeLabel.setText("");
        pic.setIcon(null);
        U.bg(() -> {
            String[] got = null;
            String err = null;
            boolean isWeb = true;
            try {
                got = BiliApi.webQrGenerate();
            } catch (Throwable t) {
                err = t.getMessage();
                try {
                    got = BiliApi.tvAuthCode();
                    isWeb = false;
                } catch (Throwable t2) {
                    err = err == null ? t2.getMessage() : err + " / " + t2.getMessage();
                }
            }
            final String[] g = got;
            final String e = err;
            final boolean w = isWeb;
            U.now(() -> {
                if (my != gen || !isShowing()) return;
                if (g == null || g.length < 2) {
                    status.setText("二维码申请失败");
                    tip.setText(e == null ? "点「换一张」重试" : e);
                    return;
                }
                key = g[0];
                web = w;
                BufferedImage img = LoginDialog.qrImage(g[1], 248);
                if (img != null) pic.setIcon(new javax.swing.ImageIcon(img));
                link.setText(g[1]);
                if (!w) {
                    // TV 码只能输码确认，把码放大显示出来
                    codeLabel.setText(g[0]);
                    status.setText("电脑上打开链接输入下面的码");
                } else {
                    status.setText("二维码 " + LIFE + " 秒内有效");
                }
                left = LIFE;
                startPoll(my);
                countdown(my);
            });
        });
    }

    private void countdown(int my) {
        if (tick != null) tick.stop();
        tick = new Timer(1000, e -> {
            if (my != gen || !isShowing()) {
                tick.stop();
                return;
            }
            left--;
            if (web) status.setText("二维码 " + Math.max(0, left) + " 秒内有效");
            if (left <= 0) {
                tick.stop();
                polling = false;
                if (web && auto < 2) {
                    auto++;
                    newCode(true);
                } else {
                    status.setText("二维码已过期");
                    tip.setText("点「换一张」重新获取");
                }
            }
        });
        tick.start();
    }

    private void startPoll(int my) {
        if (poller != null && poller.isAlive()) return;
        polling = true;
        poller = new Thread(() -> {
            while (polling && my == gen && isShowing()) {
                int r;
                try {
                    r = web ? BiliApi.webQrPoll(key) : BiliApi.tvPoll(key);
                } catch (Throwable t) {
                    sleep(2500);
                    continue;
                }
                if (r == 0) {
                    java.awt.EventQueue.invokeLater(() -> {
                        status.setText("登录成功");
                        tick.stop();
                    });
                    try {
                        com.bili.watch.Models.User u = BiliApi.nav();
                        java.awt.EventQueue.invokeLater(() -> {
                            tip.setText(u == null ? "" : "已登录：" + u.name);
                            shell.refreshUser();
                            dispose();
                            owner.dispose();
                        });
                    } catch (Throwable ignored) {
                        java.awt.EventQueue.invokeLater(() -> {
                            shell.refreshUser();
                            dispose();
                            owner.dispose();
                        });
                    }
                    return;
                }
                if (r == 86090) {
                    final int gl = gen;
                    java.awt.EventQueue.invokeLater(() -> {
                        if (my == gl) status.setText("已扫码，请在手机上点「确认」");
                    });
                } else if (r == 86038) {
                    java.awt.EventQueue.invokeLater(() -> {
                        if (my != gen) return;
                        polling = false;
                        tick.stop();
                        if (auto < 2) {
                            auto++;
                            newCode(true);
                        } else {
                            status.setText("二维码已过期");
                            tip.setText("点「换一张」重新获取");
                        }
                    });
                    return;
                } else if (r == 86101) {
                    // 还没扫，继续等
                }
                sleep(2000);
                if (!web && r == 86101) sleep(1000);
            }
        }, "qr-poll");
        poller.setDaemon(true);
        poller.start();
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
