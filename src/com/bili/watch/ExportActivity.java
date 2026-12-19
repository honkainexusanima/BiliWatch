package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 账号数据导出：关注/粉丝/历史/稍后/收藏/追番/黑名单/勋章/硬币/经验/登录/动态/队列/下载。 */
public class ExportActivity extends Activity {
    private static final String[][] ROWS = {
            {"account", "账号资料", "昵称、UID、等级、硬币、B币、大会员", "user"},
            {"following", "关注列表", "昵称、UID、签名、空间链接", "follow"},
            {"fans", "粉丝列表", "昵称、UID、签名、空间链接", "people"},
            {"history", "观看历史", "标题、UP、BV、进度、时长", "clock"},
            {"later", "稍后再看", "标题、UP、BV、时长", "clock"},
            {"favfolders", "收藏夹清单", "名称、ID、视频数", "star"},
            {"favvideos", "收藏夹视频", "选一个收藏夹导出标题/BV/UP", "star"},
            {"bangumi", "追番追剧", "番剧名、进度、链接", "film"},
            {"black", "黑名单", "昵称、UID、空间链接", "ban"},
            {"medal", "粉丝勋章", "勋章、UP、等级、亲密度", "gift"},
            {"coin", "硬币记录", "时间、标题、收支", "coin"},
            {"exp", "经验记录", "时间、标题、经验", "chart"},
            {"login", "登录记录", "时间、IP、设备、地点", "lock"},
            {"dynamic", "关注动态", "作者、正文、点赞/评论/转发", "spark"},
            {"queue", "播放队列", "标题、UP、BV", "list"},
            {"download", "离线下载清单", "文件名、大小、路径", "download"},
            {"all", "全部数据 JSON", "以上主要数据合并成一个 JSON", "code"}
    };

    private LinearLayout body;
    private TextView status;

