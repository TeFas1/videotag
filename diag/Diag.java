import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.nio.charset.Charset;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import javax.swing.UIManager;

public class Diag {
    public static void main(String[] args) {
        System.out.println("java.version = " + System.getProperty("java.version"));
        System.out.println("file.encoding = " + System.getProperty("file.encoding"));
        System.out.println("defaultCharset = " + Charset.defaultCharset());
        System.out.println("sun.jnu.encoding = " + System.getProperty("sun.jnu.encoding"));
        System.out.println("L&F = " + UIManager.getSystemLookAndFeelClassName());
        System.out.println();
        String[] prefer = {"Microsoft YaHei UI", "微软雅黑", "Microsoft YaHei", "PingFang SC",
                "Segoe UI", "Noto Sans CJK SC", "SansSerif", "Dialog"};
        Set<String> avail = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String p : prefer) {
            boolean has = avail.contains(p);
            Font f = new Font(p, Font.PLAIN, 13);
            System.out.println(pad(p) + " available=" + has + " canDisplay中文=" + f.canDisplay('中')
                    + " resolvedFamily=" + f.getFamily());
        }
        System.out.println();
        System.out.println("--- 含 YaHei/Sim/Hei/Song/Kai/Ming 的字体 ---");
        for (String f : avail) {
            String low = f.toLowerCase();
            if (low.contains("yahei") || low.contains("sim") || low.contains("hei")
                    || low.contains("song") || low.contains("kai") || low.contains("ming") || f.contains("雅黑")) {
                System.out.println("  " + f);
            }
        }
        System.out.println();
        System.out.println("logical Dialog canDisplay中文 = " + new Font("Dialog", Font.PLAIN, 13).canDisplay('中'));
        System.out.println("实际选用字体 = " + probeTheme());
    }

    private static String probeTheme() {
        try {
            Class<?> c = Class.forName("videotag.ui.Theme");
            java.lang.reflect.Method m = c.getMethod("family");
            return String.valueOf(m.invoke(null));
        } catch (Throwable t) {
            return "（未找到 Theme：" + t + "）";
        }
    }

    private static String pad(String s) {
        StringBuilder sb = new StringBuilder(s);
        while (sb.length() < 22) sb.append(' ');
        return sb.toString();
    }
}
