package bw;

import com.bili.watch.BiliApi;
import com.bili.watch.Models;
import com.bili.watch.Prefs;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.FlowLayout;

/** 设置：清晰度、播放器、登录、数据目录、关于。 */
class SettingsPanel extends JPanel {
    private final Shell shell;
    private final JLabel playerInfo = U.label("", 12, U.SUB);

    SettingsPanel(Shell shell) {
        this.shell = shell;
        setLayout(new BorderLayout());
        setBackground(U.BG);
        setBorder(BorderFactory.createEmptyBorder(14, 16, 10, 16));

        JPanel col = U.col();
        col.add(U.bold("设置", 20, U.TEXT));
        col.add(Box.createVerticalStrut(10));

        col.add(card("界面字号", fontRow()));
        col.add(Box.createVerticalStrut(10));
        col.add(card("默认清晰度", qnRow()));
        col.add(Box.createVerticalStrut(10));
        col.add(card("播放器", playerRow()));
        col.add(Box.createVerticalStrut(10));
        col.add(card("账号", accountRow()));
        col.add(Box.createVerticalStrut(10));
        col.add(card("数据与缓存", dataRow()));
        col.add(Box.createVerticalStrut(10));
        col.add(card("更新", updateRow()));
        col.add(Box.createVerticalStrut(10));
        col.add(card("关于", aboutRow()));

        JPanel holder = new U.ScrollCol();
        holder.add(col, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(holder);
        sp.setBorder(null);
        sp.getViewport().setBackground(U.BG);
        sp.getVerticalScrollBar().setUnitIncrement(24);
        add(sp, BorderLayout.CENTER);
    }

    private JPanel card(String title, JPanel body) {
        JPanel c = U.card();
        c.setLayout(new BorderLayout(0, 6));
        c.add(U.bold(title, 14, U.TEXT), BorderLayout.NORTH);
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(body, BorderLayout.CENTER);
        c.add(wrap, BorderLayout.CENTER);
        c.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        return c;
    }

    /** 界面字号：直接解决“字小看不清”，选完重启生效。 */
    private JPanel fontRow() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        row.setOpaque(false);
        String[] names = {"小 13", "标准 14", "大 16", "特大 18"};
        int[] sizes = {13, 14, 16, 18};
        JLabel cur = U.label("当前：" + Prefs.getInt("ui_font", 14), 12, U.ACCENT);
        for (int i = 0; i < names.length; i++) {
            final int px = sizes[i];
            JButton b = U.button(names[i]);
            b.addActionListener(e -> {
                Prefs.setInt("ui_font", px);
                cur.setText("当前：" + px);
                shell.setStatus("字号已设为 " + px + "，重启窗口后生效");
            });
            row.add(b);
        }
        row.add(cur);
        JPanel all = U.col();
        all.add(row);
        all.add(Box.createVerticalStrut(4));
        all.add(U.wrap("深色底 + 白字是默认皮肤；按钮不再跟随系统浅色主题，Windows 下不会出现白底浅字。改字号需重启应用。", 11, U.SUB));
        return all;
    }

