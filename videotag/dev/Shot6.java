import videotag.model.AppData;
import videotag.model.CollectionDef;
import videotag.model.FolderTagRule;
import videotag.model.Library;
import videotag.model.Tag;
import videotag.model.VideoItem;
import videotag.store.Store;
import videotag.ui.MainFrame;
import videotag.ui.Theme;
import videotag.ui.UiKit;
import videotag.ui.VideoCard;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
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
 * 开发期可视化自检（不属于产品代码）：文件夹浏览页的打标模式、方向键、磁贴规则胶囊、拖拽高亮。
 * <p>
 * 用 示例演示视频 建临时媒体库，不修改真实数据；截图输出到工作目录。
 */
public class Shot6 {

    /** 示例视频目录：默认取程序目录下的「示例演示视频」，可用 -Dvideotag.demo=路径 覆盖。 */
    private static final String DEMO = System.getProperty("videotag.demo", "示例演示视频");
    private static MainFrame frame;
    private static Robot robot;
    private static int failed = 0;
    private static AppData data;

    public static void main(String[] args) throws Exception {
        Theme.installDefaults();
        File demoDir = new File(DEMO);
        if (!demoDir.isDirectory()) {
            System.out.println("跳过：示例视频目录不存在 → " + demoDir.getAbsolutePath()
                    + "（可用 -Dvideotag.demo=路径 指定）");
            return;
        }
        robot = new Robot();
        Path dataDir = Files.createTempDirectory("videotag-shot6");
        System.setProperty("videotag.data", dataDir.toString());

        Path media = dataDir.resolve("media");
        Files.createDirectories(media);
        Path srcRoot = new File(DEMO).toPath();
        String firstRel = null;
        try (var walk = Files.walk(srcRoot)) {
            for (Path p : walk.filter(Files::isRegularFile).toList()) {
                if (!p.getFileName().toString().toLowerCase().endsWith(".mp4")) continue;
                String rel = srcRoot.relativize(p).toString();
                if (firstRel == null) firstRel = rel;
                Path dst = media.resolve(rel);
                Files.createDirectories(dst.getParent());
                Files.copy(p, dst);
            }
        }
        // 给「规则目录」放一个视频并挂上规则，检查磁贴底部的标签胶囊
        Files.createDirectories(media.resolve("规则目录"));
        if (firstRel != null) {
            Files.copy(media.resolve(firstRel), media.resolve("规则目录/rule-demo.mp4"));
        }

        Store store = Store.defaultStore();
        data = new AppData();
        Library lib = new Library("lib-shot6", "示例演示视频");
        lib.rootPath = media.toString();
        lib.markerId = "shot6-demo";
        data.libraries.add(lib);

        Tag l1 = new Tag("t-dance", "舞蹈", 1);
        Tag l2 = new Tag("t-author", "作者", 2);
        Tag l3 = new Tag("t-practice", "练习", 3);
        data.addTag(l1);
        data.addTag(l2);
        data.addTag(l3);

        CollectionDef col = new CollectionDef("c-dance", "舞蹈合集");
        col.tagIds.add(l1.id);
        data.collections.add(col);

        FolderTagRule rule = new FolderTagRule();
        rule.libId = lib.id;
        rule.dir = "规则目录";
        rule.includeSubfolders = true;
        rule.l3.add(l3.id);
        data.folderRules.add(rule);
        data.rebuildIndexes();
        store.save(data);

        frame = new MainFrame(store);
        frame.setAlwaysOnTop(true);
        frame.setVisible(true);
        Thread.sleep(2500);

        frame.showFileBrowserPage(null);
        Thread.sleep(1500);
        shot("s6-files.png");

        // 1) 点击视频卡片 → 左侧高亮应立刻跟随
        VideoCard card = firstCard();
        if (card != null) {
            Point p = card.getLocationOnScreen();
            robot.mouseMove(p.x + card.getWidth() / 2, p.y + 40);
            robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
            robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
            Thread.sleep(700);
            boolean ok = frame.selectedVideo() == card.video();
            report(ok, "点击卡片立即选中", ok ? null : frame.selectedVideo());
            shot("s6-selected.png");
        } else {
            report(false, "找到视频卡片", "卡片为空");
        }

        // 2) 打开打标模式
        clickButtonContaining("打标模式");
        Thread.sleep(1000);
        shot("s6-tagmode.png");
        VideoItem before = frame.selectedVideo();

        // 3) 点一级标签 → 生效
        UiKit.Chip chip = findChip("舞蹈");
        if (chip != null && before != null) {
            click(chip);
            Thread.sleep(600);
            boolean ok = before.l1 != null && before.l1.equals("t-dance");
            report(ok, "点标签生效", "l1=" + before.l1);
        } else {
            report(false, "找到一级标签胶囊", "未找到");
        }

        // 4) 点三级标签 → 追加
        UiKit.Chip chip3 = findChip("练习");
        if (chip3 != null && before != null) {
            click(chip3);
            Thread.sleep(600);
            report(before.l3.contains("t-practice"), "三级标签追加", before.l3);
        }
        shot("s6-tagged.png");

        // 5) 方向键：→ 跳过 / Enter 完成并下一个
        VideoItem cur = frame.selectedVideo();
        robot.keyPress(KeyEvent.VK_RIGHT);
        robot.keyRelease(KeyEvent.VK_RIGHT);
        Thread.sleep(700);
        boolean moved = frame.selectedVideo() != cur;
        report(moved, "→ 切到下一个视频", frame.selectedVideo() == null ? "null" : frame.selectedVideo().name());
        shot("s6-next.png");

        robot.keyPress(KeyEvent.VK_ENTER);
        robot.keyRelease(KeyEvent.VK_ENTER);
        Thread.sleep(600);
        System.out.println("Enter 之后：selected=" + (frame.selectedVideo() == null ? "null"
                : frame.selectedVideo().name()));

        // 6) Esc 退出打标模式，方向键出现焦点框
        robot.keyPress(KeyEvent.VK_ESCAPE);
        robot.keyRelease(KeyEvent.VK_ESCAPE);
        Thread.sleep(700);
        report(hasButton("打标模式"), "Esc 退出打标模式", "未找到打标模式按钮");
        robot.keyPress(KeyEvent.VK_DOWN);
        robot.keyRelease(KeyEvent.VK_DOWN);
        Thread.sleep(400);
        robot.keyPress(KeyEvent.VK_DOWN);
        robot.keyRelease(KeyEvent.VK_DOWN);
        Thread.sleep(400);
        shot("s6-keynav.png");

        // 7) 磁贴规则胶囊（回到媒体库根目录看文件夹磁贴）
        frame.showFileBrowserPage("");
        Thread.sleep(1000);
        shot("s6-rule-tile.png");

        // 8) 拖到大类：模拟拖动，检查目标高亮（拖拽中截图）
        frame.showFileBrowserPage(null);
        Thread.sleep(800);
        VideoCard dragCard = firstCard();
        JComponent colItem = findCollectionNav("舞蹈合集");
        if (dragCard != null && colItem != null) {
            Point from = dragCard.getLocationOnScreen();
            Point to = colItem.getLocationOnScreen();
            robot.mouseMove(from.x + dragCard.getWidth() / 2, from.y + 40);
            robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
            for (int i = 1; i <= 12; i++) {
                robot.mouseMove(from.x + dragCard.getWidth() / 2 + (to.x - from.x) * i / 12,
                        from.y + 40 + (to.y + colItem.getHeight() / 2 - from.y - 40) * i / 12);
                Thread.sleep(40);
            }
            Thread.sleep(700);
            shot("s6-drop-hover.png");
            robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
            Thread.sleep(1200);
            shot("s6-drop-done.png");
            System.out.println("拖拽后对话框/提示已弹出（人工看截图）");
        } else {
            System.out.println("!! 找不到拖拽源或大类条目");
        }

        System.out.println(failed == 0 ? "done" : ("FAILED " + failed));
        System.exit(failed == 0 ? 0 : 1);
    }

