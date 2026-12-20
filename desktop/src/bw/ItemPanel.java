package bw;

import com.bili.watch.Models;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.List;
import java.util.function.Consumer;

/** 通用条目列表（番剧榜 / 直播 / 收藏夹选择等），分页加载。 */
class ItemPanel extends JPanel {
    interface Source {
        List<Models.Item> page(int p) throws Exception;
    }

    private final JPanel list = new JPanel();
    private final JLabel status = U.label("正在加载…", 12, U.SUB);
    private final JButton more = U.button("加载更多");
    private int page = 1;
    private boolean loading;
    private boolean end;

    ItemPanel(Shell shell, String title, Source source, Consumer<Models.Item> onClick) {
        setLayout(new BorderLayout(0, 8));
        setBackground(U.BG);
        setBorder(BorderFactory.createEmptyBorder(12, 14, 8, 14));

        JPanel head = U.row();
        head.add(U.bold(title, 18, U.TEXT));
        head.add(Box.createHorizontalStrut(10));
        head.add(status);
        head.add(U.spacer());
        JButton reload = U.flat("刷新");
        reload.addActionListener(e -> {
            list.removeAll();
            page = 1;
            end = false;
            load(source, onClick);
        });
        head.add(reload);
        add(head, BorderLayout.NORTH);

        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        JPanel holder = new JPanel(new BorderLayout());
        holder.setOpaque(false);
        holder.add(list, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(holder);
        sp.setBorder(null);
        sp.getViewport().setBackground(U.BG);
        sp.getVerticalScrollBar().setUnitIncrement(24);
        add(sp, BorderLayout.CENTER);

        JPanel foot = new JPanel(new FlowLayout(FlowLayout.CENTER));
        foot.setOpaque(false);
        more.addActionListener(e -> load(source, onClick));
        foot.add(more);
        add(foot, BorderLayout.SOUTH);
        load(source, onClick);
    }

    private void load(Source source, Consumer<Models.Item> onClick) {
        if (loading || end) return;
        loading = true;
        status.setText("正在加载第 " + page + " 页…");
        final int p = page;
        U.bg(() -> {
            List<Models.Item> got = null;
            String err = null;
            try {
                got = source.page(p);
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final List<Models.Item> g = got;
            final String e = err;
            U.now(() -> {
                loading = false;
                if (e != null) {
                    status.setText("加载失败：" + e);
                    return;
                }
                if (g == null || g.isEmpty()) {
                    end = true;
                    status.setText(list.getComponentCount() == 0 ? "没有内容" : "到底了");
                    more.setVisible(false);
                    return;
                }
                page = p + 1;
                for (Models.Item it : g) list.add(row(it, onClick));
                status.setText("已加载 " + (page - 1) + " 页");
                more.setVisible(true);
                revalidate();
                repaint();
            });
        });
    }

    private JPanel row(Models.Item it, Consumer<Models.Item> onClick) {
        JPanel card = U.card();
        card.setLayout(new BorderLayout(12, 0));
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 92));
        if (it.user) {
            card.add(U.cover(it.cover, 46, 46, 23), BorderLayout.WEST);
        } else if (it.cover == null || it.cover.isEmpty()) {
            card.add(U.avatar(it.title, 46), BorderLayout.WEST);
        } else {
            card.add(U.cover(it.cover, 104, 62, 8), BorderLayout.WEST);
        }
        JPanel col = U.col();
        col.add(U.bold(U.ellipsis(it.title, 50), 14, U.TEXT));
        String sub = it.sub;
        if (it.user && (sub == null || sub.isEmpty())) sub = "UID " + it.id;
        if (sub == null || sub.isEmpty()) {
            sub = (it.count > 0 ? U.num(it.count) + " 条" : "") + (it.extra > 0 ? "  · 排名 " + it.extra : "");
        }
        col.add(U.label(U.ellipsis(sub, 60), 12, U.SUB));
        card.add(col, BorderLayout.CENTER);
        card.add(U.label("›", 18, U.SUB), BorderLayout.EAST);
        card.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 10));
        U.click(card, () -> onClick.accept(it));
        return card;
    }
}
