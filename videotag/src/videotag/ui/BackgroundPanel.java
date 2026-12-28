package videotag.ui;

import javax.imageio.ImageIO;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.MultipleGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.geom.Point2D;

/**
 * 主窗口背景层：默认深色渐变，可加载用户自定义背景图（自动加暗色遮罩保证文字清晰）。
 */
public class BackgroundPanel extends JPanel {

    private Image image;
    private int dim = 72;

    public BackgroundPanel() {
        setOpaque(true);
        setBackground(Theme.BG);
    }

    public void load(String path, int dim) {
        this.dim = Math.max(0, Math.min(100, dim));
        Image loaded = null;
        if (path != null && !path.isEmpty()) {
            try {
                java.io.File f = new java.io.File(path);
                if (f.isFile()) loaded = ImageIO.read(f);
            } catch (Exception ignored) {
            }
        }
        this.image = loaded;
        repaint();
    }

    public boolean hasImage() {
        return image != null;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        // 先让父类铺满底色：否则每次重绘会把下面的渐变压掉，也会留下未刷新的残影
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0.create();
        UiKit.aa(g);
        int w = getWidth();
        int h = getHeight();
        g.setColor(Theme.BG);
        g.fillRect(0, 0, w, h);

        if (image != null) {
            UiKit.paintCover(g, image, 0, 0, w, h);
            int alpha = (int) Math.round(110 + dim * 1.35);
            alpha = Math.min(235, alpha);
            g.setColor(new Color(6, 9, 14, alpha));
            g.fillRect(0, 0, w, h);
            g.setPaint(new GradientPaint(0, 0, new Color(6, 9, 14, 40), 0, h, new Color(4, 6, 10, 220)));
            g.fillRect(0, 0, w, h);
        } else {
            g.setPaint(new GradientPaint(0, 0, new Color(0x101827), 0, h, new Color(0x070A0F)));
            g.fillRect(0, 0, w, h);
            try {
                Point2D center = new Point2D.Float(w * 0.18f, h * 0.06f);
                float radius = Math.max(w, h) * 0.75f;
                g.setPaint(new RadialGradientPaint(center, radius,
                        new float[]{0f, 0.55f, 1f},
                        new Color[]{Theme.alpha(Theme.ACCENT, 30), Theme.alpha(Theme.ACCENT, 8), new Color(0, 0, 0, 0)},
                        MultipleGradientPaint.CycleMethod.NO_CYCLE));
                g.fillRect(0, 0, w, h);
            } catch (Exception ignored) {
            }
        }
        g.dispose();
    }
}
