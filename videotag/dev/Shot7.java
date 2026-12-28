import videotag.model.AppData;
import videotag.model.Library;
import videotag.store.Store;
import videotag.ui.MainFrame;
import videotag.ui.Theme;
import videotag.ui.UiKit;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 开发期可视化自检（不属于产品代码）：
 * 1) 窗口模式 / 最大化 每排数量（默认 4 / 5），最大化切回窗口不裁列；
 * 2) 背景图选择器（缩略图墙 + 预览）。
 */
public class Shot7 {

    private static MainFrame frame;
    private static Robot robot;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        Theme.installDefaults();
        robot = new Robot();
        Path dataDir = Files.createTempDirectory("videotag-shot7");
        System.setProperty("videotag.data", dataDir.toString());

        Path media = dataDir.resolve("media");
        Files.createDirectories(media);
        for (int i = 1; i <= 24; i++) {
            Path d = media.resolve(String.format("folder-%02d", i));
            Files.createDirectories(d);
            Files.write(d.resolve("a.mp4"), new byte[64]);
            if (i <= 9) {
                Files.createDirectories(media.resolve("videos"));
                Files.write(media.resolve("videos/v" + i + ".mp4"), new byte[128]);
            }
        }

        Store store = Store.defaultStore();
        AppData data = new AppData();
        Library lib = new Library("l1", "演示库");
        lib.rootPath = media.toString();
        data.libraries.add(lib);
        store.save(data);

        frame = new MainFrame(store);
        frame.setAlwaysOnTop(true);
        frame.setBounds(120, 80, 1000, 680);
        frame.setVisible(true);
        Thread.sleep(2500);

        frame.showFileBrowserPage(null);
        Thread.sleep(1500);
        shot("s7-window.png");

        toggleMax();
        Thread.sleep(1600);
        shot("s7-max.png");

        // 最大化状态下“进入子文件夹”（用户反馈显示不全的场景）
        frame.navigateFileFolder("videos");
        Thread.sleep(1500);
        shot("s7-max-subfolder.png");
        frame.navigateFileFolder("");
        Thread.sleep(800);

        toggleMax();
        Thread.sleep(1600);
        shot("s7-restore.png");

        // 网格页在最大化下也要保持列数
        frame.setNav("all");
        Thread.sleep(800);
        toggleMax();
        Thread.sleep(1500);
        shot("s7-grid-max.png");
        toggleMax();
        Thread.sleep(1000);

        // 背景图选择器
        Path pics = dataDir.resolve("pics");
        Files.createDirectories(pics);
        Files.createDirectories(pics.resolve("风景"));
        makeImage(pics.resolve("blue.png"), 0x1E3A8A, 0x60A5FA);
        makeImage(pics.resolve("sunset.png"), 0x7C2D12, 0xF59E0B);
        makeImage(pics.resolve("forest.png"), 0x064E3B, 0x34D399);
        makeImage(pics.resolve("风景/mountain.png"), 0x312E81, 0x818CF8);
        Thread.sleep(300);

        File startPics = pics.toFile();
        new Thread(() -> SwingUtilities.invokeLater(() -> {
            File f = videotag.ui.ImageChooser.choose(frame, startPics);
            System.out.println("选择结果：" + f);
        })).start();
        Thread.sleep(2500);
        shotWindow("s7-chooser.png", "选择背景图片");
        Window dlg = findDialog("选择背景图片");
        if (dlg != null) {
            Rectangle b = dlg.getBounds();
            // 点第二行第一个图片磁贴（第一行是「上一级」与「风景」文件夹）
            int cx = b.x + 24 + 76;
            int cy = b.y + 145 + 132 + 12 + 60;
            robot.mouseMove(cx, cy);
            robot.mousePress(java.awt.event.InputEvent.BUTTON1_DOWN_MASK);
            robot.mouseRelease(java.awt.event.InputEvent.BUTTON1_DOWN_MASK);
            Thread.sleep(1200);
            shotWindow("s7-chooser-selected.png", "选择背景图片");
        }
        robot.keyPress(KeyEvent.VK_ESCAPE);
        robot.keyRelease(KeyEvent.VK_ESCAPE);
        Thread.sleep(600);

        // 设置页：每排数量调节
        new Thread(() -> SwingUtilities.invokeLater(() ->
                videotag.ui.ManageDialogs.showSettings(frame, frame))).start();
        Thread.sleep(2200);
        shotWindow("s7-settings.png", "设置");
        robot.keyPress(KeyEvent.VK_ESCAPE);
        robot.keyRelease(KeyEvent.VK_ESCAPE);
        Thread.sleep(500);

        System.out.println(failed == 0 ? "done" : ("FAILED " + failed));
        System.exit(failed == 0 ? 0 : 1);
    }

    private static void makeImage(Path file, int c1, int c2) throws Exception {
        BufferedImage img = new BufferedImage(640, 360, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setPaint(new GradientPaint(0, 0, new java.awt.Color(c1), 640, 360, new java.awt.Color(c2)));
        g.fillRect(0, 0, 640, 360);
        g.setColor(new java.awt.Color(255, 255, 255, 200));
        g.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 44));
        g.drawString(file.getFileName().toString(), 40, 200);
        g.dispose();
        ImageIO.write(img, "png", file.toFile());
    }

    private static void toggleMax() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try {
                Method m = MainFrame.class.getDeclaredMethod("toggleMax");
                m.setAccessible(true);
                m.invoke(frame);
            } catch (Exception ex) {
                System.out.println("toggleMax 失败：" + ex);
            }
        });
    }

    private static void shot(String name) throws Exception {
        Rectangle r = frame.getBounds();
        BufferedImage img = robot.createScreenCapture(r);
        ImageIO.write(img, "png", new File(name));
        System.out.println("saved " + name);
    }

    private static Window findDialog(String title) {
        for (Window w : Window.getWindows()) {
            if (!w.isShowing()) continue;
            String t = w instanceof java.awt.Dialog ? ((java.awt.Dialog) w).getTitle() : null;
            if (title.equals(t)) return w;
        }
        return null;
    }

    private static void shotWindow(String name, String title) throws Exception {
        Window target = findDialog(title);
        if (target == null) {
            failed++;
            System.out.println("!! 找不到窗口：" + title);
            return;
        }
        BufferedImage img = robot.createScreenCapture(target.getBounds());
        ImageIO.write(img, "png", new File(name));
        System.out.println("saved " + name + " " + target.getBounds());
    }
}
