import videotag.model.Library;
import videotag.store.Store;
import videotag.ui.MainFrame;
import videotag.ui.Theme;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JScrollPane;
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
import java.util.ArrayList;
import java.util.List;

/** 开发期可视化自检（不属于产品代码）：文件夹弹窗、文件夹浏览页、滚动穿透。 */
public class Shot4 {

    private static MainFrame frame;
    private static Robot robot;

    public static void main(String[] args) throws Exception {
        Theme.installDefaults();
        robot = new Robot();
        frame = new MainFrame(Store.defaultStore());
        frame.setAlwaysOnTop(true);
        frame.setVisible(true);
        Thread.sleep(1400);
        shot("v2-top.png");

        Library best = null;
        int bestCount = -1;
        for (Library l : frame.data().libraries) {
            int n = frame.data().videosOfLibrary(l.id).size();
            if (n > bestCount) {
                bestCount = n;
                best = l;
            }
        }
        if (best != null) {
            frame.setNav("lib:" + best.id);
            System.out.println("导航到 " + best.name + " 视频数=" + bestCount);
        }
        Thread.sleep(1500);
        shot("v2-lib.png");

        clickText(frame, "文件夹");
        Thread.sleep(700);
        shot("v2-foldermenu.png");

        List<JComponent> rows = findByName("FolderRow");
        System.out.println("ROWS-BEFORE = " + rows.size());
        if (rows.size() > 2) {
            JComponent row = rows.get(2);
            Point p = row.getLocationOnScreen();
            System.out.println("HOVER-ROW = " + p + " " + row.getSize());
            robot.mouseMove(p.x + 40, p.y + row.getHeight() / 2);
            Thread.sleep(1000);
            shot("v2-folderhover.png");
            System.out.println("ROWS-AFTER = " + findByName("FolderRow").size());
            robot.mouseWheel(4);
            Thread.sleep(500);
            shot("v2-folderscroll.png");

            // 鼠标中键拖动滚动
            JScrollPane pop = findPopupScroll();
            if (pop != null) {
                pop.getVerticalScrollBar().setValue(0);
                Thread.sleep(300);
                int v0 = pop.getVerticalScrollBar().getValue();
                Point sp = row.getLocationOnScreen();
                robot.mouseMove(sp.x + 60, sp.y + 12);
                robot.mousePress(InputEvent.BUTTON2_DOWN_MASK);
                for (int i = 0; i < 6; i++) {
                    robot.mouseMove(sp.x + 60, sp.y + 12 - i * 10);
                    Thread.sleep(60);
                }
                robot.mouseRelease(InputEvent.BUTTON2_DOWN_MASK);
                Thread.sleep(400);
                System.out.println("MIDDLE-DRAG " + v0 + " -> " + pop.getVerticalScrollBar().getValue());
                shot("v2-foldermiddle.png");
            } else {
                System.out.println("!! 没找到弹窗滚动区");
            }
        }
        robot.keyPress(KeyEvent.VK_ESCAPE);
        robot.keyRelease(KeyEvent.VK_ESCAPE);
        Thread.sleep(400);

        JScrollPane grid = findListScroll();
        if (grid != null) {
            grid.getVerticalScrollBar().setValue(900);
            robot.mouseMove(frame.getX() + 120, frame.getY() + 380);
            Thread.sleep(1400);
            shot("v2-scrolled.png");
            grid.getVerticalScrollBar().setValue(60);
            Thread.sleep(900);
            shot("v2-scrolled-top.png");

            // 检查 tooltip 样式（是否为透明/无限宽）
            java.awt.Point safe = grid.getLocationOnScreen();
            robot.mouseMove(safe.x + 260, safe.y + 120);
            Thread.sleep(1800);
            for (JComponent c : findByName("JToolTip")) {
                System.out.println("TOOLTIP opaque=" + c.isOpaque() + " bg=" + c.getBackground()
                        + " size=" + c.getSize() + " at=" + c.getLocationOnScreen());
            }
            System.out.println("TOOLTIP-UI-bg=" + javax.swing.UIManager.getColor("ToolTip.background"));
            shot("v2-tooltip.png");
            robot.mouseMove(frame.getX() + 120, frame.getY() + 380);
            Thread.sleep(600);
        }

        frame.showFileBrowserPage(null);
        Thread.sleep(1500);
        shot("v2-files.png");

        List<JComponent> tiles = findByName("FolderTile");
        System.out.println("文件夹磁贴数 = " + tiles.size());
        if (!tiles.isEmpty()) {
            JComponent tile = tiles.get(0);
            Point p = tile.getLocationOnScreen();
            robot.mouseMove(p.x + 30, p.y + 30);
            robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
            robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
            Thread.sleep(1200);
            shot("v2-files-sub.png");
            System.out.println("已进入子文件夹");
        }
        System.out.println("done");
        System.exit(0);
    }

