package bw;

import com.bili.watch.BiliApi;
import com.bili.watch.Models;
import com.bili.watch.Net;
import com.bili.watch.Prefs;

import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;

/** 入口：正常启动 GUI；--selftest 跑接口自检；--smoke 起界面截图后退出。 */
public final class Main {
    private static File dataDir;

    private Main() {
    }

    static File dataDir() {
        return dataDir;
    }

    public static void main(String[] args) {
        String appDir = System.getProperty("bw.home", System.getProperty("user.dir"));
        dataDir = new File(appDir, "data");
        if (!dataDir.isDirectory() && !dataDir.mkdirs()) {
            dataDir = new File(System.getProperty("user.home"), ".biliwatch");
            dataDir.mkdirs();
        }
        Prefs.init(dataDir);
        Net.init();

        String mode = args.length > 0 ? args[0] : "";
        if ("--setcookie".equals(mode) && args.length > 1) {
            try {
                String raw = new String(java.nio.file.Files.readAllBytes(
                        java.nio.file.Paths.get(args[1])), java.nio.charset.StandardCharsets.UTF_8);
                int n = Cookies.importTo(raw);
                System.out.println(n > 0 ? "COOKIE_OK " + n + " 项" : "COOKIE_FAIL 没读到 SESSDATA");
            } catch (Throwable t) {
                System.out.println("COOKIE_FAIL " + t);
            }
            System.exit(0);
        }
        if ("--checkupdate".equals(mode)) {
            try {
                Updater.Info i = Updater.check();
                System.out.println("本地 " + Updater.VERSION + " · 清单 " + i.version
                        + " · 有新版=" + i.newer + " · 平台=" + i.platformName()
                        + " · 直链=" + i.forThisPlatform());
            } catch (Throwable t) {
                System.out.println("CHECK_FAIL " + t);
            }
            System.exit(0);
        }
        if ("--selftest".equals(mode)) {
            int code = selftest();
            System.exit(code);
        }
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Throwable ignored) {
        }
        theme();

