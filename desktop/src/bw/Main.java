package bw;

import com.bili.watch.BiliApi;
import com.bili.watch.Models;
import com.bili.watch.Net;
import com.bili.watch.Prefs;

import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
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
        UIManager.put("Panel.background", U.BG);
        UIManager.put("OptionPane.background", U.BG);
        UIManager.put("OptionPane.messageForeground", U.TEXT);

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
        System.out.println(fail == 0 ? "SELFTEST_OK" : "SELFTEST_FAIL " + fail);
        return fail == 0 ? 0 : 1;
    }
}
