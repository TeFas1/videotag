package videotag.ui;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.JWindow;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import java.awt.AWTEvent;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * 文件夹选择弹窗。
 * 与旧版“一次列出所有子孙目录”的平铺菜单不同：这里只显示当前目录的直接子文件夹，
 * 高度受限并可滚动（滚轮 / 鼠标中键拖动），鼠标移到某个子文件夹上才展开它的下一级。
 * <p>
 * 实现上用受控的 JWindow 而不是 JPopupMenu：JPopupMenu 不允许同时显示多个实例，
 * 多级悬停会触发 NPE。
 */
public final class FolderPopup {

    private static final int WIDTH = 274;
    private static final int MAX_HEIGHT = 320;
    private static final int ROW_HEIGHT = 30;
    private static final int HOVER_DELAY = 200;

    private static FolderPopup active;
    private static Component dismissedInvoker;
    private static long dismissedAt;

    private final MainFrame app;
    private final Component invoker;
    private final List<JWindow> levels = new ArrayList<>();
    private final AWTEventListener outsideClick;
    private final KeyEventDispatcher escKey;
    private Timer hoverTimer;

    private FolderPopup(MainFrame app, Component invoker) {
        this.app = app;
        this.invoker = invoker;
        this.outsideClick = event -> {
            if (!(event instanceof MouseEvent)) return;
            MouseEvent me = (MouseEvent) event;
            if (me.getID() != MouseEvent.MOUSE_PRESSED) return;
            Point p = me.getLocationOnScreen();
            for (JWindow w : levels) {
                if (w.isVisible() && w.getBounds().contains(p)) return;
            }
            // 点的是“文件夹”按钮本体：关闭后不再重复打开
            if (invoker != null && invoker.isShowing()) {
                Point base = invoker.getLocationOnScreen();
                if (new Rectangle(base.x, base.y, invoker.getWidth(), invoker.getHeight()).contains(p)) {
                    dismissedInvoker = invoker;
                    dismissedAt = System.currentTimeMillis();
                }
            }
            closeAll();
        };
        this.escKey = e -> {
            if (e.getID() == KeyEvent.KEY_PRESSED && e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                closeAll();
                return true;
            }
            return false;
        };
    }

    /** 在 invoker 下方弹出第一级（媒体库根目录的子文件夹）。 */
    public static void show(MainFrame app, Component invoker, int x, int y) {
        if (invoker != null && invoker == dismissedInvoker
                && System.currentTimeMillis() - dismissedAt < 350) {
            dismissedInvoker = null;
            return;
        }
        closeActive();
        FolderPopup fp = new FolderPopup(app, invoker);
        active = fp;
        Toolkit.getDefaultToolkit().addAWTEventListener(fp.outsideClick, AWTEvent.MOUSE_EVENT_MASK);
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(fp.escKey);
        fp.openLevel(0, "", invoker, x, y);
    }

    /** 关闭正在显示的文件夹弹窗（切换导航或页面时调用）。 */
    public static void closeActive() {
        if (active != null) {
            FolderPopup fp = active;
            active = null;
            fp.closeAll();
        }
    }

    private void openLevel(int level, String dir, Component invoker, int x, int y) {
        cancelHover();
        closeFrom(level);
        JWindow win = buildWindow(level, dir);
        levels.add(level, win);

        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        Point base = invoker.getLocationOnScreen();
        int sx = base.x + x;
        int sy = base.y + y;
        sx = Math.min(sx, screen.x + screen.width - win.getWidth());
        sy = Math.min(sy, screen.y + screen.height - win.getHeight());
        win.setLocation(Math.max(screen.x, sx), Math.max(screen.y, sy));
        win.setVisible(true);
    }

