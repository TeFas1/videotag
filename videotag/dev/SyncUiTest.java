import videotag.model.AppData;
import videotag.model.Library;
import videotag.model.VideoItem;
import videotag.store.Store;
import videotag.ui.MainFrame;
import videotag.ui.Theme;

import javax.swing.JButton;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.Robot;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 开发期集成自检：在真实主窗口里验证「外部移动/删除 → 刷新 → 标签保留、位置更新」。
 * 使用临时数据目录与临时复制的示例视频，不碰用户真实数据。
 */
public class SyncUiTest {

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
        Path dataDir = Files.createTempDirectory("videotag-syncui");
        System.setProperty("videotag.data", dataDir.toString());

        Path media = dataDir.resolve("media");
        Files.createDirectories(media);
        Path srcRoot = new File(DEMO).toPath();
        try (var walk = Files.walk(srcRoot)) {
            for (Path p : walk.filter(Files::isRegularFile).toList()) {
                if (!p.getFileName().toString().toLowerCase().endsWith(".mp4")) continue;
                Path dst = media.resolve(srcRoot.relativize(p).toString());
                Files.createDirectories(dst.getParent());
                Files.copy(p, dst);
            }
        }

        Store store = Store.defaultStore();
        AppData data = new AppData();
        Library lib = new Library("syncui", "同步测试库");
        lib.rootPath = media.toString();
        lib.markerId = "syncui";
        data.libraries.add(lib);
        store.save(data);

        frame = new MainFrame(store);
        frame.setVisible(true);
        waitQuiet(3500);

        System.out.println("启动后视频数 = " + frame.data().videos.size());

        VideoItem move = frame.data().videos.get(0);
        VideoItem del = frame.data().videos.get(1);
        String tagId = frame.data().tags.isEmpty() ? null : frame.data().tags.get(0).id;
        if (tagId != null) {
            move.l1 = tagId;
            frame.commit();
        }
        File moveSrc = new File(media.toFile(), move.rel);
        File delSrc = new File(media.toFile(), del.rel);
        String moveName = moveSrc.getName();

        Path targetDir = media.resolve("CCC-D").resolve("C");
        Files.createDirectories(targetDir);
        Files.move(moveSrc.toPath(), targetDir.resolve(moveName));
        Files.deleteIfExists(delSrc.toPath());

        SwingUtilities.invokeLater(frame::rescanAll);
        waitQuiet(1500);
        clickButtonWith("知道", "确定", "关闭");
        waitQuiet(1500);

        String rel = move.rel;
        boolean movedOk = rel != null && rel.toLowerCase().contains("ccc-d");
        boolean tagKept = tagId == null || tagId.equals(move.l1);
        boolean delGone = !frame.data().videos.contains(del);
        System.out.println("移动后 rel = " + rel);
        System.out.println("移动后标签 = " + move.l1 + "（期望 " + tagId + "）");
        System.out.println("剩余视频数 = " + frame.data().videos.size());
        System.out.println("CHECK 位置更新 = " + movedOk);
        System.out.println("CHECK 标签保留 = " + tagKept);
        System.out.println("CHECK 删除记录清除 = " + delGone);
        boolean ok = movedOk && tagKept && delGone;
        System.out.println(ok ? "SYNC UI PASS" : "SYNC UI FAIL");

        System.exit(ok ? 0 : 1);
    }

    private static void waitQuiet(long ms) throws Exception {
        Thread.sleep(ms);
    }

    private static void clickButtonWith(String... texts) {
        List<JButton> all = new ArrayList<>();
        for (Window w : Window.getWindows()) {
            if (w.isShowing()) collect(w, JButton.class, all);
        }
        for (JButton b : all) {
            if (!b.isShowing() || b.getText() == null) continue;
            for (String t : texts) {
                if (b.getText().contains(t)) {
                    Point p = b.getLocationOnScreen();
                    robot.mouseMove(p.x + b.getWidth() / 2, p.y + b.getHeight() / 2);
                    robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
                    robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
                    System.out.println("点击按钮：" + b.getText());
                    return;
                }
            }
        }
    }

    private static <T> void collect(Container c, Class<T> type, List<T> out) {
        for (Component comp : c.getComponents()) {
            if (type.isInstance(comp)) out.add(type.cast(comp));
            if (comp instanceof Container) collect((Container) comp, type, out);
        }
    }
}