    public static Intent intent(Context c) {
        return new Intent(c, ExportActivity.class);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        page.addView(Ui.topBar(this, "数据导出", v -> finish(), null));
        status = Ui.text(this, "导出文件写到 files/ext，可直接分享；列表最多抓 10 页，失败会保留已取到的部分。", 8, Ui.SUB);
        page.addView(status, Cards.fullWidth(this, 3));
        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        body = Ui.col(this);
        body.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 16));
        scroll.addView(body);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        for (String[] r : ROWS) {
            LinearLayout row = Ui.row(this);
            row.setBackground(Ui.glass(this, 12));
            row.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
            TextView icon = Ui.iconText(this, r[3], "", 9, Ui.ACCENT);
            row.addView(icon, Ui.lp(Ui.dp(this, 22), Ui.dp(this, 22)));
            LinearLayout col = Ui.col(this);
            col.addView(Ui.bold(this, r[1], 9.5f, Ui.TEXT));
            col.addView(Ui.text(this, r[2], 7.5f, Ui.SUB));
            row.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            row.addView(Ui.text(this, "›", 12, Ui.SUB));
            row.setOnClickListener(v -> export(r[0], r[1]));
            body.addView(row, Cards.fullWidth(this, 4));
        }
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void export(String kind, String title) {
        if (kind.equals("favvideos")) {
            pickFolder();
            return;
        }
        status.setText("正在导出「" + title + "」…");
        Ui.bg(() -> {
            String text = null;
            String err = null;
            try {
                text = build(kind, "");
            } catch (Throwable t) {
                err = Ui.msg(t, "导出失败");
            }
            final String bodyText = text;
            final String e = err;
            Ui.ui(() -> {
                status.setText(e == null ? "已生成「" + title + "」" : e);
                if (bodyText != null && !bodyText.isEmpty()) done(title, bodyText, "csv");
            });
        });
    }

    private void pickFolder() {
        Ui.bg(() -> {
            List<Models.Item> fs = null;
            String err = null;
            try {
                Models.User u = BiliApi.nav();
                if (!u.login) throw new IOException("先登录");
                fs = BiliApi.favoriteFolders(u.mid);
            } catch (Throwable t) {
                err = Ui.msg(t, "读取收藏夹失败");
            }
            final List<Models.Item> folders = fs;
            final String e = err;
            Ui.ui(() -> {
                if (folders == null || folders.isEmpty()) {
                    Ui.toast(this, e == null ? "没有收藏夹" : e);
                    return;
                }
                String[] names = new String[folders.size()];
                for (int i = 0; i < folders.size(); i++) {
                    names[i] = folders.get(i).title + "（" + folders.get(i).count + "）";
                }
                Sheet.list(this, "导出哪个收藏夹", names, -1, which -> {
                    final Models.Item f = folders.get(which);
                    status.setText("正在导出「" + f.title + "」…");
                    Ui.bg(() -> {
                        String text = null;
                        String err2 = null;
                        try {
                            text = favVideos(f.id);
                        } catch (Throwable t) {
                            err2 = Ui.msg(t, "导出失败");
                        }
                        final String b = text;
                        final String er = err2;
                        Ui.ui(() -> {
                            status.setText(er == null ? "已导出「" + f.title + "」" : er);
                            if (b != null && !b.isEmpty()) done(f.title, b, "csv");
                        });
                    });
                });
            });
        });
    }

    private void done(String title, String text, String ext) {
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        String name = "BiliWatch-" + safe(title) + "-" + stamp + "." + ext;
        File file = write(name, text);
        if (file == null) {
            Ui.copyToClipboard(this, text);
            Ui.toast(this, "写入失败，已复制到剪贴板");
            return;
        }
        String info = "共 " + text.split("\n", -1).length + " 行 · " + Ui.sizeText(file.length())
                + "\n" + file.getAbsolutePath();
        Sheet.list(this, "导出完成", new String[]{"分享文件", "复制全文", "关闭"}, -1, w -> {
            if (w == 0) share(file);
            else if (w == 1) Ui.copyToClipboard(this, text);
        });
        status.setText(info);
    }

    private File write(String name, String text) {
        try {
            File dir = new File(getFilesDir(), "ext");
            if (!dir.exists() && !dir.mkdirs()) return null;
            File f = new File(dir, name);
            FileOutputStream fo = new FileOutputStream(f);
            fo.write(text.getBytes(StandardCharsets.UTF_8));
            fo.close();
            return f;
        } catch (Throwable t) {
            return null;
        }
    }

    private void share(File f) {
        try {
            Uri uri = ExtFileProvider.uriFor(f);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType(f.getName().endsWith(".json") ? "application/json" : "text/csv");
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, "分享导出文件"));
        } catch (Throwable t) {
            Ui.toast(this, "分享失败：" + t.getMessage());
        }
    }

    private static String safe(String s) {
        return s.replaceAll("[\\\\/:*?\"<>|]", "_");
    }

    private String build(String kind, String extra) throws IOException {
        Models.User user = BiliApi.nav();
        if (!user.login) throw new IOException("先登录");
        long mid = user.mid;
        switch (kind) {
            case "account":
                return "字段,值\n昵称," + csv(user.name) + "\nUID," + user.mid + "\n等级," + user.level
                        + "\n经验," + user.exp + "\n下一级," + user.expNext + "\n硬币," + user.coin
                        + "\nB币," + user.bcoin + "\n大会员," + (user.vip ? "是" : "否")
                        + "\n到期," + date(user.vipDue) + "\n";
            case "following": {
                StringBuilder b = new StringBuilder("昵称,UID,签名,空间链接\n");
                loopItems(mid, true, b);
                return b.toString();
            }
            case "fans": {
                StringBuilder b = new StringBuilder("昵称,UID,签名,空间链接\n");
                loopItems(mid, false, b);
                return b.toString();
            }
            case "history": {
                StringBuilder b = new StringBuilder("标题,UP,BV,aid,进度秒,总秒,链接\n");
                for (Models.Video v : BiliApi.history()) {
                    b.append(csv(v.title)).append(',').append(csv(v.owner)).append(',').append(v.bvid)
                            .append(',').append(v.aid).append(',').append(v.playProgress).append(',')
                            .append(v.duration).append(",https://www.bilibili.com/video/").append(v.bvid).append('\n');
                }
                return b.toString();
            }
            case "later": {
                StringBuilder b = new StringBuilder("标题,UP,BV,aid,时长,链接\n");
                for (Models.Video v : BiliApi.watchLater()) {
                    b.append(csv(v.title)).append(',').append(csv(v.owner)).append(',').append(v.bvid)
                            .append(',').append(v.aid).append(',').append(v.duration)
                            .append(",https://www.bilibili.com/video/").append(v.bvid).append('\n');
                }
                return b.toString();
            }
            case "favfolders": {
                StringBuilder b = new StringBuilder("名称,ID,视频数\n");
                for (Models.Item it : BiliApi.favoriteFolders(mid)) {
                    b.append(csv(it.title)).append(',').append(it.id).append(',').append(it.count).append('\n');
                }
                return b.toString();
            }
            case "bangumi": {
                StringBuilder b = new StringBuilder("标题,进度,链接\n");
                for (int t = 1; t <= 2; t++) {
                    for (int p = 1; p <= 10; p++) {
                        List<Models.Item> got = BiliApi.bangumi(mid, t, p);
                        if (got.isEmpty()) break;
                        for (Models.Item it : got) {
                            b.append(csv(it.title)).append(',').append(csv(it.sub)).append(',')
                                    .append(it.key).append('\n');
                        }
                    }
                }
                return b.toString();
            }
            case "black": {
                StringBuilder b = new StringBuilder("昵称,UID,空间链接\n");
                for (int p = 1; p <= 10; p++) {
                    List<Models.Item> got = BiliApi.blacks(p);
                    if (got.isEmpty()) break;
                    for (Models.Item it : got) {
                        b.append(csv(it.title)).append(',').append(it.id)
                                .append(",https://space.bilibili.com/").append(it.id).append('\n');
                    }
                }
                return b.toString();
            }
            case "medal": {
                StringBuilder b = new StringBuilder("勋章,UP,等级,亲密度,今日,上限,房间\n");
                for (int p = 1; p <= 10; p++) {
                    List<Models.Item> got = BiliApi.medals(p);
                    if (got.isEmpty()) break;
                    for (Models.Item it : got) {
                        b.append(csv(it.title)).append(',').append(csv(it.sub)).append(',')
                                .append(it.extra).append(',').append(it.count).append(',')
                                .append(it.id).append(',').append(it.key).append('\n');
                    }
                }
                return b.toString();
            }
            case "coin": {
                StringBuilder b = new StringBuilder("时间,标题,收支\n");
                for (Models.Item it : BiliApi.coinLog()) {
                    b.append(date(it.id * 1000L)).append(',').append(csv(it.title)).append(',')
                            .append(it.count).append('\n');
                }
                return b.toString();
            }
            case "exp": {
                StringBuilder b = new StringBuilder("时间,标题,经验\n");
                for (Models.Item it : BiliApi.expLog()) {
                    b.append(date(it.id * 1000L)).append(',').append(csv(it.title)).append(',')
                            .append(it.count).append('\n');
                }
                return b.toString();
            }
            case "login": {
                StringBuilder b = new StringBuilder("时间,IP,设备,地点\n");
                for (Models.Item it : BiliApi.loginRecords(mid)) {
                    b.append(csv(it.title)).append(',').append(csv(it.sub)).append(',')
                            .append(csv(it.key)).append(',').append(csv(it.cover)).append('\n');
                }
                return b.toString();
            }
            case "dynamic": {
                StringBuilder b = new StringBuilder("作者,UID,正文,点赞,评论,转发,时间\n");
                for (int p = 1; p <= 3; p++) {
                    List<Models.Dynamic> got = BiliApi.dynamicFeed(p);
                    if (got.isEmpty()) break;
                    for (Models.Dynamic d : got) {
                        b.append(csv(d.name)).append(',').append(d.mid).append(',')
                                .append(csv(d.text)).append(',').append(d.likes).append(',')
                                .append(d.comments).append(',').append(d.forwards).append(',')
                                .append(date(d.ctime * 1000L)).append('\n');
                    }
                }
                return b.toString();
            }
            case "queue": {
                StringBuilder b = new StringBuilder("标题,UP,BV,aid\n");
                for (Models.Video v : PlayQueue.items) {
                    b.append(csv(v.title)).append(',').append(csv(v.owner)).append(',')
                            .append(v.bvid).append(',').append(v.aid).append('\n');
                }
                return b.toString();
            }
            case "download": {
                StringBuilder b = new StringBuilder("文件名,字节,路径\n");
                File[] fs = Downloader.dir(this).listFiles();
                if (fs != null) for (File f : fs) {
                    b.append(csv(f.getName())).append(',').append(f.length()).append(',')
                            .append(csv(f.getAbsolutePath())).append('\n');
                }
                return b.toString();
            }
            default:
                throw new IOException("未知导出类型");
        }
    }

    private void loopItems(long mid, boolean following, StringBuilder b) throws IOException {
        for (int p = 1; p <= 10; p++) {
            List<Models.Item> got = following ? BiliApi.followings(mid, p) : BiliApi.fans(mid, p);
            if (got.isEmpty()) break;
            for (Models.Item it : got) {
                b.append(csv(it.title)).append(',').append(it.id).append(',')
                        .append(csv(it.sub)).append(",https://space.bilibili.com/").append(it.id).append('\n');
            }
        }
    }

    private String favVideos(long fid) throws IOException {
        StringBuilder b = new StringBuilder("标题,UP,BV,aid,时长\n");
        for (int p = 1; p <= 10; p++) {
            List<Models.Video> got = BiliApi.favoriteVideos(fid, p);
            if (got.isEmpty()) break;
            for (Models.Video v : got) {
                b.append(csv(v.title)).append(',').append(csv(v.owner)).append(',')
                        .append(v.bvid).append(',').append(v.aid).append(',').append(v.duration).append('\n');
            }
        }
        return b.toString();
    }

    private static String csv(String s) {
        if (s == null) return "";
        String t = s.replace("\r", " ").replace("\n", " ");
        if (t.contains(",") || t.contains("\"")) return "\"" + t.replace("\"", "\"\"") + "\"";
        return t;
    }

    private static String date(long ms) {
        if (ms <= 0) return "";
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date(ms));
    }

}
