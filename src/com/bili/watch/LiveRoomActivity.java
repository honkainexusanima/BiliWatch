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
    private TextView reserveChip;
    private long roomId;
    private String title = "";
    private String url = "";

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
                }
            });
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        syncReserve();
        if (LiveReserve.count() > 0) LiveReserve.start(this);
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        FrameLayout stage = new FrameLayout(this);
        surface = new SurfaceView(this);
        surface.getHolder().addCallback(this);
        stage.addView(surface, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout top = Ui.topBar(this, title == null ? "直播间" : Ui.ellipsis(title, 16), v -> finish(), null);
        top.setBackgroundColor(0x66000000);
        stage.addView(top, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout ctrl = Ui.row(this);
        ctrl.setGravity(Gravity.CENTER_VERTICAL);
        ctrl.setBackgroundColor(0xE0000000);
        ctrl.setPadding(Ui.dp(this, 6), Ui.dp(this, 3), Ui.dp(this, 6), Ui.dp(this, 3));
        status = Ui.text(this, "加载中…", 9, Ui.TEXT);
        status.setSingleLine(true);
        status.setEllipsize(android.text.TextUtils.TruncateAt.END);
        ctrl.addView(status, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView lottery = Ui.pill(this, "抽奖", false);
        lottery.setOnClickListener(v -> openLottery());
        ctrl.addView(lottery, Ui.lp(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 26)));
        reserveChip = Ui.pill(this, LiveReserve.has(roomId) ? "已预约" : "预约", false);
        reserveChip.setOnClickListener(v -> toggleReserve());
        ctrl.addView(reserveChip, Ui.lp(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 26)));
        TextView reload = Ui.pill(this, "重载", false);
        reload.setOnClickListener(v -> start());
        ctrl.addView(reload, Ui.lp(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 26)));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.BOTTOM;
        stage.addView(ctrl, clp);

        root.addView(stage, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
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
                status.setText("播放失败");
                return true;
            });
            mp.prepareAsync();
            status.setText("加载中…");
        } catch (Throwable t) {
            status.setText("播放失败");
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
        } else if (on && !now) {
            Ui.toast(this, "已取消预约");
        }
    }

    private boolean notifyAllowed() {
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

    private void release() {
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
    protected void onDestroy() {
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
