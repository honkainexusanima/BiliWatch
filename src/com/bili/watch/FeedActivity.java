package com.bili.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 通用二级列表页，覆盖可以点进去的各类二级页：
 * 热门 / 入站必刷 / 直播 / 历史 / 稍后再看 / 关注 / UP主投稿 / 收藏夹 / 追番 / 消息 / 私信。
 * 数据来源全部走 BiliApi，翻页用底部"加载更多"。
 */
public class FeedActivity extends Activity {
    /** 这些模式接口一次给全量，没有翻页，"加载更多"点了会重复，直接藏起来。 */
    private static final java.util.HashSet<String> NO_PAGE = new java.util.HashSet<>(java.util.Arrays.asList(
            "sessions", "history", "watchlater", "favfolders", "followtags"));
    public static final String EXTRA_MODE = "mode";
    public static final String EXTRA_TITLE = "title";
    public static final String EXTRA_ID = "id";
    public static final String EXTRA_KIND = "kind";
    private static final String EXTRA_KW = "kw";

    private String mode = "popular";
    private String title = "";
    private long id = 0;
    private String kind = "";
    /** 收藏夹页的搜索词，服务端过滤。 */
    private String keyword = "";
    private String favOrder = "mtime";
    private boolean onlyUnfinished;

    private LinearLayout list;
    private ScrollView scroll;
    private TextView more;
    private int page = 1;
    private boolean loading = false;
    private final java.util.List<Models.Video> videos = new java.util.ArrayList<>();
    private boolean end = false;
    /** 消息类接口是游标分页，记一下下一页游标。 */
    private long msgId = 0;
    private long msgTime = 0;
    private boolean msgEnd = true;
    /** 收藏夹批量管理：进入管理态后点卡片勾选，顶部改成 移入/删除/退出。 */
    private boolean managing = false;
    private String localKw = "";
    /** 关注列表批量管理：勾选后一次取关。 */
    private boolean followManaging = false;
    private final java.util.Map<Long, View> followPicked = new java.util.HashMap<>();
    /** 最近一次加载的完整条目，导出用户时用。 */
    private List<Object> currentItems = new java.util.ArrayList<>();
    private String lastDay = "";
    private final java.util.Map<Long, View> pickedViews = new java.util.HashMap<>();
    private TextView pickInfo;

    public static Intent intent(Context c, String mode, String title, long id, String kind) {
        Intent i = new Intent(c, FeedActivity.class);
        i.putExtra(EXTRA_MODE, mode);
        i.putExtra(EXTRA_TITLE, title);
        i.putExtra(EXTRA_ID, id);
        i.putExtra(EXTRA_KIND, kind);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        mode = getIntent().getStringExtra(EXTRA_MODE);
        title = getIntent().getStringExtra(EXTRA_TITLE);
        id = getIntent().getLongExtra(EXTRA_ID, 0);
        kind = getIntent().getStringExtra(EXTRA_KIND);
        keyword = getIntent().getStringExtra(EXTRA_KW);
        if (keyword == null) keyword = "";
        if (mode == null) mode = "popular";
        if (title == null || title.isEmpty()) title = titleOf(mode);
        Ui.applyMetrics(this);
        setContentView(build());
        load(1);
    }

    /** 历史/稍后再看的「只看没看完」开关。 */
    private TextView unfinishedChip() {
        TextView c = Ui.chip(this, onlyUnfinished ? "只看没看完" : "全部显示");
        c.setOnClickListener(v -> {
            onlyUnfinished = !onlyUnfinished;
            c.setText(onlyUnfinished ? "只看没看完" : "全部显示");
            reload();
        });
        return c;
    }

    private String favOrderName() {
        return "view".equals(favOrder) ? "播放最多" : ("pubtime".equals(favOrder) ? "最晚投稿" : "最新收藏");
    }

