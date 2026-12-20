package com.bili.watch;

import android.app.Activity;
import android.content.Context;

import java.io.File;
import java.io.IOException;

/**
 * 离线下载统一入口：取流 → 落 .part → 校验改名 → 成品放 downloads/。
 * 文件名沿用「标题_aid_清晰度.mp4」，缓存页据此列表与播放。
 */
public final class Downloader {

    public interface Cb {
        /** 进度 0–100，回调在主线程。 */
        void progress(int pct);

        void done(File file, String qualityName, long size);

        void fail(String msg);
    }

    /** 一条下载任务，缓存页据此显示进度与暂停/继续。 */
    public static final class Task {
        public final long aid;
        public final long cid;
        public final int qn;
        public final String title;
        public String url = "";
        public volatile int pct;
        public volatile String state = "下载中";

        Task(long aid, long cid, int qn, String title) {
            this.aid = aid;
            this.cid = cid;
            this.qn = qn;
            this.title = title;
        }
    }

    public static final java.util.List<Task> TASKS =
            java.util.Collections.synchronizedList(new java.util.ArrayList<Task>());

    public static Task taskOf(long aid, int qn) {
        synchronized (TASKS) {
            for (Task t : TASKS) if (t.aid == aid && t.qn == qn) return t;
        }
        return null;
    }

    public static void pause(Task t) {
        if (t == null || !"下载中".equals(t.state)) return;
        t.state = "已暂停";
        StreamServer.cancel(t.url);
    }

    public static void resume(Activity a, Task t, Cb cb) {
        if (t == null) return;
        t.state = "下载中";
        start(a, t.aid, t.cid, t.qn, t.title, cb);
    }

    private Downloader() {}

    public static File dir(Context c) {
        File base = c.getExternalFilesDir(null);
        if (base == null) base = c.getFilesDir();
        File dir = new File(base, "downloads");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }


