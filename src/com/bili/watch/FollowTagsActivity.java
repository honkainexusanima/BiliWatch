package com.bili.watch;

import android.app.Activity;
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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 关注分组管理：看人数、进组看成员、改名、删除、新建，
 * 以及批量编辑（多选几个组一次性合并到某个组或直接删掉）。
 * 内置分组（默认分组 0 / 特别关注 -10）只允许查看，不允许改名删除。
 */
public class FollowTagsActivity extends Activity {
    private LinearLayout list;
    private TextView bar;
    private final Map<Long, View> picked = new LinkedHashMap<>();
    private boolean batch = false;
    private List<Models.Item> tags = new ArrayList<>();

    public static Intent intent(Context c) {
        return new Intent(c, FollowTagsActivity.class);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
        reload();
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        page.addView(Ui.topBar(this, "关注分组", v -> finish(), null));

        LinearLayout ops = Ui.row(this);
        ops.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 3));
        bar = Ui.text(this, "载入中…", 8, Ui.SUB);
        ops.addView(bar, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView add = Ui.chip(this, "新建");
        add.setOnClickListener(v -> newTag());
        ops.addView(add);
        TextView edit = Ui.chip(this, "批量");
        edit.setOnClickListener(v -> {
            batch = !batch;
            picked.clear();
            render();
        });
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        elp.leftMargin = Ui.dp(this, 4);
        ops.addView(edit, elp);
        page.addView(ops);

        ScrollView sc = Ui.scrollView(this);
        sc.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, 0, 0, Ui.dp(this, 12));
        sc.addView(list);
        page.addView(sc, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void reload() {
        bar.setText("载入中…");
        Ui.bg(() -> {
            List<Models.Item> got = null;
            String err = null;
            try {
                got = BiliApi.followTags();
            } catch (Throwable t) {
                err = Ui.msg(t, "取分组失败");
            }
            final List<Models.Item> g = got;
            final String e = err;
            Ui.ui(() -> {
                if (e != null) {
                    bar.setText(e);
                    return;
                }
                tags = g == null ? new ArrayList<>() : g;
                render();
            });
        });
    }

    private void render() {
        list.removeAllViews();
        picked.clear();
        bar.setText(batch ? "点分组多选，再在底部操作" : tags.size() + " 个分组 · 点进组看成员");

        for (Models.Item t : tags) {
            list.addView(row(t), Cards.fullWidth(this, 4));
        }

        if (batch) {
            LinearLayout bottom = Ui.row(this);
            bottom.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
            TextView merge = Ui.accentButton(this, "合并到…");
            merge.setOnClickListener(v -> mergeTo());
            bottom.addView(merge, Ui.lp(0, Ui.dp(this, 34), 1));
            TextView del = Ui.chip(this, "删除");
            del.setOnClickListener(v -> batchDelete());
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    Ui.dp(this, 56), Ui.dp(this, 34));
            dlp.leftMargin = Ui.dp(this, 6);
            bottom.addView(del, dlp);
            list.addView(bottom, Cards.fullWidth(this, 6));
        }
    }

    private View row(final Models.Item t) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 9), Ui.dp(this, 7), Ui.dp(this, 7), Ui.dp(this, 7));
        card.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout info = Ui.col(this);
        TextView name = Ui.bold(this, t.title, 10.5f, Ui.TEXT);
        info.addView(name);
        TextView sub = Ui.text(this, t.sub + (t.id <= 0 ? " · 内置组" : ""), 8, Ui.SUB);
        info.addView(sub);
        card.addView(info, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView go = Ui.chip(this, batch ? "选" : "成员");
        card.addView(go);

        card.setOnClickListener(v -> {
            if (batch) {
                if (t.id == 0) {
                    Ui.toast(this, "默认分组不能参与批量操作");
                    return;
                }
                if (picked.containsKey(t.id)) {
                    picked.remove(t.id);
                    card.setBackground(Ui.glass(this, 14));
                } else {
                    picked.put(t.id, card);
                    card.setBackground(Ui.stroke(0x22FB7299, Ui.ACCENT, 14, this));
                }
                bar.setText("已选 " + picked.size() + " 个分组");
                return;
            }
            openMembers(t);
        });
        Ui.longPress(card, x -> {
            if (!batch) tagMenu(t);
            return true;
        });
        return card;
    }

    private void openMembers(Models.Item t) {
        long me = Prefs.getLong("active_mid", 0);
        startActivity(FeedActivity.intent(this, "follow", t.title, me, String.valueOf(t.id)));
    }

    private void tagMenu(final Models.Item t) {
        final boolean builtin = t.id <= 0;
        List<String> names = new ArrayList<>();
        names.add("查看成员");
        if (!builtin) {
            names.add("重命名");
            names.add("删除分组");
            names.add("复制组名");
        }
        Sheet.list(this, t.title, names.toArray(new String[0]), -1, i -> {
            if (i == 0) {
                openMembers(t);
                return;
            }
            if (builtin) return;
            switch (i) {
                case 1:
                    renameTag(t);
                    break;
                case 2:
                    Sheet.confirm(this, "删除分组", "「" + t.title + "」里的人会退回默认分组，关注关系不变",
                            "删除", () -> Ui.bg(() -> {
                                try {
                                    BiliApi.deleteTag(t.id);
                                    Ui.ui(() -> {
                                        Ui.toast(this, "已删除");
                                        reload();
                                    });
                                } catch (Throwable e) {
                                    Ui.ui(() -> Ui.toast(this, "删除失败：" + e.getMessage()));
                                }
                            }));
                    break;
                default:
                    Ui.copyToClipboard(this, t.title);
                    break;
            }
        });
    }

    private void newTag() {
        final EditText et = Sheet.fieldEditable(this, "");
        Sheet.confirmView(this, "新建分组", et, "创建", () -> {
            final String n = clean(et);
            if (n == null) return;
            Ui.bg(() -> {
                try {
                    BiliApi.createTag(n);
                    Ui.ui(() -> {
                        Ui.toast(this, "已建分组「" + n + "」");
                        reload();
                    });
                } catch (Throwable t) {
                    Ui.ui(() -> Ui.toast(this, "创建失败：" + t.getMessage()));
                }
            });
        });
    }

    private void renameTag(final Models.Item t) {
        final EditText et = Sheet.fieldEditable(this, t.title);
        Sheet.confirmView(this, "重命名分组", et, "保存", () -> {
            final String n = clean(et);
            if (n == null) return;
            Ui.bg(() -> {
                try {
                    BiliApi.renameTag(t.id, n);
                    Ui.ui(() -> {
                        Ui.toast(this, "已改名为「" + n + "」");
                        reload();
                    });
                } catch (Throwable e) {
                    Ui.ui(() -> Ui.toast(this, "改名失败：" + e.getMessage()));
                }
            });
        });
    }

    /** 组名非空且不超过 12 字，返回修剪后的名字，不合法时返回 null 并提示。 */
    private String clean(EditText et) {
        String s = et.getText().toString().trim();
        if (s.isEmpty()) {
            Ui.toast(this, "名字不能为空");
            return null;
        }
        return s.length() > 12 ? s.substring(0, 12) : s;
    }

    private List<Models.Item> pickedTags() {
        List<Models.Item> out = new ArrayList<>();
        for (Models.Item t : tags) if (picked.containsKey(t.id)) out.add(t);
        return out;
    }

    /** 把选中的几个组合并进一个目标组：成员搬过去，再删掉源组。 */
    private void mergeTo() {
        final List<Models.Item> src = pickedTags();
        if (src.isEmpty()) {
            Ui.toast(this, "先选几个分组");
            return;
        }
        final List<Models.Item> targets = new ArrayList<>();
        for (Models.Item t : tags) if (!picked.containsKey(t.id)) targets.add(t);
        if (targets.isEmpty()) {
            Ui.toast(this, "没有可以作为目标的其它分组");
            return;
        }
        final String[] names = new String[targets.size()];
        for (int i = 0; i < targets.size(); i++) names[i] = targets.get(i).title;
        Sheet.list(this, "合并到哪个分组", names, -1, i -> {
            final Models.Item dst = targets.get(i);
            Sheet.confirm(this, "合并分组",
                    "把 " + src.size() + " 个组的成员搬到「" + dst.title + "」，然后删掉这些空组",
                    "合并", () -> runMerge(src, dst));
        });
    }

    private void runMerge(final List<Models.Item> src, final Models.Item dst) {
        final Progress.Ticket tk = Progress.begin(this, "合并关注分组");
        Ui.bg(() -> {
            int moved = 0;
            int groups = 0;
            for (Models.Item t : src) {
                if (t.id == dst.id) continue;
                try {
                    // 拉完整组成员再整体搬，避免只搬第一页
                    for (int pn = 1; pn <= 40; pn++) {
                        List<Models.Item> page = BiliApi.tagMembers(t.id, pn);
                        if (page.isEmpty()) break;
                        List<Long> mids = new ArrayList<>();
                        for (Models.Item u : page) mids.add(u.id);
                        moved += BiliApi.addToTag(mids, dst.id);
                        tk.update("搬「" + t.title + "」→「" + dst.title + "」" + moved + " 人", -1);
                        if (page.size() < 20) break;
                    }
                    BiliApi.deleteTag(t.id);
                    groups++;
                } catch (Throwable ignored) {
                }
            }
            final int m = moved;
            final int gname = groups;
            tk.done("合并完成：" + gname + " 个组，" + m + " 人");
            Ui.ui(() -> {
                Ui.toast(this, "合并完成：" + gname + " 个组，" + m + " 人");
                batch = false;
                reload();
            });
        });
    }

    private void batchDelete() {
        final List<Models.Item> src = pickedTags();
        if (src.isEmpty()) {
            Ui.toast(this, "先选几个分组");
            return;
        }
        Sheet.confirm(this, "删除 " + src.size() + " 个分组",
                "组里的关注会退回默认分组，关注关系不变", "删除", () -> {
                    final Progress.Ticket tk = Progress.begin(this, "删除关注分组");
                    Ui.bg(() -> {
                        int ok = 0;
                        for (Models.Item t : src) {
                            try {
                                BiliApi.deleteTag(t.id);
                                ok++;
                                tk.update("已删 " + ok + "/" + src.size(), ok * 100 / src.size());
                            } catch (Throwable ignored) {
                            }
                        }
                        final int n = ok;
                        tk.done("已删除 " + n + " 个分组");
                        Ui.ui(() -> {
                            Ui.toast(this, "已删除 " + n + " 个");
                            batch = false;
                            reload();
                        });
                    });
                });
    }
}
