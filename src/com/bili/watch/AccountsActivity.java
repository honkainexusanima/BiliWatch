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
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.List;

/**
 * 账号中心：多账号切换、Cookie 导入、扫码登录、全应用备份与恢复。
 * 备份文件同时兼容 Re-BiliTerminal 的 rebili.accounts(v1) 结构，可直接互相导入导出。
 */
public class AccountsActivity extends Activity {
    private LinearLayout list;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        Backup.bootstrap(this);
        setContentView(build());
        render();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        page.addView(Ui.topBar(this, "账号与备份", v -> finish(), null));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 12));
        scroll.addView(list, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void render() {
        list.removeAllViews();
        Accounts.Account cur = Accounts.current();
        list.addView(Cards.section(this, cur == null ? "当前：未登录" : "当前：" + cur.name));

        List<Accounts.Account> all = Accounts.list();
        for (int i = 0; i < all.size(); i++) {
            final int idx = i;
            Accounts.Account a = all.get(i);
            LinearLayout card = Ui.row(this);
            card.setBackground(Ui.glass(this, 14));
            card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
            ImageView face = new Cards.RoundImageView(this, 12);
            face.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
            ImageLoader.load(a.avatar, face, Ui.dp(this, 40));
            card.addView(face, Ui.lp(Ui.dp(this, 38), Ui.dp(this, 38)));
            LinearLayout col = Ui.col(this);
            col.setPadding(Ui.dp(this, 8), 0, 0, 0);
            col.addView(Ui.bold(this, a.name, 10.5f, Ui.TEXT));
            col.addView(Ui.text(this, "UID " + a.mid, 8.5f, Ui.SUB));
            card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            boolean active = cur != null && cur.mid == a.mid;
            TextView tag = Ui.pill(this, active ? "当前" : "切换", active);
            if (!active) {
                tag.setOnClickListener(v -> {
                    Accounts.active(idx);
                    Ui.toast(this, "已切换到 " + a.name);
                    recreate();
                });
            } else {
                tag.setOnClickListener(v -> Ui.toast(this, "已经是当前账号"));
            }
            card.addView(tag, Ui.lp(Ui.dp(this, 44), Ui.dp(this, 24)));
            card.setOnLongClickListener(v -> {
                confirmRemove(idx, a.name);
                return true;
            });
            list.addView(card, Cards.fullWidth(this, 5));
        }
        if (all.isEmpty()) list.addView(Cards.empty(this, "还没有账号，点下面添加"));

        list.addView(Cards.section(this, "登录与导入"));
        list.addView(button("扫码登录（手机端哔哩哔哩扫码）",
                v -> startActivity(new Intent(this, LoginActivity.class))));
        list.addView(button("粘贴 Cookie / 导入账号 JSON",
                v -> showImportDialog()));
        list.addView(button("从剪贴板恢复备份", v -> restoreClipboard()));

        list.addView(Cards.section(this, "备份与恢复"));
        list.addView(button("备份全应用（账号 + 设置）", v -> {
            String r = Backup.doBackup();
            Ui.toast(this, r);
            render();
        }));
        list.addView(button("导出账号表（rebili.accounts 兼容）", v -> {
            Ui.toast(this, Backup.doAccountBackup());
            render();
        }));
        list.addView(button("从备份文件恢复", v -> pickBackupFile()));
        list.addView(button("备份目录说明", v -> Ui.toast(this,
                "备份保存在：" + Backup.dir().getAbsolutePath()
                        + "\n可直接复制到其它设备再用“从备份文件恢复”。")));

        TextView foot = Ui.text(this, "长按账号可删除 · 备份含 Cookie，请勿外传", 8, Ui.SUB);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, Ui.dp(this, 10), 0, 0);
        list.addView(foot);
    }

    private View button(String text, View.OnClickListener click) {
        TextView b = Ui.accentButton(this, text);
        b.setOnClickListener(click);
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 30));
        lp.setMargins(0, Ui.dp(this, 5), 0, 0);
        b.setLayoutParams(lp);
        return b;
    }

    private void confirmRemove(int index, String name) {
        new AlertDialog.Builder(this)
                .setTitle("删除账号")
                .setMessage("从本机移除「" + name + "」的登录信息？")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除", (d, i) -> {
                    Accounts.remove(index);
                    if (Accounts.list().isEmpty()) Net.logout();
                    render();
                }).show();
    }

    private void showImportDialog() {
        EditText et = new EditText(this);
        et.setHint("粘贴 rebili.accounts JSON 或一整串 Cookie");
        et.setTextSize(9);
        et.setMinLines(3);
        et.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && cm.hasPrimaryClip()) {
            ClipData clip = cm.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0) {
                CharSequence cs = clip.getItemAt(0).coerceToText(this);
                if (cs != null && cs.length() > 20) et.setText(cs.toString());
            }
        }
        ScrollView sc = new ScrollView(this);
        sc.addView(et);
        new AlertDialog.Builder(this)
                .setTitle("导入账号")
                .setView(sc)
                .setNegativeButton("取消", null)
                .setPositiveButton("导入", (d, i) -> {
                    String r = Backup.restore(et.getText().toString());
                    Ui.toast(this, r);
                    render();
                }).show();
    }

    private void restoreClipboard() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null || !cm.hasPrimaryClip()) {
            Ui.toast(this, "剪贴板为空");
            return;
        }
        ClipData clip = cm.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) {
            Ui.toast(this, "剪贴板为空");
            return;
        }
        CharSequence cs = clip.getItemAt(0).coerceToText(this);
        String r = Backup.restore(cs == null ? "" : cs.toString());
        Ui.toast(this, r);
        render();
    }

    private void pickBackupFile() {
        final List<File> files = Backup.files();
        if (files.isEmpty()) {
            Ui.toast(this, "还没有备份文件：" + Backup.dir().getAbsolutePath());
            return;
        }
        String[] names = new String[files.size()];
        for (int i = 0; i < files.size(); i++) names[i] = files.get(i).getName();
        new AlertDialog.Builder(this)
                .setTitle("选择备份")
                .setItems(names, (d, i) -> {
                    String text = Backup.read(files.get(i));
                    String r = Backup.restore(text);
                    Ui.toast(this, r);
                    render();
                }).show();
    }
}