    private static List<JComponent> findByName(String simpleName) {
        List<JComponent> out = new ArrayList<>();
        for (Window w : Window.getWindows()) scan(w, simpleName, out);
        return out;
    }

    private static void scan(Container c, String name, List<JComponent> out) {
        for (Component comp : c.getComponents()) {
            if (comp.getClass().getSimpleName().equals(name) && comp instanceof JComponent) {
                JComponent jc = (JComponent) comp;
                if (jc.isShowing()) out.add(jc);
            }
            if (comp instanceof Container) scan((Container) comp, name, out);
        }
    }

    /** 找到文件夹弹窗里的滚动区（视图中含有 FolderRow）。 */
    private static JScrollPane findPopupScroll() {
        List<JScrollPane> all = new ArrayList<>();
        for (Window w : Window.getWindows()) collectScroll(w, all);
        for (JScrollPane sp : all) {
            Component view = sp.getViewport().getView();
            if (view instanceof Container && hasChild((Container) view, "FolderRow")) return sp;
        }
        return null;
    }

    private static boolean hasChild(Container c, String name) {
        for (Component comp : c.getComponents()) {
            if (comp.getClass().getSimpleName().equals(name)) return true;
            if (comp instanceof Container && hasChild((Container) comp, name)) return true;
        }
        return false;
    }

    private static JScrollPane findListScroll() {
        List<JScrollPane> all = new ArrayList<>();
        for (Window w : Window.getWindows()) collectScroll(w, all);
        for (JScrollPane sp : all) {
            if (sp.getViewport().getView() instanceof Container
                    && ((Container) sp.getViewport().getView()).getComponentCount() > 0
                    && sp.getVerticalScrollBar().getMaximum() > sp.getViewport().getHeight() * 2) return sp;
        }
        return null;
    }

    private static void collectScroll(Container c, List<JScrollPane> out) {
        for (Component comp : c.getComponents()) {
            if (comp instanceof JScrollPane) out.add((JScrollPane) comp);
            if (comp instanceof Container) collectScroll((Container) comp, out);
        }
    }

    private static void clickText(Container root, String text) {
        for (JButton b : buttons(root)) {
            if (b.getText() != null && b.getText().contains(text)) {
                System.out.println("点击按钮：" + b.getText());
                b.doClick();
                return;
            }
        }
        System.out.println("!! 找不到按钮：" + text);
    }

    private static List<JButton> buttons(Container c) {
        List<JButton> out = new ArrayList<>();
        collectButtons(c, out);
        return out;
    }

    private static void collectButtons(Container c, List<JButton> out) {
        for (Component comp : c.getComponents()) {
            if (comp instanceof JButton) out.add((JButton) comp);
            if (comp instanceof Container) collectButtons((Container) comp, out);
        }
    }

    private static void shot(String name) throws Exception {
        Rectangle r = frame.getBounds();
        BufferedImage img = robot.createScreenCapture(r);
        ImageIO.write(img, "png", new File(name));
        System.out.println("saved " + new File(name).getAbsolutePath());
    }
}
