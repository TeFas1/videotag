package videotag.store;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import videotag.model.AppData;
import videotag.model.Library;
import videotag.model.VideoItem;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 刷新同步的分级指纹匹配测试。 */
class LibrarySyncTest {

    @TempDir
    Path tmp;

    private static void write(Path p, int bytes) throws Exception {
        Files.createDirectories(p.getParent());
        Files.write(p, new byte[bytes]);
    }

    private static VideoItem record(String id, Library lib, String rel, long size) {
        VideoItem v = new VideoItem();
        v.id = id;
        v.libId = lib.id;
        v.rel = rel;
        v.size = size;
        return v;
    }

    private static boolean missing(Library lib, VideoItem v) {
        return !new File(lib.rootPath, v.rel.replace('/', File.separatorChar)).isFile();
    }

    @Test
    void detectsAddedMovedAndDeletedWhileKeepingTags() throws Exception {
        Path root = tmp.resolve("lib");
        write(root.resolve("A/keep.mp4"), 100);
        write(root.resolve("A/move.mp4"), 200);
        write(root.resolve("B/gone.mp4"), 300);
        write(root.resolve("B/other.mp4"), 400);

        AppData data = new AppData();
        Library lib = new Library("lib-1", "测试库");
        lib.rootPath = root.toString();
        data.libraries.add(lib);
        VideoItem keep = record("v-keep", lib, "A/keep.mp4", 100);
        VideoItem move = record("v-move", lib, "A/move.mp4", 200);
        move.l1 = "tag-l1";
        move.l3.add("tag-l3");
        VideoItem gone = record("v-gone", lib, "B/gone.mp4", 300);
        VideoItem other = record("v-other", lib, "B/other.mp4", 400);
        data.videos.addAll(List.of(keep, move, gone, other));

        Files.createDirectories(root.resolve("B"));
        Files.move(root.resolve("A/move.mp4"), root.resolve("B/move.mp4"));
        Files.delete(root.resolve("B/gone.mp4"));
        write(root.resolve("C/new.mp4"), 500);

        List<VideoItem> events = new ArrayList<>();
        List<String> oldDirs = new ArrayList<>();
        int[] r = LibrarySync.apply(data, lib, root.toFile(), Scanner.scan(root.toFile()),
                LibrarySyncTest::missing, (v, oldDir) -> {
                    events.add(v);
                    oldDirs.add(String.valueOf(oldDir));
                });
        assertArrayEquals(new int[]{1, 1, 1}, r);
        assertEquals("A/keep.mp4", keep.rel);
        assertEquals("B/move.mp4", move.rel);
        assertEquals("tag-l1", move.l1);
        assertEquals(List.of("tag-l3"), move.l3);
        assertTrue(data.videos.contains(move));
        assertFalse(data.videos.contains(gone));
        assertTrue(data.videos.contains(other));
        assertTrue(data.videos.stream().anyMatch(v -> "C/new.mp4".equals(v.rel)));
        assertTrue(oldDirs.contains("A"), "跨目录移动应回调并传入旧目录: " + oldDirs);
        assertTrue(oldDirs.contains("null"), "新增记录应回调且旧目录为 null: " + oldDirs);
    }

    @Test
    void claimsOrphanFromAnotherLibraryByUniqueFingerprint() throws Exception {
        Path root1 = tmp.resolve("lib1");
        Path root2 = tmp.resolve("lib2");
        Files.createDirectories(root2);
        AppData data = new AppData();
        Library lib1 = new Library("lib-1", "新库");
        lib1.rootPath = root1.toString();
        Library lib2 = new Library("lib-2", "旧库");
        lib2.rootPath = root2.toString();
        data.libraries.addAll(List.of(lib1, lib2));

        VideoItem orphan = record("v-orphan", lib2, "old/x.mp4", 600);
        orphan.l1 = "keep-tag";
        data.videos.add(orphan);
        write(root1.resolve("C/x.mp4"), 600);

        int[] r = LibrarySync.apply(data, lib1, root1.toFile(), Scanner.scan(root1.toFile()),
                LibrarySyncTest::missing);
        assertEquals(0, r[0]);
        assertEquals(1, r[1]);
        assertEquals(0, r[2]);
        assertEquals(lib1.id, orphan.libId);
        assertEquals("C/x.mp4", orphan.rel);
        assertEquals("keep-tag", orphan.l1);
    }

