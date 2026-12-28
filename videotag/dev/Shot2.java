import videotag.model.Tag;
import videotag.store.Store;
import videotag.ui.MainFrame;
import videotag.ui.Theme;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JTextField;
import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** 开发期交互自检（不属于产品代码）。 */
public class Shot2 {

    private static MainFrame frame;

    public static void main(String[] args) throws Exception {
        Theme.installDefaults();
        frame = new MainFrame(Store.defaultStore());
        frame.setLocation(30, 30);
        frame.setSize(1440, 880);
        frame.setAlwaysOnTop(true);
        frame.setVisible(true);

        // 0) 用例可重复且不伤真实数据：插入一个排在最前的临时一级标签，删除用例只会删它
        Tag probe = new Tag(videotag.model.AppData.newId(), "000-自检临时标签", 1);
        frame.data().addTag(probe);

        frame.showTagManagerPage();
        Thread.sleep(800);
        shot("shot-tagspage.png");

        int before = frame.data().byLevel(1).size();
        System.out.println("一级标签数(初始) = " + before);

        // 1) 行内删除：点第一个“删”
        click(frame, "删");
        Thread.sleep(400);
        shot("shot-tagdelete.png");
        click(dialogOrFrame(), "确认删除");
        Thread.sleep(400);
        int after = frame.data().byLevel(1).size();
        boolean probeGone = !frame.data().tags.contains(probe);
        System.out.println("一级标签数(删除后) = " + after + " -> "
                + (after == before - 1 && probeGone ? "OK" : "FAIL") + " 只删临时标签=" + probeGone);
        shot("shot-tagdeleted.png");

        // 2) 行内新增三级标签（输入框顺序：搜索框, L1, L2名称, L2分组, L3）
        int before3 = frame.data().byLevel(3).size();
        final String newName = "测试新增" + (System.currentTimeMillis() % 100000);
        JTextField f3 = nthField(frame, 4);
        if (f3 != null) {
            f3.setText(newName);
            List<JButton> addBtns = new ArrayList<>();
            collectButtons(frame, addBtns);
            List<JButton> matched = new ArrayList<>();
            for (JButton b : addBtns) {
                if (b.getText() != null && b.getText().replace(" ", "").equals("＋添加标签")) matched.add(b);
            }
            System.out.println("添加按钮数量=" + matched.size());
            if (matched.size() >= 3) {
                matched.get(2).doClick();
                System.out.println("点击第 3 个添加按钮");
            }
            Thread.sleep(600);
        }
        int after3 = frame.data().byLevel(3).size();
        boolean added = false;
        for (Tag t : frame.data().byLevel(3)) if (newName.equals(t.name)) added = true;
        System.out.println("三级标签数 " + before3 + " -> " + after3 + " 新增成功=" + added
                + " 数量正确=" + (after3 == before3 + 1));
        frame.saveNow();
        String json = java.nio.file.Files.readString(
                frame.store().file(), java.nio.charset.StandardCharsets.UTF_8);
        System.out.println("落盘包含新标签 = " + json.contains(newName));
        shot("shot-tagadded.png");

        // 清理：删掉本次插入的三级标签，避免污染真实数据
        frame.data().tags.removeIf(t -> newName.equals(t.name));
        frame.data().rebuildIndexes();
        frame.saveNow();
        System.out.println("已清理测试标签");

        // 3) 输入弹窗焦点检查
        new Thread(() -> {
            String s = videotag.ui.UiKit.prompt(frame, "输入测试", "请输入名称", "");
            System.out.println("prompt 返回值 = [" + s + "]");
        }).start();
        Thread.sleep(1200);
        JDialog dlg = findDialog();
        if (dlg != null) {
            JTextField tf = findField(dlg);
            System.out.println("输入弹窗存在=" + dlg.isVisible() + " 输入框=" + (tf != null)
                    + " 输入框有焦点=" + (tf != null && tf.isFocusOwner()));
            if (tf != null) {
                tf.setText("中文名字");
                System.out.println("输入框内容 = " + tf.getText());
            }
            shot("shot-prompt.png");
            click(dlg, "确定");
            Thread.sleep(500);
        } else {
            System.out.println("FAIL: 没有找到输入弹窗");
        }

        // 4) 返回列表
        click(frame, "← 返回视频列表");
        Thread.sleep(500);
        shot("shot-back.png");
        System.out.println("done");
        System.exit(0);
    }

    private static Container dialogOrFrame() {
        JDialog d = findDialog();
        return d != null ? d : frame;
    }

    private static JDialog findDialog() {
        for (Window w : Window.getWindows()) {
            if (w instanceof JDialog && w.isVisible()) return (JDialog) w;
        }
        return null;
    }

    private static void shot(String name) throws Exception {
        Robot robot = new Robot();
        BufferedImage img = robot.createScreenCapture(new Rectangle(30, 30, 1440, 880));
        File out = new File(name);
        ImageIO.write(img, "png", out);
        System.out.println("saved " + out.getAbsolutePath());
    }

    private static void click(Container root, String text) {
        JButton b = findButton(root, text);
        if (b == null) {
            System.out.println("!! 找不到按钮：" + text);
            return;
        }
        System.out.println("点击按钮：" + text);
        b.doClick();
    }

    private static JButton findButton(Container c, String text) {
        for (Component comp : c.getComponents()) {
            if (!comp.isVisible()) continue;
            if (comp instanceof JButton) {
                String t = ((JButton) comp).getText();
                if (t != null && t.replace(" ", "").equals(text.replace(" ", ""))) return (JButton) comp;
            }
            if (comp instanceof Container) {
                JButton b = findButton((Container) comp, text);
                if (b != null) return b;
            }
        }
        return null;
    }

    private static void collectButtons(Container c, List<JButton> out) {
        for (Component comp : c.getComponents()) {
            if (!comp.isVisible()) continue;
            if (comp instanceof JButton) out.add((JButton) comp);
            if (comp instanceof Container) collectButtons((Container) comp, out);
        }
    }

    private static JTextField findField(Container c) {
        for (Component comp : c.getComponents()) {
            if (comp instanceof JTextField) return (JTextField) comp;
            if (comp instanceof Container) {
                JTextField f = findField((Container) comp);
                if (f != null) return f;
            }
        }
        return null;
    }

    private static JTextField nthField(Container c, int index) {
        List<JTextField> fields = new ArrayList<>();
        collect(c, fields);
        return index < fields.size() ? fields.get(index) : null;
    }

    private static void collect(Container c, List<JTextField> out) {
        for (Component comp : c.getComponents()) {
            if (comp instanceof JTextField) out.add((JTextField) comp);
            if (comp instanceof Container) collect((Container) comp, out);
        }
    }
}
