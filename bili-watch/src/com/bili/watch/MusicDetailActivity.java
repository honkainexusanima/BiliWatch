package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * 一首歌的详情：歌词、歌手、下载。
 * 从在线音乐列表长按进来；三个页签各自按需拉数据，拉不到就说明原因。
 */
public class MusicDetailActivity extends Activity {
    private MusicApi.Song song;
    private int tab = 0;
    private final List<TextView> pills = new ArrayList<>();
    private LinearLayout content;
    private ScrollView scroll;
    private TextView status;

    private String lyric = null;         // null=没拉过，""=拉过但没有
    private MusicApi.Artist artist = null;
    private String downloadPath = "";

    public static Intent intent(Context c, MusicApi.Song s) {
        Intent i = new Intent(c, MusicDetailActivity.class);
        i.putExtra("m_source", s.source);
        i.putExtra("m_id", s.id);
        i.putExtra("m_title", s.title);
        i.putExtra("m_artist", s.artist);
        i.putExtra("m_album", s.album);
        i.putExtra("m_cover", s.cover);
        i.putExtra("m_artist_id", s.artistId);
        i.putExtra("m_dur", s.dur);
        return i;
    }

    private void readSong() {
        song = new MusicApi.Song();
        Intent i = getIntent();
        song.source = i.getIntExtra("m_source", MusicApi.NETEASE);
        song.id = i.getStringExtra("m_id");
        if (song.id == null) song.id = "";
        song.title = i.getStringExtra("m_title");
        if (song.title == null) song.title = "";
        song.artist = i.getStringExtra("m_artist");
        if (song.artist == null) song.artist = "";
        song.album = i.getStringExtra("m_album");
        if (song.album == null) song.album = "";
        song.cover = i.getStringExtra("m_cover");
        if (song.cover == null) song.cover = "";
        song.artistId = i.getStringExtra("m_artist_id");
        if (song.artistId == null) song.artistId = "";
        song.dur = i.getIntExtra("m_dur", 0);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        readSong();
        setContentView(build());
        show(0);
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);

