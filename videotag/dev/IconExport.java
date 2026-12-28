import videotag.ui.Icons;
import videotag.ui.Theme;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

/**
 * 开发期工具（不属于产品代码）：把黑底白 V 的图标导出为 Windows 用的 app.ico。
 * ICO 内部使用 PNG 帧（Vista 及以上支持），尺寸 16/24/32/48/64/128/256。
 */
public class IconExport {

    private static final int[] SIZES = {16, 24, 32, 48, 64, 128, 256};

    public static void main(String[] args) throws Exception {
        Theme.installDefaults();
        byte[][] frames = new byte[SIZES.length][];
        for (int i = 0; i < SIZES.length; i++) {
            frames[i] = png(render(SIZES[i]));
        }
        try (OutputStream out = new FileOutputStream(new File("app.ico"))) {
            writeU16(out, 0);
            writeU16(out, 1);
            writeU16(out, SIZES.length);
            int offset = 6 + 16 * SIZES.length;
            for (int i = 0; i < SIZES.length; i++) {
                out.write(SIZES[i] >= 256 ? 0 : SIZES[i]);
                out.write(SIZES[i] >= 256 ? 0 : SIZES[i]);
                out.write(0);
                out.write(0);
                writeU16(out, 1);
                writeU16(out, 32);
                writeU32(out, frames[i].length);
                writeU32(out, offset);
                offset += frames[i].length;
            }
            for (byte[] frame : frames) out.write(frame);
        }
        ImageIO.write(render(256), "png", new File("app.png"));
        System.out.println("saved app.ico / app.png");
        System.exit(0);
    }

    private static BufferedImage render(int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        Icons.logo(g, size / 2.0, size / 2.0, size - Math.max(1, size * 0.02), new Color(0x05070A), Color.WHITE);
        g.dispose();
        return img;
    }

    private static byte[] png(BufferedImage img) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", bos);
        return bos.toByteArray();
    }

    private static void writeU16(OutputStream out, int v) throws Exception {
        out.write(v & 0xFF);
        out.write((v >> 8) & 0xFF);
    }

    private static void writeU32(OutputStream out, int v) throws Exception {
        out.write(v & 0xFF);
        out.write((v >> 8) & 0xFF);
        out.write((v >> 16) & 0xFF);
        out.write((v >> 24) & 0xFF);
    }
}
