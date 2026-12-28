package videotag.ui;

import videotag.model.Tag;
import videotag.model.VideoItem;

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
import java.awt.Image;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

/** 视频卡片：缩略图 + 名称 + 标签胶囊。 */
public class VideoCard extends JComponent {

    private final MainFrame app;
    private final VideoItem video;
    private boolean hover;
    private boolean focusRing;
    private Point pressPoint;
    private Image thumb;
    private boolean thumbRequested;
    private final boolean online;
    private int w;
    private int h;
    private int posterH;

    public VideoCard(MainFrame app, VideoItem v, int width) {
        this.app = app;
        this.video = v;
        this.w = width;
        int inner = Math.max(40, width - 16);
        this.posterH = (int) Math.round(inner * 9.0 / 16.0);
        this.h = 8 + posterH + 10 + 18 + 6 + 22 + 6 + 22 + 8;
        this.online = app.libs().online(v);
        setPreferredSize(new Dimension(w, h));
        setMinimumSize(new Dimension(w, h));
        setMaximumSize(new Dimension(w, h));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText(v.rel);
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
                    app.showVideoMenu(video, VideoCard.this, e.getX(), e.getY());
                } else if (e.getButton() == MouseEvent.BUTTON1) {
                    pressPoint = e.getPoint();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                pressPoint = null;
                if (e.isPopupTrigger()) {
                    app.showVideoMenu(video, VideoCard.this, e.getX(), e.getY());
                }
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON1) {
                    if (e.getClickCount() >= 2) app.openVideo(video);
                    else app.selectVideo(video);
                }
            }
        });
        // 拖到大类快速打标：拖动超过阈值才启动，避免影响单击/双击
        setTransferHandler(TagDrag.source(() -> TagDrag.Payload.video(video, video.name())));
        addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            @Override
            public void mouseDragged(MouseEvent e) {
                if (pressPoint == null) return;
                if ((e.getModifiersEx() & MouseEvent.BUTTON1_DOWN_MASK) == 0) return;
                if (pressPoint.distance(e.getPoint()) < 6) return;
                pressPoint = null;
                TransferHandler th = getTransferHandler();
                if (th != null) th.exportAsDrag(VideoCard.this, e, TransferHandler.COPY);
            }
        });
    }

    public VideoItem video() {
        return video;
    }

    /**
     * 调整卡片宽度（窗口缩放 / 每排数量变化时调用）。
     * 只改首选尺寸，不重建组件，缩略图与选中态都不受影响。
     */
    public void setCardWidth(int width) {
        int target = Math.max(80, width);
        if (target == w) return;
        this.w = target;
        int inner = Math.max(40, target - 16);
        this.posterH = (int) Math.round(inner * 9.0 / 16.0);
        this.h = 8 + posterH + 10 + 18 + 6 + 22 + 6 + 22 + 8;
        Dimension d = new Dimension(w, h);
        setPreferredSize(d);
        setMinimumSize(d);
        setMaximumSize(d);
        revalidate();
        repaint();
    }

    public int cardWidth() {
        return w;
    }

    /** 键盘导航焦点环（与“选中”区分：选中会同步右侧详情）。 */
    public void setFocusRing(boolean on) {
        if (focusRing == on) return;
        focusRing = on;
        repaint();
    }

    public boolean hasFocusRing() {
        return focusRing;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        UiKit.aa(g);
        // 自身裁剪：按实际尺寸裁剪（布局器可能给出与首选尺寸不同的宽高），
        // 保证卡片内容绝不越界，滚动/悬停时不会压到相邻区域或上方按钮条。
        int cw = getWidth();
        int ch = getHeight();
        if (cw > 0 && ch > 0) g.clipRect(0, 0, cw, ch);
        int radius = 12;
        // 选中态每次绘制时从主窗口读取，任何地方改变选中都能立即反映，不会残留旧高亮
        boolean selected = app.selectedVideo() == video;
        Color bg = Theme.alpha(Theme.SURFACE, online ? 232 : 200);
        if (selected) bg = Theme.mix(bg, Theme.alpha(Theme.ACCENT, 60), 0.35f);
        else if (hover) bg = Theme.alpha(Theme.SURFACE_2, 240);
        g.setColor(bg);
        g.fill(new RoundRectangle2D.Double(0, 0, w, h, radius, radius));

        int posterX = 8;
        int posterY = 8;
        int posterW = w - 16;

        java.awt.Shape oldClip = g.getClip();
        // 与已有裁剪求交（不能用 setClip 覆盖，否则会突破卡片边界）
        g.clip(new RoundRectangle2D.Double(posterX, posterY, posterW, posterH, 9, 9));
        Image img = thumb();
        if (img != null) {
            UiKit.paintCover(g, img, posterX, posterY, posterW, posterH);
            g.setPaint(new GradientPaint(0, posterY + posterH * 0.5f, new Color(0, 0, 0, 0),
                    0, posterY + posterH, new Color(0, 0, 0, 120)));
            g.fillRect(posterX, posterY, posterW, posterH);
        } else {
            g.setPaint(new GradientPaint(posterX, posterY, new Color(0x1B2532),
                    posterX + posterW, posterY + posterH, new Color(0x121A24)));
            g.fillRect(posterX, posterY, posterW, posterH);
            g.setColor(Theme.alpha(Theme.ACCENT, 55));
            double cx = posterX + posterW / 2.0;
            double cy = posterY + posterH / 2.0;
            g.setStroke(new BasicStroke(1.4f));
            g.draw(new Ellipse2D.Double(cx - 17, cy - 17, 34, 34));
            Icons.draw(g, "play", cx + 1, cy, 15, Theme.alpha(Theme.TEXT_2, 220));
        }
        g.setClip(oldClip);

        // 扩展名徽标
        String ext = video.ext().toUpperCase();
        if (!ext.isEmpty()) {
            g.setFont(Theme.font(9f, true));
            FontMetrics fm = g.getFontMetrics();
            int bw = fm.stringWidth(ext) + 10;
            g.setColor(new Color(6, 9, 14, 190));
            g.fill(new RoundRectangle2D.Double(posterX + 6, posterY + 6, bw, 16, 6, 6));
            g.setColor(Theme.TEXT_2);
            g.drawString(ext, posterX + 11, posterY + 6 + 12);
        }
        if (!online) {
            g.setFont(Theme.font(10f, true));
            FontMetrics fm = g.getFontMetrics();
            String txt = "离线";
            int bw = fm.stringWidth(txt) + 14;
            int bx = posterX + posterW - bw - 6;
            g.setColor(Theme.alpha(Theme.WARN, 210));
            g.fill(new RoundRectangle2D.Double(bx, posterY + 6, bw, 17, 8, 8));
            g.setColor(new Color(0x201703));
            g.drawString(txt, bx + 7, posterY + 6 + 12);
        }
        if (video.favorite) {
            Icons.draw(g, "star", posterX + posterW - 16, posterY + posterH - 15, 13, Theme.WARN);
        }

        int textX = 10;
        int maxTextW = w - 20;
        // 文件名
        g.setFont(Theme.font(13f, true));
        g.setColor(online ? Theme.TEXT : Theme.TEXT_2);
        FontMetrics fm = g.getFontMetrics();
        int nameY = posterY + posterH + 10 + fm.getAscent();
        g.drawString(UiKit.ellipsize(fm, video.name(), maxTextW), textX, nameY);

        // 标签胶囊
        int pillY = nameY + 10;
        int pillH = 19;
        int x = textX;
        int limit = w - 12;
        Tag l1 = app.data().tag(video.l1);
        Tag l2 = app.data().tag(video.l2);
        boolean anyTag = l1 != null || l2 != null || (video.l3 != null && !video.l3.isEmpty());
        if (!anyTag) {
            x = drawPill(g, "未打标", x, pillY, pillH, Theme.MUTED, Theme.alpha(Theme.SURFACE_3, 170), limit);
        } else {
            if (l1 != null) x = drawPill(g, l1.name, x, pillY, pillH, Theme.L1, Theme.alpha(Theme.L1, 42), limit);
            if (l2 != null) x = drawPill(g, l2.name, x, pillY, pillH, Theme.L2, Theme.alpha(Theme.L2, 42), limit);
        }
        int pillY2 = pillY + pillH + 6;
        x = textX;
        int shown = 0;
        int total = video.l3 == null ? 0 : video.l3.size();
        for (String id : video.l3) {
            Tag t = app.data().tag(id);
            if (t == null) continue;
            int nw = pillWidth(g, t.name, pillH);
            if (x + nw > limit || shown >= 3) {
                if (shown == 0) x = drawPill(g, t.name, x, pillY2, pillH, Theme.L3, Theme.alpha(Theme.L3, 40), limit);
                break;
            }
            x = drawPill(g, t.name, x, pillY2, pillH, Theme.L3, Theme.alpha(Theme.L3, 40), limit);
            shown++;
        }
        if (total > shown && shown < 3) {
            int rest = total - shown;
            drawPill(g, "+" + rest, x, pillY2, pillH, Theme.MUTED, Theme.alpha(Theme.SURFACE_3, 150), limit);
        } else if (total > 3) {
            drawPill(g, "…", x, pillY2, pillH, Theme.MUTED, Theme.alpha(Theme.SURFACE_3, 150), limit);
        }

        // 边框
        g.setStroke(new BasicStroke(selected ? 1.6f : 1f));
        g.setColor(selected ? Theme.ACCENT : (hover ? Theme.LINE_HI : Theme.LINE));
        g.draw(new RoundRectangle2D.Double(0.75, 0.75, w - 1.5, h - 1.5, radius, radius));
        if (focusRing) {
            g.setStroke(new BasicStroke(2f));
            g.setColor(Theme.alpha(Theme.ACCENT, 235));
            g.draw(new RoundRectangle2D.Double(1.5, 1.5, w - 3, h - 3, radius, radius));
        }
        g.dispose();
    }

    private int pillWidth(Graphics2D g, String text, int hgt) {
        g.setFont(Theme.font(11f));
        FontMetrics fm = g.getFontMetrics();
        return Math.min(fm.stringWidth(text) + 16, 120);
    }

    private int drawPill(Graphics2D g, String text, int x, int y, int hgt, Color fg, Color bg, int limit) {
        if (x > limit - 12) return x;
        g.setFont(Theme.font(11f));
        FontMetrics fm = g.getFontMetrics();
        int maxW = Math.min(fm.stringWidth(text) + 16, limit - x);
        g.setColor(bg);
        g.fill(new RoundRectangle2D.Double(x, y, maxW, hgt, hgt, hgt));
        g.setColor(fg);
        String t = UiKit.ellipsize(fm, text, maxW - 14);
        g.drawString(t, x + 8, y + (hgt - fm.getHeight()) / 2 + fm.getAscent());
        return x + maxW + 6;
    }

    private Image thumb() {
        if (thumb == null && !thumbRequested) {
            thumbRequested = true;
            thumb = app.thumb(video, this::repaintPoster);
        }
        return thumb;
    }

    /** 缩略图异步就绪时只重绘海报区域，避免整卡重绘越界闪烁。 */
    private void repaintPoster() {
        repaint(8, 8, Math.max(1, w - 16), Math.max(1, posterH));
    }

}