    private String titleOf(String m) {
        switch (m) {
            case "popular": return "热门";
            case "fans": return "粉丝";
            case "precious": return "入站必刷";
            case "history": return "历史记录";
            case "watchlater": return "稍后再看";
            case "follow": return "我的关注";
            case "followtags": return "关注分组";
            case "up": return "UP主投稿";
            case "fav": return "收藏夹";
            case "favfolders": return "收藏夹";
            case "bangumi": return kind.equals("2") ? "追剧" : "追番";
            case "msg": return "消息";
            case "sessions": return "私信";
            default: return "列表";
        }
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        body.addView(Ui.topBar(this, title, v -> finish(), null));
        if ("followtags".equals(mode)) {
            LinearLayout tagBar = Ui.row(this);
            tagBar.setPadding(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), 0);
            TextView tip = Ui.text(this, "长按分组改名/删除", 8, Ui.SUB);
            tagBar.addView(tip, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            TextView add = Ui.chip(this, "新建");
            add.setOnClickListener(v -> newTag());
            tagBar.addView(add);
            body.addView(tagBar);
        }
        if ("fav".equals(mode)) {
            LinearLayout bar = Ui.row(this);
            bar.setPadding(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), 0);
            final android.widget.EditText ed = new android.widget.EditText(this);
            ed.setHint("夹内搜标题关键词");
            ed.setSingleLine(true);
            ed.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.sp(this, 10));
            ed.setTextColor(Ui.TEXT);
            ed.setHintTextColor(Ui.SUB);
            ed.setBackground(null);
            ed.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
            ed.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
            ed.setOnEditorActionListener((v, a, e) -> {
                String kw = ed.getText().toString().trim();
                if (kw.equals(keyword)) return true;
                Intent again = intent(this, mode, title, id, kind);
                again.putExtra(EXTRA_KW, kw);
                finish();
                startActivity(again);
                return true;
            });
            if (!keyword.isEmpty()) ed.setText(keyword);
            bar.addView(ed, Ui.lp(0, Ui.dp(this, 28), 1));
            View go = Ui.iconChip(this, "search");
            go.setOnClickListener(v -> {
                String kw = ed.getText().toString().trim();
                if (kw.equals(keyword)) return;
                Intent again = intent(this, mode, title, id, kind);
                again.putExtra(EXTRA_KW, kw);
                finish();
                startActivity(again);
            });
            bar.addView(go);
            if (!keyword.isEmpty()) {
                TextView clr = Ui.chip(this, "清除");
                clr.setOnClickListener(v -> {
                    Intent again = intent(this, mode, title, id, kind);
                    finish();
                    startActivity(again);
                });
                bar.addView(clr);
            }
            body.addView(bar);
        }
        if ("watchlater".equals(mode)) {
            LinearLayout wlBar = Ui.row(this);
            wlBar.setPadding(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), 0);
            TextView tip = Ui.text(this, "长按可移出单条", 8, Ui.SUB);
            wlBar.addView(tip, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            wlBar.addView(unfinishedChip());
            TextView all = Ui.chip(this, "播放全部");
            all.setOnClickListener(v -> {
                if (videos.isEmpty()) {
                    Ui.toast(this, "列表还是空的");
                    return;
                }
                playAll();
            });
            wlBar.addView(all);
            TextView exp = Ui.chip(this, "导出");
            exp.setOnClickListener(v -> exportList());
            wlBar.addView(exp);
            TextView find = Ui.chip(this, "搜索");
            find.setText("搜");
            find.setOnClickListener(v -> searchHere());
            wlBar.addView(find);
            TextView clr = Ui.chip(this, "清空");
            clr.setOnClickListener(v -> Sheet.confirm(this, "清空稍后再看", "全移出，不影响收藏", "清空", () -> {
                Ui.bg(() -> {
                    try {
                        BiliApi.clearWatchLater();
                        Ui.ui(() -> {
                            Ui.toast(this, "已清空");
                            recreate();
                        });
                    } catch (Throwable t) {
                        Ui.ui(() -> Ui.toast(this, "清空失败：" + t.getMessage()));
                    }
                });
            }));
            wlBar.addView(clr);
            body.addView(wlBar);
        }
        if ("history".equals(mode)) {
            LinearLayout hb = Ui.row(this);
            hb.setPadding(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), 0);
            TextView tip = Ui.text(this, localKw.isEmpty() ? "长按可删单条" : "筛选：" + localKw, 8, Ui.SUB);
            hb.addView(tip, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            TextView find = Ui.chip(this, "搜索");
            find.setOnClickListener(v -> searchHere());
            hb.addView(find);
            TextView exp = Ui.chip(this, "导出");
            exp.setOnClickListener(v -> exportList());
            hb.addView(exp);
            TextView clr = Ui.chip(this, "清空");
            clr.setOnClickListener(v -> Sheet.confirm(this, "清空观看历史",
                    "全部记录都会从账号里删掉，不可恢复", "清空", () -> {
                        Ui.bg(() -> {
                            try {
                                BiliApi.clearHistory();
                                Ui.ui(() -> {
                                    Ui.toast(this, "历史已清空");
                                    reload();
                                });
                            } catch (Throwable t) {
                                Ui.ui(() -> Ui.toast(this, "清空失败：" + t.getMessage()));
                            }
                        });
                    }));
            hb.addView(clr);
            body.addView(hb);
        }
        if ("follow".equals(mode) || "fans".equals(mode)) {
            LinearLayout ub = Ui.row(this);
            ub.setPadding(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), 0);
            TextView tip = Ui.text(this, localKw.isEmpty()
                    ? ("follow".equals(mode) ? "长按分组/操作" : "长按可复制或进空间")
                    : "筛选：" + localKw, 8, Ui.SUB);
            ub.addView(tip, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            TextView find = Ui.chip(this, "搜索");
            find.setOnClickListener(v -> searchHere());
            ub.addView(find);
            if ("follow".equals(mode)) {
                if (followManaging) {
                    TextView cnt = Ui.chip(this, "已选 " + followPicked.size());
                    ub.addView(cnt);
                    TextView off = Ui.chip(this, "取关");
                    off.setOnClickListener(v -> bulkUnfollow());
                    ub.addView(off);
                    TextView mv = Ui.chip(this, "移组");
                    mv.setOnClickListener(v -> bulkMoveTag());
                    ub.addView(mv);
                    final long curTag = tagOf(kind);
                    if (curTag > 0) {
                        TextView rm = Ui.chip(this, "移出");
                        rm.setOnClickListener(v -> bulkLeaveTag(curTag));
                        ub.addView(rm);
                    }
                    TextView quit = Ui.chip(this, "退出");
                    quit.setOnClickListener(v -> {
                        followManaging = false;
                        followPicked.clear();
                        reload();
                    });
                    ub.addView(quit);
                } else {
                    TextView manage = Ui.chip(this, "管理");
                    manage.setOnClickListener(v -> {
                        followManaging = true;
                        followPicked.clear();
                        reload();
                    });
                    ub.addView(manage);
                }
            }
            TextView exp = Ui.chip(this, "导出");
            exp.setOnClickListener(v -> exportUsers());
            ub.addView(exp);
            body.addView(ub);
        }
        if ("fav".equals(mode)) {
            LinearLayout fb = Ui.row(this);
            fb.setPadding(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), 0);
            if (managing) {
                pickInfo = Ui.text(this, pickText(), 8, Ui.SUB);
                fb.addView(pickInfo, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                TextView mv = Ui.chip(this, "移入");
                mv.setOnClickListener(v -> bulkMove());
                fb.addView(mv);
                TextView del = Ui.chip(this, "删除");
                del.setOnClickListener(v -> bulkDelete());
                fb.addView(del);
                TextView done = Ui.chip(this, "退出");
                done.setOnClickListener(v -> {
                    managing = false;
                    pickedViews.clear();
                    reload();
                });
                fb.addView(done);
                body.addView(fb);
            } else {
            TextView tip = Ui.text(this, "长按取消收藏", 8, Ui.SUB);
            fb.addView(tip, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            TextView order = Ui.chip(this, favOrderName());
            order.setOnClickListener(v -> Sheet.list(this, "收藏夹排序",
                    new String[]{"最新收藏", "播放最多", "最晚投稿"}, -1, w -> {
                        favOrder = w == 0 ? "mtime" : (w == 1 ? "view" : "pubtime");
                        reload();
                    }));
            fb.addView(order);
            TextView playAll = Ui.chip(this, "播放全部");
            playAll.setOnClickListener(v -> {
                if (videos.isEmpty()) {
                    Ui.toast(this, "列表还是空的");
                    return;
                }
                playAll();
            });
            fb.addView(playAll);
            TextView mg = Ui.chip(this, "管理");
            mg.setOnClickListener(v -> {
                managing = true;
                pickedViews.clear();
                reload();
            });
            fb.addView(mg);
            body.addView(fb);
            }
        }
        if ("favfolders".equals(mode)) {
            LinearLayout favBar = Ui.row(this);
            favBar.setPadding(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), 0);
            TextView tip = Ui.text(this, "长按可删除", 8, Ui.SUB);
            favBar.addView(tip, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            TextView add = Ui.chip(this, "新建");
            add.setOnClickListener(v -> {
                android.widget.EditText et = (android.widget.EditText) Sheet.field(this, "新收藏夹名（≤20 字）");
                LinearLayout wrap = Ui.col(this);
                wrap.addView(et, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));
                Sheet.confirmView(this, "新建收藏夹", wrap, "创建", () -> {
                    String name = et.getText().toString().trim();
                    if (name.isEmpty()) {
                        Ui.toast(this, "名称不能为空");
                        return;
                    }
                    Ui.bg(() -> {
                        try {
                            long fid = BiliApi.addFavFolder(name.length() > 20 ? name.substring(0, 20) : name);
                            Ui.ui(() -> {
                                if (fid > 0) {
                                    Ui.toast(this, "已创建");
                                    recreate();
                                } else {
                                    Ui.toast(this, "创建失败");
                                }
                            });
                        } catch (Throwable t) {
                            Ui.ui(() -> Ui.toast(this, "创建失败：" + t.getMessage()));
                        }
                    });
                });
            });
            favBar.addView(add);
            body.addView(favBar);
        }
        if ("up".equals(mode)) {
            LinearLayout upBar = Ui.row(this);
            upBar.setPadding(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), 0);
            String[] labels = {"最新", "最热", "收藏多"};
            String[] orders = {"pubdate", "click", "stow"};
            String cur = kind == null || kind.isEmpty() ? "pubdate" : kind;
            for (int i = 0; i < labels.length; i++) {
                final String ord = orders[i];
                TextView c = Ui.pill(this, labels[i], ord.equals(cur));
                c.setOnClickListener(v -> {
                    if (ord.equals(kind)) return;
                    kind = ord;
                    videos.clear();
                    page = 1;
                    end = false;
                    loading = false;
                    reload();
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 24));
                lp.rightMargin = Ui.dp(this, 5);
                upBar.addView(c, lp);
            }
            body.addView(upBar);
        }
        if ("history".equals(mode)) {
            LinearLayout histBar = Ui.row(this);
            histBar.setPadding(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), 0);
            TextView tip = Ui.text(this, "长按条目可单删", 8, Ui.SUB);
            histBar.addView(tip, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            histBar.addView(unfinishedChip());
            TextView clr = Ui.chip(this, "清空");
            clr.setOnClickListener(v -> Sheet.confirm(this, "清空观看历史", "服务端记录会全删", "清空", () -> {
                Ui.bg(() -> {
                    try {
                        BiliApi.clearHistory();
                        Ui.ui(() -> {
                            Ui.toast(this, "历史已清空");
                            recreate();
                        });
                    } catch (Throwable t) {
                        Ui.ui(() -> Ui.toast(this, "清空失败：" + t.getMessage()));
                    }
                });
            }));
            histBar.addView(clr);
            body.addView(histBar);
        }
        scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 22));
        scroll.addView(list, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        body.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        more = Ui.pill(this, "加载更多", false);
        more.setOnClickListener(v -> load(page + 1));
        if (NO_PAGE.contains(mode)) more.setVisibility(View.GONE);
        body.addView(more, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 28)));
        root.addView(body, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void load(int p) {
        if (loading || end) return;
        loading = true;
        more.setText(Lang.t("加载中…"));
        final int target = p;
        Ui.bg(() -> {
            List<Object> got = new ArrayList<>();
            String err = null;
            try {
                switch (mode) {
                    case "popular": got.addAll(BiliApi.popular(target)); break;
                    case "fans": got.addAll(BiliApi.fans(id, target)); break;
                    case "precious": got.addAll(BiliApi.precious(target)); break;
                    case "history": got.addAll(BiliApi.history()); break;
                    case "watchlater": got.addAll(BiliApi.watchLater()); break;
                    case "follow": {
                        if (kind == null || kind.isEmpty()) {
                            got.addAll(BiliApi.followings(id, target, 0));
                        } else {
                            long tag = 0;
                            try {
                                tag = Long.parseLong(kind);
                            } catch (Throwable ignored) {
                            }
                            got.addAll(BiliApi.tagMembers(tag, target));
                        }
                        break;
                    }
                    case "followtags": got.addAll(BiliApi.followTags()); break;
                    case "up": got.addAll(BiliApi.userVideos(id, target,
                            kind == null || kind.isEmpty() ? "pubdate" : kind)); break;
                    case "fav": got.addAll(BiliApi.favoriteVideos(id, target, keyword, favOrder)); break;
                    case "favfolders": got.addAll(BiliApi.favoriteFolders(id)); break;
                    case "bangumi": got.addAll(BiliApi.bangumi(id, "2".equals(kind) ? 2 : 1, target)); break;
                    case "msg": {
                        if (target == 1) {
                            msgId = 0;
                            msgTime = 0;
                        }
                        BiliApi.MsgPage mp = BiliApi.msgFeed(kind, msgId, msgTime);
                        got.addAll(mp.items);
                        msgId = mp.id;
                        msgTime = mp.time;
                        msgEnd = mp.end;
                        break;
                    }
                    case "sessions": got.addAll(BiliApi.sessions()); break;
                    default: break;
                }
            } catch (Throwable t) {
                err = Ui.msg(t, "加载失败");
            }
            if (!localKw.isEmpty()) {
                String low = localKw.toLowerCase(java.util.Locale.ROOT);
                java.util.Iterator<Object> it = got.iterator();
                while (it.hasNext()) {
                    Object o = it.next();
                    String hay = null;
                    if (o instanceof Models.Video) hay = ((Models.Video) o).title;
                    else if (o instanceof Models.Item) hay = ((Models.Item) o).title;
                    if (hay != null && hay.toLowerCase(java.util.Locale.ROOT).contains(low)) continue;
                    it.remove();
                }
            }
            if (onlyUnfinished) {
                java.util.Iterator<Object> it = got.iterator();
                while (it.hasNext()) {
                    Object o = it.next();
                    if (!(o instanceof Models.Video)) continue;
                    Models.Video v = (Models.Video) o;
                    if (v.playProgress < 0
                            || (v.duration > 0 && v.playProgress >= v.duration - 5)) it.remove();
                }
            }
            final List<Object> items = got;
            final String error = err;
            Ui.ui(() -> {
                loading = false;
                if (error != null && items.isEmpty()) {
                    if (list.getChildCount() == 0) list.addView(Cards.empty(this, error));
                    more.setText(Lang.t("重试"));
                    Ui.toast(this, error);
                    return;
                }
                page = target;
                if ("msg".equals(mode) && msgEnd) end = true;
                if (items.isEmpty()) {
                    if (list.getChildCount() == 0) list.addView(Cards.empty(this, "这里还没有内容"));
                    end = true;
                    more.setText(Lang.t("没有更多了"));
                    return;
                }
                if (target == 1) currentItems = new java.util.ArrayList<>(items);
                boolean appended = list.getChildCount() > 0 && target > 1;
                for (Object o : items) {
                    if (o instanceof Models.Video) {
                        Models.Video v = (Models.Video) o;
                        videos.add(v);
                                        final View[] holder = new View[1];
                        View card = Cards.video(this, v, x -> {
                            if (managing) {
                                togglePick(v, holder[0]);
                            } else {
                                openVideo(v);
                            }
                        });
                        holder[0] = card;
                        if ("watchlater".equals(mode)) Ui.longPress(card, x -> {
                            Sheet.list(this, "稍后再看", new String[]{"移出列表"}, 0, yes -> {
                                Ui.bg(() -> {
                                    try {
                                        BiliApi.delWatchLater(v.aid);
                                        Ui.ui(() -> {
                                            list.removeView(card);
                                            Ui.toast(this, "已移出");
                                        });
                                    } catch (Throwable t) {
                                        Ui.ui(() -> Ui.toast(this, "移出失败：" + t.getMessage()));
                                    }
                                });
                            });
                            return true;
                        });
                        if ("fav".equals(mode)) Ui.longPress(card, x -> {
                            if (managing) return false;
                            Sheet.list(this, "收藏夹操作", new String[]{"取消收藏", "移入其他收藏夹"}, 0, which -> {
                                if (which == 0) {
                                    Sheet.confirm(this, "取消收藏", "「" + Ui.ellipsis(v.title, 18) + "」将移出收藏夹", "移除", () -> {
                                        Ui.bg(() -> {
                                            try {
                                                BiliApi.favDeal(v.aid, 0, id);
                                                Ui.ui(() -> {
                                                    list.removeView(card);
                                                    Ui.toast(this, "已取消收藏");
                                                });
                                            } catch (Throwable t) {
                                                Ui.ui(() -> Ui.toast(this, "取消失败：" + t.getMessage()));
                                            }
                                        });
                                    });
                                } else {
                                    moveOne(v, card);
                                }
                            });
                            return true;
                        });
                        if ("history".equals(mode)) Ui.longPress(card, x -> {
                            Sheet.list(this, "删除这条记录", new String[]{"从观看历史中移除"}, 0, yes -> {
                                Ui.bg(() -> {
                                    try {
                                        BiliApi.delHistory(v.aid);
                                        Ui.ui(() -> list.removeView(card));
                                    } catch (Throwable t) {
                                        Ui.ui(() -> Ui.toast(this, "删除失败：" + t.getMessage()));
                                    }
                                });
                            });
                            return true;
                        });
                        if (!managing && !"watchlater".equals(mode) && !"fav".equals(mode)
                                && !"history".equals(mode)) {
                            Ui.longPress(card, x -> {
                                quickMenu(v, card);
                                return true;
                            });
                        }
                        if ("history".equals(mode)) {
                            String bucket = dayBucket(v.pubdate);
                            if (!bucket.equals(lastDay)) {
                                lastDay = bucket;
                                list.addView(Cards.section(this, bucket));
                            }
                        }
                        list.addView(card, Cards.fullWidth(this, 5));
                    } else if (o instanceof Models.Item) {
                        final Models.Item raw = (Models.Item) o;
                        View itemRow = row(raw);
                        if ("followtags".equals(mode)) {
                            final View tr = itemRow;
                            Ui.longPress(itemRow, x -> {
                                tagActions(raw);
                                return true;
                            });
                        }
                        if ("follow".equals(mode)) {
                            Ui.longPress(itemRow, x -> {
                                if (followManaging) {
                                    toggleFollowPick(raw, itemRow);
                                } else {
                                    pickGroup(raw);
                                }
                                return true;
                            });
                            if (followManaging) {
                                itemRow.setOnClickListener(x -> {
                                    toggleFollowPick(raw, itemRow);
                                });
                                if (followPicked.containsKey(raw.id)) {
                                    itemRow.setBackground(Ui.stroke(0x22FB7299,
                                            Ui.ACCENT, 14, this));
                                }
                            }
                        }
                        if ("fans".equals(mode)) {
                            final Models.Item fan = raw;
                            Ui.longPress(itemRow, x -> {
                                Sheet.list(this, Ui.ellipsis(fan.title, 14),
                                        new String[]{"复制昵称", "复制 UID", "打开 TA 的空间"}, -1, w -> {
                                            if (w == 0) Ui.copyToClipboard(this, fan.title);
                                            else if (w == 1) Ui.copyToClipboard(this, String.valueOf(fan.id));
                                            else startActivity(SpaceActivity.intent(this, fan.id, fan.title));
                                        });
                                return true;
                            });
                        }
                        if ("favfolders".equals(mode)) {
                            final Models.Item fi = (Models.Item) o;
                            final View fr = itemRow;
                            Ui.longPress(itemRow, x -> {
                                final String[] acts = {"删除该收藏夹", "打开收藏夹"};
                                Sheet.list(this, fi.title, acts, 0, which -> {
                                    if (which == 1) {
                                        startActivity(intent(this, "fav", fi.title, fi.id, ""));
                                        return;
                                    }
                                    Sheet.confirm(this, "删除收藏夹", "「" + fi.title + "」只从列表移除，不删视频", "删除", () -> {
                                        Ui.bg(() -> {
                                            try {
                                                BiliApi.delFavFolder(fi.id);
                                                Ui.ui(() -> {
                                                    list.removeView(fr);
                                                    Ui.toast(this, "已删除收藏夹");
                                                });
                                            } catch (Throwable t) {
                                                Ui.ui(() -> Ui.toast(this, "删除失败：" + t.getMessage()));
                                            }
                                        });
                                    });
                                });
                                return true;
                            });
                        }
                        if ("sessions".equals(mode)) {
                            final Models.Item si = (Models.Item) o;
                            final View sr = itemRow;
                            Ui.longPress(itemRow, x -> {
                                Sheet.confirm(this, "删除会话", "「" + (si.title == null || si.title.isEmpty() ? ("UID " + si.id) : si.title)
                                        + "」入口移除，聊天记录保留", "删除", () -> {
                                    Ui.bg(() -> {
                                        try {
                                            BiliApi.delSession(si.id, si.extra);
                                            Ui.ui(() -> {
                                                list.removeView(sr);
                                                Ui.toast(this, "会话已删除");
                                            });
                                        } catch (Throwable t) {
                                            Ui.ui(() -> Ui.toast(this, "删除失败：" + t.getMessage()));
                                        }
                                    });
                                });
                                return true;
                            });
                        }
                        if ("bangumi".equals(mode)) {
                            final Models.Item bi = (Models.Item) o;
                            Ui.longPress(itemRow, x -> {
                                Sheet.list(this, "追番管理", new String[]{"取消追番/追剧"}, 0, yes -> {
                                    Ui.bg(() -> {
                                        try {
                                            BiliApi.followBangumi(bi.id, false);
                                            Ui.ui(() -> {
                                                list.removeView(itemRow);
                                                Ui.toast(this, "已取消追番");
                                            });
                                        } catch (Throwable t) {
                                            Ui.ui(() -> Ui.toast(this, "取消失败：" + t.getMessage()));
                                        }
                                    });
                                });
                                return true;
                            });
                        }
                        list.addView(itemRow, Cards.fullWidth(this, 5));
                    }
                }
                if (appended) scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
                fillMissingUsers(got);
                more.setText(Lang.t("加载更多"));
            });
        });
    }

    private final java.util.Map<Models.Item, TextView> userNameViews = new java.util.HashMap<>();
    private final java.util.Map<Models.Item, ImageView> userFaceViews = new java.util.HashMap<>();

    /** 历史记录按「今天/昨天/本周/更早」分段，便于回看。 */
    private String dayBucket(long ts) {
        if (ts <= 0) return "更早";
        java.util.Calendar a = java.util.Calendar.getInstance();
        a.setTimeInMillis(ts * 1000L);
        a.set(java.util.Calendar.HOUR_OF_DAY, 0);
        a.set(java.util.Calendar.MINUTE, 0);
        a.set(java.util.Calendar.SECOND, 0);
        a.set(java.util.Calendar.MILLISECOND, 0);
        java.util.Calendar b = java.util.Calendar.getInstance();
        b.set(java.util.Calendar.HOUR_OF_DAY, 0);
        b.set(java.util.Calendar.MINUTE, 0);
        b.set(java.util.Calendar.SECOND, 0);
        b.set(java.util.Calendar.MILLISECOND, 0);
        long diff = (b.getTimeInMillis() - a.getTimeInMillis()) / 86400000L;
        if (diff <= 0) return "今天";
        if (diff == 1) return "昨天";
        if (diff <= 7) return "本周";
        return "更早";
    }

    /** 单条移入其他收藏夹。 */
    private void moveOne(Models.Video v, View card) {
        Ui.bg(() -> {
            List<Models.Item> fs = null;
            String err = null;
            try {
                fs = BiliApi.favoriteFolders(midOf());
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final List<Models.Item> folders = fs;
            final String error = err;
            Ui.ui(() -> {
                if (folders == null || folders.isEmpty()) {
                    Ui.toast(this, "没有可移入的夹" + (error == null ? "" : "：" + error));
                    return;
                }
                String[] names = new String[folders.size()];
                for (int i = 0; i < folders.size(); i++) names[i] = folders.get(i).title;
                Sheet.list(this, "移入哪个收藏夹", names, 0, which -> {
                    final long target = folders.get(which).id;
                    if (target == id) {
                        Ui.toast(this, "已在当前夹子");
                        return;
                    }
                    Ui.bg(() -> {
                        try {
                            BiliApi.favDeal(v.aid, target, id);
                            Ui.ui(() -> {
                                list.removeView(card);
                                Ui.toast(this, "已移入「" + Ui.ellipsis(folders.get(which).title, 10) + "」");
                            });
                        } catch (Throwable t) {
                            Ui.ui(() -> Ui.toast(this, "移入失败：" + t.getMessage()));
                        }
                    });
                });
            });
        });
    }

    /** 把当前列表装进播放队列，从第一条开播。 */
    private void playAll() {
        Models.Video first = videos.get(0);
        PlayQueue.items = new java.util.ArrayList<>(videos);
        PlayQueue.index = 0;
        Intent pi = new Intent(this, PlayerActivity.class);
        pi.putExtra("aid", first.aid);
        pi.putExtra("cid", first.cid);
        pi.putExtra("bvid", first.bvid);
        pi.putExtra("title", first.title);
        pi.putExtra("qn", Prefs.qn(this));
        pi.putExtra("queueIndex", 0);
        startActivity(pi);
    }

    private String pickText() {
        return "已选 " + pickedViews.size() + " 项";
    }

    private void togglePick(Models.Video v, View card) {
        if (pickedViews.containsKey(v.aid)) {
            pickedViews.remove(v.aid);
            card.setAlpha(1f);
        } else {
            pickedViews.put(v.aid, card);
            card.setAlpha(0.55f);
        }
        if (pickInfo != null) pickInfo.setText(pickText());
    }

    /** 列表里任意视频的快捷操作：复制/稍后再看/不感兴趣/分享。 */
    private void quickMenu(Models.Video v, View card) {
        String[] items = {"复制标题", "复制 BV 号", "复制链接", "加入稍后再看",
                "不感兴趣", "分享链接", "打开 UP 空间"};
        Sheet.list(this, Ui.ellipsis(v.title, 14), items, -1, w -> {
            switch (w) {
                case 0:
                    Ui.copyToClipboard(this, v.title);
                    Ui.toast(this, "标题已复制");
                    break;
                case 1:
                    Ui.copyToClipboard(this, v.bvid);
                    Ui.toast(this, "BV 号已复制");
                    break;
                case 2:
                    Ui.copyToClipboard(this, "https://www.bilibili.com/video/" + v.bvid);
                    Ui.toast(this, "链接已复制");
                    break;
                case 3:
                    Ui.bg(() -> {
                        try {
                            BiliApi.addWatchLater(v.aid);
                            Ui.ui(() -> Ui.toast(this, "已加入稍后再看"));
                        } catch (Throwable t) {
                            Ui.ui(() -> Ui.toast(this, "加入失败：" + t.getMessage()));
                        }
                    });
                    break;
                case 4:
                    Ui.bg(() -> {
                        try {
                            BiliApi.dislike(v.aid);
                            Ui.ui(() -> {
                                list.removeView(card);
                                videos.remove(v);
                                Ui.toast(this, "已减少此类推荐");
                            });
                        } catch (Throwable t) {
                            Ui.ui(() -> Ui.toast(this, "操作失败：" + t.getMessage()));
                        }
                    });
                    break;
                case 5:
                    try {
                        Intent send = new Intent(Intent.ACTION_SEND);
                        send.setType("text/plain");
                        send.putExtra(Intent.EXTRA_TEXT, v.title + " https://www.bilibili.com/video/" + v.bvid);
                        startActivity(Intent.createChooser(send, "分享视频"));
                    } catch (Throwable t) {
                        Ui.toast(this, "没有能分享的应用");
                    }
                    break;
                default:
                    startActivity(SpaceActivity.intent(this, v.mid, v.owner));
                    break;
            }
        });
    }

    private void toggleFollowPick(Models.Item it, View row) {
        if (followPicked.containsKey(it.id)) {
            followPicked.remove(it.id);
            row.setBackground(Ui.glass(this, 14));
        } else {
            followPicked.put(it.id, row);
            row.setBackground(Ui.stroke(0x22FB7299, Ui.ACCENT, 14, this));
        }
    }

    private void bulkUnfollow() {
        if (followPicked.isEmpty()) {
            Ui.toast(this, "先点几个人再取关");
            return;
        }
        Sheet.confirm(this, "批量取关", "将取消关注选中的 " + followPicked.size() + " 位用户",
                "取关", () -> {
                    java.util.List<Long> ids = new java.util.ArrayList<>(followPicked.keySet());
                    Ui.bg(() -> {
                        int ok = 0;
                        for (long id : ids) {
                            try {
                                Multi.run("follow", () -> BiliApi.modifyRelation(id, false));
                                ok++;
                            } catch (Throwable ignored) {
                            }
                        }
                        final int done = ok;
                        Ui.ui(() -> {
                            Ui.toast(this, "已取关 " + done + " 位");
                            followManaging = false;
                            followPicked.clear();
                            reload();
                        });
                    });
                });
    }

    private static long tagOf(String k) {
        try {
            return k == null || k.isEmpty() ? 0 : Long.parseLong(k);
        } catch (Throwable t) {
            return 0;
        }
    }

    /** 把选中的用户批量加进某个分组（保留原有分组）。 */
    private void bulkMoveTag() {
        if (followPicked.isEmpty()) {
            Ui.toast(this, "先点几个人");
            return;
        }
        final java.util.List<Long> ids = new java.util.ArrayList<>(followPicked.keySet());
        Ui.bg(() -> {
            java.util.List<Models.Item> tags = null;
            String err = null;
            try {
                tags = BiliApi.followTags();
            } catch (Throwable t) {
                err = Ui.msg(t, "取分组失败");
            }
            final java.util.List<Models.Item> ts = tags;
            final String e = err;
            Ui.ui(() -> {
                if (e != null) {
                    Ui.toast(this, e);
                    return;
                }
                java.util.ArrayList<String> names = new java.util.ArrayList<>();
                for (Models.Item t : ts) if (t.id > 0) names.add(t.title);
                if (names.isEmpty()) {
                    Ui.toast(this, "还没有自建分组，先新建一个");
                    return;
                }
                final java.util.List<Models.Item> real = new java.util.ArrayList<>();
                for (Models.Item t : ts) if (t.id > 0) real.add(t);
                Sheet.list(this, "移入哪个分组", names.toArray(new String[0]), -1, i -> {
                    final Models.Item dst = real.get(i);
                    Sheet.confirm(this, "移入「" + dst.title + "」",
                            "把选中的 " + ids.size() + " 人加进这个组，原分组保留", "移入", () -> {
                                final Progress.Ticket tk = Progress.begin(this, "批量移入分组");
                                Ui.bg(() -> {
                                    int ok = BiliApi.addToTag(ids, dst.id);
                                    tk.done("已移入 " + ok + " 人");
                                    Ui.ui(() -> {
                                        Ui.toast(this, "已移入 " + ok + " 人");
                                        followManaging = false;
                                        followPicked.clear();
                                        reload();
                                    });
                                });
                            });
                });
            });
        });
    }

    /** 把选中的用户从当前分组移出（其它分组保留）。 */
    private void bulkLeaveTag(final long tag) {
        if (followPicked.isEmpty()) {
            Ui.toast(this, "先点几个人");
            return;
        }
        final java.util.List<Long> ids = new java.util.ArrayList<>(followPicked.keySet());
        Sheet.confirm(this, "移出当前分组", "把选中的 " + ids.size() + " 人移出本组，其它分组保留",
                "移出", () -> {
                    final Progress.Ticket tk = Progress.begin(this, "批量移出分组");
                    Ui.bg(() -> {
                        int ok = BiliApi.removeFromTag(ids, tag);
                        tk.done("已移出 " + ok + " 人");
                        Ui.ui(() -> {
                            Ui.toast(this, "已移出 " + ok + " 人");
                            followManaging = false;
                            followPicked.clear();
                            reload();
                        });
                    });
                });
    }

    /** 关注/粉丝列表导出成「昵称\tUID\t空间链接」。 */
    private void exportUsers() {
        java.util.List<Models.Item> users = new java.util.ArrayList<>();
        for (Object o : currentItems) if (o instanceof Models.Item && ((Models.Item) o).user) {
            users.add((Models.Item) o);
        }
        if (users.isEmpty()) {
            Ui.toast(this, "列表里还没有用户");
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (Models.Item it : users) {
            sb.append(it.title).append('\t').append(it.id).append('\t')
              .append("https://space.bilibili.com/").append(it.id).append('\n');
        }
        Ui.copyToClipboard(this, sb.toString().trim());
        Ui.toast(this, "已导出 " + users.size() + " 位用户");
    }

    /** 当前列表的标题与链接导出到剪贴板。 */
    private void exportList() {
        if (videos.isEmpty()) {
            Ui.toast(this, "列表还是空的");
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (Models.Video v : videos) {
            sb.append(v.title).append('\t')
              .append("https://www.bilibili.com/video/").append(v.bvid).append('\n');
        }
        Ui.copyToClipboard(this, sb.toString().trim());
        Ui.toast(this, "已导出 " + videos.size() + " 条到剪贴板");
    }

    /** 弹窗输入关键词，只筛当前列表，不发新请求。 */
    private void searchHere() {
        android.widget.EditText ed = (android.widget.EditText) Sheet.field(this, "标题/昵称关键词，留空显示全部");
        ed.setText(localKw);
        Sheet.confirmView(this, "列表内搜索", ed, "筛选", () -> {
            localKw = ed.getText().toString().trim();
            reload();
        });
    }

    private void reload() {
        videos.clear();
        page = 1;
        end = false;
        msgId = 0;
        msgTime = 0;
        msgEnd = true;
        loading = false;
        setContentView(build());
        load(1);
    }

    private void bulkDelete() {
        if (pickedViews.isEmpty()) {
            Ui.toast(this, "先点选视频");
            return;
        }
        final java.util.List<Long> aids = new java.util.ArrayList<>(pickedViews.keySet());
        final long fid = id;
        Sheet.confirm(this, "取消收藏", "已选 " + aids.size() + " 个视频将移出", "移除", () -> {
            Ui.bg(() -> {
                String err = null;
                int ok = 0;
                for (Long aid : aids) {
                    try {
                        BiliApi.favDeal(aid, 0, fid);
                        ok++;
                    } catch (Throwable t) {
                        err = t.getMessage();
                    }
                }
                final int done = ok;
                final String e = err;
                Ui.ui(() -> {
                    if (e == null) Ui.toast(this, "已移除 " + done + " 个");
                    else Ui.toast(this, "完成 " + done + " 个，" + e);
                    managing = false;
                    pickedViews.clear();
                    reload();
                });
            });
        });
    }

    private void bulkMove() {
        if (pickedViews.isEmpty()) {
            Ui.toast(this, "先点选视频");
            return;
        }
        final java.util.List<Long> aids = new java.util.ArrayList<>(pickedViews.keySet());
        Ui.bg(() -> {
            List<Models.Item> fs = null;
            String err = null;
            try {
                fs = BiliApi.favoriteFolders(midOf());
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final List<Models.Item> folders = fs;
            final String error = err;
            Ui.ui(() -> {
                if (folders == null || folders.isEmpty()) {
                    Ui.toast(this, "没有可移入的夹" + (error == null ? "" : "：" + error));
                    return;
                }
                String[] names = new String[folders.size()];
                for (int i = 0; i < folders.size(); i++) names[i] = folders.get(i).title;
                Sheet.list(this, "移入哪个收藏夹", names, 0, which -> {
                    final long target = folders.get(which).id;
                    if (target == id) {
                        Ui.toast(this, "已在当前夹子");
                        return;
                    }
                    Ui.bg(() -> {
                        String e = null;
                        int ok = 0;
                        for (Long aid : aids) {
                            try {
                                BiliApi.favDeal(aid, target, id);
                                ok++;
                            } catch (Throwable t) {
                                e = t.getMessage();
                            }
                        }
                        final int done = ok;
                        final String ee = e;
                        Ui.ui(() -> {
                            if (ee == null) Ui.toast(this, "已移入 " + done + " 个");
                            else Ui.toast(this, "完成 " + done + " 个，" + ee);
                            managing = false;
                            pickedViews.clear();
                            reload();
                        });
                    });
                });
            });
        });
    }

    private long midOf() {
        try {
            return Long.parseLong(Prefs.get("active_mid", "0"));
        } catch (Throwable t) {
            return 0;
        }
    }

    /** 分组行：左侧方块用组名首字，比空头像好看。 */
    private View tagRow(Models.Item it) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        TextView ic = Ui.bold(this, it.title == null || it.title.isEmpty() ? "组" : it.title.substring(0, 1),
                13, Ui.TEXT);
        ic.setGravity(Gravity.CENTER);
        ic.setBackground(Ui.stroke(0x22FFFFFF, Ui.LINE, 10, this));
        card.addView(ic, Ui.lp(Ui.dp(this, 34), Ui.dp(this, 34)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 8), 0, 0, 0);
        col.addView(Ui.bold(this, Ui.ellipsis(it.title, 24), 10.5f, Ui.TEXT));
        TextView s = Ui.text(this, it.sub == null ? "" : it.sub, 8.5f, Ui.SUB);
        s.setPadding(0, Ui.dp(this, 3), 0, 0);
        col.addView(s);
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.setOnClickListener(v -> onItem(it));
        return card;
    }

    private void newTag() {
        android.widget.EditText et = (android.widget.EditText) Sheet.field(this, "分组名（≤12 字）");
        LinearLayout wrap = Ui.col(this);
        wrap.addView(et, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));
        Sheet.confirmView(this, "新建分组", wrap, "创建", () -> {
            String name = et.getText().toString().trim();
            if (name.isEmpty()) {
                Ui.toast(this, "名字不能为空");
                return;
            }
            final String n = name.length() > 12 ? name.substring(0, 12) : name;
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

    private void tagActions(Models.Item it) {
        if (it.id <= 0) {
            Ui.toast(this, "内置分组不能改");
            return;
        }
        Sheet.list(this, it.title, new String[]{"重命名", "删除分组"}, 0, which -> {
            if (which == 0) {
                android.widget.EditText et = (android.widget.EditText) Sheet.field(this, "新分组名（≤12 字）");
                et.setText(it.title);
                et.setSelection(et.getText().length());
                LinearLayout wrap = Ui.col(this);
                wrap.addView(et, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));
                Sheet.confirmView(this, "重命名分组", wrap, "保存", () -> {
                    String name = et.getText().toString().trim();
                    if (name.isEmpty()) {
                        Ui.toast(this, "名字不能为空");
                        return;
                    }
                    final String n = name.length() > 12 ? name.substring(0, 12) : name;
                    Ui.bg(() -> {
                        try {
                            BiliApi.renameTag(it.id, n);
                            Ui.ui(() -> {
                                Ui.toast(this, "已改名");
                                reload();
                            });
                        } catch (Throwable t) {
                            Ui.ui(() -> Ui.toast(this, "改名失败：" + t.getMessage()));
                        }
                    });
                });
            } else {
                Sheet.confirm(this, "删除分组", "「" + it.title + "」里的人退回默认组", "删除", () -> Ui.bg(() -> {
                    try {
                        BiliApi.deleteTag(it.id);
                        Ui.ui(() -> {
                            Ui.toast(this, "已删除");
                            reload();
                        });
                    } catch (Throwable t) {
                        Ui.ui(() -> Ui.toast(this, "删除失败：" + t.getMessage()));
                    }
                }));
            }
        });
    }

    /** 把这个人移到哪个分组（B站是覆盖式，选一组就只保留这一组）。 */
    private void pickGroup(Models.Item up) {
        Ui.bg(() -> {
            java.util.List<Models.Item> tags = null;
            java.util.List<Long> cur = null;
            String err = null;
            try {
                tags = BiliApi.followTags();
                cur = BiliApi.upTags(up.id);
            } catch (Throwable t) {
                err = Ui.msg(t, "取分组失败");
            }
            final java.util.List<Models.Item> ts = tags;
            final java.util.List<Long> cs = cur;
            final String e = err;
            Ui.ui(() -> {
                if (e != null) {
                    Ui.toast(this, e);
                    return;
                }
                java.util.ArrayList<Long> ids = new java.util.ArrayList<>();
                java.util.ArrayList<String> names = new java.util.ArrayList<>();
                ids.add(0L);
                names.add("默认分组");
                if (ts != null) for (Models.Item t : ts) {
                    if (t.id == 0) continue;
                    ids.add(t.id);
                    names.add(t.id == -10 ? "特别关注" : t.title);
                }
                int curIdx = 0;
                if (cs != null) for (int i = 0; i < ids.size(); i++) {
                    if (cs.contains(ids.get(i))) {
                        curIdx = i;
                        break;
                    }
                }
                final String[] arr = names.toArray(new String[0]);
                final java.util.ArrayList<Long> finalIds = ids;
                Sheet.list(this, "设置分组 · " + Ui.ellipsis(up.title, 8), arr, curIdx, which -> {
                    final String gname = arr[which];
                    Sheet.confirm(this, "移到分组", "只勾选「" + gname + "」一组，原分组会取消", "确定", () -> Ui.bg(() -> {
                        try {
                            BiliApi.setTags(up.id, String.valueOf(finalIds.get(which)));
                            Ui.ui(() -> Ui.toast(this, "已移到「" + gname + "」"));
                        } catch (Throwable t) {
                            Ui.ui(() -> Ui.toast(this, "设置失败：" + t.getMessage()));
                        }
                    }));
                });
            });
        });
    }

    private View row(Models.Item it) {
        if (it.user) return userRow(it);
        if ("tag".equals(it.key)) return tagRow(it);
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        ImageView img = new Cards.RoundImageView(this, 10);
        img.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(it.cover, img, Ui.dp(this, 40));
        card.addView(img, Ui.lp(Ui.dp(this, 38), Ui.dp(this, 38)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 8), 0, 0, 0);
        TextView t = Ui.bold(this, Ui.ellipsis(it.title, 24), 10.5f, Ui.TEXT);
        col.addView(t);
        TextView s = Ui.text(this, Ui.ellipsis(it.sub == null ? "" : it.sub.replace('\n', ' '), 34), 8.5f, Ui.SUB);
        s.setPadding(0, Ui.dp(this, 3), 0, 0);
        col.addView(s);
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.setOnClickListener(v -> onItem(it));
        card.setOnLongClickListener(v -> {
            itemMenu(it);
            return true;
        });
        return card;
    }

    /** 卡片长按：不看详情也能把标题/说明复制走，或者直接复制给朋友。 */
    private void itemMenu(final Models.Item it) {
        String[] acts = {"打开", "复制标题", "复制说明", "复制为一行"};
        Sheet.list(this, Ui.ellipsis(it.title == null ? "" : it.title, 16), acts, -1, w -> {
            if (w == 0) {
                onItem(it);
            } else if (w == 1) {
                copy(Text(it.title));
            } else if (w == 2) {
                copy(it.sub == null ? "" : it.sub);
            } else {
                String line = (it.title == null ? "" : it.title)
                        + (it.sub == null || it.sub.isEmpty() ? "" : "  " + it.sub);
                copy(line);
            }
        });
    }

    private String Text(String s) {
        return s == null ? "" : s;
    }

    private void copy(String s) {
        if (s == null || s.trim().isEmpty()) {
            Ui.toast(this, "没有内容可复制");
            return;
        }
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("bw", s));
            Ui.toast(this, "已复制");
        } catch (Throwable t) {
            Ui.toast(this, "复制失败");
        }
    }

    private View userRow(Models.Item it) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));

        ImageView face = new Cards.RoundImageView(this, 12);
        face.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(it.cover, face, Ui.dp(this, 40));
        card.addView(face, Ui.lp(Ui.dp(this, 38), Ui.dp(this, 38)));

        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 8), 0, 0, 0);
        TextView name = Ui.bold(this, userName(it), 10.5f, Ui.TEXT);
        name.setSingleLine(true);
        col.addView(name);
        TextView uid = Ui.text(this, it.id > 0 ? "UID " + it.id : "UID 未知", 8.5f, Ui.SUB);
        uid.setPadding(0, Ui.dp(this, 2), 0, 0);
        uid.setSingleLine(true);
        col.addView(uid);
        card.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        userNameViews.put(it, name);
        userFaceViews.put(it, face);
        card.setOnClickListener(v -> onItem(it));
        return card;
    }

    private String userName(Models.Item it) {
        if (it.title != null && !it.title.trim().isEmpty()) return Ui.ellipsis(it.title, 18);
        return it.id > 0 ? "加载昵称…" : "未知用户";
    }

    private void bindUser(Models.Item it) {
        TextView name = userNameViews.get(it);
        if (name != null && it.title != null && !it.title.trim().isEmpty()) {
            name.setText(Ui.ellipsis(it.title, 18));
        }
        ImageView face = userFaceViews.get(it);
        if (face != null && it.cover != null && !it.cover.trim().isEmpty()) {
            ImageLoader.load(it.cover, face, Ui.dp(this, 40));
        }
    }

    /** 缺昵称或头像的用户条目，按顺序逐条向服务端补齐。 */
    private void fillMissingUsers(java.util.List<Object> list) {
        final java.util.List<Models.Item> need = new java.util.ArrayList<>();
        for (Object o : list) {
            if (!(o instanceof Models.Item)) continue;
            Models.Item it = (Models.Item) o;
            if (!it.user || it.id <= 0) continue;
            if ((it.title == null || it.title.trim().isEmpty())
                    || (it.cover == null || it.cover.trim().isEmpty())) need.add(it);
        }
        if (need.isEmpty()) return;
        Ui.bg(() -> {
            for (Models.Item it : need) {
                try {
                    Models.User u = BiliApi.spaceInfo(it.id);
                    if (u != null) {
                        if (u.name != null && !u.name.trim().isEmpty()) it.title = u.name;
                        if (u.face != null && !u.face.trim().isEmpty()) it.cover = u.face;
                    }
                } catch (Throwable ignored) {
                }
                Ui.ui(() -> bindUser(it));
                try {
                    Thread.sleep(150);
                } catch (Throwable ignored) {
                }
            }
        });
    }

    private void onItem(Models.Item it) {
        switch (mode) {
            case "follow":
                startActivity(SpaceActivity.intent(this, it.id, it.title));
                break;
            case "followtags": {
                long mid = 0;
                try {
                    mid = Long.parseLong(Prefs.get("active_mid", "0"));
                } catch (Throwable ignored) {
                }
                startActivity(intent(this, "follow", it.title, mid, String.valueOf(it.id)));
                break;
            }
            case "favfolders":
                startActivity(intent(this, "fav", it.title, it.id, ""));
                break;
            case "msg":
                showMessage(it);
                break;
            case "bangumi":
                startActivity(BangumiDetailActivity.intent(this, it.id, it.title));
                break;
            case "fans":
                startActivity(SpaceActivity.intent(this, it.id, it.title));
                break;
            case "sessions":
                startActivity(ChatActivity.intent(this, it.id,
                        it.title == null || it.title.isEmpty() ? "UID " + it.id : it.title));
                break;
            default:
                Ui.toast(this, it.title);
                break;
        }
    }

    private void showMessage(Models.Item it) {
        String link = it.key == null ? "" : it.key.trim();
        if (!link.isEmpty() && Links.open(this, link)) return;
        Sheet.msg(this, it.title, it.sub);
    }

    private void openVideo(Models.Video v) {
        Intent i = new Intent(this, VideoDetailActivity.class);
        i.putExtra("bvid", v.bvid);
        i.putExtra("cid", v.cid);
        i.putExtra("title", v.title);
        startActivity(i);
    }
}
