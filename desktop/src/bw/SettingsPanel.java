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
        col.add(card("播放器（内置）", mediaRow()));
        col.add(Box.createVerticalStrut(10));
        col.add(card("面板与折叠", panelRow()));
        col.add(Box.createVerticalStrut(10));
        col.add(card("播放器内核 / 外部程序", playerRow()));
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

    /** 内置播放器：音量、倍速、字幕、系统控件、注册为默认播放器。 */
    private JPanel mediaRow() {
        JPanel all = U.col();
        JLabel state = U.label(Mpv.findExe() == null ? "内核：未找到 mpv（下面有安装方法）" : "内核：已就绪", 12, U.SUB);
        JPanel row1 = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 6, 0));
        row1.setOpaque(false);
        JButton open = U.accent("打开播放器");
        open.addActionListener(e -> PlayerWindow.open(shell, null));
        JButton reg = U.button(SysMedia.isRegistered() ? "已注册为系统播放器" : "注册为系统播放器");
        reg.addActionListener(e -> {
            String msg = SysMedia.registerAsPlayer();
            reg.setText(SysMedia.isRegistered() ? "已注册为系统播放器" : "注册为系统播放器");
            shell.setStatus(msg);
            U.toast(shell, msg);
        });
        JButton unreg = U.flat("取消注册");
        unreg.addActionListener(e -> U.toast(shell, SysMedia.unregisterPlayer()));
        JButton sys = U.button(SysMedia.attached() ? "系统媒体控件：开" : "系统媒体控件：关");
        sys.addActionListener(e -> {
            if (SysMedia.attached()) {
                SysMedia.detach();
                sys.setText("系统媒体控件：关");
                shell.setStatus("已断开系统媒体控件");
            } else {
                boolean ok = SysMedia.attach(PlayerWindow.instance());
                sys.setText(ok ? "系统媒体控件：开" : "系统媒体控件：不可用");
                shell.setStatus(SysMedia.statusText());
            }
        });
        row1.add(open);
        row1.add(reg);
        row1.add(unreg);
        row1.add(sys);
        all.add(row1);
        all.add(Box.createVerticalStrut(6));

        JPanel row2 = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 6, 0));
        row2.setOpaque(false);
        row2.add(U.label("默认音量", 12, U.SUB));
        for (int v : new int[]{40, 60, 80, 100, 120}) {
            JButton b = U.flat(v + "%");
            b.addActionListener(e -> {
                Prefs.setInt("media_volume", v);
                Mpv.setVolume(v);
                shell.setStatus("默认音量 " + v + "%");
            });
            row2.add(b);
        }
        row2.add(Box.createHorizontalStrut(10));
        row2.add(U.label("字幕字号", 12, U.SUB));
        for (int v : new int[]{36, 46, 56, 66}) {
            JButton b = U.flat(String.valueOf(v));
            b.addActionListener(e -> {
                Prefs.setInt("sub_size", v);
                shell.setStatus("字幕字号 " + v + "（下次播放生效）");
            });
            row2.add(b);
        }
        all.add(row2);
        all.add(Box.createVerticalStrut(4));
        all.add(state);
        all.add(U.wrap("内置播放器支持：本地 mp4/mkv/avi/mov/flv/mp3/flac/wav…、http/https 直链、m3u8、mpd、rtsp、rtmp；"
                + "字幕 srt/ass/ssa/vtt/lrc 自动匹配同名文件，也可拖进窗口。"
                + "注册为系统播放器后，双击音视频文件直接用 BiliWatch 打开。", 11, U.SUB));
        return all;
    }

    /** 两侧功能面板的折叠设置：左侧导航、播放列表、各分组默认折叠。 */
    private JPanel panelRow() {
        JPanel all = U.col();
        JPanel row = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 6, 0));
        row.setOpaque(false);
        JButton side = U.button(Prefs.getInt("ui_side_collapsed", 0) == 1 ? "左侧导航：已收起" : "左侧导航：展开");
        side.addActionListener(e -> {
            boolean c = Prefs.getInt("ui_side_collapsed", 0) == 1;
            Prefs.setInt("ui_side_collapsed", c ? 0 : 1);
            side.setText(!c ? "左侧导航：已收起" : "左侧导航：展开");
            shell.setStatus("左侧导航折叠状态已保存，重启或点侧栏小箭头生效");
        });
        JButton pl = U.button(Prefs.getInt("pl_collapsed", 0) == 1 ? "播放列表：已收起" : "播放列表：展开");
        pl.addActionListener(e -> {
            boolean c = Prefs.getInt("pl_collapsed", 0) == 1;
            Prefs.setInt("pl_collapsed", c ? 0 : 1);
            pl.setText(!c ? "播放列表：已收起" : "播放列表：展开");
            shell.setStatus("播放列表折叠状态已保存");
        });
        row.add(side);
        row.add(pl);
        all.add(row);
        all.add(Box.createVerticalStrut(6));
        JPanel row2 = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 6, 0));
        row2.setOpaque(false);
        row2.add(U.label("启动时折叠分组：", 12, U.SUB));
        String[][] groups = {{"discover", "发现"}, {"mine", "我的"}, {"live", "直播"}, {"system", "系统"}};
        for (String[] g : groups) {
            javax.swing.JCheckBox cb = new javax.swing.JCheckBox(g[1]);
            cb.setOpaque(false);
            cb.setForeground(U.TEXT);
            cb.setFont(U.F);
            cb.setSelected(Prefs.getInt("sec_" + g[0], 0) == 1);
            cb.addActionListener(e -> {
                Prefs.setInt("sec_" + g[0], cb.isSelected() ? 1 : 0);
                shell.setStatus("「" + g[1] + "」分组默认" + (cb.isSelected() ? "折叠" : "展开") + "，重启生效");
            });
            row2.add(cb);
        }
        all.add(row2);
        all.add(U.wrap("侧栏分组头本身也能点：点一下折叠该组，再点展开；最左边的小箭头把整个左侧面板收成窄条。"
                + "播放器窗口右侧的播放列表用标题栏上的 ‹ › 角标收起。", 11, U.SUB));
        return all;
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
        box.add(U.wrap("BiliWatch 桌面版 2.9.221（versionCode 251）\n演"
                + "与手机端共用同一套核心：Net（WBI 签名、Cookie、设备指纹）、BiliApi（全部接口）、Models。\n"
                + "界面为 Swing 重写；播放器用 mpv 内核，可当系统音乐/视频播放器用。\n"
                + "非官方客户端，仅使用账号自己的 Cookie 与公开接口。", 12, U.SUB));
        return box;
    }
}
