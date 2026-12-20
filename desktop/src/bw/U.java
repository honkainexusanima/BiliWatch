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
    /** 界面基准字号：设置里可选 13/14/16/18，重启后生效。 */
    static final int BASE = Math.max(12, Math.min(20, com.bili.watch.Prefs.getInt("ui_font", 14)));
    static final Font F = pickFont(BASE);
    static final Font FB = pickFont(BASE).deriveFont(Font.BOLD);

    /** 自绘圆角按钮：不依赖系统 L&F 的按钮皮肤，避免浅色系统主题下白底浅字看不清。 */
    static class RoundButton extends JButton {
        private Color fill;
        private boolean hover;

        RoundButton(String text, Color fill, Color fg) {
            super(text);
            this.fill = fill;
            setForeground(fg);
            setFont(F.deriveFont((float) BASE));
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setBorder(BorderFactory.createEmptyBorder(7, 13, 7, 13));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }
            });
        }

        void setFill(Color c) {
            this.fill = c;
            repaint();
        }

        Color fill() {
            return fill;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color c = fill == null ? CARD2 : fill;
            if (getModel().isPressed()) c = mix(c, Color.BLACK, 0.20f);
            else if (hover) c = mix(c, Color.WHITE, 0.12f);
            g2.setColor(c);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 11, 11);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    static Color mix(Color a, Color b, float f) {
        return new Color(
                Math.round(a.getRed() + (b.getRed() - a.getRed()) * f),
                Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * f),
                Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * f),
                a.getAlpha());
    }

    /** 统一改按钮底色（兼容普通 JButton 与自绘按钮）。 */
    static void fill(JButton b, Color c) {
        if (b instanceof RoundButton) ((RoundButton) b).setFill(c);
        else b.setBackground(c);
    }

    /** 封面缓存按字节记账，默认最多 16MB；一张 236×132 的 RGB 图约 93KB。 */
    private static final long MEM_BUDGET = 16L * 1024 * 1024;
    private static long memBytes;

    private static final Map<String, BufferedImage> MEM = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, BufferedImage> e) {
            long b = bytes(e.getValue());
            memBytes += b;
            while (memBytes > MEM_BUDGET && !isEmpty()) {
                Map.Entry<String, BufferedImage> old = entrySet().iterator().next();
                memBytes -= bytes(old.getValue());
                remove(old.getKey());
            }
            return false;
        }
    };

    static long bytes(BufferedImage i) {
        if (i == null) return 0;
        return (long) i.getWidth() * i.getHeight() * 4L;
    }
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
        JButton b = new RoundButton(text, CARD2, TEXT);
        b.setFont(F.deriveFont((float) BASE));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    static JButton accent(String text) {
        return new RoundButton(text, ACCENT, Color.WHITE);
    }

    static JButton flat(String text) {
        return new RoundButton(text, new Color(0x22, 0x22, 0x28), SUB);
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

    /**
     * 按目标尺寸做子采样解码：不在内存里铺开 1080P / 4K 原图，
     * 大图（列表封面）峰值能降一个数量级，画质仍然够看。
     */
    static BufferedImage readScaled(java.net.HttpURLConnection c, int w, int h) {
        try (javax.imageio.stream.ImageInputStream in = ImageIO.createImageInputStream(c.getInputStream())) {
            if (in == null) return null;
            java.util.Iterator<javax.imageio.ImageReader> it = ImageIO.getImageReaders(in);
            if (!it.hasNext()) return null;
            javax.imageio.ImageReader r = it.next();
            try {
                r.setInput(in, true, true);
                int sw = r.getWidth(0), sh = r.getHeight(0);
                int sub = 1;
                if (sw > 0 && sh > 0) {
                    sub = Math.max(1, Math.min(sw / Math.max(1, w), sh / Math.max(1, h)) / 2);
                }
                javax.imageio.ImageReadParam p = r.getDefaultReadParam();
                if (sub > 1) p.setSourceSubsampling(sub, sub, 0, 0);
                return r.read(0, p);
            } finally {
                r.dispose();
            }
        } catch (Throwable t) {
            return null;
        }
    }

    static BufferedImage rounded(BufferedImage src, int w, int h, int arc) {
        if (src == null) return null;
        boolean round = arc >= w;               // 头像这种圆形保留透明角
        BufferedImage out = new BufferedImage(w, h,
                round ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        if (!round) {
            g.setColor(CARD2);
            g.fillRect(0, 0, w, h);
        }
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
                BufferedImage raw = readScaled(c, w, h);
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

    /** 圆形字母头像：没有封面时用标题首字，避免和视频的播放三角占位混淆。 */
    static JLabel avatar(String text, int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(CARD2);
        g.fillOval(0, 0, size, size);
        String ch = (text == null || text.trim().isEmpty()) ? "?" : text.trim().substring(0, 1);
        g.setColor(ACCENT);
        g.setFont(FB.deriveFont((float) Math.round(size * 0.42)));
        java.awt.FontMetrics fm = g.getFontMetrics();
        int w = fm.stringWidth(ch);
        g.drawString(ch, (size - w) / 2, (size + fm.getAscent() - fm.getDescent()) / 2);
        g.dispose();
        JLabel l = new JLabel(new ImageIcon(img));
        l.setAlignmentX(javax.swing.JComponent.LEFT_ALIGNMENT);
        Dimension d = new Dimension(size, size);
        l.setPreferredSize(d);
        l.setMinimumSize(d);
        l.setMaximumSize(d);
        return l;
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

    // 窗口位置/尺寸记忆（偏好存 "x,y,w,h"）
    static void saveBounds(String key, java.awt.Window w) {
        try {
            java.awt.Rectangle r = w.getBounds();
            com.bili.watch.Prefs.set("win_" + key, r.x + "," + r.y + "," + r.width + "," + r.height);
        } catch (Throwable ignored) {
        }
    }

    static java.awt.Rectangle bounds(String key) {
        try {
            String v = com.bili.watch.Prefs.get("win_" + key, "");
            if (v == null || v.trim().isEmpty()) return null;
            String[] p = v.split(",");
            if (p.length != 4) return null;
            return new java.awt.Rectangle(Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim()),
                    Integer.parseInt(p[2].trim()), Integer.parseInt(p[3].trim()));
        } catch (Throwable t) {
            return null;
        }
    }
}
