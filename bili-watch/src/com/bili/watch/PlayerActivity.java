package com.bili.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.net.Uri;
import java.io.File;
import java.io.IOException;
import android.os.Build;
import android.os.Bundle;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.HashMap;
import java.util.Map;

/** 播放页：MediaPlayer + TextureView，带请求头（CDN 需要 Referer）。 */
public class PlayerActivity extends Activity {
    /** YouTube 模式仍复用本播放页外壳，只把画面换成官方 IFrame Player。 */
    private boolean ytMode;
    /** 非空表示这是直播/串流模式，走系统播放器，不碰 B 站接口。 */
    private String liveUrl;
    private String livePlaying;
    private TextView recTv;
    private FrameLayout frame;
    private TextureView texture;
    private ImageView coverView;
    private Surface surface;
    private MediaPlayer player;
    private SeekBar bar;
    private boolean scrubbing;
    private int scrubTo;
    private TextView timeTv;
    /** 高能进度条：按已解析弹幕的疏密画一条热度带。 */
    private HeatBar heatBar;
    private android.widget.FrameLayout playTv;
    private TextView speedTv;
    private FrameLayout audioBtn;
    private TextView qualityTv;
    private TextView bufferTv;
    private volatile boolean streaming;
    private volatile boolean buffering;
    private String bufferPrefix = "缓冲中";
    private long rxMark = -1;
    private long rxTime = 0;
    private String attachKey;
    private LinearLayout overlay;
    private FrameLayout lyricBtn;
    private LinearLayout topBar;
    private TextView clockTv;
    private TextView battTv;
    private int battPct = -1;
    private boolean lowBattShown;
    private LinearLayout bottom;
    /* 手势：双击播放暂停、横滑调进度、左亮度右音量、放大后上下滑拖动、双击复位、长按 2× */
    private static final int G_NONE = -1, G_UNDECIDED = 0, G_SEEK = 1, G_BRIGHT = 2, G_VOL = 3,
            G_PAN = 4, G_LONG = 6;
    private int gestureMode = G_NONE;
    private float downX, downY, lastX, lastY;
    private long downMs;
    private int downPos, seekTargetPx;
    private float brightBase = 0.6f;
    private float zoom = 1f, panX, panY;
    private boolean mirrored;
    private long lastTapMs;
    private float lastTapX, lastTapY;
    private float longSpeedBackup = 1f;
    private TextView hintTv;
    private Runnable longPressRun, tapPending;

    private long aid;
    private TextView titleTv;
    private java.util.List<Models.Page> parts;
    private java.util.List<String> partBvids = new java.util.ArrayList<>();
    private long season = 0;
    private int partIndex = 0;
    /** 当前播放的取流链接，用于「退出即删缓存」。 */
    private String playCacheUrl;
    private long cid;
    private long graphVersion = 0;
    private long edgeId = 0;
    private LinearLayout choiceBox;
    private String bvid = "";
    private String title = "视频";
    /** 音乐模式：从「在线音乐」进来，带歌名/歌手/音源，播放页会自动拉歌词并滚动显示。 */
    private boolean musicMode;
    private String musicTitle = "", musicArtist = "", musicId = "";
    private int musicSrc;
    private LinearLayout lyricBox;
    private TextView lyrPrevTv, lyrCurTv, lyrNextTv;
    private final java.util.List<long[]> lyrTimes = new java.util.ArrayList<>();
    private final java.util.List<String> lyrLines = new java.util.ArrayList<>();
    private int lyrIdx = -1;
    private boolean lyricOn = true;
    private int qn = 32;
    private float speed = 1f;
    private AudioManager amFocus;
    private boolean focusGained;
    private boolean resumeOnGain;
    private android.media.session.MediaSession session;
    /** 后台播时把画面摘下，回前台再接上。 */
    private boolean surfaceDetached;
    private boolean bgUp;
    private android.content.BroadcastReceiver noisyRx;
    private final AudioManager.OnAudioFocusChangeListener focusL =
            new AudioManager.OnAudioFocusChangeListener() {
                @Override
                public void onAudioFocusChange(int ch) {
                    try {
                        if (ch == AudioManager.AUDIOFOCUS_LOSS) {
                            resumeOnGain = false;
                            focusPause();
                            // 被别的播放器抢走焦点：后台通知同步成"已暂停"，别显示还在放
                            if (bgUp) showPlayNotif();
                        } else if (ch == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                                || ch == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
                            if (player != null && prepared && player.isPlaying()) {
                                resumeOnGain = true;
                                focusPause();
                                if (bgUp) showPlayNotif();
                                Ui.toast(PlayerActivity.this, "被其他声音打断，先暂停");
                            }
                        } else if (ch == AudioManager.AUDIOFOCUS_GAIN) {
                            if (resumeOnGain) {
                                resumeOnGain = false;
                                focusPlay();
                                if (bgUp) showPlayNotif();
                            }
                        }
                    } catch (Throwable ignored) {
                    }
                }
            };
    private boolean audioOnly;
    private long resumeTarget;
    private int tickCount;
    private int saveTick;
    private boolean prepared;
    private int pendingSeek = 0;
    private boolean controlsVisible = true;
    private boolean landscape;
    private Models.PlayInfo info;
    private DanmakuLayer dmLayer;
    private FrameLayout dmBtn;
    private java.util.List<Models.Danmaku> danmakus = new java.util.ArrayList<>();
    private boolean dmOn = Prefs.getBool("dm_on", true);
    /* 侧栏：弹幕开关 / 发弹幕 / 听视频 / 字幕 */
    private FrameLayout dock;
    private boolean foldOpen = false;
    private FrameLayout subBtn;
    private TextView subTv;
    private FrameLayout.LayoutParams subLp;
    private java.util.List<String[]> subLangs;
    /* 多字幕对照：最多同时 2 条，subTracks 与 subSel 顺序一一对应 */
    private final java.util.List<String[]> subSel = new java.util.ArrayList<>();
    private final java.util.List<java.util.List<String[]>> subTracks = new java.util.ArrayList<>();
    private String subKey = "";
    private String subWant = "";
    private String subLast = "";
    private String subPick = Prefs.get("sub_pick", "");
    private boolean subAuto = Prefs.getBool("sub_auto", true);

