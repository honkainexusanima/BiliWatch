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
                u = BiliApi.livePlayUrl(roomId);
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
        ctrl.setBackgroundColor(0x99000000);
        status = Ui.text(this, "连接直播中…", 9, Ui.TEXT);
        ctrl.addView(status, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView reload = Ui.pill(this, "重连", false);
        reload.setOnClickListener(v -> start());
        ctrl.addView(reload, Ui.lp(Ui.dp(this, 52), Ui.dp(this, 26)));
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
                status.setText("直播播放中（" + (m.getDuration() > 0 ? Ui.dur(m.getDuration() / 1000) : "直播流") + "）");
            });
            mp.setOnErrorListener((m, what, extra) -> {
                status.setText("播放失败（" + what + "/" + extra + "）");
                return true;
            });
            mp.prepareAsync();
            status.setText("加载直播流…");
        } catch (Throwable t) {
            status.setText("播放失败：" + t.getMessage());
        }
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
