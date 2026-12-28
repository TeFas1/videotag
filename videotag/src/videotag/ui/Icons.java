package videotag.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/** 轻量矢量图标，不依赖任何字体或图片资源。 */
public final class Icons {

    private Icons() {
    }

    /**
     * 应用标识：黑色圆角方块 + 白色 V。
     * 深色界面上加一圈极淡的描边，避免图标与背景糊在一起。
     */
    public static void logo(Graphics2D g0, double cx, double cy, double size, Color bg, Color fg) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        double s = size;
        double x = cx - s / 2;
        double y = cy - s / 2;
        double arc = s * 0.26;
        g.setColor(bg);
        g.fill(new RoundRectangle2D.Double(x, y, s, s, arc, arc));
        g.setColor(new Color(255, 255, 255, 34));
        g.setStroke(new BasicStroke((float) Math.max(0.6, s / 22.0)));
        g.draw(new RoundRectangle2D.Double(x + 0.5, y + 0.5, s - 1, s - 1, arc, arc));

        Path2D v = new Path2D.Double();
        v.moveTo(x + s * 0.245, y + s * 0.28);
        v.lineTo(x + s * 0.5, y + s * 0.735);
        v.lineTo(x + s * 0.755, y + s * 0.28);
        g.setColor(fg);
        g.setStroke(new BasicStroke((float) (s * 0.155),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(v);
        g.dispose();
    }

    public static void draw(Graphics2D g0, String name, double cx, double cy, double size, Color color) {
        if (name == null) return;
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(color);
        double s = size;
        double half = s / 2;
        double x = cx - half;
        double y = cy - half;
        float stroke = (float) Math.max(1.3, s / 11.0);
        g.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        switch (name) {
            case "film": {
                g.draw(new RoundRectangle2D.Double(x + s * 0.08, y + s * 0.18, s * 0.84, s * 0.64, s * 0.14, s * 0.14));
                g.draw(new java.awt.geom.Line2D.Double(x + s * 0.3, y + s * 0.18, x + s * 0.3, y + s * 0.82));
                g.draw(new java.awt.geom.Line2D.Double(x + s * 0.7, y + s * 0.18, x + s * 0.7, y + s * 0.82));
                break;
            }
            case "tag": {
                Path2D p = new Path2D.Double();
                p.moveTo(x + s * 0.12, y + s * 0.16);
                p.lineTo(x + s * 0.5, y + s * 0.16);
                p.lineTo(x + s * 0.88, y + s * 0.54);
                p.lineTo(x + s * 0.52, y + s * 0.9);
                p.lineTo(x + s * 0.12, y + s * 0.5);
                p.closePath();
                g.draw(p);
                g.fill(new Ellipse2D.Double(x + s * 0.26, y + s * 0.3, s * 0.14, s * 0.14));
                break;
            }
            case "grid": {
                double d = s * 0.36;
                g.draw(new RoundRectangle2D.Double(x + s * 0.12, y + s * 0.12, d, d, s * 0.1, s * 0.1));
                g.draw(new RoundRectangle2D.Double(x + s * 0.52, y + s * 0.12, d, d, s * 0.1, s * 0.1));
                g.draw(new RoundRectangle2D.Double(x + s * 0.12, y + s * 0.52, d, d, s * 0.1, s * 0.1));
                g.draw(new RoundRectangle2D.Double(x + s * 0.52, y + s * 0.52, d, d, s * 0.1, s * 0.1));
                break;
            }
            case "folder": {
                Path2D p = new Path2D.Double();
                p.moveTo(x + s * 0.1, y + s * 0.3);
                p.lineTo(x + s * 0.42, y + s * 0.3);
                p.lineTo(x + s * 0.5, y + s * 0.22);
                p.lineTo(x + s * 0.9, y + s * 0.22);
                p.lineTo(x + s * 0.9, y + s * 0.78);
                p.lineTo(x + s * 0.1, y + s * 0.78);
                p.closePath();
                g.draw(p);
                break;
            }
            case "gear": {
                g.draw(new Ellipse2D.Double(cx - s * 0.2, cy - s * 0.2, s * 0.4, s * 0.4));
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI * 2 * i / 8;
                    g.draw(new java.awt.geom.Line2D.Double(
                            cx + Math.cos(a) * s * 0.3, cy + Math.sin(a) * s * 0.3,
                            cx + Math.cos(a) * s * 0.44, cy + Math.sin(a) * s * 0.44));
                }
                break;
            }
            case "star": {
                Path2D p = new Path2D.Double();
                for (int i = 0; i < 10; i++) {
                    double r = (i % 2 == 0) ? s * 0.44 : s * 0.18;
                    double a = -Math.PI / 2 + Math.PI * i / 5;
                    double px = cx + Math.cos(a) * r;
                    double py = cy + Math.sin(a) * r;
                    if (i == 0) p.moveTo(px, py);
                    else p.lineTo(px, py);
                }
                p.closePath();
                g.fill(p);
                break;
            }
            case "plus":
                g.draw(new java.awt.geom.Line2D.Double(cx - s * 0.3, cy, cx + s * 0.3, cy));
                g.draw(new java.awt.geom.Line2D.Double(cx, cy - s * 0.3, cx, cy + s * 0.3));
                break;
            case "search":
                g.draw(new Ellipse2D.Double(x + s * 0.12, y + s * 0.12, s * 0.5, s * 0.5));
                g.draw(new java.awt.geom.Line2D.Double(x + s * 0.58, y + s * 0.58, x + s * 0.86, y + s * 0.86));
                break;
            case "play": {
                Path2D p = new Path2D.Double();
                p.moveTo(cx - s * 0.16, cy - s * 0.26);
                p.lineTo(cx + s * 0.28, cy);
                p.lineTo(cx - s * 0.16, cy + s * 0.26);
                p.closePath();
                g.fill(p);
                break;
            }
            case "close":
                g.draw(new java.awt.geom.Line2D.Double(x + s * 0.24, y + s * 0.24, x + s * 0.76, y + s * 0.76));
                g.draw(new java.awt.geom.Line2D.Double(x + s * 0.76, y + s * 0.24, x + s * 0.24, y + s * 0.76));
                break;
            case "min":
                g.draw(new java.awt.geom.Line2D.Double(cx - s * 0.28, cy + s * 0.1, cx + s * 0.28, cy + s * 0.1));
                break;
            case "max":
                g.draw(new RoundRectangle2D.Double(cx - s * 0.26, cy - s * 0.24, s * 0.52, s * 0.48, s * 0.08, s * 0.08));
                break;
            case "refresh":
                g.draw(new Arc2D.Double(cx - s * 0.34, cy - s * 0.34, s * 0.68, s * 0.68, 40, 280, Arc2D.OPEN));
                g.draw(new java.awt.geom.Line2D.Double(cx + s * 0.26, cy - s * 0.3, cx + s * 0.34, cy - s * 0.06));
                g.draw(new java.awt.geom.Line2D.Double(cx + s * 0.07, cy - s * 0.16, cx + s * 0.34, cy - s * 0.06));
                break;
            case "check":
                g.draw(new java.awt.geom.Line2D.Double(x + s * 0.2, cy, x + s * 0.42, cy + s * 0.22));
                g.draw(new java.awt.geom.Line2D.Double(x + s * 0.42, cy + s * 0.22, x + s * 0.82, y + s * 0.24));
                break;
            case "chevron":
                g.draw(new java.awt.geom.Line2D.Double(x + s * 0.3, cy - s * 0.1, cx, cy + s * 0.16));
                g.draw(new java.awt.geom.Line2D.Double(cx, cy + s * 0.16, x + s * 0.7, cy - s * 0.1));
                break;
            case "drive":
                g.draw(new RoundRectangle2D.Double(x + s * 0.1, y + s * 0.2, s * 0.8, s * 0.6, s * 0.16, s * 0.16));
                g.draw(new java.awt.geom.Line2D.Double(x + s * 0.1, cy, x + s * 0.9, cy));
                g.fill(new Ellipse2D.Double(x + s * 0.66, cy + s * 0.12, s * 0.1, s * 0.1));
                break;
            case "edit":
                g.draw(new java.awt.geom.Line2D.Double(x + s * 0.2, y + s * 0.8, x + s * 0.28, y + s * 0.58));
                g.draw(new java.awt.geom.Line2D.Double(x + s * 0.28, y + s * 0.58, x + s * 0.72, y + s * 0.14));
                g.draw(new java.awt.geom.Line2D.Double(x + s * 0.72, y + s * 0.14, x + s * 0.86, y + s * 0.28));
                g.draw(new java.awt.geom.Line2D.Double(x + s * 0.86, y + s * 0.28, x + s * 0.42, y + s * 0.72));
                g.draw(new java.awt.geom.Line2D.Double(x + s * 0.42, y + s * 0.72, x + s * 0.2, y + s * 0.8));
                break;
            case "move":
                g.draw(new java.awt.geom.Line2D.Double(x + s * 0.12, y + s * 0.5, x + s * 0.78, y + s * 0.5));
                g.draw(new java.awt.geom.Line2D.Double(x + s * 0.6, y + s * 0.32, x + s * 0.78, y + s * 0.5));
                g.draw(new java.awt.geom.Line2D.Double(x + s * 0.6, y + s * 0.68, x + s * 0.78, y + s * 0.5));
                break;
            case "info":
                g.draw(new Ellipse2D.Double(x + s * 0.12, y + s * 0.12, s * 0.76, s * 0.76));
                g.draw(new java.awt.geom.Line2D.Double(cx, cy - s * 0.02, cx, cy + s * 0.26));
                g.fill(new Ellipse2D.Double(cx - s * 0.045, cy - s * 0.26, s * 0.09, s * 0.09));
                break;
            case "warn":
                g.draw(new java.awt.geom.Line2D.Double(cx, y + s * 0.14, x + s * 0.9, y + s * 0.82));
                g.draw(new java.awt.geom.Line2D.Double(x + s * 0.9, y + s * 0.82, x + s * 0.1, y + s * 0.82));
                g.draw(new java.awt.geom.Line2D.Double(x + s * 0.1, y + s * 0.82, cx, y + s * 0.14));
                g.draw(new java.awt.geom.Line2D.Double(cx, cy, cx, cy + s * 0.16));
                g.fill(new Ellipse2D.Double(cx - s * 0.04, cy + s * 0.24, s * 0.08, s * 0.08));
                break;
            default:
                g.draw(new Ellipse2D.Double(cx - s * 0.3, cy - s * 0.3, s * 0.6, s * 0.6));
        }
        g.dispose();
    }
}