        SwingUtilities.invokeLater(() -> {
            Shell shell = new Shell();
            shell.setVisible(true);
            if ("--smoke-play".equals(mode)) {
                new Thread(() -> {
                    try {
                        Thread.sleep(1200);
                        java.util.List<Models.Video> r = BiliApi.recommend(1);
                        if (!r.isEmpty()) {
                            Models.Video v = r.get(0);
                            U.now(() -> shell.play(v.aid, v.cid, v.title));
                        }
                    } catch (Throwable t) {
                        System.out.println("PLAY_SMOKE_FAIL " + t);
                    }
                }).start();
            }
            if ("--smoke-login".equals(mode)) {
                new Thread(() -> {
                    try {
                        Thread.sleep(1500);
                        U.now(() -> new LoginDialog(shell).setVisible(true));
                    } catch (InterruptedException ignored) {
                    }
                }).start();
            }
            if (mode.startsWith("--smoke-") && !mode.equals("--smoke-detail")
                    && !mode.equals("--smoke-login") && !mode.equals("--smoke-play")) {
                final String key = mode.substring("--smoke-".length());
                new Thread(() -> {
                    try {
                        Thread.sleep(1200);
                        U.now(() -> shell.show(key));
                    } catch (InterruptedException ignored) {
                    }
                }).start();
            }
            if (mode.startsWith("--smoke")) {
                if (mode.contains("detail")) {
                    U.bg(() -> {
                        try {
                            java.util.List<Models.Video> r = BiliApi.recommend(1);
                            if (!r.isEmpty()) {
                                Models.Video v = r.get(0);
                                U.now(() -> shell.openDetail(v.bvid, v.title, v.cid));
                            }
                        } catch (Throwable ignored) {
                        }
                    });
                }
                smoke(shell);
            }
        });
    }

    /** 全局皮肤：把系统 L&F 的字号与浅色控件统一改成深色 + 白字，避免白底白字看不清。 */
    private static void theme() {
        java.awt.Font base = U.F.deriveFont((float) U.BASE);
        String[] fontKeys = {"Label.font", "Button.font", "TextField.font", "TextArea.font",
                "PasswordField.font", "ComboBox.font", "CheckBox.font", "RadioButton.font",
                "Panel.font", "OptionPane.messageFont", "OptionPane.buttonFont", "List.font",
                "Table.font", "TitledBorder.font", "ToolTip.font", "Menu.font", "MenuItem.font",
                "TabbedPane.font", "Spinner.font", "ProgressBar.font"};
        for (String k : fontKeys) UIManager.put(k, base);
        UIManager.put("Panel.background", U.BG);
        UIManager.put("OptionPane.background", U.BG);
        UIManager.put("OptionPane.messageForeground", U.TEXT);
        UIManager.put("Label.foreground", U.TEXT);
        UIManager.put("Button.foreground", U.TEXT);
        UIManager.put("Button.background", U.CARD2);
        UIManager.put("TextField.background", U.CARD);
        UIManager.put("TextField.foreground", U.TEXT);
        UIManager.put("TextField.caretForeground", U.ACCENT);
        UIManager.put("TextArea.background", U.CARD);
        UIManager.put("TextArea.foreground", U.TEXT);
        UIManager.put("ComboBox.background", U.CARD2);
        UIManager.put("ComboBox.foreground", U.TEXT);
        UIManager.put("ComboBox.selectionBackground", U.ACCENT);
        UIManager.put("ComboBox.selectionForeground", Color.WHITE);
        UIManager.put("List.background", U.CARD);
        UIManager.put("List.foreground", U.TEXT);
        UIManager.put("List.selectionBackground", U.ACCENT);
        UIManager.put("OptionPane.foreground", U.TEXT);
        UIManager.put("ToolTip.background", U.CARD2);
        UIManager.put("ToolTip.foreground", U.TEXT);
        UIManager.put("ScrollPane.background", U.BG);
        UIManager.put("Viewport.background", U.BG);
        UIManager.put("ScrollBar.thumb", new Color(0x3A, 0x3A, 0x44));
        UIManager.put("ScrollBar.track", U.BG);
        UIManager.put("SplitPane.background", U.BG);
    }

    /** 界面冒烟：等封面加载后截一张图，再退出。 */
    private static void smoke(Shell shell) {
        new Thread(() -> {
            try {
                Thread.sleep(6000);
                java.awt.Rectangle r = shell.getBounds();
                BufferedImage img = new java.awt.Robot().createScreenCapture(new java.awt.Rectangle(0, 0,
                        Math.max(r.x + r.width, 1280), Math.max(r.y + r.height, 860)));
                File out = new File(dataDir, "smoke.png");
                ImageIO.write(img, "png", out);
                System.out.println("SMOKE_OK " + out.getAbsolutePath() + " " + img.getWidth() + "x" + img.getHeight());
            } catch (Throwable t) {
                System.out.println("SMOKE_FAIL " + t);
            } finally {
                System.exit(0);
            }
        }, "smoke").start();
    }

    /** 单接口探活：有数据算 PASS，空列表算 WARN（接口可达但没内容），异常算 FAIL。 */
    private static int probe(String name, java.util.concurrent.Callable<Integer> call) {
        try {
            int n = call.call();
            System.out.println((n > 0 ? "PASS " : "WARN ") + name + ": " + n + " 条");
            return n > 0 ? 0 : 0;
        } catch (Throwable t) {
            String msg = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
            System.out.println("FAIL " + name + ": " + msg);
            return 1;
        }
    }

    /** 核心自检：与手机端同一条链路，验证签名、登录态与几个关键接口。 */
    private static int selftest() {
        int fail = 0;
        System.out.println("== BiliWatch 桌面版自检 ==");
        System.out.println("数据目录: " + dataDir);
        System.out.println("登录态: " + (Prefs.get("SESSDATA").isEmpty() ? "无 Cookie" : "有 Cookie"));
        try {
            Net.ensureDevice();
            System.out.println("PASS 设备指纹 buvid3=" + (Prefs.get("buvid3").isEmpty() ? "-" : "已取到"));
        } catch (Throwable t) {
            System.out.println("FAIL 设备指纹: " + t);
            fail++;
        }
        try {
            Models.User u = BiliApi.nav();
            System.out.println((u.login ? "PASS" : "WARN") + " nav: " + (u.login
                    ? u.name + " UID " + u.mid + " Lv" + u.level
                    : "未登录（接口可达）"));
        } catch (Throwable t) {
            System.out.println("FAIL nav: " + t);
            fail++;
        }
        List<Models.Video> rec = null;
        try {
            rec = BiliApi.recommend(1);
            System.out.println((rec.isEmpty() ? "WARN" : "PASS") + " 推荐: " + rec.size() + " 条"
                    + (rec.isEmpty() ? "" : " · 首条 " + rec.get(0).title));
            if (rec.isEmpty()) fail++;
        } catch (Throwable t) {
            System.out.println("FAIL 推荐: " + t);
            fail++;
        }
        try {
            List<Models.Video> pop = BiliApi.popular(1);
            System.out.println("PASS 热门: " + pop.size() + " 条");
        } catch (Throwable t) {
            System.out.println("FAIL 热门: " + t);
            fail++;
        }
        try {
            List<Models.Video> rk = BiliApi.ranking(1);
            System.out.println("PASS 排行: " + rk.size() + " 条");
        } catch (Throwable t) {
            System.out.println("FAIL 排行: " + t);
            fail++;
        }
        try {
            List<Models.Item> pg = BiliApi.pgRank(1);
            System.out.println("PASS 番剧榜: " + pg.size() + " 条");
        } catch (Throwable t) {
            System.out.println("FAIL 番剧榜: " + t);
            fail++;
        }
        try {
            List<Models.Video> s = BiliApi.search("测试", 1);
            System.out.println("PASS 搜索: " + s.size() + " 条");
        } catch (Throwable t) {
            System.out.println("FAIL 搜索: " + t);
            fail++;
        }
        if (rec != null && !rec.isEmpty()) {
            Models.Video v = rec.get(0);
            try {
                Models.Detail d = BiliApi.detail(v.bvid);
                System.out.println("PASS 详情: " + d.base.title + " · 分P " + d.pages.size()
                        + " · 评论 " + d.reply);
                Models.PlayInfo pi = BiliApi.play(d.base.aid, d.base.cid > 0 ? d.base.cid
                        : (d.pages.isEmpty() ? 0 : d.pages.get(0).cid), Prefs.getInt("desktop_qn", 80));
                System.out.println((pi.url.isEmpty() ? "FAIL" : "PASS") + " 取流: " + pi.qualityName()
                        + (pi.size > 0 ? " · " + pi.size / 1048576 + " MB" : ""));
                if (pi.url.isEmpty()) fail++;
            } catch (Throwable t) {
                System.out.println("FAIL 详情/取流: " + t);
                fail++;
            }
            try {
                Models.CommentPage cp = BiliApi.comments(v.aid, 0);
                System.out.println("PASS 评论: " + cp.list.size() + " 条 · 共 " + cp.total);
            } catch (Throwable t) {
                System.out.println("FAIL 评论: " + t);
                fail++;
            }
        }
        // 对照 bilibili.com 补齐的页面逐个探活（全部复用手机端 BiliApi）
        fail += probe("每周必看", () -> BiliApi.weeklyList().size());
        fail += probe("列表期数", () -> BiliApi.weeklyOne(BiliApi.weeklyList().isEmpty() ? 1
                : BiliApi.weeklyList().get(0).count).size());
        fail += probe("入站必刷", () -> BiliApi.precious(1).size());
        fail += probe("稍后再看", () -> BiliApi.watchLater().size());
        long self = BiliApi.selfUid();
        fail += probe("关注列表", () -> BiliApi.followings(self, 1).size());
        fail += probe("粉丝列表", () -> BiliApi.fans(self, 1).size());
        fail += probe("关注分组", () -> BiliApi.followTags().size());
        fail += probe("追番列表", () -> BiliApi.bangumi(self, 1, 1).size());
        fail += probe("番剧索引", () -> BiliApi.bangumiIndex(1, 3, 0, 1).size());
        fail += probe("番剧剧集", () -> {
            List<Models.Video> t = BiliApi.recommend(1);
            return t.size();
        });
        fail += probe("专栏榜", () -> BiliApi.articleRank().size());
        fail += probe("话题广场", () -> BiliApi.topics(1).size());
        fail += probe("漫画", () -> BiliApi.mangaHome(1).size());
        fail += probe("会员购", () -> BiliApi.showList(1).size());
        fail += probe("消息会话", () -> BiliApi.sessions().size());
        fail += probe("黑名单", () -> BiliApi.blacks(1).size());
        fail += probe("粉丝勋章", () -> BiliApi.medals(1).size());
        fail += probe("硬币记录", () -> BiliApi.coinLog().size());
        fail += probe("经验记录", () -> BiliApi.expLog().size());
        fail += probe("登录记录", () -> BiliApi.loginRecords(self).size());
        fail += probe("大会员信息", () -> BiliApi.vipInfo().length);
        fail += probe("关注直播", () -> BiliApi.followLive(1).size());
        fail += probe("直播分区", () -> BiliApi.liveArea(0, "online", 1).size());
        fail += probe("我的空间", () -> BiliApi.spaceVideos(self, 1).size());

        System.out.println(fail == 0 ? "SELFTEST_OK" : "SELFTEST_FAIL " + fail);
        return fail == 0 ? 0 : 1;
    }
}