    @Test
    void renameWithinSameDirectoryUpdatesPathAndKeepsTag() throws Exception {
        Path root = tmp.resolve("rename");
        write(root.resolve("D/rename.mp4"), 700);
        AppData data = new AppData();
        Library lib = new Library("lib-r", "改名库");
        lib.rootPath = root.toString();
        data.libraries.add(lib);
        VideoItem renamed = record("v-rename", lib, "D/rename.mp4", 700);
        renamed.mtime = new File(root.resolve("D/rename.mp4").toString()).lastModified();
        renamed.l1 = "keep-rename";
        data.videos.add(renamed);

        Files.move(root.resolve("D/rename.mp4"), root.resolve("D/rename-after.mp4"));
        int[] r = LibrarySync.apply(data, lib, root.toFile(), Scanner.scan(root.toFile()),
                LibrarySyncTest::missing);
        assertEquals(1, r[1]);
        assertEquals("D/rename-after.mp4", renamed.rel);
        assertEquals("keep-rename", renamed.l1);
    }

    @Test
    void samePathWithChangedSizeKeepsRecordAndUpdatesSize() throws Exception {
        Path root = tmp.resolve("replace");
        write(root.resolve("E/replace.mp4"), 800);
        AppData data = new AppData();
        Library lib = new Library("lib-e", "替换库");
        lib.rootPath = root.toString();
        data.libraries.add(lib);
        VideoItem v = record("v-e", lib, "E/replace.mp4", 800);
        v.l1 = "keep-replace";
        data.videos.add(v);

        write(root.resolve("E/replace.mp4"), 900);
        int[] r = LibrarySync.apply(data, lib, root.toFile(), Scanner.scan(root.toFile()),
                LibrarySyncTest::missing);
        assertEquals(0, r[1], "同路径命中不算移动");
        assertEquals(900, v.size);
        assertEquals("keep-replace", v.l1);
    }

    @Test
    void emptyScanNeverDeletesRecords() {
        AppData data = new AppData();
        Library lib = new Library("lib", "库");
        lib.rootPath = tmp.toString();
        VideoItem v = record("v", lib, "a.mp4", 10);
        data.videos.add(v);
        int[] r = LibrarySync.apply(data, lib, tmp.toFile(), List.of(), (l, x) -> true);
        assertArrayEquals(new int[]{0, 0, 0}, r);
        assertTrue(data.videos.contains(v));
        int[] r2 = LibrarySync.apply(data, lib, tmp.toFile(), null, (l, x) -> true);
        assertArrayEquals(new int[]{0, 0, 0}, r2);
    }

    @Test
    void uniqueSizeFallbackClaimsWhenNameChangedAndSizeUnique() throws Exception {
        Path root = tmp.resolve("size");
        write(root.resolve("n/old.mp4"), 1234);
        AppData data = new AppData();
        Library lib = new Library("lib-s", "大小库");
        lib.rootPath = root.toString();
        data.libraries.add(lib);
        VideoItem v = record("v-s", lib, "n/old.mp4", 1234);
        v.l1 = "tag-s";
        data.videos.add(v);

        Files.move(root.resolve("n/old.mp4"), root.resolve("n/new.mp4"));
        int[] r = LibrarySync.apply(data, lib, root.toFile(), Scanner.scan(root.toFile()),
                LibrarySyncTest::missing);
        assertEquals(1, r[1]);
        assertEquals("n/new.mp4", v.rel);
        assertEquals("tag-s", v.l1);
    }
}
