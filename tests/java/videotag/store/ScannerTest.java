package videotag.store;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 扫描器只读识别与忽略目录测试。 */
class ScannerTest {

    @TempDir
    Path tmp;

    private static void touch(Path p) throws Exception {
        Files.createDirectories(p.getParent());
        Files.write(p, new byte[]{1});
    }

    @Test
    void isVideoRecognisesSupportedExtensionsCaseInsensitively() {
        for (String name : List.of("a.mp4", "B.MKV", "c.AVI", "d.mov", "e.webm", "f.m2ts", "g.3gp", "h.ogv")) {
            assertTrue(Scanner.isVideo(new File(name)), name);
        }
        for (String name : List.of("a.txt", "b.jpg", "c", "d.mp4.bak", ".mp4")) {
            assertFalse(Scanner.isVideo(new File(name)), name);
        }
    }

    @Test
    void scanOnlyReturnsVideoFilesAndSkipsIgnoredDirectories() throws Exception {
        Path root = tmp.resolve("lib");
        touch(root.resolve("a.mp4"));
        touch(root.resolve("sub/b.mkv"));
        touch(root.resolve("sub/readme.txt"));
        touch(root.resolve(".hidden/secret.mp4"));
        touch(root.resolve("node_modules/mod.mp4"));
        touch(root.resolve("$RECYCLE.BIN/recycled.mp4"));
        touch(root.resolve("System Volume Information/sys.mp4"));

        List<File> files = Scanner.scan(root.toFile());
        List<String> rels = files.stream()
                .map(f -> root.relativize(f.toPath()).toString().replace('\\', '/'))
                .sorted()
                .toList();
        assertEquals(List.of("a.mp4", "sub/b.mkv"), rels);
        assertTrue(Files.exists(root.resolve(".hidden/secret.mp4")), "扫描不得删除或移动任何文件");
    }

    @Test
    void scanHandlesMissingOrNonDirectoryRoot() {
        assertTrue(Scanner.scan(null).isEmpty());
        assertTrue(Scanner.scan(tmp.resolve("missing").toFile()).isEmpty());
        assertTrue(Scanner.scan(tmp.toFile()).isEmpty(), "空目录返回空列表");
    }

    @Test
    void countFilesCountsDirectChildren() throws Exception {
        Path dir = tmp.resolve("count");
        touch(dir.resolve("a.mp4"));
        touch(dir.resolve("sub/b.mp4"));
        assertEquals(2, Scanner.countFiles(dir.toFile()));
        assertEquals(0, Scanner.countFiles(null));
        assertEquals(0, Scanner.countFiles(tmp.resolve("not-a-dir").toFile()));
    }
}
