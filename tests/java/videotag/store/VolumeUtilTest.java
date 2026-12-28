package videotag.store;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** 卷识别与路径工具测试（重点覆盖非法卷根防护）。 */
class VolumeUtilTest {

    @TempDir
    Path tmp;

    @Test
    void serialRejectsNullEmptyAndNonDriveRootsWithoutSpawning() {
        assertNull(VolumeUtil.serial(null));
        assertNull(VolumeUtil.serial(""));
        assertNull(VolumeUtil.serial("not-a-drive"));
        assertNull(VolumeUtil.serial("C:\\ & calc.exe"));
        assertNull(VolumeUtil.serial("C:\\videos\\sub"));
        assertNull(VolumeUtil.serial("\\\\server\\share"));
        assertNull(VolumeUtil.serial("1:"));
    }

    @Test
    void serialDoesNotThrowForValidDriveLetters() {
        assertDoesNotThrow(() -> VolumeUtil.serial("C:"));
        assertDoesNotThrow(() -> VolumeUtil.serial("C:\\"));
        assertDoesNotThrow(() -> VolumeUtil.serial("Z:\\"));
    }

    @Test
    void volumeRootAndRelativePathWorkForTempDirectory() {
        String root = VolumeUtil.volumeRoot(tmp);
        assertNotNull(root);
        assertFalse(root.isEmpty());
        String rel = VolumeUtil.relFromVolume(tmp);
        assertNotNull(rel);
        assertFalse(rel.contains("\\"), "相对卷路径统一使用 /");
    }

    @Test
    void relativeProducesForwardSlashPathAndResolveRebuildsIt() {
        File root = tmp.toFile();
        File child = tmp.resolve("A/B/c.mp4").toFile();
        String rel = VolumeUtil.relative(root, child);
        assertEquals("A/B/c.mp4", rel);
        assertEquals(child.getAbsoluteFile(), VolumeUtil.resolveFromVolume(root, rel).getAbsoluteFile());
        assertEquals(root.getAbsoluteFile(), VolumeUtil.resolveFromVolume(root, "").getAbsoluteFile());
        assertEquals(root.getAbsoluteFile(), VolumeUtil.resolveFromVolume(root, null).getAbsoluteFile());
    }

    @Test
    void markerRoundTripAndNeverOverwritesExistingValue() throws Exception {
        File dir = Files.createDirectories(tmp.resolve("marker")).toFile();
        assertNull(VolumeUtil.readMarker(dir));
        String id = VolumeUtil.newMarkerId();
        assertEquals(32, id.length());
        assertTrue(VolumeUtil.writeMarker(dir, id));
        assertEquals(id, VolumeUtil.readMarker(dir));
        assertTrue(VolumeUtil.writeMarker(dir, "another-id"));
        assertEquals(id, VolumeUtil.readMarker(dir), "已有标记不得被覆盖");
        assertEquals(32, VolumeUtil.newMarkerId().length());
        assertNotEquals(VolumeUtil.newMarkerId(), VolumeUtil.newMarkerId());
    }

    @Test
    void readMarkerReturnsNullForBlankOrMissingContent() throws Exception {
        File dir = Files.createDirectories(tmp.resolve("blank")).toFile();
        Files.writeString(dir.toPath().resolve(VolumeUtil.MARKER), "   \n", StandardCharsets.UTF_8);
        assertNull(VolumeUtil.readMarker(dir));
        assertNull(VolumeUtil.readMarker(tmp.resolve("missing").toFile()));
    }

    @Test
    void listRootsReturnsExistingDirectories() {
        assertFalse(VolumeUtil.listRoots().isEmpty(), "Windows 下至少有一个盘符根");
        for (File f : VolumeUtil.listRoots()) assertTrue(f.isDirectory());
    }
}
