package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.LinkedHashMap;
import java.util.Map;

/** 评论过滤器设置：关键词/正则/门槛/图片链接/长短评论 + 预设 + 导入导出。 */
public class CommentFilterActivity extends Activity {
    private LinearLayout body;
    private EditText black, white, regex, sample;
    private TextView preview, status;

    public static Intent intent(Context c) {
        return new Intent(c, CommentFilterActivity.class);
    }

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
        TextView save = Ui.pill(this, "保存", true);
        save.setOnClickListener(v -> saveAll());
        page.addView(Ui.topBar(this, "评论过滤", v -> finish(), save));
        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        body = Ui.col(this);
        body.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 18));
        scroll.addView(body);
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        render();
        return root;
    }

    private void render() {
        body.removeAllViews();
        status = Ui.text(this, "过滤在详情页评论区和楼中楼预览生效；白名单优先。", 8, Ui.SUB);
        body.addView(status, Cards.fullWidth(this, 3));
        body.addView(toggle("启用评论过滤", CommentFilter.ON, false), Cards.fullWidth(this, 4));
        body.addView(toggle("隐藏 UP 主自己的评论", CommentFilter.HIDE_UP, false), Cards.fullWidth(this, 4));
        body.addView(toggle("隐藏带图片的评论", CommentFilter.HIDE_PIC, false), Cards.fullWidth(this, 4));
        body.addView(toggle("隐藏含链接的评论", CommentFilter.HIDE_LINK, false), Cards.fullWidth(this, 4));
        body.addView(toggle("隐藏长评论（>80 字）", CommentFilter.HIDE_LONG, false), Cards.fullWidth(this, 4));
        body.addView(toggle("隐藏短评论（<4 字）", CommentFilter.HIDE_SHORT, false), Cards.fullWidth(this, 4));
        body.addView(toggle("区分大小写", CommentFilter.CASE, false), Cards.fullWidth(this, 4));

        body.addView(label("屏蔽关键词（一行一个）"), Cards.fullWidth(this, 6));
        black = field("广告\n刷屏\n互赞");
        black.setText(Prefs.get(CommentFilter.BLACK, ""));
        body.addView(black, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 64)));

        body.addView(label("白名单关键词（命中直接保留）"), Cards.fullWidth(this, 6));
        white = field("已三连\n感谢");
        white.setText(Prefs.get(CommentFilter.WHITE, ""));
        body.addView(white, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 48)));

        body.addView(label("正则（可留空）"), Cards.fullWidth(this, 6));
        regex = field("例如 ^[0-9]+$");
        regex.setText(Prefs.get(CommentFilter.REGEX, ""));
        body.addView(regex, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 30)));

        LinearLayout nums = Ui.row(this);
        nums.addView(num("最少点赞", CommentFilter.MIN_LIKE), Ui.lp(0, Ui.dp(this, 32), 1));
        nums.addView(num("最少回复", CommentFilter.MIN_REPLY), Ui.lp(0, Ui.dp(this, 32), 1));
        body.addView(nums, Cards.fullWidth(this, 4));

        LinearLayout presets = Ui.row(this);
        presets.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 3));
        String[] names = {"广告", "刷屏", "剧透", "抽奖", "链接", "清空"};
        for (String n : names) {
            TextView c = Ui.chip(this, n);
            c.setOnClickListener(v -> preset(n));
            presets.addView(c);
        }
        body.addView(presets, Cards.fullWidth(this, 3));

        body.addView(label("规则预览"), Cards.fullWidth(this, 6));
        sample = field("粘一条评论试试");
        sample.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { check(); }
            public void afterTextChanged(Editable s) {}
        });
        body.addView(sample, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 32)));
        preview = Ui.text(this, "", 8, Ui.SUB);
        body.addView(preview, Cards.fullWidth(this, 4));
        check();

        LinearLayout tools = Ui.row(this);
        tools.addView(action("导入规则", v -> importRules()), Ui.lp(0, Ui.dp(this, 30), 1));
        tools.addView(action("导出规则", v -> exportRules()), Ui.lp(0, Ui.dp(this, 30), 1));
        body.addView(tools, Cards.fullWidth(this, 4));
        LinearLayout tools2 = Ui.row(this);
        tools2.addView(action("恢复默认", v -> reset()), Ui.lp(0, Ui.dp(this, 30), 1));
        tools2.addView(action("保存", v -> saveAll()), Ui.lp(0, Ui.dp(this, 30), 1));
        body.addView(tools2, Cards.fullWidth(this, 4));
    }

    private View toggle(String title, String key, boolean def) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 12));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        card.addView(Ui.bold(this, title, 9.5f, Ui.TEXT), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView sw = Ui.pill(this, Prefs.getBool(key, def) ? "开" : "关", Prefs.getBool(key, def));
        sw.setOnClickListener(v -> {
            Prefs.setBool(key, !Prefs.getBool(key, def));
            render();
        });
        card.addView(sw, Ui.lp(Ui.dp(this, 38), Ui.dp(this, 24)));
        return card;
    }

    private TextView label(String s) {
        return Ui.text(this, s, 8.5f, Ui.SUB);
    }

    private EditText field(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.sp(this, 8.5f));
        e.setTextColor(Ui.TEXT);
        e.setHintTextColor(Ui.SUB);
        e.setBackground(Ui.stroke(Ui.BG2, Ui.LINE, 8, this));
        e.setPadding(Ui.dp(this, 7), Ui.dp(this, 4), Ui.dp(this, 7), Ui.dp(this, 4));
        e.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        return e;
    }

    private View num(String title, String key) {
        LinearLayout col = Ui.col(this);
        col.setBackground(Ui.glass(this, 10));
        col.setPadding(Ui.dp(this, 7), Ui.dp(this, 4), Ui.dp(this, 7), Ui.dp(this, 4));
        col.addView(Ui.text(this, title, 7.5f, Ui.SUB));
        final TextView value = Ui.bold(this, String.valueOf(Prefs.getInt(key, 0)), 11, Ui.TEXT);
        value.setOnClickListener(v -> {
            EditText et = (EditText) Sheet.field(this, title);
            et.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            et.setText(String.valueOf(Prefs.getInt(key, 0)));
            LinearLayout wrap = Ui.col(this);
            wrap.addView(et, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 34)));
            Sheet.confirmView(this, title, wrap, "确定", () -> {
                int n = 0;
                try {
                    n = Math.max(0, Integer.parseInt(et.getText().toString().trim()));
                } catch (Throwable ignored) {
                }
                Prefs.setInt(key, n);
                value.setText(String.valueOf(n));
                check();
            });
        });
        col.addView(value);
        return col;
    }

    private TextView action(String name, View.OnClickListener l) {
        TextView t = Ui.button(this, name);
        t.setOnClickListener(l);
        return t;
    }

    private void preset(String name) {
        String cur = Prefs.get(CommentFilter.BLACK, "");
        String add = "";
        if ("广告".equals(name)) add = "广告\n推广\n加微\n私信我";
        else if ("刷屏".equals(name)) add = "互赞\n互粉\n打卡\n第一";
        else if ("剧透".equals(name)) add = "剧透\n结局\n凶手";
        else if ("抽奖".equals(name)) add = "抽奖\n中奖\n转发";
        else if ("链接".equals(name)) {
            Prefs.setBool(CommentFilter.HIDE_LINK, true);
            render();
            return;
        } else if ("清空".equals(name)) {
            Prefs.set(CommentFilter.BLACK, "");
            Prefs.set(CommentFilter.WHITE, "");
            Prefs.set(CommentFilter.REGEX, "");
            render();
            return;
        }
        if (cur.contains(add)) {
            Ui.toast(this, "已有这些词");
            return;
        }
        Prefs.set(CommentFilter.BLACK, (cur.isEmpty() ? add : cur + "\n" + add).trim());
        render();
    }

    private void check() {
        if (preview == null) return;
        String s = sample == null || sample.getText() == null ? "" : sample.getText().toString();
        if (s.trim().isEmpty()) {
            preview.setText("输入一条评论，能看出是否会被过滤");
            return;
        }
        Models.Comment c = new Models.Comment();
        c.message = s;
        c.like = 0;
        preview.setText(CommentFilter.hide(c, 0) ? "会被隐藏" : "会保留");
    }

    private void saveAll() {
        CommentFilter.setWords(CommentFilter.BLACK, black.getText().toString());
        CommentFilter.setWords(CommentFilter.WHITE, white.getText().toString());
        Prefs.set(CommentFilter.REGEX, regex.getText().toString().trim());
        Ui.toast(this, "过滤规则已保存");
        check();
    }

    private void importRules() {
        EditText et = (EditText) Sheet.field(this, "粘贴规则 JSON 或关键词行");
        et.setMinLines(3);
        LinearLayout wrap = Ui.col(this);
        wrap.addView(et, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 70)));
        Sheet.confirmView(this, "导入规则", wrap, "导入", () -> {
            String s = et.getText().toString().trim();
            if (s.isEmpty()) return;
            if (s.startsWith("{")) {
                try {
                    org.json.JSONObject o = new org.json.JSONObject(s);
                    CommentFilter.setWords(CommentFilter.BLACK, o.optString("black", ""));
                    CommentFilter.setWords(CommentFilter.WHITE, o.optString("white", ""));
                    Prefs.set(CommentFilter.REGEX, o.optString("regex", ""));
                    Prefs.setInt(CommentFilter.MIN_LIKE, o.optInt("minLike", 0));
                    Prefs.setInt(CommentFilter.MIN_REPLY, o.optInt("minReply", 0));
                    Prefs.setBool(CommentFilter.HIDE_PIC, o.optBoolean("hidePic", false));
                    Prefs.setBool(CommentFilter.HIDE_LINK, o.optBoolean("hideLink", false));
                    Prefs.setBool(CommentFilter.HIDE_LONG, o.optBoolean("hideLong", false));
                    Prefs.setBool(CommentFilter.HIDE_SHORT, o.optBoolean("hideShort", false));
                    Prefs.setBool(CommentFilter.CASE, o.optBoolean("case", false));
                    Prefs.setBool(CommentFilter.HIDE_UP, o.optBoolean("hideUp", false));
                    Prefs.setBool(CommentFilter.ON, o.optBoolean("on", true));
                } catch (Throwable t) {
                    Ui.toast(this, "规则格式不对");
                    return;
                }
            } else {
                CommentFilter.setWords(CommentFilter.BLACK, s);
                Prefs.setBool(CommentFilter.ON, true);
            }
            render();
            Ui.toast(this, "已导入");
        });
    }

    private void exportRules() {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("on", Prefs.getBool(CommentFilter.ON, false));
        o.put("black", Prefs.get(CommentFilter.BLACK, ""));
        o.put("white", Prefs.get(CommentFilter.WHITE, ""));
        o.put("regex", Prefs.get(CommentFilter.REGEX, ""));
        o.put("minLike", Prefs.getInt(CommentFilter.MIN_LIKE, 0));
        o.put("minReply", Prefs.getInt(CommentFilter.MIN_REPLY, 0));
        o.put("hideUp", Prefs.getBool(CommentFilter.HIDE_UP, false));
        o.put("hidePic", Prefs.getBool(CommentFilter.HIDE_PIC, false));
        o.put("hideLink", Prefs.getBool(CommentFilter.HIDE_LINK, false));
        o.put("hideLong", Prefs.getBool(CommentFilter.HIDE_LONG, false));
        o.put("hideShort", Prefs.getBool(CommentFilter.HIDE_SHORT, false));
        o.put("case", Prefs.getBool(CommentFilter.CASE, false));
        Ui.copyToClipboard(this, new org.json.JSONObject(o).toString());
    }

    private void reset() {
        Prefs.setBool(CommentFilter.ON, false);
        Prefs.set(CommentFilter.BLACK, "");
        Prefs.set(CommentFilter.WHITE, "");
        Prefs.set(CommentFilter.REGEX, "");
        Prefs.setInt(CommentFilter.MIN_LIKE, 0);
        Prefs.setInt(CommentFilter.MIN_REPLY, 0);
        Prefs.setBool(CommentFilter.HIDE_UP, false);
        Prefs.setBool(CommentFilter.HIDE_PIC, false);
        Prefs.setBool(CommentFilter.HIDE_LINK, false);
        Prefs.setBool(CommentFilter.HIDE_LONG, false);
        Prefs.setBool(CommentFilter.HIDE_SHORT, false);
        Prefs.setBool(CommentFilter.CASE, false);
        render();
        Ui.toast(this, "已恢复默认");
    }
}
