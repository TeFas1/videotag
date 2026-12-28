package videotag;

import videotag.store.Store;
import videotag.ui.MainFrame;
import videotag.ui.Theme;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Date;
import java.util.concurrent.atomic.AtomicLong;

/** 程序入口。 */
public final class Main {

    private static final AtomicLong LAST_REPORT = new AtomicLong();

    public static void main(String[] args) {
        if (args.length > 0 && "--selftest".equals(args[0])) {
            SelfTest.run();
            return;
        }
        installErrorHandler();
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        Theme.installDefaults();
        SwingUtilities.invokeLater(() -> {
            try {
                MainFrame frame = new MainFrame(Store.defaultStore());
                frame.setVisible(true);
            } catch (Throwable t) {
                report(t);
            }
        });
    }

    /**
     * 全局异常兜底：把错误写进数据目录的 error.log，并给出提示。
     * 用 javaw 启动时控制台不可见，没有这个机制就完全看不到报错。
     */
    private static void installErrorHandler() {
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> report(e));
        try {
            java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue().push(new java.awt.EventQueue() {
                @Override
                protected void dispatchEvent(java.awt.AWTEvent event) {
                    try {
                        super.dispatchEvent(event);
                    } catch (Throwable t) {
                        report(t);
                    }
                }
            });
        } catch (Throwable ignored) {
        }
    }

    private static void report(Throwable e) {
        StringBuilder sb = new StringBuilder();
        sb.append("==== ").append(new Date()).append(" ====\n");
        Throwable cur = e;
        int depth = 0;
        while (cur != null && depth++ < 5) {
            sb.append(depth == 1 ? "" : "Caused by: ").append(cur).append('\n');
            for (StackTraceElement el : cur.getStackTrace()) {
                sb.append("    at ").append(el).append('\n');
            }
            cur = cur.getCause();
        }
        Path logFile = Store.appDir().resolve("error.log");
        try {
            Files.createDirectories(logFile.getParent());
            Files.writeString(logFile, sb.toString(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception ignored) {
        }
        System.err.println(sb);

        long now = System.currentTimeMillis();
        long prev = LAST_REPORT.get();
        if (now - prev < 3000) return;
        LAST_REPORT.set(now);
        SwingUtilities.invokeLater(() -> {
            try {
                JOptionPane.showMessageDialog(null,
                        "发生了一个错误：\n" + e + "\n\n详细信息已写入日志：\n" + logFile,
                        "VideoTag 出错了", JOptionPane.ERROR_MESSAGE);
            } catch (Throwable ignored) {
            }
        });
    }

    private Main() {
    }
}
