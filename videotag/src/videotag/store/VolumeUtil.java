package videotag.store;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 卷识别工具：移动硬盘换盘符后仍能找回原库。
 * 双保险：卷序列号（vol 命令） + 库根目录的 .videotag.id 标记文件。
 */
public final class VolumeUtil {

    public static final String MARKER = ".videotag.id";
    private static final Pattern SERIAL = Pattern.compile("([0-9A-Fa-f]{4}-[0-9A-Fa-f]{4})");
    /** 只接受盘符根（如 F:\ 或 F:），防止把任意字符串传给 cmd /c vol 造成参数注入。 */
    private static final Pattern DRIVE_ROOT = Pattern.compile("^[A-Za-z]:\\\\?$");
    private static final Map<String, String> serialCache = new HashMap<>();

    private VolumeUtil() {
    }

    /** 返回卷根，例如 F:\ 。非 Windows 返回 "/"。 */
    public static String volumeRoot(Path p) {
        Path abs = p.toAbsolutePath();
        Path root = abs.getRoot();
        return root == null ? "/" : root.toString();
    }

    /** 相对卷根的路径，使用 '/' 分隔。 */
    public static String relFromVolume(Path p) {
        Path abs = p.toAbsolutePath();
        Path root = abs.getRoot();
        if (root == null) return abs.toString().replace('\\', '/');
        try {
            return root.relativize(abs).toString().replace('\\', '/');
        } catch (Exception e) {
            return "";
        }
    }

    public static List<File> listRoots() {
        List<File> out = new ArrayList<>();
        File[] roots = File.listRoots();
        if (roots != null) {
            for (File f : roots) {
                if (f.isDirectory()) out.add(f);
            }
        }
        return out;
    }

    /** 读取卷序列号，例如 1A2B-3C4D；失败返回 null。 */
    public static String serial(String volumeRoot) {
        if (volumeRoot == null || volumeRoot.isEmpty()) return null;
        String key = volumeRoot.replace('/', '\\');
        if (!DRIVE_ROOT.matcher(key).matches()) return null;
        if (serialCache.containsKey(key)) return serialCache.get(key);
        String result = null;
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win")) {
            result = queryWindowsSerial(key);
        }
        serialCache.put(key, result);
        return result;
    }

    private static String queryWindowsSerial(String root) {
        String letter = root.endsWith("\\") ? root.substring(0, root.length() - 1) : root;
        Process p = null;
        try {
            ProcessBuilder pb = new ProcessBuilder("cmd", "/c", "vol", letter);
            pb.redirectErrorStream(true);
            p = pb.start();
            byte[] bytes = p.getInputStream().readAllBytes();
            if (!p.waitFor(4, TimeUnit.SECONDS)) {
                p.destroyForcibly();
            }
            String text = new String(bytes, Charset.defaultCharset());
            Matcher m = SERIAL.matcher(text);
            if (m.find()) return m.group(1).toUpperCase();
        } catch (Exception ignored) {
        } finally {
            if (p != null && p.isAlive()) p.destroyForcibly();
        }
        return null;
    }

    public static String readMarker(File dir) {
        try {
            Path f = dir.toPath().resolve(MARKER);
            if (!Files.isRegularFile(f)) return null;
            String s = Files.readString(f, StandardCharsets.UTF_8).trim();
            return s.isEmpty() ? null : s;
        } catch (Exception e) {
            return null;
        }
    }

    /** 写入标记文件；无权限时静默失败（此时仅靠卷序列号识别）。 */
    public static boolean writeMarker(File dir, String markerId) {
        try {
            Path f = dir.toPath().resolve(MARKER);
            if (Files.isRegularFile(f)) {
                String cur = Files.readString(f, StandardCharsets.UTF_8).trim();
                if (!cur.isEmpty()) return true;
            }
            Files.writeString(f, markerId + "\n", StandardCharsets.UTF_8);
            try {
                Files.setAttribute(f, "dos:hidden", true);
            } catch (Exception ignored) {
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static String newMarkerId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    /** 根据卷相对路径在指定卷根下重建绝对路径。 */
    public static File resolveFromVolume(File root, String relFromVolume) {
        if (relFromVolume == null || relFromVolume.isEmpty()) return root;
        File f = new File(root, relFromVolume.replace('/', File.separatorChar));
        return f;
    }

    public static String relative(File root, File file) {
        try {
            Path r = root.toPath().toAbsolutePath().normalize();
            Path f = file.toPath().toAbsolutePath().normalize();
            String s = r.relativize(f).toString();
            return s.replace('\\', '/');
        } catch (Exception e) {
            throw new UncheckedIOException(new IOException("无法计算相对路径"));
        }
    }
}
