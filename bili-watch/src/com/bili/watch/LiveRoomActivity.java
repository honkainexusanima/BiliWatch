package com.bili.watch;

import android.app.Activity;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.HashMap;
import java.util.Map;

/** 直播间：直接把直播 m3u8 丢给 MediaPlayer，附带简单控制条。 */
public class LiveRoomActivity extends Activity implements SurfaceHolder.Callback {
    private MediaPlayer mp;
    private SurfaceView surface;
    private TextView status;
    private TextView infoLine;
    private TextView qnChip;
    private TextView followChip;
    private long anchorUid = 0;
    private boolean following = false;
    private TextView reserveChip;
    private TextView calChip;
    private long roomId;
    private String title = "";
    private String url = "";
    private LinearLayout dmBox;
    private android.os.Handler dmHandler;
    private boolean dmShown = true;
    private String dmLast = "";

    public static android.content.Intent intent(android.content.Context c, long room, String t) {
        android.content.Intent i = new android.content.Intent(c, LiveRoomActivity.class);
        i.putExtra("room", room);
        i.putExtra("title", t);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        roomId = getIntent().getLongExtra("room", 0);
        title = getIntent().getStringExtra("title");
        Ui.applyMetrics(this);
        setContentView(build());
        load();
        loadAnchor();
    }

    /** 拿主播 UID 并读关注状态，成功后再把「关注」按钮放出来。 */
    private void loadAnchor() {
        Ui.bg(() -> {
            long uid = 0;
            boolean f = false;
            try {
                Models.Item info = LiveKit.roomInfo(roomId);
                try {
                    uid = Long.parseLong(info.key);
                } catch (Throwable ignored) {
                }
                if (uid > 0 && Net.logged()) f = BiliApi.isFollowing(uid);
            } catch (Throwable ignored) {
            }
            final long u = uid;
            final boolean ff = f;
            Ui.ui(() -> {
                anchorUid = u;
                following = ff;
                if (u <= 0) return;
                followChip.setVisibility(View.VISIBLE);
                followChip.setText(ff ? "已关注" : "关注");
            });
        });
    }

