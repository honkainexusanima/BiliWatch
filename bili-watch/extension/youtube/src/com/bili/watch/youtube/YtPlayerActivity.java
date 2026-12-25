package com.bili.watch.youtube;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 原生播放页：MediaPlayer 直链播放，不创建 WebView；支持倍速、快进、仅音频后台、评论与相关。 */
public class YtPlayerActivity extends Activity {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Handler tick = new Handler(Looper.getMainLooper());

    private Yt yt;
    private String vid = "", name = "";
    private Yt.Play play;
    private YtDetail detail;
    private int streamIdx;
    private float speed = 1f;

    private FrameLayout root, stage, panelHost;
    private LinearLayout page, info, ctrl, commentBox;
    private ScrollView scroll;
    private SurfaceView surface;
    private SurfaceHolder holder;
    private ImageView poster;
    private TextView state, time, title, meta, desc, subChip, likeChip;
    private SeekBar seekBar;
    private TextView playBtn;
    private FrameLayout overlay;

    private MediaPlayer mp;
    private boolean prepared, surfaceReady, dragging, released;
    private int durationMs;
    private PowerManager.WakeLock wake;
    private WifiManager.WifiLock wifi;

    private String commentCont;
    private String createParams;
    private boolean commentsLoading;
    private boolean subscribed;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        yt = new Yt(this);
        YtImg.init(getCacheDir());
        vid = getIntent().getStringExtra("video_id");
        if (vid == null) vid = "";
        name = getIntent().getStringExtra("title");
        if (name == null) name = "";
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.BLACK));
        hideSystemUi();
        build();
        poster.setImageResource(R.drawable.ic_yt_48);
        YtImg.load(poster, "https://i.ytimg.com/vi/" + vid + "/mqdefault.jpg", 240, 135);
        resolve();
        loadDetail();
    }

    private void hideSystemUi() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        if (Build.VERSION.SDK_INT >= 28) {
            getWindow().getAttributes().layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
    }

    /* ---------------- 界面 ---------------- */

    private void build() {
        root = new FrameLayout(this);
        page = YtTheme.col(this);
        page.setBackgroundColor(YtTheme.BG);

        stage = new FrameLayout(this);
        stage.setBackgroundColor(Color.BLACK);
        surface = new SurfaceView(this);
        holder = surface.getHolder();
        stage.addView(surface, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        holder.addCallback(new SurfaceHolder.Callback() {
            @Override
            public void surfaceCreated(SurfaceHolder h) {
                surfaceReady = true;
                attachSurface();
            }

            @Override
            public void surfaceChanged(SurfaceHolder h, int f, int w, int ht) {
                surfaceReady = true;
                attachSurface();
            }

            @Override
            public void surfaceDestroyed(SurfaceHolder h) {
                surfaceReady = false;
                if (mp != null) {
                    try {
                        mp.setSurface(null);
                    } catch (Throwable ignored) {
                    }
                }
            }
        });
        poster = new ImageView(this);
        poster.setScaleType(ImageView.ScaleType.FIT_CENTER);
        poster.setBackgroundColor(Color.BLACK);
        stage.addView(poster, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        state = YtTheme.text(this, "正在解析播放地址…", 8.5f, 0xFFFFFFFF);
        state.setGravity(Gravity.CENTER);
        state.setBackgroundColor(0x99000000);
        state.setPadding(YtTheme.dp(this, 6), YtTheme.dp(this, 4),
                YtTheme.dp(this, 6), YtTheme.dp(this, 4));
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.gravity = Gravity.CENTER;
        stage.addView(state, slp);

        ctrl = YtTheme.col(this);
        ctrl.setBackgroundColor(0x88000000);
        ctrl.setPadding(YtTheme.dp(this, 4), YtTheme.dp(this, 2),
                YtTheme.dp(this, 4), YtTheme.dp(this, 2));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.BOTTOM;
        stage.addView(ctrl, clp);

        seekBar = new SeekBar(this);
        seekBar.setMax(1000);
        seekBar.setPadding(0, 0, 0, 0);
        if (Build.VERSION.SDK_INT >= 21) {
            seekBar.setProgressTintList(android.content.res.ColorStateList.valueOf(YtTheme.ACCENT));
            seekBar.setThumbTintList(android.content.res.ColorStateList.valueOf(YtTheme.ACCENT));
        }
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                if (fromUser && durationMs > 0) time.setText(mmss(p * (long) durationMs / 1000) + " / " + mmss(durationMs));
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) {
                dragging = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar sb) {
                dragging = false;
                if (mp != null && prepared && durationMs > 0) {
                    try {
                        mp.seekTo(sb.getProgress() * durationMs / 1000);
                    } catch (Throwable ignored) {
                    }
                }
            }
        });
        ctrl.setOnClickListener(v -> {
        });
        ctrl.addView(seekBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, YtTheme.dp(this, 16)));

        LinearLayout btns = YtTheme.row(this);
        btns.setGravity(Gravity.CENTER_VERTICAL);
        playBtn = btn("▶", 9, () -> toggle());
        btns.addView(playBtn, YtTheme.lp(YtTheme.dp(this, 26), YtTheme.dp(this, 20), 0));
        btns.addView(btn("−10s", 7.5f, () -> jump(-10000)), YtTheme.lp(YtTheme.dp(this, 30), YtTheme.dp(this, 20), 0));
        btns.addView(btn("+10s", 7.5f, () -> jump(10000)), YtTheme.lp(YtTheme.dp(this, 30), YtTheme.dp(this, 20), 0));
        time = YtTheme.text(this, "0:00 / 0:00", 7.5f, 0xFFFFFFFF);
        time.setGravity(Gravity.CENTER);
        btns.addView(time, YtTheme.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        btns.addView(btn(speedLabel(), 7.5f, this::pickSpeed), YtTheme.lp(YtTheme.dp(this, 28), YtTheme.dp(this, 20), 0));
        btns.addView(btn("线路", 7.5f, this::pickLine), YtTheme.lp(YtTheme.dp(this, 30), YtTheme.dp(this, 20), 0));
        ctrl.addView(btns);
        stage.setOnClickListener(v -> toggleCtrl());
        page.addView(stage, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, YtTheme.dp(this, 135)));

        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        info = YtTheme.col(this);
        info.setPadding(YtTheme.dp(this, 5), YtTheme.dp(this, 4),
                YtTheme.dp(this, 5), YtTheme.dp(this, 10));
        scroll.addView(info, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, YtTheme.lp(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        title = YtTheme.bold(this, TextUtils.isEmpty(name) ? "YouTube" : name, 10, YtTheme.TEXT);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(title);
        meta = YtTheme.text(this, "", 7.5f, YtTheme.SUB);
        meta.setPadding(0, YtTheme.dp(this, 2), 0, 0);
        info.addView(meta);

        android.widget.HorizontalScrollView chipScroll = new android.widget.HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.setPadding(0, YtTheme.dp(this, 5), 0, 0);
        LinearLayout chips = YtTheme.row(this);
        likeChip = chip("赞", () -> actLike(true));
        chips.addView(likeChip);
        chips.addView(chip("踩", this::actDislike));
        subChip = chip("订阅", this::actSub);
        chips.addView(subChip);
        chips.addView(chip("评论", () -> {
            if (commentCont == null) loadComments(null);
            scrollTo(commentBox);
        }));
        chips.addView(chip("分享", this::share));
        chips.addView(chip("浏览器", this::openExternal));
        chipScroll.addView(chips);
        info.addView(chipScroll);

        desc = YtTheme.text(this, "", 8, YtTheme.SUB);
        desc.setLineSpacing(YtTheme.dp(this, 1), 1.15f);
        desc.setPadding(0, YtTheme.dp(this, 5), 0, 0);
        desc.setMaxLines(8);
        desc.setEllipsize(TextUtils.TruncateAt.END);
        desc.setOnClickListener(v -> {
            if (desc.getMaxLines() == 8) desc.setMaxLines(60);
            else desc.setMaxLines(8);
        });
        info.addView(desc);

        commentBox = YtTheme.col(this);
        commentBox.setPadding(0, YtTheme.dp(this, 6), 0, 0);
        info.addView(commentBox);
        commentBox.addView(section("评论"));
        commentBox.addView(note("点上面的「评论」加载"));

        LinearLayout rel = YtTheme.col(this);
        rel.setPadding(0, YtTheme.dp(this, 6), 0, 0);
        info.addView(rel);
        rel.addView(section("相关视频"));
        this.relatedBox = rel;

        panelHost = new FrameLayout(this);
        root.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(panelHost, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
    }

    private LinearLayout relatedBox;

    private TextView section(String s) {
        TextView t = YtTheme.bold(this, s, 9, YtTheme.TEXT);
        t.setPadding(0, YtTheme.dp(this, 3), 0, YtTheme.dp(this, 2));
        return t;
    }

    private TextView note(String s) {
        TextView t = YtTheme.text(this, s, 8, YtTheme.SUB);
        t.setLineSpacing(YtTheme.dp(this, 1), 1.15f);
        t.setPadding(0, YtTheme.dp(this, 3), 0, 0);
        return t;
    }

    private TextView chip(String label, Runnable r) {
        TextView t = YtTheme.bold(this, label, 8, YtTheme.TEXT);
        t.setGravity(Gravity.CENTER);
        t.setPadding(YtTheme.dp(this, 6), YtTheme.dp(this, 3),
                YtTheme.dp(this, 6), YtTheme.dp(this, 3));
        t.setBackground(YtTheme.stroke(YtTheme.CARD, YtTheme.LINE, 8, this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = YtTheme.dp(this, 4);
        t.setLayoutParams(lp);
        t.setOnClickListener(v -> r.run());
        return t;
    }

    private TextView btn(String label, float size, Runnable r) {
        TextView t = YtTheme.bold(this, label, size, 0xFFFFFFFF);
        t.setGravity(Gravity.CENTER);
        t.setBackground(YtTheme.round(0x55FFFFFF, 8, this));
        t.setOnClickListener(v -> r.run());
        return t;
    }

    private void toggleCtrl() {
        ctrl.setVisibility(ctrl.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
    }

    private void scrollTo(View v) {
        if (v == null) return;
        scroll.post(() -> scroll.smoothScrollTo(0, v.getTop()));
    }

    /* ---------------- 播放 ---------------- */

    private void resolve() {
        state.setVisibility(View.VISIBLE);
        state.setText("正在解析播放地址…");
        final int my = ++token;
        io.execute(() -> {
            final Yt.Play p = yt.play(vid);
            ui.post(() -> {
                if (my != token) return;
                play = p;
                if (!p.title.isEmpty() && TextUtils.isEmpty(name)) {
                    name = p.title;
                    title.setText(name);
                }
                if (!p.ok()) {
                    poster.setVisibility(View.VISIBLE);
                    String why = p.reason == null ? "" : p.reason;
                    if (why.contains("Sign in") || why.contains("bot")) {
                        why = "当前网络被 YouTube 要求验证身份，换一个节点或导入 Cookie 后重试";
                    }
                    state.setText("播不了：" + (why.isEmpty() ? "没有可用直链" : why)
                            + "\n线路：" + p.line + "\n点这里换线路重试");
                    state.setOnClickListener(v -> {
                        state.setOnClickListener(null);
                        resolve();
                    });
                    return;
                }
                buildMeta();
                startStream(0);
            });
        });
    }

    private int token;

    private void buildMeta() {
        StringBuilder sb = new StringBuilder();
        if (!play.author.isEmpty()) sb.append(play.author);
        if (play.seconds > 0) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(mmss(play.seconds * 1000));
        }
        if (play.live) sb.append(" · 直播");
        meta.setText(sb.toString());
        if (TextUtils.isEmpty(name) && !play.title.isEmpty()) {
            name = play.title;
            title.setText(name);
        }
    }

    private void startStream(int idx) {
        if (play == null || play.streams.isEmpty()) return;
        streamIdx = Math.max(0, Math.min(idx, play.streams.size() - 1));
        Yt.Stream s = play.streams.get(streamIdx);
        releasePlayer();
        poster.setVisibility(s.audio ? View.VISIBLE : View.GONE);
        state.setVisibility(View.VISIBLE);
        state.setText(s.audio ? "正在加载音频…" : ("正在连接：" + s.title()));
        state.setOnClickListener(null);
        try {
            mp = new MediaPlayer();
            if (Build.VERSION.SDK_INT >= 21) {
                mp.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(s.audio ? AudioAttributes.CONTENT_TYPE_MUSIC
                                : AudioAttributes.CONTENT_TYPE_MOVIE)
                        .build());
            } else {
                mp.setAudioStreamType(android.media.AudioManager.STREAM_MUSIC);
            }
            Map<String, String> h = new HashMap<>();
            h.put("User-Agent", Yt.WEB.ua);
            h.put("Referer", Yt.BASE + "/");
            mp.setDataSource(this, Uri.parse(s.url), h);
            mp.setOnPreparedListener(p -> {
                prepared = true;
                durationMs = Math.max(0, p.getDuration());
                if (!s.audio) poster.setVisibility(View.GONE);
                state.setVisibility(View.GONE);
                attachSurface();
                applySpeed();
                p.start();
                playBtn.setText("❚❚");
                holdLocks(true);
                startTick();
            });
            mp.setOnCompletionListener(p -> {
                playBtn.setText("▶");
                holdLocks(false);
                tick.removeCallbacksAndMessages(null);
            });
            mp.setOnErrorListener((p, what, extra) -> {
                prepared = false;
                state.setVisibility(View.VISIBLE);
                state.setText("这条线路播不了（" + what + "/" + extra + "），换下一条");
                state.setOnClickListener(v -> {
                    state.setOnClickListener(null);
                    if (streamIdx + 1 < play.streams.size()) startStream(streamIdx + 1);
                    else resolve();
                });
                holdLocks(false);
                return true;
            });
            mp.prepareAsync();
        } catch (Throwable t) {
            state.setVisibility(View.VISIBLE);
            state.setText("播放出错：" + t.getMessage());
            state.setOnClickListener(v -> {
                state.setOnClickListener(null);
                resolve();
            });
        }
    }

    private void attachSurface() {
        if (mp != null && surfaceReady && holder != null) {
            try {
                mp.setSurface(holder.getSurface());
            } catch (Throwable ignored) {
            }
        }
    }

    private void startTick() {
        tick.removeCallbacksAndMessages(null);
        tick.post(new Runnable() {
            @Override
            public void run() {
                if (released || mp == null) return;
                try {
                    if (prepared && !dragging && durationMs > 0) {
                        int pos = mp.getCurrentPosition();
                        seekBar.setProgress(pos * 1000 / durationMs);
                        time.setText(mmss(pos) + " / " + mmss(durationMs));
                    }
                } catch (Throwable ignored) {
                }
                tick.postDelayed(this, 500);
            }
        });
    }

    private void toggle() {
        if (mp == null || !prepared) return;
        try {
            if (mp.isPlaying()) {
                mp.pause();
                playBtn.setText("▶");
                holdLocks(false);
            } else {
                mp.start();
                playBtn.setText("❚❚");
                holdLocks(true);
            }
        } catch (Throwable ignored) {
        }
    }

    private void jump(int ms) {
        if (mp == null || !prepared) return;
        try {
            int p = Math.max(0, mp.getCurrentPosition() + ms);
            if (durationMs > 0) p = Math.min(durationMs, p);
            mp.seekTo(p);
        } catch (Throwable ignored) {
        }
    }

    private String speedLabel() {
        return speed == 1f ? "1x" : (speed + "x");
    }

    private void pickSpeed() {
        LinearLayout body = YtTheme.col(this);
        float[] all = {0.75f, 1f, 1.25f, 1.5f, 2f};
        for (float s : all) {
            final float v = s;
            LinearLayout row = simpleRow((s == 1f ? "1x（正常）" : s + "x"), () -> {
                speed = v;
                applySpeed();
                closePanel();
            });
            body.addView(row);
        }
        showPanel("播放速度", body);
    }

    private void applySpeed() {
        if (mp == null || !prepared) return;
        if (Build.VERSION.SDK_INT >= 23) {
            try {
                android.media.PlaybackParams pp = mp.getPlaybackParams();
                pp.setSpeed(speed);
                mp.setPlaybackParams(pp);
            } catch (Throwable ignored) {
            }
        }
    }

    private void pickLine() {
        LinearLayout body = YtTheme.col(this);
        if (play == null || play.streams.isEmpty()) {
            body.addView(note("还没解析到地址，先点视频画面重试"));
            showPanel("线路 / 清晰度", body);
            return;
        }
        for (int i = 0; i < play.streams.size(); i++) {
            final int idx = i;
            Yt.Stream s = play.streams.get(i);
            String label = s.title() + (i == streamIdx ? "（当前）" : "");
            body.addView(simpleRow(label, () -> {
                closePanel();
                startStream(idx);
            }));
        }
        body.addView(simpleRow("重新解析全部线路", () -> {
            closePanel();
            resolve();
        }));
        showPanel("线路 / 清晰度", body);
    }

    private void holdLocks(boolean on) {
        try {
            if (on) {
                if (wake == null) {
                    PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
                    if (pm != null) {
                        wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "yt:play");
                        wake.setReferenceCounted(false);
                    }
                }
                if (wake != null && !wake.isHeld()) wake.acquire(3 * 3600 * 1000L);
                if (wifi == null) {
                    WifiManager wm = (WifiManager) getApplicationContext()
                            .getSystemService(Context.WIFI_SERVICE);
                    if (wm != null) {
                        wifi = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "yt:wifi");
                        wifi.setReferenceCounted(false);
                    }
                }
                if (wifi != null && !wifi.isHeld()) wifi.acquire();
            } else {
                if (wake != null && wake.isHeld()) wake.release();
                if (wifi != null && wifi.isHeld()) wifi.release();
            }
        } catch (Throwable ignored) {
        }
    }

    private void releasePlayer() {
        tick.removeCallbacksAndMessages(null);
        holdLocks(false);
        prepared = false;
        durationMs = 0;
        if (mp != null) {
            try {
                mp.reset();
                mp.release();
            } catch (Throwable ignored) {
            }
            mp = null;
        }
        seekBar.setProgress(0);
        time.setText("0:00 / 0:00");
        playBtn.setText("▶");
    }

    /* ---------------- 详情 / 互动 ---------------- */

    private void loadDetail() {
        final int my = ++token2;
        io.execute(() -> {
            JSONObject resp = null;
            try {
                resp = yt.next(vid, null);
            } catch (Throwable ignored) {
            }
            final JSONObject r = resp;
            ui.post(() -> {
                if (my != token2 || r == null) return;
                detail = YtDetail.of(r);
                if (desc != null) {
                    String d = detail.desc.trim();
                    desc.setText(d.isEmpty() ? "（没有简介）" : d);
                }
                String h = detail.head();
                if (h != null && !h.isEmpty()) {
                    String base = meta.getText() == null ? "" : meta.getText().toString();
                    meta.setText(base.isEmpty() ? h.replace("\n", " · ") : base + "\n" + h.replace("\n", " · "));
                }
                subscribed = detail.subscribed;
                subChip.setText(subscribed ? "已订阅" : "订阅");
                subChip.setTextColor(subscribed ? YtTheme.SUB : YtTheme.ACCENT);
                createParams = detail.createCommentParams;
                addRelated(detail.related.items);
            });
        });
    }

    private int token2;

    private void addRelated(List<YtItem> items) {
        if (relatedBox == null) return;
        while (relatedBox.getChildCount() > 1) relatedBox.removeViewAt(relatedBox.getChildCount() - 1);
        if (items.isEmpty()) {
            relatedBox.addView(note("没有相关视频"));
            return;
        }
        int n = 0;
        for (YtItem it : items) {
            if (it.type != YtItem.VIDEO || it.id.equals(vid)) continue;
            relatedBox.addView(videoRow(it));
            if (++n >= 12) break;
        }
    }

    private View videoRow(final YtItem it) {
        LinearLayout row = YtTheme.row(this);
        row.setPadding(0, YtTheme.dp(this, 3), 0, YtTheme.dp(this, 3));
        ImageView img = new ImageView(this);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setBackgroundColor(YtTheme.CARD2);
        row.addView(img, YtTheme.lp(YtTheme.dp(this, 62), YtTheme.dp(this, 35), 0));
        YtImg.load(img, it.thumb, 62, 35);
        LinearLayout col = YtTheme.col(this);
        col.setPadding(YtTheme.dp(this, 5), 0, 0, 0);
        TextView t = YtTheme.bold(this, it.title, 8, YtTheme.TEXT);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(t);
        if (!it.sub.isEmpty()) {
            TextView s = YtTheme.text(this, it.sub, 7, YtTheme.SUB);
            s.setMaxLines(1);
            s.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(s);
        }
        row.addView(col, YtTheme.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.setOnClickListener(v -> {
            Intent i = new Intent(this, YtPlayerActivity.class);
            i.putExtra("video_id", it.id);
            i.putExtra("title", it.title);
            startActivity(i);
            finish();
        });
        return row;
    }

    private void loadComments(final String cont) {
        if (commentsLoading) return;
        if (cont == null && detail == null) {
            toast("详情还没加载好，稍等");
            return;
        }
        String tk = cont != null ? cont : (detail == null ? null : detail.commentsToken);
        if (tk == null) {
            toast("这条视频没有开放评论（或需要登录）");
            return;
        }
        final boolean app = cont != null;
        commentsLoading = true;
        if (!app) {
            while (commentBox.getChildCount() > 1) {
                commentBox.removeViewAt(commentBox.getChildCount() - 1);
            }
        } else if (loadingNote != null) {
            commentBox.removeView(loadingNote);
        }
        loadingNote = note(app ? "正在加载更多评论…" : "正在加载评论…");
        commentBox.addView(loadingNote);
        final int my = ++token3;
        io.execute(() -> {
            JSONObject resp = null;
            String err = null;
            try {
                resp = yt.next(null, tk);
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final YtFeed f = YtDetail.comments(resp);
            final String e = err;
            ui.post(() -> {
                if (my != token3) return;
                commentsLoading = false;
                if (loadingNote != null) {
                    commentBox.removeView(loadingNote);
                    loadingNote = null;
                }
                if (!app) {
                    commentBox.addView(section("评论"
                            + (detail != null && !detail.commentsCount.isEmpty()
                            ? " · " + detail.commentsCount : "")));
                    commentBox.addView(chip("写评论", this::writeComment));
                }
                if (e != null && f.items.isEmpty()) {
                    commentBox.addView(note("评论加载失败：" + e));
                } else if (f.items.isEmpty()) {
                    commentBox.addView(note("这一页没有更多评论"));
                }
                int n = 0;
                for (YtItem it : f.items) {
                    if (it.type != YtItem.COMMENT || it.text.isEmpty()) continue;
                    commentBox.addView(commentRow(it));
                    if (++n >= 20) break;
                }
                if (f.cont != null) {
                    commentCont = f.cont;
                    commentBox.addView(chip("加载更多评论", () -> loadComments(commentCont)));
                } else {
                    commentCont = null;
                }
            });
        });
    }

    private TextView loadingNote;

    private int token3;

    private View commentRow(YtItem it) {
        LinearLayout col = YtTheme.col(this);
        col.setPadding(0, YtTheme.dp(this, 4), 0, YtTheme.dp(this, 4));
        LinearLayout head = YtTheme.row(this);
        TextView a = YtTheme.bold(this, it.author.isEmpty() ? "网友" : it.author, 8, YtTheme.TEXT);
        head.addView(a);
        String tail = (it.sub.isEmpty() ? "" : " · " + it.sub) + (it.likes > 0 ? " · 赞 " + it.likes : "");
        head.addView(YtTheme.text(this, tail, 7, YtTheme.SUB));
        col.addView(head);
        TextView body = YtTheme.text(this, it.text, 8, 0xFFDCE3EE);
        body.setLineSpacing(YtTheme.dp(this, 1), 1.12f);
        body.setPadding(0, YtTheme.dp(this, 2), 0, 0);
        col.addView(body);
        return col;
    }

    private void writeComment() {
        if (createParams == null || createParams.isEmpty()) {
            toast("没有拿到发评论凭证，先导入 Cookie 登录");
            return;
        }
        LinearLayout body = YtTheme.col(this);
        final EditText in = new EditText(this);
        in.setTextSize(8.5f);
        in.setTextColor(YtTheme.TEXT);
        in.setHintTextColor(YtTheme.SUB);
        in.setHint("说点什么…");
        in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        in.setMinLines(3);
        in.setGravity(Gravity.TOP | Gravity.START);
        in.setBackground(YtTheme.stroke(YtTheme.CARD2, YtTheme.LINE, 8, this));
        in.setPadding(YtTheme.dp(this, 6), YtTheme.dp(this, 5),
                YtTheme.dp(this, 6), YtTheme.dp(this, 5));
        body.addView(in);
        TextView send = YtTheme.bold(this, "发送", 9.5f, YtTheme.TEXT);
        send.setGravity(Gravity.CENTER);
        send.setBackground(YtTheme.round(YtTheme.ACCENT, 9, this));
        send.setOnClickListener(v -> {
            String t = in.getText() == null ? "" : in.getText().toString().trim();
            if (t.isEmpty()) {
                toast("先写点内容");
                return;
            }
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(in.getWindowToken(), 0);
            closePanel();
            final String text = t;
            io.execute(() -> {
                final boolean ok = yt.comment(createParams, text);
                ui.post(() -> {
                    toast(ok ? "评论已发送（稍后刷新可见）" : "发送失败，检查 Cookie 是否过期");
                    if (ok) {
                        createParams = null;
                        loadComments(null);
                    }
                });
            });
        });
        body.addView(send, YtTheme.top(this, 6));
        showPanel("写评论", body);
    }

    private void actLike(final boolean on) {
        likeChip.setText("已赞");
        io.execute(() -> {
            final boolean ok = yt.like(vid, true);
            ui.post(() -> {
                if (!ok) {
                    likeChip.setText("赞");
                    toast("点赞失败，先导入 Cookie 登录");
                } else toast("已点赞");
            });
        });
    }

    private void actDislike() {
        io.execute(() -> {
            final boolean ok = yt.dislike(vid);
            ui.post(() -> toast(ok ? "已踩" : "操作失败，先导入 Cookie 登录"));
        });
    }

    private void actSub() {
        final boolean target = !subscribed;
        String ch = detail == null ? "" : detail.channelId;
        if (ch == null || ch.isEmpty()) ch = play == null ? "" : play.channelId;
        if (ch.isEmpty()) {
            toast("还没拿到频道信息，稍等再试");
            return;
        }
        final String channelId = ch;
        io.execute(() -> {
            final boolean ok = yt.subscribe(channelId, target);
            ui.post(() -> {
                if (!ok) {
                    toast("操作失败，先导入 Cookie 登录");
                    return;
                }
                subscribed = target;
                subChip.setText(target ? "已订阅" : "订阅");
                subChip.setTextColor(target ? YtTheme.SUB : YtTheme.ACCENT);
                toast(target ? "已订阅" : "已取消订阅");
            });
        });
    }

    private void share() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("YouTube",
                    "https://www.youtube.com/watch?v=" + vid));
        }
        toast("链接已复制");
    }

    private void openExternal() {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://www.youtube.com/watch?v=" + vid));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable t) {
            toast("没有可打开链接的应用");
        }
    }

    /* ---------------- 面板 ---------------- */

    private LinearLayout simpleRow(String label, Runnable r) {
        LinearLayout row = YtTheme.row(this);
        row.setBackground(YtTheme.stroke(YtTheme.CARD, YtTheme.LINE, 9, this));
        row.setPadding(YtTheme.dp(this, 8), YtTheme.dp(this, 7),
                YtTheme.dp(this, 8), YtTheme.dp(this, 7));
        row.setLayoutParams(YtTheme.top(this, 4));
        row.addView(YtTheme.bold(this, label, 9, YtTheme.TEXT));
        row.setOnClickListener(v -> r.run());
        return row;
    }

    private void showPanel(String heading, View content) {
        closePanel();
        overlay = new FrameLayout(this);
        overlay.setBackgroundColor(0xCC000000);
        LinearLayout card = YtTheme.col(this);
        card.setBackground(YtTheme.stroke(YtTheme.BG, YtTheme.LINE, 12, this));
        card.setPadding(YtTheme.dp(this, 8), YtTheme.dp(this, 7),
                YtTheme.dp(this, 8), YtTheme.dp(this, 8));
        LinearLayout head = YtTheme.row(this);
        head.addView(YtTheme.bold(this, heading, 10.5f, YtTheme.TEXT),
                YtTheme.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView close = YtTheme.text(this, "关闭", 8.5f, YtTheme.ACCENT);
        close.setOnClickListener(v -> closePanel());
        head.addView(close);
        card.addView(head);
        ScrollView sc = new ScrollView(this);
        sc.setVerticalScrollBarEnabled(false);
        sc.addView(content);
        card.addView(sc, YtTheme.lp(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        lp.setMargins(YtTheme.dp(this, 5), YtTheme.dp(this, 5),
                YtTheme.dp(this, 5), YtTheme.dp(this, 5));
        overlay.addView(card, lp);
        panelHost.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void closePanel() {
        if (overlay != null) {
            panelHost.removeView(overlay);
            overlay = null;
        }
    }

    private static String mmss(long ms) {
        long s = Math.max(0, ms / 1000);
        long h = s / 3600, m = (s % 3600) / 60, sec = s % 60;
        if (h > 0) return String.format(Locale.US, "%d:%02d:%02d", h, m, sec);
        return String.format(Locale.US, "%d:%02d", m, sec);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    /* ---------------- 生命周期 ---------------- */

    @Override
    protected void onPause() {
        super.onPause();
        // 故意不暂停播放：退到后台 / 息屏继续放声音（有 WakeLock + WifiLock）
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUi();
        if (mp != null && prepared && !mp.isPlaying() && playBtn.getText().toString().equals("❚❚")) {
            try {
                mp.start();
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public void onBackPressed() {
        if (overlay != null) {
            closePanel();
            return;
        }
        if (ctrl.getVisibility() != View.VISIBLE) {
            ctrl.setVisibility(View.VISIBLE);
        }
        finish();
    }

    @Override
    protected void onDestroy() {
        released = true;
        token++;
        token2++;
        token3++;
        io.shutdownNow();
        releasePlayer();
        super.onDestroy();
    }
}
