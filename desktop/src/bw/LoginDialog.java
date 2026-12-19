package bw;

import com.bili.watch.BiliApi;
import com.bili.watch.Models;
import com.bili.watch.Net;
import com.bili.watch.Prefs;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;

/** 登录：整段 Cookie 粘贴，或 TV 扫码（与手机同一条 BiliApi 链路）。 */
class LoginDialog extends JDialog {
    private final Shell shell;
    private final JTextArea cookie = new JTextArea(6, 46);
    private final JLabel hint = U.label("", 12, U.SUB);
    private final JTextField tvCode = new JTextField();

    LoginDialog(Shell shell) {
        super((Frame) null, "登录 BiliWatch", true);
        this.shell = shell;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBackground(U.BG);
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 14, 18));

        JPanel top = U.col();
        top.add(U.bold("粘贴 Cookie", 16, U.TEXT));
        top.add(Box.createVerticalStrut(4));
        top.add(U.wrap("在浏览器登录 bilibili.com → F12 → Network 里任意请求的 Cookie，整段粘进来即可；"
                + "SESSDATA、bili_jct、DedeUserID 三个是关键。", 12, U.SUB));
        root.add(top, BorderLayout.NORTH);

        JPanel mid = U.col();
        cookie.setFont(U.F);
        cookie.setBackground(U.CARD);
        cookie.setForeground(U.TEXT);
        cookie.setCaretColor(U.ACCENT);
        cookie.setLineWrap(true);
        JScrollPane sp = new JScrollPane(cookie);
        sp.setBorder(BorderFactory.createLineBorder(new Color(0x33, 0x33, 0x3B)));
        sp.setPreferredSize(new Dimension(560, 130));
        mid.add(sp);
        mid.add(Box.createVerticalStrut(8));

        JPanel acts = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        acts.setOpaque(false);
        JButton ok = U.accent("验证并保存");
        ok.addActionListener(e -> saveCookie());
        JButton tv = U.button("扫码登录（TV 码）");
        tv.addActionListener(e -> startTvLogin());
        acts.add(ok);
        acts.add(tv);
        mid.add(acts);
        mid.add(Box.createVerticalStrut(6));
        mid.add(hint);
        root.add(mid, BorderLayout.CENTER);

        add(root);
        pack();
        setLocationRelativeTo(shell);
    }

    private void saveCookie() {
        String raw = cookie.getText();
        if (raw == null || raw.trim().isEmpty()) {
            hint.setText("先把 Cookie 粘进来");
            return;
        }
        int n = Cookies.importTo(raw);
        if (n == 0) {
            hint.setText("这段里没找到 SESSDATA，检查是否复制全");
            return;
        }
        hint.setText("已写入 " + n + " 项，正在验证…");
        U.bg(() -> {
            Models.User u = null;
            String err = null;
            try {
                u = BiliApi.nav();
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final Models.User got = u;
            final String e = err;
            U.now(() -> {
                if (got != null && got.login) {
                    Prefs.set("active_name", got.name);
                    Prefs.set("active_avatar", got.face);
                    hint.setText("登录成功：" + got.name + "（UID " + got.mid + "，Lv" + got.level + "）");
                    shell.refreshUser();
                    U.bg(() -> {
                        try {
                            Net.ensureDevice();
                        } catch (Throwable ignored) {
                        }
                    });
                } else {
                    hint.setText("Cookie 无效或已过期" + (e == null ? "" : "：" + e));
                }
            });
        });
    }

    private void startTvLogin() {
        hint.setText("正在申请登录码…");
        U.bg(() -> {
            String[] tv = null;
            String err = null;
            try {
                tv = BiliApi.tvAuthCode();
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final String[] got = tv;
            final String e = err;
            U.now(() -> {
                if (got == null || got.length < 2) {
                    hint.setText("申请失败：" + e);
                    return;
                }
                String url = got[0];
                String code = got[1];
                tvCode.setText(code);
                tvCode.setEditable(false);
                tvCode.setFont(U.FB.deriveFont(18f));
                tvCode.setHorizontalAlignment(JTextField.CENTER);
                JDialog qr = new JDialog(LoginDialog.this, "扫码登录", false);
                JPanel p = U.col();
                p.setBackground(U.BG);
                p.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
                p.add(U.bold("手机 B 站 → 扫一扫 → 登录", 15, U.TEXT));
                p.add(Box.createVerticalStrut(6));
                p.add(U.wrap("或浏览器打开下面的链接，输入下面的码确认：", 12, U.SUB));
                p.add(Box.createVerticalStrut(6));
                JTextField u2 = new JTextField(url);
                u2.setEditable(false);
                u2.setBackground(U.CARD);
                u2.setForeground(U.ACCENT);
                u2.setFont(U.F);
                p.add(u2);
                p.add(Box.createVerticalStrut(6));
                p.add(tvCode);
                p.add(Box.createVerticalStrut(8));
                JLabel tip = U.label("等待确认…", 12, U.SUB);
                p.add(tip);
                JPanel rowp = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
                rowp.setOpaque(false);
                JButton open = U.button("浏览器打开");
                open.addActionListener(e2 -> Shell.browse(url));
                JButton copy = U.button("复制链接");
                copy.addActionListener(e2 -> {
                    java.awt.Toolkit.getDefaultToolkit().getSystemClipboard()
                            .setContents(new java.awt.datatransfer.StringSelection(url), null);
                    tip.setText("链接已复制");
                });
                rowp.add(open);
                rowp.add(copy);
                p.add(rowp);
                qr.add(p);
                qr.pack();
                qr.setLocationRelativeTo(LoginDialog.this);
                qr.setVisible(true);
                pollTv(code, tip, qr);
            });
        });
    }

    private void pollTv(String code, JLabel tip, JDialog qr) {
        U.bg(() -> {
            for (int i = 0; i < 100; i++) {
                try {
                    int r = BiliApi.tvPoll(code);
                    if (r == 0) {
                        Models.User u = BiliApi.nav();
                        final Models.User got = u;
                        U.now(() -> {
                            tip.setText("登录成功：" + (got == null ? "" : got.name));
                            shell.refreshUser();
                            qr.dispose();
                            dispose();
                        });
                        return;
                    }
                    if (r == 86038) { // 二维码过期
                        U.now(() -> tip.setText("登录码已过期，重新点「扫码登录」"));
                        return;
                    }
                } catch (Throwable ignored) {
                }
                try {
                    Thread.sleep(3000);
                } catch (InterruptedException e) {
                    return;
                }
            }
        });
    }
}
