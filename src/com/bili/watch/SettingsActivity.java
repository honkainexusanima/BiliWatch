package com.bili.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.List;

/** 全应用设置：播放、界面、评论、网络、账号（含备份/恢复）、关于。 */
public class SettingsActivity extends Activity {
    private static final String[] TABS = {"播放", "弹幕", "界面", "账号", "评论", "网络", "其他"};
    private LinearLayout list, tabRow, searchBar, topBarView;
    private EditText searchField;
    private android.widget.HorizontalScrollView tabsScroll;
    private boolean searching;
    private String tab = "播放";
    private String query = "";

    /** 一条设置：类别 + 标题 + 当前值 + 动作；搜索时按标题/值/类别名匹配。 */
    private static final class Item {
        String tab, title, sub;
        int kind;            // 0 跳转行, 1 开关, 2 自定义视图
        String key;
        boolean def;
        View.OnClickListener click;
        View view;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (Ui.scaleDirty(this)) recreate();
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        renderTabs();
        render();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        FrameLayout search = Ui.iconBox(this, "search", 9, Ui.SUB);
        search.setPadding(Ui.dp(this, 5), Ui.dp(this, 4), Ui.dp(this, 5), Ui.dp(this, 4));
        search.setOnClickListener(v -> beginSearch());
        LinearLayout bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 4), Ui.dp(this, 5), Ui.dp(this, 6), Ui.dp(this, 2));
        android.widget.FrameLayout back = Ui.navIcon(this, "back", 24, Ui.TEXT);
        back.setOnClickListener(v -> finish());
        bar.addView(back, Ui.lp(Ui.dp(this, 24), Ui.dp(this, 30)));
        bar.addView(Ui.bold(this, "设置", 12, Ui.TEXT), Ui.lp(0, Ui.dp(this, 30), 1f));
        bar.addView(search, Ui.lp(Ui.dp(this, 34), Ui.dp(this, 26)));
        topBarView = bar;
        page.addView(bar, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        tabsScroll = hs;
        hs.setHorizontalScrollBarEnabled(false);
        hs.setOverScrollMode(View.OVER_SCROLL_NEVER);
        tabRow = Ui.row(this);
        tabRow.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 2));
        hs.addView(tabRow, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        page.addView(hs, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        searchBar = Ui.row(this);
        searchBar.setVisibility(View.GONE);
        searchBar.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 2));
        searchField = (EditText) Sheet.field(this, "搜设置名");
        searchField.setSingleLine(true);
        searchField.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        searchField.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        searchField.setBackground(Ui.stroke(0x22FFFFFF, 0x55FFFFFF, 10, this));
        searchField.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            public void onTextChanged(CharSequence c, int a, int b, int d) {}
            public void afterTextChanged(android.text.Editable e) {
                query = e.toString().trim();
                render();
            }
        });
        searchField.setOnEditorActionListener((v, actionId, ev) -> {
            hideKeyboard();
            return true;
        });
        searchBar.addView(searchField, Ui.lp(0, Ui.dp(this, 30), 1f));
        TextView cancel = Ui.pill(this, "取消", false);
        cancel.setOnClickListener(v -> endSearch());
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                Ui.dp(this, 46), Ui.dp(this, 26));
        cp.leftMargin = Ui.dp(this, 4);
        searchBar.addView(cancel, cp);
        page.addView(searchBar, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 22));
        scroll.addView(list, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void renderTabs() {
        if (tabRow == null) return;
        tabRow.removeAllViews();
        if (searching) return;
        if (!query.isEmpty()) {
            TextView hit = Ui.pill(this, "「" + Ui.ellipsis(query, 8) + "」", true);
            hit.setOnClickListener(v -> {
                query = "";
                renderTabs();
                render();
            });
            tabRow.addView(hit, chipLp());
            TextView clr = Ui.pill(this, "清除", false);
            clr.setOnClickListener(v -> {
                query = "";
                renderTabs();
                render();
            });
            tabRow.addView(clr, chipLp());
            return;
        }
        for (String t : TABS) {
            TextView p = Ui.pill(this, t, t.equals(tab));
            p.setPadding(Ui.dp(this, 4), Ui.dp(this, 5), Ui.dp(this, 4), Ui.dp(this, 5));
            p.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.sp(this, 10));
            p.setOnClickListener(v -> {
                if (t.equals(tab)) return;
                tab = t;
                renderTabs();
                render();
            });
            tabRow.addView(p, chipLp());
        }
    }

    private LinearLayout.LayoutParams chipLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, Ui.dp(this, 4), 0);
        return lp;
    }

    private void beginSearch() {
        searching = true;
        query = "";
        searchField.setText("");
        searchBar.setVisibility(View.VISIBLE);
        tabsScroll.setVisibility(View.GONE);
        if (topBarView != null) topBarView.setVisibility(View.GONE);
        searchField.requestFocus();
        searchField.postDelayed(() -> {
            android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager)
                    getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(searchField, 0);
        }, 150);
        renderTabs();
        render();
    }

    private void endSearch() {
        searching = false;
        query = "";
        searchField.setText("");
        hideKeyboard();
        searchBar.setVisibility(View.GONE);
        tabsScroll.setVisibility(View.VISIBLE);
        if (topBarView != null) topBarView.setVisibility(View.VISIBLE);
        renderTabs();
        render();
    }


    private static final int REQ_ICON = 610;

    /** 图标：四套内置样式直接换，导入图片则以桌面捷径固定。 */
    private void pickIcon() {
        Sheet.list(this, "应用图标", new String[]{
                IconPicker.NAMES[0], IconPicker.NAMES[1], IconPicker.NAMES[2],
                IconPicker.NAMES[3], "导入图片自定义"}, 0, w -> {
            if (w == 4) {
                try {
                    startActivityForResult(IconPicker.pickIntent(), REQ_ICON);
                } catch (Throwable t) {
                    Ui.toast(this, "打不开相册");
                }
                return;
            }
            String key = IconPicker.KEYS[w];
            IconPicker.apply(this, key);
            Ui.toast(this, "已换成「" + IconPicker.NAMES[w] + "」，回桌面看效果");
            render();
        });
    }

    @Override
    protected void onActivityResult(int req, int res, android.content.Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_ICON || res != RESULT_OK || data == null) return;
        android.graphics.Bitmap bmp = IconPicker.load(this, data.getData());
        if (bmp == null) {
            Ui.toast(this, "图片读不出来");
            return;
        }
        String msg = IconPicker.useCustom(this, bmp);
        Ui.toast(this, msg);
        render();
    }

    private void hideKeyboard() {
        android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager)
                getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null && searchField != null) imm.hideSoftInputFromWindow(searchField.getWindowToken(), 0);
        if (searchField != null) searchField.clearFocus();
    }


    private Item it(String tab, String title, String sub, View.OnClickListener click) {
        Item x = new Item();
        x.tab = tab; x.title = title; x.sub = sub; x.kind = 0; x.click = click;
        return x;
    }

    private Item tg(String tab, String title, String key, boolean def) {
        Item x = new Item();
        x.tab = tab; x.title = title; x.key = key; x.def = def; x.kind = 1;
        return x;
    }

    private Item view(String tab, String title, String sub, View v) {
        Item x = new Item();
        x.tab = tab; x.title = title; x.sub = sub; x.kind = 2; x.view = v;
        return x;
    }

    /** 设备间扫码登录：出示本机登录码，另一台扫码。 */
    private void openScanTools() {
        LinearLayout body = Ui.col(this);
        body.addView(Ui.text(this, "本机出示码，另一台扫；也可借扫码助手扫别人的码。", 9, Ui.SUB));
        TextView scan = Ui.button(this, "扫一扫 · 登录本机");
        scan.setOnClickListener(v -> startActivity(ScanBridgeActivity.intent(this)));
        scan.setLayoutParams(Ui.margins(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 28), 0, Ui.dp(this, 8), 0, 0));
        body.addView(scan);
        TextView share = Ui.button(this, "出示本机登录码");
        share.setOnClickListener(v -> startActivity(new Intent(this, QrShareActivity.class)));
        share.setLayoutParams(Ui.margins(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 28), 0, Ui.dp(this, 6), 0, 0));
        body.addView(share);
        Sheet.show(this, "设备间扫码登录", body, null, null, "关闭", null);
    }

    private void copy(String text) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("BiliWatch", text));
            Ui.toast(this, "已复制下载地址");
        } catch (Throwable e) {
            Ui.toast(this, "复制失败");
        }
    }

    private List<Item> items() {
        List<Item> out = new java.util.ArrayList<>();

        // 账号
        Accounts.Account cur = Accounts.current();
        LinearLayout acc = Ui.col(this);
        acc.setBackground(Ui.glass(this, 14));
        acc.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
        acc.addView(Ui.bold(this, cur == null ? "未登录" : cur.name, 11.5f, Ui.TEXT));
        acc.addView(Ui.text(this, cur == null ? "登录后同步关注/历史" :
                ("UID " + cur.mid + " · 已保存 " + Accounts.list().size() + " 个账号"), 8.5f, Ui.SUB));
        acc.setOnClickListener(v -> startActivity(new Intent(this, AccountsActivity.class)));
        out.add(view("账号", "当前账号", cur == null ? "未登录" : cur.name, acc));
        out.add(it("界面", "应用图标", "当前：" + IconPicker.label(this), v -> pickIcon()));
        out.add(it("界面", "接管网页链接", browserEntryOn()
                ? "开 · 打开方式里可选本应用" : "关 · 只接管 B 站链接", v -> {
            boolean on = !browserEntryOn();
            setBrowserEntry(on);
            Ui.toast(this, on ? "已允许作为浏览器打开网页" : "以后只接管 B 站链接");
            render();
        }));
        out.add(it("账号", "扫码登录", "手机 B 站扫码",
                v -> startActivity(new Intent(this, LoginActivity.class))));
        out.add(it("账号", "设备间扫码登录", "扫一扫 / 出示本机码",
                v -> openScanTools()));
        out.add(it("账号", "网页登录", "账号密码登录",
                v -> startActivity(new Intent(this, WebLoginActivity.class))));
        // 媒体表：联网获取 + 本地缓存，这里给一个手动刷新的入口
        out.add(it("媒体", "刷新电台/电视表",
                "共 " + MediaData.stationCount(this) + " 个电台 · "
                        + MediaData.channelCount(this) + " 个频道（联网更新）", v -> {
                    Ui.toast(this, "正在联网更新媒体表…");
                    Ui.bg(() -> {
                        boolean ok = MediaData.refresh(this);
                        Ui.ui(() -> Ui.toast(this, ok ? "媒体表已更新" : "更新失败，检查网络后重试"));
                    });
                }));

        // 播放
        out.add(it("首页", "恢复已屏蔽推荐", "清空隐藏与屏蔽名单", v -> {
            Prefs.set("hidden_bvids", "");
            Prefs.set("hidden_mids", "");
            Ui.toast(this, "已全部恢复");
        }));
        out.add(it("弹幕", "显示类型", dmModeLabel(), v -> pickDmMode()));
        out.add(it("播放", "默认清晰度", qualityLabel(), v -> pickQuality()));
        out.add(it("播放", "Wi-Fi 清晰度", qnLabel("quality_wifi"), v -> pickQn("quality_wifi", "Wi-Fi 清晰度")));
        out.add(it("播放", "音量键切集", Prefs.getBool("vol_key_switch", false) ? "开" : "关", v -> {
            boolean on = !Prefs.getBool("vol_key_switch", false);
            Prefs.setBool("vol_key_switch", on);
            Ui.toast(this, on ? "音量键切上下条" : "恢复调音量");
            render();
        }));
        out.add(it("播放", "低电量提醒", Prefs.getBool("low_batt_tip", true)
                ? "开 · ≤ " + Prefs.getInt("low_batt", 15) + "%" : "关", v -> pickLowBatt()));
        out.add(it("播放", "移动网络清晰度", qnLabel("quality_mobile"), v -> pickQn("quality_mobile", "移动网络清晰度")));
        out.add(tg("播放", "洗脑循环", "loop_play", false));
        out.add(it("播放", "默认倍速", Ui.speedText(Ui.readSpeed()), v -> pickSpeed()));
        out.add(tg("播放", "长按倍速", "speed_longpress", true));
        out.add(tg("播放", "滑动手势", "swipe_gesture", true));
        out.add(it("播放", "长按倍速倍率", Prefs.getInt("speed_longpress_rate", 2) + "×",
                v -> pickNumber("speed_longpress_rate", "长按倍速倍率", 2, 4, 2, "×")));
        out.add(tg("播放", "从上次进度继续", "resume_play", true));
        out.add(tg("播放", "线路失败自动换线", "auto_backup", true));
        out.add(it("播放", "播放页按钮", "左 " + countTokens(Prefs.get("dock_left", "dm,audio,sub"))
                + " · 右 " + countTokens(Prefs.get("dock_right", "send,part,cast,ab,fit,lock,sleep,later,like"))
                + " · 底 " + countTokens(Prefs.get("bar_tokens", "seek-,play,seek+,speed,quality,rotate")),
                v -> startActivity(new android.content.Intent(this, DockLayoutActivity.class))));
        out.add(it("播放", "画面模式", new String[]{"按比例适应", "拉伸铺满", "裁切铺满"}[Math.max(0, Math.min(2, Prefs.getInt("fit_mode", 0)))], v -> pickFit()));
        out.add(tg("播放", "播放时保持常亮", "keep_screen", true));
        out.add(tg("播放", "后台播放", "bg_play", true));
        out.add(tg("播放", "同步观看进度", "sync_history", true));
        out.add(tg("播放", "视频 AI 总结", "ai_summary", true));
        out.add(tg("隐私", "隐私模式（不记录观看）", "private_mode", false));
        out.add(it("播放", "跳过片头", Prefs.getInt("skip_start", 0) == 0 ? "关闭"
                        : Prefs.getInt("skip_start", 0) + " 秒",
                v -> pickNumber("skip_start", "跳过片头", 0, 60, 0, "秒")));
        out.add(it("播放", "跳过片尾", Prefs.getInt("skip_end", 0) == 0 ? "关闭"
                        : Prefs.getInt("skip_end", 0) + " 秒",
                v -> pickNumber("skip_end", "跳过片尾", 0, 60, 0, "秒")));
        out.add(it("播放", "快退/快进秒数", Prefs.getInt("seek_step", 10) + " 秒",
                v -> pickNumber("seek_step", "快退/快进秒数", 3, 60, 10, "秒")));
        out.add(tg("播放", "启动即听视频", "audio_only", false));
        out.add(tg("播放", "高能进度条", "heat_bar", true));
        out.add(it("播放", "字幕校准",
                Prefs.getInt("sub_offset_ms", 0) == 0 ? "关闭"
                        : (Prefs.getInt("sub_offset_ms", 0) > 0 ? "延后 " : "提前 ")
                        + Math.abs(Prefs.getInt("sub_offset_ms", 0)) / 1000f + " 秒",
                v -> Sheet.slider(this, "字幕校准", -10, 10, 1, 0, " 秒",
                        Prefs.getInt("sub_offset_ms", 0) / 1000f,
                        x -> Prefs.setInt("sub_offset_ms", (int) Math.round(x * 1000)),
                        x -> render())));
        out.add(tg("播放", "播放缓存", "play_cache", true));
        out.add(tg("播放", "退出即删缓存", "cache_del_exit", false));

        // 弹幕
        out.add(it("弹幕", "弹幕行数", Prefs.getInt("dm_lines", 8) + " 行",
                v -> pickNumber("dm_lines", "弹幕行数", 2, 20, 8, "行")));
        out.add(it("弹幕", "弹幕速度", Prefs.getInt("dm_speed", 100) + "%",
                v -> pickNumber("dm_speed", "弹幕速度", 30, 300, 100, "%")));
        out.add(it("弹幕", "弹幕不透明度", Prefs.getInt("dm_alpha", 100) + "%",
                v -> pickNumber("dm_alpha", "弹幕不透明度", 0, 100, 100, "%")));
        out.add(it("弹幕", "弹幕字号", "第 " + Prefs.getInt("dm_size", 8) + " 级",
                v -> pickNumber("dm_size", "弹幕字号", 5, 16, 8, "级")));
        out.add(it("弹幕", "弹幕不重叠", Prefs.getBool("dm_no_overlap", true) ? "开" : "关",
                v -> {
                    boolean on = !Prefs.getBool("dm_no_overlap", true);
                    Prefs.setBool("dm_no_overlap", on);
                    Ui.toast(this, on ? "同轨道岔开不叠字" : "随机分轨可能重叠");
                    render();
                }));
        out.add(tg("弹幕", "合并重复弹幕", "dm_dedupe", true));
        out.add(it("弹幕", "同屏弹幕上限",
                Prefs.getInt("dm_max", 0) == 0 ? "不限" : Prefs.getInt("dm_max", 0) + " 条",
                v -> pickNumber("dm_max", "同屏弹幕上限", 0, 60, 0, " 条")));
        out.add(it("弹幕", "弹幕屏蔽词", shieldLabel(), v -> pickShield()));
        out.add(it("弹幕", "弹幕显示区域", Prefs.getInt("dm_area", 60) + "% 屏高",
                v -> pickNumber("dm_area", "弹幕显示区域", 30, 80, 60, "%")));
        out.add(it("弹幕", "弹幕时间偏移",
                Prefs.getInt("dm_offset", 0) == 0 ? "关闭"
                        : (Prefs.getInt("dm_offset", 0) > 0 ? "延后 " : "提前 ")
                        + Math.abs(Prefs.getInt("dm_offset", 0)) + " 毫秒",
                v -> Sheet.slider(this, "弹幕时间偏移", -3000, 3000, 100, 0, " 毫秒",
                        Prefs.getInt("dm_offset", 0),
                        x -> Prefs.setInt("dm_offset", (int) Math.round(x)),
                        x -> render())));
        out.add(tg("弹幕", "合并重复弹幕", "dm_merge", true));
        out.add(tg("弹幕", "强制为滚动弹幕", "dm_force_scroll", false));
        out.add(tg("弹幕", "默认打开弹幕", "dm_on", true));
        out.add(it("弹幕", "弹幕字号", Prefs.getInt("dm_font", 25) + " px", v -> pickDmFont()));
        out.add(it("弹幕", "弹幕颜色", dmColorName(), v -> pickDmColor()));

        // 界面
        out.add(it("界面", "界面语言", Lang.name(), v -> pickLang()));
        out.add(it("界面", "菜单排序", Menu.custom() ? "自定义" : "默认",
                v -> startActivity(new android.content.Intent(this, MenuOrderActivity.class))));
        out.add(it("界面", "界面大小", Math.round(Ui.getUiScale(this) * 100) + "%", v -> pickUiScale()));
        out.add(it("界面", "字体大小", Math.round(Ui.getFontScale(this) * 100) + "%", v -> pickFontScale()));
        out.add(it("界面", "字体", Font.name(), v -> startActivity(
                new android.content.Intent(this, FontActivity.class))));
        out.add(tg("界面", "圆屏适配", "round_screen", false));
        out.add(it("界面", "界面边距", "横向 " + Prefs.getInt("pad_h", 0) + "% / 纵向 "
                + Prefs.getInt("pad_v", 0) + "%", v -> pickPadding()));
        out.add(it("界面", "显示密度", Prefs.get("density_mode", "跟随系统"), v -> pickDensity()));
        out.add(tg("界面", "24 小时制", "clock_24", true));
        out.add(tg("界面", "列表显示封面", "list_cover", true));
        out.add(tg("播放", "自动载入外挂字幕", "sub_auto", true));
        out.add(tg("播放", "分P默认展开", "parts_open", true));
        out.add(it("播放", "专栏字号", new String[]{"小", "中", "大"}[Math.max(0,
                Math.min(2, Prefs.getInt("article_fs", 1)))], v -> {
            int n = (Prefs.getInt("article_fs", 1) + 1) % 3;
            Prefs.setInt("article_fs", n);
            Ui.toast(this, "专栏字号：" + new String[]{"小", "中", "大"}[n]);
            recreate();
        }));
        out.add(it("播放", "直播清晰度", liveQnName(), v -> pickLiveQn()));
        out.add(tg("评论", "只看 UP 主回复", "reply_only_up", false));
        out.add(it("界面", "首页默认页", new String[]{"推荐", "排行", "关注", "我的"}[Math.max(0,
                Math.min(3, Prefs.getInt("home_tab", 0)))], v -> pickHomeTab()));
        out.add(it("界面", "应用默认屏幕方向", com.bili.watch.PlayerActivity.ORIENT_NAMES[
                Math.max(0, Math.min(6, Prefs.getInt("orient", 0)))], v -> pickOrient()));
        out.add(it("界面", "主题色", Ui.accentName(), v -> pickAccent()));
        out.add(it("界面", "隐私锁", Prefs.get("lock_pin", "").isEmpty() ? "关闭" : "已开启",
                v -> pickLock()));
        out.add(it("界面", "主题", Ui.isLight() ? "浅色" : "深色", v -> {
            Prefs.setBool("light", !Ui.isLight());
            Ui.applyMetrics(this);
            recreate();
        }));

        // 消息
        out.add(tg("消息", "回复我的提醒", "notify_reply", true));
        out.add(tg("消息", "＠我 提醒", "notify_at", true));
        out.add(tg("消息", "收到的赞提醒", "notify_like", true));
        out.add(tg("消息", "系统通知", "notify_sys", true));
        out.add(tg("消息", "私信入口", "notify_session", true));

        // 下载
        out.add(tg("下载", "仅 Wi-Fi 下载", "dl_wifi_only", false));
        out.add(it("下载", "下载目录", downloadSummary(), v ->
                Sheet.msg(this, "下载目录", Downloader.dir(this).getAbsolutePath()
                        + "\n\n占用 " + Ui.sizeText(Downloader.usedBytes(this))
                        + " · 剩余 " + Ui.sizeText(Downloader.freeBytes()))));
        out.add(it("下载", "清空下载", "删掉全部离线视频", v ->
                Sheet.confirm(this, "清空下载", "需重新下载", "清空", () -> {
                    Ui.bg(() -> {
                        File[] fs = Downloader.dir(this).listFiles();
                        if (fs != null) for (File f : fs) f.delete();
                        Ui.ui(() -> {
                            Ui.toast(this, "已清空");
                            render();
                        });
                    });
                })));

        // 手势
        out.add(it("手势", "双击动作", tapLabel(), v -> pickTapAction()));
        out.add(it("手势", "控制栏隐藏", Prefs.getInt("hide_secs", 7) + " 秒", v -> pickHideSecs()));
        out.add(it("手势", "滑动灵敏度", gainLabel(), v -> pickGain()));

        // 评论
        out.add(it("账号", "账号安全中心", "登录设备/绑定/实名/注销/备份", v ->
                startActivity(SecurityActivity.intent(this))));
        out.add(it("账号", "导出账号数据", "关注/粉丝/历史/收藏/勋章等", v ->
                startActivity(ExportActivity.intent(this))));
        out.add(it("评论", "关键词/正则过滤", CommentFilter.summary(),
                v -> startActivity(CommentFilterActivity.intent(this))));
        out.add(tg("评论", "举报入口", "show_report", true));
        out.add(tg("评论", "热评优先排序", "reply_hot", true));

        // 网络
        out.add(tg("网络", "强制 HTTPS", "https_only", true));
        out.add(it("网络", "清空接口缓存", "签名会重新获取", v -> {
            Prefs.remove("wbi_key");
            Prefs.remove("buvid3");
            Prefs.remove("buvid4");
            Ui.toast(this, "已清空，重进重取");
            render();
        }));

        // 其他
        out.add(it("其他", "存储与缓存", CacheClean.text(CacheClean.total(this))
                        + " · 自动：" + CacheClean.shortLabel(),
                v -> startActivity(new Intent(this, CacheActivity.class))));
        out.add(it("其他", "版本", "BiliWatch " + Update.myName(this) + " · " + apkSize(),
                v -> startActivity(AboutActivity.intent(this))));
        out.add(it("其他", "每日签到", "领取经验与硬币",
                v -> startActivity(CheckinActivity.intent(this))));
        out.add(it("其他", "立即备份", "设置 + 多账号 + 收藏缓存",
                v -> {
                    Ui.bg(() -> {
                        final String r = Backup.doBackup();
                        Ui.ui(() -> {
                            Ui.toast(this, r);
                            render();
                        });
                    });
                }));
        out.add(it("其他", "YouTube 扩展", "安装 / 卸载 / 打开，不单独占桌面图标",
                v -> startActivity(new Intent(this, YoutubeExtActivity.class))));
        out.add(it("其他", "恢复备份", Backup.files().size() + " 个本地备份", v -> pickRestore()));
        out.add(it("其他", "清除全部本地数据", "账号+设置，不可恢复", v -> confirmWipe()));
        return out;
    }

    private void render() {
        list.removeAllViews();
        String last = null;
        int n = 0;
        if (searching && !query.isEmpty()) {
            TextView tip = Ui.text(this, "搜索「" + Ui.ellipsis(query, 10) + "」", 8.5f, Ui.SUB);
            tip.setPadding(Ui.dp(this, 2), 0, 0, Ui.dp(this, 2));
            list.addView(tip);
        }
        for (Item x : items()) {
            if (!query.isEmpty()) {
                boolean hit = x.title.contains(query)
                        || (query.length() > 1 && x.sub != null && x.sub.contains(query))
                        || x.tab.contains(query);
                if (!hit) continue;
            } else if (!x.tab.equals(tab)) {
                continue;
            }
            n++;
            if (!x.tab.equals(last)) {
                last = x.tab;
                list.addView(Cards.section(this, x.tab));
            }
            if (x.kind == 1) list.addView(toggle(x.title, x.key, x.def));
            else if (x.kind == 2) list.addView(x.view, Cards.fullWidth(this, 4));
            else list.addView(row(x.title, x.sub, x.click));
        }
        if (n == 0) {
            TextView empty = Ui.text(this, "没有找到「" + query + "」", 9, Ui.SUB);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, Ui.dp(this, 24), 0, 0);
            list.addView(empty);
            return;
        }
        TextView foot = Ui.text(this, "非官方客户端", 8, Ui.SUB);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, Ui.dp(this, 10), 0, 0);
        list.addView(foot);
    }


    /** 每个设置项按语义配矢量图标，不再拿标题首字当图形。 */
    private static String iconFor(String title) {
        String[][] table = {
                {"清晰度", "film"}, {"倍速", "speed"}, {"循环", "refresh"}, {"后台", "moon"},
                {"横屏", "screen"}, {"跳过", "clock"}, {"上次进度", "clock"}, {"换线", "broadcast"},
                {"线路", "broadcast"}, {"弹幕", "chat"}, {"回复", "chat"}, {"赞", "heart"},
                {"＠我", "chat"}, {"私信", "chat"}, {"评论 IP", "chat"}, {"评论", "chat"},
                {"热评", "chart"}, {"主题色", "palette"}, {"主题", "palette"},
                {"界面大小", "screen"}, {"边距", "screen"}, {"显示密度", "screen"},
                {"圆屏", "screen"}, {"字体", "font"}, {"字号", "font"}, {"控制栏", "eye"},
                {"滑动", "sliders"}, {"双击", "gear"}, {"隐私", "lock"}, {"HTTPS", "lock"},
                {"下载", "download"}, {"存储", "download"}, {"清空", "trash"}, {"清除", "trash"},
                {"缓存", "download"}, {"通知", "bell"}, {"扫码", "qr"}, {"账号", "user"},
                {"版本", "info"}, {"退出", "exit"}, {"备份", "download"}, {"恢复", "refresh"},
                {"检测", "refresh"}, {"签名", "sign"}, {"镜像", "mirror"}, {"音量", "broadcast"},
                {"语言", "font"}, {"解码", "code"}, {"网络", "server"}, {"数据", "server"},
        };
        for (String[] row : table) {
            if (title.contains(row[0])) return row[1];
        }
        return "sliders";
    }

    private View row(String title, String sub, View.OnClickListener click) {
        View card = Ui.actionRow(this, iconFor(title), title, sub, click);
        LinearLayout wrap = Ui.col(this);
        wrap.addView(card, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 4);
        wrap.setLayoutParams(lp);
        return wrap;
    }

    /** 浏览器入口组件是否启用（关掉后只在 B 站链接里出现）。 */
    private boolean browserEntryOn() {
        try {
            int st = getPackageManager().getComponentEnabledSetting(
                    new android.content.ComponentName(this, BrowserEntryActivity.class));
            if (st == android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    || st == android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER) {
                return false;
            }
        } catch (Throwable ignored) {
        }
        return Prefs.getBool("browser_entry", true);
    }

    private void setBrowserEntry(boolean on) {
        Prefs.setBool("browser_entry", on);
        try {
            getPackageManager().setComponentEnabledSetting(
                    new android.content.ComponentName(this, BrowserEntryActivity.class),
                    on ? android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                            : android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    android.content.pm.PackageManager.DONT_KILL_APP);
        } catch (Throwable ignored) {
        }
    }

    private View toggle(String title, String key, boolean def) {
        boolean on = Prefs.getBool(key, def);
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 12));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        TextView t = Ui.bold(this, title, 10.5f, Ui.TEXT);
        card.addView(t, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView sw = Ui.pill(this, on ? "开" : "关", on);
        sw.setOnClickListener(v -> {
            Prefs.setBool(key, !Prefs.getBool(key, def));
            render();
        });
        card.addView(sw, Ui.lp(Ui.dp(this, 40), Ui.dp(this, 24)));
        LinearLayout wrap = Ui.col(this);
        wrap.addView(card);
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, Ui.dp(this, 4), 0, 0);
        wrap.setLayoutParams(lp);
        return wrap;
    }

    private static final int[] DM_VIEW_MODES = {0, 1, 5, 4};
    private static final String[] DM_VIEW_NAMES = {"全部显示", "只看滚动", "只看顶部", "只看底部"};

    private String dmModeLabel() {
        int cur = Prefs.getInt("dm_mode_filter", 0);
        for (int i = 0; i < DM_VIEW_MODES.length; i++)
            if (DM_VIEW_MODES[i] == cur) return DM_VIEW_NAMES[i];
        return DM_VIEW_NAMES[0];
    }

    private void pickDmMode() {
        int cur = Prefs.getInt("dm_mode_filter", 0);
        int pos = 0;
        for (int i = 0; i < DM_VIEW_MODES.length; i++)
            if (DM_VIEW_MODES[i] == cur) pos = i;
        Sheet.list(this, "弹幕显示类型", DM_VIEW_NAMES, pos, i -> {
            Prefs.setInt("dm_mode_filter", DM_VIEW_MODES[i]);
            Ui.toast(this, "重进播放页生效");
            render();
        });
    }

    private String qualityLabel() {
        int q = Prefs.getInt("quality", 32);
        switch (q) {
            case 16: return "360P";
            case 32: return "480P";
            case 64: return "720P";
            default: return "自动";
        }
    }

    /** 无级调节：滑动条 + 数值输入，0 表示关闭。 */
    private void pickNumber(String key, String title, int min, int max, int def, String unit) {
        Sheet.slider(this, title + (min == 0 ? "（0 = 关闭）" : ""), min, max, 1, 0, unit,
                Prefs.getInt(key, def),
                v -> Prefs.setInt(key, (int) Math.round(v)),
                v -> {
                    Prefs.setInt(key, (int) Math.round(v));
                    render();
                });
    }

    private static int countTokens(String s) {
        if (s == null || s.trim().isEmpty()) return 0;
        int n = 0;
        for (String x : s.split(",")) if (!x.trim().isEmpty()) n++;
        return n;
    }

    private void pickOrient() {
        String[] names = com.bili.watch.PlayerActivity.ORIENT_NAMES;
        Sheet.list(this, "默认屏幕方向", names,
                Math.max(0, Math.min(6, Prefs.getInt("orient", 0))), which -> {
                    Prefs.setInt("orient", which);
                    Ui.applyOrientation(this);
                    Ui.toast(this, "默认方向：" + names[which]);
                    recreate();
                });
    }

    private void pickFit() {
        String[] names = {"按比例适应", "拉伸铺满", "裁切铺满"};
        Sheet.list(this, "画面模式", names, Math.max(0, Math.min(2, Prefs.getInt("fit_mode", 0))), which -> {
            Prefs.setInt("fit_mode", which);
            render();
        });
    }

    private void pickHomeTab() {
        String[] names = {"推荐", "排行", "关注", "我的"};
        int cur = Math.max(0, Math.min(3, Prefs.getInt("home_tab", 0)));
        Sheet.list(this, "启动默认页签", names, cur, which -> {
            Prefs.setInt("home_tab", which);
            Ui.toast(this, "启动页设为「" + names[which] + "」");
            render();
        });
    }

    private void pickLowBatt() {
        String[] items = {"≤ 15%", "≤ 10%", "≤ 20%", "关"};
        int[] lv = {15, 10, 20, 0};
        int cur = Prefs.getBool("low_batt_tip", true) ? 0 : 3;
        int have = Prefs.getInt("low_batt", 15);
        if (cur == 0) for (int i = 0; i < 3; i++) if (lv[i] == have) cur = i;
        final int[] values = lv;
        Sheet.list(this, "低电量提醒", items, cur, i -> {
            Prefs.setBool("low_batt_tip", values[i] > 0);
            if (values[i] > 0) Prefs.setInt("low_batt", values[i]);
            render();
        });
    }

    /** 0 = 跟随「默认清晰度」，否则按网络单独指定。 */
    private String qnLabel(String key) {
        int q = Prefs.getInt(key, 0);
        switch (q) {
            case 16: return "360P";
            case 32: return "480P";
            case 64: return "720P";
            default: return "跟随默认";
        }
    }

    private void pickQn(String key, String title) {
        String[] items = {"跟随默认", "360P", "480P", "720P"};
        int[] qn = {0, 16, 32, 64};
        int cur = 0;
        for (int i = 0; i < qn.length; i++) if (qn[i] == Prefs.getInt(key, 0)) cur = i;
        Sheet.list(this, title, items, cur, i -> {
            Prefs.setInt(key, qn[i]);
            render();
            Ui.toast(this, title + "：" + items[i]);
        });
    }

    private void pickQuality() {
        String[] items = {"自动（按网络）", "360P", "480P", "720P"};
        int[] qn = {32, 16, 32, 64};
        int cur = 0;
        for (int i = 0; i < qn.length; i++) if (qn[i] == Prefs.getInt("quality", 32)) cur = i;
        Ui.choose(this, "默认清晰度", items, cur, i -> {
            Prefs.setInt("quality", qn[i]);
            render();
            Ui.toast(this, "已设为 " + items[i]);
        });
    }

    private void pickSpeed() {
        double cur = 1.0;
        try {
            cur = Double.parseDouble(Prefs.get("speed", "1.0"));
        } catch (Throwable ignored) {
        }
        if (cur < 0.01) cur = 0.01;
        if (cur > 8) cur = 8;
        Sheet.slider(this, "默认倍速 0.01–8×", 0.01, 8, 0.01, 2, "×", cur,
                v -> Prefs.set("speed", String.valueOf(Math.round(v * 100) / 100f)),
                v -> {
                    Prefs.set("speed", String.valueOf(Math.round(v * 100) / 100f));
                    render();
                });
    }

    private String tapLabel() {
        return "seek".equals(Prefs.get("tap_action", "pause")) ? "双击快进/快退" : "双击暂停/播放";
    }

    private String downloadSummary() {
        int n = 0;
        File[] fs = Downloader.dir(this).listFiles();
        if (fs != null) for (File f : fs) if (f.getName().endsWith(".mp4")) n++;
        return n + " 个视频 · " + Ui.sizeText(Downloader.usedBytes(this));
    }

    private void pickTapAction() {
        String cur = Prefs.get("tap_action", "pause");
        String[] names = {"双击暂停/播放", "双击左右快进快退"};
        int idx = "seek".equals(cur) ? 1 : 0;
        Sheet.list(this, "双击动作", names, idx, which -> {
            Prefs.set("tap_action", which == 1 ? "seek" : "pause");
            render();
        });
    }

    private void pickHideSecs() {
        int cur = Prefs.getInt("hide_secs", 7);
        String[] names = {"5 秒", "7 秒（默认）", "10 秒", "不自动隐藏"};
        int idx = cur == 5 ? 0 : cur == 10 ? 2 : cur == 0 ? 3 : 1;
        Sheet.list(this, "控制栏隐藏", names, idx, which -> {
            Prefs.setInt("hide_secs", which == 0 ? 5 : which == 2 ? 10 : which == 3 ? 0 : 7);
            render();
        });
    }

    private String gainLabel() {
        String g = Prefs.get("gesture_gain", "1");
        return "1.4".equals(g) ? "灵敏" : "0.7".equals(g) ? "稳" : "标准";
    }

    private void pickGain() {
        String cur = Prefs.get("gesture_gain", "1");
        String[] names = {"稳", "标准", "灵敏"};
        int idx = "0.7".equals(cur) ? 0 : "1.4".equals(cur) ? 2 : 1;
        Sheet.list(this, "滑动灵敏度", names, idx, which -> {
            Prefs.set("gesture_gain", which == 0 ? "0.7" : which == 2 ? "1.4" : "1");
            render();
        });
    }

    private String dmColorName() {
        int c = Prefs.getInt("dm_color", 0xFFFFFF);
        if (c == 0xFFFFD60A) return "黄";
        if (c == 0xFF50DCDC) return "青";
        if (c == 0xFF78E678) return "绿";
        if (c == 0xFFFF8AC8) return "粉";
        return "白";
    }

    private void pickDmColor() {
        String[] names = {"白", "黄", "青", "绿", "粉"};
        int[] cols = {0xFFFFFF, 0xFFFFD60A, 0xFF50DCDC, 0xFF78E678, 0xFFFF8AC8};
        Sheet.list(this, "弹幕颜色", names, -1, w -> {
            Prefs.set("dm_color", String.valueOf(cols[w]));
            Ui.toast(this, "弹幕颜色：" + names[w]);
            recreate();
        });
    }

    private void pickRestore() {
        final java.util.List<File> fs = Backup.files();
        if (fs.isEmpty()) {
            Ui.toast(this, "还没有备份，先点「立即备份」");
            return;
        }
        String[] names = new String[fs.size()];
        for (int i = 0; i < fs.size(); i++) names[i] = fs.get(i).getName();
        Sheet.list(this, "选择备份", names, 0, w -> {
            final File f = fs.get(w);
            sheetConfirm(f);
        });
    }

    private void sheetConfirm(final File f) {
        Sheet.confirm(this, "恢复备份", "当前数据会被" + f.getName() + "覆盖", "恢复", () -> {
            Ui.bg(() -> {
                final String r = Backup.restore(Backup.read(f));
                Ui.ui(() -> {
                    Ui.toast(this, r);
                    render();
                });
            });
        });
    }

    private void pickDmFont() {
        final int[] sizes = {18, 20, 25, 30, 35};
        String[] labels = {"18 px（小）", "20 px", "25 px（默认）", "30 px", "35 px（大）"};
        Sheet.list(this, "弹幕字号", labels, -1, w -> {
            Prefs.set("dm_font", String.valueOf(sizes[w]));
            Ui.toast(this, "弹幕字号：" + sizes[w] + " px");
            recreate();
        });
    }

    private String liveQnName() {
        int q = Prefs.getInt("live_qn", 150);
        return q >= 10000 ? "原画" : (q >= 400 ? "蓝光" : (q >= 250 ? "超清" : "流畅"));
    }

    private void pickLiveQn() {
        final int[] qs = {80, 150, 250, 400, 10000};
        String[] labels = {"流畅", "高清", "超清", "蓝光", "原画"};
        Sheet.list(this, "直播清晰度", labels, -1, w -> {
            Prefs.setInt("live_qn", qs[w]);
            Ui.toast(this, "直播清晰度：" + labels[w]);
            recreate();
        });
    }

    private void pickLang() {
        startActivity(new android.content.Intent(this, LanguageActivity.class));
    }

    private void pickUiScale() {
        Sheet.slider(this, "界面大小 30–300%", 30, 300, 1, 0, "%",
                Math.round(Ui.getUiScale(this) * 100),
                v -> {
                    Ui.setScale(this, (float) (v / 100), Ui.getFontScale(this));
                    Ui.applyMetrics(this);
                },
                v -> {
                    Ui.setScale(this, (float) (v / 100), Ui.getFontScale(this));
                    Ui.applyMetrics(this);
                    recreate();
                });
    }

    private void pickFontScale() {
        Sheet.slider(this, "字体大小 30–300%", 30, 300, 1, 0, "%",
                Math.round(Ui.getFontScale(this) * 100),
                v -> {
                    Ui.setScale(this, Ui.getUiScale(this), (float) (v / 100));
                    Ui.applyMetrics(this);
                },
                v -> {
                    Ui.setScale(this, Ui.getUiScale(this), (float) (v / 100));
                    Ui.applyMetrics(this);
                    recreate();
                });
    }

    private String shieldLabel() {
        String raw = Prefs.get("dm_shield", "");
        if (raw.isEmpty()) return "未设置";
        int n = raw.split("[，,、\\s]+").length;
        return n + " 个词";
    }

    private void pickAccent() {
        String[] items = {"粉色（默认）", "蓝色", "绿色", "橙色", "紫色", "青色"};
        int cur = 0;
        try {
            cur = Integer.parseInt(Prefs.get("accent", "0"));
        } catch (Throwable ignored) {
        }
        Ui.choose(this, "主题色", items, cur, i -> {
            Prefs.set("accent", String.valueOf(i));
            Ui.applyMetrics(this);
            recreate();
        });
    }

    private void pickShield() {
        final EditText et = (EditText) Sheet.field(this, "逗号分隔");
        et.setText(Prefs.get("dm_shield", ""));
        LinearLayout wrap = Ui.col(this);
        wrap.addView(et, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));
        Sheet.confirmView(this, "弹幕屏蔽词", wrap, "保存", () -> {
            Prefs.set("dm_shield", et.getText().toString().trim());
            render();
            Ui.toast(this, "已保存");
        });
    }

    private void pickLock() {
        String pin = Prefs.get("lock_pin", "");
        if (!pin.isEmpty()) {
            Sheet.confirm(this, "关闭隐私锁？", "关闭即免密码", "关闭", () -> {
                Prefs.remove("lock_pin");
                LockActivity.lock();
                render();
                Ui.toast(this, "已关闭");
            });
            return;
        }
        final EditText et = (EditText) Sheet.field(this, "设 4 位密码");
        et.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        et.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(4)});
        LinearLayout wrap = Ui.col(this);
        wrap.addView(et, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 34)));
        Sheet.confirmView(this, "开启隐私锁", wrap, "开启", () -> {
            String v = et.getText().toString().trim();
            if (v.length() != 4) {
                Ui.toast(this, "输 4 位数字");
                return;
            }
            Prefs.set("lock_pin", v);
            LockActivity.lock();
            render();
            Ui.toast(this, "已开启，下次要输密码");
        });
    }

    private void pickPadding() {
        Sheet.slider(this, "界面边距，圆屏 4%–8%", 0, 12, 1, 0, "%",
                Prefs.getInt("pad_h", 0),
                v -> {
                    Prefs.setInt("pad_h", (int) Math.round(v));
                    Prefs.setInt("pad_v", (int) Math.round(v));
                    Ui.applyMetrics(this);
                },
                v -> {
                    Prefs.setInt("pad_h", (int) Math.round(v));
                    Prefs.setInt("pad_v", (int) Math.round(v));
                    Ui.applyMetrics(this);
                    render();
                    Ui.toast(this, "边距已保存，重进生效");
                });
    }

    private void pickDensity() {
        Ui.choose(this, "显示密度 160",
                new String[]{"160（默认）", "120", "140", "200", "跟随系统"}, 0, i -> {
                    String[] names = {"160（默认）", "120", "140", "200", "跟随系统"};
                    Prefs.set("density_mode", names[i]);
                    Ui.toast(this, "已设置为 " + names[i] + "可能需重启应用");
                    render();
                });
    }

    private void confirmWipe() {
        Sheet.confirm(this, "清除全部本地数据？", "账号与设置会全删，不可恢复", "清除", () -> {
            for (String k : Prefs.all().keySet()) Prefs.remove(k);
            Ui.toast(this, "已清除");
            recreate();
        });
    }

    private String apkSize() {
        try {
            long n = new java.io.File(getPackageManager().getApplicationInfo(getPackageName(), 0).sourceDir).length();
            return (n / 1024) + "KB";
        } catch (Throwable t) {
            return "";
        }
    }
}
