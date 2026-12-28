import videotag.model.AppData;
import videotag.model.Library;
import videotag.store.Store;
import videotag.ui.MainFrame;
import videotag.ui.Theme;
import videotag.ui.UiKit;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 开发期可视化自检（不属于产品代码）：
 * 用 示例演示视频 建一个临时媒体库，检查
 * 1) 滚动/悬停时缩略图是否侵入顶部按钮条；
 * 2) 文件夹下拉顶部行是否为“此文件夹全部视频”；
 * 3) 侧栏右键菜单；
 * 4) 自绘目录选择器（按钮对比度、双击进入子文件夹）。
 */
public class Shot5 {

    /** 示例视频目录：默认取程序目录下的「示例演示视频」，可用 -Dvideotag.demo=路径 覆盖。 */
    private static final String DEMO = System.getProperty("videotag.demo", "示例演示视频");
    private static MainFrame frame;
    private static Robot robot;

    public static void main(String[] args) throws Exception {
        Theme.installDefaults();
        File demoDir = new File(DEMO);
        if (!demoDir.isDirectory()) {
            System.out.println("跳过：示例视频目录不存在 → " + demoDir.getAbsolutePath()
                    + "（可用 -Dvideotag.demo=路径 指定）");
            return;
        }
        robot = new Robot();
        Path dataDir = Files.createTempDirectory("videotag-shot");
        System.setProperty("videotag.data", dataDir.toString());

        // 复制 4 份到临时目录，制造足够多的卡片用于滚动/悬停测试（不改动原示例目录）
        Path media = dataDir.resolve("media");
        Files.createDirectories(media);
        Path srcRoot = new File(DEMO).toPath();
        try (var walk = Files.walk(srcRoot)) {
            for (Path p : walk.filter(Files::isRegularFile).toList()) {
                if (!p.getFileName().toString().toLowerCase().endsWith(".mp4")) continue;
                String rel = srcRoot.relativize(p).toString();
                for (int copy = 1; copy <= 4; copy++) {
                    String name = copy == 1 ? rel : rel.replace(".mp4", " - " + copy + ".mp4");
                    Path dst = media.resolve(name);
                    Files.createDirectories(dst.getParent());
                    Files.copy(p, dst);
                }
            }
        }

        Store store = Store.defaultStore();
        AppData data = new AppData();
        Library lib = new Library("libtest", "示例演示视频");
        lib.rootPath = media.toString();
        lib.markerId = "shot5-demo";
        data.libraries.add(lib);
        videotag.model.CollectionDef demoCol = new videotag.model.CollectionDef("shotcol", "示例合集");
        demoCol.note = "截图用";
        data.collections.add(demoCol);
        data.settings.autoSyncOnStart = true;
        store.save(data);

        frame = new MainFrame(store);
        frame.setAlwaysOnTop(true);
        frame.setVisible(true);
        Thread.sleep(2500);
        shot("v3-top.png");

        JScrollPane grid = findGrid();
        if (grid != null) {
            grid.getVerticalScrollBar().setValue(900);
            Point p = grid.getLocationOnScreen();
            robot.mouseMove(p.x + 320, p.y + 6);
            Thread.sleep(1200);
            shot("v3-scrolled.png");

            grid.getVerticalScrollBar().setValue(90);
            robot.mouseMove(p.x + 320, p.y + 8);
            Thread.sleep(1200);
            shot("v3-near-top.png");
        } else {
            System.out.println("!! 找不到主列表滚动区");
        }

        clickButtonContaining("文件夹");
        Thread.sleep(800);
        shot("v3-folderpopup.png");
        System.out.println("一级弹窗行：" + popupRowTexts());
        JComponent ccc = findInAnyWindow("FolderRow", "CCC-D");
        if (ccc != null) {
            Point cp = ccc.getLocationOnScreen();
            robot.mouseMove(cp.x + 60, cp.y + ccc.getHeight() / 2);
            Thread.sleep(900);
            shot("v3-folderpopup-l2.png");
            System.out.println("二级弹窗行：" + popupRowTexts());
        } else {
            System.out.println("!! 找不到 CCC-D 行");
        }
        robot.keyPress(KeyEvent.VK_ESCAPE);
        robot.keyRelease(KeyEvent.VK_ESCAPE);
        Thread.sleep(500);

        // 侧栏右键（媒体库条目）
        JComponent libItem = findNavWithTooltip("右键：重命名 / 刷新");
        if (libItem != null) {
            Point p = libItem.getLocationOnScreen();
            robot.mouseMove(p.x + 60, p.y + libItem.getHeight() / 2);
            robot.mousePress(InputEvent.BUTTON3_DOWN_MASK);
            robot.mouseRelease(InputEvent.BUTTON3_DOWN_MASK);
            Thread.sleep(800);
            shot("v3-contextmenu.png");
            robot.keyPress(KeyEvent.VK_ESCAPE);
            robot.keyRelease(KeyEvent.VK_ESCAPE);
            Thread.sleep(400);
        } else {
            System.out.println("!! 找不到媒体库侧栏条目");
        }

        rightClickNav("右键：重命名 / 删除", "v3-contextmenu-tag.png");
        rightClickNav("右键：重命名 / 编辑 / 删除", "v3-contextmenu-col.png");

        frame.showFileBrowserPage(null);
        Thread.sleep(1200);
        shot("v3-files.png");

        // 目录选择器
        SwingUtilities.invokeLater(() ->
                System.out.println("chooser -> " + UiKit.chooseDirectory(frame, "选择视频文件夹（测试）",
                        new File(System.getProperty("user.dir")), null)));
        Thread.sleep(1800);
        Window chooser = findDialog("选择视频文件夹（测试）");
        if (chooser != null) {
            shotWindow("v3-chooser.png", chooser);
            System.out.println("双击 videotag：" + doubleClickRow(chooser, "videotag"));
            Thread.sleep(1000);
            System.out.println("双击 示例演示视频：" + doubleClickRow(chooser, "示例演示视频"));
            Thread.sleep(1200);
            shotWindow("v3-chooser-entered.png", chooser);
            System.out.println("进入后路径框 = " + textsIn(chooser));
            robot.keyPress(KeyEvent.VK_ESCAPE);
            robot.keyRelease(KeyEvent.VK_ESCAPE);
        } else {
            System.out.println("!! 选择器没打开");
        }

        System.out.println("done");
        System.exit(0);
    }

