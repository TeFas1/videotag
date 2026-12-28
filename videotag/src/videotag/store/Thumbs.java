package videotag.store;

import videotag.model.VideoItem;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import javax.imageio.ImageIO;

/**
 * 缩略图缓存。用 ffmpeg 抽帧生成缩略图，找不到时回退到“同名图片作为封面”或纯色占位。
 * <p>
 * ffmpeg 探测顺序：`-Dvideotag.ffmpeg` → 环境变量 `VIDEOTAG_FFMPEG` →
 * 随包内置（`app\ffmpeg\ffmpeg.exe`、数据目录 `ffmpeg\ffmpeg.exe`）→ 系统 PATH。
 * 随包内置的是独立可执行程序（子进程调用，不做动态链接），因此普通用户开箱即用。
 * 全部为只读操作。
 */
public final class Thumbs {

    private static final Map<String, Image> cache = new HashMap<>();
    private static final Set<String> pending = new HashSet<>();
    private static final Set<String> missing = new HashSet<>();
    private static final ExecutorService POOL = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "thumb-worker");
        t.setDaemon(true);
        return t;
    });
    private static volatile boolean probeDone = false;
    private static volatile String ffmpeg = null;
    private static volatile String ffmpegSource = "";
    private static Path cacheDir;

    private Thumbs() {
    }

    public static void setCacheDir(Path dir) {
        cacheDir = dir;
        try {
            Files.createDirectories(dir);
        } catch (Exception ignored) {
        }
    }

    /** ffmpeg 可执行文件（绝对路径或 PATH 中的命令名）；找不到返回 null。 */
    public static synchronized String ffmpeg() {
        if (probeDone) return ffmpeg;
        probeDone = true;
        for (String c : candidates()) {
            if (probe(c)) {
                ffmpeg = c;
                ffmpegSource = describe(c);
                break;
            }
        }
        return ffmpeg;
    }

    public static boolean hasFfmpeg() {
        return ffmpeg() != null;
    }

    /** 人类可读的来源说明（内置 / PATH / 自定义），用于设置页与状态栏。 */
    public static String ffmpegSource() {
        ffmpeg();
        return ffmpegSource;
    }

    private static List<String> candidates() {
        List<String> out = new ArrayList<>();
        String prop = System.getProperty("videotag.ffmpeg", "").trim();
        if (!prop.isEmpty()) out.add(prop);
        String env = System.getenv("VIDEOTAG_FFMPEG");
        if (env != null && !env.trim().isEmpty()) out.add(env.trim());
        for (Path dir : builtinDirs()) {
            out.add(dir.resolve("ffmpeg.exe").toString());
            out.add(dir.resolve("bin").resolve("ffmpeg.exe").toString());
        }
        out.add("ffmpeg");
        out.add("ffmpeg.exe");
        return out;
    }

    /** 随包内置位置：数据目录旁（用户可替换）+ jpackage 的 app 目录。 */
    private static List<Path> builtinDirs() {
        List<Path> out = new ArrayList<>();
        try {
            Path data = Store.appDir();
            out.add(data.resolve("ffmpeg"));
            Path sibling = data.getParent();
            if (sibling != null) out.add(sibling.resolve("app").resolve("ffmpeg"));
        } catch (Exception ignored) {
        }
        try {
            Path base = Paths.get(Thumbs.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path dir = Files.isDirectory(base) ? base : base.getParent();
            if (dir != null) out.add(dir.resolve("ffmpeg"));
        } catch (Exception ignored) {
        }
        return out;
    }

    private static boolean probe(String cmd) {
        if (cmd == null || cmd.isEmpty()) return false;
        try {
            Process p = new ProcessBuilder(cmd, "-version").redirectErrorStream(true).start();
            p.getInputStream().readAllBytes();
            boolean ok = p.waitFor() == 0;
            p.destroy();
            return ok;
        } catch (Exception e) {
            return false;
        }
    }

    private static String describe(String cmd) {
        boolean pathLike = new File(cmd).isAbsolute() || cmd.indexOf('/') >= 0 || cmd.indexOf('\\') >= 0;
        return pathLike ? "内置：" + cmd : "系统 PATH：" + cmd;
    }

    /** 立即取缓存（可能为 null）。命中后建议放到 EDT 上使用。 */
    public static Image peek(VideoItem v, File file) {
        String key = key(v);
        synchronized (cache) {
            if (cache.containsKey(key)) return cache.get(key);
        }
        synchronized (missing) {
            if (missing.contains(key)) return null;
        }
        Image img = loadSidecar(file);
        if (img == null) img = loadCached(key);
        if (img != null) {
            synchronized (cache) {
                cache.put(key, img);
            }
        } else {
            synchronized (missing) {
                missing.add(key);
            }
        }
        return img;
    }

    /** 请求缩略图；生成完成后回调（EDT 之外线程）。 */
    public static void request(VideoItem v, File file, Consumer<Image> onReady) {
        if (file == null || !file.isFile()) return;
        Image cached = peek(v, file);
        if (cached != null) return;
        if (ffmpeg() == null) return;
        String key = key(v);
        synchronized (pending) {
            if (!pending.add(key)) return;
        }
        POOL.submit(() -> {
            try {
                Path out = cacheDir.resolve(key + ".jpg");
                if (!Files.isRegularFile(out)) {
                    generate(file, out);
                }
                if (Files.isRegularFile(out)) {
                    BufferedImage img = ImageIO.read(out.toFile());
                    if (img != null) {
                        synchronized (cache) {
                            cache.put(key, img);
                        }
                        onReady.accept(img);
                    }
                }
            } catch (Exception ignored) {
            } finally {
                synchronized (pending) {
                    pending.remove(key);
                }
            }
        });
    }

    private static void generate(File in, Path out) {
        try {
            ProcessBuilder pb = new ProcessBuilder(ffmpeg(),
                    "-y", "-ss", "2", "-i", in.getAbsolutePath(),
                    "-frames:v", "1", "-vf", "scale=360:-2",
                    "-loglevel", "quiet", out.toAbsolutePath().toString());
            pb.redirectErrorStream(true);
            Process p = pb.start();
            p.getInputStream().readAllBytes();
            if (!p.waitFor(25, java.util.concurrent.TimeUnit.SECONDS)) p.destroyForcibly();
        } catch (Exception ignored) {
        }
    }

    private static Image loadSidecar(File file) {
        if (file == null) return null;
        String n = file.getName();
        int i = n.lastIndexOf('.');
        if (i < 0) return null;
        String base = n.substring(0, i);
        for (String ext : new String[]{"jpg", "jpeg", "png", "webp"}) {
            File f = new File(file.getParentFile(), base + "." + ext);
            if (f.isFile()) {
                try {
                    return ImageIO.read(f);
                } catch (Exception ignored) {
                }
            }
        }
        return null;
    }

    private static Image loadCached(String key) {
        if (cacheDir == null) return null;
        try {
            Path p = cacheDir.resolve(key + ".jpg");
            if (Files.isRegularFile(p)) return ImageIO.read(p.toFile());
        } catch (Exception ignored) {
        }
        return null;
    }

    private static String key(VideoItem v) {
        String raw = v.libId + "|" + v.rel + "|" + v.size;
        return Integer.toHexString(raw.hashCode()) + "_" + raw.length();
    }

    public static Path defaultCacheDir() {
        return Store.appDir().resolve("thumbs");
    }
}