    private JPanel qnRow() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        row.setOpaque(false);
        String[] names = {"4K", "1080P+", "1080P", "720P", "480P", "360P"};
        int[] qns = {120, 112, 80, 64, 32, 16};
        JLabel cur = U.label("当前：" + nameOf(Prefs.getInt("desktop_qn", 80)), 12, U.ACCENT);
        for (int i = 0; i < names.length; i++) {
            final int qn = qns[i];
            JButton b = U.button(names[i]);
            b.addActionListener(e -> {
                Prefs.setInt("desktop_qn", qn);
                cur.setText("当前：" + nameOf(qn));
                shell.setStatus("默认清晰度已设为 " + nameOf(qn));
            });
            row.add(b);
        }
        row.add(cur);
        JPanel all = U.col();
        all.add(row);
        all.add(Box.createVerticalStrut(4));
        all.add(U.wrap("取不到的档位会自动降级；大会员专属档位需要账号本身有权限。", 11, U.SUB));
        return all;
    }

    private String nameOf(int qn) {
        switch (qn) {
            case 120: return "4K";
            case 116: return "1080P60";
            case 112: return "1080P+";
            case 80: return "1080P";
            case 74: return "720P60";
            case 64: return "720P";
            case 32: return "480P";
            case 16: return "360P";
            default: return qn + "";
        }
    }

    private JPanel playerRow() {
        JPanel all = U.col();
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        row.setOpaque(false);
        JTextField path = new JTextField(Prefs.get("player_path", ""));
        path.setPreferredSize(new java.awt.Dimension(360, 28));
        path.setBackground(U.CARD2);
        path.setForeground(U.TEXT);
        path.setCaretColor(U.ACCENT);
        path.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(U.LINE, 1), BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        row.add(path);
        JButton save = U.button("保存路径");
        save.addActionListener(e -> {
            Prefs.set("player_path", path.getText().trim());
            detect();
        });
        JButton auto = U.button("自动检测");
        auto.addActionListener(e -> detect());
        row.add(save);
        row.add(auto);
        all.add(row);
        all.add(Box.createVerticalStrut(4));
        all.add(playerInfo);
        all.add(U.wrap("留空则自动找 mpv / ffplay / VLC；Windows 可填 C:\\mpv\\mpv.exe。", 11, U.SUB));
        detect();
        return all;
    }

    private void detect() {
        String p = Player.pickPlayer();
        playerInfo.setText(p == null ? "没检测到播放器（找不到不会崩，只是会把地址交给浏览器）" : "使用：" + p);
    }

    private JPanel accountRow() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        row.setOpaque(false);
        JButton login = U.accent("登录 / 切换账号");
        login.addActionListener(e -> new LoginDialog(shell).setVisible(true));
        JButton info = U.button("当前账号");
        info.addActionListener(e -> {
            U.bg(() -> {
                Models.User u = null;
                try {
                    u = BiliApi.nav();
                } catch (Throwable ignored) {
                }
                final Models.User got = u;
                U.now(() -> U.toast(shell, got != null && got.login
                        ? got.name + "\nUID " + got.mid + "\n等级 Lv" + got.level
                        + "\n硬币 " + got.coin + " · B币 " + got.bcoin
                        + "\n关注 " + got.following + " · 粉丝 " + got.follower
                        : "未登录"));
            });
        });
        JButton out = U.flat("退出登录");
        out.addActionListener(e -> {
            BiliApi.logout();
            shell.refreshUser();
            U.toast(shell, "已退出登录");
        });
        row.add(login);
        row.add(info);
        row.add(out);
        return row;
    }

    private JPanel dataRow() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        row.setOpaque(false);
        JLabel dir = U.label("数据目录：" + Main.dataDir(), 11, U.SUB);
        JButton open = U.button("打开目录");
        open.addActionListener(e -> {
            try {
                java.awt.Desktop.getDesktop().open(Main.dataDir());
            } catch (Throwable ignored) {
            }
        });
        JButton clear = U.button("清空偏好（含登录）");
        clear.addActionListener(e -> {
            int r = javax.swing.JOptionPane.showConfirmDialog(this, "会清掉登录与所有设置，确定？", "确认",
                    javax.swing.JOptionPane.OK_CANCEL_OPTION);
            if (r != javax.swing.JOptionPane.OK_OPTION) return;
            Prefs.restoreAll(new java.util.LinkedHashMap<>());
            shell.refreshUser();
            U.toast(shell, "已清空，重启程序生效");
        });
        JPanel box = U.col();
        JPanel dirRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        dirRow.setOpaque(false);
        dirRow.add(dir);
        box.add(dirRow);
        box.add(Box.createVerticalStrut(4));
        JPanel r2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        r2.setOpaque(false);
        r2.add(open);
        r2.add(clear);
        box.add(r2);
        return box;
    }

    private JPanel updateRow() {
        JPanel box = U.col();
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        row.setOpaque(false);
        JLabel cur = U.label("当前版本 " + Updater.VERSION, 12, U.SUB);
        JButton check = U.accent("检查更新");
        check.addActionListener(e -> {
            shell.setStatus("正在检查更新…");
            U.bg(() -> {
                Updater.Info info = null;
                String err = null;
                try {
                    info = Updater.check();
                } catch (Throwable t) {
                    err = t.getMessage();
                }
                final Updater.Info got = info;
                final String msg = err;
                U.now(() -> {
                    shell.setStatus(msg != null ? "检查更新失败" : "更新检查完成");
                    Updater.showDialog(shell, got, msg);
                });
            });
        });
        row.add(check);
        row.add(cur);
        box.add(row);
        box.add(Box.createVerticalStrut(4));
        JPanel src = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        src.setOpaque(false);
        src.add(U.label("清单来源：BiliWatch-update/update.json（GitHub）", 11, U.SUB));
        box.add(src);
        return box;
    }

    private JPanel aboutRow() {
        JPanel box = U.col();
        box.add(U.wrap("BiliWatch 桌面版 2.9.211（versionCode 241）\n"
                + "与手机端共用同一套核心：Net（WBI 签名、Cookie、设备指纹）、BiliApi（全部接口）、Models。\n"
                + "界面为 Swing 重写，不依赖 Android 运行时，Windows 10+ 与 Debian 12+ 都能跑。\n"
                + "非官方客户端，仅使用账号自己的 Cookie 与公开接口。", 12, U.SUB));
        return box;
    }
}
