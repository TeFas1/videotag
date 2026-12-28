package videotag.ui;

import javax.swing.JComponent;
import javax.swing.TransferHandler;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/**
 * 文件夹磁贴：大号文件夹图标 + 名称 + 视频数量 + 文件夹标签规则胶囊。
 * <p>
 * 交互：单击进入、右键菜单、拖到左侧「浏览大类」按大类标签批量打标。
 * 导航放在 mouseClicked（而不是 mousePressed），避免拖拽时误进入文件夹。
 */
public class FolderTile extends JComponent {

    private static final int H = 138;

    private final MainFrame app;
    private final String dir;
    private final String name;
    private final int count;
    private int w;
    private boolean hover;
    private boolean focusRing;
    private Point pressPoint;
    private boolean dragging;

    public FolderTile(MainFrame app, String dir, String name, int count, int width) {
        this.app = app;
        this.dir = dir == null ? "" : dir;
        this.name = name;
        this.count = count;
        this.w = width;
        setPreferredSize(new Dimension(w, H));
        setMinimumSize(new Dimension(w, H));
        setMaximumSize(new Dimension(w, H));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText(dir.isEmpty() ? name : dir);
        setFocusable(false);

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

            @Override
            public void mousePressed(MouseEvent e) {
                if (e.isPopupTrigger()) {
                    app.showFolderTileMenu(FolderTile.this.dir, FolderTile.this, e.getX(), e.getY());
                } else if (e.getButton() == MouseEvent.BUTTON1) {
                    pressPoint = e.getPoint();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                pressPoint = null;
                dragging = false;
                if (e.isPopupTrigger()) {
                    app.showFolderTileMenu(FolderTile.this.dir, FolderTile.this, e.getX(), e.getY());
                }
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (dragging) {
                    dragging = false;
                    return;
                }
                if (e.getButton() == MouseEvent.BUTTON1) app.navigateFileFolder(FolderTile.this.dir);
            }
        });
        // 拖到大类快速打标
        setTransferHandler(TagDrag.source(() ->
                TagDrag.Payload.folder(app.libraryIdForFolder(this.dir), this.dir, this.name)));
        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseDragged(MouseEvent e) {
                if (pressPoint == null) return;
                if ((e.getModifiersEx() & MouseEvent.BUTTON1_DOWN_MASK) == 0) return;
                if (pressPoint.distance(e.getPoint()) < 6) return;
                pressPoint = null;
                dragging = true;
                TransferHandler th = getTransferHandler();
                if (th != null) th.exportAsDrag(FolderTile.this, e, TransferHandler.COPY);
            }
        });
    }

    public String dir() {
        return dir;
    }

    /** 调整磁贴宽度（窗口缩放 / 每排数量变化时调用），只改尺寸不重建。 */
    public void setCardWidth(int width) {
        int target = Math.max(80, width);
        if (target == w) return;
        this.w = target;
        Dimension d = new Dimension(w, H);
        setPreferredSize(d);
        setMinimumSize(d);
        setMaximumSize(d);
        revalidate();
        repaint();
    }

    public int cardWidth() {
        return w;
    }

    public void setFocusRing(boolean on) {
        if (focusRing == on) return;
        focusRing = on;
        repaint();
    }

    /** 右键菜单在拖动后可能仍会触发，统一从这里取当前目录。 */
    public String currentDir() {
        return dir;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        UiKit.aa(g);
        int cw = getWidth();
        int ch = getHeight();
        if (cw > 0 && ch > 0) g.clipRect(0, 0, cw, ch);

        g.setColor(hover ? Theme.alpha(Theme.SURFACE_2, 242) : Theme.alpha(Theme.SURFACE, 226));
        g.fill(new RoundRectangle2D.Double(0, 0, w, H - 1, 12, 12));
        drawFolder(g, w / 2.0, 46, 62);

        g.setFont(Theme.font(12f, true));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(Theme.TEXT);
        g.drawString(UiKit.ellipsize(fm, name, w - 24), 12, 88);

        g.setFont(Theme.font(11f));
        FontMetrics fm2 = g.getFontMetrics();
        g.setColor(Theme.MUTED);
        g.drawString(count + " 个视频", 12, 88 + fm2.getHeight());

        // 已有文件夹标签规则时，底部显示一条标签胶囊
        String rule = app.folderRuleLabel(dir);
        if (rule != null) {
            g.setFont(Theme.font(10f));
            FontMetrics fm3 = g.getFontMetrics();
            int py = H - 30;
            int pw = Math.min(fm3.stringWidth(rule) + 16, w - 24);
            g.setColor(Theme.alpha(Theme.ACCENT, 40));
            g.fill(new RoundRectangle2D.Double(12, py, pw, 18, 18, 18));
            g.setColor(Theme.ACCENT_HI);
            g.drawString(UiKit.ellipsize(fm3, rule, pw - 14), 12 + 7, py + 13);
        }

        g.setStroke(new BasicStroke(1f));
        g.setColor(hover ? Theme.LINE_HI : Theme.LINE);
        g.draw(new RoundRectangle2D.Double(0.5, 0.5, w - 1, H - 2, 12, 12));
        if (focusRing) {
            g.setStroke(new BasicStroke(2f));
            g.setColor(Theme.alpha(Theme.ACCENT, 235));
            g.draw(new RoundRectangle2D.Double(1.5, 1.5, w - 3, H - 4, 12, 12));
        }
        g.dispose();
    }

    private void drawFolder(Graphics2D g, double cx, double cy, double s) {
        double x = cx - s / 2;
        double y = cy - s * 0.34;
        Path2D p = new Path2D.Double();
        p.moveTo(x, y + s * 0.12);
        p.lineTo(x + s * 0.34, y + s * 0.12);
        p.lineTo(x + s * 0.44, y);
        p.lineTo(x + s, y);
        p.lineTo(x + s, y + s * 0.62);
        p.lineTo(x, y + s * 0.62);
        p.closePath();
        g.setPaint(new GradientPaint((float) x, (float) y, Theme.alpha(Theme.ACCENT_HI, 225),
                (float) x, (float) (y + s * 0.66), Theme.alpha(Theme.ACCENT, 150)));
        g.fill(p);
        g.setColor(new Color(255, 255, 255, 40));
        g.setStroke(new BasicStroke(1f));
        g.draw(p);
    }
}
