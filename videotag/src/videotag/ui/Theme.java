package videotag.ui;

import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** 深色主题的配色与字体。 */
public final class Theme {

    public static final Color BG = new Color(0x0A0D12);
    public static final Color BG_2 = new Color(0x0E131A);
    public static final Color SURFACE = new Color(0x111720);
    public static final Color SURFACE_2 = new Color(0x161D27);
    public static final Color SURFACE_3 = new Color(0x1C2531);
    public static final Color LINE = new Color(0x232D3A);
    public static final Color LINE_HI = new Color(0x334155);
    public static final Color TEXT = new Color(0xE8EEF6);
    public static final Color TEXT_2 = new Color(0xB9C4D2);
    public static final Color MUTED = new Color(0x8290A3);
    public static final Color ACCENT = new Color(0x5B8CFF);
    public static final Color ACCENT_HI = new Color(0x7BA3FF);
    public static final Color L1 = new Color(0x6C9BFF);
    public static final Color L2 = new Color(0xB98BFF);
    public static final Color L3 = new Color(0x3FD3A5);
    public static final Color WARN = new Color(0xE8B44C);
    public static final Color DANGER = new Color(0xF06A75);
    public static final Color OK = new Color(0x43D17C);

    private static final String FAMILY;

    static {
        String[] prefer = {"Microsoft YaHei UI", "微软雅黑", "Microsoft YaHei", "PingFang SC", "Segoe UI", "Noto Sans CJK SC", "SansSerif"};
        Set<String> avail = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        String chosen = "SansSerif";
        for (String p : prefer) {
            if (avail.contains(p)) {
                chosen = p;
                break;
            }
        }
        // 兜底：确认这个字体真的能显示中文，否则所有中文都会变成方块
        if (!new Font(chosen, Font.PLAIN, 12).canDisplay('中')) {
            String[] fallback = {"微软雅黑", "Microsoft YaHei UI", "Microsoft YaHei", "SimSun", "Dialog", "SansSerif"};
            for (String fb : fallback) {
                if (avail.contains(fb) && new Font(fb, Font.PLAIN, 12).canDisplay('中')) {
                    chosen = fb;
                    break;
                }
            }
        }
        FAMILY = chosen;
    }

    private Theme() {
    }

    public static String family() {
        return FAMILY;
    }

    public static Font font(float size) {
        return font(size, false);
    }

    public static Font font(float size, boolean bold) {
        return new Font(FAMILY, bold ? Font.BOLD : Font.PLAIN, Math.max(9, Math.round(size)));
    }

    public static Font mono(float size) {
        return new Font("Consolas", Font.PLAIN, Math.max(9, Math.round(size)));
    }

    public static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }

    public static Color levelColor(int level) {
        switch (level) {
            case 1:
                return L1;
            case 2:
                return L2;
            default:
                return L3;
        }
    }

    public static Color mix(Color a, Color b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        return new Color(
                Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    /** 让 JFileChooser / 弹出菜单等原生组件的配色也跟随深色主题。 */
    public static void installDefaults() {
        try {
            UIManager.put("control", SURFACE_2);
            UIManager.put("info", SURFACE_2);
            UIManager.put("nimbusBase", SURFACE_2);
            UIManager.put("nimbusLightBackground", SURFACE_2);
            UIManager.put("text", TEXT);
            UIManager.put("Label.foreground", TEXT);
            UIManager.put("Label.background", SURFACE_2);
            UIManager.put("Panel.background", SURFACE_2);
            UIManager.put("Panel.foreground", TEXT);
            UIManager.put("OptionPane.background", SURFACE_2);
            UIManager.put("OptionPane.messageForeground", TEXT);
            UIManager.put("FileChooser.background", SURFACE_2);
            UIManager.put("FileChooser.foreground", TEXT);
            UIManager.put("FileChooser.listBackground", SURFACE);
            UIManager.put("FileChooser.listForeground", TEXT);
            UIManager.put("FileChooser.cancelButtonText", "取消");
            UIManager.put("FileChooser.openButtonText", "确定");
            UIManager.put("FileChooser.directoryOpenButtonText", "选择文件夹");
            UIManager.put("FileChooser.cancelButtonToolTipText", "取消");
            UIManager.put("FileChooser.openButtonToolTipText", "确定");
            UIManager.put("FileChooser.lookInLabelText", "位置");
            UIManager.put("FileChooser.fileNameLabelText", "文件夹名");
            UIManager.put("FileChooser.folderNameLabelText", "文件夹名");
            UIManager.put("FileChooser.filesOfTypeLabelText", "文件类型");
            UIManager.put("TextField.background", SURFACE_3);
            UIManager.put("TextField.foreground", TEXT);
            UIManager.put("TextField.caretForeground", ACCENT);
            UIManager.put("TextArea.background", SURFACE_3);
            UIManager.put("TextArea.foreground", TEXT);
            UIManager.put("List.background", SURFACE);
            UIManager.put("List.foreground", TEXT);
            UIManager.put("Table.background", SURFACE);
            UIManager.put("Table.foreground", TEXT);
            UIManager.put("Table.gridColor", LINE);
            UIManager.put("TableHeader.background", SURFACE_2);
            UIManager.put("TableHeader.foreground", TEXT_2);
            UIManager.put("ComboBox.background", SURFACE_3);
            UIManager.put("ComboBox.foreground", TEXT);
            UIManager.put("ComboBox.selectionBackground", ACCENT);
            UIManager.put("ComboBox.selectionForeground", Color.WHITE);
            UIManager.put("ToolTip.background", SURFACE_3);
            UIManager.put("ToolTip.foreground", TEXT);
            UIManager.put("ToolTip.border", javax.swing.BorderFactory.createLineBorder(LINE_HI));
            UIManager.put("ScrollPane.background", SURFACE);
            UIManager.put("Viewport.background", SURFACE);
            UIManager.put("Separator.foreground", LINE);
            UIManager.put("Button.foreground", TEXT);
            UIManager.put("Button.background", SURFACE_3);
            UIManager.put("Button.select", SURFACE_2);
            UIManager.put("Button.focus", alpha(ACCENT, 90));
            UIManager.put("OptionPane.buttonFont", font(12f));
            UIManager.put("FileChooser.listSelectionBackground", ACCENT);
            UIManager.put("FileChooser.listSelectionForeground", Color.WHITE);
        } catch (Exception ignored) {
        }
    }
}
