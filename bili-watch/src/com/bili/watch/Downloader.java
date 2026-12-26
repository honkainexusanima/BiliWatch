package com.bili.watch;

import android.app.Activity;
import android.content.Context;

import java.io.File;
import java.io.IOException;

/**
 * 离线下载统一入口：取流 → 落 .part → 校验改名 → 成品放 downloads/。
 * 文件名沿用「标题_aid_清晰度.mp4」，缓存页据此列表与播放。
 *
 * 画质上限定死的原因：durl（单文件 mp4）最高只到 1080P，4K/1080P60/HDR/杜比只有 DASH 有，
 * 所以 4K 一定得走 DASH：分别下视频轨和音频轨，再用系统的 MediaMuxer 合成一个 mp4。
 * 账号没登录/没大会员时，接口本身就只放 360P–1080P，这不是客户端能绕过的。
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
            // durl 上限 1080P：要更高的清晰度，或 durl 实际给不到要的档位时，才去问 DASH
            Models.PlayInfo pi = null;
            try {
                pi = BiliApi.play(aid, cid, Math.min(qn, 80));
            } catch (Throwable ignored) {
            }
            BiliApi.Dash hi = null;
            if (qn > 80 || pi == null || pi.url.isEmpty() || pi.quality < qn) {
                try {
                    hi = BiliApi.dash(aid, cid, qn);
                } catch (Throwable ignored) {
                }
            }
            final int durlQ = pi == null ? 0 : pi.quality;
            if (hi != null && hi.ok() && hi.audioUrl != null && !hi.audioUrl.isEmpty()
                    && hi.id > durlQ) {
                runDash(a, aid, cid, qn, title, hi, cb);
                return;
            }
            if (pi == null || pi.url.isEmpty()) {
                Ui.ui(() -> cb.fail("取流失败：这个视频没有可下的清晰度"));
                return;
            }
            if (pi.quality < qn) {
                final String low = pi.qualityName();
                Ui.ui(() -> Ui.toast(a, "这个视频/账号最高只到 " + low + "，按 " + low + " 下载"));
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

    /* ---------------- DASH：分轨下载 + 合成 ---------------- */

    private static void runDash(final Activity a, final long aid, final long cid, final int qn,
                                final String title, final BiliApi.Dash d, final Cb cb) {
        Task busy = taskOf(aid, qn);
        if (busy != null && "下载中".equals(busy.state)) {
            Ui.ui(() -> cb.fail("这个视频已经在下载"));
            return;
        }
        File dir = dir(a);
        String name = (title == null ? "" : title).replaceAll("[\\\\/:*?\"<>|]", "_");
        if (name.isEmpty()) name = "视频" + aid;
        if (name.length() > 32) name = name.substring(0, 32);
        final String qname = d.name();
        final File out = new File(dir, name + "_" + aid + "_" + qname + ".mp4");
        if (out.isFile() && out.length() > 1024) {
            Ui.ui(() -> cb.done(out, qname, out.length()));
            return;
        }
        final File partV = new File(dir, out.getName() + ".v.part");
        final File partA = new File(dir, out.getName() + ".a.part");
        final File tmpOut = new File(dir, out.getName() + ".mux.part");
        Task same = taskOf(aid, qn);
        final Task task = same == null ? new Task(aid, cid, qn, name) : same;
        task.state = "下载中";
        task.pct = 0;
        task.url = safe(d.videoUrl);
        StreamServer.allow(safe(d.videoUrl));
        StreamServer.allow(safe(d.audioUrl));
        if (same == null) TASKS.add(task);
        final Progress.Ticket tk = Progress.begin(a, "下载 " + name);
        final int[] last = {-1};
        final int[] pct = {0};
        try {
            StreamServer.download(safe(d.videoUrl), partV, (done, total) -> {
                if (total <= 0) return;
                int p = (int) (done * 100 / total) * 70 / 100;   // 视频轨占 0–70%
                tick(task, tk, p, last, "视频轨", done, total, cb, pct);
            });
            StreamServer.download(safe(d.audioUrl), partA, (done, total) -> {
                if (total <= 0) return;
                int p = 70 + (int) (done * 100 / total) * 25 / 100;  // 音频轨 70–95%
                tick(task, tk, p, last, "音频轨", done, total, cb, pct);
            });
            tk.update("合成音轨 95% · " + qname, 95);
            task.pct = 95;
            boolean ok = mux(partV, partA, tmpOut);
            if (!ok) throw new IOException("音视频合成失败（这台设备的解码器读不了 " + qname + "，换个清晰度试试）");
            if (!tmpOut.renameTo(out)) throw new IOException("写不进 " + out.getName());
            task.state = "完成";
            task.pct = 100;
            final long sz = out.length();
            tk.done("下载完成 · " + Ui.sizeText(sz));
            Ui.ui(() -> cb.done(out, qname, sz));
            saveExtras(aid, cid, out);
        } catch (Throwable t) {
            partV.delete();
            partA.delete();
            tmpOut.delete();
            if ("下载中".equals(task.state)) task.state = "失败";
            String m = t.getMessage();
            tk.fail("下载中断：" + (m == null || m.isEmpty() ? "未知原因" : m));
            Ui.ui(() -> cb.fail(m == null || m.isEmpty() ? "下载中断" : m));
        } finally {
            if (partV.exists()) partV.delete();
            if (partA.exists()) partA.delete();
            if (tmpOut.exists()) tmpOut.delete();
        }
    }

    private static void tick(Task task, Progress.Ticket tk, int p, int[] last, String stage,
                             long done, long total, Cb cb, int[] pct) {
        if (p < pct[0]) p = pct[0];
        pct[0] = p;
        task.pct = p;
        if (p / 3 == last[0]) return;
        last[0] = p / 3;
        tk.update(stage + " " + p + "% · " + Ui.sizeText(done) + " / " + Ui.sizeText(total), p);
        final int fp = p;
        Ui.ui(() -> cb.progress(fp));
    }

    /** 用系统 MediaMuxer 把视频轨和音频轨拼成一个普通 mp4（不依赖 ffmpeg）。 */
    static boolean mux(File video, File audio, File out) {
        if (video == null || !video.isFile() || video.length() < 1024) return false;
        android.media.MediaExtractor ev = new android.media.MediaExtractor();
        android.media.MediaExtractor ea = new android.media.MediaExtractor();
        android.media.MediaMuxer mx = null;
        try {
            ev.setDataSource(video.getAbsolutePath());
            int tv = videoTrack(ev);
            if (tv < 0) return false;
            int ta = -1;
            if (audio != null && audio.isFile() && audio.length() > 512) {
                try {
                    ea.setDataSource(audio.getAbsolutePath());
                    ta = audioTrack(ea);
                } catch (Throwable ignored) {
                    ta = -1;
                }
            }
            mx = new android.media.MediaMuxer(out.getAbsolutePath(),
                    android.media.MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            int ov = mx.addTrack(ev.getTrackFormat(tv));
            int oa = ta >= 0 ? mx.addTrack(ea.getTrackFormat(ta)) : -1;
            mx.start();
            copyTrack(ev, tv, mx, ov);
            if (oa >= 0) copyTrack(ea, ta, mx, oa);
            mx.stop();
            mx.release();
            mx = null;
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            try {
                ev.release();
            } catch (Throwable ignored) {
            }
            try {
                ea.release();
            } catch (Throwable ignored) {
            }
            if (mx != null) {
                try {
                    mx.release();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static int videoTrack(android.media.MediaExtractor ex) {
        for (int i = 0; i < ex.getTrackCount(); i++) {
            String m = ex.getTrackFormat(i).getString(android.media.MediaFormat.KEY_MIME);
            if (m != null && m.startsWith("video/")) return i;
        }
        return -1;
    }

    private static int audioTrack(android.media.MediaExtractor ex) {
        for (int i = 0; i < ex.getTrackCount(); i++) {
            String m = ex.getTrackFormat(i).getString(android.media.MediaFormat.KEY_MIME);
            if (m != null && m.startsWith("audio/")) return i;
        }
        return -1;
    }

    private static void copyTrack(android.media.MediaExtractor ex, int track,
                                  android.media.MediaMuxer mx, int outTrack) throws IOException {
        ex.selectTrack(track);
        java.nio.ByteBuffer buf = java.nio.ByteBuffer.allocateDirect(1024 * 1024);
        android.media.MediaCodec.BufferInfo info = new android.media.MediaCodec.BufferInfo();
        while (true) {
            info.offset = 0;
            info.size = ex.readSampleData(buf, 0);
            if (info.size < 0) break;
            info.presentationTimeUs = ex.getSampleTime();
            info.flags = ex.getSampleFlags();
            mx.writeSampleData(outTrack, buf, info);
            ex.advance();
        }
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