    // ------------------------------------------------------------ 工具

    private static void shot(String name) throws Exception {
        Rectangle r = frame.getBounds();
        BufferedImage img = robot.createScreenCapture(r);
        ImageIO.write(img, "png", new File(name));
        System.out.println("saved " + new File(name).getAbsolutePath());
    }

    private static void shotWindow(String name, Window w) throws Exception {
        Rectangle r = w.getBounds();
        BufferedImage img = robot.createScreenCapture(r);
        ImageIO.write(img, "png", new File(name));
        System.out.println("saved " + new File(name).getAbsolutePath());
    }

    private static JScrollPane findGrid() {
        List<JScrollPane> all = new ArrayList<>();
        for (Window w : Window.getWindows()) collect(w, JScrollPane.class, all);
        for (JScrollPane sp : all) {
            if (!sp.isShowing()) continue;
            if (SwingUtilities.getAncestorOfClass(UiKit.ClipHost.class, sp) != null) return sp;
        }
        return null;
    }

    private static JComponent findNavWithTooltip(String part) {
        List<JComponent> all = new ArrayList<>();
        for (Window w : Window.getWindows()) collect(w, JComponent.class, all);
        for (JComponent c : all) {
            if (!c.getClass().getSimpleName().equals("NavItem") || !c.isShowing()) continue;
            String tip = c.getToolTipText();
            if (tip != null && tip.contains(part)) return c;
        }
        return null;
    }