    private static void report(boolean ok, String name, Object detail) {
        if (ok) {
            System.out.println("[ OK ] " + name);
        } else {
            failed++;
            System.out.println("[FAIL] " + name + (detail == null ? "" : "：" + detail));
        }
    }

    // ------------------------------------------------------------ 工具

    private static void shot(String name) throws Exception {
        Rectangle r = frame.getBounds();
        BufferedImage img = robot.createScreenCapture(r);
        ImageIO.write(img, "png", new File(name));
        System.out.println("saved " + new File(name).getAbsolutePath());
    }

    private static void click(Component c) {
        Point p = c.getLocationOnScreen();
        robot.mouseMove(p.x + c.getWidth() / 2, p.y + c.getHeight() / 2);
        robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
        robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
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

    private static boolean hasButton(String text) {
        List<javax.swing.JButton> all = new ArrayList<>();
        for (Window w : Window.getWindows()) collect(w, javax.swing.JButton.class, all);
        for (javax.swing.JButton b : all) {
            if (b.isShowing() && text.equals(b.getText())) return true;
        }
        return false;
    }

    private static UiKit.Chip findChip(String text) {
        List<UiKit.Chip> all = new ArrayList<>();
        for (Window w : Window.getWindows()) collect(w, UiKit.Chip.class, all);
        for (UiKit.Chip c : all) {
            if (c.isShowing() && text.equals(c.text())) return c;
        }
        return null;
    }

    private static VideoCard firstCard() {
        List<VideoCard> all = new ArrayList<>();
        for (Window w : Window.getWindows()) collect(w, VideoCard.class, all);
        for (VideoCard c : all) if (c.isShowing()) return c;
        return null;
    }

    private static JComponent findCollectionNav(String name) {
        List<JComponent> all = new ArrayList<>();
        for (Window w : Window.getWindows()) collect(w, JComponent.class, all);
        for (JComponent c : all) {
            if (!c.getClass().getSimpleName().equals("NavItem") || !c.isShowing()) continue;
            String tip = c.getToolTipText();
            if (tip != null && tip.contains(name)) return c;
        }
        return null;
    }

    private static <T> void collect(Container root, Class<T> type, List<T> out) {
        if (root == null) return;
        for (Component c : root.getComponents()) {
            if (type.isInstance(c)) out.add(type.cast(c));
            if (c instanceof Container) collect((Container) c, type, out);
        }
    }
}