    private void toggleFollow() {
        if (anchorUid <= 0) return;
        if (!Net.logged()) {
            Ui.toast(this, "先登录再关注");
            return;
        }
        final boolean target = !following;
        Ui.bg(() -> {
            String err = null;
            String ex = "";
            try {
                ex = Multi.run("follow", () -> BiliApi.modifyRelation(anchorUid, target));
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final String e = err;
            final String x = ex;
            Ui.ui(() -> {
                if (e != null) {
                    Ui.toast(this, "操作失败：" + e);
                    return;
                }
                following = target;
                followChip.setText(target ? "已关注" : "关注");
                Ui.toast(this, (target ? "已关注主播" : "已取消关注")
                        + (x.isEmpty() ? "" : " · " + x));
            });
        });
    }

    /** 按当前清晰度重新取流并开播。 */
    private TextView recChip;

    /** B 站直播直接录当前这路流，存成 flv/ts 丢「本地文件 → 录制」。 */
    private void toggleLiveRec() {
        if (Recorder.running()) {
            Recorder.stop();
            Ui.toast(this, "正在收尾，马上保存");
            if (recChip != null) recChip.setText("录制");
            return;
        }
        if (url == null || url.isEmpty()) {
            Ui.toast(this, "还没取到流，等一下再点");
            return;
        }
        Ui.toast(this, "开始录制直播间");
        if (recChip != null) recChip.setText("停录");
        Recorder.start(this, url, "https://live.bilibili.com/", title == null ? "直播" : title,
                new Recorder.Cb() {
                    @Override
                    public void tick(long bytes, int sec) {
                        if (recChip != null && Recorder.running()) recChip.setText(Ui.dur(sec));
                    }

                    @Override
                    public void done(java.io.File f, long bytes) {
                        if (recChip != null) recChip.setText("录制");
                        Ui.toast(LiveRoomActivity.this, "已保存 " + f.getName() + "（" + Ui.sizeText(bytes) + "）");
                        android.content.Intent i = new android.content.Intent(LiveRoomActivity.this, FilesActivity.class);
                        i.putExtra("tab", 3);
                        startActivity(i);
                    }

                    @Override
                    public void fail(String msg) {
                        if (recChip != null) recChip.setText("录制");
                        Ui.toast(LiveRoomActivity.this, "录制失败：" + (msg == null ? "未知原因" : msg));
                    }
                });
    }

    private void load() {
        Ui.bg(() -> {
            String u = null;
            String err = null;
            try {
                u = LiveKit.playUrl(roomId);
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final String got = u;
            final String e = err;
            Ui.ui(() -> {
                if (got == null) {
                    status.setText("无法进入直播间：" + e);
                } else {
                    url = got;
                    start();
                    startDanmaku();
                }
            });
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        syncReserve();
        if (LiveReserve.count() > 0) LiveReserve.start(this);
        // 从后台回来：关掉后台服务，画面接回去
        try {
            PlayService.stop(this);
        } catch (Throwable ignored) {
        }
        if (mp != null && surface != null) {
            try {
                mp.setDisplay(surface.getHolder());
            } catch (Throwable ignored) {
            }
        }
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        FrameLayout stage = new FrameLayout(this);
        surface = new SurfaceView(this);
        surface.getHolder().addCallback(this);
        stage.addView(surface, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        followChip = Ui.pill(this, "关注", false);
        followChip.setVisibility(View.GONE);
        followChip.setOnClickListener(v -> toggleFollow());
        LinearLayout top = Ui.topBar(this, title == null ? "直播间" : Ui.ellipsis(title, 16),
                v -> finish(), followChip);
        top.setBackgroundColor(0x66000000);
        stage.addView(top, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));

        infoLine = Ui.text(this, "", 8, 0xCCFFFFFF);
        infoLine.setSingleLine(true);
        infoLine.setEllipsize(android.text.TextUtils.TruncateAt.END);
        infoLine.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        ilp.gravity = Gravity.TOP;
        ilp.topMargin = Ui.dp(this, 30);
        stage.addView(infoLine, ilp);
        Ui.bg(() -> {
            String[] info = BiliApi.liveRoomInfo(roomId);
            if (info == null) return;
            Ui.ui(() -> infoLine.setText("在线 " + info[0]
                    + (info[1].isEmpty() ? "" : " · " + info[1])));
        });

        LinearLayout ctrl = Ui.row(this);
        ctrl.setGravity(Gravity.CENTER_VERTICAL);
        ctrl.setBackgroundColor(0xE0000000);
        ctrl.setPadding(Ui.dp(this, 6), Ui.dp(this, 3), Ui.dp(this, 6), Ui.dp(this, 3));
        status = Ui.text(this, "加载中…", 9, Ui.TEXT);
        status.setSingleLine(true);
        status.setEllipsize(android.text.TextUtils.TruncateAt.END);
        ctrl.addView(status, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        qnChip = Ui.pill(this, qnName(), false);
        qnChip.setOnClickListener(v -> pickQn());
        ctrl.addView(qnChip, Ui.lp(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 26)));
        TextView lottery = Ui.pill(this, "抽奖", false);
        lottery.setOnClickListener(v -> openLottery());
        ctrl.addView(lottery, Ui.lp(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 26)));
        reserveChip = Ui.pill(this, LiveReserve.has(roomId) ? "已预约" : "预约", false);
        reserveChip.setOnClickListener(v -> toggleReserve());
        ctrl.addView(reserveChip, Ui.lp(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 26)));
        calChip = Ui.pill(this, "日程", false);
        calChip.setOnClickListener(v -> CalendarAdd.addResolved(this, title, roomId, 60));
        calChip.setVisibility(LiveReserve.has(roomId) ? android.view.View.VISIBLE : android.view.View.GONE);
        ctrl.addView(calChip, Ui.lp(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 26)));
        FrameLayout mute = Ui.iconChip(this, "音");
        final boolean[] muted = {false};
        mute.setOnClickListener(v -> {
            muted[0] = !muted[0];
            Ui.setIconAlpha(mute, muted[0] ? 0.42f : 1f);
            try {
                if (mp != null) mp.setVolume(muted[0] ? 0f : 1f, muted[0] ? 0f : 1f);
            } catch (Throwable ignored) {
            }
            Ui.toast(this, muted[0] ? "已静音" : "已恢复声音");
        });
        ctrl.addView(mute, Ui.lp(Ui.dp(this, 26), Ui.dp(this, 26)));
        FrameLayout dm = Ui.iconChip(this, "发");
        dm.setOnClickListener(v -> writeDanmaku());
        ctrl.addView(dm, Ui.lp(Ui.dp(this, 26), Ui.dp(this, 26)));
        TextView rank = Ui.pill(this, "榜", false);
        rank.setOnClickListener(v -> {
            if (anchorUid <= 0) {
                Ui.toast(this, "还没拿到主播 UID");
                return;
            }
            startActivity(LiveRankActivity.intent(this, anchorUid, roomId, title));
        });
        ctrl.addView(rank, Ui.lp(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 26)));
        TextView reload = Ui.pill(this, "重载", false);
        reload.setOnClickListener(v -> start());
        ctrl.addView(reload, Ui.lp(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 26)));
        recChip = Ui.pill(this, "录制", false);
        recChip.setOnClickListener(v -> toggleLiveRec());
        ctrl.addView(recChip, Ui.lp(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 26)));
        dmBox = Ui.col(this);
        dmBox.setPadding(Ui.dp(this, 6), Ui.dp(this, 2), Ui.dp(this, 6), Ui.dp(this, 2));
        dmBox.setOnClickListener(v -> {
            dmShown = !dmShown;
            dmBox.setVisibility(dmShown ? View.VISIBLE : View.INVISIBLE);
            Ui.toast(this, dmShown ? "弹幕已显示" : "弹幕已隐藏");
        });
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        dlp.gravity = Gravity.BOTTOM;
        dlp.bottomMargin = Ui.dp(this, 34);
        stage.addView(dmBox, dlp);

        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.BOTTOM;
        stage.addView(ctrl, clp);

        root.addView(stage, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void writeDanmaku() {
        android.widget.EditText et = (android.widget.EditText) Sheet.field(this, "发一条弹幕（≤20 字）");
        LinearLayout wrap = Ui.col(this);
        wrap.addView(et, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 40)));
        Sheet.confirmView(this, "发弹幕", wrap, "发送", () -> {
            String msg = et.getText().toString().trim();
            if (msg.isEmpty()) return;
            if (msg.length() > 20) msg = msg.substring(0, 20);
            final String body = msg;
            Ui.bg(() -> {
                String err = null;
                try {
                    BiliApi.liveDanmaku(roomId, body);
                } catch (Throwable t) {
                    err = Ui.msg(t, "发送失败");
                }
                final String e = err;
                Ui.ui(() -> Ui.toast(this, e == null ? "弹幕已发送" : "发送失败：" + e));
            });
        });
    }

    private static final int[] QN = {10000, 400, 250, 150, 80};
    private static final String[] QN_NAMES = {"原画", "蓝光", "超清", "高清", "流畅"};

    private String qnName() {
        int q = Prefs.getInt("live_qn", 150);
        for (int i = 0; i < QN.length; i++) if (QN[i] == q) return QN_NAMES[i];
        return "高清";
    }

    private void pickQn() {
        int cur = 0;
        int q = Prefs.getInt("live_qn", 150);
        for (int i = 0; i < QN.length; i++) if (QN[i] == q) cur = i;
        Sheet.list(this, "直播清晰度，高更耗流", QN_NAMES, cur, i -> {
            Prefs.setInt("live_qn", QN[i]);
            qnChip.setText(QN_NAMES[i]);
            Ui.toast(this, "已切到" + QN_NAMES[i] + "，重连中…");
            load();
        });
    }

    private void start() {
        if (url.isEmpty()) return;
        release();
        try {
            Map<String, String> h = new HashMap<>();
            h.put("Referer", "https://live.bilibili.com/");
            h.put("User-Agent", Net.ua());
            mp = new MediaPlayer();
            mp.setAudioStreamType(AudioManager.STREAM_MUSIC);
            mp.setDataSource(this, Uri.parse(url), h);
            mp.setDisplay(surface.getHolder());
            mp.setOnPreparedListener(m -> {
                m.start();
                status.setText(m.getDuration() > 0 ? "播放中 " + Ui.dur(m.getDuration() / 1000) : "播放中");
            });
            mp.setOnErrorListener((m, what, extra) -> {
                status.setText(Lang.t("播放失败"));
                return true;
            });
            mp.prepareAsync();
            status.setText(Lang.t("加载中…"));
        } catch (Throwable t) {
            status.setText(Lang.t("播放失败"));
        }
    }

    /** 预约 / 取消预约：本地记录，开播后由 LiveReserve 轮询发通知。 */
    private void toggleReserve() {
        boolean on = LiveReserve.has(roomId);
        LiveReserve.toggle(roomId, title);
        boolean now = LiveReserve.has(roomId);
        syncReserve();
        if (!on && now) {
            if (android.os.Build.VERSION.SDK_INT >= 33 && !notifyAllowed()) {
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
            }
            Ui.toast(this, "已预约，开播会通知你");
            if (CalendarAdd.available(this)) {
                Ui.bg(() -> {
                    long t = 0;
                    try {
                        t = LiveTime.resolve(roomId).start;
                        LiveReserve.setStart(roomId, t);
                    } catch (Throwable ignored) {
                    }
                    final long start = t;
                    Ui.ui(() -> CalendarAdd.ask(this, title, roomId, start));
                });
            }
        } else if (on && !now) {
            Ui.toast(this, "已取消预约");
        }
    }

    private boolean notifyAllowed() {
        return notifyEnabled();
    }

    private boolean notifyEnabled() {
        try {
            android.app.NotificationManager nm = (android.app.NotificationManager)
                    getSystemService(NOTIFICATION_SERVICE);
            return nm == null || nm.areNotificationsEnabled();
        } catch (Throwable t) {
            return true;
        }
    }

    private void syncReserve() {
        if (reserveChip == null) return;
        boolean on = LiveReserve.has(roomId);
        reserveChip.setText(on ? "已预约" : "预约");
        Ui.pillSet(reserveChip, on);
        if (calChip != null) calChip.setVisibility(on ? android.view.View.VISIBLE : android.view.View.GONE);
    }

    /** 查看并参与当前直播间的天选时刻。 */
    private void openLottery() {
        if (!Net.logged()) {
            Ui.toast(this, "登录后才能参与抽奖");
            return;
        }
        Ui.toast(this, "正在查抽奖…");
        Ui.bg(() -> {
            Models.Lottery lot = null;
            String err = null;
            try {
                lot = LiveKit.lottery(roomId);
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final Models.Lottery got = lot;
            final String e = err;
            Ui.ui(() -> {
                if (got == null) {
                    Ui.toast(this, e != null ? e : "当前没有可参与的天选时刻");
                    return;
                }
                if (got.status != 1) {
                    Ui.toast(this, "这次抽奖已经开奖了");
                    return;
                }
                Sheet.confirm(this, "天选时刻", got.text(), "参与", () -> join(got));
            });
        });
    }

    private void join(Models.Lottery lot) {
        Ui.bg(() -> {
            String err = null;
            try {
                LiveKit.join(lot);
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final String e = err;
            Ui.ui(() -> Ui.toast(this, e == null ? "已参与，等待开奖" : "参与失败：" + e));
        });
    }

    /** 每 5 秒拉一次最近弹幕，只保留最新 5 条盖在画面底部。 */
    private void startDanmaku() {
        if (dmHandler != null) return;
        dmHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        dmHandler.post(new Runnable() {
            @Override
            public void run() {
                Ui.bg(() -> {
                    java.util.List<String> got = null;
                    try {
                        got = BiliApi.liveDanmakuHistory(roomId);
                    } catch (Throwable ignored) {
                    }
                    final java.util.List<String> list = got;
                    Ui.ui(() -> {
                        if (list != null && dmBox != null && dmShown) renderDanmaku(list);
                    });
                });
                if (dmHandler != null) dmHandler.postDelayed(this, 5000);
            }
        });
    }

    private void renderDanmaku(java.util.List<String> list) {
        StringBuilder sig = new StringBuilder();
        int from = Math.max(0, list.size() - 5);
        for (int i = from; i < list.size(); i++) sig.append(list.get(i)).append('|');
        if (sig.toString().equals(dmLast)) return;
        dmLast = sig.toString();
        dmBox.removeAllViews();
        for (int i = from; i < list.size(); i++) {
            TextView t = Ui.text(this, list.get(i), 8, 0xFFFFFFFF);
            t.setSingleLine(true);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            t.setShadowLayer(2f, 1f, 1f, 0xFF000000);
            dmBox.addView(t);
        }
    }

    private void release() {
        dmBox = null;
        if (dmHandler != null) {
            dmHandler.removeCallbacksAndMessages(null);
            dmHandler = null;
        }
        try {
            if (mp != null) {
                mp.reset();
                mp.release();
            }
        } catch (Throwable ignored) {
        }
        mp = null;
    }

    @Override
    protected void onPause() {
        super.onPause();
        // 直播间也能后台听：画面摘下，声音继续，熄屏不断
        try {
            if (mp != null && mp.isPlaying()) {
                try {
                    mp.setDisplay(null);
                } catch (Throwable ignored) {
                }
                PlayService.start(this, title == null || title.isEmpty() ? "直播间" : title, null, true);
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    protected void onDestroy() {
        PlayService.stop(this);
        release();
        super.onDestroy();
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        if (mp != null) mp.setDisplay(holder);
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
    }
}
