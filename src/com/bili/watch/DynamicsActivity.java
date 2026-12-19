package com.bili.watch;

import android.app.Activity;
import android.app.AlertDialog;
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

import org.json.JSONArray;

import java.util.List;

/** 关注动态：图文流，支持表情与图片（含动图）。 */
public class DynamicsActivity extends Activity {
    private static final int REQ_PUB_PIC = 0x2101;
    private LinearLayout list;
    private ScrollView scroll;
    private TextView more;
    private int page = 1;
    private boolean loading;
    /** 关注动态的类型筛选：all / video / article / draw。 */
    private String dynType = "all";

    /** 指定用户看动态（>0 表示只看这个 UP 主），否则是关注动态流。 */
    private long hostMid = 0;
    private String hostName = "";
    private String offset = "";
    private boolean noMore = false;
    private long topicId = 0;
    private String topicName = "";

    private EditText pubEdit;
    private JSONArray pubPics;
    private TextView pubLabel;

    /** 话题广场里的动态。 */
    public static Intent intentTopic(android.content.Context c, long id, String name) {
        Intent i = new Intent(c, DynamicsActivity.class);
        i.putExtra("topic", id);
        i.putExtra("name", name == null ? "" : name);
        return i;
    }

    /** 只看某个 UP 主的动态。 */
    public static Intent intent(android.content.Context c, long mid, String name) {
        Intent i = new Intent(c, DynamicsActivity.class);
        i.putExtra("mid", mid);
        i.putExtra("name", name == null ? "" : name);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        hostMid = getIntent().getLongExtra("mid", 0);
        String n = getIntent().getStringExtra("name");
        hostName = n == null ? "" : n;
        topicId = getIntent().getLongExtra("topic", 0);
        topicName = hostName;
        Ui.applyMetrics(this);
        setContentView(build());
        Ui.bg(Emotes::ensure);
        load(1);
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);