    private static void rightClickNav(String tipPart, String shotName) throws Exception {
        JComponent item = findNavWithTooltip(tipPart);
        if (item == null) {
            System.out.println("!! 找不到侧栏条目：" + tipPart);
            return;
        }
        Point p = item.getLocationOnScreen();
        robot.mouseMove(p.x + 60, p.y + item.getHeight() / 2);
        robot.mousePress(InputEvent.BUTTON3_DOWN_MASK);
        robot.mouseRelease(InputEvent.BUTTON3_DOWN_MASK);
        Thread.sleep(700);
        shot(shotName);
        robot.keyPress(KeyEvent.VK_ESCAPE);
        robot.keyRelease(KeyEvent.VK_ESCAPE);
        Thread.sleep(300);
    }

    private static void clickButtonContaining(String text) {
        List<javax.swing.JButton> all = new ArrayList<>();
        for (Window w : Window.getWindows()) collect(w, javax.swing.JButton.class, all);
        for (javax.swing.JButton b : all) {
            if (b.isShowing() && b.getText() != null && b.getText().contains(text)) {
                b.doClick();
                System.out.println("点击：" + b.getText());
                return;
            }
        }
        System.out.println("!! 找不到按钮：" + text);
    }

    private static String popupRowTexts() {
        List<JComponent> rows = new ArrayList<>();
        for (Window w : Window.getWindows()) collect(w, JComponent.class, rows);
        StringBuilder sb = new StringBuilder();
        for (JComponent c : rows) {
            if (!c.getClass().getSimpleName().equals("FolderRow") || !c.isShowing()) continue;
            sb.append('「').append(c.getToolTipText()).append('」');
        }
        return sb.toString();
    }

    private static Window findDialog(String title) {
        for (Window w : Window.getWindows()) {
            if (w instanceof JDialog && w.isShowing()) {
                String t = ((JDialog) w).getTitle();
                if (title.equals(t)) return w;
            }
        }
        return null;
    }

    private static JComponent findIn(Window w, String simpleName, String tooltipPart) {
        List<JComponent> all = new ArrayList<>();
        collect(w, JComponent.class, all);
        for (JComponent c : all) {
            if (!c.getClass().getSimpleName().equals(simpleName)) continue;
            String tip = c.getToolTipText();
            if (tip != null && tip.contains(tooltipPart)) return c;
        }
        return null;
    }

    private static JComponent findInAnyWindow(String simpleName, String tooltipPart) {
        List<JComponent> all = new ArrayList<>();
        for (Window w : Window.getWindows()) collect(w, JComponent.class, all);
        for (JComponent c : all) {
            if (!c.isShowing() || !c.getClass().getSimpleName().equals(simpleName)) continue;
            String tip = c.getToolTipText();
            if (tip != null && tip.contains(tooltipPart)) return c;
        }
        return null;
    }

    /** 双击目录行（单击选中 + 双击进入）；返回是否找到了该行。 */
    private static boolean doubleClickRow(Window w, String tooltipPart) throws Exception {
        JComponent row = findIn(w, "FolderRow", tooltipPart);
        if (row == null) return false;
        Point p = row.getLocationOnScreen();
        robot.mouseMove(p.x + 60, p.y + row.getHeight() / 2);
        robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
        robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
        robot.delay(120);
        robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
        robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
        return true;
    }

    private static String textsIn(Container c) {
        StringBuilder sb = new StringBuilder();
        List<JTextField> fields = new ArrayList<>();
        collect(c, JTextField.class, fields);
        for (JTextField f : fields) sb.append('[').append(f.getText()).append(']');
        return sb.toString();
    }

    private static <T> void collect(Container c, Class<T> type, List<T> out) {
        for (Component comp : c.getComponents()) {
            if (type.isInstance(comp)) out.add(type.cast(comp));
            if (comp instanceof Container) collect((Container) comp, type, out);
        }
    }
}
