package com.bili.watch;

import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 一键让已登录的账号互相关注：A→B 逐对处理，已经关注（attribute 含 2）的直接跳过，
 * 只在确实没关注时才调 /x/relation/modify。每对之间留随机间隔，避免被风控。
 * 结束会把原来正在用的账号切回去。
 */
public final class MutualFollow {

    public static final class Result {
        public int accounts;
        public int total;      // 需要判断的账号对数
        public int skipped;    // 已经关注，没动
        public int followed;   // 新关注成功
        public int failed;     // 失败
        public final List<String> errors = new ArrayList<>();
        public boolean cancelled;

        public String summary() {
            StringBuilder sb = new StringBuilder();
            sb.append("账号 ").append(accounts).append(" 个，共 ").append(total).append(" 对\n");
            sb.append("新关注 ").append(followed)
                    .append(" · 已关注跳过 ").append(skipped)
                    .append(" · 失败 ").append(failed);
            if (cancelled) sb.append("（已中断）");
            if (!errors.isEmpty()) {
                sb.append("\n\n失败明细：");
                int n = 0;
                for (String e : errors) {
                    if (n++ >= 6) {
                        sb.append("\n… 还有 ").append(errors.size() - 6).append(" 条");
                        break;
                    }
                    sb.append("\n").append(e);
                }
            }
            return sb.toString();
        }
    }

    /** 进度回调，全部在后台线程调用。 */
    public interface Progress {
        void onProgress(String line, int done, int total);

        boolean cancelled();
    }

    private MutualFollow() {
    }

    private static final Random RND = new Random();

    public static Result run(Progress p) {
        Result res = new Result();
        List<Accounts.Account> all = new ArrayList<>();
        for (Accounts.Account a : Accounts.list()) {
            if (a != null && a.mid > 0 && a.cookies != null && !a.cookies.isEmpty()) all.add(a);
        }
        res.accounts = all.size();
        res.total = all.size() * (all.size() - 1);
        if (all.size() < 2) return res;

        Accounts.Account back = Accounts.current();
        int done = 0;
        outer:
        for (Accounts.Account from : all) {
            if (p != null && p.cancelled()) {
                res.cancelled = true;
                break;
            }
            try {
                Accounts.activate(from);
            } catch (Throwable t) {
                res.failed++;
                res.errors.add(from.name + " 切换失败");
                done += Math.max(0, all.size() - 1);
                continue;
            }
            for (Accounts.Account to : all) {
                if (to.mid == from.mid) continue;
                if (p != null && p.cancelled()) {
                    res.cancelled = true;
                    break outer;
                }
                done++;
                String pair = from.name + " → " + to.name;
                try {
                    int attr = relationAttr(to.mid);
                    if ((attr & 2) != 0) {
                        res.skipped++;
                        report(p, pair + "：已关注，跳过", done, res.total);
                    } else {
                        follow(to.mid, csrfOf(from));
                        res.followed++;
                        report(p, pair + "：已关注", done, res.total);
                        pause();
                    }
                } catch (IOException e) {
                    // 风控/临时失败，歇一会儿再来一次
                    try {
                        Thread.sleep(2600);
                        int attr = relationAttr(to.mid);
                        if ((attr & 2) != 0) {
                            res.skipped++;
                            report(p, pair + "：已关注，跳过", done, res.total);
                        } else {
                            follow(to.mid, csrfOf(from));
                            res.followed++;
                            report(p, pair + "：已关注", done, res.total);
                            pause();
                        }
                    } catch (Throwable e2) {
                        res.failed++;
                        String msg = e2.getMessage() == null ? "未知错误" : e2.getMessage();
                        res.errors.add(pair + "：" + msg);
                        report(p, pair + "：失败 " + msg, done, res.total);
                    }
                }
            }
        }
        try {
            if (back != null) Accounts.activate(back);
        } catch (Throwable ignored) {
        }
        return res;
    }

    private static void report(Progress p, String line, int done, int total) {
        if (p != null) p.onProgress(line, done, total);
    }

    private static void pause() throws IOException {
        try {
            Thread.sleep(900 + RND.nextInt(700));
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new IOException("已取消");
        }
    }

    private static String csrfOf(Accounts.Account a) {
        if (a.csrf != null && !a.csrf.isEmpty()) return a.csrf;
        String v = Accounts.cookieValue(a.cookies, "bili_jct");
        return v == null ? "" : v;
    }

    /** attribute 的 bit1(=2) 表示「我关注了他」，6 表示互关。 */
    private static int relationAttr(long mid) throws IOException {
        JSONObject r = Net.get(Net.API + "/x/relation?fid=" + mid);
        int code = r.optInt("code", -1);
        if (code != 0) throw new IOException(Net.codeMessage(code));
        JSONObject d = r.optJSONObject("data");
        return d == null ? 0 : d.optInt("attribute", 0);
    }

    private static void follow(long mid, String csrf) throws IOException {
        JSONObject r = Net.postForm(Net.API + "/x/relation/modify",
                "fid=" + mid + "&act=1&re_src=11&csrf=" + Net.safe(csrf));
        int code = r.optInt("code", -1);
        if (code != 0) throw new IOException(Net.codeMessage(code));
    }
}