        TextView post = Ui.chip(this, "发动态");
        post.setOnClickListener(v -> showPublish());
        if (hostMid > 0 || topicId > 0) post.setVisibility(View.GONE);
        String t = topicId > 0 ? ("#" + (topicName.isEmpty() ? "话题" : topicName))
                : hostMid > 0 ? (hostName.isEmpty() ? "TA 的动态" : hostName + " · 动态") : "关注动态";
        body.addView(Ui.topBar(this, t, v -> finish(), post));
        if (hostMid == 0 && topicId == 0) {
            LinearLayout typeRow = Ui.row(this);
            String[] names = {"全部", "视频", "专栏", "图文"};
            String[] values = {"all", "video", "article", "draw"};
            for (int i = 0; i < names.length; i++) {
                final String type = values[i];
                TextView chip = Ui.pill(this, names[i], dynType.equals(type));
                chip.setTag(type);
                chip.setOnClickListener(v -> {
                    if (dynType.equals(type)) return;
                    dynType = type;
                    for (int k = 0; k < typeRow.getChildCount(); k++) {
                        View cv = typeRow.getChildAt(k);
                        if (cv instanceof TextView) Ui.pillSet((TextView) cv,
                                type.equals(((TextView) cv).getTag()));
                    }
                    offset = "";
                    noMore = false;
                    page = 0;
                    list.removeAllViews();
                    more.setVisibility(View.VISIBLE);
                    load(1);
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.rightMargin = Ui.dp(this, 5);
                typeRow.addView(chip, lp);
            }
            android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            hs.addView(typeRow);
            body.addView(hs, Cards.fullWidth(this, 4));
        }

        scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 10));
        scroll.addView(list);
        body.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        more = Ui.button(this, hostMid > 0 || topicId > 0 ? "加载更多" : "加载更多动态");
        more.setOnClickListener(v -> load(hostMid > 0 || topicId > 0 ? 2 : page + 1));
        body.addView(more, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 28)));
        root.addView(body, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void load(final int p) {
        if (loading) return;
        if (hostMid > 0 && noMore) return;
        if (topicId > 0 && noMore) return;
        loading = true;
        more.setText(Lang.t("加载中…"));
        final boolean first = hostMid > 0 ? offset.isEmpty() : p == 1;
        final String cursor = offset;
        Ui.bg(() -> {
            List<Models.Dynamic> got = null;
            String err = null;
            boolean hasMore = false;
            String next = "";
            boolean fallback = false;
            try {
                if (topicId > 0) {
                    Models.DynamicPage pg = BiliApi.topicFeed(topicId, cursor);
                    if (pg.code != 0) {
                        err = "话题动态 " + pg.code + (Net.logged() ? "" : "（未登录）");
                    } else {
                        got = pg.items;
                        hasMore = pg.more && !pg.offset.isEmpty();
                        next = pg.offset;
                    }
                } else if (hostMid > 0) {
                    Models.DynamicPage pg = BiliApi.dynamicSpace(hostMid, cursor);
                    if (pg.code == 0) {
                        got = pg.items;
                        hasMore = pg.more && !pg.offset.isEmpty();
                        next = pg.offset;
                    } else {
                        fallback = true;
                        got = BiliApi.dynamicOfUser(hostMid, 3);
                    }
                } else {
                    Models.DynamicPage pg = BiliApi.dynamicFeedPage(cursor, dynType);
                    if (pg.code != 0) {
                        err = "动态接口 " + pg.code + (Net.logged() ? "" : "（未登录）");
                    } else {
                        got = pg.items;
                        hasMore = pg.more && !pg.offset.isEmpty();
                        next = pg.offset;
                    }
                }
            } catch (Throwable t) {
                err = Ui.msg(t, "动态加载失败");
            }
            final List<Models.Dynamic> items = got;
            final String fe = err;
            final boolean hm = hasMore;
            final String nx = next;
            final boolean fb = fallback;
            final boolean fst = first;
            Ui.ui(() -> {
                loading = false;
                if (topicId > 0) {
                    if (items == null) more.setText(Lang.t("重试"));
                    else if (!hm) {
                        noMore = true;
                        more.setVisibility(View.GONE);
                    } else {
                        more.setText(Lang.t("加载更多"));
                    }
                } else if (hostMid > 0) {
                    if (items == null) more.setText(Lang.t("重试"));
                    else if (fb || !hm) {
                        noMore = true;
                        more.setVisibility(View.GONE);
                    } else {
                        more.setText(Lang.t("加载更早动态"));
                    }
                } else {
                    more.setText(Lang.t("加载更多动态"));
                }
                if (items == null) {
                    more.setVisibility(View.GONE);
                    if (list.getChildCount() == 0) {
                        list.addView(Cards.empty(this, fe));
                        if (!Net.logged()) {
                            TextView go = Ui.accentButton(this, "去登录");
                            go.setOnClickListener(v -> startActivity(new Intent(this, LoginActivity.class)));
                            LinearLayout row = Ui.row(this);
                            row.setGravity(Gravity.CENTER);
                            row.addView(go, Ui.lp(Ui.dp(this, 96), Ui.dp(this, 28)));
                            list.addView(row, Cards.fullWidth(this, 8));
                        }
                    }
                    Ui.toast(this, fe);
                    return;
                }
                if (fst) list.removeAllViews();
                if (items.isEmpty()) {
                    more.setVisibility(View.GONE);
                    if (list.getChildCount() == 0) {
                        String tip = topicId > 0 ? "这个话题还没有动态"
                                : hostMid > 0
                                ? (fb ? "没找到 TA 的动态（登录再试）" : "TA 还没有发过动态")
                                : "关注的人还没发动态";
                        list.addView(Cards.empty(this, tip));
                    }
                    return;
                }
                page = p;
                if (!fb && !nx.isEmpty()) offset = nx;
                for (Models.Dynamic d : items) list.addView(card(d), Cards.fullWidth(this, 5));
            });
        });
    }

    private View card(final Models.Dynamic d) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.glass(this, 14));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));

        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView face = new Cards.RoundImageView(this, 10);
        face.setBackgroundColor(Ui.isLight() ? 0xFFE3E9F0 : 0xFF20293A);
        ImageLoader.load(d.face, face, Ui.dp(this, 18));
        if (d.mid > 0) {
            face.setOnClickListener(v -> startActivity(DynamicsActivity.intent(this, d.mid, d.name)));
        }
        head.addView(face, Ui.lp(Ui.dp(this, 18), Ui.dp(this, 18)));
        TextView name = Ui.text(this, d.name, 9, Ui.ACCENT2);
        name.setSingleLine(true);
        name.setPadding(Ui.dp(this, 5), 0, 0, 0);
        head.addView(name, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        if (d.text.contains("互动抽奖") || d.text.contains("抽奖")) {
            TextView tag = Ui.pill(this, "抽奖", true);
            head.addView(tag, Ui.lp(Ui.dp(this, 30), Ui.dp(this, 16)));
        }
        if (d.voteId > 0) {
            TextView vote = Ui.text(this, "投票", 7.5f, 0xFFFFE6EE);
            vote.setGravity(Gravity.CENTER);
            vote.setBackground(Ui.stroke(0x44FB7299, 0x88FB7299, 8, this));
            vote.setPadding(Ui.dp(this, 5), Ui.dp(this, 1), Ui.dp(this, 5), Ui.dp(this, 1));
            vote.setOnClickListener(v -> startActivity(VoteActivity.intent(this, d.voteId, d.voteTitle)));
            LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 16));
            vlp.setMargins(0, 0, Ui.dp(this, 4), 0);
            head.addView(vote, vlp);
        }
        head.addView(Ui.text(this, ago(d.ctime), 8f, Ui.SUB));
        card.addView(head);

        TextView text = Ui.text(this, "", 9, Ui.TEXT);
        text.setPadding(0, Ui.dp(this, 4), 0, 0);
        Emotes.apply(text, d.text);
        card.addView(text);

        if (!d.pics.isEmpty()) {
            LinearLayout pics = Ui.row(this);
            pics.setPadding(0, Ui.dp(this, 4), 0, 0);
            int n = 0;
            for (final String url : d.pics) {
                if (n++ >= 3) break;
                View iv = Media.imageView(this, url, Ui.dp(this, 62), Ui.dp(this, 48));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        Ui.dp(this, 62), Ui.dp(this, 48));
                lp.rightMargin = Ui.dp(this, 3);
                pics.addView(iv, lp);
                iv.setOnClickListener(v -> Media.showImage(this, url));
            }
            card.addView(pics);
        }

        LinearLayout stat = Ui.row(this);
        stat.setPadding(0, Ui.dp(this, 4), 0, 0);
        final boolean[] liked = {false};
        final TextView likeTv = Ui.text(this, "赞 " + Ui.num(d.likes), 8f, Ui.SUB);
        likeTv.setPadding(0, 0, Ui.dp(this, 6), 0);
        likeTv.setOnClickListener(v -> {
            if (!Net.logged()) {
                Ui.toast(this, "赞动态要先登录");
                return;
            }
            liked[0] = !liked[0];
            likeTv.setText("赞 " + Ui.num(d.likes + (liked[0] ? 1 : 0)));
            likeTv.setTextColor(liked[0] ? Ui.ACCENT : Ui.SUB);
            final boolean on = liked[0];
            final long dynId = d.id;
            Ui.bg(() -> {
                try {
                    BiliApi.likeDynamic(dynId, on);
                } catch (Throwable t) {
                    Ui.ui(() -> {
                        liked[0] = !on;
                        likeTv.setText("赞 " + Ui.num(d.likes));
                        likeTv.setTextColor(Ui.SUB);
                        Ui.toast(this, "点赞失败：" + t.getMessage());
                    });
                }
            });
        });
        stat.addView(likeTv);
        stat.addView(Ui.text(this, "评 " + Ui.num(d.comments) + "  转 " + Ui.num(d.forwards),
                8f, Ui.SUB), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        if (d.mid > 0) {
            TextView up = Ui.chip(this, "TA 动态");
            up.setOnClickListener(v -> startActivity(DynamicsActivity.intent(this, d.mid, d.name)));
            stat.addView(up);
        }
        card.addView(stat);
        card.setOnClickListener(v -> startActivity(DynamicDetailActivity.intent(this, d.id)));
        Ui.longPress(card, v -> {
            String[] items = {"复制正文", "复制动态链接", "复制 UP 昵称", "看 TA 的空间", "分享动态"};
            Sheet.list(this, Ui.ellipsis(d.text.replace('\n', ' '), 12), items, -1, w -> {
                switch (w) {
                    case 0:
                        Ui.copyToClipboard(this, d.text);
                        Ui.toast(this, "正文已复制");
                        break;
                    case 1:
                        Ui.copyToClipboard(this, "https://t.bilibili.com/" + d.id);
                        Ui.toast(this, "链接已复制");
                        break;
                    case 2:
                        Ui.copyToClipboard(this, d.name);
                        Ui.toast(this, "昵称已复制");
                        break;
                    case 3:
                        startActivity(SpaceActivity.intent(this, d.mid, d.name));
                        break;
                    default:
                        try {
                            Intent send = new Intent(Intent.ACTION_SEND);
                            send.setType("text/plain");
                            send.putExtra(Intent.EXTRA_TEXT, d.text + "\nhttps://t.bilibili.com/" + d.id);
                            startActivity(Intent.createChooser(send, "分享动态"));
                        } catch (Throwable t) {
                            Ui.toast(this, "没有能分享的应用");
                        }
                        break;
                }
            });
            return true;
        });
        return card;
    }

    private String ago(long sec) {
        if (sec <= 0) return "";
        long now = System.currentTimeMillis() / 1000;
        long d = now - sec;
        if (d < 60) return "刚刚";
        if (d < 3600) return (d / 60) + " 分钟前";
        if (d < 86400) return (d / 3600) + " 小时前";
        if (d < 86400 * 30) return (d / 86400) + " 天前";
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("MM-dd", java.util.Locale.US);
        return f.format(new java.util.Date(sec * 1000));
    }

    /* ---------------- 发动态 ---------------- */

    private void showPublish() {
        if (!Net.logged()) {
            Ui.toast(this, "请先登录");
            return;
        }
        final EditText et = new EditText(this);
        et.setHint("这一刻的想法…");
        et.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.sp(this, 10));
        et.setTextColor(Ui.TEXT);
        et.setHintTextColor(Ui.SUB);
        et.setBackground(Ui.stroke(0x14FFFFFF, 0x33FFFFFF, 10, this));
        et.setMinLines(3);
        et.setGravity(Gravity.TOP | Gravity.START);
        et.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        pubEdit = et;
        pubPics = new JSONArray();
        String draft = Prefs.get("dyn_draft", "");
        if (!draft.isEmpty()) et.setText(draft);

        LinearLayout wrap = Ui.col(this);
        wrap.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), 0);
        wrap.addView(et);

        LinearLayout tools = Ui.row(this);
        tools.setPadding(0, Ui.dp(this, 4), 0, 0);
        TextView emo = Ui.chip(this, "表情");
        emo.setOnClickListener(v -> Emotes.showPanel(this, et));
        tools.addView(emo);
        final TextView topic = Ui.chip(this, "#话题#");
        topic.setOnClickListener(v -> {
            int at = et.getSelectionStart();
            if (at < 0) at = et.getText().length();
            et.getText().insert(at, "#话题#");
            Ui.toast(this, "改成要参与的话题名");
        });
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = Ui.dp(this, 4);
        tools.addView(topic, tlp);
        TextView pic = Ui.chip(this, "加图");
        pic.setOnClickListener(v -> pickPubPic());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(this, 4);
        tools.addView(pic, lp);
        pubLabel = Ui.text(this, "", 8f, Ui.SUB);
        et.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence c, int s1, int c1, int a1) {
            }

            @Override
            public void onTextChanged(CharSequence c, int s1, int b1, int c1) {
                int n = c == null ? 0 : c.length();
                if (pubEdit != null) Prefs.set("dyn_draft", c == null ? "" : c.toString());
                if (pubLabel != null) {
                    pubLabel.setText(n > 500 ? "超长 " + (n - 500) + " 字" : "草稿自动保存 · " + n + "/500");
                }
            }

            @Override
            public void afterTextChanged(android.text.Editable e) {
            }
        });
        pubLabel.setPadding(Ui.dp(this, 5), 0, 0, 0);
        tools.addView(pubLabel, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        wrap.addView(tools);

        Sheet.confirmView(this, "发动态", wrap, "发布", this::publishNow);
    }

    private void pickPubPic() {
        if (pubPics != null && pubPics.length() >= 3) {
            Ui.toast(this, "最多 3 张图");
            return;
        }
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivityForResult(i, REQ_PUB_PIC);
        } catch (Throwable t) {
            Ui.toast(this, "系统不支持选图");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_PUB_PIC || res != RESULT_OK || data == null || data.getData() == null) return;
        final android.net.Uri uri = data.getData();
        Ui.toast(this, "上传中…");
        Ui.bg(() -> {
            try {
                org.json.JSONObject up = Media.upload(this, uri, null);
                Ui.ui(() -> {
                    if (pubPics == null) pubPics = new JSONArray();
                    pubPics.put(Media.dynamicPic(up));
                    if (pubLabel != null) pubLabel.setText("已附 " + pubPics.length() + " 图");
                    Ui.toast(this, "图片已就绪");
                });
            } catch (Throwable t) {
                Ui.ui(() -> Ui.toast(this, "上传失败：" + t.getMessage()));
            }
        });
    }

    private void publishNow() {
        final String text = pubEdit == null ? "" : pubEdit.getText().toString().trim();
        final JSONArray pics = pubPics == null || pubPics.length() == 0 ? null : pubPics;
        if (text.length() > 500) {
            Ui.toast(this, "超过 500 字，删点再发");
            return;
        }
        if (text.isEmpty() && pics == null) {
            Ui.toast(this, "写点内容或加张图");
            return;
        }
        Ui.toast(this, "发布中…");
        Ui.bg(() -> {
            try {
                BiliApi.publishDynamic(text, pics);
                Ui.ui(() -> {
                    Prefs.remove("dyn_draft");
                    Ui.toast(this, "动态已发布");
                    load(1);
                });
            } catch (Throwable t) {
                Ui.ui(() -> Ui.toast(this, "发布失败：" + t.getMessage()));
            }
        });
    }
}
