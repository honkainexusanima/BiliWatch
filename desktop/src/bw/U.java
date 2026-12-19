package bw;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.net.URL;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;

/** 桌面端界面小工具：配色、圆角、卡片、封面异步加载。 */
final class U {
    static final Color BG = new Color(0x14, 0x14, 0x17);
    static final Color CARD = new Color(0x1D, 0x1D, 0x22);
    static final Color CARD2 = new Color(0x26, 0x26, 0x2C);
    static final Color TEXT = new Color(0xEC, 0xEC, 0xF0);
    static final Color SUB = new Color(0x9B, 0x9B, 0xA6);
    static final Color ACCENT = new Color(0xFB, 0x72, 0x99);
    static final Color GOLD = new Color(0xF5, 0xC3, 0x5C);
    static final Color LINE = new Color(0x33, 0x33, 0x3B);
    static final Font F = pickFont(13);
    static final Font FB = pickFont(13).deriveFont(Font.BOLD);

    private static final Map<String, BufferedImage> MEM = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, BufferedImage> e) {
            return size() > 90;
        }
    };
    private static final AtomicInteger COUNTER = new AtomicInteger();
    private static final ExecutorService POOL = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "cover-" + COUNTER.incrementAndGet());
        t.setDaemon(true);
        return t;
    });

    private U() {
    }

    static Font pickFont(int size) {
        String[] prefer = {"Microsoft YaHei UI", "Microsoft YaHei", "PingFang SC", "Noto Sans CJK SC",
                "Source Han Sans SC", "WenQuanYi Micro Hei", "SansSerif"};
        for (String name : prefer) {
            Font f = new Font(name, Font.PLAIN, size);
            if (f.getFamily().equalsIgnoreCase(name) || name.equals("SansSerif")) return f;
        }
        return new Font(Font.SANS_SERIF, Font.PLAIN, size);
    }

    static JLabel label(String text, int size, Color color) {
        JLabel l = new JLabel(text);
        l.setForeground(color);
        l.setFont(F.deriveFont((float) size));
        l.setAlignmentX(javax.swing.JComponent.LEFT_ALIGNMENT);
        return l;
    }

    static JLabel bold(String text, int size, Color color) {
        JLabel l = new JLabel(text);
        l.setForeground(color);
        l.setFont(FB.deriveFont((float) size));
        l.setAlignmentX(javax.swing.JComponent.LEFT_ALIGNMENT);
        return l;
    }

    /** 会自动换行的粗体文本，用于标题等长文本。 */
    static JTextArea wrapBold(String text, int size, Color color) {
        JTextArea a = wrap(text, size, color);
        a.setFont(FB.deriveFont((float) size));
        return a;
    }

    /** 自动折行的说明文字。 */
    static JTextArea wrap(String text, int size, Color color) {
        JTextArea a = new JTextArea(text == null ? "" : text);
        a.setEditable(false);
        a.setLineWrap(true);
        a.setWrapStyleWord(true);
        a.setOpaque(false);
        a.setBorder(null);
        a.setForeground(color);
        a.setFont(F.deriveFont((float) size));
        a.setAlignmentX(javax.swing.JComponent.LEFT_ALIGNMENT);
        a.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        return a;
    }

    /** HTML 换行文本：按给定像素宽度自动排版，高度自然贴合，不会与下方组件重叠。 */
    static JLabel html(String text, int size, Color color, int width, boolean bold) {
        String body = escape(text).replace("\n", "<br>");
        String style = "width:" + Math.max(120, width) + "px;line-height:" + (size + 6) + "px;";
        JLabel l = new JLabel("<html><div style=\"" + style + "\">"
                + (bold ? "<b>" + body + "</b>" : body) + "</div></html>");
        l.setForeground(color);
        l.setFont(bold ? FB.deriveFont((float) size) : F.deriveFont((float) size));
        l.setAlignmentX(javax.swing.JComponent.LEFT_ALIGNMENT);
        return l;
    }

    static String escape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** 固定行数的高自适应文本：按行数限制最大高度，避免纵向布局被拉伸。 */
    static JTextArea rows(JTextArea a, int n) {
        a.setRows(n);
        Dimension d = a.getPreferredSize();
        a.setMaximumSize(new Dimension(Integer.MAX_VALUE, d.height + 4));
        return a;
    }

    static JPanel row() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new javax.swing.BoxLayout(p, javax.swing.BoxLayout.X_AXIS));
        p.setAlignmentX(javax.swing.JComponent.LEFT_ALIGNMENT);
        return p;
    }

    static JPanel col() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new javax.swing.BoxLayout(p, javax.swing.BoxLayout.Y_AXIS));
        p.setAlignmentX(javax.swing.JComponent.LEFT_ALIGNMENT);
        return p;
    }

    /** 纵向流式容器，作为滚动视图时自动跟随视口宽度，避免横向滚动条。 */
    static class ScrollCol extends JPanel implements javax.swing.Scrollable {
        ScrollCol() {
            super(new java.awt.BorderLayout());
            setOpaque(false);
        }

        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        public int getScrollableUnitIncrement(Rectangle r, int o, int d) {
            return 26;
        }

        public int getScrollableBlockIncrement(Rectangle r, int o, int d) {
            return Math.max(60, r.height - 60);
        }

        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    static JPanel card() {
        JPanel p = new JPanel();
        p.setOpaque(true);
        p.setBackground(CARD);
        p.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        p.setAlignmentX(javax.swing.JComponent.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        return p;
    }

    static JButton button(String text) {
        JButton b = new JButton(text);
        b.setFont(F.deriveFont(13f));
        b.setForeground(TEXT);
        b.setBackground(CARD2);
        b.setFocusPainted(false);
        b.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    static JButton accent(String text) {
        JButton b = button(text);
        b.setBackground(ACCENT);
        b.setForeground(Color.WHITE);
        return b;
    }

    static JButton flat(String text) {
        JButton b = button(text);
        b.setBackground(BG);
        b.setForeground(SUB);
        return b;
    }

    static void click(JComponent c, Runnable r) {
        c.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        c.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                r.run();
            }
        });
    }

    static String dur(int sec) {
        if (sec <= 0) return "";
        int h = sec / 3600, m = (sec % 3600) / 60, s = sec % 60;
        return h > 0 ? String.format("%d:%02d:%02d", h, m, s) : String.format("%02d:%02d", m, s);
    }

    static String num(long n) {
        if (n >= 100_000_000L) return String.format("%.1f亿", n / 100_000_000.0);
        if (n >= 10_000L) return String.format("%.1f万", n / 10_000.0);
        return String.valueOf(n);
    }

    static String time(long ts) {
        if (ts <= 0) return "";
        java.time.LocalDateTime t = java.time.LocalDateTime.ofInstant(
                java.time.Instant.ofEpochSecond(ts), java.time.ZoneId.systemDefault());
        return t.toLocalDate() + " " + String.format("%02d:%02d", t.getHour(), t.getMinute());
    }

    static BufferedImage rounded(BufferedImage src, int w, int h, int arc) {
        if (src == null) return null;
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setClip(new java.awt.geom.RoundRectangle2D.Float(0, 0, w, h, arc, arc));
        double scale = Math.max(w / (double) src.getWidth(), h / (double) src.getHeight());
        int dw = (int) Math.ceil(src.getWidth() * scale), dh = (int) Math.ceil(src.getHeight() * scale);
        g.drawImage(src, (w - dw) / 2, (h - dh) / 2, dw, dh, null);
        g.dispose();
        return out;
    }

    /** 封面占位 + 异步载入；同一 URL 只下一次。 */
    static JLabel cover(String url, int w, int h, int arc) {
        JLabel l = new JLabel();
        l.setOpaque(false);
        l.setAlignmentX(javax.swing.JComponent.LEFT_ALIGNMENT);
        l.setPreferredSize(new Dimension(w, h));
        l.setMinimumSize(new Dimension(w, h));
        l.setMaximumSize(new Dimension(w, h));
        l.setIcon(placeholder(w, h, arc));
        if (url == null || url.isEmpty()) return l;
        String key = url + "@" + w + "x" + h;
        BufferedImage hit;
        synchronized (MEM) {
            hit = MEM.get(key);
        }
        if (hit != null) {
            l.setIcon(new ImageIcon(hit));
            return l;
        }
        POOL.submit(() -> {
            try {
                URL u = new URL(url.startsWith("//") ? "https:" + url : url);
                java.net.HttpURLConnection c = (java.net.HttpURLConnection) u.openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(12000);
                c.setRequestProperty("User-Agent", "Mozilla/5.0 BiliWatch-Desktop");
                c.setRequestProperty("Referer", "https://www.bilibili.com/");
                BufferedImage raw = ImageIO.read(c.getInputStream());
                if (raw == null) return;
                final BufferedImage img = rounded(raw, w, h, arc);
                synchronized (MEM) {
                    MEM.put(key, img);
                }
                SwingUtilities.invokeLater(() -> {
                    if (l.isDisplayable()) l.setIcon(new ImageIcon(img));
                });
            } catch (Throwable ignored) {
            }
        });
        return l;
    }

    static ImageIcon placeholder(int w, int h, int arc) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(CARD2);
        g.fillRoundRect(0, 0, w, h, arc, arc);
        g.setColor(new Color(0x3A, 0x3A, 0x42));
        int cx = w / 2, cy = h / 2;
        g.fillPolygon(new int[]{cx - 8, cx - 8, cx + 10}, new int[]{cy - 7, cy + 7, cy}, 3);
        g.dispose();
        return new ImageIcon(img);
    }

    static void now(Runnable r) {
        if (SwingUtilities.isEventDispatchThread()) r.run();
        else SwingUtilities.invokeLater(r);
    }

    static void bg(Runnable r) {
        POOL.submit(r);
    }

    static String ellipsis(String s, int max) {
        if (s == null) return "";
        s = s.replaceAll("\\s+", " ").trim();
        return s.length() <= max ? s : s.substring(0, Math.max(1, max - 1)) + "…";
    }

    static void toast(Component parent, String text) {
        javax.swing.JOptionPane.showMessageDialog(parent, text, "BiliWatch", javax.swing.JOptionPane.INFORMATION_MESSAGE);
    }

    static Component spacer() {
        return javax.swing.Box.createHorizontalGlue();
    }

    static void paintBg(Graphics g, int w, int h) {
        Graphics2D g2 = (Graphics2D) g;
        java.awt.GradientPaint gp = new java.awt.GradientPaint(0, 0, new Color(0x17, 0x17, 0x1C),
                0, h, new Color(0x10, 0x10, 0x13));
        g2.setPaint(gp);
        g2.fillRect(0, 0, w, h);
    }

    static JLabel hline() {
        JPanel p = new JPanel();
        p.setBackground(new Color(0x2E, 0x2E, 0x35));
        p.setPreferredSize(new Dimension(1, 1));
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        JLabel holder = new JLabel();
        holder.setLayout(new java.awt.BorderLayout());
        holder.add(p);
        return holder;
    }

    static JLabel tag(String text, Color fg) {
        JLabel l = new JLabel(" " + text + " ");
        l.setForeground(fg);
        l.setFont(F.deriveFont(11f));
        l.setOpaque(true);
        l.setBackground(new Color(0x2A, 0x2A, 0x31));
        l.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
        l.setHorizontalAlignment(SwingConstants.CENTER);
        return l;
    }
}
