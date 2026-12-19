package bw;

import com.bili.watch.BiliApi;
import com.bili.watch.Models;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;

/** 一页视频流：推荐 / 热门 / 排行 / 分区 / 搜索 / 历史 / 动态 / 收藏，全部复用手机端 BiliApi。 */
class FeedPanel extends JPanel {
    /** 取第 p 页；返回空表示到底。p 从 1 开始。 */
    interface Source {
        String title();

        List<Models.Video> page(int p) throws Exception;
    }

    private final Shell shell;
    private final Source source;
    private final JPanel grid = new JPanel();
    private final JLabel status = U.label("正在加载…", 12, U.SUB);
    private final JButton more = U.button("加载更多");
    private final List<Models.Video> all = new ArrayList<>();
    private int page = 1;
    private boolean loading;
    private boolean end;

    FeedPanel(Shell shell, Source source) {
        this.shell = shell;
        this.source = source;
        setLayout(new BorderLayout(0, 8));
        setOpaque(true);
        setBackground(U.BG);
        setBorder(BorderFactory.createEmptyBorder(12, 14, 8, 14));

        JPanel head = U.row();
        head.add(U.bold(source.title(), 18, U.TEXT));
        head.add(Box.createHorizontalStrut(10));
        head.add(status);
        head.add(U.spacer());
        JButton reload = U.flat("刷新");
        reload.addActionListener(e -> {
            all.clear();
            page = 1;
            end = false;
            grid.removeAll();
            load();
        });
        head.add(reload);
        add(head, BorderLayout.NORTH);

        grid.setOpaque(false);
        grid.setLayout(new GridLayout(0, 3, 10, 10));
        JPanel holder = new JPanel(new BorderLayout());
        holder.setOpaque(false);
        holder.add(grid, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(holder);
        sp.setBorder(null);
        sp.getViewport().setBackground(U.BG);
        sp.getVerticalScrollBar().setUnitIncrement(24);
        add(sp, BorderLayout.CENTER);

        JPanel foot = new JPanel(new FlowLayout(FlowLayout.CENTER));
        foot.setOpaque(false);
        more.setVisible(false);
        more.addActionListener(e -> load());
        foot.add(more);
        add(foot, BorderLayout.SOUTH);

        load();
    }

    private void load() {
        if (loading || end) return;
        loading = true;
        status.setText("正在加载第 " + page + " 页…");
        more.setEnabled(false);
        final int p = page;
        U.bg(() -> {
            List<Models.Video> got = null;
            String err = null;
            try {
                got = source.page(p);
            } catch (Throwable t) {
                err = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
            }
            final List<Models.Video> g = got;
            final String e = err;
            U.now(() -> {
                loading = false;
                more.setEnabled(true);
                if (e != null) {
                    status.setText("加载失败：" + e);
                    more.setVisible(true);
                    return;
                }
                if (g == null || g.isEmpty()) {
                    end = true;
                    status.setText(all.isEmpty() ? "没有内容" : "共 " + all.size() + " 条，到底了");
                    more.setVisible(false);
                    return;
                }
                page = p + 1;
                all.addAll(g);
                for (Models.Video v : g) grid.add(card(v));
                status.setText("共 " + all.size() + " 条");
                more.setVisible(true);
                revalidate();
                repaint();
            });
        });
    }

    private JPanel card(Models.Video v) {
        JPanel c = U.card();
        c.setLayout(new BoxLayout(c, BoxLayout.Y_AXIS));
        c.setBackground(U.CARD);
        JLabel cover = U.cover(v.cover, 236, 132, 10);
        cover.setAlignmentX(LEFT_ALIGNMENT);
        c.add(cover);
        c.add(Box.createVerticalStrut(7));
        JLabel t = U.bold(U.ellipsis(v.title, 44), 13, U.TEXT);
        t.setAlignmentX(LEFT_ALIGNMENT);
        JLabel s = U.label(U.ellipsis(v.owner, 18) + " · " + U.num(v.view) + " 播放"
                + (v.duration > 0 ? " · " + U.dur(v.duration) : ""), 11, U.SUB);
        s.setAlignmentX(LEFT_ALIGNMENT);
        c.add(t);
        c.add(Box.createVerticalStrut(3));
        c.add(s);
        c.setPreferredSize(new Dimension(240, 190));
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 200));
        if (v.tag != null && !v.tag.isEmpty()) {
            JLabel tg = U.label(U.ellipsis(v.tag, 24), 10, U.ACCENT);
            tg.setAlignmentX(LEFT_ALIGNMENT);
            c.add(tg);
        }
        U.click(c, () -> shell.openDetail(v.bvid, v.title, v.cid));
        return c;
    }
}
