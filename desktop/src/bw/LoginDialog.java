package bw;

import com.bili.watch.BiliApi;
import com.bili.watch.Models;
import com.bili.watch.Prefs;

import io.nayuki.qrcodegen.QrCode;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.image.BufferedImage;

/** 登录：扫码（默认）/ 粘贴 Cookie / TV 码兜底，三条路都落到同一套 Net 会话。 */
class LoginDialog extends JDialog {
    private final Shell shell;
    private final JTextArea cookie = new JTextArea(6, 46);
    private final JLabel hint = U.label("", 12, U.SUB);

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
        top.add(U.wrap("扫码最省事；也可以从浏览器登录 bilibili.com → F12 → Network 任意请求的 Cookie 整段粘进来"
                + "（SESSDATA / bili_jct / DedeUserID 三个是关键）。", 12, U.SUB));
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
        JButton qr = U.accent("扫码登录");
        qr.addActionListener(e -> new QrLogin(this, shell).open());
        JButton ok = U.button("验证并保存");
        ok.addActionListener(e -> saveCookie());
        acts.add(qr);
        acts.add(ok);
        mid.add(acts);
        mid.add(Box.createVerticalStrut(6));
        mid.add(hint);
        root.add(mid, BorderLayout.CENTER);

        add(root);
        pack();
        setLocationRelativeTo(shell);
    }

    /** 供冒烟截图用：直接打开扫码窗口。 */
    void openQr() {
        new QrLogin(this, shell).open();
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
                            com.bili.watch.Net.ensureDevice();
                        } catch (Throwable ignored) {
                        }
                    });
                } else {
                    hint.setText("Cookie 无效或已过期" + (e == null ? "" : "：" + e));
                }
            });
        });
    }

    /** 把二维码内容画成图：白底、2 格静区、整数倍缩放，手机一扫就中。 */
    static BufferedImage qrImage(String text, int target) {
        try {
            QrCode code = QrCode.encodeText(text, QrCode.Ecc.MEDIUM);
            int quiet = 2;
            int total = code.size + quiet * 2;
            int scale = Math.max(1, target / total);
            int px = total * scale;
            BufferedImage img = new BufferedImage(px, px, BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D g = img.createGraphics();
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, px, px);
            g.setColor(Color.BLACK);
            for (int y = 0; y < code.size; y++) {
                for (int x = 0; x < code.size; x++) {
                    if (code.getModule(x, y)) {
                        g.fillRect((x + quiet) * scale, (y + quiet) * scale, scale, scale);
                    }
                }
            }
            g.dispose();
            return img;
        } catch (Throwable t) {
            return null;
        }
    }
}
