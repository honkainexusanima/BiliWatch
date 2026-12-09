package com.bili.watch;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 使用说明：手势与各功能入口一页看完（对应参考端 Tutorial）。 */
public class TutorialActivity extends Activity {

    private static final String[][] SECTIONS = {
            {"手势", "单击画面：显示/收起控件\n双击左半屏：快退 10 秒\n双击右半屏：快进 10 秒\n上下滑左侧：调亮度\n上下滑右侧：调音量\n左右滑：拖动进度\n上下滑切换视频：从列表进播放时有效"},
            {"播放", "长按播放键区域：长按倍速（可在设置关掉）\n长按「清晰度」：手动挑线路\n控制栏「音」：关画面只听声\n「存」：把当前视频下载到本机离线看\n上下滑动切上/下一集，队列页可跳播"},
            {"弹幕", "「弹」开关弹幕，「发」发弹幕\n发送前可选 9 种颜色、3 档字号、滚动/顶部/底部位置\n设置里可调行数、速度、不透明度、字号与屏蔽词"},
            {"数据与账号", "多账号独立保存，切换不影响缓存\n扫码登录扩展：一台登录后可让另一台扫码登录\n投币记录、观看历史、稍后再看、收藏夹均可长按或批量处理"},
            {"隐私", "隐私锁：启动时校验 PIN，防止他人翻看\n「存储与缓存」可分项清理，成品离线视频不会被自动清理"},
            {"常见问题", "取流失败：先换清晰度，再长按清晰度换线路\n搜索被风控：登录后再搜\n播放卡顿：设置里关掉「线路失败自动换线」试试固定线路"},
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        page.addView(Ui.topBar(this, "使用说明", v -> finish(), null));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 22));
        scroll.addView(list, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        for (String[] s : SECTIONS) {
            LinearLayout card = Ui.col(this);
            card.setBackground(Ui.glass(this, 14));
            card.setPadding(Ui.dp(this, 9), Ui.dp(this, 7), Ui.dp(this, 9), Ui.dp(this, 8));
            card.addView(Ui.bold(this, s[0], 10.5f, Ui.TEXT));
            TextView body = Ui.text(this, s[1], 8.8f, Ui.SUB);
            body.setLineSpacing(Ui.dp(this, 1.6f), 1f);
            body.setPadding(0, Ui.dp(this, 3), 0, 0);
            card.addView(body);
            list.addView(card, Cards.fullWidth(this, 6));
        }
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }
}
