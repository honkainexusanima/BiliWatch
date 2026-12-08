package com.bili.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.net.Uri;
import java.io.IOException;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.HashMap;
import java.util.Map;

/** 播放页：MediaPlayer + TextureView，带请求头（CDN 需要 Referer）。 */
public class PlayerActivity extends Activity {
    private FrameLayout frame;
    private TextureView texture;
    private Surface surface;
    private MediaPlayer player;
    private SeekBar bar;
    private TextView timeTv;
    private TextView playTv;
    private TextView speedTv;
    private TextView qualityTv;
    private TextView bufferTv;
    private volatile boolean streaming;
    private volatile boolean buffering;
    private String attachKey;
    private LinearLayout overlay;
    private LinearLayout topBar;

    private long aid;
    private long cid;
    private String bvid = "";
    private String title = "视频";
    private int qn = 32;
    private float speed = 1f;
    private boolean prepared;
    private int pendingSeek = 0;
    private boolean controlsVisible = true;
    private boolean landscape;
    private Models.PlayInfo info;
    private DanmakuLayer dmLayer;
    private TextView dmBtn;
    private java.util.List<Models.Danmaku> danmakus = new java.util.ArrayList<>();
    private boolean dmOn = true;
    private int videoW;
    private int videoH;
    private boolean audioMode;
    private int skipStart;
    private int skipEnd;
    private int queueIdx = -1;
    private boolean fromLocal;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable hideControls = () -> setControls(false);
    private int lastTickPos;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            outroCheck();
            updateProgress();
            try {
                if (player != null && prepared) {
                    int pos = player.getCurrentPosition();
                    if (pos - lastTickPos > 400 && buffering) {
                        buffering = false;
                        if (bufferTv != null) bufferTv.setVisibility(View.GONE);
                    }
                    lastTickPos = pos;
                }
            } catch (Throwable ignored) {
            }
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Ui.applyMetrics(this);
        aid = getIntent().getLongExtra("aid", 0);
        cid = getIntent().getLongExtra("cid", 0);
        bvid = getIntent().getStringExtra("bvid");
        qn = getIntent().getIntExtra("qn", Prefs.getInt("quality", 32));
        String t = getIntent().getStringExtra("title");
        if (t != null && !t.isEmpty()) title = t;
        queueIdx = getIntent().getIntExtra("queueIndex", -1);
        fromLocal = getIntent().hasExtra("local_uri");
        skipStart = Prefs.getInt("skip_start", 0);
        skipEnd = Prefs.getInt("skip_end", 0);
        setContentView(build());
        open();
    }

    private View build() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);

        frame = new FrameLayout(this);
        frame.setBackgroundColor(0xFF000000);
        texture = new TextureView(this);
        texture.setOpaque(true);
        texture.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override
            public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
                if (surface != null) surface.release();
                surface = new Surface(st);
                attach();
            }

            @Override
            public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) {
                fitVideo();
            }

            @Override
            public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
                release();
                if (surface != null) {
                    surface.release();
                    surface = null;
                }
                return true;
            }

            @Override
            public void onSurfaceTextureUpdated(SurfaceTexture st) {
            }
        });
        texture.setOnClickListener(v -> setControls(true));
        frame.addView(texture, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(frame, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        bufferTv = Ui.text(this, "", 9, 0xFFFFFFFF);
        bufferTv.setGravity(Gravity.CENTER);
        bufferTv.setBackground(Ui.stroke(0x66000000, 0x33FFFFFF, 9, this));
        bufferTv.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4));
        bufferTv.setVisibility(View.GONE);
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        blp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        blp.topMargin = Ui.dp(this, 40);
        root.addView(bufferTv, blp);

        dmLayer = new DanmakuLayer(this, this);
        dmLayer.setClickable(false);
        dmLayer.setFocusable(false);
        root.addView(dmLayer, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        overlay = Ui.col(this);
        overlay.setBackgroundColor(0x00000000);

        topBar = Ui.row(this);
        topBar.setBackground(Ui.scrim(true, this));
        topBar.setPadding(Ui.dp(this, 4), Ui.dp(this, 5), Ui.dp(this, 6), Ui.dp(this, 10));
        TextView back = Ui.text(this, "‹", 17, 0xFFFFFFFF);
        back.setGravity(Gravity.CENTER);
        back.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
        back.setOnClickListener(v -> finish());
        topBar.addView(back, Ui.lp(Ui.dp(this, 26), Ui.dp(this, 26)));
        TextView titleTv = Ui.text(this, Ui.ellipsis(title, 24), 9, 0xFFFFFFFF);
        titleTv.setSingleLine(true);
        topBar.addView(titleTv, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView audioBtn = Ui.text(this, "听", 9, 0xFFFFFFFF);
        audioBtn.setGravity(Gravity.CENTER);
        audioBtn.setBackground(Ui.stroke(0x22FFFFFF, 0x44FFFFFF, 8, this));
        audioBtn.setOnClickListener(v -> toggleAudio());
        topBar.addView(audioBtn, Ui.lp(Ui.dp(this, 24), Ui.dp(this, 24)));
        TextView saveBtn = Ui.text(this, "存", 9, 0xFFFFFFFF);
        saveBtn.setGravity(Gravity.CENTER);
        saveBtn.setBackground(Ui.stroke(0x22FFFFFF, 0x44FFFFFF, 8, this));
        saveBtn.setOnClickListener(v -> chooseDownload());
        LinearLayout.LayoutParams slp = Ui.lp(Ui.dp(this, 24), Ui.dp(this, 24));
        slp.leftMargin = Ui.dp(this, 4);
        topBar.addView(saveBtn, slp);
        overlay.addView(topBar, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        final float[] swipeDown = {0f};
        root.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
                swipeDown[0] = e.getY();
            } else if (e.getActionMasked() == android.view.MotionEvent.ACTION_UP) {
                float dy = e.getY() - swipeDown[0];
                if (Math.abs(dy) > Ui.dp(this, 46)) {
                    jumpBy(dy < 0 ? 1 : -1);
                }
            }
            return false;
        });

        TextView spacer = new TextView(this);
        spacer.setOnClickListener(v -> toggleControls());
        overlay.addView(spacer, Ui.lp(0, 0, 1));
        overlay.setOnClickListener(v -> toggleControls());

        LinearLayout bottom = Ui.col(this);
        bottom.setBackground(Ui.scrim(false, this));
        bottom.setPadding(Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 6));

        LinearLayout progressRow = Ui.row(this);
        timeTv = Ui.text(this, "00:00 / 00:00", 8, 0xFFFFFFFF);
        bar = new SeekBar(this);
        bar.setMax(1000);
        if (Build.VERSION.SDK_INT >= 21) {
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(0xFFFB7299));
            bar.setThumbTintList(android.content.res.ColorStateList.valueOf(0xFFFB7299));
        }
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser && player != null && prepared) {
                    int total = player.getDuration();
                    player.seekTo((int) ((long) total * progress / 1000));
                }
            }

            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        progressRow.addView(bar, Ui.lp(0, Ui.dp(this, 26), 1));
        timeTv.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        progressRow.addView(timeTv);
        dmBtn = ctrl("弹", v -> toggleDanmaku());
        progressRow.addView(dmBtn, Ui.lp(Ui.dp(this, 22), Ui.dp(this, 24), 0));
        bottom.addView(progressRow);

        LinearLayout btnRow = Ui.row(this);
        btnRow.addView(ctrl("−10s", v -> seekBy(-10)), Ui.lp(0, Ui.dp(this, 30), 1f));
        playTv = ctrl("▶", v -> togglePlay());
        btnRow.addView(playTv, Ui.lp(0, Ui.dp(this, 30), 1.1f));
        btnRow.addView(ctrl("+10s", v -> seekBy(10)), Ui.lp(0, Ui.dp(this, 30), 1f));
        speedTv = ctrl(speedLabel(), v -> pickSpeed());
        btnRow.addView(speedTv, Ui.lp(0, Ui.dp(this, 30), 1.1f));
        qualityTv = ctrl(qualityLabel(), v -> pickQuality());
        btnRow.addView(qualityTv, Ui.lp(0, Ui.dp(this, 30), 1.1f));
        btnRow.addView(ctrl("转屏", v -> rotate()), Ui.lp(0, Ui.dp(this, 30), 1f));
        bottom.addView(btnRow, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 30)));
        overlay.addView(bottom, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        root.addView(overlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private TextView ctrl(String label, View.OnClickListener click) {
        TextView t = Ui.text(this, label, 9, 0xFFFFFFFF);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.stroke(0x22FFFFFF, 0x44FFFFFF, 9, this));
        t.setSingleLine(true);
        t.setPadding(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        lp.setMargins(Ui.dp(this, 2), 0, Ui.dp(this, 2), 0);
        t.setLayoutParams(lp);
        t.setOnClickListener(click);
        return t;
    }

    private void toggleAudio() {
        audioMode = !audioMode;
        Ui.toast(this, audioMode ? "听视频模式：画面已隐藏" : "已切回视频");
        if (frame != null) frame.setVisibility(audioMode ? View.INVISIBLE : View.VISIBLE);
    }

    private void jumpBy(int step) {
        if (PlayQueue.items == null || queueIdx < 0) {
            Ui.toast(this, "这一条没有队列，无法切换");
            return;
        }
        int target = queueIdx + step;
        Models.Video v = PlayQueue.at(target);
        if (v == null) {
            Ui.toast(this, step > 0 ? "已经是最后一个了" : "已经是第一个了");
            return;
        }
        PlayQueue.index = target;
        Intent i = new Intent(this, PlayerActivity.class);
        i.putExtra("aid", v.aid);
        i.putExtra("cid", v.cid);
        i.putExtra("bvid", v.bvid);
        i.putExtra("title", v.title);
        i.putExtra("queueIndex", target);
        i.putExtra("qn", qn);
        startActivity(i);
        overridePendingTransition(0, 0);
        finish();
    }

    private void applySkipAndStart(MediaPlayer mp) {
        try {
            if (skipStart > 0 && mp.getDuration() > skipStart * 1500) {
                mp.seekTo(skipStart * 1000);
            }
        } catch (Throwable ignored) {
        }
    }

    /* ---------------- 播放控制 ---------------- */

    private void open() {
        attachKey = null;
        triedFile.set(false);
        if (aid == 0 || cid == 0) {
            Ui.toast(this, "缺少视频参数");
            finish();
            return;
        }
        Ui.toast(this, "正在取流…");
        updateBuffer("取流中…");
        Ui.bg(() -> {
            try {
                final Models.PlayInfo pi = BiliApi.play(aid, cid, qn);
                info = pi;
                android.util.Log.e("BW", "play qn=" + qn + " got=" + pi.quality + " qual=" + pi.qual);
                try {
                    danmakus = BiliApi.danmaku(cid);
                } catch (Throwable ignored) {
                }
                Ui.ui(() -> {
                    if (dmLayer != null) dmLayer.setItems(danmakus);
                });
                Ui.ui(() -> {
                    if (qualityTv != null) qualityTv.setText(pi.qualityName());
                    if (pi.quality != qn) {
                        Ui.toast(this, "片源只给到 " + pi.qualityName() + "，已按这档播");
                    }
                    if (surface != null) attach();
                });
            } catch (Throwable t) {
                android.util.Log.e("BW", "play fail " + t);
                final String msg = t.getMessage() == null ? "取流失败" : t.getMessage();
                Ui.ui(() -> {
                    Ui.toast(this, msg);
                    finish();
                });
            }
        });
    }

    /** 先落到本地缓存再播；CDN 的 Referer 校验和 TLS 在部分手表系统上会直接断流。 */
    /** upos 链接里的 e 参数带 base64 的 =、+，不转义会直接 403。 */
    private static String safe(String url) {
        int q = url.indexOf('?');
        if (q < 0) return url;
        String head = url.substring(0, q);
        StringBuilder sb = new StringBuilder(head).append('?');
        String[] parts = url.substring(q + 1).split("&");
        for (int i = 0; i < parts.length; i++) {
            int eq = parts[i].indexOf('=');
            if (i > 0) sb.append('&');
            if (eq < 0) { sb.append(parts[i]); continue; }
            sb.append(parts[i], 0, eq).append('=')
              .append(parts[i].substring(eq + 1).replace("=", "%3D").replace("+", "%2B"));
        }
        return sb.toString();
    }

    private final java.util.concurrent.atomic.AtomicBoolean triedFile = new java.util.concurrent.atomic.AtomicBoolean(false);

    /** 供弹幕层读取当前播放位置（毫秒）。 */
    long positionMs() {
        try {
            return player != null && prepared ? player.getCurrentPosition() : 0;
        } catch (Throwable t) {
            return 0;
        }
    }

    private void outroCheck() {
        if (skipEnd <= 0 || player == null || !prepared) return;
        try {
            int dur = player.getDuration();
            int pos = player.getCurrentPosition();
            if (dur > 0 && dur - pos <= skipEnd * 1000 && dur - pos > 0) {
                player.seekTo(dur - 1);
            }
        } catch (Throwable ignored) {
        }
    }

    private void toggleDanmaku() {
        dmOn = !dmOn;
        if (dmLayer != null) dmLayer.setRunning(dmOn);
        if (dmBtn != null) dmBtn.setText(dmOn ? "弹" : "弹×");
        Ui.toast(this, dmOn ? "弹幕开" : "弹幕关");
    }

    /** 简易滚动弹幕层：按播放时间从右向左滚，8 条轨道。 */
    static class DanmakuLayer extends View {
        private final PlayerActivity host;
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final java.util.List<Models.Danmaku> items = new java.util.ArrayList<>();
        private boolean running = true;

        DanmakuLayer(android.content.Context c, PlayerActivity host) {
            super(c);
            this.host = host;
            paint.setTextSize(Ui.sp(c, Prefs.getInt("dm_size", 8)));
            paint.setShadowLayer(2f, 1f, 1f, 0xCC000000);
            setLayerType(LAYER_TYPE_SOFTWARE, null);
        }

        void setItems(java.util.List<Models.Danmaku> l) {
            items.clear();
            if (l != null) items.addAll(l);
            invalidate();
        }

        void setRunning(boolean r) {
            running = r;
            invalidate();
        }

        @Override
        protected void onDraw(android.graphics.Canvas canvas) {
            super.onDraw(canvas);
            if (!running || items.isEmpty() || getWidth() == 0) return;
            float sec = host.positionMs() / 1000f;
            int lanes = Prefs.getInt("dm_lines", 8);
            if (lanes < 2) lanes = 2;
            float laneH = getHeight() * 0.60f / lanes;
            float textSize = paint.getTextSize();
            for (Models.Danmaku d : items) {
                float speedF = Prefs.getInt("dm_speed", 100) / 100f;
                if (speedF <= 0) speedF = 1f;
                if (d.time > sec || sec - d.time > 8 / speedF) continue;
                if (d.mode == 7 || d.mode == 8) continue;
                float prog = (sec - (float) d.time) * speedF / 8f;
                if (prog >= 1f) continue;
                float tw = paint.measureText(d.text);
                float x = getWidth() - prog * (getWidth() + tw);
                int lane = Math.abs((d.text.hashCode() ^ (int) d.time)) % lanes;
                float y = laneH * (lane + 0.85f);
                int alpha = Prefs.getInt("dm_alpha", 100);
                int color = 0xFF000000 | (d.color & 0xFFFFFF);
                color = (color & 0x00FFFFFF) | (((alpha * 255 / 100) & 0xFF) << 24);
                paint.setColor(color);
                canvas.drawText(d.text, x, y, paint);
            }
            postInvalidateDelayed(70);
        }
    }

    private void attachLocal(String uri) {
        if (uri == null || uri.isEmpty()) {
            Ui.toast(this, "本地文件无效");
            finish();
            return;
        }
        releasePlayer();
        try {
            player = new MediaPlayer();
            player.setDataSource(this, android.net.Uri.parse(uri));
            if (surface != null) player.setSurface(surface);
            player.setOnPreparedListener(mp -> {
                prepared = true;
                applySpeed(speed);
                mp.start();
                if (playTv != null) playTv.setText("❚❚");
                fitVideo();
                handler.post(ticker);
            });
            player.setOnCompletionListener(mp -> {
                if (Prefs.getBool("loop_play", false)) {
                    mp.seekTo(0);
                    mp.start();
                } else if (queueIdx >= 0) {
                    jumpBy(1);
                } else {
                    if (playTv != null) playTv.setText("▶");
                }
            });
            player.prepareAsync();
        } catch (Throwable t) {
            Ui.toast(this, "本地文件打不开：" + t.getClass().getSimpleName());
            finish();
        }
    }

    private void attach() {
        if (fromLocal) {
            attachLocal(getIntent().getStringExtra("local_uri"));
            return;
        }
        if (info == null || surface == null) return;
        String key = safe(info.url);
        if (player != null && key.equals(attachKey)) {
            try {
                player.setSurface(surface);
            } catch (Throwable ignored) {
            }
            return;
        }
        attachKey = key;
        if (info.url.startsWith("file:")) {
            attachFile(new java.io.File(info.url.substring(5)));
            return;
        }
        attachStream();
    }

    /** 直连播放（部分设备能直接吃 CDN 链接）。 */
    private void attachStream() {
        if (info == null || surface == null || info.url.isEmpty()) return;
        releasePlayer();
        try {
            player = new MediaPlayer();
            Map<String, String> headers = new HashMap<>();
            headers.put("User-Agent", "Mozilla/5.0 (Linux; Android 8.1.0) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/68.0.3440.106 Mobile Safari/537.36");
            headers.put("Referer", "https://www.bilibili.com/");
            headers.put("Origin", "https://www.bilibili.com");
            // 走本机中转：播放器只认裸链接，UA/Referer 和 Range 交给中转补
            String local = StreamServer.publish(safe(info.url));
            if (local == null) {
                android.util.Log.e("BW", "中转没起来，直连");
                try {
                    java.lang.reflect.Method m = MediaPlayer.class.getMethod(
                            "setDataSource", String.class, Map.class);
                    m.invoke(player, safe(info.url), headers);
                } catch (Throwable ignore) {
                    player.setDataSource(safe(info.url));
                }
            } else {
                player.setDataSource(local);
            }
            player.setSurface(surface);
            player.setOnBufferingUpdateListener((mp, percent) -> {
                if (bufferTv == null || !buffering) return;
                if (percent >= 100) {
                    bufferTv.setVisibility(View.GONE);
                    return;
                }
                bufferTv.setText("缓冲 " + percent + "%");
            });
            player.setOnInfoListener((mp, what, extra) -> {
                if (bufferTv != null) {
                    if (what == MediaPlayer.MEDIA_INFO_BUFFERING_START) {
                        buffering = true;
                        bufferTv.setVisibility(View.VISIBLE);
                        bufferTv.setText("缓冲中…");
                    } else if (what == MediaPlayer.MEDIA_INFO_BUFFERING_END) {
                        buffering = false;
                        bufferTv.setVisibility(View.GONE);
                    }
                }
                return false;
            });
            player.setOnPreparedListener(mp -> {
                android.util.Log.e("BW", "prepared dur=" + mp.getDuration()
                        + " size=" + mp.getVideoWidth() + "x" + mp.getVideoHeight());
                prepared = true;
                streaming = true;
                buffering = false;
                if (bufferTv != null) bufferTv.setVisibility(View.GONE);
                applySpeed(speed);
                if (pendingSeek > 0) {
                    mp.seekTo(pendingSeek);
                    pendingSeek = 0;
                }
                applySkipAndStart(mp);
                mp.start();
                playTv.setText("❚❚");
                fitVideo();
                handler.removeCallbacks(ticker);
                handler.post(ticker);
                autoHide();
            });
            player.setOnVideoSizeChangedListener((mp, w, h) -> {
                videoW = w;
                videoH = h;
                fitVideo();
            });
            player.setOnErrorListener((mp, what, extra) -> {
                streaming = false;
                buffering = false;
                if (bufferTv != null) bufferTv.setVisibility(View.GONE);
                android.util.Log.e("BW", "stream err " + what + "/" + extra);
                if (triedFile.compareAndSet(false, true)) {
                    updateBuffer("重连…");
                    attachStream();
                    return true;
                }
                if (!info.backups.isEmpty()) {
                    info.url = info.backups.remove(0);
                    triedFile.set(false);
                    Ui.toast(this, "换备用线路");
                    attachStream();
                    return true;
                }
                Ui.toast(this, "这条线路播不动，点「清晰度」换一档试试");
                return true;
            });
            player.prepareAsync();
        } catch (Throwable t) {
            Ui.toast(this, "播放失败：" + t.getMessage());
        }
    }

    private void attachFile(java.io.File f) {
        releasePlayer();
        try {
            player = new MediaPlayer();
            player.setDataSource(f.getAbsolutePath());
            player.setSurface(surface);
            player.setOnPreparedListener(mp -> {
                prepared = true;
                applySpeed(speed);
                if (pendingSeek > 0) {
                    mp.seekTo(pendingSeek);
                    pendingSeek = 0;
                }
                mp.start();
                playTv.setText("❚❚");
                fitVideo();
                handler.removeCallbacks(ticker);
                handler.post(ticker);
                autoHide();
            });
            player.setOnCompletionListener(mp -> {
                playTv.setText("▶");
                handler.removeCallbacks(ticker);
                setControls(true);
            });
            player.setOnVideoSizeChangedListener((mp, w, h) -> {
                videoW = w;
                videoH = h;
                fitVideo();
            });
            player.setOnErrorListener((mp, what, extra) -> {
                if (!info.backups.isEmpty()) {
                    String alt = info.backups.remove(0);
                    info.url = alt;
                    Ui.toast(this, "主线路失败，切换备用线路");
                    attach();
                    return true;
                }
                Ui.toast(this, "播放失败：" + what + "/" + extra);
                playTv.setText("▶");
                return true;
            });
            player.prepareAsync();
        } catch (Throwable t) {
            Ui.toast(this, "播放器初始化失败：" + t.getMessage());
        }
    }

    /** 等比例把画面塞进容器，避免变形。 */
    private void fitVideo() {
        if (texture == null || frame == null) return;
        int cw = frame.getWidth();
        int ch = frame.getHeight();
        if (cw <= 0 || ch <= 0) return;
        if (videoW <= 0 || videoH <= 0) {
            texture.setLayoutParams(new FrameLayout.LayoutParams(cw, ch));
            texture.setTranslationX(0);
            texture.setTranslationY(0);
            return;
        }
        float scale = Math.min((float) cw / videoW, (float) ch / videoH);
        int w = Math.max(1, (int) (videoW * scale));
        int h = Math.max(1, (int) (videoH * scale));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h);
        lp.gravity = Gravity.CENTER;
        texture.setLayoutParams(lp);
    }

    private void togglePlay() {
        if (player == null || !prepared) return;
        try {
            if (player.isPlaying()) {
                player.pause();
                playTv.setText("▶");
                setControls(true);
            } else {
                player.start();
                playTv.setText("❚❚");
                autoHide();
            }
        } catch (Throwable ignored) {
        }
    }

    private void seekBy(int seconds) {
        if (player == null || !prepared) return;
        int pos = player.getCurrentPosition() + seconds * 1000;
        int total = player.getDuration();
        player.seekTo(Math.max(0, Math.min(total, pos)));
        updateProgress();
        autoHide();
    }

    private void updateProgress() {
        if (player == null || !prepared) return;
        try {
            int pos = player.getCurrentPosition();
            int total = player.getDuration();
            if (total > 0) {
                bar.setProgress((int) ((long) pos * 1000 / total));
                timeTv.setText(Ui.dur(pos / 1000) + " / " + Ui.dur(total / 1000));
            }
        } catch (Throwable ignored) {
        }
    }

    private String speedLabel() {
        return String.format(java.util.Locale.US, "%.2f×", speed).replace(".00", ".0").replace(".50", ".5");
    }

    private void updateBuffer(String text) {
        runOnUiThread(() -> {
            if (bufferTv == null) return;
            bufferTv.setText(text);
            bufferTv.setVisibility(View.VISIBLE);
        });
    }

    private String qualityLabel() {
        return info == null ? "清晰度" : info.qualityName();
    }

    private void applySpeed(float s) {
        speed = Math.max(0.5f, Math.min(2f, s));
        if (speedTv != null) speedTv.setText(speedLabel());
        Prefs.set("speed", String.valueOf(speed));
        if (Build.VERSION.SDK_INT < 23 || player == null || !prepared) return;
        try {
            PlaybackParams p = player.getPlaybackParams();
            p.setSpeed(speed);
            player.setPlaybackParams(p);
        } catch (Throwable ignored) {
        }
    }

    private void pickSpeed() {
        String[] items = {"0.5×", "0.75×", "1.0×", "1.25×", "1.5×", "2.0×"};
        float[] values = {0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f};
        int checked = 2;
        for (int i = 0; i < values.length; i++) if (Math.abs(values[i] - speed) < 0.01f) checked = i;
        Sheet.list(this, "播放速度" + (Build.VERSION.SDK_INT < 23 ? "（系统低于 6.0 不支持）" : ""),
                items, checked, which -> applySpeed(values[which]));
    }

    private static final int[] QNS = {16, 32, 64, 74, 80, 112, 116, 120, 125, 126};
    private static final String[] QNAMES = {"360P 省流", "480P 均衡", "720P 清晰", "720P60",
            "1080P 高清", "1080P+ 高码率", "1080P60", "4K 超清", "HDR", "杜比视界"};

    private String qName(int q) {
        for (int i = 0; i < QNS.length; i++) if (QNS[i] == q) return QNAMES[i];
        return q + "P";
    }

    private boolean qAvail(int q) {
        return info == null || info.qual == null || info.qual.isEmpty() || info.qual.contains(q);
    }

    private void pickQuality() {
        if (info == null) {
            Ui.toast(this, "还在取流，稍等");
            return;
        }
        java.util.List<String> names = new java.util.ArrayList<>();
        for (int q : QNS) {
            String n = qName(q);
            if (info.quality == q) n = "✓ " + n;
            else if (!qAvail(q)) n = n + "（不可用）";
            names.add(n);
        }
        int checked = -1;
        for (int i = 0; i < QNS.length; i++) if (QNS[i] == info.quality) checked = i;
        Sheet.list(this, "清晰度 · 当前 " + info.qualityName(), names.toArray(new String[0]),
                checked, which -> {
                    int target = QNS[which];
                    if (info != null && info.quality == target) {
                        Ui.toast(this, "已经是这一档");
                        return;
                    }
                    if (!qAvail(target)) {
                        Ui.toast(this, "这一档当前拿不到（需大会员或片源没有）");
                        return;
                    }
                    qn = target;
                    Prefs.setInt("quality", qn);
                    reopen(target);
                });
    }

    private void reopen(final int target) {
        final int at = player == null || !prepared ? 0 : player.getCurrentPosition();
        releasePlayer();
        info = null;
        attachKey = null;
        triedFile.set(false);
        prepared = false;
        streaming = false;
        if (bufferTv != null) {
            bufferTv.setVisibility(View.VISIBLE);
            bufferTv.setText("切到 " + qName(target) + "…");
        }
        Ui.bg(() -> {
            Models.PlayInfo pi = null;
            String err = null;
            try {
                pi = BiliApi.play(aid, cid, target);
            } catch (Throwable t) {
                err = t.getMessage();
            }
            if (pi == null) {
                final String e = err;
                Ui.ui(() -> {
                    if (bufferTv != null) bufferTv.setVisibility(View.GONE);
                    Ui.toast(this, "切换失败：" + e + "，回到可用档");
                    open();
                });
                return;
            }
            final Models.PlayInfo got = pi;
            info = got;
            Ui.ui(() -> {
                if (qualityTv != null) qualityTv.setText(got.qualityName());
                pendingSeek = at;
                attach();
                if (got.quality != target) {
                    Ui.toast(this, "该档只有 DASH，已回退 " + got.qualityName());
                }
            });
        });
    }

    /* ---------------- 下载到本机 ---------------- */

    private void chooseDownload() {
        if (info == null) {
            Ui.toast(this, "还在取流，稍等");
            return;
        }
        java.util.List<String> names = new java.util.ArrayList<>();
        for (int q : QNS) {
            String n = qName(q);
            if (!qAvail(q)) n = n + "（不可用）";
            names.add(n + " · 存到本机");
        }
        Sheet.list(this, "下载清晰度", names.toArray(new String[0]), -1, which -> {
            int target = QNS[which];
            if (!qAvail(target)) {
                Ui.toast(this, "这一档当前拿不到（需大会员或片源没有）");
                return;
            }
            downloadAt(target);
        });
    }

    private void downloadAt(final int target) {
        Ui.toast(this, "准备下载 " + qName(target) + "…");
        java.io.File base = getExternalFilesDir(null);
        if (base == null) base = getFilesDir();
        final java.io.File dir = new java.io.File(base, "downloads");
        if (!dir.exists() && !dir.mkdirs()) {
            Ui.ui(() -> Ui.toast(this, "建不了下载目录"));
            return;
        }
        Ui.bg(() -> {
            Models.PlayInfo got = null;
            String err = null;
            try {
                got = BiliApi.play(aid, cid, target);
            } catch (Throwable t) {
                err = t.getMessage();
            }
            if (got == null) {
                final String e = err;
                Ui.ui(() -> Ui.toast(this, "取流失败：" + e));
                return;
            }
            final Models.PlayInfo pi = got;
            if (pi.quality != target) {
                Ui.ui(() -> Ui.toast(this, "该档不可用，按 " + pi.qualityName() + " 下载"));
            }
            String name = title.replaceAll("[\\\\/:*?\"<>|]", "_");
            if (name.length() > 32) name = name.substring(0, 32);
            final java.io.File out = new java.io.File(dir,
                    name + "_" + aid + "_" + pi.qualityName() + ".mp4");
            final java.io.File part = new java.io.File(dir, out.getName() + ".part");
            final int[] last = {-1};
            try {
                long sz = StreamServer.download(safe(pi.url), part, (done, total) -> {
                    if (total <= 0) return;
                    int pct = (int) (done * 100 / total);
                    if (pct / 10 == last[0]) return;
                    last[0] = pct / 10;
                    final int p = pct;
                    Ui.ui(() -> Ui.toast(this, "下载 " + p + "%"));
                });
                if (!part.renameTo(out)) {
                    throw new IOException("写不进 " + out.getName());
                }
                Ui.ui(() -> Ui.toast(this, "已存 " + pi.qualityName() + " · "
                        + (sz / 1048576) + "MB，离线缓存页可见"));
            } catch (Throwable t) {
                if (part.exists()) part.delete();
                if (out.exists() && out.length() < 1024) out.delete();
                final String e = t.getMessage();
                Ui.ui(() -> Ui.toast(this, "下载失败：" + e));
            }
        });
    }

    private void rotate() {
        landscape = !landscape;
        setRequestedOrientation(landscape
                ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        handler.postDelayed(this::fitVideo, 300);
        setControls(true);
    }

    /* ---------------- 控件显隐 ---------------- */

    private void toggleControls() {
        setControls(!controlsVisible);
    }

    private void setControls(boolean show) {
        controlsVisible = show;
        overlay.setVisibility(show ? View.VISIBLE : View.INVISIBLE);
        handler.removeCallbacks(hideControls);
        if (show) handler.postDelayed(hideControls, 7000);
    }

    private void autoHide() {
        setControls(true);
    }

    /* ---------------- 生命周期 ---------------- */

    private void releasePlayer() {
        prepared = false;
        streaming = false;
        if (player != null) {
            try {
                player.reset();
            } catch (Throwable ignored) {
            }
            try {
                player.release();
            } catch (Throwable ignored) {
            }
            player = null;
        }
    }

    private void release() {
        releasePlayer();
        handler.removeCallbacks(ticker);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (Prefs.getBool("bg_play", false)) return;
        if (player != null && prepared) {
            try {
                if (player.isPlaying()) player.pause();
                playTv.setText("▶");
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    protected void onDestroy() {
        release();
        StreamServer.release();
        if (surface != null) {
            surface.release();
            surface = null;
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (landscape) {
            landscape = false;
            setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            return;
        }
        super.onBackPressed();
    }
}
