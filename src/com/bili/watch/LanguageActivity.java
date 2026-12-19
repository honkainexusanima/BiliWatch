package com.bili.watch;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;

/**
 * 语言页：安装包里只有简体中文，其它语言点一下就下载并切换。
 * 已下载的语言包可以长按删掉，删了会自动退回中文。
 */
public class LanguageActivity extends Activity {

    private TextView current;
    private LinearLayout packs;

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
        page.addView(Ui.topBar(this, "语言", v -> finish(), null));

        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 20));
        scroll.addView(list, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        current = Ui.text(this, "当前：" + Lang.name(), 9, Ui.SUB);
        list.addView(box(current), Cards.fullWidth(this, 2));

        list.addView(Ui.actionRow(this, "自", "跟随系统语言",
                Lang.isAuto() ? "已开启 · 系统是 " + Lang.title(Lang.autoCode()) : "关闭，手动选语言",
                v -> toggleAuto()), Cards.fullWidth(this, 4));

        list.addView(Ui.text(this, "语言包不放进安装包，点一下现下（几 KB），"
                + "下完立刻切换；长按已下载的语言可以删掉", 8, Ui.SUB), Cards.fullWidth(this, 2));

        packs = Ui.col(this);
        list.addView(packs, Cards.fullWidth(this, 2));
        rebuildPacks();
        return root;
    }

    private View box(View inner) {
        LinearLayout wrap = Ui.col(this);
        wrap.setBackground(Ui.glass(this, 12));
        wrap.setPadding(Ui.dp(this, 7), Ui.dp(this, 6), Ui.dp(this, 7), Ui.dp(this, 6));
        wrap.addView(inner, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        return wrap;
    }

    private void rebuildPacks() {
        packs.removeAllViews();
        for (final LangCatalog.Item it : LangCatalog.ITEMS) {
            final boolean builtin = "zh".equals(it.code);
            final boolean down = Lang.downloaded(this, it.code);
            final boolean active = it.code.equals(Lang.code());
            String sub;
            if (builtin) {
                sub = "内置，随时可用";
            } else if (down) {
                sub = "已下载 · " + LangCatalog.sizeLabel(it.size) + (active ? " · 正在使用" : " · 点一下切换");
            } else {
                sub = "未下载 · " + LangCatalog.sizeLabel(it.size) + " · 点一下下载并切换";
            }
            View row = Ui.actionRow(this, builtin ? "中" : tag(it.code), it.name, sub, v -> pick(it));
            row.setOnLongClickListener(v -> {
                if (!down || builtin) return false;
                removePack(it);
                return true;
            });
            packs.addView(row, Cards.fullWidth(this, 3));
        }
    }

    private String tag(String code) {
        if ("zh-TW".equals(code)) return "繁";
        if ("en".equals(code)) return "EN";
        if ("ja".equals(code)) return "日";
        if ("ko".equals(code)) return "한";
        return "语";
    }

    private void pick(final LangCatalog.Item it) {
        if ("zh".equals(it.code)) {
            if (Lang.isAuto()) {
                Lang.use(this, "zh");
            }
            if ("zh".equals(Lang.code()) && !Lang.isAuto()) {
                Ui.toast(this, "现在就是简体中文");
                return;
            }
            Lang.use(this, "zh");
            Ui.toast(this, "已切换：简体中文");
            Lang.restartApp(this);
            return;
        }
        if (Lang.downloaded(this, it.code)) {
            if (it.code.equals(Lang.code()) && !Lang.isAuto()) {
                Ui.toast(this, "已经在用了");
                return;
            }
            Lang.use(this, it.code);
            Ui.toast(this, "已切换：" + it.name);
            Lang.restartApp(this);
            return;
        }
        download(it);
    }

    private void download(final LangCatalog.Item it) {
        Ui.toast(this, "开始下载：" + it.name);
        // 通知渠道/权限申请必须在主线程做，进后台线程之前先把 ticket 建好
        final Progress.Ticket tk = Progress.begin(this, "语言包 " + it.name);
        Ui.bg(() -> {
            String err = null;
            try {
                File dir = new File(getFilesDir(), "lang");
                if (!dir.exists() && !dir.mkdirs()) throw new RuntimeException("建不了语言目录");
                File tmp = new File(dir, "download.tmp");
                File out = Lang.file(this, it.code);
                Font.fetch(it.url, tmp, it.size, it.sha256, pct ->
                        tk.update("下载语言包 " + pct + "%", pct));
                if (!looksLikeJson(tmp)) throw new RuntimeException("下到的不是语言包");
                if (out.exists()) out.delete();
                if (!tmp.renameTo(out)) throw new RuntimeException("保存语言包失败");
                Lang.use(this, it.code);
                tk.done("语言包 " + it.name + " 已下载");
            } catch (Throwable e) {
                err = e.getMessage() == null ? "下载失败" : e.getMessage();
                tk.fail("语言包下载失败：" + err);
            }
            final String e2 = err;
            runOnUiThread(() -> {
                if (e2 != null) {
                    Ui.toast(this, "下载失败：" + e2);
                } else {
                    Ui.toast(this, "已切换：" + it.name);
                    Lang.restartApp(this);
                }
            });
        });
    }

    /** 语言包必须是 JSON 对象，防止下到 HTML 错误页。 */
    private static boolean looksLikeJson(File f) {
        java.io.InputStream in = null;
        try {
            in = new java.io.FileInputStream(f);
            byte[] h = new byte[32];
            int n = in.read(h);
            if (n <= 0) return false;
            return new String(h, 0, n, "UTF-8").trim().startsWith("{");
        } catch (Throwable e) {
            return false;
        } finally {
            try {
                if (in != null) in.close();
            } catch (Throwable ignored) {
            }
        }
    }

    private void removePack(final LangCatalog.Item it) {
        Sheet.confirm(this, it.name, "删掉本地语言包？用到再点一下就能重新下载。", "删除", () -> {
            boolean was = it.code.equals(Lang.code());
            try {
                File f = Lang.file(this, it.code);
                if (f.isFile()) f.delete();
            } catch (Throwable ignored) {
            }
            if (was) {
                Lang.use(this, "zh");
                Ui.toast(this, "语言包已删，回到简体中文");
                Lang.restartApp(this);
            } else {
                Ui.toast(this, "已删除语言包");
                rebuildPacks();
            }
        });
    }

    private void toggleAuto() {
        if (Lang.isAuto()) {
            Lang.use(this, Lang.code());
            Ui.toast(this, "已关闭跟随系统");
            Lang.restartApp(this);
            return;
        }
        String auto = Lang.autoCode();
        if (!"zh".equals(auto) && !Lang.downloaded(this, auto)) {
            LangCatalog.Item it = LangCatalog.byCode(auto);
            if (it != null) {
                Ui.toast(this, "系统语言是 " + it.name + "，先下载语言包");
                download(it);
                return;
            }
        }
        Lang.useAuto(this);
        Ui.toast(this, "已切换到跟随系统：" + Lang.title(auto));
        Lang.restartApp(this);
    }
}
