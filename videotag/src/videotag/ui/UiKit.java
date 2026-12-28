package videotag.ui;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.BasicSliderUI;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.RoundRectangle2D;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** 自绘深色 UI 组件集合。 */
public final class UiKit {

    private UiKit() {
    }

    public static void aa(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    }

    /**
     * 把内容严格裁剪在可见区域内。
     * Swing 默认不会裁剪子组件，滚动时缩略图会越过视口画到上方工具栏/标题栏上。
     */
    private static final class ClipViewport extends JViewport {
        @Override
        protected void paintChildren(Graphics g0) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;
            Graphics2D g = (Graphics2D) g0.create();
            g.clipRect(0, 0, w, h);
            super.paintChildren(g);
            g.dispose();
        }
    }

    public static JLabel label(String text, float size, Color color, boolean bold) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.font(size, bold));
        l.setForeground(color);
        return l;
    }

    public static JLabel label(String text, float size, Color color) {
        return label(text, size, color, false);
    }

    public static JLabel muted(String text, float size) {
        return label(text, size, Theme.MUTED, false);
    }

    /** 自动换行的富文本标签（用于长文件名/路径），\\n 会转成 <br>。 */
    public static JLabel html(String text, float size, Color color, boolean bold, int width) {
        String esc = text == null ? "" : text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        esc = esc.replace("\r\n", "\n").replace("\n", "<br>");
        JLabel l = new JLabel("<html><table width='" + width + "'><tr><td>" + esc + "</td></tr></table></html>");
        l.setFont(Theme.font(size, bold));
        l.setForeground(color);
        return l;
    }

    public static JComponent hline() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setPreferredSize(new Dimension(1, 1));
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        p.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.LINE));
        return p;
    }

    public static String ellipsize(FontMetrics fm, String s, int maxWidth) {
        if (s == null) return "";
        if (maxWidth <= 0) return "";
        if (fm.stringWidth(s) <= maxWidth) return s;
        String dots = "…";
        int i = s.length();
        while (i > 0 && fm.stringWidth(s.substring(0, i) + dots) > maxWidth) i--;
        return i <= 0 ? dots : s.substring(0, i) + dots;
    }

    public static void drawEllipsis(Graphics2D g, String s, int x, int y, int maxWidth) {
        g.drawString(ellipsize(g.getFontMetrics(), s, maxWidth), x, y);
    }

    // ------------------------------------------------------------- 面板

    public static class RoundedPanel extends JPanel {
        private int radius;
        private Color fill;
        private Color border;
        private int borderWidth = 1;

        public RoundedPanel(int radius, Color fill, Color border) {
            this.radius = radius;
            this.fill = fill;
            this.border = border;
            setOpaque(false);
        }

        public void setRadius(int r) {
            this.radius = r;
            repaint();
        }

        public void setFill(Color c) {
            this.fill = c;
            repaint();
        }

        public void setBorderColor(Color c) {
            this.border = c;
            repaint();
        }

        public void setBorderWidth(int w) {
            this.borderWidth = w;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            int w = getWidth();
            int h = getHeight();
            if (fill != null) {
                g.setColor(fill);
                g.fill(new RoundRectangle2D.Double(0, 0, w, h, radius, radius));
            }
            if (border != null && borderWidth > 0) {
                g.setColor(border);
                g.setStroke(new BasicStroke(borderWidth));
                g.draw(new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, radius, radius));
            }
            g.dispose();
            super.paintComponent(g0);
        }
    }

    public static RoundedPanel panel(int radius, Color fill, Color border) {
        return new RoundedPanel(radius, fill, border);
    }

    // ------------------------------------------------------------- 按钮

    public static class FlatButton extends JButton {
        private Color bg;
        private Color fg;
        private Color hover;
        private Color pressColor;
        private Color borderColor;
        private int radius = 8;
        private String icon;
        private int iconSize = 15;
        private int padX = 14;

        public FlatButton(String text, Color bg, Color fg, Color hover) {
            super(text);
            this.bg = bg;
            this.fg = fg;
            this.hover = hover;
            this.pressColor = hover == null ? bg : hover.darker();
            setFont(Theme.font(13f, false));
            setForeground(fg);
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setBorder(new EmptyBorder(0, 0, 0, 0));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setRolloverEnabled(true);
        }

        public FlatButton icon(String iconName) {
            this.icon = iconName;
            return this;
        }

        public FlatButton radius(int r) {
            this.radius = r;
            return this;
        }

        public FlatButton border(Color c) {
            this.borderColor = c;
            return this;
        }

        public FlatButton compact() {
            this.padX = 10;
            return this;
        }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(getFont());
            int tw = getText() == null ? 0 : fm.stringWidth(getText());
            int iw = icon == null ? 0 : iconSize + 7;
            return new Dimension(tw + iw + padX * 2, 32);
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }

        @Override
        public Dimension getMaximumSize() {
            return getPreferredSize();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            int w = getWidth();
            int h = getHeight();
            Color fill = bg;
            if (!isEnabled()) {
                fill = Theme.alpha(fill == null ? Theme.SURFACE_3 : fill, 70);
            } else if (getModel().isPressed()) {
                fill = pressColor;
            } else if (getModel().isRollover()) {
                fill = hover;
            }
            if (fill != null) {
                g.setColor(fill);
                g.fill(new RoundRectangle2D.Double(0, 0, w, h, radius, radius));
            }
            if (borderColor != null) {
                g.setColor(borderColor);
                g.draw(new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, radius, radius));
            }
            FontMetrics fm = g.getFontMetrics(getFont());
            String text = getText() == null ? "" : getText();
            int tw = fm.stringWidth(text);
            int iw = icon == null ? 0 : iconSize + 7;
            int startX = Math.max(padX, (w - (tw + iw)) / 2);
            int baseY = (h - fm.getHeight()) / 2 + fm.getAscent();
            if (icon != null) {
                Icons.draw(g, icon, startX + iconSize / 2.0, h / 2.0, iconSize, isEnabled() ? fg : Theme.MUTED);
                startX += iw;
            }
            g.setColor(isEnabled() ? fg : Theme.alpha(fg, 120));
            g.setFont(getFont());
            g.drawString(text, startX, baseY);
            g.dispose();
        }
    }

    public static FlatButton primary(String text) {
        return new FlatButton(text, Theme.ACCENT, Color.WHITE, Theme.ACCENT_HI);
    }

    public static FlatButton ghost(String text) {
        FlatButton b = new FlatButton(text, Theme.alpha(Theme.SURFACE_3, 120), Theme.TEXT_2, Theme.SURFACE_3);
        b.border(Theme.LINE);
        return b;
    }

    public static FlatButton subtle(String text) {
        return new FlatButton(text, Theme.SURFACE_3, Theme.TEXT, Theme.LINE_HI);
    }

    public static FlatButton danger(String text) {
        return new FlatButton(text, Theme.alpha(Theme.DANGER, 40), Theme.DANGER, Theme.alpha(Theme.DANGER, 70));
    }

    public static JButton iconButton(String icon, String tooltip) {
        JButton b = new JButton() {
            private boolean hover;

            {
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

            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                aa(g);
                if (hover) {
                    g.setColor(Theme.alpha(Theme.SURFACE_3, 200));
                    g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 8, 8));
                }
                Icons.draw(g, icon, getWidth() / 2.0, getHeight() / 2.0, 16, Theme.TEXT_2);
                g.dispose();
            }
        };
        b.setPreferredSize(new Dimension(30, 28));
        b.setOpaque(false);
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setToolTipText(tooltip);
        return b;
    }

    // ------------------------------------------------------------- 标签胶囊

    public static class Chip extends JComponent {
        private final String text;
        private final Color color;
        private boolean selected;
        private boolean hover;
        private final Runnable onClick;
        private int h = 26;
        private Font font = Theme.font(12f, false);

        public Chip(String text, Color color, boolean selected, Runnable onClick) {
            this.text = text == null ? "" : text;
            this.color = color;
            this.selected = selected;
            this.onClick = onClick;
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (onClick != null) onClick.run();
                }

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

        public void setSelectedState(boolean s) {
            this.selected = s;
            repaint();
        }

        /** 胶囊上的文字（自检脚本按文字定位按钮用）。 */
        public String text() {
            return text;
        }

        public boolean isSelectedState() {
            return selected;
        }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(font);
            return new Dimension(fm.stringWidth(text) + 22, h);
        }

        @Override
        public Dimension getMaximumSize() {
            return getPreferredSize();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            int w = getWidth();
            int hh = getHeight();
            if (selected) {
                g.setColor(Theme.alpha(color, 45));
                g.fill(new RoundRectangle2D.Double(0, 0, w, hh, hh, hh));
                g.setColor(Theme.alpha(color, 190));
                g.draw(new RoundRectangle2D.Double(0.5, 0.5, w - 1, hh - 1, hh, hh));
            } else {
                g.setColor(hover ? Theme.SURFACE_3 : Theme.alpha(Theme.SURFACE_3, 150));
                g.fill(new RoundRectangle2D.Double(0, 0, w, hh, hh, hh));
                g.setColor(hover ? Theme.LINE_HI : Theme.LINE);
                g.draw(new RoundRectangle2D.Double(0.5, 0.5, w - 1, hh - 1, hh, hh));
            }
            g.setFont(font);
            FontMetrics fm = g.getFontMetrics();
            g.setColor(selected ? color : Theme.TEXT_2);
            g.drawString(text, (w - fm.stringWidth(text)) / 2, (hh - fm.getHeight()) / 2 + fm.getAscent());
            g.dispose();
        }
    }

    public static Chip chip(String text, Color color, boolean selected, Runnable onClick) {
        return new Chip(text, color, selected, onClick);
    }

    /** 单行省略号文本（HTML 标签在窄列里高度计算不稳，这里自己画）。 */
    public static class EllipsisLabel extends JComponent {
        private String text;
        private final Color color;

        public EllipsisLabel(String text, float size, Color color, boolean bold) {
            this.text = text == null ? "" : text;
            this.color = color;
            setFont(Theme.font(size, bold));
            int h = Math.round(size) + 7;
            setPreferredSize(new Dimension(20, h));
            setMinimumSize(new Dimension(10, h));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, h));
        }

        public void setText(String t) {
            this.text = t == null ? "" : t;
            repaint();
        }

        public String getText() {
            return text;
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            return d;
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            g.setFont(getFont());
            g.setColor(color);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(ellipsize(fm, text, getWidth()), 0, fm.getAscent());
            g.dispose();
        }
    }

    public static EllipsisLabel ellipsis(String text, float size, Color color, boolean bold) {
        return new EllipsisLabel(text, size, color, bold);
    }

    /** 不参与点击的小胶囊（用于展示）。 */
    public static class Pill extends JComponent {
        private final String text;
        private final Color fg;
        private final Color bg;

        public Pill(String text, Color fg, Color bg) {
            this.text = text == null ? "" : text;
            this.fg = fg;
            this.bg = bg;
            setFont(Theme.font(11f));
        }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(Theme.font(11f));
            return new Dimension(fm.stringWidth(text) + 16, 20);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            g.setColor(bg);
            g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 10, 10));
            g.setFont(Theme.font(11f));
            FontMetrics fm = g.getFontMetrics();
            g.setColor(fg);
            g.drawString(text, 8, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            g.dispose();
        }
    }

    public static Pill pill(String text, Color fg, Color bg) {
        return new Pill(text, fg, bg);
    }

    // ------------------------------------------------------------- 布局

    public static class WrapLayout implements LayoutManager {
        private final int hgap;
        private final int vgap;

        public WrapLayout(int hgap, int vgap) {
            this.hgap = hgap;
            this.vgap = vgap;
        }

        @Override
        public void addLayoutComponent(String name, Component comp) {
        }

        @Override
        public void removeLayoutComponent(Component comp) {
        }

        @Override
        public Dimension preferredLayoutSize(Container target) {
            return layoutSize(target, true);
        }

        @Override
        public Dimension minimumLayoutSize(Container target) {
            Dimension d = layoutSize(target, false);
            d.width = Math.max(10, d.width - hgap);
            return d;
        }

        private Dimension layoutSize(Container target, boolean preferred) {
            synchronized (target.getTreeLock()) {
                int targetWidth = target.getWidth();
                Container c = target;
                while (targetWidth == 0 && c.getParent() != null) {
                    c = c.getParent();
                    targetWidth = c.getWidth();
                }
                if (targetWidth == 0) targetWidth = 900;
                Insets insets = target.getInsets();
                int maxWidth = targetWidth - (insets.left + insets.right + hgap * 2);
                int rowWidth = 0;
                int rowHeight = 0;
                int totalH = 0;
                int maxRowW = 0;
                for (int i = 0; i < target.getComponentCount(); i++) {
                    Component m = target.getComponent(i);
                    if (!m.isVisible()) continue;
                    Dimension d = preferred ? m.getPreferredSize() : m.getMinimumSize();
                    if (rowWidth > 0 && rowWidth + hgap + d.width > maxWidth) {
                        totalH += rowHeight + vgap;
                        maxRowW = Math.max(maxRowW, rowWidth);
                        rowWidth = 0;
                        rowHeight = 0;
                    }
                    if (rowWidth > 0) rowWidth += hgap;
                    rowWidth += d.width;
                    rowHeight = Math.max(rowHeight, d.height);
                }
                totalH += rowHeight;
                maxRowW = Math.max(maxRowW, rowWidth);
                return new Dimension(maxRowW + hgap * 2 + insets.left + insets.right,
                        totalH + vgap * 2 + insets.top + insets.bottom);
            }
        }

        @Override
        public void layoutContainer(Container target) {
            synchronized (target.getTreeLock()) {
                Insets insets = target.getInsets();
                int maxWidth = target.getWidth() - (insets.left + insets.right + hgap * 2);
                int x = insets.left + hgap;
                int y = insets.top + vgap;
                int rowHeight = 0;
                for (int i = 0; i < target.getComponentCount(); i++) {
                    Component m = target.getComponent(i);
                    if (!m.isVisible()) continue;
                    Dimension d = m.getPreferredSize();
                    if (x > insets.left + hgap && x + d.width > insets.left + hgap + maxWidth) {
                        x = insets.left + hgap;
                        y += rowHeight + vgap;
                        rowHeight = 0;
                    }
                    m.setBounds(x, y, d.width, d.height);
                    x += d.width + hgap;
                    rowHeight = Math.max(rowHeight, d.height);
                }
            }
        }
    }

    /**
     * 自动换行的容器。
     * <p>
     * 与“用 LayoutManager 计算 preferredSize”不同，这里自己按<b>当前可用宽度</b>排布：
     * 首选宽度 = min(内容自然宽度, 父容器可用宽度)，高度按同样的宽度算出来。
     * 这样窗口从最大化切回小窗、或从宽屏进入文件夹时，内容不会沿用旧的（更宽的）宽度，
     * 否则 WrapLayout 会把列数算多，右侧那一列被裁掉（表现为“文件夹显示不全”）。
     */
    public static class WrapPanel extends JPanel implements Scrollable {
        private final int hgap;
        private final int vgap;

        public WrapPanel() {
            this(10, 10);
        }

        public WrapPanel(int hgap, int vgap) {
            super(null);
            this.hgap = hgap;
            this.vgap = vgap;
            setOpaque(false);
        }

        /** 可供排布的宽度：优先跟随父容器（滚动视口宽度），父容器还没布局时退回自身宽度。 */
        private int availableWidth() {
            Insets in = getInsets();
            int w = getParent() != null ? getParent().getWidth() : 0;
            if (w <= 0) w = getWidth();
            int usable = w - in.left - in.right;
            return usable > 0 ? usable : 0;
        }

        private int naturalWidth() {
            Insets in = getInsets();
            int rowW = 0;
            for (Component m : getComponents()) {
                if (!m.isVisible()) continue;
                if (rowW > 0) rowW += hgap;
                rowW += m.getPreferredSize().width;
            }
            return rowW + hgap * 2 + in.left + in.right;
        }

        private int contentLimit(int width) {
            Insets in = getInsets();
            return Math.max(40, width - in.left - in.right - hgap * 2);
        }

        /** 在给定宽度下按行排列，返回总高度。 */
        private int heightFor(int width) {
            Insets in = getInsets();
            int limit = contentLimit(width);
            int rowW = 0;
            int rowH = 0;
            int y = in.top + vgap;
            for (Component m : getComponents()) {
                if (!m.isVisible()) continue;
                Dimension d = m.getPreferredSize();
                if (rowW > 0 && rowW + hgap + d.width > limit) {
                    y += rowH + vgap;
                    rowW = 0;
                    rowH = 0;
                }
                if (rowW > 0) rowW += hgap;
                rowW += d.width;
                rowH = Math.max(rowH, d.height);
            }
            return y + rowH + vgap + in.bottom;
        }

        @Override
        public Dimension getPreferredSize() {
            int avail = availableWidth();
            int nat = naturalWidth();
            int w = avail > 0 ? Math.min(nat, avail) : nat;
            return new Dimension(Math.max(1, w), heightFor(Math.max(1, w)));
        }

        @Override
        public Dimension getMinimumSize() {
            int w = Math.max(40, Math.min(naturalWidth(), availableWidth()));
            return new Dimension(w, heightFor(w));
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE);
        }

        @Override
        public void doLayout() {
            Insets in = getInsets();
            int width = getWidth() > 0 ? getWidth() : getPreferredSize().width;
            int limit = contentLimit(width);
            int x = in.left + hgap;
            int y = in.top + vgap;
            int startX = x;
            int rowH = 0;
            for (Component m : getComponents()) {
                if (!m.isVisible()) continue;
                Dimension d = m.getPreferredSize();
                if (x > startX && x + d.width > startX + limit) {
                    x = startX;
                    y += rowH + vgap;
                    rowH = 0;
                }
                m.setBounds(x, y, d.width, d.height);
                x += d.width + hgap;
                rowH = Math.max(rowH, d.height);
            }
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 24;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return visibleRect.height;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    public static JPanel column() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        return p;
    }

    /** 纵向排列且宽度跟随滚动视口的容器。 */
    public static class ScrollColumn extends JPanel implements Scrollable {
        public ScrollColumn() {
            setOpaque(false);
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 28;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return Math.max(60, visibleRect.height - 40);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    public static ScrollColumn scrollColumn() {
        return new ScrollColumn();
    }

    /** 宽度跟随视口、高度随内容增长的普通布局容器。 */
    public static class FillPanel extends JPanel implements Scrollable {
        public FillPanel(LayoutManager lm) {
            super(lm);
            setOpaque(false);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 28;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return Math.max(60, visibleRect.height - 40);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    public static FillPanel fillPanel(LayoutManager lm) {
        return new FillPanel(lm);
    }

    public static JPanel row(int gap) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, gap, 0));
        p.setOpaque(false);
        return p;
    }

    // ------------------------------------------------------------- 输入框

    public static class DarkField extends JTextField {
        private final String placeholder;

        public DarkField(String placeholder) {
            this.placeholder = placeholder;
            setOpaque(false);
            setBorder(new EmptyBorder(8, 12, 8, 12));
            setFont(Theme.font(13f));
            setForeground(Theme.TEXT);
            setCaretColor(Theme.ACCENT);
            setSelectionColor(Theme.alpha(Theme.ACCENT, 130));
            setSelectedTextColor(Color.WHITE);
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            return new Dimension(d.width, 34);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            g.setColor(Theme.SURFACE_3);
            g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 8, 8));
            g.setColor(hasFocus() ? Theme.alpha(Theme.ACCENT, 160) : Theme.LINE);
            g.draw(new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, 8, 8));
            g.dispose();
            super.paintComponent(g0);
            if (getText().isEmpty() && placeholder != null) {
                Graphics2D g2 = (Graphics2D) g0.create();
                aa(g2);
                g2.setFont(getFont());
                g2.setColor(Theme.alpha(Theme.MUTED, 200));
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(placeholder, getInsets().left, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
                g2.dispose();
            }
        }
    }

    public static class DarkArea extends JTextArea {
        public DarkArea() {
            setOpaque(false);
            setLineWrap(true);
            setWrapStyleWord(true);
            setFont(Theme.font(13f));
            setForeground(Theme.TEXT);
            setCaretColor(Theme.ACCENT);
            setSelectionColor(Theme.alpha(Theme.ACCENT, 130));
            setSelectedTextColor(Color.WHITE);
            setBorder(new EmptyBorder(8, 10, 8, 10));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            g.setColor(Theme.SURFACE_3);
            g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 8, 8));
            g.dispose();
            super.paintComponent(g0);
        }
    }

    // ------------------------------------------------------------- 滚动

    public static class ThinScrollBarUI extends BasicScrollBarUI {
        @Override
        protected JButton createDecreaseButton(int orientation) {
            return zeroButton();
        }

        @Override
        protected JButton createIncreaseButton(int orientation) {
            return zeroButton();
        }

        private JButton zeroButton() {
            JButton b = new JButton();
            Dimension zero = new Dimension(0, 0);
            b.setPreferredSize(zero);
            b.setMinimumSize(zero);
            b.setMaximumSize(zero);
            b.setBorder(BorderFactory.createEmptyBorder());
            return b;
        }

        @Override
        protected void paintTrack(Graphics g, JComponent c, Rectangle trackBounds) {
        }

        @Override
        protected void paintThumb(Graphics g0, JComponent c, Rectangle r) {
            if (r.width <= 0 || r.height <= 0) return;
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            boolean hover = isThumbRollover();
            g.setColor(hover ? Theme.alpha(Theme.MUTED, 190) : Theme.alpha(Theme.MUTED, 110));
            int w = 6;
            int x = r.x + (r.width - w) / 2;
            g.fill(new RoundRectangle2D.Double(x, r.y + 2, w, Math.max(8, r.height - 4), w, w));
            g.dispose();
        }
    }

    public static JScrollPane scroll(Component view) {
        JScrollPane sp = new JScrollPane();
        sp.setViewport(new ClipViewport());
        sp.setViewportView(view);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        // 内容半透明时 BLIT 模式会留下图片残影（滑动后串到工具栏区域），改用 SIMPLE 模式
        sp.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.getVerticalScrollBar().setUnitIncrement(28);
        sp.getVerticalScrollBar().setOpaque(false);
        sp.getVerticalScrollBar().setPreferredSize(new Dimension(10, 0));
        sp.getVerticalScrollBar().setUI(new ThinScrollBarUI());
        JScrollBar h = sp.getHorizontalScrollBar();
        h.setOpaque(false);
        h.setPreferredSize(new Dimension(0, 10));
        h.setUI(new ThinScrollBarUI());
        return sp;
    }

    /** 按住鼠标中键上下拖动 = 滚动，行为与浏览器一致。 */
    public static void middleDrag(Component target, JScrollPane sp) {
        if (target == null || sp == null) return;
        MouseAdapter adapter = new MouseAdapter() {
            private int lastY;

            @Override
            public void mousePressed(MouseEvent e) {
                lastY = e.getYOnScreen();
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if ((e.getModifiersEx() & MouseEvent.BUTTON2_DOWN_MASK) == 0) return;
                JScrollBar bar = sp.getVerticalScrollBar();
                int y = e.getYOnScreen();
                bar.setValue(bar.getValue() + (lastY - y));
                lastY = y;
            }
        };
        target.addMouseListener(adapter);
        target.addMouseMotionListener(adapter);
    }

    /** 让整个滚动区域（含视口与内容）都支持中键拖动。 */
    public static void middleDragScroll(JScrollPane sp) {
        if (sp == null) return;
        middleDrag(sp, sp);
        middleDrag(sp.getViewport(), sp);
        Component view = sp.getViewport().getView();
        if (view != null) middleDrag(view, sp);
    }

    // ------------------------------------------------------------- 菜单

    public static JMenuItem menuItem(String text, Runnable action) {
        JMenuItem mi = new JMenuItem(text);
        mi.setFont(Theme.font(13f));
        mi.setForeground(Theme.TEXT);
        mi.setBackground(Theme.SURFACE_2);
        mi.setBorder(new EmptyBorder(7, 14, 7, 16));
        mi.setOpaque(true);
        mi.addActionListener(e -> {
            if (action != null) action.run();
        });
        return mi;
    }

    /** 自绘深色滑杆（避免依赖系统 L&F 外观）。 */
    public static class MiniSlider extends JComponent {
        private final int min;
        private final int max;
        private int value;
        private final List<Runnable> listeners = new ArrayList<>();
        private boolean dragging;

        public MiniSlider(int min, int max, int value) {
            this.min = min;
            this.max = Math.max(min + 1, max);
            this.value = Math.max(min, Math.min(this.max, value));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(300, 24));
            MouseAdapter h = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    dragging = true;
                    applyFromX(e.getX());
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    if (dragging) applyFromX(e.getX());
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    dragging = false;
                }
            };
            addMouseListener(h);
            addMouseMotionListener(h);
        }

        private void applyFromX(int x) {
            int pad = 9;
            int w = Math.max(1, getWidth() - pad * 2);
            double ratio = Math.max(0, Math.min(1, (x - pad) / (double) w));
            int nv = min + (int) Math.round(ratio * (max - min));
            if (nv != value) {
                value = nv;
                repaint();
                for (Runnable r : new ArrayList<>(listeners)) r.run();
            }
        }

        public int getValue() {
            return value;
        }

        public void setValue(int v) {
            int nv = Math.max(min, Math.min(max, v));
            if (nv != value) {
                value = nv;
                repaint();
                for (Runnable r : new ArrayList<>(listeners)) r.run();
            }
        }

        public void onChange(Runnable r) {
            listeners.add(r);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            int pad = 9;
            int w = Math.max(1, getWidth() - pad * 2);
            int cy = getHeight() / 2;
            g.setColor(Theme.SURFACE_3);
            g.fill(new RoundRectangle2D.Double(pad, cy - 2, w, 4, 4, 4));
            double ratio = (value - min) / (double) (max - min);
            int filled = (int) Math.round(w * ratio);
            if (filled > 0) {
                g.setColor(Theme.ACCENT);
                g.fill(new RoundRectangle2D.Double(pad, cy - 2, filled, 4, 4, 4));
            }
            int cx = pad + filled;
            g.setColor(Theme.alpha(Theme.ACCENT, 80));
            g.fill(new java.awt.geom.Ellipse2D.Double(cx - 9, cy - 9, 18, 18));
            g.setColor(Color.WHITE);
            g.fill(new java.awt.geom.Ellipse2D.Double(cx - 5, cy - 5, 10, 10));
            g.dispose();
        }
    }

    public static void styleMenu(JPopupMenu menu) {
        menu.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.LINE_HI),
                new EmptyBorder(5, 0, 5, 0)));
        menu.setBackground(Theme.SURFACE_2);
        menu.setOpaque(true);
        menu.setFont(Theme.font(13f));
    }

    // ------------------------------------------------------------- 侧栏条目

    public static class NavItem extends JComponent {
        private final String text;
        private final String icon;
        private final Runnable onClick;
        private final int count;
        private boolean selected;
        private boolean hover;
        private Color accent = Theme.ACCENT;
        private final Font font = Theme.font(13f, false);
        private java.util.function.Consumer<MouseEvent> onContext;
        private boolean dropHover;

        public NavItem(String text, String icon, int count, boolean selected, Runnable onClick) {
            this.text = text;
            this.icon = icon;
            this.count = count;
            this.selected = selected;
            this.onClick = onClick;
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (e.getButton() == MouseEvent.BUTTON1 && onClick != null) onClick.run();
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    maybeContext(e);
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    maybeContext(e);
                }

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

        private void maybeContext(MouseEvent e) {
            if (onContext != null && e.isPopupTrigger()) onContext.accept(e);
        }

        /** 右键菜单回调：仅处理右键，不会触发左键导航。 */
        public NavItem onContextMenu(java.util.function.Consumer<MouseEvent> handler) {
            this.onContext = handler;
            return this;
        }

        /**
         * 让条目接受「把视频/文件夹拖到这里」的操作。
         * 只接受应用内部的 {@link TagDrag#FLAVOR}，系统文件拖拽不会被误吞。
         */
        public NavItem onTagDrop(java.util.function.Consumer<TagDrag.Payload> handler) {
            if (handler == null) {
                setDropTarget(null);
                return this;
            }
            setDropTarget(new java.awt.dnd.DropTarget(this, java.awt.dnd.DnDConstants.ACTION_COPY,
                    new java.awt.dnd.DropTargetAdapter() {
                        @Override
                        public void dragEnter(java.awt.dnd.DropTargetDragEvent e) {
                            if (!TagDrag.accepts(e)) {
                                e.rejectDrag();
                                setDropHover(false);
                                return;
                            }
                            setDropHover(true);
                            e.acceptDrag(java.awt.dnd.DnDConstants.ACTION_COPY);
                        }

                        @Override
                        public void dragOver(java.awt.dnd.DropTargetDragEvent e) {
                            if (!TagDrag.accepts(e)) {
                                e.rejectDrag();
                                setDropHover(false);
                                return;
                            }
                            setDropHover(true);
                            e.acceptDrag(java.awt.dnd.DnDConstants.ACTION_COPY);
                        }

                        @Override
                        public void dragExit(java.awt.dnd.DropTargetEvent e) {
                            setDropHover(false);
                        }

                        @Override
                        public void drop(java.awt.dnd.DropTargetDropEvent e) {
                            setDropHover(false);
                            if (!TagDrag.accepts(e)) {
                                e.rejectDrop();
                                return;
                            }
                            try {
                                e.acceptDrop(java.awt.dnd.DnDConstants.ACTION_COPY);
                                Object payload = e.getTransferable().getTransferData(TagDrag.FLAVOR);
                                if (payload instanceof TagDrag.Payload) {
                                    handler.accept((TagDrag.Payload) payload);
                                }
                                e.dropComplete(true);
                            } catch (Exception ex) {
                                e.dropComplete(false);
                            }
                        }
                    }, true));
            return this;
        }

        private void setDropHover(boolean on) {
            if (dropHover == on) return;
            dropHover = on;
            repaint();
        }

        public NavItem accent(Color c) {
            this.accent = c;
            return this;
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, 34);
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(180, 34);
        }

        @Override
        public Dimension getMinimumSize() {
            return new Dimension(60, 34);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            int w = getWidth();
            int h = getHeight();
            if (dropHover) {
                // 拖拽落点高亮：淡色底 + 强调色描边，松手即打标
                g.setColor(Theme.alpha(Theme.ACCENT, 46));
                g.fill(new RoundRectangle2D.Double(0, 0, w, h, 8, 8));
                g.setStroke(new BasicStroke(1.6f));
                g.setColor(Theme.ACCENT);
                g.draw(new RoundRectangle2D.Double(0.8, 0.8, w - 1.6, h - 1.6, 8, 8));
            } else if (selected) {
                g.setColor(Theme.alpha(accent, 38));
                g.fill(new RoundRectangle2D.Double(0, 0, w, h, 8, 8));
                g.setColor(accent);
                g.fill(new RoundRectangle2D.Double(0, 8, 3, h - 16, 3, 3));
            } else if (hover) {
                g.setColor(Theme.alpha(Theme.SURFACE_3, 180));
                g.fill(new RoundRectangle2D.Double(0, 0, w, h, 8, 8));
            }
            Color fg = selected ? Theme.TEXT : Theme.TEXT_2;
            if (icon != null) {
                Icons.draw(g, icon, 16, h / 2.0, 15, selected ? accent : Theme.MUTED);
            }
            g.setFont(font);
            g.setColor(fg);
            FontMetrics fm = g.getFontMetrics();
            int tx = icon == null ? 12 : 32;
            String t = ellipsize(fm, text, w - tx - (count >= 0 ? 44 : 14));
            g.drawString(t, tx, (h - fm.getHeight()) / 2 + fm.getAscent());
            if (count >= 0) {
                String c = String.valueOf(count);
                g.setColor(Theme.alpha(Theme.MUTED, 220));
                g.setFont(Theme.font(11f));
                FontMetrics fm2 = g.getFontMetrics();
                g.drawString(c, w - fm2.stringWidth(c) - 12, (h - fm2.getHeight()) / 2 + fm2.getAscent());
            }
            g.dispose();
        }
    }

    public static class SectionTitle extends JComponent {
        private final String text;

        public SectionTitle(String text) {
            this.text = text;
            setAlignmentX(Component.LEFT_ALIGNMENT);
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, 30);
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(100, 30);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            g.setFont(Theme.font(11f, true));
            g.setColor(Theme.alpha(Theme.MUTED, 200));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(text, 4, getHeight() - 8);
            g.dispose();
        }
    }

    public static class Spacer extends JComponent {
        private final int h;

        public Spacer(int h) {
            this.h = h;
            setAlignmentX(Component.LEFT_ALIGNMENT);
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, h);
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(1, h);
        }
    }

    // ------------------------------------------------------------- 表单

    public static class Form extends JPanel {
        public Form() {
            setOpaque(false);
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBorder(new EmptyBorder(4, 0, 0, 0));
        }

        public Form add(String labelText, JComponent comp) {
            JLabel l = label(labelText, 12f, Theme.MUTED, false);
            l.setAlignmentX(Component.LEFT_ALIGNMENT);
            add(l);
            add(Box.createVerticalStrut(6));
            comp.setAlignmentX(Component.LEFT_ALIGNMENT);
            if (comp instanceof JComponent) {
                Dimension pref = comp.getPreferredSize();
                comp.setMaximumSize(new Dimension(Integer.MAX_VALUE, pref.height));
            }
            add(comp);
            add(Box.createVerticalStrut(14));
            return this;
        }

        public Form hint(String text) {
            JLabel l = muted(text, 11f);
            l.setAlignmentX(Component.LEFT_ALIGNMENT);
            add(l);
            add(Box.createVerticalStrut(12));
            return this;
        }

        public Form row(JComponent... comps) {
            JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            p.setOpaque(false);
            p.setAlignmentX(Component.LEFT_ALIGNMENT);
            for (JComponent c : comps) p.add(c);
            Dimension pref = p.getPreferredSize();
            p.setMaximumSize(new Dimension(Integer.MAX_VALUE, pref.height));
            add(p);
            add(Box.createVerticalStrut(14));
            return this;
        }

        public Form space(int px) {
            add(Box.createVerticalStrut(px));
            return this;
        }
    }

    // ------------------------------------------------------------- 弹窗

    public static class DarkDialog extends JDialog {
        private final RoundedPanel root;
        private final JPanel body;
        private Point dragOffset;

        public DarkDialog(Window owner, String title) {
            this(owner, title, 0, 0, false);
        }

        public DarkDialog(Window owner, String title, int w, int h) {
            this(owner, title, w, h, false);
        }

        /**
         * @param decorated true 时使用系统标题栏（输入类弹窗用它，保证输入法/焦点绝对正常）
         */
        public DarkDialog(Window owner, String title, int w, int h, boolean decorated) {
            super(owner, ModalityType.APPLICATION_MODAL);
            setTitle(title);
            setUndecorated(!decorated);
            // 关键：不使用逐像素透明窗口。透明窗口在部分显卡/远程桌面上会导致
            // 弹窗不刷新、内容发黑，输入法候选框异常。
            setBackground(Theme.SURFACE);
            setAutoRequestFocus(true);
            root = new RoundedPanel(decorated ? 0 : 14, Theme.SURFACE, decorated ? null : Theme.LINE_HI);
            root.setLayout(new BorderLayout());
            root.setBorder(new EmptyBorder(1, 1, 1, 1));

            if (!decorated) {
                JPanel head = new JPanel(new BorderLayout());
                head.setOpaque(false);
                head.setBorder(new EmptyBorder(14, 18, 8, 8));
                JLabel t = label(title, 15f, Theme.TEXT, true);
                head.add(t, BorderLayout.WEST);
                JButton close = iconButton("close", "关闭");
                close.addActionListener(e -> dispose());
                head.add(close, BorderLayout.EAST);
                head.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                head.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mousePressed(MouseEvent e) {
                        dragOffset = e.getPoint();
                    }
                });
                head.addMouseMotionListener(new MouseMotionAdapter() {
                    @Override
                    public void mouseDragged(MouseEvent e) {
                        if (dragOffset != null) {
                            Point p = e.getLocationOnScreen();
                            setLocation(p.x - dragOffset.x, p.y - dragOffset.y);
                        }
                    }
                });
                root.add(head, BorderLayout.NORTH);
            }

            body = new JPanel(new BorderLayout());
            body.setOpaque(false);
            body.setBorder(decorated ? new EmptyBorder(16, 18, 14, 18) : new EmptyBorder(0, 18, 16, 18));
            if (w > 0 && h > 0) body.setPreferredSize(new Dimension(w, h));
            root.add(body, BorderLayout.CENTER);
            setContentPane(root);
            getRootPane().setOpaque(false);
            setDefaultCloseOperation(DISPOSE_ON_CLOSE);
            getRootPane().registerKeyboardAction(e -> dispose(),
                    javax.swing.KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
            addWindowListener(new WindowAdapter() {
                @Override
                public void windowOpened(WindowEvent e) {
                    SwingUtilities.invokeLater(DarkDialog.this::focusFirst);
                }
            });
        }

        /** 弹窗显示后把焦点放到第一个输入框，避免“点了没反应 / 打不出字”。 */
        private void focusFirst() {
            JTextField f = findField(body);
            if (f != null) {
                f.requestFocusInWindow();
                f.selectAll();
            } else {
                body.requestFocusInWindow();
            }
        }

        private JTextField findField(Container c) {
            for (Component comp : c.getComponents()) {
                if (comp instanceof JTextField) return (JTextField) comp;
                if (comp instanceof Container) {
                    JTextField f = findField((Container) comp);
                    if (f != null) return f;
                }
            }
            return null;
        }

        public JPanel body() {
            return body;
        }

        public void showDialog() {
            pack();
            if (getWidth() < 320) setSize(320, getHeight());
            try {
                Rectangle max = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
                int w = Math.min(getWidth(), max.width - 24);
                int h = Math.min(getHeight(), max.height - 24);
                setSize(Math.max(320, w), Math.max(240, h));
            } catch (Exception ignored) {
            }
            setLocationRelativeTo(getOwner());
            setVisible(true);
        }

        public DarkDialog buttons(JComponent... comps) {
            JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            p.setOpaque(false);
            p.setBorder(new EmptyBorder(6, 0, 0, 0));
            for (JComponent c : comps) p.add(c);
            body.add(p, BorderLayout.SOUTH);
            return this;
        }
    }

    private static JTextArea wrapText(String text) {
        JTextArea ta = new JTextArea(text);
        ta.setEditable(false);
        ta.setOpaque(false);
        ta.setLineWrap(true);
        ta.setWrapStyleWord(true);
        ta.setFont(Theme.font(13f));
        ta.setForeground(Theme.TEXT_2);
        ta.setBorder(new EmptyBorder(0, 0, 6, 0));
        ta.setColumns(30);
        return ta;
    }

    public static void info(Window owner, String title, String message) {
        DarkDialog d = new DarkDialog(owner, title);
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.add(wrapText(message), BorderLayout.CENTER);
        d.body().add(p, BorderLayout.CENTER);
        FlatButton ok = primary("知道了");
        ok.addActionListener(e -> d.dispose());
        d.buttons(ok);
        d.showDialog();
    }

    public static boolean confirm(Window owner, String title, String message, String okText) {
        final boolean[] result = {false};
        DarkDialog d = new DarkDialog(owner, title);
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.add(wrapText(message), BorderLayout.CENTER);
        d.body().add(p, BorderLayout.CENTER);
        FlatButton cancel = ghost("取消");
        cancel.addActionListener(e -> d.dispose());
        FlatButton ok = primary(okText);
        ok.addActionListener(e -> {
            result[0] = true;
            d.dispose();
        });
        d.buttons(cancel, ok);
        d.showDialog();
        return result[0];
    }

    /** 文本输入弹窗：使用系统标题栏，输入法与焦点最稳妥。 */
    public static String prompt(Window owner, String title, String labelText, String initial) {
        final String[] result = {null};
        DarkDialog d = new DarkDialog(owner, title, 0, 0, true);
        Form f = new Form();
        DarkField field = new DarkField("");
        field.setText(initial == null ? "" : initial);
        f.add(labelText, field);
        d.body().add(f, BorderLayout.CENTER);
        FlatButton cancel = ghost("取消");
        cancel.addActionListener(e -> d.dispose());
        FlatButton ok = primary("确定");
        Runnable submit = () -> {
            result[0] = field.getText().trim();
            d.dispose();
        };
        ok.addActionListener(e -> submit.run());
        field.addActionListener(e -> submit.run());
        d.getRootPane().setDefaultButton(ok);
        d.buttons(cancel, ok);
        d.showDialog();
        return result[0];
    }

    public static File chooseDirectory(Window owner, String title, File initial) {
        return chooseDirectory(owner, title, initial, null);
    }

    /**
     * 选择文件夹（自绘深色选择器）。
     * rootLimit 不为空时，只能在该目录（含子目录）内选择，用于“只在媒体库内移动文件”。
     */
    public static File chooseDirectory(Window owner, String title, File initial, File rootLimit) {
        return FolderChooser.choose(owner, title, initial, rootLimit);
    }

    /** 背景图等图片选择。 */
    public static File chooseImage(Window owner) {
        // 自绘深色缩略图墙：比系统对话框更适合“挑一张背景图”
        return ImageChooser.choose(owner);
    }

    /** 选择 VideoTag 数据文件（.json，用于导入/粘贴恢复）。 */
    public static File chooseDataFile(Window owner, String title) {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle(title);
        fc.setAcceptAllFileFilterUsed(false);
        fc.setFileSelectionMode(JFileChooser.FILES_ONLY);
        fc.setFileFilter(new javax.swing.filechooser.FileFilter() {
            @Override
            public boolean accept(File f) {
                if (f.isDirectory()) return true;
                String n = f.getName().toLowerCase(java.util.Locale.ROOT);
                return n.endsWith(".json") || n.endsWith(".json.bak") || n.endsWith(".txt");
            }

            @Override
            public String getDescription() {
                return "VideoTag 数据文件 (json)";
            }
        });
        styleNativeDialog(fc);
        int r = fc.showDialog(owner, "导入");
        return r == JFileChooser.APPROVE_OPTION ? fc.getSelectedFile() : null;
    }

    /**
     * 给系统原生对话框（JFileChooser 等）递归套上深色配色。
     * 只设 UIManager 不够：Windows L&F 的按钮仍会画浅色底，配上白色文字就看不清了。
     */
    public static void styleNativeDialog(Component root) {
        if (root == null) return;
        try {
            if (root instanceof JFileChooser) {
                JFileChooser fc = (JFileChooser) root;
                fc.setBackground(Theme.SURFACE);
                fc.setForeground(Theme.TEXT);
                fc.setBorder(new EmptyBorder(6, 6, 6, 6));
            }
            if (root instanceof JButton) {
                JButton b = (JButton) root;
                b.setOpaque(true);
                b.setContentAreaFilled(true);
                b.setBackground(Theme.SURFACE_3);
                b.setForeground(Theme.TEXT);
                b.setFont(Theme.font(12f));
                b.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(Theme.LINE_HI),
                        new EmptyBorder(5, 14, 5, 14)));
            } else if (root instanceof JTextField) {
                root.setBackground(Theme.SURFACE_3);
                root.setForeground(Theme.TEXT);
                ((JTextField) root).setCaretColor(Theme.ACCENT);
                ((JTextField) root).setSelectionColor(Theme.alpha(Theme.ACCENT, 130));
                ((JTextField) root).setSelectedTextColor(Color.WHITE);
            } else if (root instanceof JComboBox) {
                root.setBackground(Theme.SURFACE_3);
                root.setForeground(Theme.TEXT);
            } else if (root instanceof JLabel) {
                root.setForeground(Theme.TEXT_2);
            } else if (root instanceof JList) {
                root.setBackground(Theme.SURFACE);
                root.setForeground(Theme.TEXT);
            } else if (root instanceof JTable) {
                root.setBackground(Theme.SURFACE);
                root.setForeground(Theme.TEXT);
            } else if (root instanceof JScrollPane) {
                ((JScrollPane) root).getViewport().setBackground(Theme.SURFACE);
            } else if (root instanceof JPanel) {
                root.setBackground(Theme.SURFACE);
            }
            if (root instanceof Container) {
                for (Component child : ((Container) root).getComponents()) styleNativeDialog(child);
            }
        } catch (Exception ignored) {
        }
    }

    /** 把内容严格裁剪在自身范围内的容器：杜绝滚动/悬停时卡片画到上方工具条或标题栏。 */
    public static class ClipHost extends JPanel {
        public ClipHost(LayoutManager layout) {
            super(layout);
            setOpaque(false);
        }

        @Override
        protected void paintChildren(Graphics g0) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;
            Graphics2D g = (Graphics2D) g0.create();
            g.clipRect(0, 0, w, h);
            super.paintChildren(g);
            g.dispose();
        }
    }

    public static ClipHost clipHost(LayoutManager layout) {
        return new ClipHost(layout);
    }

    public static void paintCover(Graphics2D g, Image img, int x, int y, int w, int h) {
        if (img == null) return;
        int iw = img.getWidth(null);
        int ih = img.getHeight(null);
        if (iw <= 0 || ih <= 0) return;
        double scale = Math.max(w / (double) iw, h / (double) ih);
        int dw = (int) Math.round(iw * scale);
        int dh = (int) Math.round(ih * scale);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setComposite(AlphaComposite.SrcOver);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2.drawImage(img, x + (w - dw) / 2, y + (h - dh) / 2, dw, dh, null);
        g2.dispose();
    }

    public static Font defaultFont() {
        return Theme.font(13f);
    }

    public static void center(Window w) {
        w.setLocationRelativeTo(null);
    }
}