    /** 仅 Wi-Fi 下载开关打开时，移动网络直接拒绝。 */
    private static boolean blockedByNetwork(Context c) {
        if (!Prefs.getBool("dl_wifi_only", false)) return false;
        try {
            android.net.ConnectivityManager cm =
                    (android.net.ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            android.net.NetworkInfo ni = cm.getActiveNetworkInfo();
            if (ni == null || !ni.isConnected()) return true;
            return ni.getType() != android.net.ConnectivityManager.TYPE_WIFI;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 已下载内容占用字节。 */
    public static long usedBytes(Context c) {
        long sum = 0;
        File[] fs = dir(c).listFiles();
        if (fs == null) return 0;
        for (File f : fs) sum += f.length();
        return sum;
    }

    /** 下载目录剩余空间字节。 */
    public static long freeBytes() {
        try {
            File d = new File("/data");
            return d.getUsableSpace();
        } catch (Throwable t) {
            return 0;
        }
    }

    public static void start(final Activity a, final long aid, final long cid,
                             final int qn, final String title, final Cb cb) {
        if (blockedByNetwork(a)) {
            Ui.ui(() -> cb.fail("已开启仅 Wi-Fi 下载"));
            return;
        }
        Ui.bg(() -> {
            Models.PlayInfo pi;
            try {
                pi = BiliApi.play(aid, cid, qn);
            } catch (Throwable t) {
                String m = t.getMessage();
                Ui.ui(() -> cb.fail(m == null || m.isEmpty() ? "取流失败" : m));
                return;
            }
            final Models.PlayInfo got = pi;
            Task busy = taskOf(aid, qn);
            if (busy != null && "下载中".equals(busy.state)) {
                Ui.ui(() -> cb.fail("这个视频已经在下载"));
                return;
            }
            File dir = dir(a);
            String name = (title == null ? "" : title).replaceAll("[\\\\/:*?\"<>|]", "_");
            if (name.isEmpty()) name = "视频" + aid;
            if (name.length() > 32) name = name.substring(0, 32);
            final File out = new File(dir, name + "_" + aid + "_" + got.qualityName() + ".mp4");
            if (out.isFile() && out.length() > 1024) {
                Ui.ui(() -> cb.done(out, got.qualityName(), out.length()));
                return;
            }
            final File part = new File(dir, out.getName() + ".part");
            final int[] last = {-1};
            final String nm = name;
            Task same = taskOf(aid, qn);
            final Task task = same == null ? new Task(aid, cid, qn, nm) : same;
            task.state = "下载中";
            task.pct = 0;
            task.url = safe(got.url);
            StreamServer.allow(task.url);
            if (same == null) TASKS.add(task);
            final Progress.Ticket tk = Progress.begin(a, "下载 " + nm);
            try {
                long size = StreamServer.download(safe(got.url), part, (done, total) -> {
                    if (total <= 0) return;
                    int pct = (int) (done * 100 / total);
                    task.pct = pct;
                    if (pct / 5 == last[0]) return;
                    last[0] = pct / 5;
                    final int p = pct;
                    tk.update(p + "% · " + Ui.sizeText(done) + " / " + Ui.sizeText(total), p);
                    Ui.ui(() -> cb.progress(p));
                });
                if (!part.renameTo(out)) throw new IOException("写不进 " + out.getName());
                task.state = "完成";
                task.pct = 100;
                final long sz = size;
                tk.done("下载完成 · " + Ui.sizeText(sz));
                Ui.ui(() -> cb.done(out, got.qualityName(), sz));
                // 封面/弹幕/字幕放在"完成"之后再抓，不拖慢完成提示
                saveExtras(aid, cid, out);
            } catch (Throwable t) {
                // 留残片下次 Range 续传，只清掉没意义的碎片
                if (part.exists() && part.length() < 1024) part.delete();
                if (out.exists() && out.length() < 1024) out.delete();
                if ("下载中".equals(task.state)) task.state = "失败";
                String m = t.getMessage();
                tk.fail("下载中断：" + (m == null || m.isEmpty() ? "未知原因" : m));
                Ui.ui(() -> cb.fail(m == null || m.isEmpty() ? "下载中断" : m));
            }
        });
    }

    /** 缓存时一并抓封面、弹幕、全部字幕，旁边挂同名文件，播放器直接读。 */
    public static void saveExtras(long aid, long cid, File mp4) {
        String base = mp4.getName().replaceAll("(?i)\\.mp4$", "");
        File dir = mp4.getParentFile();
        if (dir == null) return;
        // 封面
        try {
            File f = new File(dir, base + ".jpg");
            if (!f.isFile() || f.length() < 512) {
                org.json.JSONObject r = Net.get(Net.API + "/x/web-interface/view?aid=" + aid);
                org.json.JSONObject d = r.optJSONObject("data");
                String pic = d == null ? "" : d.optString("pic", "");
                if (pic.startsWith("//")) pic = "https:" + pic;
                else if (pic.startsWith("http://")) pic = "https" + pic.substring(4);
                if (!pic.isEmpty()) {
                    byte[] b = Net.bytes(pic, java.util.Collections.<String, String>emptyMap());
                    if (b != null && b.length > 512) write(f, b);
                }
            }
        } catch (Throwable ignored) {
        }
        // 弹幕
        try {
            File f = new File(dir, base + ".dm.json");
            if (!f.isFile()) {
                java.util.List<Models.Danmaku> ds = BiliApi.danmaku(cid);
                if (!ds.isEmpty()) {
                    org.json.JSONArray a = new org.json.JSONArray();
                    for (Models.Danmaku d : ds) {
                        org.json.JSONObject o = new org.json.JSONObject();
                        o.put("t", d.time);
                        o.put("m", d.mode);
                        o.put("c", d.color);
                        o.put("s", d.text);
                        a.put(o);
                    }
                    write(f, a.toString().getBytes("UTF-8"));
                }
            }
        } catch (Throwable ignored) {
        }
        // 字幕：每个语言存一份原始 JSON，再写一个索引
        try {
            File idx = new File(dir, base + ".subs.json");
            if (!idx.isFile()) {
                java.util.List<String[]> langs = BiliApi.subtitleList(aid, cid);
                org.json.JSONArray out = new org.json.JSONArray();
                for (String[] l : langs) {
                    try {
                        org.json.JSONObject sub = Net.get(l[2]);
                        String lan = l[0].replaceAll("[^A-Za-z0-9_-]", "_");
                        File f = new File(dir, base + "." + lan + ".json");
                        write(f, sub.toString().getBytes("UTF-8"));
                        org.json.JSONObject it = new org.json.JSONObject();
                        it.put("lan", l[0]);
                        it.put("doc", l[1]);
                        it.put("file", f.getAbsolutePath());
                        out.put(it);
                    } catch (Throwable ignored) {
                    }
                }
                if (out.length() > 0) write(idx, out.toString().getBytes("UTF-8"));
            }
        } catch (Throwable ignored) {
        }
    }

    private static void write(File f, byte[] b) throws IOException {
        java.io.FileOutputStream os = new java.io.FileOutputStream(f);
        try {
            os.write(b);
        } finally {
            os.close();
        }
    }

    private static String safe(String url) {
        if (url == null) return "";
        if (url.startsWith("//")) return "https:" + url;
        return url;
    }
}