    private JWindow buildWindow(int level, String dir) {
        JWindow win = new JWindow(app);
        GraphicsDevice device = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
        boolean translucent = device.isWindowTranslucencySupported(
                GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT);
        win.setBackground(translucent ? new Color(0, 0, 0, 0) : Theme.SURFACE_2);

        JPanel card = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                UiKit.aa(g);
                g.setColor(Theme.SURFACE_2);
                g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 12, 12));
                g.setColor(Theme.LINE_HI);
                g.draw(new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, 12, 12));
                g.dispose();
            }
        };
        card.setOpaque(false);
        card.setBorder(new EmptyBorder(6, 6, 6, 6));

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        JLabel crumb = UiKit.label(dir.isEmpty() ? "媒体库根目录" : dir, 10f, Theme.MUTED);
        crumb.setBorder(BorderFactory.createEmptyBorder(2, 8, 6, 8));
        crumb.setAlignmentX(Component.LEFT_ALIGNMENT);
        crumb.setToolTipText(dir.isEmpty() ? "每个媒体库的根目录" : dir);
        body.add(crumb);

        // 顶部行不再是“整个媒体库”，而是“当前这一级文件夹（含子文件夹）”的全部视频
        boolean atRoot = dir == null || dir.isEmpty();
        String topLabel = atRoot ? "显示全部视频" : "此文件夹全部视频";
        int topCount = atRoot ? app.scopeVideoCount() : app.folderVideoCount(dir);
        boolean topActive = atRoot ? app.folderFilter() == null : dir.equals(app.folderFilter());
        FolderRow clear = new FolderRow("film", topLabel, topCount, false, topActive);
        clear.setToolTipText(atRoot ? "当前媒体库的全部视频"
                : dir + "（含子文件夹）的全部视频");
        clear.onClick(() -> {
            app.applyFolderFilter(atRoot ? null : dir);
            closeAll();
        });
        body.add(clear);

        List<String> children = app.childFolders(dir);
        if (children.isEmpty()) {
            JLabel none = UiKit.muted("（此目录下没有子文件夹）", 11f);
            none.setBorder(BorderFactory.createEmptyBorder(6, 10, 8, 10));
            none.setAlignmentX(Component.LEFT_ALIGNMENT);
            body.add(none);
        } else {
            body.add(separator());
            for (String child : children) {
                int count = app.folderVideoCount(child);
                boolean hasKids = app.folderHasChildren(child);
                FolderRow row = new FolderRow("folder", nameOf(child), count,
                        hasKids, child.equals(app.folderFilter()));
                row.onClick(() -> {
                    app.applyFolderFilter(child);
                    closeAll();
                });
                if (hasKids) {
                    row.onHover(() -> {
                        cancelHover();
                        hoverTimer = new Timer(HOVER_DELAY, e ->
                                openLevel(level + 1, child, row, row.getWidth() - 12, -6));
                        hoverTimer.setRepeats(false);
                        hoverTimer.start();
                    });
                } else {
                    row.onHover(() -> {
                        cancelHover();
                        closeFrom(level + 1);
                    });
                }
                body.add(row);
            }
        }

        JScrollPane sp = new JScrollPane(body);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.getVerticalScrollBar().setOpaque(false);
        sp.getVerticalScrollBar().setUnitIncrement(34);
        sp.getVerticalScrollBar().setPreferredSize(new Dimension(8, 0));
        sp.getVerticalScrollBar().setUI(new UiKit.ThinScrollBarUI());
        int contentHeight = body.getPreferredSize().height;
        sp.setPreferredSize(new Dimension(WIDTH, Math.max(90, Math.min(MAX_HEIGHT, contentHeight))));

        UiKit.middleDragScroll(sp);
        for (Component c : body.getComponents()) UiKit.middleDrag(c, sp);

        card.add(sp, BorderLayout.CENTER);
        win.add(card);
        win.pack();
        return win;
    }

    private JComponent separator() {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        p.add(UiKit.hline(), BorderLayout.CENTER);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 12));
        return p;
    }

    private void cancelHover() {
        if (hoverTimer != null) {
            hoverTimer.stop();
            hoverTimer = null;
        }
    }

    /** 关闭 level 及更深的弹窗（用于替换当前级）。 */
    private void closeFrom(int level) {
        for (int i = levels.size() - 1; i >= level; i--) {
            JWindow w = levels.remove(i);
            w.setVisible(false);
            w.dispose();
        }
    }

    private void closeAll() {
        cancelHover();
        closeFrom(0);
        Toolkit.getDefaultToolkit().removeAWTEventListener(outsideClick);
        KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(escKey);
        if (active == this) active = null;
    }

    private static String nameOf(String dir) {
        int i = dir.lastIndexOf('/');
        return i >= 0 ? dir.substring(i + 1) : dir;
    }

    private static final class FolderRow extends JComponent {
        private final String icon;
        private final String title;
        private final int count;
        private final boolean hasChildren;
        private final boolean selected;
        private boolean hover;
        private Runnable onClick;
        private Runnable onHover;

        FolderRow(String icon, String title, int count, boolean hasChildren, boolean selected) {
            this.icon = icon;
            this.title = title;
            this.count = count;
            this.hasChildren = hasChildren;
            this.selected = selected;
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText(title);
            setAlignmentX(Component.LEFT_ALIGNMENT);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                    if (onHover != null) onHover.run();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    if (e.getButton() == MouseEvent.BUTTON1 && onClick != null) onClick.run();
                }
            });
        }

        FolderRow onClick(Runnable r) {
            this.onClick = r;
            return this;
        }

        FolderRow onHover(Runnable r) {
            this.onHover = r;
            return this;
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(WIDTH - 22, ROW_HEIGHT);
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, ROW_HEIGHT);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            UiKit.aa(g);
            int w = getWidth();
            int h = getHeight();
            if (selected || hover) {
                g.setColor(selected ? Theme.alpha(Theme.ACCENT, 52) : Theme.alpha(Theme.SURFACE_3, 215));
                g.fill(new RoundRectangle2D.Double(1, 1, w - 2, h - 2, 8, 8));
            }
            Icons.draw(g, icon, 17, h / 2.0, 13, selected ? Theme.ACCENT : Theme.MUTED);

            g.setFont(Theme.font(12f, selected));
            FontMetrics fm = g.getFontMetrics();
            int tailW = hasChildren ? 14 : 0;
            g.setFont(Theme.font(11f));
            FontMetrics fmSmall = g.getFontMetrics();
            String cnt = count >= 0 ? String.valueOf(count) : "";
            int cntW = count >= 0 ? fmSmall.stringWidth(cnt) + 10 : 0;

            g.setFont(Theme.font(12f, selected));
            g.setColor(selected ? Theme.TEXT : Theme.TEXT_2);
            int maxText = Math.max(24, w - 30 - tailW - cntW);
            g.drawString(UiKit.ellipsize(fm, title, maxText), 30,
                    (h - fm.getHeight()) / 2 + fm.getAscent());

            if (count >= 0) {
                g.setFont(Theme.font(11f));
                g.setColor(Theme.alpha(Theme.MUTED, 225));
                g.drawString(cnt, w - tailW - 8 - fmSmall.stringWidth(cnt),
                        (h - fmSmall.getHeight()) / 2 + fmSmall.getAscent());
            }
            if (hasChildren) {
                g.setFont(Theme.font(14f, true));
                g.setColor(Theme.alpha(Theme.MUTED, 235));
                g.drawString("›", w - 13, (h - fm.getHeight()) / 2 + fm.getAscent());
            }
            g.dispose();
        }
    }
}