        LinearLayout title = Ui.row(this);
        title.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = Ui.iconText(this, "back", "", 13f, Ui.TEXT);
        back.setOnClickListener(v -> finish());
        title.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));
        LinearLayout col = Ui.col(this);
        TextView t = Ui.bold(this, Ui.ellipsis(song.title, 16), 10f, Ui.TEXT);
        t.setSingleLine(true);
        col.addView(t);
        TextView sub = Ui.text(this, Ui.ellipsis(song.artist
                + (song.album.isEmpty() ? "" : " · " + song.album), 24), 8f, Ui.SUB);
        sub.setSingleLine(true);
        col.addView(sub);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = Ui.dp(this, 4);
        title.addView(col, clp);
        body.addView(title, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 30)));

        LinearLayout tabs = Ui.row(this);
        String[] names = {"歌词", "歌手", "下载"};
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            TextView p = Ui.pill(this, names[i], i == tab);
            p.setOnClickListener(v -> show(idx));
            pills.add(p);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 22), 1f);
            if (i > 0) lp.leftMargin = Ui.dp(this, 4);
            tabs.addView(p, lp);
        }
        body.addView(tabs, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 24)));

        status = Ui.text(this, "", 8f, Ui.SUB);
        status.setSingleLine(true);
        status.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
        body.addView(status, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        content = Ui.col(this);
        content.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 6));
        scroll.addView(content);
        body.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(body, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void show(int idx) {
        tab = idx;
        for (int i = 0; i < pills.size(); i++) Ui.pillSet(pills.get(i), i == tab);
        content.removeAllViews();
        if (idx == 0) showLyric();
        else if (idx == 1) showArtist();
        else showDownload();
    }

    /* ---------------- 歌词 ---------------- */

    private void showLyric() {
        if (lyric != null) {
            renderLyric();
            return;
        }
        status.setText("正在取歌词…");
        Ui.bg(() -> {
            String got = "";
            String err = null;
            try {
                got = MusicApi.lyric(song);
            } catch (Throwable t) {
                err = Ui.msg(t, "取歌词失败");
            }
            final String g = got;
            final String e = err;
            Ui.ui(() -> {
                if (e != null && (g == null || g.trim().isEmpty())) {
                    status.setText("取歌词失败：" + e);
                    return;
                }
                lyric = g == null ? "" : g;
                renderLyric();
            });
        });
    }

    private void renderLyric() {
        content.removeAllViews();
        if (lyric == null || lyric.trim().isEmpty()) {
            status.setText("这家没有歌词，别家也没找到");
            TextView tip = Ui.text(this, "可以换个平台搜同一首歌，歌词库不一样。", 8f, Ui.SUB);
            content.addView(tip);
            return;
        }
        status.setText("LRC · 共 " + lyric.split("\n").length + " 行");
        for (String raw : lyric.split("\n")) {
            String line = raw.trim();
            String time = "";
            int close = line.indexOf(']');
            if (line.startsWith("[") && close > 0) {
                String head = line.substring(1, close);
                if (head.matches("\\d+:\\d+.*")) {
                    time = head;
                    line = line.substring(close + 1).trim();
                }
            }
            if (line.isEmpty() && time.isEmpty()) continue;
            LinearLayout r = Ui.row(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            if (!time.isEmpty()) {
                TextView ts = Ui.text(this, time.substring(0, Math.min(5, time.length())), 7f, Ui.SUB);
                r.addView(ts, new LinearLayout.LayoutParams(Ui.dp(this, 30),
                        LinearLayout.LayoutParams.WRAP_CONTENT));
            }
            TextView tx = Ui.text(this, line.isEmpty() ? "·" : line, 9f, Ui.TEXT);
            tx.setSingleLine(false);
            r.addView(tx, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            content.addView(r);
        }
    }

    /* ---------------- 歌手 ---------------- */

    private void showArtist() {
        if (artist != null) {
            renderArtist();
            return;
        }
        status.setText("正在取歌手信息…");
        Ui.bg(() -> {
            MusicApi.Artist got = null;
            String err = null;
            try {
                got = MusicApi.artist(song);
            } catch (Throwable t) {
                err = Ui.msg(t, "取歌手失败");
            }
            final MusicApi.Artist g = got;
            final String e = err;
            Ui.ui(() -> {
                if (g == null) {
                    status.setText("取歌手失败：" + e);
                    return;
                }
                artist = g;
                renderArtist();
            });
        });
    }

    private void renderArtist() {
        content.removeAllViews();
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setBackground(Ui.glass(this, 10));
        head.setPadding(Ui.dp(this, 7), Ui.dp(this, 6), Ui.dp(this, 7), Ui.dp(this, 6));
        LinearLayout col = Ui.col(this);
        TextView n = Ui.bold(this, artist.name.isEmpty() ? "未知歌手" : artist.name, 11f, Ui.TEXT);
        n.setSingleLine(true);
        col.addView(n);
        TextView meta = Ui.text(this, "热门 " + artist.songs.size() + " 首"
                + (artist.pic.isEmpty() ? "" : " · 有头像"), 8f, Ui.SUB);
        meta.setSingleLine(true);
        col.addView(meta);
        head.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        content.addView(head, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        status.setText(artist.desc.isEmpty() ? "没拿到简介" : Ui.ellipsis(artist.desc, 40));

        if (!artist.desc.isEmpty()) {
            TextView d = Ui.text(this, artist.desc, 8f, Ui.SUB);
            d.setPadding(Ui.dp(this, 2), Ui.dp(this, 4), Ui.dp(this, 2), Ui.dp(this, 2));
            content.addView(d);
        }

        for (int i = 0; i < artist.songs.size(); i++) {
            final MusicApi.Song s = artist.songs.get(i);
            LinearLayout r = Ui.row(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setBackground(Ui.glass(this, 9));
            r.setPadding(Ui.dp(this, 7), Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4));
            TextView tx = Ui.text(this, (i + 1) + ". " + Ui.ellipsis(s.title, 18), 9f, Ui.TEXT);
            tx.setSingleLine(true);
            r.addView(tx, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            TextView pl = Ui.iconText(this, "play", "", 11f, Ui.ACCENT);
            r.addView(pl);
            r.setOnClickListener(v -> playSong(s));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.topMargin = Ui.dp(this, 3);
            content.addView(r, lp);
        }
    }

    private void playSong(MusicApi.Song s) {
        status.setText("解析中：" + s.title);
        Ui.bg(() -> {
            String[] got = null;
            try {
                got = MusicApi.resolve(s);
            } catch (Throwable ignored) {
            }
            final String[] g = got;
            Ui.ui(() -> {
                if (g == null || g[0].isEmpty()) {
                    status.setText("放不了：" + s.title);
                    return;
                }
                String title = s.title + (s.artist.isEmpty() ? "" : " - " + s.artist);
                status.setText("正在播放：" + title);
                startActivity(PlayerActivity.streamIntent(this, g[0], title, refererFor(g[0])));
            });
        });
    }

    /* ---------------- 下载 ---------------- */

    private void showDownload() {
        content.removeAllViews();
        TextView tip = Ui.text(this, "下载到手机音乐目录，顺便把歌词(.lrc)和封面(.jpg)一起存下来，"
                + "别的播放器也能读到。", 8f, Ui.SUB);
        tip.setPadding(Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 4));
        content.addView(tip);

        LinearLayout row1 = Ui.row(this);
        TextView go = Ui.accentButton(this, "下载");
        go.setOnClickListener(v -> download());
        row1.addView(go, Ui.lp(0, Ui.dp(this, 26), 1f));
        TextView copy = Ui.button(this, "复制链接");
        copy.setOnClickListener(v -> copyLink());
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, Ui.dp(this, 26), 1f);
        cl.leftMargin = Ui.dp(this, 4);
        row1.addView(copy, cl);
        content.addView(row1, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 28)));

        if (!downloadPath.isEmpty()) {
            TextView done = Ui.text(this, "已保存：\n" + downloadPath, 8f, Ui.ACCENT);
            done.setPadding(Ui.dp(this, 2), Ui.dp(this, 6), Ui.dp(this, 2), 0);
            content.addView(done);
        }

        TextView fmt = Ui.text(this, "当前源：" + MusicApi.sourceName(song.source)
                + (song.dur > 0 ? " · " + (song.dur / 60) + ":" + String.format("%02d", song.dur % 60) : ""),
                8f, Ui.SUB);
        fmt.setPadding(Ui.dp(this, 2), Ui.dp(this, 8), Ui.dp(this, 2), 0);
        content.addView(fmt);
    }

    private void copyLink() {
        status.setText("正在取直链…");
        Ui.bg(() -> {
            String[] got = null;
            try {
                got = MusicApi.resolve(song);
            } catch (Throwable ignored) {
            }
            final String[] g = got;
            Ui.ui(() -> {
                if (g == null || g[0].isEmpty()) {
                    status.setText("这条拿不到直链");
                    return;
                }
                Ui.copyToClipboard(this, g[0]);
                status.setText("直链已复制（" + g[1] + "）");
            });
        });
    }

    private void download() {
        if (song.title.isEmpty()) {
            status.setText("没有歌名，下载不了");
            return;
        }
        status.setText("解析直链…");
        Ui.bg(() -> {
            String[] got = null;
            String err = null;
            try {
                got = MusicApi.resolve(song);
            } catch (Throwable t) {
                err = Ui.msg(t, "解析失败");
            }
            if (got == null || got[0].isEmpty()) {
                final String e = err == null ? "版权受限，换一首或换平台" : err;
                Ui.ui(() -> status.setText("下载失败：" + e));
                return;
            }
            final String url = got[0];
            final String how = got[1];
            Ui.ui(() -> status.setText("下载中（" + how + "）…"));
            String name = safeName((song.artist.isEmpty() ? "" : song.artist + " - ") + song.title);
            String ext = extOf(url);
            File dir = musicDir();
            if (!dir.isDirectory() && !dir.mkdirs()) {
                Ui.ui(() -> status.setText("建目录失败：" + dir));
                return;
            }
            File out = new File(dir, name + ext);
            try {
                Net.download(url, out, headersFor(url));
                // 歌词
                try {
                    String l = lyric != null ? lyric : MusicApi.lyric(song);
                    if (l != null && !l.trim().isEmpty()) {
                        writeFile(new File(dir, name + ".lrc"), l.getBytes("UTF-8"));
                    }
                } catch (Throwable ignored) {
                }
                final long size = out.length();
                final String path = out.getAbsolutePath();
                Ui.ui(() -> {
                    downloadPath = path;
                    status.setText("下载完成 " + (size / 1024) + " KB");
                    Ui.toast(MusicDetailActivity.this, "已存到 " + path);
                    show(2);
                });
            } catch (Throwable t) {
                final String e = Ui.msg(t, "下载失败");
                Ui.ui(() -> status.setText("下载失败：" + e));
            }
        });
    }

    private static void writeFile(File f, byte[] b) throws Exception {
        java.io.FileOutputStream o = new java.io.FileOutputStream(f);
        try {
            o.write(b);
        } finally {
            o.close();
        }
    }

    private File musicDir() {
        File base = null;
        try {
            base = getExternalFilesDir(Environment.DIRECTORY_MUSIC);
        } catch (Throwable ignored) {
        }
        if (base == null) base = new File(getFilesDir(), "Music");
        return base;
    }

    private String safeName(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '/' || c == '\\' || c == ':' || c == '*' || c == '?'
                    || c == '"' || c == '<' || c == '>' || c == '|'
                    || c == '\n' || c == '\r') c = '_';
            sb.append(c);
        }
        String n = sb.toString().trim();
        if (n.length() > 60) n = n.substring(0, 60);
        return n.isEmpty() ? "music" : n;
    }

    private String extOf(String url) {
        String u = url.toLowerCase();
        int q = u.indexOf('?');
        if (q > 0) u = u.substring(0, q);
        if (u.endsWith(".mp3")) return ".mp3";
        if (u.endsWith(".m4a") || u.endsWith(".mp4")) return ".m4a";
        if (u.endsWith(".aac")) return ".aac";
        if (u.endsWith(".flac")) return ".flac";
        if (u.endsWith(".ogg")) return ".ogg";
        if (u.endsWith(".m3u8")) return ".mp3";
        return ".mp3";
    }

    /**
     * 供「歌单/专辑 → 全部下载」复用：解析号地址后存到音乐目录，顺带把歌词写同名 .lrc。
     * 返回保存到的文件。
     */
    public static java.io.File saveSong(Context c, MusicApi.Song s, String url) throws Exception {
        MusicDetailActivity self = null;
        String artist = s.artist == null ? "" : s.artist;
        String name = safeNameStatic((artist.isEmpty() ? "" : artist + " - ") + s.title);
        String ext = extOfStatic(url);
        java.io.File dir = musicDirStatic(c);
        if (!dir.isDirectory() && !dir.mkdirs()) throw new java.io.IOException("建目录失败");
        java.io.File out = new java.io.File(dir, name + ext);
        Net.download(url, out, Net.baseHeaders(refererStatic(url)));
        try {
            String l = MusicApi.lyric(s);
            if (l != null && !l.trim().isEmpty()) {
                java.io.FileOutputStream o = new java.io.FileOutputStream(
                        new java.io.File(dir, name + ".lrc"));
                try {
                    o.write(l.getBytes("UTF-8"));
                } finally {
                    o.close();
                }
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    private static java.io.File musicDirStatic(Context c) {
        java.io.File base = null;
        try {
            base = c.getExternalFilesDir(android.os.Environment.DIRECTORY_MUSIC);
        } catch (Throwable ignored) {
        }
        if (base == null) base = new java.io.File(c.getFilesDir(), "Music");
        return base;
    }

    private static String safeNameStatic(String s) {
        if (s == null) return "music";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '/' || ch == '\\' || ch == ':' || ch == '*' || ch == '?'
                    || ch == '"' || ch == '<' || ch == '>' || ch == '|'
                    || ch == '\n' || ch == '\r') ch = '_';
            sb.append(ch);
        }
        String n = sb.toString().trim();
        if (n.length() > 60) n = n.substring(0, 60);
        return n.isEmpty() ? "music" : n;
    }

    private static String extOfStatic(String url) {
        String u = url == null ? "" : url.toLowerCase();
        int q = u.indexOf('?');
        if (q > 0) u = u.substring(0, q);
        if (u.endsWith(".m4a") || u.endsWith(".mp4")) return ".m4a";
        if (u.endsWith(".aac")) return ".aac";
        if (u.endsWith(".flac")) return ".flac";
        if (u.endsWith(".ogg")) return ".ogg";
        return ".mp3";
    }

    private static String refererStatic(String url) {
        if (url == null) return null;
        if (url.contains("163.com")) return "https://music.163.com/";
        if (url.contains("qq.com")) return "https://y.qq.com/";
        if (url.contains("kugou")) return "https://www.kugou.com/";
        if (url.contains("vkeys")) return "https://api.vkeys.cn/";
        return null;
    }

    private java.util.Map<String, String> headersFor(String url) {
        return Net.baseHeaders(refererFor(url));
    }

    private String refererFor(String url) {
        if (url == null) return null;
        if (url.contains("163.com")) return "https://music.163.com/";
        if (url.contains("qq.com")) return "https://y.qq.com/";
        if (url.contains("kugou")) return "https://www.kugou.com/";
        if (url.contains("vkeys")) return "https://api.vkeys.cn/";
        return null;
    }
}
