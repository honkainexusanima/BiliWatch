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