    /* A-B 复读 / 锁屏 */
    private FrameLayout abBtn;
    private FrameLayout lockBtn;
    private int abA = -1, abB = -1;
    private boolean lockTouch;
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
    private int lastReported = -1;
    private int battTick;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            abCheck();
            outroCheck();
            updateProgress();
            updateLyric();
            if (clockTv != null) clockTv.setText(hhmm());
            if (++battTick % 4 == 0) updateBattery();
            if (++tickCount % 10 == 0) savePos();
            if (tickCount % 60 == 0) reportWatch();
            try {
                if (player != null && prepared) {
                    int pos = player.getCurrentPosition();
                    if (pos - lastTickPos > 400 && buffering) {
                        buffering = false;
                        if (bufferTv != null) bufferTv.setVisibility(View.GONE);
                        applyDanmakuVisibility();
                    }
                    lastTickPos = pos;
                }
            } catch (Throwable ignored) {
            }
            if (tickCount % 2 == 0) syncNow();
            handler.postDelayed(this, 500);
        }
    };

    /* ---------------- 播放器在后台“人间蒸发”的兜底 ----------------
     * 手表上内存一紧，播放器 Activity 可能被系统回收；它一被回收音频其实也该停，
     * 但前台服务、通知、锁屏会话有可能残留，用户就看到“声音还在、界面没了”。
     * 这里登记当前存活的播放器实例与播放状态，主界面据此显示「正在播放」条，
     * 通知栏的「关闭」也能直接把它彻底停掉，而不是只发一个暂停指令。
     */
    private static volatile java.lang.ref.WeakReference<PlayerActivity> NOW_REF =
            new java.lang.ref.WeakReference<>(null);
    private static volatile String nowTitle = "";
    private static volatile boolean nowPlaying;
    private static volatile boolean nowBehind;

    /** 是否还有声音在放（主界面用来显示“正在播放”条）。 */
    public static boolean liveOn() {
        return nowPlaying && NOW_REF.get() != null;
    }

    public static String liveName() {
        return nowTitle;
    }

    /** 播放器是否在后台（界面不可见但仍在放）。 */
    public static boolean nowBehind() {
        return nowBehind;
    }

    /** 把还活着的播放器拉回前台；已经不在了就返回 false。 */
    public static boolean bringBack(android.content.Context c) {
        PlayerActivity a = NOW_REF.get();
        if (a == null) return false;
        try {
            Intent i = new Intent(c, PlayerActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP
                    | Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 彻底停掉（暂停 + 释放 + 关通知 + 关服务）。通知栏“关闭”、主界面“停止”都走这里。 */
    public static void hardStop() {
        PlayerActivity a = NOW_REF.get();
        if (a != null) {
            a.runOnUiThread(a::stopAllAndFinish);
            return;
        }
        nowPlaying = false;
        nowBehind = false;
    }

    private void stopAllAndFinish() {
        try {
            if (player != null && prepared) {
                try {
                    player.pause();
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
        nowPlaying = false;
        nowBehind = false;
        cancelPlayNotif();
        PlayService.stop(this);
        release();
        finish();
    }

    private void syncNow() {
        try {
            boolean on = player != null && prepared && player.isPlaying();
            nowPlaying = on;
            if (!on && NOW_REF.get() == null) nowBehind = false;
        } catch (Throwable ignored) {
            nowPlaying = false;
        }
    }

    private boolean gestureActive;

    /** 触摸统一走这里：控件隐藏时全部交给手势；控件显示时只有画面中段交给手势，上下留给按钮。 */
    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (lockTouch) {
            if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
                showHint("长按 1.5 秒解锁");
                handler.removeCallbacks(unlockRun);
                handler.postDelayed(unlockRun, 1500);
            } else if (ev.getActionMasked() == MotionEvent.ACTION_UP
                    || ev.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                handler.removeCallbacks(unlockRun);
            }
            return true;
        }
        if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
            View dv = getWindow().getDecorView();
            float y = ev.getY();
            gestureActive = (!controlsVisible
                    || (y > Ui.dp(this, 44) && y < dv.getHeight() - Ui.dp(this, 52)));
        }
        if (gestureActive && dock != null && dock.getVisibility() == View.VISIBLE) {
            int[] loc = new int[2];
            dock.getLocationOnScreen(loc);
            float tol = Ui.dp(this, 5);
            if (ev.getRawX() >= loc[0] - tol && ev.getRawX() <= loc[0] + dock.getWidth() + tol
                    && ev.getRawY() >= loc[1] - tol && ev.getRawY() <= loc[1] + dock.getHeight() + tol) {
                gestureActive = false;
            }
        }
        if (gestureActive) return gestureEvent(getWindow().getDecorView(), ev);
        return super.dispatchTouchEvent(ev);
    }

    /** 申请音频焦点：来电、别的应用放歌时自动让出。 */
    private void grabFocus() {
        try {
            if (amFocus == null) amFocus = (AudioManager) getSystemService(AUDIO_SERVICE);
            if (amFocus == null) return;
            int r = amFocus.requestAudioFocus(focusL, AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN);
            focusGained = r == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        } catch (Throwable ignored) {
        }
    }

    private void dropFocus() {
        try {
            if (amFocus != null && focusGained) amFocus.abandonAudioFocus(focusL);
        } catch (Throwable ignored) {
        }
        focusGained = false;
    }

    private void focusPause() {
        try {
            if (player != null && prepared && player.isPlaying()) {
                player.pause();
                setPlayGlyph(false);
            }
        } catch (Throwable ignored) {
        }
    }

    private void focusPlay() {
        try {
            if (player != null && prepared && !player.isPlaying()) {
                player.start();
                setPlayGlyph(true);
            }
        } catch (Throwable ignored) {
        }
    }

    /** 拔耳机、蓝牙断开就暂停，别让声音从外放漏出来。 */
    private void initAudio() {
        try {
            amFocus = (AudioManager) getSystemService(AUDIO_SERVICE);
            noisyRx = new android.content.BroadcastReceiver() {
                @Override
                public void onReceive(android.content.Context c, Intent i) {
                    if (i == null || i.getAction() == null) return;
                    if (AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(i.getAction())) {
                        if (player != null && prepared && player.isPlaying()) {
                            player.pause();
                            setPlayGlyph(false);
                            setControls(true);
                            Ui.toast(PlayerActivity.this, "耳机断开了，已暂停");
                        }
                    }
                }
            };
            registerReceiver(noisyRx,
                    new android.content.IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
        } catch (Throwable ignored) {
        }
    }

    /** 锁屏 / 蓝牙耳机上的播放键也能控制，和系统其他播放器一样。 */
    private void initSession() {
        try {
            session = new android.media.session.MediaSession(this, "biliwatch");
            session.setCallback(new android.media.session.MediaSession.Callback() {
                @Override
                public void onPlay() {
                    focusPlay();
                }

                @Override
                public void onPause() {
                    focusPause();
                }

                @Override
                public void onSkipToNext() {
                    jumpBy(1);
                }

                @Override
                public void onSkipToPrevious() {
                    jumpBy(-1);
                }

                @Override
                public void onSeekTo(long pos) {
                    seekToMs((int) pos);
                }

                @Override
                public void onStop() {
                    focusPause();
                }
            });
            session.setActive(true);
            updateMeta();
        } catch (Throwable ignored) {
        }
    }

    private void updateMeta() {
        try {
            if (session == null) return;
            session.setMetadata(new android.media.MediaMetadata.Builder()
                    .putString(android.media.MediaMetadata.METADATA_KEY_TITLE,
                            title == null || title.isEmpty() ? "BiliWatch" : title)
                    .putString(android.media.MediaMetadata.METADATA_KEY_ARTIST, "BiliWatch")
                    .putLong(android.media.MediaMetadata.METADATA_KEY_DURATION,
                            player == null ? 0 : Math.max(0, player.getDuration()))
                    .build());
        } catch (Throwable ignored) {
        }
    }

    public static final String EXTRA_CMD = "play_cmd";
    private static final String PLAY_CH = "bw_play";
    private static final int PLAY_ID = 4321;

    /** 通知栏暂停/继续按钮把指令带回播放器。 */
    private void applyCmd() {
        String c = getIntent().getStringExtra(EXTRA_CMD);
        if (c == null) return;
        getIntent().removeExtra(EXTRA_CMD);
        try {
            if ("pause".equals(c) && player != null && prepared) {
                player.pause();
                setPlayGlyph(false);
                dropFocus();
            } else if ("play".equals(c) && player != null && prepared) {
                player.start();
                setPlayGlyph(true);
                grabFocus();
            } else if ("toggle".equals(c)) {
                togglePlay();
            } else if ("next".equals(c)) {
                jumpBy(1);
            } else if ("prev".equals(c)) {
                jumpBy(-1);
            } else if ("stop".equals(c)) {
                focusPause();
                finish();
            }
        } catch (Throwable ignored) {
        }
    }

    private android.app.PendingIntent flags(Intent i, int code) {
        int f = android.app.PendingIntent.FLAG_UPDATE_CURRENT;
        if (android.os.Build.VERSION.SDK_INT >= 23) f |= android.app.PendingIntent.FLAG_IMMUTABLE;
        return android.app.PendingIntent.getActivity(this, code, i, f);
    }

    private Intent backIntent() {
        Intent i = new Intent(this, PlayerActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        i.putExtra("aid", aid);
        i.putExtra("cid", cid);
        i.putExtra("bvid", bvid);
        i.putExtra("title", title);
        return i;
    }

    private void showPlayNotif() {
        // 前台服务 + MediaSession：熄屏/切后台继续放，锁屏上能暂停、换集
        try {
            boolean playing = player != null && prepared && player.isPlaying();
            android.media.session.MediaSession.Token tok = session == null ? null : session.getSessionToken();
            PlayService.start(this, title == null || title.isEmpty() ? "BiliWatch" : title, tok, playing);
        } catch (Throwable ignored) {
        }
    }

    private void cancelPlayNotif() {
        try {
            PlayService.stop(this);
        } catch (Throwable ignored) {
        }
        try {
            android.app.NotificationManager nm =
                    (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(PLAY_ID);
        } catch (Throwable ignored) {
        }
        bgUp = false;
    }

    @Override
    protected void onResume() {
        super.onResume();
        nowBehind = false;
        NOW_REF = new java.lang.ref.WeakReference<>(this);
        if (ytMode) return;
        cancelPlayNotif();
        if (surfaceDetached) {
            surfaceDetached = false;
            try {
                if (player != null && surface != null) player.setSurface(surface);
            } catch (Throwable ignored) {
            }
        }
        applyCmd();
    }

    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Prefs.getBool("keep_screen", true)) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        Ui.applyMetrics(this);
        ensureMediaToken();
        String yt = getIntent().getStringExtra("youtube_id");
        if (yt != null && !yt.isEmpty()) {
            setupYoutube(yt);
            return;
        }
        initAudio();
        initSession();
        ImageLoader.clear();
        aid = getIntent().getLongExtra("aid", 0);
        bvid = getIntent().getStringExtra("bvid");
        if (bvid == null) bvid = "";
        cid = getIntent().getLongExtra("cid", 0);
        season = getIntent().getLongExtra("season", 0);
        qn = getIntent().getIntExtra("qn", Prefs.qn(this));
        speed = Ui.readSpeed();
        audioOnly = Prefs.getBool("audio_only", false)
                || getIntent().getBooleanExtra("audio_first", false);
        String t = getIntent().getStringExtra("title");
        if (t != null && !t.isEmpty()) title = t;
        queueIdx = getIntent().getIntExtra("queueIndex", -1);
        readResume();
        graphVersion = getIntent().getLongExtra("graph", 0);
        edgeId = getIntent().getLongExtra("edge", 0);
        fromLocal = getIntent().hasExtra("local_uri");
        liveUrl = getIntent().getStringExtra("stream_url");
        if (liveUrl != null && liveUrl.isEmpty()) liveUrl = null;
        String mt = getIntent().getStringExtra("music_title");
        if (mt != null && !mt.isEmpty()) {
            musicMode = true;
            musicTitle = mt;
            String ma = getIntent().getStringExtra("music_artist");
            if (ma != null) musicArtist = ma;
            String mi = getIntent().getStringExtra("music_id");
            if (mi != null) musicId = mi;
            musicSrc = getIntent().getIntExtra("music_src", 0);
            audioOnly = true;                    // 听歌不用画面
            lyricOn = Prefs.getBool("lyric_on", true);
        }
        skipStart = Prefs.getInt("skip_start", 0);
        skipEnd = Prefs.getInt("skip_end", 0);
        boolean nothing = liveUrl == null && !fromLocal && aid == 0 && bvid.isEmpty()
                && !musicMode;
        if (nothing) {
            // 从通知/最近任务点进来但已经没有播放内容：别给一张不能操作的空白播放器
            PlayService.stop(this);
            nowPlaying = false;
            nowBehind = false;
            Ui.toast(this, "没有正在播放的内容");
            finish();
            return;
        }
        NOW_REF = new java.lang.ref.WeakReference<>(this);
        nowTitle = title == null ? "" : title;
        if (musicMode && musicTitle != null) nowTitle = musicTitle;
        setContentView(build());
        applyOrient();
        loadParts();
        open();
        if (musicMode) loadLyrics();
    }

    /** YouTube 交给扩展包的原生播放器（1.3 起扩展不再用 WebView），主应用只负责转场。 */
    private void setupYoutube(String id) {
        ytMode = true;
        YoutubeExtActivity.open(this, id);
        finish();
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

        hintTv = Ui.text(this, "", 9, 0xFFFFFFFF);
        hintTv.setGravity(Gravity.CENTER);
        hintTv.setBackground(Ui.stroke(0x77000000, 0x44FFFFFF, 9, this));
        hintTv.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4));
        hintTv.setVisibility(View.GONE);
        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        hlp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        hlp.topMargin = Ui.dp(this, 66);
        root.addView(hintTv, hlp);
        Ui.noCopy(hintTv);

        dmLayer = new DanmakuLayer(this, this);
        dmLayer.setClickable(false);
        dmLayer.setFocusable(false);
        root.addView(dmLayer, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        subTv = Ui.bold(this, "", 10, 0xFFFFFFFF);
        subTv.setSingleLine(false);
        subTv.setMaxLines(3);
        subTv.setGravity(Gravity.CENTER);
        subTv.setBackground(Ui.stroke(0x77000000, 0x22FFFFFF, 7, this));
        subTv.setPadding(Ui.dp(this, 5), Ui.dp(this, 3), Ui.dp(this, 5), Ui.dp(this, 3));
        subTv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.sp(this, subFontPx()));
        applySubStyle();
        subTv.setVisibility(View.GONE);
        subLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        subLp.gravity = Gravity.BOTTOM;
        subLp.bottomMargin = Ui.dp(this, 8);
        subLp.leftMargin = Ui.dp(this, 10);
        subLp.rightMargin = Ui.dp(this, 34);
        root.addView(subTv, subLp);

        overlay = Ui.col(this);
        overlay.setBackgroundColor(0x00000000);

        topBar = Ui.row(this);
        topBar.setBackground(Ui.scrim(true, this));
        topBar.setPadding(Ui.dp(this, 4), Ui.dp(this, 5), Ui.dp(this, 6), Ui.dp(this, 10));
        android.widget.FrameLayout back = Ui.navIcon(this, "back", 24, 0xFFFFFFFF);
        back.setOnClickListener(v -> finish());
        topBar.addView(back, Ui.lp(Ui.dp(this, 28), Ui.dp(this, 28)));
        titleTv = Ui.text(this, Ui.ellipsis(title, 24), 9, 0xFFFFFFFF);
        titleTv.setSingleLine(true);
        titleTv.setOnClickListener(v -> videoMenu());
        Ui.longPress(titleTv, v -> {
            copyText(title == null ? bvid : title);
            Ui.toast(this, "标题已复制");
            return true;
        });
        topBar.addView(titleTv, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        clockTv = Ui.text(this, hhmm(), 8, 0xCCFFFFFF);
        clockTv.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        topBar.addView(clockTv);
        battTv = Ui.text(this, "", 8, 0xCCFFFFFF);
        battTv.setPadding(Ui.dp(this, 2), 0, Ui.dp(this, 4), 0);
        battTv.setVisibility(View.GONE);
        topBar.addView(battTv);
        FrameLayout mirrorBtn = Ui.iconBox(this, "镜", 8, 0xFFFFFFFF);
        mirrorBtn.setOnClickListener(v -> toggleMirror());
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                Ui.dp(this, 28), Ui.dp(this, 28));
        mlp.setMargins(Ui.dp(this, 3), 0, 0, 0);
        topBar.addView(mirrorBtn, mlp);
        FrameLayout saveBtn = Ui.iconBox(this, "存", 8, 0xFFFFFFFF);
        saveBtn.setOnClickListener(v -> chooseDownload());
        LinearLayout.LayoutParams slp = Ui.lp(Ui.dp(this, 28), Ui.dp(this, 28));
        slp.leftMargin = Ui.dp(this, 4);
        topBar.addView(saveBtn, slp);
        overlay.addView(topBar, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        final float[] swipeDown = {0f};
        android.view.View.OnTouchListener swipeL = (v, e) -> {
            if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
                swipeDown[0] = e.getY();
            } else if (e.getActionMasked() == android.view.MotionEvent.ACTION_UP) {
                float dy = e.getY() - swipeDown[0];
                if (Math.abs(dy) > Ui.dp(this, 46)) {
                    jumpBy(dy < 0 ? 1 : -1);
                }
            }
            return false;
        };
        root.setOnTouchListener(swipeL);
        frame.setOnTouchListener(swipeL);
        texture.setOnTouchListener(swipeL);

        TextView spacer = new TextView(this);
        spacer.setOnClickListener(v -> toggleControls());
        overlay.addView(spacer, Ui.lp(0, 0, 1));
        overlay.setOnClickListener(v -> toggleControls());

        bottom = Ui.col(this);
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
        // 拖动时只预览时间，松手才真正 seek：避免一路拖过去发出十几次请求
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (!fromUser || player == null || !prepared) return;
                int total = 0;
                try {
                    total = player.getDuration();
                } catch (Throwable ignored) {
                }
                if (total <= 0) return;
                scrubTo = (int) ((long) total * progress / 1000);
                timeTv.setText(Ui.dur(scrubTo / 1000) + " / " + Ui.dur(total / 1000));
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) {
                scrubbing = true;
                handler.removeCallbacks(hideControls);
            }

            @Override
            public void onStopTrackingTouch(SeekBar sb) {
                scrubbing = false;
                seekToMs(scrubTo);
                autoHide();
            }
        });
        progressRow.addView(bar, Ui.lp(0, Ui.dp(this, 24), 1));
        timeTv.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        Ui.longPress(timeTv, v -> {
            askSeekTime();
            return true;
        });
        progressRow.addView(timeTv);
        heatBar = new HeatBar(this);
        bottom.addView(heatBar, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 8)));
        bottom.addView(progressRow);

        bottom.addView(buildBarRow(), Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 31)));
        overlay.addView(bottom, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        root.addView(overlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // 歌词层：三行滚动，控件隐藏也留着（听歌时最想看的就这个）
        lyricBox = Ui.col(this);
        lyricBox.setGravity(Gravity.CENTER_HORIZONTAL);
        lyricBox.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        lyricBox.setVisibility(View.GONE);
        lyrPrevTv = Ui.text(this, "", 8.5f, 0x88FFFFFF);
        lyrPrevTv.setSingleLine(true);
        lyrPrevTv.setGravity(Gravity.CENTER);
        lyrCurTv = Ui.bold(this, "", 11f, 0xFFFFFFFF);
        lyrCurTv.setSingleLine(true);
        lyrCurTv.setGravity(Gravity.CENTER);
        lyrNextTv = Ui.text(this, "", 8.5f, 0x88FFFFFF);
        lyrNextTv.setSingleLine(true);
        lyrNextTv.setGravity(Gravity.CENTER);
        lyricBox.addView(lyrPrevTv, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        lyricBox.addView(lyrCurTv, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        lyricBox.addView(lyrNextTv, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        lyricBox.setOnClickListener(v -> openLyricSheet());
        Ui.longPress(lyricBox, v -> {
            toggleLyric();
            return true;
        });
        FrameLayout.LayoutParams lylp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        lylp.gravity = Gravity.BOTTOM;
        lylp.bottomMargin = Ui.dp(this, 62);
        root.addView(lyricBox, lylp);

        dock = buildDock();
        FrameLayout.LayoutParams dockLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        dockLp.gravity = Gravity.TOP;
        dockLp.topMargin = Ui.dp(this, 38);
        dockLp.leftMargin = Ui.dp(this, 2);
        dockLp.rightMargin = Ui.dp(this, 2);
        root.addView(dock, dockLp);

        choiceBox = Ui.col(this);
        choiceBox.setVisibility(View.GONE);
        choiceBox.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.BOTTOM;
        clp.bottomMargin = Ui.dp(this, 58);
        root.addView(choiceBox, clp);

        return root;
    }

    private android.widget.FrameLayout ctrlIcon(String key, View.OnClickListener click) {
        android.widget.FrameLayout box = new android.widget.FrameLayout(this);
        box.setBackground(Ui.stroke(0x22FFFFFF, 0x44FFFFFF, 9, this));
        Ui.fillIcon(box, key, 0xFFFFFFFF);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        lp.setMargins(Ui.dp(this, 2), 0, Ui.dp(this, 2), 0);
        box.setLayoutParams(lp);
        box.setOnClickListener(click);
        return box;
    }

    /** 统一切播放/暂停图形。 */
    private void setPlayGlyph(boolean pause) {
        if (playTv != null) Ui.fillIcon(playTv, pause ? "pause" : "play", 0xFFFFFFFF);
        try {
            if (session == null) return;
            int st = pause ? android.media.session.PlaybackState.STATE_PLAYING
                    : (prepared ? android.media.session.PlaybackState.STATE_PAUSED
                    : android.media.session.PlaybackState.STATE_NONE);
            if (!pause && prepared) st = android.media.session.PlaybackState.STATE_PAUSED;
            session.setPlaybackState(new android.media.session.PlaybackState.Builder()
                    .setActions(android.media.session.PlaybackState.ACTION_PLAY
                            | android.media.session.PlaybackState.ACTION_PAUSE
                            | android.media.session.PlaybackState.ACTION_PLAY_PAUSE
                            | android.media.session.PlaybackState.ACTION_SEEK_TO
                            | android.media.session.PlaybackState.ACTION_SKIP_TO_NEXT
                            | android.media.session.PlaybackState.ACTION_SKIP_TO_PREVIOUS
                            | android.media.session.PlaybackState.ACTION_STOP)
                    .setState(pause ? android.media.session.PlaybackState.STATE_PLAYING : st,
                            player == null ? 0 : player.getCurrentPosition(), speed)
                    .build());
        } catch (Throwable ignored) {
        }
    }

    /** 底栏：按 bar_tokens 生成，个数、顺序、功能都能改，等分宽度。 */
    private LinearLayout buildBarRow() {
        LinearLayout row = Ui.row(this);
        int step = Math.max(3, Math.min(60, Prefs.getInt("seek_step", 10)));
        String toks = Prefs.get("bar_tokens", "seek-,play,seek+,speed,quality,rotate");
        // 直播/电台/网络流多给一个录制键；点播视频录了也没意义，就不塞
        if (liveUrl != null && !toks.contains("rec")) toks = toks + ",rec";
        if (musicMode && !toks.contains("lyric")) toks = toks + ",lyric";
        int n = 0;
        for (String raw : toks.split(",")) {
            View v = barToken(raw.trim(), step);
            if (v == null) continue;
            row.addView(v, Ui.lp(0, Ui.dp(this, 31), 1f));
            n++;
        }
        if (n == 0) {
            playTv = ctrlIcon("play", v -> togglePlay());
            row.addView(playTv, Ui.lp(0, Ui.dp(this, 31), 1f));
        }
        return row;
    }

    private View barToken(String tok, int step) {
        switch (tok) {
            case "seek-":
                return ctrl("−" + step + "s", v -> seekBy(-step));
            case "seek+":
                return ctrl("+" + step + "s", v -> seekBy(step));
            case "play":
                playTv = ctrlIcon("play", v -> togglePlay());
                return playTv;
            case "speed":
                speedTv = ctrl(speedLabel(), v -> pickSpeed());
                return speedTv;
            case "quality":
                qualityTv = ctrl(qualityLabel(), v -> pickQuality());
                Ui.longPress(qualityTv, v -> {
                    pickLine();
                    return true;
                });
                return qualityTv;
            case "rec":
                recTv = ctrl(Recorder.running() ? "停录" : "录制", v -> toggleRec());
                return recTv;
            case "rotate": {
                TextView r = ctrl("转屏", v -> rotate());
                Ui.longPress(r, v -> {
                    pickSleep();
                    return true;
                });
                return r;
            }
            default: {
                View icon = dockToken(tok);
                if (icon == null) return null;
                FrameLayout cell = new FrameLayout(this);
                FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(
                        Ui.dp(this, 23), Ui.dp(this, 23));
                p.gravity = Gravity.CENTER;
                cell.addView(icon, p);
                return cell;
            }
        }
    }

    /** 录当前这路直播/电台流：直接抓流落盘，录完丢到「本地文件 → 录制」里管理。 */
    private void toggleRec() {
        if (Recorder.running()) {
            Recorder.stop();
            Ui.toast(this, "正在收尾，马上保存");
            if (recTv != null) recTv.setText("录制");
            return;
        }
        String u = livePlaying != null ? livePlaying : liveUrl;
        if (u == null || u.isEmpty()) {
            Ui.toast(this, "这路不是直播流，没得录");
            return;
        }
        String ref = getIntent().getStringExtra("stream_referer");
        if (ref == null) ref = "";
        String name = title == null || title.isEmpty() ? "录制" : title;
        Ui.toast(this, "开始录制：" + name);
        if (recTv != null) recTv.setText("停录");
        Recorder.start(this, u, ref, name, new Recorder.Cb() {
            @Override
            public void tick(long bytes, int sec) {
                if (recTv != null && Recorder.running()) {
                    recTv.setText(Ui.dur(sec));
                }
            }

            @Override
            public void done(File f, long bytes) {
                if (recTv != null) recTv.setText("录制");
                Ui.toast(PlayerActivity.this, "已保存 " + f.getName() + "（" + Ui.sizeText(bytes) + "）");
                if (isFinishing()) return;
                new AlertDialog.Builder(PlayerActivity.this)
                        .setMessage("录好了：\n" + f.getName() + "\n" + Ui.sizeText(bytes)
                                + "\n已放到「本地文件 → 录制」")
                        .setPositiveButton("去看看", (d, w) -> {
                            Intent i = new Intent(PlayerActivity.this, FilesActivity.class);
                            i.putExtra("tab", 3);
                            startActivity(i);
                        })
                        .setNegativeButton("继续播", null)
                        .show();
            }

            @Override
            public void fail(String msg) {
                if (recTv != null) recTv.setText("录制");
                Ui.toast(PlayerActivity.this, "录制失败：" + (msg == null ? "未知原因" : msg));
            }
        });
    }

    private void openDetail() {
        if (bvid.isEmpty()) {
            Ui.toast(this, "没有 BV 号");
            return;
        }
        Intent i = new Intent(this, VideoDetailActivity.class);
        i.putExtra("bvid", bvid);
        i.putExtra("cid", cid);
        i.putExtra("title", title);
        startActivity(i);
    }

    private void shareVideo() {
        copyText("https://www.bilibili.com/video/" + bvid);
        Ui.toast(this, "链接已复制");
        if (fromLocal) return;
        Share.register(this, aid);
    }

    private TextView ctrl(String label, View.OnClickListener click) {
        TextView t = Ui.text(this, label, 9, 0xFFFFFFFF);
        Ui.noCopy(t);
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

    /** 读一次系统电量百分比，拿不到返回 -1。 */
    private int readBattery() {
        try {
            android.content.Intent it = registerReceiver(null,
                    new android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED));
            if (it == null) return -1;
            int lv = it.getIntExtra("level", -1);
            int sc = it.getIntExtra("scale", 100);
            if (lv < 0 || sc <= 0) return -1;
            return (int) Math.round(lv * 100.0 / sc);
        } catch (Throwable t) {
            return -1;
        }
    }

    private void updateBattery() {
        int pct = readBattery();
        if (battTv == null) return;
        if (pct < 0) {
            battTv.setVisibility(View.GONE);
            return;
        }
        battPct = pct;
        battTv.setVisibility(View.VISIBLE);
        battTv.setText(pct <= 5 ? pct + "!" : pct + "%");
        battTv.setTextColor(pct <= 5 ? 0xFFFF3B30 : (pct <= 15 ? 0xFFFF6B6B : 0xCCFFFFFF));
        if (pct <= Prefs.getInt("low_batt", 15) && !lowBattShown && prepared
                && Prefs.getBool("low_batt_tip", true)) {
            lowBattShown = true;
            lowBattHint(pct);
        }
    }

    /** 低电量时提示省电：关弹幕 / 降 360P，只弹一次。 */
    private void lowBattHint(final int pct) {
        java.util.List<String> acts = new java.util.ArrayList<>();
        acts.add(dmOn ? "关弹幕省电" : "弹幕已关");
        if (qAvail(16)) acts.add("降到 360P");
        acts.add("不用了");
        Sheet.list(this, "电量 " + pct + "%", acts.toArray(new String[0]), 0, which -> {
            String a = acts.get(which);
            if (a.startsWith("关弹幕") && dmOn) toggleDanmaku();
            else if (a.startsWith("降到 360P")) {
                qn = 16;
                reopen(16);
            }
        });
    }

    /** 复制当前播放位置对应的分享链接（?t=秒）。 */
    private void copyTimeLink() {
        if (bvid.isEmpty()) {
            Ui.toast(this, "没有 BV 号");
            return;
        }
        int sec = player == null ? 0 : Math.max(0, player.getCurrentPosition() / 1000);
        copyText("https://www.bilibili.com/video/" + bvid + "?t=" + sec);
    }

    /** 播放器面板：分辨率、时长、进度、BV/CID、当前倍速与画面模式。 */
    private void showVideoInfo() {
        String fit = new String[]{"按比例适应", "拉伸铺满", "裁切铺满"}[
                Math.max(0, Math.min(2, Prefs.getInt("fit_mode", 0)))];
        StringBuilder b = new StringBuilder();
        if (player != null) {
            b.append("分辨率 ").append(player.getVideoWidth()).append("×")
                    .append(player.getVideoHeight()).append('\n');
            b.append("时长 ").append(Ui.dur(player.getDuration() / 1000)).append('\n');
            b.append("当前 ").append(Ui.dur(player.getCurrentPosition() / 1000))
                    .append(" / ").append(Ui.dur(player.getDuration() / 1000)).append('\n');
        } else {
            b.append("还没开始播放\n");
        }
        b.append("BV ").append(bvid).append('\n');
        b.append("CID ").append(cid).append('\n');
        b.append("倍速 ").append(Ui.speedText(speed)).append('\n');
        b.append("画面 ").append(fit).append('\n');
        b.append("弹幕 ").append(dmOn ? "开" : "关").append(" · 屏蔽词 ")
                .append(Prefs.get("dm_shield", "").isEmpty() ? "无" : Prefs.get("dm_shield", ""));
        Sheet.msg(this, "视频信息", b.toString());
    }

    private String hhmm() {
        return new java.text.SimpleDateFormat("HH:mm", java.util.Locale.CHINA)
                .format(new java.util.Date());
    }

    /** 画面模式：0 适应（默认留边）→ 1 拉伸铺满 → 2 裁切铺满。 */
    private void cycleFit() {
        int m = (Prefs.getInt("fit_mode", 0) + 1) % 3;
        Prefs.setInt("fit_mode", m);
        fitVideo();
        Ui.toast(this, m == 0 ? "画面：按比例适应" : (m == 1 ? "画面：拉伸铺满" : "画面：裁切铺满"));
    }

    /** 把当前画面存成 PNG，放在程序的离线目录，卸载前一并带走。 */
    private void saveFrame() {
        try {
            if (texture == null || !texture.isAvailable()) {
                Ui.toast(this, "画面还没准备好");
                return;
            }
            int w = Math.min(720, texture.getWidth());
            int h = w * Math.max(1, texture.getHeight()) / Math.max(1, texture.getWidth());
            android.graphics.Bitmap bmp = texture.getBitmap(w, h);
            if (bmp == null) {
                Ui.toast(this, "截图失败，试试暂停后再截");
                return;
            }
            java.io.File dir = new java.io.File(getExternalFilesDir(null), "截图");
            if (!dir.exists() && !dir.mkdirs()) {
                Ui.toast(this, "建不了截图目录");
                bmp.recycle();
                return;
            }
            String safe = (title == null ? "frame" : title).replaceAll("[\\/:*?\"<>|]", "_");
            if (safe.length() > 24) safe = safe.substring(0, 24);
            java.io.File out = new java.io.File(dir, safe + "_" + System.currentTimeMillis() + ".png");
            java.io.FileOutputStream fo = new java.io.FileOutputStream(out);
            bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 95, fo);
            fo.close();
            bmp.recycle();
            Ui.toast(this, "已截图：" + out.getName());
        } catch (Throwable t) {
            Ui.toast(this, "截图失败：" + t.getMessage());
        }
    }

    private void quickLater() {
        new Thread(() -> {
            try {
                BiliApi.addWatchLater(aid);
                runOnUiThread(() -> Ui.toast(this, "已加入稍后再看"));
            } catch (Throwable t) {
                runOnUiThread(() -> Ui.toast(this, "加入失败：" + t.getMessage()));
            }
        }).start();
    }

    /** 点标题弹出的本视频菜单：详情、UP 空间、复制链接。 */
    private boolean muted;

    private void videoMenu() {
        String[] items = {
                "视频详情", "UP 主空间", "一键三连",
                "加入稍后再看", "不感兴趣",
                dmOn ? "关闭弹幕" : "打开弹幕",
                lockTouch ? "解除锁定" : "锁定屏幕",
                muted ? "取消静音" : "静音",
                "复制视频链接", "复制 BV 号", "复制标题", "复制播放进度", "分享到其他应用",
                "选择音轨", "循环：" + repeatName(), "随机播放：" + (shuffleOn() ? "开" : "关"),
                "播放器设置", "无痕模式：" + (Prefs.getBool("private_mode", false) ? "开" : "关"),
                "复制 AV 号", "复制 CID", "打开网页版",
                "跳到指定时间", "跳到百分比", "字幕偏移", "弹幕透明度", "倍速快捷",
                "复制带时间点的链接", "视频信息", "切换画面模式", "屏幕常亮", "回到开头",
                "清除本视频记忆", "截图保存（离线目录）",
                "本地视频自动横屏：" + (Prefs.getBool("local_autorotate", true) ? "开" : "关"),
                "按视频比例转屏"};
        final int tailAuto = items.length - 2, tailOrient = items.length - 1;
        Sheet.list(this, Ui.ellipsis(title, 14), items, -1, which -> {
            if (which == tailAuto) {
                boolean on = !Prefs.getBool("local_autorotate", true);
                Prefs.setBool("local_autorotate", on);
                Ui.toast(this, on ? "本地横向视频会自动转横屏" : "不再自动转屏，改用「屏」手动切");
                return;
            }
            if (which == tailOrient) {
                orientByVideo();
                return;
            }
            switch (which) {
                case 0:
                    if (bvid.isEmpty()) {
                        Ui.toast(this, "没有 BV 号");
                        return;
                    }
                    Intent i = new Intent(this, VideoDetailActivity.class);
                    i.putExtra("bvid", bvid);
                    i.putExtra("cid", cid);
                    i.putExtra("title", title);
                    startActivity(i);
                    break;
                case 1:
                    openUpSpace();
                    break;
                case 2:
                    quickTriple();
                    break;
                case 3:
                    quickLater();
                    break;
                case 4:
                    hideThisVideo();
                    break;
                case 5:
                    toggleDanmaku();
                    break;
                case 6:
                    toggleLock();
                    break;
                case 7:
                    toggleMute();
                    break;
                case 8:
                    copyText("https://www.bilibili.com/video/" + bvid);
                    break;
                case 9:
                    copyText(bvid);
                    break;
                case 10:
                    copyText(title == null ? "" : title);
                    break;
                case 11:
                    copyProgressText();
                    break;
                case 12:
                    shareOut();
                    break;
                case 13:
                    pickAudioTrack();
                    break;
                case 14:
                    cycleRepeat();
                    break;
                case 15:
                    toggleShuffle();
                    break;
                case 16:
                    startActivity(new Intent(this, SettingsActivity.class));
                    break;
                case 17:
                    boolean on = !Prefs.getBool("private_mode", false);
                    Prefs.setBool("private_mode", on);
                    Ui.toast(this, on ? "无痕：不记进度、不上报历史" : "无痕已关");
                    break;
                case 26:
                    copyTimeLink();
                    break;
                case 27:
                    showVideoInfo();
                    break;
                case 28:
                    cycleFit();
                    break;
                case 29:
                    boolean keep = !Prefs.getBool("keep_screen", true);
                    Prefs.setBool("keep_screen", keep);
                    getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    Ui.toast(this, keep ? "播放时保持常亮" : "允许自动熄屏");
                    break;
                case 30:
                    seekToMs(0);
                    Ui.toast(this, "已回到开头");
                    break;
                case 31:
                    Prefs.remove("spd_" + bvid);
                    Prefs.setBool("mute_mem", false);
                    Ui.toast(this, "本视频的倍速/静音记忆已清除");
                    break;
                case 33:
                    saveFrame();
                    break;
                case 18:
                    if (aid <= 0) {
                        Ui.toast(this, "没有 av 号");
                    } else {
                        copyText("av" + aid);
                    }
                    break;
                case 19:
                    if (cid <= 0) {
                        Ui.toast(this, "没有 cid");
                    } else {
                        copyText(String.valueOf(cid));
                    }
                    break;
                case 20:
                    if (bvid.isEmpty()) {
                        Ui.toast(this, "没有 BV 号");
                    } else {
                        try {
                            startActivity(new Intent(Intent.ACTION_VIEW,
                                    android.net.Uri.parse("https://www.bilibili.com/video/" + bvid)));
                        } catch (Throwable t) {
                            Ui.toast(this, "没有能打开网页的应用");
                        }
                    }
                    break;
                case 21:
                    askSeekTime();
                    break;
                case 22:
                    askJumpPercent();
                    break;
                case 23:
                    askSubOffset();
                    break;
                case 24:
                    askDmAlpha();
                    break;
                case 25:
                    askSpeedQuick();
                    break;
                default:
                    break;
            }
        });
    }

    private void askJumpPercent() {
        if (player == null || !prepared) {
            Ui.toast(this, "还没开始播放");
            return;
        }
        Sheet.list(this, "跳到百分比", new String[]{"10%", "25%", "50%", "75%", "90%"}, -1, w -> {
            int pct = new int[]{10, 25, 50, 75, 90}[w];
            try {
                int dur = player.getDuration();
                seekToMs((int) ((long) dur * pct / 100));
                updateProgress();
                Ui.toast(this, "已跳到 " + pct + "%");
            } catch (Throwable ignored) {
            }
        });
    }

    private void askSubOffset() {
        int cur = Prefs.getInt("sub_offset_ms", 0);
        String[] items = {"整体提前 0.5s", "整体延后 0.5s", "清零（当前 " + cur + "ms）"};
        Sheet.list(this, "字幕偏移", items, -1, w -> {
            int v = cur;
            if (w == 0) v -= 500;
            else if (w == 1) v += 500;
            else v = 0;
            Prefs.setInt("sub_offset_ms", v);
            Ui.toast(this, "字幕偏移：" + v + "ms");
        });
    }

    private void askDmAlpha() {
        int cur = Prefs.getInt("dm_alpha", 100);
        Sheet.list(this, "弹幕不透明度", new String[]{"30%", "60%", "100%（当前 " + cur + "%）"},
                -1, w -> {
                    int v = new int[]{30, 60, 100}[w];
                    Prefs.setInt("dm_alpha", v);
                    if (dmLayer != null) dmLayer.setAlpha(v / 100f);
                    Ui.toast(this, "弹幕不透明度：" + v + "%");
                });
    }

    private void askSpeedQuick() {
        float cur = speed;
        String[] items = {"0.5×", "0.75×", "1×", "1.25×", "1.5×", "2×", "3×"};
        Sheet.list(this, "倍速", items, -1, w -> {
            float v = new float[]{0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f}[w];
            applySpeed(v);
            Ui.toast(this, "倍速 " + Ui.speedText(v));
        });
    }

    /** 0 关 / 1 单集循环 / 2 顺序连播（有下一集就继续）。 */
    private int repeatMode() {
        int def = Prefs.getBool("loop_play", false) ? 1 : 0;
        return Prefs.getInt("repeat_mode", def);
    }

    private String repeatName() {
        int m = repeatMode();
        return m == 1 ? "单集循环" : (m == 2 ? "顺序连播" : "关");
    }

    private void cycleRepeat() {
        int m = (repeatMode() + 1) % 3;
        Prefs.setInt("repeat_mode", m);
        Ui.toast(this, "循环模式：" + (m == 1 ? "单集循环" : (m == 2 ? "顺序连播" : "关")));
    }

    private boolean shuffleOn() {
        return Prefs.getBool("shuffle_play", false);
    }

    private void toggleShuffle() {
        boolean on = !shuffleOn();
        Prefs.setBool("shuffle_play", on);
        Ui.toast(this, "随机播放：" + (on ? "开" : "关"));
    }

    /** 多音轨视频（mkv/多语音轨 mp4）可以现场切音轨。 */
    private void pickAudioTrack() {
        if (player == null || !prepared) {
            Ui.toast(this, "还没开始播放");
            return;
        }
        java.util.List<String> names = new java.util.ArrayList<>();
        final java.util.List<Integer> idx = new java.util.ArrayList<>();
        try {
            android.media.MediaPlayer.TrackInfo[] ti = player.getTrackInfo();
            if (ti != null) {
                for (int i = 0; i < ti.length; i++) {
                    if (ti[i].getTrackType() != android.media.MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO) continue;
                    String lang = ti[i].getLanguage();
                    if (lang == null || "und".equals(lang)) lang = "";
                    names.add("音轨 " + (names.size() + 1) + (lang.isEmpty() ? "" : "  [" + lang + "]"));
                    idx.add(i);
                }
            }
        } catch (Throwable ignored) {
        }
        if (names.size() <= 1) {
            Ui.toast(this, "这个视频只有一条音轨");
            return;
        }
        Sheet.list(this, "选择音轨", names.toArray(new String[0]), -1, w -> {
            try {
                player.selectTrack(idx.get(w));
                Ui.toast(this, "已切到 " + names.get(w));
            } catch (Throwable t) {
                Ui.toast(this, "这条音轨切不过去");
            }
        });
    }

    /** 从首页推荐里屏蔽这条视频（本地记录，设置里可一键恢复）。 */
    private void hideThisVideo() {
        if (bvid == null || bvid.isEmpty()) {
            Ui.toast(this, "没有 BV 号");
            return;
        }
        String h = Prefs.get("hidden_bvids", "");
        if (!("|" + h + "|").contains("|" + bvid + "|")) {
            Prefs.set("hidden_bvids", h.isEmpty() ? bvid : h + "|" + bvid);
        }
        Ui.toast(this, "已不感兴趣，首页不再推它");
    }

    /** 静音/恢复：音频与视频同一套音量控制。 */
    private void toggleMute() {
        if (player == null || !prepared) {
            Ui.toast(this, "还没开始播放");
            return;
        }
        muted = !muted;
        Prefs.setBool("mute_mem", muted);
        try {
            player.setVolume(muted ? 0f : 1f, muted ? 0f : 1f);
        } catch (Throwable ignored) {
        }
        Ui.toast(this, muted ? "已静音" : "已恢复声音");
    }

    /** 把当前进度复制出去（方便记笔记或分享到别处）。 */
    private void copyProgressText() {
        if (player == null || !prepared) {
            Ui.toast(this, "还没开始播放");
            return;
        }
        try {
            int pos = player.getCurrentPosition();
            int total = player.getDuration();
            copyText(Ui.dur(pos / 1000) + " / " + Ui.dur(total / 1000)
                    + (bvid.isEmpty() ? "" : "  " + bvid));
        } catch (Throwable t) {
            Ui.toast(this, "读不到进度");
        }
    }

    /** 分享到其它应用（系统分享面板），失败就退回复制链接。 */
    private void shareOut() {
        String link = "https://www.bilibili.com/video/" + bvid;
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT,
                (title == null || title.isEmpty()) ? link : title + "  " + link);
        try {
            startActivity(Intent.createChooser(i, "分享到"));
        } catch (Throwable t) {
            copyText(link);
        }
    }

    /** 播放页里直接三连，省得退回详情页点四下。 */
    private void quickTriple() {
        if (aid <= 0) {
            Ui.toast(this, "没有 aid，没法三连");
            return;
        }
        if (!Net.logged()) {
            Ui.toast(this, "先登录再三连");
            return;
        }
        Ui.toast(this, "正在三连…");
        Ui.bg(() -> {
            String out;
            try {
                String ex = Multi.run("triple", () -> BiliApi.triple(aid));
                out = ex.isEmpty() ? "已三连" : "各账号已三连 · " + ex;
            } catch (Throwable t) {
                out = "三连失败：" + (Ui.msg(t, "未知错误"));
            }
            final String msg = out;
            Ui.ui(() -> Ui.toast(this, msg));
        });
    }

    private void openUpSpace() {
        if (bvid.isEmpty()) {
            Ui.toast(this, "查不到 UP 主");
            return;
        }
        Ui.bg(() -> {
            long mid = 0;
            String name = "";
            String err = null;
            try {
                Models.Detail d = BiliApi.detail(bvid);
                mid = d.base.mid;
                name = d.base.owner;
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final long m = mid;
            final String n = name;
            final String e = err;
            Ui.ui(() -> {
                if (m <= 0) {
                    Ui.toast(this, "找不到 UP 主：" + (e == null ? "未知" : e));
                    return;
                }
                startActivity(SpaceActivity.intent(this, m, n));
            });
        });
    }

    private void copyText(String s) {
        if (s == null || s.isEmpty()) {
            Ui.toast(this, "没有可复制的内容");
            return;
        }
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText(s, s));
            Ui.toast(this, "已复制：" + Ui.ellipsis(s, 16));
        } catch (Throwable t) {
            Ui.toast(this, "复制失败");
        }
    }

    /** 章节跳转：拉视频分段，选中后直接定位。 */
    private void pickChapter() {
        Ui.toast(this, "取章节…");
        Ui.bg(() -> {
            java.util.List<String[]> got = null;
            String err = null;
            try {
                got = BiliApi.playerChapters(aid, cid);
            } catch (Throwable t) {
                err = Ui.msg(t, "读取失败");
            }
            final java.util.List<String[]> list = got;
            final String e = err;
            Ui.ui(() -> {
                if (e != null) {
                    Ui.toast(this, "章节读取失败：" + e);
                    return;
                }
                if (list == null || list.isEmpty()) {
                    Ui.toast(this, "这个视频没有章节");
                    return;
                }
                String[] names = new String[list.size()];
                for (int i = 0; i < list.size(); i++) {
                    int sec = 0;
                    try {
                        sec = Integer.parseInt(list.get(i)[1]);
                    } catch (Throwable ignored) {
                    }
                    names[i] = (sec / 60) + ":" + (sec % 60 < 10 ? "0" : "") + (sec % 60)
                            + "  " + Ui.ellipsis(list.get(i)[0], 14);
                }
                Sheet.list(this, "快速跳到章节", names, -1, i -> {
                    int sec = 0;
                    try {
                        sec = Integer.parseInt(list.get(i)[1]);
                    } catch (Throwable ignored) {
                    }
                    seekToMs(sec * 1000);
                    showHint("跳到 " + names[i].substring(0, names[i].indexOf(' ')));
                });
            });
        });
    }

    private void quickCoin() {
        new Thread(() -> {
            try {
                Multi.run("coin", () -> BiliApi.coin(aid));
                runOnUiThread(() -> Ui.toast(this, "已投币"));
            } catch (Throwable t) {
                runOnUiThread(() -> Ui.toast(this, "投币失败：" + t.getMessage()));
            }
        }).start();
    }

    private void quickFav() {
        Favs.pick(this, aid, null);
    }

    private void quickLike() {
        new Thread(() -> {
            try {
                Multi.run("like", () -> BiliApi.like(aid, true));
                runOnUiThread(() -> Ui.toast(this, "已点赞"));
            } catch (Throwable t) {
                runOnUiThread(() -> Ui.toast(this, "点赞失败：" + t.getMessage()));
            }
        }).start();
    }

    /** 分P：进入后异步取分P表，点「P」开关列表。 */
    private void loadParts() {
        if (season > 0) {
            Ui.bg(() -> {
                java.util.List<Models.Item> eps = null;
                try {
                    eps = BiliApi.bangumiEpisodes(season);
                } catch (Throwable ignored) {
                }
                if (eps == null || eps.isEmpty()) return;
                final java.util.List<Models.Item> f = eps;
                java.util.List<Models.Page> ps = new java.util.ArrayList<>();
                java.util.List<String> bvs = new java.util.ArrayList<>();
                for (int i = 0; i < f.size(); i++) {
                    Models.Item it = f.get(i);
                    String[] k = it.key.split("\\|");
                    Models.Page pg = new Models.Page();
                    pg.page = i + 1;
                    pg.part = it.title;
                    pg.cid = k.length > 1 ? parseLongSafe(k[1]) : 0;
                    ps.add(pg);
                    bvs.add(k.length > 0 ? k[0] : "");
                }
                Ui.ui(() -> {
                    parts = ps;
                    partBvids = bvs;
                    for (int i = 0; i < ps.size(); i++) {
                        if (ps.get(i).cid == cid) {
                            partIndex = i;
                            break;
                        }
                    }
                    if (titleTv != null && ps.size() > 1) {
                        titleTv.setText("第" + (partIndex + 1) + "话 " + Ui.ellipsis(titleTv.getText().toString(), 10));
                    }
                });
            });
            return;
        }
        if (bvid.isEmpty()) return;
        Ui.bg(() -> {
            java.util.List<Models.Page> got = null;
            try {
                got = BiliApi.pages(bvid);
            } catch (Throwable ignored) {
            }
            if (got == null || got.isEmpty()) return;
            final java.util.List<Models.Page> f = got;
            Ui.ui(() -> {
                parts = f;
                for (int i = 0; i < f.size(); i++) {
                    if (f.get(i).cid == cid) {
                        partIndex = i;
                        break;
                    }
                }
                if (parts.size() > 1 && titleTv != null) {
                    titleTv.setText("P" + (partIndex + 1) + " " + Ui.ellipsis(titleTv.getText().toString(), 12));
                }
            });
        });
    }

    /** 相邻分P（可循环），用于「上一P / 下一P」按钮。 */
    private void stepPart(int delta) {
        if (parts == null || parts.size() <= 1) {
            Ui.toast(this, parts == null ? "分P表还没读到" : "只有 1 个分P");
            if (parts == null) loadParts();
            return;
        }
        int n = parts.size();
        int idx = ((partIndex + delta) % n + n) % n;
        switchPart(parts.get(idx), idx);
        Ui.toast(this, "P" + parts.get(idx).page + (parts.get(idx).part.isEmpty() ? "" : " " + parts.get(idx).part));
    }

    /** 截当前画面存到本应用图片目录，并让相册能看到。 */
    private void saveShot() {
        if (texture == null || !texture.isAvailable()) {
            Ui.toast(this, "还没画面，等加载出来再截图");
            return;
        }
        try {
            android.graphics.Bitmap bm = texture.getBitmap();
            if (bm == null) {
                Ui.toast(this, "截图失败：画面还没准备好");
                return;
            }
            java.io.File dir = new java.io.File(getExternalFilesDir(
                    android.os.Environment.DIRECTORY_PICTURES), "shots");
            if (!dir.exists()) dir.mkdirs();
            java.io.File f = new java.io.File(dir, (bvid.isEmpty() ? "bili" : bvid)
                    + "_" + System.currentTimeMillis() / 1000 + ".png");
            java.io.FileOutputStream os = new java.io.FileOutputStream(f);
            bm.compress(android.graphics.Bitmap.CompressFormat.PNG, 95, os);
            os.close();
            android.media.MediaScannerConnection.scanFile(this,
                    new String[]{f.getAbsolutePath()}, new String[]{"image/png"}, null);
            Ui.toast(this, "已保存 " + f.getName() + "\n" + dir.getAbsolutePath());
        } catch (Throwable t) {
            Ui.toast(this, "截图失败：" + t.getMessage());
        }
    }

    /** 视频笔记：当前时间点写一条，点按跳转、长按删除。 */
    private void openNotes() {
        final int pos = player == null ? 0 : Math.max(0, player.getCurrentPosition());
        final LinearLayout body = Ui.col(this);
        final android.widget.EditText et = new android.widget.EditText(this);
        et.setHint("这一刻想记什么…");
        et.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.sp(this, 9));
        et.setTextColor(Ui.TEXT);
        et.setHintTextColor(Ui.SUB);
        et.setBackground(Ui.stroke(0x14FFFFFF, 0x33FFFFFF, 10, this));
        et.setSingleLine(true);
        et.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        body.addView(et);
        final TextView save = Ui.chip(this, "记在 " + fmt(pos));
        body.addView(save);
        final LinearLayout listBox = Ui.col(this);
        android.widget.ScrollView sc = new android.widget.ScrollView(this);
        sc.setVerticalScrollBarEnabled(false);
        sc.addView(listBox);
        body.addView(sc, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 96)));
        renderNotes(listBox);
        save.setOnClickListener(v -> {
            String t = et.getText().toString().trim();
            if (t.isEmpty()) {
                Ui.toast(this, "先写点内容");
                return;
            }
            Notes.add(bvid, pos, t);
            Notes.title(bvid, title);
            et.setText("");
            renderNotes(listBox);
            Ui.toast(this, "已记在 " + fmt(pos));
        });
        Sheet.view(this, "视频笔记（点跳转 · 长按删除）", body, "关闭", null);
    }

    /** 刷新笔记列表：点按跳转、长按删除。 */
    private void renderNotes(final LinearLayout listBox) {
        listBox.removeAllViews();
        java.util.List<Notes.Note> ns = Notes.list(bvid);
            if (ns.isEmpty()) {
                listBox.addView(Ui.text(this, "还没有笔记，写一条试试", 8, Ui.SUB));
                return;
            }
            int show = Math.min(ns.size(), 30);
            for (int i = 0; i < show; i++) {
                final int idx = i;
                final Notes.Note n = ns.get(i);
                TextView row = Ui.text(this, fmt(n.sec * 1000) + "  " + n.text, 8.5f, Ui.TEXT);
                row.setPadding(Ui.dp(this, 6), Ui.dp(this, 5), Ui.dp(this, 6), Ui.dp(this, 5));
                row.setBackground(Ui.glass(this, 8));
                row.setOnClickListener(v -> {
                    seekToMs(n.sec * 1000);
                    Sheet.dismiss();
                    showHint("跳到 " + fmt(n.sec * 1000));
                });
                row.setOnLongClickListener(v -> {
                    Notes.remove(bvid, idx);
                    renderNotes(listBox);
                    Ui.toast(this, "已删除这条笔记");
                    return true;
                });
                LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.topMargin = Ui.dp(this, 3);
                listBox.addView(row, lp);
            }
    }

    private void pickPart() {
        if (parts == null) {
            Ui.toast(this, "分P表还没读到");
            loadParts();
            return;
        }
        if (parts.size() <= 1) {
            Ui.toast(this, "只有 1 个分P");
            return;
        }
        String[] names = new String[parts.size()];
        for (int i = 0; i < names.length; i++) {
            Models.Page p = parts.get(i);
            names[i] = "P" + p.page + (p.part.isEmpty() ? "" : " " + Ui.ellipsis(p.part, 11));
        }
        Sheet.list(this, "分P（" + parts.size() + "）", names, partIndex, which -> {
            if (which == partIndex) return;
            switchPart(parts.get(which), which);
        });
    }

    /** 换分P：清掉当前流，用新 cid 重新取流。 */
    private void switchPart(Models.Page p, int idx) {
        partIndex = idx;
        cid = p.cid;
        if (season > 0 && idx < partBvids.size() && !partBvids.get(idx).isEmpty()) {
            bvid = partBvids.get(idx);
        }
        if (titleTv != null) {
            titleTv.setText("P" + p.page + " " + (p.part.isEmpty() ? "" : Ui.ellipsis(p.part, 12)));
        }
        releasePlayer();
        info = null;
        attachKey = null;
        prepared = false;
        streaming = false;
        dmLayerInit();
        open();
        Ui.toast(this, "切到 P" + p.page);
    }

    private static long parseLongSafe(String s) {
        try {
            return Long.parseLong(s.trim());
        } catch (Throwable t) {
            return 0;
        }
    }

    private void dmLayerInit() {
        if (dmLayer != null) {
            dmLayer.setItems(new java.util.ArrayList<>());
            applyDanmakuVisibility();
        }
    }

    /* ---------------- 右侧侧栏 ---------------- */

    private FrameLayout buildDock() {
        FrameLayout wrap = new FrameLayout(this);
        boolean fold = Prefs.getBool("dock_fold", false);
        View lv = dockSide(Prefs.get("dock_left", "dm,audio,media,sub"),
                Prefs.getInt("dock_lcols", 1), fold);
        String rTok = Prefs.get("dock_right", "send,part,cast,ab,fit,lock,sleep,later,like");
        if (musicMode) rTok = rTok + ",mprev,mnext";
        View rv = dockSide(rTok,
                Prefs.getInt("dock_rcols", 1), fold);
        FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        llp.gravity = Gravity.START | Gravity.TOP;
        wrap.addView(lv, llp);
        FrameLayout.LayoutParams rlp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        rlp.gravity = Gravity.END | Gravity.TOP;
        wrap.addView(rv, rlp);
        return wrap;
    }

    /** 一侧按钮：按 token 列表生成，可排成 1–3 列；fold 时只留一个折叠把手。 */
    private View dockSide(String tokens, int cols, boolean fold) {
        LinearLayout wrap = Ui.row(this);
        wrap.setGravity(Gravity.TOP);
        final String list = tokens == null ? "" : tokens;
        if (fold) {
            FrameLayout handle = dockGlyph(foldOpen ? "收" : "开", v -> {
                foldOpen = !foldOpen;
                rebuildDock();
            });
            wrap.addView(handle, dockLp(0));
        }
        if (fold && !foldOpen) return wrap;
        java.util.List<String> toks = new java.util.ArrayList<>();
        for (String t : list.split(",")) {
            if (!t.trim().isEmpty()) toks.add(t.trim());
        }
        int n = Math.max(1, Math.min(3, cols));
        int avail = getResources().getDisplayMetrics().heightPixels - Ui.dp(this, 50);
        int maxRows = Math.max(1, avail / Ui.dp(this, 30));
        if (!toks.isEmpty() && (toks.size() + n - 1) / n > maxRows) {
            n = Math.max(n, Math.min(3, (toks.size() + maxRows - 1) / maxRows));
        }
        int per = Math.max(1, (toks.size() + n - 1) / n);
        for (int c = 0; c < n; c++) {
            LinearLayout col = Ui.col(this);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            col.setBackground(Ui.glass(this, 15));
            col.setPadding(Ui.dp(this, 2), Ui.dp(this, 3), Ui.dp(this, 2), Ui.dp(this, 3));
            for (int i = c * per; i < Math.min(toks.size(), (c + 1) * per); i++) {
                View v = dockToken(toks.get(i));
                if (v != null) col.addView(v, dockLp(col.getChildCount() == 0 ? 0 : 3));
            }
            if (col.getChildCount() == 0) continue;
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (wrap.getChildCount() > (fold ? 1 : 0)) cp.leftMargin = Ui.dp(this, 3);
            wrap.addView(col, cp);
        }
        if (wrap.getChildCount() == 0) wrap.setVisibility(View.GONE);
        return wrap;
    }

    /** 老版本用户的一次性迁移：把「媒」按钮补进收藏栏，之后可在设置里自由增删。 */
    private void ensureMediaToken() {
        if (Prefs.getBool("media_token_added", false)) return;
        Prefs.setBool("media_token_added", true);
        String left = Prefs.get("dock_left", "dm,audio,media,sub");
        String right = Prefs.get("dock_right", "send,part,cast,ab,fit,lock,sleep,later,like");
        if (left.contains("media") || right.contains("media")) return;
        Prefs.set("dock_left", left.isEmpty() ? "media" : left + ",media");
    }

    private void rebuildDock() {
        if (!(dock.getParent() instanceof android.view.ViewGroup)) return;
        android.view.ViewGroup parent = (android.view.ViewGroup) dock.getParent();
        int idx = parent.indexOfChild(dock);
        android.view.ViewGroup.LayoutParams lp = dock.getLayoutParams();
        boolean vis = dock.getVisibility() == View.VISIBLE;
        parent.removeView(dock);
        dock = buildDock();
        parent.addView(dock, idx, lp);
        dock.setVisibility(vis ? View.VISIBLE : View.GONE);
        if (vis) showHint(foldOpen ? "按钮已展开" : "按钮已收起");
    }

    private View dockToken(String tok) {
        switch (tok) {
            case "dm": {
                dmBtn = dockBtn("弹", v -> toggleDanmaku());
                Ui.setIconAlpha(dmBtn, dmOn ? 1f : 0.42f);
                return dmBtn;
            }
            case "send":
                return dockBtn("发", v -> writeDanmaku());
            case "media":
                return dockBtn("媒", v -> startActivity(MediaActivity.intent(this, "")));
            case "audio": {
                audioBtn = dockBtn("听", v -> toggleAudioOnly());
                return audioBtn;
            }
            case "sub": {
                subBtn = dockBtn("字", v -> pickSubtitle());
                Ui.setIconAlpha(subBtn, subSel.isEmpty() ? 0.42f : 1f);
                Ui.longPress(subBtn, v -> {
                    pickSubFont();
                    return true;
                });
                return subBtn;
            }
            case "part":
                return dockBtn("P", v -> pickPart());
            case "note":
                return dockBtn("笔", v -> openNotes());
            case "shot":
                return dockBtn("截", v -> saveShot());
            case "prevp":
                return dockBtn("◀P", v -> stepPart(-1));
            case "nextp":
                return dockBtn("P▶", v -> stepPart(1));
            case "ab": {
                abBtn = dockBtn("AB", v -> toggleAB());
                Ui.longPress(abBtn, v -> {
                    abLoopLine();
                    return true;
                });
                Ui.setIconAlpha(abBtn, 0.42f);
                return abBtn;
            }
            case "sleep":
                return dockBtn("定", v -> pickSleep());
            case "fit":
                return dockBtn("满", v -> cycleFit());
            case "later":
                return dockBtn("稍", v -> quickLater());
            case "like":
                return dockBtn("赞", v -> quickLike());
            case "coin":
                return dockBtn("币", v -> quickCoin());
            case "chap":
                return dockBtn("章", v -> pickChapter());
            case "fav":
                return dockBtn("藏", v -> quickFav());
            case "mprev":
                return dockBtn("◀◀", v -> musicStep(-1));
            case "mnext":
                return dockBtn("▶▶", v -> musicStep(1));
            case "lyric": {
                lyricBtn = dockBtn("词", v -> toggleLyric());
                Ui.setIconAlpha(lyricBtn, lyricOn ? 1f : 0.42f);
                Ui.longPress(lyricBtn, v -> {
                    openLyricSheet();
                    return true;
                });
                return lyricBtn;
            }
            case "cast":
                return dockBtn("投", v -> pickCast());
            case "orient":
                return dockBtn("向", v -> pickOrient());
            case "lock": {
                lockBtn = dockBtn("锁", v -> toggleLock());
                return lockBtn;
            }
            case "zoom":
                return dockGlyph("放", v -> cycleZoom());
            case "share":
                return dockGlyph("享", v -> shareVideo());
            case "save":
                return dockGlyph("下", v -> chooseDownload());
            case "mirror":
                return dockGlyph("镜", v -> toggleMirror());
            case "cmt":
                return dockGlyph("评", v -> openDetail());
            case "info":
                return dockGlyph("详", v -> openDetail());
            case "copy":
                return dockGlyph("链", v -> copyText(bvid));
            case "play":
                return dockGlyph("播", v -> togglePlay());
            case "speed":
                return dockGlyph("速", v -> pickSpeed());
            case "quality":
                return dockGlyph("清", v -> pickQuality());
            case "rotate":
                return dockGlyph("屏", v -> rotate());
            case "seek-":
                return dockGlyph("−", v -> seekBy(-Math.max(3, Math.min(60,
                        Prefs.getInt("seek_step", 10)))));
            case "seek+":
                return dockGlyph("+", v -> seekBy(Math.max(3, Math.min(60,
                        Prefs.getInt("seek_step", 10)))));
            default:
                return null;
        }
    }

    /** 没有矢量字形的新按钮：直接用单字，省得画一堆图标。 */
    private FrameLayout dockGlyph(String ch, View.OnClickListener click) {
        FrameLayout box = new FrameLayout(this);
        box.setBackground(Ui.stroke(0x22FFFFFF, 0x44FFFFFF, 9, this));
        TextView t = Ui.text(this, ch, 9, 0xFFFFFFFF);
        t.setGravity(Gravity.CENTER);
        box.addView(t, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        box.setOnClickListener(click);
        return box;
    }

    private FrameLayout dockBtn(String glyph, View.OnClickListener click) {
        FrameLayout box = Ui.iconBox(this, glyph, 9, 0xFFFFFFFF);
        box.setOnClickListener(click);
        return box;
    }

    private LinearLayout.LayoutParams dockLp(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                Ui.dp(this, 28), Ui.dp(this, 28));
        lp.topMargin = Ui.dp(this, 2);
        return lp;
    }

    /* ---------------- A-B 复读 ---------------- */

    private void toggleAB() {
        if (abA >= 0 && abB > abA) {
            abA = -1;
            abB = -1;
            updateAbBtn();
            Ui.toast(this, "已取消 A-B 循环");
            return;
        }
        int pos = (int) positionMs();
        if (abA < 0) {
            abA = pos;
            abB = -1;
            updateAbBtn();
            Ui.toast(this, "A 点 " + fmt(pos) + " · 再点一次定 B");
            return;
        }
        if (pos <= abA + 800) {
            Ui.toast(this, "B 要在 A 之后");
            return;
        }
        abB = pos;
        updateAbBtn();
        Ui.toast(this, "A-B 循环 " + fmt(abA) + " – " + fmt(abB) + " · 再点取消");
    }

    /** 长按 AB：按当前这句字幕的起止点设 A/B，方便逐句精听。 */
    private void abLoopLine() {
        if (subTracks.isEmpty()) {
            Ui.toast(this, "先开字幕再按句循环");
            return;
        }
        java.util.List<String[]> cues = subTracks.get(0);
        double sec = positionMs() / 1000.0;
        int lo = 0, hi = cues.size() - 1, hit = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            double f = num(cues.get(mid)[0]);
            double t = num(cues.get(mid)[1]);
            if (sec < f) hi = mid - 1;
            else if (sec >= t) lo = mid + 1;
            else {
                hit = mid;
                break;
            }
        }
        if (hit < 0) {
            Ui.toast(this, "这一秒还没有字幕");
            return;
        }
        abA = (int) (num(cues.get(hit)[0]) * 1000);
        abB = (int) (num(cues.get(hit)[1]) * 1000) + 60;
        updateAbBtn();
        Ui.toast(this, "本句循环 · " + cues.get(hit)[2]);
    }

    private void updateAbBtn() {
        if (abBtn != null) Ui.setIconAlpha(abBtn, abA >= 0 && abB > abA ? 1f : 0.42f);
    }

    private void abCheck() {
        if (abA < 0 || abB <= abA || player == null || !prepared) return;
        try {
            int pos = player.getCurrentPosition();
            if (pos > abB || pos < abA - 1500) player.seekTo(abA);
        } catch (Throwable ignored) {
        }
    }

    /* ---------------- 锁定触摸 ---------------- */

    private final Runnable unlockRun = () -> {
        if (lockTouch) {
            lockTouch = false;
            showHint("已解锁");
            setControls(true);
        }
    };

    private void toggleLock() {
        lockTouch = !lockTouch;
        if (lockTouch) {
            handler.removeCallbacks(hideControls);
            setControls(false);
            if (subTv != null && !subTracks.isEmpty() && !audioOnly) subTv.setVisibility(View.VISIBLE);
            showHint("长按 1.5 秒解锁");
        } else {
            showHint("已解锁");
            setControls(true);
        }
    }

    /* ---------------- 字幕 ---------------- */

    private float subFontPx() {
        int fs = Prefs.getInt("sub_fs", 1);
        return fs == 0 ? 8.5f : (fs == 2 ? 12f : 10f);
    }

    private void updateSubBtn() {
        if (subBtn != null) Ui.setIconAlpha(subBtn, subSel.isEmpty() ? 0.42f : 1f);
    }

    private boolean selected(String lan) {
        for (int i = 0; i < subSel.size(); i++) if (lan.equals(subSel.get(i)[0])) return true;
        return false;
    }

    private java.util.List<String[]> copySel() {
        java.util.List<String[]> out = new java.util.ArrayList<>();
        for (int i = 0; i < subSel.size(); i++) out.add(subSel.get(i));
        return out;
    }

    private static String lanesOf(java.util.List<String[]> sel) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < sel.size(); i++) {
            if (sb.length() > 0) sb.append(',');
            sb.append(sel.get(i)[0]);
        }
        return sb.toString();
    }

    /** 点「字」：打开多字幕面板（最多同时两条对照）。 */
    private void pickSubtitle() {
        if (subLangs != null) {
            openSubPanel();
            return;
        }
        Ui.toast(this, "取字幕列表…");
        Ui.bg(() -> {
            java.util.List<String[]> list = null;
            String err = null;
            try {
                list = BiliApi.subtitleList(aid, cid);
            } catch (Throwable t) {
                err = Ui.msg(t, "取字幕失败");
            }
            final String e = err;
            final java.util.List<String[]> got = list;
            Ui.ui(() -> {
                if (e != null) {
                    Ui.toast(this, e);
                    return;
                }
                subLangs = got;
                if (got == null || got.isEmpty()) {
                    Ui.toast(this, "无字幕：需 UP 主上传且登录");
                    return;
                }
                openSubPanel();
            });
        });
    }

    private void openSubPanel() {
        if (subLangs == null || subLangs.isEmpty()) {
            Ui.toast(this, "这个视频没有字幕");
            return;
        }
        final LinearLayout box = Ui.col(this);
        ScrollView sc = Ui.scrollView(this);
        sc.setVerticalScrollBarEnabled(false);
        sc.addView(box);
        fillSubRows(box);
        Sheet.view(this, "字幕对照", sc, "完成", null);
    }

    /** 面板：自动显示开关 + 每个语言一行，点一下切换选中，改动即时生效。 */
    private void fillSubRows(final LinearLayout box) {
        box.removeAllViews();
        box.addView(subRow((subAuto ? "✓ " : "") + "有字幕时自动显示", subAuto, v -> {
            subAuto = !subAuto;
            Prefs.set("sub_auto", subAuto ? "1" : "0");
            fillSubRows(box);
            Ui.toast(this, subAuto ? "有字幕自动显示" : "已关自动显示");
        }));
        for (int i = 0; i < subLangs.size(); i++) {
            final String[] it = subLangs.get(i);
            boolean on = selected(it[0]);
            String lan = it[0];
            String label = (on ? "✓ " : "") + it[1]
                    + ((lan.startsWith("zh") || lan.startsWith("ai-zh")) ? "" : " · " + lan);
            box.addView(subRow(label, on, v -> toggleSubLang(it, box)));
        }
    }

    private TextView subRow(String label, boolean on, View.OnClickListener click) {
        TextView row = Ui.text(this, label, 9, on ? Ui.ACCENT : Ui.TEXT);
        row.setPadding(Ui.dp(this, 7), Ui.dp(this, 6), Ui.dp(this, 7), Ui.dp(this, 6));
        row.setBackground(Ui.round(on ? 0x22FB7299 : 0x00000000, 8, this));
        row.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 2);
        row.setLayoutParams(lp);
        return row;
    }

    private void toggleSubLang(String[] it, LinearLayout box) {
        if (selected(it[0])) {
            for (int i = subSel.size() - 1; i >= 0; i--) {
                if (it[0].equals(subSel.get(i)[0])) subSel.remove(i);
            }
        } else {
            if (subSel.size() >= 2) {
                Ui.toast(this, "最多对照 2 条");
                return;
            }
            subSel.add(new String[]{it[0], it[1]});
        }
        fillSubRows(box);
        applySubSelection(copySel(), false);
    }

    /** 拉取选中语言的字幕正文，按顺序做成多条轨道。 */
    private void applySubSelection(java.util.List<String[]> sel, boolean quiet) {
        if (sel == null || sel.isEmpty()) {
            subWant = "";
            subSel.clear();
            subTracks.clear();
            subKey = "";
            subPick = "";
            Prefs.set("sub_pick", "");
            subLast = "";
            if (subTv != null) subTv.setVisibility(View.GONE);
            updateSubBtn();
            return;
        }
        final String key = aid + ":" + cid + ":" + lanesOf(sel);
        if (key.equals(subKey) && !subTracks.isEmpty()) {
            subSel.clear();
            subSel.addAll(sel);
            subPick = lanesOf(sel);
            Prefs.set("sub_pick", subPick);
            subLast = "";
            updateSubBtn();
            updateSub((int) positionMs());
            return;
        }
        subWant = key;
        if (!quiet) Ui.toast(this, "取字幕…");
        Ui.bg(() -> {
            java.util.List<java.util.List<String[]>> tracks = new java.util.ArrayList<>();
            java.util.List<String[]> okSel = new java.util.ArrayList<>();
            String err = null;
            try {
                java.util.List<String[]> langs = subLangs;
                if (langs == null) langs = BiliApi.subtitleList(aid, cid);
                for (int i = 0; i < sel.size(); i++) {
                    String lan = sel.get(i)[0];
                    String url = null;
                    for (int k = 0; k < langs.size(); k++) {
                        if (lan.equals(langs.get(k)[0])) url = langs.get(k)[2];
                    }
                    if (url == null) continue;
                    java.util.List<String[]> cues = BiliApi.subtitleCues(url);
                    if (cues.isEmpty()) continue;
                    tracks.add(cues);
                    okSel.add(sel.get(i));
                }
                if (tracks.isEmpty()) err = "没有这个语言的字幕";
            } catch (Throwable t) {
                err = Ui.msg(t, "取字幕失败");
            }
            final String e = err;
            final java.util.List<java.util.List<String[]>> gotTracks = tracks;
            final java.util.List<String[]> gotSel = okSel;
            final String gotKey = key;
            Ui.ui(() -> {
                if (!gotKey.equals(subWant)) return;
                if (e != null) {
                    Ui.toast(this, e);
                    return;
                }
                subTracks.clear();
                subTracks.addAll(gotTracks);
                subSel.clear();
                subSel.addAll(gotSel);
                subKey = gotKey;
                subPick = lanesOf(gotSel);
                Prefs.set("sub_pick", subPick);
                subLast = "";
                updateSubBtn();
                updateSub((int) positionMs());
                if (!quiet) Ui.toast(this, "已开 " + gotSel.size() + " 条字幕");
            });
        });
    }

    /** 进视频时恢复：手动选过的优先，其次按「自动显示」挑中文 + 英文。 */
    private void restoreSub() {
        if (!subAuto && (subPick == null || subPick.trim().isEmpty())) return;
        Ui.bg(() -> {
            java.util.List<String[]> langs;
            try {
                langs = BiliApi.subtitleList(aid, cid);
            } catch (Throwable t) {
                return;
            }
            final java.util.List<String[]> got = langs;
            Ui.ui(() -> {
                subLangs = got;
                if (got == null || got.isEmpty()) return;
                java.util.List<String[]> sel = pickFromPrefs(got);
                if (sel.isEmpty() && subAuto) sel = autoPick(got);
                if (!sel.isEmpty()) applySubSelection(sel, true);
            });
        });
    }

    private java.util.List<String[]> pickFromPrefs(java.util.List<String[]> langs) {
        java.util.List<String[]> out = new java.util.ArrayList<>();
        if (subPick == null || subPick.trim().isEmpty()) return out;
        String[] wish = subPick.split(",");
        for (int w = 0; w < wish.length && out.size() < 2; w++) {
            String lan = wish[w].trim();
            String[] hit = findLang(langs, lan);
            if (hit != null) out.add(hit);
        }
        return out;
    }

    /** 自动挑：中文（含 AI 中文）优先，其次英文，最多两条。 */
    private java.util.List<String[]> autoPick(java.util.List<String[]> langs) {
        java.util.List<String[]> out = new java.util.ArrayList<>();
        String zh = null, en = null;
        for (int i = 0; i < langs.size(); i++) {
            String lan = langs.get(i)[0];
            if (zh == null && (lan.startsWith("zh") || lan.startsWith("ai-zh"))) zh = lan;
            if (en == null && (lan.startsWith("en") || lan.startsWith("ai-en"))) en = lan;
        }
        String[] z = zh == null ? null : findLang(langs, zh);
        String[] e = en == null ? null : findLang(langs, en);
        if (z != null) out.add(z);
        if (e != null) out.add(e);
        if (out.isEmpty() && !langs.isEmpty()) out.add(langs.get(0));
        return out;
    }

    private String[] findLang(java.util.List<String[]> langs, String lan) {
        for (int i = 0; i < langs.size(); i++) if (lan.equals(langs.get(i)[0])) return langs.get(i);
        return null;
    }

    /** 字幕颜色 / 背景 / 描边阴影，都跟着字幕文本实时变。 */
    private void applySubStyle() {
        if (subTv == null) return;
        int idx = Math.max(0, Math.min(3, Prefs.getInt("sub_color", 0)));
        int color = idx == 1 ? 0xFFFFD60A : (idx == 2 ? 0xFF50DCDC
                : (idx == 3 ? 0xFF78E678 : 0xFFFFFFFF));
        subTv.setTextColor(color);
        if (Prefs.getBool("sub_shadow", true)) {
            float r = Ui.dp(this, 1);
            subTv.setShadowLayer(r * 1.6f, 0, r, 0xCC000000);
        } else {
            subTv.setShadowLayer(0, 0, 0, 0);
        }
        if (Prefs.getBool("sub_bg", true)) {
            subTv.setBackground(Ui.stroke(0x77000000, 0x22FFFFFF, 7, this));
        } else {
            subTv.setBackgroundColor(0x00000000);
        }
    }

    private void pickSubFont() {
        int fs = Prefs.getInt("sub_fs", 1);
        int color = Prefs.getInt("sub_color", 0);
        String[] items = {
                (fs == 0 ? "✓ " : "") + "字号 小",
                (fs == 1 ? "✓ " : "") + "字号 中",
                (fs == 2 ? "✓ " : "") + "字号 大",
                (color == 0 ? "✓ " : "") + "颜色 白",
                (color == 1 ? "✓ " : "") + "颜色 黄",
                (color == 2 ? "✓ " : "") + "颜色 青",
                (color == 3 ? "✓ " : "") + "颜色 绿",
                "背景：" + (Prefs.getBool("sub_bg", true) ? "开" : "关"),
                "描边阴影：" + (Prefs.getBool("sub_shadow", true) ? "开" : "关")};
        Sheet.list(this, "字幕样式", items, -1, which -> {
            if (which <= 2) {
                Prefs.setInt("sub_fs", which);
                if (subTv != null) {
                    subTv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                            Ui.sp(this, subFontPx()));
                }
                Ui.toast(this, "字幕字号：" + (which == 0 ? "小" : which == 2 ? "大" : "中"));
            } else if (which <= 6) {
                Prefs.setInt("sub_color", which - 3);
                applySubStyle();
                Ui.toast(this, "字幕颜色已换");
            } else if (which == 7) {
                Prefs.setBool("sub_bg", !Prefs.getBool("sub_bg", true));
                applySubStyle();
                Ui.toast(this, "字幕背景：" + (Prefs.getBool("sub_bg", true) ? "开" : "关"));
            } else {
                Prefs.setBool("sub_shadow", !Prefs.getBool("sub_shadow", true));
                applySubStyle();
                Ui.toast(this, "描边阴影：" + (Prefs.getBool("sub_shadow", true) ? "开" : "关"));
            }
        });
    }

    private double num(String v) {
        try {
            return Double.parseDouble(v);
        } catch (Throwable t) {
            return 0;
        }
    }

    /** 多条字幕按各自时间轴二分命中，拼成多行；内容没变就不重绘。 */
    private void updateSub(int ms) {
        if (subTv == null) return;
        if (audioOnly || subTracks.isEmpty()) {
            if (subTv.getVisibility() == View.VISIBLE) subTv.setVisibility(View.GONE);
            subLast = "";
            return;
        }
        // 字幕校准：正数延后显示，负数提前
        double sec = (ms + Prefs.getInt("sub_offset_ms", 0)) / 1000.0;
        StringBuilder sb = new StringBuilder();
        for (int t = 0; t < subTracks.size(); t++) {
            String text = cueAt(subTracks.get(t), sec);
            if (text.isEmpty()) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(text);
        }
        String out = sb.toString();
        if (out.equals(subLast)) return;
        subLast = out;
        if (out.isEmpty()) {
            subTv.setVisibility(View.GONE);
            return;
        }
        subTv.setText(out);
        subTv.setVisibility(View.VISIBLE);
    }

    private String cueAt(java.util.List<String[]> cues, double sec) {
        if (cues == null || cues.isEmpty()) return "";
        int lo = 0, hi = cues.size() - 1, hit = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            double f = num(cues.get(mid)[0]);
            double t = num(cues.get(mid)[1]);
            if (sec < f) hi = mid - 1;
            else if (sec >= t) lo = mid + 1;
            else {
                hit = mid;
                break;
            }
        }
        return hit < 0 ? "" : cues.get(hit)[2];
    }

    /** 音量上/下键切下一条或上一条（队列 / 番剧分集都走这里）。 */
    @Override
    public boolean onKeyDown(int keyCode, android.view.KeyEvent event) {
        if (keyCode == android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                || keyCode == android.view.KeyEvent.KEYCODE_HEADSETHOOK) {
            togglePlay();
            return true;
        }
        if (keyCode == android.view.KeyEvent.KEYCODE_MEDIA_NEXT) {
            stepItem(1);
            return true;
        }
        if (keyCode == android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS) {
            stepItem(-1);
            return true;
        }
        if (keyCode == android.view.KeyEvent.KEYCODE_MEDIA_FAST_FORWARD) {
            seekBy(10);
            return true;
        }
        if (keyCode == android.view.KeyEvent.KEYCODE_MEDIA_REWIND) {
            seekBy(-10);
            return true;
        }
        if (Prefs.getBool("vol_key_switch", false)) {
            if (keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP) {
                stepItem(1);
                return true;
            }
            if (keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN) {
                stepItem(-1);
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    /** 在线播放结束：队列、番剧、单曲循环、播完暂停都走这里，和本地文件保持一致。 */
    private void onStreamComplete() {
        if (musicMode && MusicQueue.has() && !sleepAfterEpisode
                && MusicQueue.index + 1 < MusicQueue.size()) {
            musicStep(1);
            return;
        }
        if (sleepAfterEpisode) {
            sleepAfterEpisode = false;
            setPlayGlyph(false);
            Ui.toast(this, "播完暂停");
            return;
        }
        if (repeatMode() == 1) {
            if (player != null) {
                player.seekTo(0);
                player.start();
            }
            return;
        }
        if (queueIdx >= 0) {
            jumpBy(1);
        } else if (season > 0 && parts != null && partIndex + 1 < parts.size()) {
            switchPart(parts.get(partIndex + 1), partIndex + 1);
        } else if (repeatMode() == 2 && parts != null && parts.size() > 1) {
            switchPart(parts.get(0), 0);
        } else {
            setPlayGlyph(false);
            Ui.toast(this, "播放结束");
        }
    }

    /** 音乐队列上/下一首：解析新直链后换一个播放页，队列位置也跟着走。 */
    private void musicStep(int step) {
        final MusicApi.Song s = MusicQueue.move(step);
        if (s == null) {
            Ui.toast(this, step > 0 ? "已经是最后一首" : "已经是第一首");
            return;
        }
        String pos = MusicQueue.size() > 1 ? " [" + (MusicQueue.index + 1) + "/" + MusicQueue.size() + "]" : "";
        Ui.toast(this, (step > 0 ? "下一首：" : "上一首：") + s.title);
        Ui.bg(() -> {
            String[] got = null;
            try {
                got = MusicApi.resolve(s);
            } catch (Throwable ignored) {
            }
            final String[] g = got;
            Ui.ui(() -> {
                if (g == null || g[0].isEmpty()) {
                    Ui.toast(this, "这首放不了，再点一次换下一首");
                    return;
                }
                String title = s.title + (s.artist.isEmpty() ? "" : " - " + s.artist) + pos;
                Intent i = streamIntent(this, g[0], title, MusicApi.refererOf(g[0]));
                i.putExtra("music_title", s.title);
                i.putExtra("music_artist", s.artist);
                i.putExtra("music_id", s.id == null ? "" : s.id);
                i.putExtra("music_src", s.source);
                i.putExtra("music_album", s.album);
                startActivity(i);
                overridePendingTransition(0, 0);
                finish();
            });
        });
    }

    private void stepItem(int step) {
        if (musicMode && MusicQueue.has()) {
            musicStep(step);
            return;
        }
        if (queueIdx >= 0) {
            jumpBy(step);
            return;
        }
        if (parts != null && parts.size() > 1) {
            int t = partIndex + step;
            if (t >= 0 && t < parts.size()) {
                switchPart(parts.get(t), t);
            } else {
                Ui.toast(this, step > 0 ? "已经是最后一集" : "已经是第一集");
            }
            return;
        }
        Ui.toast(this, "没有可切换的集");
    }

    private void jumpBy(int step) {
        if (PlayQueue.items == null || queueIdx < 0) {
            Ui.toast(this, "没有队列可切换");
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

    /** 取当前互动节点的选项并显示；无选项且是结局则提供重看入口。 */
    private void loadChoices() {
        final long graph = graphVersion;
        final long edge = edgeId;
        Ui.bg(() -> {
            Models.Interact it = null;
            String err = null;
            try {
                it = BiliApi.interact(aid, bvid, graph, edge);
            } catch (Throwable t) {
                err = Ui.msg(t, "互动信息加载失败");
            }
            final Models.Interact got = it;
            final String e = err;
            Ui.ui(() -> {
                if (choiceBox == null) return;
                choiceBox.removeAllViews();
                if (e != null) {
                    choiceBox.setVisibility(View.GONE);
                    return;
                }
                edgeId = got.edge;
                renderChoices(got);
            });
        });
    }

    private void renderChoices(final Models.Interact it) {
        if (it.choices.isEmpty()) {
            choiceBox.setVisibility(View.GONE);
            if (it.leaf) Ui.toast(this, "已到互动结局");
            return;
        }
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.stroke(0xE6141820, 0x55FFFFFF, 12, this));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.text(this, "互动 · " + (it.title.isEmpty() ? "选择剧情" : Ui.ellipsis(it.title, 12)), 8, 0xFFFB7299),
                Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        android.widget.FrameLayout close = Ui.navIcon(this, "close", 18, 0xFFAAAAAA);
        close.setOnClickListener(v -> {
            choiceBox.setVisibility(View.GONE);
            setControls(true);
        });
        head.addView(close);
        card.addView(head);

        for (final Models.Choice ch : it.choices) {
            TextView b = Ui.text(this, Ui.ellipsis(ch.text, 30), 9, 0xFFFFFFFF);
            b.setGravity(Gravity.CENTER_VERTICAL);
            b.setBackground(Ui.stroke(0x22FFFFFF, 0x44FFFFFF, 9, this));
            b.setPadding(Ui.dp(this, 7), Ui.dp(this, 5), Ui.dp(this, 7), Ui.dp(this, 5));
            b.setOnClickListener(v -> jumpInteract(ch));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 4);
            card.addView(b, lp);
        }
        choiceBox.addView(card, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        choiceBox.setVisibility(View.VISIBLE);
        setControls(false);
    }

    /** 跳到选中的互动节点：新开一个同参数播放页，带上剧情图和节点编号。 */
    private void jumpInteract(Models.Choice ch) {
        Intent i = new Intent(this, PlayerActivity.class);
        i.putExtra("aid", aid);
        i.putExtra("cid", ch.cid);
        i.putExtra("bvid", bvid);
        i.putExtra("title", title);
        i.putExtra("qn", qn);
        i.putExtra("graph", graphVersion);
        i.putExtra("edge", ch.edge);
        i.putExtra("queueIndex", queueIdx);
        startActivity(i);
        overridePendingTransition(0, 0);
        finish();
    }

    private void open() {
        attachKey = null;
        triedFile.set(false);
        abA = -1;
        abB = -1;
        if (fromLocal) {
            openLocalExtras();
            return;
        }
        if (liveUrl != null) {
            // 直播模式：画面由 attach() 交给系统播放器，这里不需要再取流
            if (titleTv != null && title != null) titleTv.setText(Ui.ellipsis(title, 24));
            return;
        }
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
                android.util.Log.e("BW", "play qn=" + qn + " got=" + pi.quality + " graph=" + pi.graphVersion);
                try {
                    danmakus = filterShield(BiliApi.danmaku(cid));
                } catch (Throwable ignored) {
                }
                Ui.ui(() -> {
                    if (dmLayer != null) dmLayer.setItems(danmakus);
                    applyDanmakuVisibility();
                });
                if (graphVersion == 0) {
                    try {
                        graphVersion = BiliApi.graphVersion(aid, cid);
                    } catch (Throwable ignored) {
                    }
                }
                if (graphVersion > 0) loadChoices();
                Ui.ui(() -> {
                    if (qualityTv != null) qualityTv.setText(pi.qualityName());
                    if (pi.quality != qn) {
                        Ui.toast(this, "片源只给到 " + pi.qualityName() + "，已按这档播");
                    }
                    if (surface != null) attach();
                    restoreSub();
                });
            } catch (Throwable t) {
                android.util.Log.e("BW", "play fail " + t);
                final String msg = Ui.msg(t, "取流失败");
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

    /** 按设置的屏蔽词过滤弹幕。 */
    /** 弹幕归一：全角转半角、去空白/变体符、keycap 数字拆成裸数字，防止用 ７８ 或 7️⃣8️⃣ 绕过屏蔽。 */
    private static String normDanmaku(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            int cp = s.codePointAt(i);
            if (cp > 0xFFFF) i++;
            if (cp == 0x20E3) continue; // keycap 组合符
            if (cp >= 0xFF10 && cp <= 0xFF19) cp = cp - 0xFF10 + '0';
            else if (cp >= 0xFF21 && cp <= 0xFF3A) cp = cp - 0xFF21 + 'A';
            else if (cp >= 0xFF41 && cp <= 0xFF5A) cp = cp - 0xFF41 + 'a';
            if (cp == 0xFE0F || cp == 0x200D || cp == 0x20E3) continue;
            if (cp == ' ' || cp == '\u3000' || cp == '\t') continue;
            if ((cp >= 0x1F000 && cp <= 0x1FAFF) || (cp >= 0x2600 && cp <= 0x27BF)) continue;
            if (cp > 0xFFFF) continue;
            sb.append((char) cp);
        }
        return sb.toString().toLowerCase(java.util.Locale.ROOT);
    }

    private static java.util.List<Models.Danmaku> filterShield(java.util.List<Models.Danmaku> in) {
        if (in == null) return in;
        String raw = Prefs.get("dm_shield", "");
        int mf = Prefs.getInt("dm_mode_filter", 0);
        if (raw.isEmpty() && mf == 0) return in;
        String[] words = raw.split("[，,、\\s]+");
        java.util.List<Models.Danmaku> out = new java.util.ArrayList<>();
        for (Models.Danmaku d : in) {
            // 顶部/底部这类会盖住画面的弹幕，可以整体关掉
            if (mf != 0 && d.mode != mf) continue;
            boolean hit = false;
            String body = normDanmaku(d.text);
            String normWord = "";
            for (String w : words) {
                if (w.isEmpty()) continue;
                normWord = normDanmaku(w);
                if (!normWord.isEmpty() && body.contains(normWord)) {
                    hit = true;
                    break;
                }
            }
            if (!hit) out.add(d);
        }
        return out;
    }

    /** B 站官方面板同款色值与字号档位。 */
    private static final int[] DM_COLORS = {0xFFFFFF, 0xFF0000, 0xFF8000, 0xFFD700, 0x00FF00,
            0x00FFFF, 0x0000FF, 0x9B30FF, 0xFF69B4};
    private static final String[] DM_COLOR_NAMES = {"白", "红", "橙", "黄", "绿", "青", "蓝", "紫", "粉"};
    private static final int[] DM_FONTS = {18, 25, 36};
    private static final String[] DM_FONT_NAMES = {"小", "中", "大"};
    private static final int[] DM_MODES = {1, 5, 4};
    private static final String[] DM_MODE_NAMES = {"滚动", "顶部", "底部"};

    private void paintDot(View v, int color, boolean sel) {
        v.setBackground(Ui.stroke(0xFF000000 | (color & 0xFFFFFF),
                sel ? Ui.ACCENT : 0x44FFFFFF, 9, this));
    }

    private View dmDot(int color, boolean sel) {
        View v = new View(this);
        paintDot(v, color, sel);
        return v;
    }

    private void writeDanmaku() {
        if (!Net.logged()) {
            Ui.toast(this, "先登录再发");
            return;
        }
        final android.widget.EditText et = (android.widget.EditText) Sheet.field(this, "发一条弹幕");
        String lastDm = Prefs.get("dm_recent", "");
        if (!lastDm.isEmpty()) {
            et.setText(lastDm);
            et.setSelection(lastDm.length());
        }
        LinearLayout wrap = Ui.col(this);
        wrap.addView(et, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 34)));

        // 颜色：官方面板的九种基础色
        int saved = Prefs.getInt("dm_color", 0xFFFFFF);
        final int[] cIdx = {0};
        for (int i = 0; i < DM_COLORS.length; i++) if ((DM_COLORS[i] & 0xFFFFFF) == (saved & 0xFFFFFF)) cIdx[0] = i;
        wrap.addView(Ui.text(this, "颜色", 8, Ui.SUB));
        LinearLayout colorRow = Ui.row(this);
        colorRow.setGravity(Gravity.CENTER_VERTICAL);
        final View[] dots = new View[DM_COLORS.length];
        for (int i = 0; i < DM_COLORS.length; i++) {
            View dot = dmDot(DM_COLORS[i], i == cIdx[0]);
            dots[i] = dot;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 19), Ui.dp(this, 19));
            lp.rightMargin = Ui.dp(this, 4);
            final int idx = i;
            dot.setOnClickListener(v -> {
                cIdx[0] = idx;
                for (int k = 0; k < dots.length; k++) paintDot(dots[k], DM_COLORS[k], k == idx);
            });
            colorRow.addView(dot, lp);
        }
        wrap.addView(colorRow);

        // 字号：小 18 / 中 25 / 大 36
        int savedFont = Prefs.getInt("dm_font", 25);
        final int[] fIdx = {1};
        for (int i = 0; i < DM_FONTS.length; i++) if (DM_FONTS[i] == savedFont) fIdx[0] = i;
        wrap.addView(Ui.text(this, "大小", 8, Ui.SUB));
        LinearLayout fontRow = Ui.row(this);
        final TextView[] fp = new TextView[DM_FONTS.length];
        for (int i = 0; i < DM_FONTS.length; i++) {
            TextView t = Ui.pill(this, DM_FONT_NAMES[i], i == fIdx[0]);
            final int idx = i;
            t.setOnClickListener(v -> {
                fIdx[0] = idx;
                for (int k = 0; k < fp.length; k++) Ui.pillSet(fp[k], k == idx);
            });
            fp[i] = t;
            LinearLayout.LayoutParams lp = Ui.lp(0, Ui.dp(this, 26), 1f);
            lp.rightMargin = Ui.dp(this, 4);
            fontRow.addView(t, lp);
        }
        wrap.addView(fontRow);

        // 位置：滚动 / 顶部 / 底部
        int savedMode = Prefs.getInt("dm_mode", 1);
        final int[] mIdx = {0};
        for (int i = 0; i < DM_MODES.length; i++) if (DM_MODES[i] == savedMode) mIdx[0] = i;
        wrap.addView(Ui.text(this, "位置", 8, Ui.SUB));
        LinearLayout modeRow = Ui.row(this);
        final TextView[] mp = new TextView[DM_MODES.length];
        for (int i = 0; i < DM_MODES.length; i++) {
            TextView t = Ui.pill(this, DM_MODE_NAMES[i], i == mIdx[0]);
            final int idx = i;
            t.setOnClickListener(v -> {
                mIdx[0] = idx;
                for (int k = 0; k < mp.length; k++) Ui.pillSet(mp[k], k == idx);
            });
            mp[i] = t;
            LinearLayout.LayoutParams lp = Ui.lp(0, Ui.dp(this, 26), 1f);
            lp.rightMargin = Ui.dp(this, 4);
            modeRow.addView(t, lp);
        }
        wrap.addView(modeRow);

        Sheet.confirmView(this, "发弹幕", wrap, "发送", () -> {
            String msg = et.getText().toString().trim();
            if (msg.isEmpty()) {
                Ui.toast(this, "内容不能为空");
                return;
            }
            long p0 = 0;
            try {
                if (player != null && prepared) p0 = player.getCurrentPosition();
            } catch (Throwable ignored) {
            }
            final long pos = p0;
            final int color = DM_COLORS[cIdx[0]];
            final int font = DM_FONTS[fIdx[0]];
            final int mode = DM_MODES[mIdx[0]];
            Prefs.set("dm_color", String.valueOf(color));
            Prefs.set("dm_font", String.valueOf(font));
            Prefs.set("dm_mode", String.valueOf(mode));
            Ui.bg(() -> {
                String err = null;
                try {
                    BiliApi.sendDanmaku(cid, bvid, msg, pos, color, font, mode);
                } catch (Throwable t) {
                    err = Ui.msg(t, "发送失败");
                }
                final String e = err;
                if (e == null) Prefs.set("dm_recent", msg);
                Ui.ui(() -> Ui.toast(this, e == null ? "弹幕已发送" : e));
            });
        });
    }

    /** 弹幕层该不该出现，只在这个方法里决定。 */
    private void applyDanmakuVisibility() {
        if (dmLayer == null) return;
        boolean show = dmOn && !audioOnly;
        dmLayer.setVisibility(show ? View.VISIBLE : View.GONE);
        dmLayer.setRunning(dmOn);
    }

    private void toggleDanmaku() {
        dmOn = !dmOn;
        Prefs.setBool("dm_on", dmOn);
        applyDanmakuVisibility();
        if (dmBtn != null) Ui.setIconAlpha(dmBtn, dmOn ? 1f : 0.42f);
        Ui.toast(this, dmOn ? "弹幕开" : "弹幕关");
    }

    /** 简易滚动弹幕层：按播放时间从右向左滚，8 条轨道。 */
    static class DanmakuLayer extends View {
        private final PlayerActivity host;
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final java.util.List<Models.Danmaku> items = new java.util.ArrayList<>();
        private int[] laneOf;
        private final java.util.HashSet<String> seen = new java.util.HashSet<>();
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
            if (l == null) {
                invalidate();
                return;
            }
            boolean merge = Prefs.getBool("dm_merge", true);
            boolean force = Prefs.getBool("dm_force_scroll", false);
            java.util.HashMap<String, Double> last = new java.util.HashMap<>();
            for (Models.Danmaku d : l) {
                if (d == null || d.text == null) continue;
                Models.Danmaku c = d;
                if (force && (d.mode == 4 || d.mode == 5)) {
                    // 顶部/底部弹幕也按滚动处理
                    c = new Models.Danmaku();
                    c.time = d.time;
                    c.mode = 1;
                    c.size = d.size;
                    c.color = d.color;
                    c.text = d.text;
                }
                if (merge) {
                    double prev = last.containsKey(c.text) ? last.get(c.text) : -1;
                    if (prev >= 0 && Math.abs(c.time - prev) < 4) continue;
                }
                last.put(c.text, c.time);
                items.add(c);
            }
            laneOf = assignLanes();
            invalidate();
        }

        /** 预排轨道：让同一条轨道上的前一条尾巴先让出位置，尽量不叠加。 */
        private int[] assignLanes() {
            int n = items.size();
            int[] out = new int[n];
            int lanes = Prefs.getInt("dm_lines", 8);
            if (lanes < 2) lanes = 2;
            double speedF = Prefs.getInt("dm_speed", 100) / 100.0;
            if (speedF <= 0) speedF = 1;
            float w = getWidth() > 0 ? getWidth() : 240f;
            float base = baseSize();
            float gap = base * 0.9f;
            double[] free = new double[lanes];
            for (int i = 0; i < lanes; i++) free[i] = -100;
            for (int i = 0; i < n; i++) {
                Models.Danmaku d = items.get(i);
                float scale = d.size > 0 ? d.size / 25f : 1f;
                scale = Math.max(0.6f, Math.min(1.8f, scale));
                paint.setTextSize(base * scale);
                float tw = paint.measureText(d.text);
                int pick = -1;
                for (int L = 0; L < lanes; L++) {
                    if (free[L] <= d.time) {
                        pick = L;
                        break;
                    }
                }
                if (pick < 0) {
                    pick = 0;
                    for (int L = 1; L < lanes; L++) if (free[L] < free[pick]) pick = L;
                }
                out[i] = pick;
                double need = 8 / speedF * ((tw + gap) / (w + tw));
                free[pick] = d.time + Math.max(0.25, need);
            }
            paint.setTextSize(base);
            return out;
        }

        void setRunning(boolean r) {
            running = r;
            invalidate();
        }

        /** 命中屏幕上的某条弹幕，返回它的毫秒时间；没点中返回 -1。 */
        long hitTime(float px, float py) {
            if (!running || items.isEmpty() || getWidth() == 0) return -1;
            float sec = host.positionMs() / 1000f + Prefs.getInt("dm_offset", 0) / 1000f;
            int lanes = Prefs.getInt("dm_lines", 8);
            if (lanes < 2) lanes = 2;
            float area = Prefs.getInt("dm_area", 60) / 100f;
            float laneH = getHeight() * area / lanes;
            float base = baseSize();
            long hit = -1;
            float bestDy = Float.MAX_VALUE;
            for (Models.Danmaku d : items) {
                float speedF = Prefs.getInt("dm_speed", 100) / 100f;
                if (speedF <= 0) speedF = 1f;
                if (d.time > sec || sec - d.time > 8 / speedF) continue;
                if (d.mode == 7 || d.mode == 8) continue;
                float prog = (sec - (float) d.time) * speedF / 8f;
                if (prog >= 1f) continue;
                float scale = d.size > 0 ? d.size / 25f : 1f;
                scale = Math.max(0.6f, Math.min(1.8f, scale));
                paint.setTextSize(base * scale);
                float tw = paint.measureText(d.text);
                float x = getWidth() - prog * (getWidth() + tw);
                int lane = Math.abs((d.text.hashCode() ^ (int) d.time)) % lanes;
                float y = laneH * (lane + 0.85f);
                if (px >= x && px <= x + tw && py >= y - base * scale * 1.1f && py <= y + base * 0.4f) {
                    float dy = Math.abs(py - (y - base * scale * 0.4f));
                    if (dy < bestDy) {
                        bestDy = dy;
                        hit = (long) (d.time * 1000);
                    }
                }
            }
            paint.setTextSize(base);
            return hit;
        }

        /** 基准字号（设置里的弹幕字号），单条按官方 18/25/36 等比缩放。 */
        private float baseSize() {
            return Ui.sp(getContext(), Prefs.getInt("dm_size", 8));
        }

        @Override
        protected void onDraw(android.graphics.Canvas canvas) {
            super.onDraw(canvas);
            if (!running || items.isEmpty() || getWidth() == 0) return;
            float sec = host.positionMs() / 1000f + Prefs.getInt("dm_offset", 0) / 1000f;
            int lanes = Prefs.getInt("dm_lines", 8);
            if (lanes < 2) lanes = 2;
            float area = Prefs.getInt("dm_area", 60) / 100f;
            float laneH = getHeight() * area / lanes;
            float base = baseSize();
            boolean noOverlap = Prefs.getBool("dm_no_overlap", true) && laneOf != null
                    && laneOf.length == items.size();
            boolean dedupe = Prefs.getBool("dm_dedupe", true);
            int cap = Prefs.getInt("dm_max", 0);
            int drawn = 0;
            if (dedupe) seen.clear();
            for (int idx = 0; idx < items.size(); idx++) {
                if (cap > 0 && drawn >= cap) break;
                Models.Danmaku d = items.get(idx);
                if (dedupe && !seen.add(d.text)) continue;
                float speedF = Prefs.getInt("dm_speed", 100) / 100f;
                if (speedF <= 0) speedF = 1f;
                if (d.time > sec || sec - d.time > 8 / speedF) continue;
                if (d.mode == 7 || d.mode == 8) continue;
                float prog = (sec - (float) d.time) * speedF / 8f;
                if (prog >= 1f) continue;
                float scale = d.size > 0 ? d.size / 25f : 1f;
                scale = Math.max(0.6f, Math.min(1.8f, scale));
                paint.setTextSize(base * scale);
                float tw = paint.measureText(d.text);
                float x = getWidth() - prog * (getWidth() + tw);
                int lane = noOverlap ? laneOf[idx]
                        : Math.abs((d.text.hashCode() ^ (int) d.time)) % lanes;
                float y = laneH * (lane + 0.85f);
                int alpha = Prefs.getInt("dm_alpha", 100);
                int color = 0xFF000000 | (d.color & 0xFFFFFF);
                color = (color & 0x00FFFFFF) | (((alpha * 255 / 100) & 0xFF) << 24);
                paint.setColor(color);
                canvas.drawText(d.text, x, y, paint);
            }
            paint.setTextSize(base);
            postInvalidateDelayed(70);
        }
    }

    /** 高能进度条：把弹幕按时间分桶，用柱高表示那一段的弹幕热度。 */
    static class HeatBar extends View {
        private final PlayerActivity host;
        private final android.graphics.Paint paint = new android.graphics.Paint(
                android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final int bins = 96;

        HeatBar(PlayerActivity h) {
            super(h);
            this.host = h;
            paint.setColor(0x99FB7299);
        }

        @Override
        protected void onDraw(android.graphics.Canvas cv) {
            super.onDraw(cv);
            if (!Prefs.getBool("heat_bar", true)) return;
            java.util.List<Models.Danmaku> ds = host.danmakus;
            int total = host.totalMs();
            if (ds == null || ds.isEmpty() || total <= 1000 || getWidth() <= 0) return;
            int[] cnt = new int[bins];
            int max = 1;
            for (Models.Danmaku d : ds) {
                if (d.time <= 0) continue;
                int i = (int) (d.time * 1000L * bins / total);
                if (i < 0) continue;
                if (i >= bins) i = bins - 1;
                cnt[i]++;
                if (cnt[i] > max) max = cnt[i];
            }
            float w = getWidth() / (float) bins;
            float h = getHeight();
            for (int i = 0; i < bins; i++) {
                if (cnt[i] <= 0) continue;
                float f = (float) Math.sqrt(cnt[i] / (float) max);
                float bh = Math.max(2f, h * f);
                cv.drawRect(i * w + 0.6f, h - bh, (i + 1) * w - 0.6f, h, paint);
            }
            postInvalidateDelayed(1500);
        }
    }

    private int totalMs() {
        try {
            if (player != null && prepared) return Math.max(1, player.getDuration());
        } catch (Throwable ignored) {
        }
        return 0;
    }

    /** 本地缓存播放：读同名封面、弹幕、字幕，网络接口一个都不走。 */
    private void openLocalExtras() {
        String uri = getIntent().getStringExtra("local_uri");
        if (uri == null) return;
        String path = uri.startsWith("file://") ? uri.substring(7)
                : (uri.startsWith("file:") ? uri.substring(5) : uri);
        final File f = new File(path);
        final String base = f.getName().replaceAll("(?i)\\.mp4$", "");
        final File dir = f.getParentFile();
        if (dir == null) return;

        File cover = new File(dir, base + ".jpg");
        if (cover.isFile() && cover.length() > 512) {
            coverView = new ImageView(this);
            coverView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            frame.addView(coverView, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            ImageLoader.load(cover.getAbsolutePath(), coverView,
                    Math.max(Ui.width(this), Ui.height(this)));
        }

        File dm = new File(dir, base + ".dm.json");
        if (dm.isFile()) {
            Ui.bg(() -> {
                java.util.List<Models.Danmaku> ds = new java.util.ArrayList<>();
                try {
                    org.json.JSONArray a = new org.json.JSONArray(readText(dm));
                    for (int i = 0; i < a.length(); i++) {
                        org.json.JSONObject o = a.optJSONObject(i);
                        if (o == null) continue;
                        Models.Danmaku d = new Models.Danmaku();
                        d.time = o.optDouble("t", 0);
                        d.mode = o.optInt("m", 1);
                        d.color = o.optInt("c", 0xFFFFFF);
                        d.text = o.optString("s", "");
                        if (!d.text.isEmpty()) ds.add(d);
                    }
                } catch (Throwable ignored) {
                }
                final java.util.List<Models.Danmaku> got = ds;
                Ui.ui(() -> {
                    danmakus = filterShield(got);
                    if (dmLayer != null) dmLayer.setItems(danmakus);
                    applyDanmakuVisibility();
                });
            });
        }

        File idx = new File(dir, base + ".subs.json");
        if (idx.isFile()) {
            Ui.bg(() -> {
                java.util.List<String[]> langs = new java.util.ArrayList<>();
                try {
                    org.json.JSONArray a = new org.json.JSONArray(readText(idx));
                    for (int i = 0; i < a.length(); i++) {
                        org.json.JSONObject o = a.optJSONObject(i);
                        if (o == null) continue;
                        String file = o.optString("file", "");
                        if (file.isEmpty() || !new File(file).isFile()) continue;
                        langs.add(new String[]{o.optString("lan", ""),
                                o.optString("doc", ""), "file://" + file});
                    }
                } catch (Throwable ignored) {
                }
                final java.util.List<String[]> got = langs;
                Ui.ui(() -> {
                    subLangs = got;
                    if (got.isEmpty()) return;
                    java.util.List<String[]> sel = pickFromPrefs(got);
                    if (sel.isEmpty() && subAuto) sel = autoPick(got);
                    if (!sel.isEmpty()) applySubSelection(sel, true);
                });
            });
        }
    }

    private static String readText(File f) throws IOException {
        byte[] raw = Store.read(f);
        return new String(raw, java.nio.charset.Charset.forName("UTF-8"));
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
            android.net.Uri u = android.net.Uri.parse(uri);
            if (u != null && "file".equals(u.getScheme()) && u.getPath() != null) {
                // 文件和后台录制的路径里有中文/空格/#，走解码后的裸路径最稳
                player.setDataSource(u.getPath());
            } else {
                player.setDataSource(this, u);
            }
            if (surface != null) player.setSurface(surface);
            player.setOnVideoSizeChangedListener((mp, w, h) -> onVideoSize(w, h));
            player.setOnPreparedListener(mp -> {
                prepared = true;
                if (coverView != null) coverView.setVisibility(View.GONE);
                applySpeed(perVideoSpeed());
            restoreMute();
                applyResume(mp);
                if (muted) mp.setVolume(0f, 0f);
                mp.start();
                if (playTv != null) setPlayGlyph(true);
                fitVideo();
                applyAudioOnly();
                handler.post(ticker);
            });
            player.setOnCompletionListener(mp -> {
                if (sleepAfterEpisode) {
                    sleepAfterEpisode = false;
                    if (playTv != null) setPlayGlyph(false);
                    Ui.toast(this, "播完暂停");
                    return;
                }
                if (repeatMode() == 1) {
                    mp.seekTo(0);
                    mp.start();
                } else if (queueIdx >= 0) {
                    jumpBy(1);
                } else if (season > 0 && parts != null && partIndex + 1 < parts.size()) {
                    switchPart(parts.get(partIndex + 1), partIndex + 1);
                } else if (repeatMode() == 2 && parts != null && parts.size() > 1) {
                    switchPart(parts.get(0), 0);
                } else {
                    if (playTv != null) setPlayGlyph(false);
                    Ui.toast(this, "播放结束");
                }
            });
            player.prepareAsync();
        } catch (Throwable t) {
            Ui.toast(this, "这个文件播不了，系统可能不支持它的格式");
            finish();
        }
    }

    /** 直播/串流入口：电视直播、网络电视台直接丢给系统播放器（原生支持 HLS）。 */
    public static android.content.Intent streamIntent(android.content.Context c, String url, String name) {
        return streamIntent(c, url, name, null);
    }

    /** referer 为空时按 B 站默认头；电台/音乐直链传各自站点，避免被防盗链掐掉。 */
    public static android.content.Intent streamIntent(android.content.Context c, String url,
                                                      String name, String referer) {
        android.content.Intent i = new android.content.Intent(c, PlayerActivity.class);
        i.putExtra("stream_url", url);
        i.putExtra("title", name == null ? "直播" : name);
        if (referer != null && !referer.isEmpty()) i.putExtra("stream_referer", referer);
        return i;
    }

    private void attachLive(String url) {
        attachLive(new String[]{url}, 0);
    }

    /** 多源直播：先在后台把主播放列表拆开挑一条能播的子清单，再交给系统播放器。 */
    private void attachLive(final String[] sources, final int idx) {
        final int at = Math.max(0, Math.min(idx, sources.length - 1));
        final String raw = sources[at];
        releasePlayer();
        if (titleTv != null && sources.length > 1) {
            titleTv.setText(title + "  ·  源 " + (at + 1) + "/" + sources.length);
        }
        Ui.bg(() -> {
            String ref = getIntent().getStringExtra("stream_referer");
            if (ref == null) ref = "";
            String url = LiveUrl.best(raw, ref);
            final String u = url;
            final String r = ref;
            Ui.ui(() -> startLive(u, r, sources, at));
        });
    }

    private int liveRetry;   // 电台源偶发 503，同一条源重试几次再判定坏掉

    private void startLive(final String url, final String ref, final String[] sources, final int at) {
        livePlaying = url;
        try {
            player = new MediaPlayer();
            player.setDataSource(this, android.net.Uri.parse(url),
                    LiveUrl.liveHeaders(ref));
            if (surface != null) player.setSurface(surface);
            player.setOnVideoSizeChangedListener((mp, w, h) -> onVideoSize(w, h));
            player.setOnPreparedListener(mp -> {
                prepared = true;
                liveRetry = 0;
                if (coverView != null) coverView.setVisibility(View.GONE);
                mp.start();
                if (playTv != null) setPlayGlyph(true);
                fitVideo();
                applyAudioOnly();
                handler.post(ticker);
            });
            player.setOnErrorListener((mp, what, extra) -> {
                // 这条源挂了：同频道还有备用源就自动换，不用退出去重选
                if (sources != null && at + 1 < sources.length) {
                    Ui.toast(PlayerActivity.this, "源 " + (at + 1) + " 播不了，自动换源 " + (at + 2));
                    attachLive(sources, at + 1);
                    return true;
                }
                // 单源（电台 mp3）常见的是服务器瞬断，同一条源隔 2 秒重试两次再放弃
                if ((sources == null || sources.length == 1) && liveRetry < 2
                        && !url.contains(".m3u8")) {
                    liveRetry++;
                    Ui.toast(PlayerActivity.this, liveRetry == 1 ? "源没响应，重试一次" : "再试一次");
                    handler.postDelayed(() -> attachLive(sources == null
                            ? new String[]{url} : sources, at), 2000);
                    return true;
                }
                liveRetry = 0;
                if (titleTv != null) titleTv.setText("直播源不可用");
                Ui.toast(PlayerActivity.this, sources != null && sources.length > 1
                        ? "这个频道的源都播不了，换一个台试试"
                        : "这个直播源播不了，回上一页换个台");
                return true;
            });
            player.setOnCompletionListener(mp -> {
                if (playTv != null) setPlayGlyph(false);
            });
            player.prepareAsync();
        } catch (Throwable t) {
            if (sources != null && at + 1 < sources.length) {
                attachLive(sources, at + 1);
                return;
            }
            Ui.toast(this, "直播源打不开：" + (t.getMessage() == null ? "" : t.getMessage()));
        }
    }

    private void attach() {
        if (fromLocal) {
            attachLocal(getIntent().getStringExtra("local_uri"));
            return;
        }
        String live = getIntent().getStringExtra("stream_url");
        if (live != null && !live.isEmpty()) {
            String[] all = getIntent().getStringArrayExtra("stream_urls");
            if (all == null || all.length == 0) {
                all = new String[]{live};
            }
            // 扩展/其它应用已经给出可直连的地址：别再拉整段去嗅探 m3u8，直接播
            if (getIntent().getBooleanExtra("stream_direct", false)) {
                releasePlayer();
                String ref = getIntent().getStringExtra("stream_referer");
                startLive(live, ref == null ? "" : ref, all, 0);
                return;
            }
            attachLive(all, 0);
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
            playCacheUrl = safe(info.url);
            String local = StreamServer.publish(playCacheUrl);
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
                if (percent >= 100) return;
                bufferPrefix = "缓冲 " + percent + "%";
            });
            player.setOnInfoListener((mp, what, extra) -> {
                if (bufferTv != null) {
                    if (what == MediaPlayer.MEDIA_INFO_BUFFERING_START) {
                        buffering = true;
                        bufferPrefix = "缓冲中";
                        rxMark = -1;
                        bufferTv.setVisibility(View.VISIBLE);
                        bufferTv.setText(Lang.t("缓冲中 · 测速…"));
                        handler.post(netTick);
                    } else if (what == MediaPlayer.MEDIA_INFO_BUFFERING_END) {
                        buffering = false;
                        handler.removeCallbacks(netTick);
                        bufferTv.setVisibility(View.GONE);
                    }
                }
                return false;
            });
            player.setOnPreparedListener(mp -> {
                prepared = true;
                streaming = true;
                buffering = false;
                if (bufferTv != null) bufferTv.setVisibility(View.GONE);
                applyDanmakuVisibility();
                applySpeed(perVideoSpeed());
            restoreMute();
                if (pendingSeek > 0) {
                    mp.seekTo(pendingSeek);
                    pendingSeek = 0;
                } else {
                    applyResume(mp);
                }
                applyAudioOnly();
                applySkipAndStart(mp);
                mp.start();
                setPlayGlyph(true);
                fitVideo();
                handler.removeCallbacks(ticker);
                handler.post(ticker);
                autoHide();
            });
            player.setOnVideoSizeChangedListener((mp, w, h) -> {
                videoW = w;
                videoH = h;
                fitVideo();
                if (Prefs.getInt("orient", 0) == 5) applyOrient();
            });
            player.setOnCompletionListener(mp -> onStreamComplete());
            player.setOnErrorListener((mp, what, extra) -> {
                streaming = false;
                buffering = false;
                if (bufferTv != null) bufferTv.setVisibility(View.GONE);
                if (dmLayer != null) dmLayer.setVisibility(View.GONE);
                android.util.Log.e("BW", "stream err " + what + "/" + extra);
                if (triedFile.compareAndSet(false, true)) {
                    updateBuffer("重连…");
                    attachStream();
                    return true;
                }
                if (!Prefs.getBool("auto_backup", true)) {
                    Ui.toast(this, "这条线路播不动，换清晰度试试");
                    return true;
                }
                if (!info.backups.isEmpty()) {
                    info.url = info.backups.remove(0);
                    triedFile.set(false);
                    Ui.toast(this, "换备用线路");
                    attachStream();
                    return true;
                }
                Ui.toast(this, "这条线路播不动，换清晰度试试");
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
                applySpeed(perVideoSpeed());
            restoreMute();
                if (pendingSeek > 0) {
                    mp.seekTo(pendingSeek);
                    pendingSeek = 0;
                } else {
                    applyResume(mp);
                }
                applyAudioOnly();
                mp.start();
                setPlayGlyph(true);
                fitVideo();
                handler.removeCallbacks(ticker);
                handler.post(ticker);
                autoHide();
            });
            player.setOnCompletionListener(mp -> {
                if (sleepAfterEpisode) {
                    sleepAfterEpisode = false;
                    setPlayGlyph(false);
                    handler.removeCallbacks(ticker);
                    setControls(true);
                    Ui.toast(this, "播完暂停");
                    return;
                }
                if (repeatMode() == 1) {
                    try {
                        mp.seekTo(0);
                        mp.start();
                    } catch (Throwable ignored) {
                    }
                    return;
                }
                if (queueIdx >= 0 && PlayQueue.at(queueIdx + 1) != null) {
                    Ui.toast(this, "播完自动下一条");
                    jumpBy(1);
                    return;
                }
                setPlayGlyph(false);
                handler.removeCallbacks(ticker);
                setControls(true);
                Ui.toast(this, "播放结束，点播放可重看");
            });
            player.setOnVideoSizeChangedListener((mp, w, h) -> {
                videoW = w;
                videoH = h;
                fitVideo();
                if (Prefs.getInt("orient", 0) == 5) applyOrient();
            });
            player.setOnErrorListener((mp, what, extra) -> {
                if (!Prefs.getBool("auto_backup", true)) {
                    Ui.toast(this, "播放失败：" + what + "/" + extra);
                    setPlayGlyph(false);
                    return true;
                }
                if (!info.backups.isEmpty()) {
                    String alt = info.backups.remove(0);
                    info.url = alt;
                    Ui.toast(this, "主线路失败，切备用");
                    attach();
                    return true;
                }
                Ui.toast(this, "播放失败：" + what + "/" + extra);
                setPlayGlyph(false);
                return true;
            });
            player.prepareAsync();
        } catch (Throwable t) {
            Ui.toast(this, "播放器起不来：" + t.getMessage());
        }
    }

    /* ---------------- 手势 ---------------- */

    private static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private boolean zoomed() {
        return zoom > 1.02f;
    }

    /** 单点触摸屏没有两指，用按钮按 1×→2×→3×→1× 循环缩放。 */
    private void cycleZoom() {
        if (!zoomed()) {
            zoom = 2f;
            panX = 0;
            panY = 0;
        } else if (zoom < 2.9f) {
            zoom = 3f;
        } else {
            zoom = 1f;
            panX = 0;
            panY = 0;
        }
        clampPan();
        applyTransform();
        showHint(String.format(java.util.Locale.US, "缩放 %.1f× · 上下滑可拖动", zoom));
    }


    private boolean gestureEvent(View v, MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    gestureMode = G_UNDECIDED;
                    downX = lastX = e.getX();
                    downY = lastY = e.getY();
                    downMs = SystemClock.uptimeMillis();
                    downPos = (player != null && prepared) ? player.getCurrentPosition() : 0;
                    dropTimer(longPressRun);
                    longPressRun = () -> {
                        if (gestureMode == G_UNDECIDED && Prefs.getBool("speed_longpress", true)
                                && player != null && prepared) {
                            gestureMode = G_LONG;
                            longSpeedBackup = speed;
                            float rate = Math.max(1.5f, Math.min(4f,
                                    Prefs.getInt("speed_longpress_rate", 2)));
                            applySpeed(rate);
                            showHint(rate == 3f ? "3× 快放中" : (rate == 4f ? "4× 快放中" : "2× 快放中"));
                        }
                    };
                    handler.postDelayed(longPressRun, 550);
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float x = e.getX(), y = e.getY();
                    float tdx = x - downX, tdy = y - downY;
                    if (gestureMode == G_UNDECIDED && !Prefs.getBool("swipe_gesture", true)) {
                        return true;
                    }
                    if (gestureMode == G_UNDECIDED) {
                        if (Math.abs(tdx) > 14 && Math.abs(tdx) > Math.abs(tdy) * 1.4f) {
                            gestureMode = G_SEEK;
                            dropTimer(longPressRun);
                        } else if (Math.abs(tdy) > 14 && Math.abs(tdy) > Math.abs(tdx)) {
                            dropTimer(longPressRun);
                            if (zoomed()) {
                                gestureMode = G_PAN;
                            } else {
                                gestureMode = downX < v.getWidth() * 0.5f ? G_BRIGHT : G_VOL;
                                if (gestureMode == G_BRIGHT) {
                                    float b = getWindow().getAttributes().screenBrightness;
                                    brightBase = b < 0 ? 0.55f : b;
                                }
                            }
                        }
                    }
                    float gain = gestureGain();
                    if (gestureMode == G_SEEK && player != null && prepared) {
                        int total = Math.max(1, player.getDuration());
                        float per = total / (float) Math.max(1, v.getWidth());
                        seekTargetPx = (int) clamp(downPos + tdx * per * 1.3f * gain, 0, total - 1);
                        showHint(PlayerActivity.fmt(seekTargetPx) + " / " + PlayerActivity.fmt(total));
                    } else if (gestureMode == G_BRIGHT) {
                        float b = clamp(brightBase - tdy * gain / (v.getHeight() * 0.8f), 0.03f, 1f);
                        WindowManager.LayoutParams lp = getWindow().getAttributes();
                        lp.screenBrightness = b;
                        getWindow().setAttributes(lp);
                        showHint("亮度 " + Math.round(b * 100) + "%");
                    } else if (gestureMode == G_VOL) {
                        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
                        if (am != null) {
                            int max = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
                            int cur = am.getStreamVolume(AudioManager.STREAM_MUSIC);
                            int tgt = Math.round(cur - tdy * gain / (v.getHeight() * 0.7f) * max);
                            tgt = Math.max(0, Math.min(max, tgt));
                            if (tgt != cur) am.setStreamVolume(AudioManager.STREAM_MUSIC, tgt, 0);
                            showHint("音量 " + Math.round(tgt * 100f / max) + "%");
                        }
                    } else if (gestureMode == G_PAN && zoomed()) {
                        panX += x - lastX;
                        panY += y - lastY;
                        clampPan();
                        applyTransform();
                    }
                    lastX = x;
                    lastY = y;
                    return true;
                }
                case MotionEvent.ACTION_UP: {
                    dropTimer(longPressRun);
                    long elapsed = SystemClock.uptimeMillis() - downMs;
                    if (gestureMode == G_LONG) {
                        applySpeed(longSpeedBackup);
                        hideHintSoon();
                    } else if (gestureMode == G_SEEK) {
                        if (player != null && prepared) {
                            seekToMs(seekTargetPx);
                            updateProgress();
                        }
                        hideHintSoon();
                    } else if (gestureMode == G_BRIGHT || gestureMode == G_VOL) {
                        hideHintSoon();
                    } else if (gestureMode == G_UNDECIDED) {
                        handleTap(e.getX(), e.getY());
                    }
                    gestureMode = G_NONE;
                    return true;
                }
                case MotionEvent.ACTION_POINTER_UP:
                    gestureMode = G_NONE;
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    dropTimer(longPressRun);
                    if (gestureMode == G_LONG) applySpeed(longSpeedBackup);
                    gestureMode = G_NONE;
                    return true;
            }
            return true;
    }

    private void dropTimer(Runnable r) {
        if (r != null) handler.removeCallbacks(r);
    }

    /** 单击显示/隐藏控件，双击播放暂停（放大时双击先复位）。 */
    private void handleTap(float x, float y) {
        // 空降弹幕：点到屏幕上的弹幕文字就直接跳到那条弹幕的时间
        if (dmOn && dmLayer != null && dmLayer.getVisibility() == View.VISIBLE) {
            long t = dmLayer.hitTime(x, y);
            if (t > 0) {
                seekToMs((int) t);
                showHint("空降到 " + fmt((int) (t / 1000)) + " · 来自弹幕");
                autoHide();
                return;
            }
        }
        final long now = SystemClock.uptimeMillis();
        boolean near = Math.abs(x - lastTapX) < 34 && Math.abs(y - lastTapY) < 34;
        if (now - lastTapMs < 360 && near) {
            lastTapMs = 0;
            dropTimer(tapPending);
            if (zoomed()) {
                resetZoom();
                showHint("已复位");
            } else {
                float w = Ui.width(this);
                if ("seek".equals(Prefs.get("tap_action", "pause"))
                        || x < w / 3f || x > w * 2f / 3f) {
                    // 双击左右两侧：不管设置如何都当快退/快进用，中间才是播放暂停
                    int step = Math.max(5, Prefs.getInt("seek_step", 10));
                    seekBy(x < w / 2f ? -step : step);
                } else {
                    togglePlay();
                }
            }
            return;
        }
        lastTapMs = now;
        lastTapX = x;
        lastTapY = y;
        dropTimer(tapPending);
        tapPending = () -> {
            if (lastTapMs == now) {
                lastTapMs = 0;
                toggleControls();
            }
        };
        handler.postDelayed(tapPending, 340);
    }

    private float gestureGain() {
        try {
            float g = Float.parseFloat(Prefs.get("gesture_gain", "1"));
            return g <= 0 ? 1f : g;
        } catch (Throwable t) {
            return 1f;
        }
    }

    private void resetZoom() {
        zoom = 1f;
        panX = 0;
        panY = 0;
        applyTransform();
    }

    private void clampPan() {
        if (texture == null) return;
        int w = texture.getWidth(), h = texture.getHeight();
        float mx = Math.max(0, (zoom - 1f) * w / 2f);
        float my = Math.max(0, (zoom - 1f) * h / 2f);
        panX = clamp(panX, -mx, mx);
        panY = clamp(panY, -my, my);
    }

    private void applyTransform() {
        if (texture == null) return;
        int w = texture.getWidth(), h = texture.getHeight();
        if (w <= 0 || h <= 0) return;
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setScale(mirrored ? -zoom : zoom, zoom, w / 2f, h / 2f);
        m.postTranslate(panX, panY);
        texture.setTransform(m);
    }

    static String fmt(int ms) {
        if (ms < 0) ms = 0;
        int s = ms / 1000;
        return String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60);
    }

    /* ---------------- 歌词（音乐模式） ---------------- */

    /** 后台取歌词：先按音源 id，取不到再按「歌名 歌手」跨平台找一遍。 */
    private void loadLyrics() {
        final String mt = musicTitle, ma = musicArtist, mi = musicId;
        final int msrc = musicSrc;
        Thread t = new Thread(() -> {
            String lrc = "";
            try {
                MusicApi.Song song = new MusicApi.Song();
                song.title = mt;
                song.artist = ma;
                song.id = mi;
                song.source = msrc;
                lrc = MusicApi.lyric(song);
            } catch (Throwable ignored) {
            }
            if (lrc == null || lrc.trim().isEmpty()) {
                try {
                    lrc = MusicApi.lyricByQuery(mt, ma);
                } catch (Throwable ignored) {
                }
            }
            final String got = lrc == null ? "" : lrc;
            Ui.ui(() -> {
                if (isFinishing()) return;
                parseLrc(got);
                if (lyrLines.isEmpty()) {
                    showHint("这首没找到歌词");
                    return;
                }
                lyrIdx = -1;
                updateLyric();
                showHint("歌词已加载 · " + lyrLines.size() + " 行");
            });
        }, "bw-lyric");
        t.setDaemon(true);
        t.start();
    }

    /** LRC 解析：一行可以带多个时间标签，[ti:]/[ar:] 之类直接跳过。 */
    private void parseLrc(String lrc) {
        lyrTimes.clear();
        lyrLines.clear();
        if (lrc == null || lrc.trim().isEmpty()) return;
        java.util.regex.Pattern P = java.util.regex.Pattern
                .compile("(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?");
        for (String raw : lrc.replace("\r", "").split("\n")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            java.util.List<Long> ts = new java.util.ArrayList<>();
            while (line.startsWith("[")) {
                int close = line.indexOf(']');
                if (close <= 0) break;
                String head = line.substring(1, close);
                java.util.regex.Matcher m = P.matcher(head);
                if (m.matches()) {
                    long v = Long.parseLong(m.group(1)) * 60000L + Long.parseLong(m.group(2)) * 1000L;
                    String frac = m.group(3);
                    if (frac != null) {
                        if (frac.length() == 1) v += Long.parseLong(frac) * 100;
                        else if (frac.length() == 2) v += Long.parseLong(frac) * 10;
                        else v += Long.parseLong(frac);
                    }
                    ts.add(v);
                    line = line.substring(close + 1).trim();
                } else {
                    break;
                }
            }
            if (ts.isEmpty() || line.isEmpty()) continue;
            for (long v : ts) {
                int at = lyrTimes.size();
                while (at > 0 && lyrTimes.get(at - 1)[0] > v) at--;
                lyrTimes.add(at, new long[]{v});
                lyrLines.add(at, line);
            }
        }
    }

    /** 每 500ms 跟一次播放进度，换行才动界面。 */
    private void updateLyric() {
        if (!musicMode || lyricBox == null || lyrLines.isEmpty()) return;
        int pos = 0;
        try {
            if (player != null && prepared) pos = player.getCurrentPosition();
        } catch (Throwable ignored) {
        }
        int idx = -1;
        for (int i = 0; i < lyrTimes.size(); i++) {
            if (lyrTimes.get(i)[0] <= pos) idx = i;
            else break;
        }
        if (idx == lyrIdx) {
            if (lyricOn && lyricBox.getVisibility() != View.VISIBLE) lyricBox.setVisibility(View.VISIBLE);
            return;
        }
        lyrIdx = idx;
        lyrPrevTv.setText(idx > 0 ? lyrLines.get(idx - 1) : "");
        lyrCurTv.setText(idx >= 0 ? lyrLines.get(idx) : ("♪ " + musicTitle));
        lyrNextTv.setText(idx + 1 < lyrLines.size() ? lyrLines.get(idx + 1) : "");
        lyricBox.setVisibility(lyricOn ? View.VISIBLE : View.GONE);
    }

    private void toggleLyric() {
        lyricOn = !lyricOn;
        Prefs.setBool("lyric_on", lyricOn);
        if (lyricBtn != null) Ui.setIconAlpha(lyricBtn, lyricOn ? 1f : 0.42f);
        if (lyricBox != null && !lyrLines.isEmpty()) {
            lyricBox.setVisibility(lyricOn ? View.VISIBLE : View.GONE);
        }
        Ui.toast(this, lyricOn ? "歌词已开" : "歌词已关");
    }

    /** 点歌词 → 全屏看整首（带时间轴，当前行高亮）。 */
    private void openLyricSheet() {
        if (lyrLines.isEmpty()) {
            Ui.toast(this, "还没有歌词");
            loadLyrics();
            return;
        }
        android.widget.ScrollView sc = new android.widget.ScrollView(this);
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        int cur = lyrIdx;
        for (int i = 0; i < lyrLines.size(); i++) {
            LinearLayout r = Ui.row(this);
            long ms = lyrTimes.get(i)[0];
            TextView ts = Ui.text(this, fmt((int) (ms / 1000)), 8f, Ui.SUB);
            r.addView(ts, new LinearLayout.LayoutParams(Ui.dp(this, 34),
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            TextView tx = Ui.text(this, lyrLines.get(i), 9.5f, i == cur ? Ui.ACCENT : Ui.TEXT);
            tx.setSingleLine(false);
            if (i == cur) tx.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            r.addView(tx, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            box.addView(r);
        }
        sc.addView(box);
        StringBuilder all = new StringBuilder();
        for (String l : lyrLines) all.append(l).append('\n');
        final String text = all.toString();
        new AlertDialog.Builder(this)
                .setTitle("歌词 · " + musicTitle)
                .setView(sc)
                .setPositiveButton("关闭", null)
                .setNeutralButton("复制", (d, w) -> copyText(text))
                .show();
    }

    private void showHint(String text) {
        if (hintTv == null) return;
        hintTv.setText(text);
        hintTv.setVisibility(View.VISIBLE);
        dropTimer(hintHideRun);
        hintHideRun = () -> {
            if (hintTv != null) hintTv.setVisibility(View.GONE);
        };
        handler.postDelayed(hintHideRun, 1600);
    }

    private void hideHintSoon() {
        dropTimer(hintHideRun);
        hintHideRun = () -> {
            if (hintTv != null) hintTv.setVisibility(View.GONE);
        };
        handler.postDelayed(hintHideRun, 500);
    }

    private Runnable hintHideRun;

    private void toggleMirror() {
        mirrored = !mirrored;
        applyTransform();
        Ui.toast(this, mirrored ? "已镜像画面" : "已取消镜像");
    }

    /** 等比例把画面塞进容器，避免变形。 */
    private void fitVideo() {
        if (texture == null || frame == null) return;
        int cw = frame.getWidth();
        int ch = frame.getHeight();
        if (cw <= 0 || ch <= 0) return;
        if ((videoW <= 0 || videoH <= 0) && player != null) {
            try {
                videoW = player.getVideoWidth();
                videoH = player.getVideoHeight();
            } catch (Throwable ignored) {
            }
        }
        if (videoW <= 0 || videoH <= 0) {
            texture.setLayoutParams(new FrameLayout.LayoutParams(cw, ch));
            texture.setTranslationX(0);
            texture.setTranslationY(0);
            return;
        }
        int mode = Prefs.getInt("fit_mode", 0);
        int w, h;
        if (mode == 1) {
            // 拉伸铺满：视图就是整个画面区域，纹理自动填满
            w = cw;
            h = ch;
        } else {
            float k = Math.min((float) cw / videoW, (float) ch / videoH);
            if (mode == 2) {
                // 裁切铺满：按大的一边放大，超出部分被容器裁掉
                k = Math.max((float) cw / videoW, (float) ch / videoH);
            }
            w = Math.max(1, (int) (videoW * k));
            h = Math.max(1, (int) (videoH * k));
        }
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h);
        lp.gravity = Gravity.CENTER;
        texture.setLayoutParams(lp);
        applyTransform();
    }

    /** 画面尺寸就绪：先等比适配，再决定要不要为本地横向视频自动转屏。 */
    private void onVideoSize(int w, int h) {
        if (w <= 0 || h <= 0) return;
        videoW = w;
        videoH = h;
        if (coverView != null) coverView.setVisibility(View.GONE);
        fitVideo();
        if (Prefs.getInt("orient", 0) == 5) applyOrient();
        if (fromLocal) autoOrientLocal(w, h);
    }

    /** 本地横向视频在竖屏下自动横过来；用户固定过方向或关掉开关就不动。 */
    private void autoOrientLocal(int w, int h) {
        if (!Prefs.getBool("local_autorotate", true)) return;
        int o = Prefs.getInt("orient", 0);
        if (o == 1 || o == 2 || o == 3 || o == 4) return;
        if (w <= h || landscape) return;
        if (getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_LANDSCAPE) return;
        landscape = true;
        try {
            setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        } catch (Throwable ignored) {
        }
        handler.postDelayed(this::fitVideo, 350);
        Ui.toast(this, "横向视频已自动转横屏；点「屏」可切回竖屏");
    }

    /** 手动按视频比例转屏：横片转横屏、竖片回竖屏。 */
    private void orientByVideo() {
        if (videoW <= 0 || videoH <= 0) {
            Ui.toast(this, "还没读到画面尺寸，等画面出来再试");
            return;
        }
        boolean land = videoW > videoH;
        landscape = land;
        try {
            setRequestedOrientation(land
                    ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                    : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        } catch (Throwable ignored) {
        }
        handler.postDelayed(this::fitVideo, 350);
        Ui.toast(this, land ? "已按视频比例转横屏" : "已按视频比例转竖屏");
    }

    private void togglePlay() {
        if (player == null || !prepared) return;
        try {
            if (player.isPlaying()) {
                player.pause();
                setPlayGlyph(false);
                setControls(true);
                dropFocus();
            } else {
                grabFocus();
                int dur = player.getDuration();
                if (dur > 0 && player.getCurrentPosition() >= dur - 800) player.seekTo(0);
                player.start();
                setPlayGlyph(true);
                autoHide();
            }
        } catch (Throwable ignored) {
        }
    }

    private void seekBy(int seconds) {
        if (player == null || !prepared) return;
        seekToMs(player.getCurrentPosition() + seconds * 1000);
        autoHide();
    }

    /**
     * 统一 seek 入口：大跨度跳转只取目标那一段。
     * 云端那边按 Range 要字节，中间的区段不会下；同时停掉整段缓存下载，让带宽都留给目标段。
     */
    /** 跳到指定时间：支持 90 / 1:30 / 01:02:03，全角冒号也认。 */
    private void askSeekTime() {
        if (player == null || !prepared) {
            Ui.toast(this, "还没准备好");
            return;
        }
        EditText et = new EditText(this);
        et.setHint("90 / 1:30 / 01:02:03");
        et.setTextSize(9);
        et.setSingleLine(true);
        et.setBackground(Ui.stroke(0x14FFFFFF, 0x33FFFFFF, 10, this));
        et.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        android.app.AlertDialog d = new android.app.AlertDialog.Builder(this)
                .setTitle("跳到指定时间")
                .setView(et)
                .setPositiveButton("跳转", null)
                .setNegativeButton("取消", null)
                .create();
        d.setOnShowListener(x -> d.getButton(android.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    int ms = parseClock(et.getText() == null ? "" : et.getText().toString());
                    if (ms < 0) {
                        Ui.toast(this, "格式：90 / 1:30 / 01:02:03");
                        return;
                    }
                    d.dismiss();
                    seekToMs(ms);
                    showHint("跳到 " + fmt(ms / 1000));
                    autoHide();
                }));
        d.show();
    }

    /** 解析时间串到毫秒；失败返回 -1。 */
    static int parseClock(String raw) {
        if (raw == null) return -1;
        String s = raw.trim().replace('：', ':').replace('　', ' ').trim();
        if (s.isEmpty()) return -1;
        String[] p = s.split(":");
        try {
            if (p.length == 1) {
                double v = Double.parseDouble(p[0]);
                if (v < 0 || v > 100000) return -1;
                return (int) (v * 1000);
            }
            if (p.length == 2) {
                int m = Integer.parseInt(p[0].trim());
                double sec = Double.parseDouble(p[1].trim());
                if (m < 0 || sec < 0 || sec >= 60) return -1;
                return (int) ((m * 60 + sec) * 1000);
            }
            if (p.length == 3) {
                int h = Integer.parseInt(p[0].trim());
                int m = Integer.parseInt(p[1].trim());
                double sec = Double.parseDouble(p[2].trim());
                if (h < 0 || m < 0 || m >= 60 || sec < 0 || sec >= 60) return -1;
                return (int) ((h * 3600 + m * 60 + sec) * 1000);
            }
        } catch (Throwable ignored) {
        }
        return -1;
    }

    private void seekToMs(int target) {
        if (player == null || !prepared) return;
        int cur = 0, total = 0;
        try {
            cur = player.getCurrentPosition();
            total = player.getDuration();
        } catch (Throwable ignored) {
        }
        int to = Math.max(0, total > 0 ? Math.min(total - 300, target) : target);
        player.seekTo(to);
        if (Math.abs(to - cur) >= 60000) showHint("跳到 " + fmt(to) + " · 只取这一段");
        updateSub(to);
    }

    private void updateProgress() {
        if (scrubbing || player == null || !prepared) return;
        try {
            int pos = player.getCurrentPosition();
            int total = player.getDuration();
            if (total > 0) {
                bar.setProgress((int) ((long) pos * 1000 / total));
                String time = Ui.dur(pos / 1000) + "/" + Ui.dur(total / 1000)
                        + " 剩" + Ui.dur(Math.max(0, total - pos) / 1000);
                if (abA >= 0 && abB > abA) time = "A-B " + time;
                timeTv.setText(time);
            }
            updateSub(pos);
        } catch (Throwable ignored) {
        }
    }

    /** 缓冲时每 0.7 秒按进程累计接收字节算实时网速。 */
    private final Runnable netTick = new Runnable() {
        @Override
        public void run() {
            if (!buffering) return;
            long rx;
            try {
                rx = android.net.TrafficStats.getUidRxBytes(android.os.Process.myUid());
                if (rx <= 0) rx = android.net.TrafficStats.getTotalRxBytes();
            } catch (Throwable t) {
                rx = -1;
            }
            long now = System.currentTimeMillis();
            if (rx > 0 && rxMark > 0 && now > rxTime) {
                double bps = (rx - rxMark) * 1000.0 / (now - rxTime);
                if (bufferTv != null && buffering) {
                    bufferTv.setVisibility(View.VISIBLE);
                    bufferTv.setText(bufferPrefix + " · " + netSpeed(bps));
                }
            }
            rxMark = rx;
            rxTime = now;
            handler.postDelayed(this, 700);
        }
    };

    private String netSpeed(double bps) {
        if (bps >= 1048576) {
            return String.format(java.util.Locale.US, "%.1f MB/s", bps / 1048576);
        }
        if (bps >= 1024) {
            return String.format(java.util.Locale.US, "%.0f KB/s", bps / 1024);
        }
        if (bps <= 0) return "0 KB/s";
        return String.format(java.util.Locale.US, "%.0f B/s", bps);
    }

    private String speedLabel() {
        return Ui.speedText(speed);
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

    /** 每 30 秒向服务端报一次进度，让网页端/手机端能看到「看到哪」；隐私模式跳过。 */
    private void reportWatch() {
        if (fromLocal || aid <= 0 || cid <= 0) return;
        if (Prefs.getBool("private_mode", false)) return;
        if (!Prefs.getBool("sync_history", true)) return;
        if (!Net.logged()) return;
        if (player == null || !prepared) return;
        int pos;
        int dur;
        try {
            pos = player.getCurrentPosition() / 1000;
            dur = player.getDuration() / 1000;
        } catch (Throwable t) {
            return;
        }
        if (Math.abs(pos - lastReported) < 15) return;
        lastReported = pos;
        final long a = aid, c = cid;
        final int p = pos, d = dur;
        Ui.bg(() -> BiliApi.reportProgress(a, c, p, d));
    }

    private String posKey() {
        if (fromLocal) {
            String u = getIntent().getStringExtra("local_uri");
            return "pos_local_" + Integer.toHexString(u == null ? 0 : u.hashCode());
        }
        if (bvid != null && !bvid.isEmpty()) return "pos_" + bvid;
        return "pos_aid_" + aid;
    }

    private void savePos() {
        if (!prepared || player == null) return;
        if (Prefs.getBool("private_mode", false)) return;
        try {
            int dur = player.getDuration();
            int pos = player.getCurrentPosition();
            if (dur <= 0 || pos < 8000 || pos > dur - 8000) return;
            Prefs.set(posKey(), String.valueOf(pos));
            Prefs.setLong("pos_t_" + posKey(), System.currentTimeMillis());
            if (saveTick++ % 20 == 0) Prefs.prunePositions(Store.POS_KEEP);
        } catch (Throwable ignored) {
        }
    }

    private void readResume() {
        if (Prefs.getBool("private_mode", false)) {
            resumeTarget = 0;
            return;
        }
        try {
            resumeTarget = Long.parseLong(Prefs.get(posKey(), "0"));
        } catch (Throwable e) {
            resumeTarget = 0;
        }
    }

    /** 从上次停下的位置续播，太靠前或太靠后都不处理。 */
    private void applyResume(MediaPlayer mp) {
        if (!Prefs.getBool("resume_play", true)) {
            resumeTarget = 0;
            return;
        }
        if (resumeTarget <= 0 || mp == null) return;
        try {
            int dur = mp.getDuration();
            if (resumeTarget > 10000 && dur > 0 && resumeTarget < dur - 12000) {
                mp.seekTo((int) resumeTarget);
                Ui.toast(this, "已续播上次位置 " + Ui.dur((int) (resumeTarget / 1000)));
            }
        } catch (Throwable ignored) {
        }
        resumeTarget = 0;
    }

    private void toggleAudioOnly() {
        audioOnly = !audioOnly;
        Prefs.set("audio_only", audioOnly ? "1" : "0");
        applyAudioOnly();
        Ui.toast(this, audioOnly ? "仅音频：画面已关" : "已恢复画面");
    }

    private void applyAudioOnly() {
        if (audioBtn != null) Ui.fillIcon(audioBtn, audioOnly ? "画" : "听", 0xFFFFFFFF);
        if (texture != null) texture.setVisibility(audioOnly ? View.GONE : View.VISIBLE);
        applyDanmakuVisibility();
        if (player != null && prepared) {
            try {
                player.setSurface(audioOnly ? null : surface);
            } catch (Throwable ignored) {
            }
        }
    }

    /** 这个视频上次调过的倍速（没有就用当前全局倍速）。 */
    private float perVideoSpeed() {
        if (bvid == null || bvid.isEmpty()) return speed;
        int v = Prefs.getInt("spd_" + bvid, 0);
        return v > 0 ? Math.max(0.01f, Math.min(8f, v / 100f)) : speed;
    }

    /** 上次退出时是静音的，接着静音。 */
    private void restoreMute() {
        if (!Prefs.getBool("mute_mem", false) || player == null) return;
        muted = true;
        try {
            player.setVolume(0f, 0f);
        } catch (Throwable ignored) {
        }
    }

    private void applySpeed(float s) {
        boolean wasExtreme = speed <= 0.2f || speed >= 4f;
        speed = Math.max(0.01f, Math.min(8f, s));
        boolean nowExtreme = speed <= 0.2f || speed >= 4f;
        if (nowExtreme && !wasExtreme) Ui.toast(this, "极端倍速画面可能异常");
        if (speedTv != null) speedTv.setText(speedLabel());
        Prefs.set("speed", String.valueOf(speed));
        if (bvid != null && !bvid.isEmpty()) {
            Prefs.setInt("spd_" + bvid, (int) (speed * 100));   // 这个视频下次还记着倍速
        }
        if (Build.VERSION.SDK_INT < 23 || player == null || !prepared) return;
        try {
            PlaybackParams p = player.getPlaybackParams();
            p.setSpeed(speed);
            player.setPlaybackParams(p);
        } catch (Throwable ignored) {
        }
    }

    private android.os.Handler sleepHandler;
    private boolean sleepAfterEpisode = false;

    /** 定时关闭：到点自动暂停；也可选「播完本集后暂停」。 */
    private void pickSleep() {
        String[] names = {"关闭定时", "15 分钟后暂停", "30 分钟后暂停", "60 分钟后暂停",
                "指定时刻关闭", "播完本集后暂停"};
        Sheet.list(this, "定时关闭", names, 0, which -> {
            if (sleepHandler != null) {
                sleepHandler.removeCallbacksAndMessages(null);
                sleepHandler = null;
            }
            sleepAfterEpisode = false;
            if (which == 0) {
                Ui.toast(this, "已关闭定时");
                return;
            }
            if (which == 5) {
                sleepAfterEpisode = true;
                Ui.toast(this, "本集播完后暂停");
                return;
            }
            if (which == 4) {
                pickSleepAt();
                return;
            }
            final int mins = which == 1 ? 15 : which == 2 ? 30 : 60;
            sleepHandler = new android.os.Handler(android.os.Looper.getMainLooper());
            sleepHandler.postDelayed(() -> {
                try {
                    if (player != null && player.isPlaying()) player.pause();
                } catch (Throwable ignored) {
                }
                Ui.toast(this, mins + " 分钟到，已暂停");
            }, mins * 60_000L);
            Ui.toast(this, "将在 " + mins + " 分钟后暂停");
        });
    }

    /** 指定时刻关闭：填几点几分，跨天自动算到明天。 */
    private void pickSleepAt() {
        LinearLayout box = Ui.col(this);
        final java.util.Calendar cal = java.util.Calendar.getInstance();
        final int nh = cal.get(java.util.Calendar.HOUR_OF_DAY);
        final int nm = cal.get(java.util.Calendar.MINUTE);
        TextView tip = Ui.text(this, "到点自动暂停；填的时刻已经过了就算明天", 8, Ui.SUB);
        box.addView(tip);

        LinearLayout timeRow = Ui.row(this);
        timeRow.setGravity(Gravity.CENTER_VERTICAL);
        final EditText eh = numField(String.valueOf(nh), 2);
        final EditText em = numField(String.format(java.util.Locale.US, "%02d", nm), 2);
        timeRow.addView(eh, Ui.lp(Ui.dp(this, 44), Ui.dp(this, 32), 0));
        TextView colon = Ui.bold(this, ":", 14, Ui.TEXT);
        colon.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        timeRow.addView(colon);
        timeRow.addView(em, Ui.lp(Ui.dp(this, 44), Ui.dp(this, 32), 0));
        box.addView(timeRow);

        LinearLayout quick = Ui.row(this);
        quick.setPadding(0, Ui.dp(this, 6), 0, 0);
        for (int m : new int[]{23, 30, 45, 60, 90}) {
            TextView b = Ui.chip(this, m < 60 ? (m + " 分钟") : (m / 60) + " 小时");
            b.setOnClickListener(v -> {
                java.util.Calendar c2 = java.util.Calendar.getInstance();
                c2.add(java.util.Calendar.MINUTE, m);
                eh.setText(String.valueOf(c2.get(java.util.Calendar.HOUR_OF_DAY)));
                em.setText(String.format(java.util.Locale.US, "%02d", c2.get(java.util.Calendar.MINUTE)));
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 24));
            lp.rightMargin = Ui.dp(this, 4);
            quick.addView(b, lp);
        }
        box.addView(quick);

        new AlertDialog.Builder(this)
                .setTitle("指定时刻关闭")
                .setView(box)
                .setPositiveButton("开始计时", (d, w) -> {
                    int h, m;
                    try {
                        h = Integer.parseInt(eh.getText().toString().trim());
                        m = Integer.parseInt(em.getText().toString().trim());
                    } catch (Throwable t) {
                        Ui.toast(this, "时刻填错了");
                        return;
                    }
                    if (h < 0 || h > 23 || m < 0 || m > 59) {
                        Ui.toast(this, "时刻要在 00:00 – 23:59 之间");
                        return;
                    }
                    long delay = sleepDelay(h, m);
                    scheduleSleep(delay, String.format(java.util.Locale.US, "%02d:%02d", h, m));
                })
                .setNegativeButton("取消", null)
                .show();
    }

    /** 距离下一次 hh:mm 还有多少毫秒（已经过了就算明天）。 */
    static long sleepDelay(int h, int m) {
        java.util.Calendar now = java.util.Calendar.getInstance();
        java.util.Calendar t = java.util.Calendar.getInstance();
        t.set(java.util.Calendar.HOUR_OF_DAY, h);
        t.set(java.util.Calendar.MINUTE, m);
        t.set(java.util.Calendar.SECOND, 0);
        t.set(java.util.Calendar.MILLISECOND, 0);
        long d = t.getTimeInMillis() - now.getTimeInMillis();
        if (d <= 1000L) d += 24L * 3600_000L;
        return d;
    }

    private void scheduleSleep(final long delay, final String label) {
        if (sleepHandler != null) sleepHandler.removeCallbacksAndMessages(null);
        sleepHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        sleepHandler.postDelayed(() -> {
            try {
                if (player != null && player.isPlaying()) player.pause();
                setPlayGlyph(false);
            } catch (Throwable ignored) {
            }
            Ui.toast(this, label + " 到，已暂停");
        }, delay);
        long min = Math.max(1, delay / 60000L);
        Ui.toast(this, "将在 " + label + " 暂停（约 " + min + " 分钟）");
    }

    private EditText numField(String text, int max) {
        EditText e = new EditText(this);
        e.setText(text);
        e.setTextSize(16);
        e.setGravity(Gravity.CENTER);
        e.setSingleLine(true);
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(max)});
        e.setBackground(Ui.glass(this, 8));
        return e;
    }

    private static final float[] SPEEDS = {0.01f, 0.1f, 0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f, 4f, 6f, 8f};
    private static final float[] SPEED_QUICK = {0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f, 4f};

    /** 无级倍速：一条 0.01–8× 的拖动条即时生效，下面是常用档位。 */
    private void pickSpeed() {
        LinearLayout box = Ui.col(this);
        final TextView big = Ui.bold(this, Ui.speedText(speed), 17, Ui.ACCENT);
        big.setGravity(Gravity.CENTER);
        box.addView(big);
        TextView tip = Ui.text(this, "无级调速 0.01–8×", 8, Ui.SUB);
        tip.setGravity(Gravity.CENTER);
        box.addView(tip);

        final SeekBar sb = new SeekBar(this);
        sb.setMax(799);
        sb.setProgress(Math.max(0, Math.min(799, Math.round((speed - 0.01f) / 0.01f))));
        sb.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 3));
        if (Build.VERSION.SDK_INT >= 21) {
            android.content.res.ColorStateList cs = android.content.res.ColorStateList.valueOf(Ui.ACCENT);
            sb.setProgressTintList(cs);
            sb.setThumbTintList(cs);
        }
        final boolean[] sync = {false};
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int prog, boolean fromUser) {
                if (sync[0]) return;
                float v = 0.01f + prog * 0.01f;
                big.setText(Ui.speedText(v));
                applySpeed(v);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        box.addView(sb, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 34)));

        LinearLayout r1 = Ui.row(this);
        LinearLayout r2 = Ui.row(this);
        for (int i = 0; i < SPEED_QUICK.length; i++) {
            final float target = SPEED_QUICK[i];
            TextView t = Ui.pill(this, Ui.speedText(target), Math.abs(target - speed) < 0.005f);
            t.setOnClickListener(v -> {
                sync[0] = true;
                sb.setProgress(Math.round((target - 0.01f) / 0.01f));
                sync[0] = false;
                big.setText(Ui.speedText(target));
                applySpeed(target);
            });
            LinearLayout.LayoutParams lp = Ui.lp(0, Ui.dp(this, 26), 1f);
            lp.topMargin = Ui.dp(this, 4);
            lp.rightMargin = Ui.dp(this, 4);
            (i < 4 ? r1 : r2).addView(t, lp);
        }
        box.addView(r1);
        box.addView(r2);
        TextView fine = Ui.text(this, Build.VERSION.SDK_INT < 23
                ? "低于 6.0 只记录不改速"
                : "≤0.2× 或 ≥4× 声音可能异常", 7, Ui.SUB);
        fine.setPadding(0, Ui.dp(this, 4), 0, 0);
        box.addView(fine);
        Sheet.view(this, "播放速度", box, "完成", () -> {
        });
    }

    private static final int[] QNS = {16, 32, 64, 74, 80, 112, 116, 120, 125, 126};
    private static final String[] QNAMES = {"360P 省流", "480P 均衡", "720P 清晰", "720P60",
            "1080P 高清", "1080P+ 高码率", "1080P60", "4K 超清", "HDR", "杜比视界"};

    private String qName(int q) {
        for (int i = 0; i < QNS.length; i++) if (QNS[i] == q) return QNAMES[i];
        return q + "P";
    }

    private boolean qAvail(int q) {
        if (info == null) return false;
        if (info.qual == null || info.qual.isEmpty()) return q == info.quality;  // 没列表只认当前档
        return info.qual.contains(q);
    }

    /** 长按清晰度按钮：手动选线路（当前 + 备用源）。 */
    private void pickLine() {
        if (info == null) {
            Ui.toast(this, "还在取流，稍等");
            return;
        }
        java.util.List<String> names = new java.util.ArrayList<>();
        names.add("线路 1（当前）");
        for (int i = 0; i < info.backups.size(); i++) {
            String host = "备用线路 " + (i + 2);
            try {
                java.net.URL u = new java.net.URL(info.backups.get(i));
                if (u.getHost() != null) host += "（" + u.getHost() + "）";
            } catch (Throwable ignored) {
            }
            names.add(host);
        }
        if (names.size() == 1) {
            Ui.toast(this, "只有一条线路");
            return;
        }
        Sheet.list(this, "手动换线", names.toArray(new String[0]), 0, which -> {
            if (which == 0) return;
            try {
                String alt = info.backups.remove(which - 1);
                info.url = alt;
                triedFile.set(false);
                Ui.toast(this, "切到线路 " + (which + 1));
                attachStream();
            } catch (Throwable t) {
                Ui.toast(this, "换线失败：" + t.getMessage());
            }
        });
    }

    private void pickQuality() {
        if (info == null) {
            Ui.toast(this, "还在取流，稍等");
            return;
        }
        java.util.List<String> names = new java.util.ArrayList<>();
        final java.util.List<Integer> targets = new java.util.ArrayList<>();
        for (int q : QNS) {
            if (!qAvail(q)) continue;      // 片源 / 会员拿不到的档位直接不列出来
            String n = qName(q);
            if (info.quality == q) n = "✓ " + n;
            names.add(n);
            targets.add(q);
        }
        if (names.isEmpty()) {
            Ui.toast(this, "片源没有清晰度");
            return;
        }
        int checked = -1;
        for (int i = 0; i < targets.size(); i++) if (targets.get(i) == info.quality) checked = i;
        Sheet.list(this, "清晰度 · 当前 " + info.qualityName(), names.toArray(new String[0]),
                checked, which -> {
                    int target = targets.get(which);
                    if (info != null && info.quality == target) {
                        Ui.toast(this, "已经是这一档");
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
                    if (dmLayer != null) dmLayer.setVisibility(View.GONE);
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
                Ui.toast(this, "这档拿不到（会员/片源无）");
                return;
            }
            downloadAt(target);
        });
    }

    private void downloadAt(final int target) {
        Ui.toast(this, "准备下载 " + qName(target) + "…");
        final int q = target;
        Downloader.start(this, aid, cid, q, title, new Downloader.Cb() {
            @Override
            public void progress(int pct) {
                Ui.toast(PlayerActivity.this, "下载 " + pct + "%");
            }

            @Override
            public void done(java.io.File file, String qualityName, long size) {
                Ui.toast(PlayerActivity.this, "已存 " + qualityName + " · "
                        + (size / 1048576) + "MB，离线缓存页可见");
            }

            @Override
            public void fail(String msg) {
                Ui.toast(PlayerActivity.this, "下载失败：" + msg);
            }
        });
    }

    static final String[] ORIENT_NAMES = {"跟随系统", "竖屏", "横屏", "倒横屏", "倒竖屏",
            "跟随视频比例", "跟随应用"};

    /** 默认屏幕方向（0 系统 / 1 竖 / 2 横 / 3 倒横 / 4 倒竖 / 5 跟视频 / 6 跟应用）。 */
    void applyOrient() {
        int o = Prefs.getInt("orient", 0);
        int req = -1;
        switch (o) {
            case 1: req = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT; break;
            case 2: req = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE; break;
            case 3: req = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE; break;
            case 4: req = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT; break;
            case 0: req = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED; break;
            case 5:
                if (videoW > 0 && videoH > 0) {
                    req = videoH > videoW
                            ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                            : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE;
                } else {
                    req = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
                }
                break;
            default: return;   // 跟随应用：不动系统决定
        }
        try {
            setRequestedOrientation(req);
        } catch (Throwable ignored) {
        }
    }

    private void pickCast() {
        Cast.Device cur = Cast.playing();
        if (cur != null) {
            Sheet.confirm(this, "正在投屏", "当前设备：" + cur.name, "断开投屏", () -> {
                Cast.stop(cur);
                Ui.toast(this, "已停止投屏");
            });
            return;
        }
        final String castUrl;
        if (livePlaying != null && !livePlaying.isEmpty()) {
            castUrl = livePlaying;       // 直播流信息没有 info.url，之前会误报「还没取到流」
        } else if (info != null && info.url != null && !info.url.isEmpty()) {
            castUrl = info.url;
        } else {
            Ui.toast(this, "还没取到流");
            return;
        }
        Ui.toast(this, "正在搜索电视…");
        Ui.bg(() -> {
            java.util.List<Cast.Device> ds = Cast.discover();
            Ui.ui(() -> {
                if (ds.isEmpty()) {
                    Ui.toast(this, "没找到投屏设备：手机和电视要在同一个 Wi-Fi");
                    return;
                }
                String[] names = new String[ds.size()];
                for (int i = 0; i < names.length; i++) names[i] = ds.get(i).name;
                Sheet.list(this, "投屏到", names, 0, which -> castMode(ds.get(which), castUrl));
            });
        });
    }

    private void castMode(Cast.Device d, final String sourceUrl) {
        String[] modes = {"仅画面", "含弹幕·竖屏", "含弹幕·横屏", "含弹幕·跟视频"};
        Sheet.list(this, "投屏方式", modes, 0, which -> {
            String url = StreamServer.publishLan(sourceUrl);
            if (url == null) {
                Ui.toast(this, "没连上 Wi-Fi，投不了");
                return;
            }
            final String u = url;
            final int m = which;
            Ui.bg(() -> {
                String err = null;
                try {
                    Cast.play(d, u, title);
                } catch (Throwable t) {
                    err = Ui.msg(t, "投屏失败");
                }
                final String e = err;
                Ui.ui(() -> {
                    if (e != null) {
                        Ui.toast(this, "电视不收这个流：" + e);
                        return;
                    }
                    if (m == 0) {
                        try {
                            if (player != null && player.isPlaying()) player.pause();
                        } catch (Throwable ignored) {
                        }
                        try {
                            setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
                        } catch (Throwable ignored) {
                        }
                        showHint("已投到 " + d.name);
                    } else {
                        try {
                            player.setVolume(0f, 0f);
                        } catch (Throwable ignored) {
                        }
                        try {
                            setRequestedOrientation(m == 1
                                    ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                    : (m == 2
                                    ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                                    : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED));
                        } catch (Throwable ignored) {
                        }
                        applyDanmakuVisibility();
                        showHint("电视放画面 · 手表出弹幕");
                    }
                    Ui.toast(this, "已投屏到 " + d.name);
                });
            });
        });
    }

    private void pickOrient() {
        int cur = Prefs.getInt("orient", 0);
        Sheet.list(this, "屏幕方向", ORIENT_NAMES, Math.max(0, Math.min(6, cur)), which -> {
            Prefs.setInt("orient", which);
            applyOrient();
            Ui.toast(this, "方向：" + ORIENT_NAMES[which]);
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
        if (dock != null) dock.setVisibility(show ? View.VISIBLE : View.GONE);
        if (subLp != null && subTv != null) {
            subLp.bottomMargin = Ui.dp(this, show ? 74 : 8);
            subTv.setLayoutParams(subLp);
        }
        handler.removeCallbacks(hideControls);
        int hideSecs = Prefs.getInt("hide_secs", 7);
        if (show && hideSecs > 0) handler.postDelayed(hideControls, hideSecs * 1000L);
    }

    private void autoHide() {
        setControls(true);
    }

    /* ---------------- 生命周期 ---------------- */

    private void releasePlayer() {
        prepared = false;
        buffering = false;
        handler.removeCallbacks(netTick);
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
        syncNow();
        nowBehind = nowPlaying;
        // 默认允许后台播：收音机、音乐、电视、普通视频一视同仁
        if (Prefs.getBool("bg_play", true)) {
            try {
                // 视频类内容切到后台就摘掉画面，声音继续，回到前台再接回去
                if (!ytMode && player != null && prepared && player.isPlaying()) {
                    if (!audioOnly && surfaceDetached) surfaceDetached = false;
                    if (!audioOnly) {
                        try {
                            player.setSurface(null);
                            surfaceDetached = true;
                        } catch (Throwable ignored) {
                        }
                    }
                    showPlayNotif();
                    bgUp = true;
                }
            } catch (Throwable ignored) {
            }
            return;
        }
        if (player != null && prepared) {
            try {
                if (player.isPlaying()) player.pause();
                setPlayGlyph(false);
            } catch (Throwable ignored) {
            }
        }
        cancelPlayNotif();
    }

    @Override
    protected void onDestroy() {
        PlayerActivity cur = NOW_REF.get();
        if (cur == this) {
            NOW_REF = new java.lang.ref.WeakReference<>(null);
            nowPlaying = false;
            nowBehind = false;
        }
        // 播放器已经没了，前台服务和通知也必须一起收掉，否则会留下“声音还在、界面没了”
        PlayService.stop(this);
        cancelPlayNotif();
        dropFocus();
        try {
            if (noisyRx != null) unregisterReceiver(noisyRx);
        } catch (Throwable ignored) {
        }
        try {
            if (session != null) {
                session.setActive(false);
                session.release();
                session = null;
            }
        } catch (Throwable ignored) {
        }
        if (sleepHandler != null) {
            sleepHandler.removeCallbacksAndMessages(null);
            sleepHandler = null;
        }
        release();
        StreamServer.release();
        if (CacheClean.dropOnExit()) {
            if (playCacheUrl != null) StreamServer.cancel(playCacheUrl);
            int n = 0;
            if (playCacheUrl != null) n += CacheClean.dropPlayCache(this, playCacheUrl);
            n += CacheClean.dropPlayCache(this, aid);
            if (n > 0) android.util.Log.i("BW", "退出即删缓存：" + n + " 个文件");
        }
        if (surface != null) {
            surface.release();
            surface = null;
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (ytMode) {
            finish();
            return;
        }
        if (landscape) {
            landscape = false;
            setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            return;
        }
        super.onBackPressed();
    }
}
