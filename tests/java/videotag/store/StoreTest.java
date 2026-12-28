package videotag.store;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import videotag.model.AppData;
import videotag.model.CollectionDef;
import videotag.model.FolderTagRule;
import videotag.model.Library;
import videotag.model.Settings;
import videotag.model.Tag;
import videotag.model.VideoItem;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** Store 持久化、备份、默认值与数据迁移测试。 */
class StoreTest {

    @TempDir
    Path tmp;

    private Path catalog() {
        return tmp.resolve("data").resolve("catalog.json");
    }

    private AppData sampleData() {
        AppData d = new AppData();
        Library lib = new Library("lib-1", "演示库");
        lib.rootPath = "D:\\videos";
        lib.markerId = "marker-1";
        lib.volumeSerial = "1A2B-3C4D";
        lib.relFromVolume = "videos";
        d.libraries.add(lib);
        d.addTag(new Tag("t1", "电影", 1));
        d.addTag(new Tag("t2", "作者", 2));
        d.addTag(new Tag("t3", "奇幻", 3));
        VideoItem v = new VideoItem();
        v.id = "v1";
        v.libId = "lib-1";
        v.rel = "A/1.mp4";
        v.l1 = "t1";
        v.l2 = "t2";
        v.l3.add("t3");
        v.size = 123;
        v.favorite = true;
        v.note = "备注";
        d.videos.add(v);
        CollectionDef c = new CollectionDef("c1", "合集");
        c.tagIds.add("t1");
        d.collections.add(c);
        FolderTagRule r = new FolderTagRule();
        r.id = "r1";
        r.libId = "lib-1";
        r.dir = "A";
        r.l1 = "t1";
        d.folderRules.add(r);
        d.settings.bgDim = 55;
        d.settings.gridColsWindow = 6;
        d.settings.gridColsMax = 7;
        d.settings.autoSyncOnStart = false;
        return d;
    }

    @Test
    void saveThenLoadRoundTripsAllFields() throws Exception {
        Store store = new Store(catalog());
        store.save(sampleData());
        AppData back = store.loadReadOnly();
        assertEquals(1, back.libraries.size());
        assertEquals("演示库", back.library("lib-1").name);
        assertEquals("1A2B-3C4D", back.library("lib-1").volumeSerial);
        assertEquals(3, back.tags.size());
        assertEquals("t1", back.videos.get(0).l1);
        assertEquals("t2", back.videos.get(0).l2);
        assertTrue(back.videos.get(0).l3.contains("t3"));
        assertTrue(back.videos.get(0).favorite);
        assertEquals("备注", back.videos.get(0).note);
        assertEquals(1, back.collections.size());
        assertEquals(1, back.folderRules.size());
        assertEquals("A", back.folderRules.get(0).dir);
        assertEquals(55, back.settings.bgDim);
        assertEquals(6, back.settings.gridColsWindow);
        assertEquals(7, back.settings.gridColsMax);
        assertFalse(back.settings.autoSyncOnStart);
        assertEquals(1, back.byLevel(1).size());
        assertEquals(1, back.byLevel(2).size());
        assertEquals(1, back.byLevel(3).size());
    }

    @Test
    void secondSaveCreatesBackupWithPreviousContent() throws Exception {
        Store store = new Store(catalog());
        AppData first = sampleData();
        store.save(first);
        String firstText = Files.readString(catalog(), StandardCharsets.UTF_8);
        AppData second = sampleData();
        second.videos.clear();
        store.save(second);
        Path bak = catalog().resolveSibling("catalog.json.bak");
        assertTrue(Files.exists(bak), "第二次保存必须生成 .bak");
        assertEquals(firstText, Files.readString(bak, StandardCharsets.UTF_8));
        assertTrue(store.loadReadOnly().videos.isEmpty());
    }

    @Test
    void loadsDefaultsWhenFileMissingAndReadOnlyDoesNotWrite() {
        Store store = new Store(catalog());
        AppData empty = store.loadReadOnly();
        assertTrue(empty.libraries.isEmpty());
        assertFalse(Files.exists(catalog()), "loadReadOnly 不允许创建文件");

        AppData loaded = store.load();
        assertTrue(loaded.tags.size() >= 10, "首次 load 会补默认标签");
        assertTrue(Files.exists(catalog()));
    }

    @Test
    void fallsBackToBackupWhenMainFileCorrupt() throws Exception {
        Store store = new Store(catalog());
        store.save(sampleData());
        store.save(sampleData()); // 第二次保存才会写出 .bak
        Files.writeString(catalog(), "{ broken json", StandardCharsets.UTF_8);
        AppData back = store.loadReadOnly();
        assertEquals(1, back.videos.size(), "主文件损坏时应回退读取 .bak");
    }

    @Test
    void legacyJsonWithoutNewFieldsUsesDefaults() throws Exception {
        Files.createDirectories(catalog().getParent());
        Files.writeString(catalog(), "{\"libraries\":[],\"tags\":[],\"videos\":[],\"collections\":[]}",
                StandardCharsets.UTF_8);
        AppData d = new Store(catalog()).loadReadOnly();
        assertTrue(d.folderRules.isEmpty());
        assertEquals("name", d.settings.sortMode);
        assertEquals(4, d.settings.gridColsWindow);
        assertEquals(5, d.settings.gridColsMax);
        assertTrue(d.settings.autoSyncOnStart);
    }

    @Test
    void clampsGridColumnsIntoAllowedRange() throws Exception {
        Files.createDirectories(catalog().getParent());
        Files.writeString(catalog(),
                "{\"settings\":{\"gridColsWindow\":99,\"gridColsMax\":0}}", StandardCharsets.UTF_8);
        Settings s = new Store(catalog()).loadReadOnly().settings;
        assertEquals(12, s.gridColsWindow);
        assertEquals(1, s.gridColsMax);
    }

    @Test
    void largeCatalogIsWrittenCompact() throws Exception {
        AppData big = sampleData();
        for (int i = 0; i < 1501; i++) {
            VideoItem v = new VideoItem();
            v.id = "vx" + i;
            v.libId = "lib-1";
            v.rel = "B/" + i + ".mp4";
            big.videos.add(v);
        }
        new Store(catalog()).save(big);
        String text = Files.readString(catalog(), StandardCharsets.UTF_8);
        assertFalse(text.contains("\n"), "超过 1500 条应使用紧凑输出");
        assertEquals(1502, new Store(catalog()).loadReadOnly().videos.size());
    }

    @Test
    void appDirHonoursSystemPropertyAndRestores() {
        String old = System.getProperty("videotag.data");
        try {
            System.setProperty("videotag.data", tmp.resolve("custom-data").toString());
            assertEquals(tmp.resolve("custom-data").toAbsolutePath().normalize(), Store.appDir());
            assertEquals(Store.appDir().resolve("catalog.json"), Store.defaultStore().file());
        } finally {
            if (old == null) System.clearProperty("videotag.data");
            else System.setProperty("videotag.data", old);
        }
    }

    @Test
    void saveHandlesNullCollectionsGracefully() throws Exception {
        AppData d = new AppData();
        Store store = new Store(catalog());
        store.save(d);
        assertTrue(Files.exists(catalog()));
        assertDoesNotThrow(() -> store.save(d), "重复保存不应抛出");
    }

    @Test
    void emptyCatalogVersionDefaultsToOne() throws Exception {
        Files.createDirectories(catalog().getParent());
        Files.writeString(catalog(), "{}", StandardCharsets.UTF_8);
        AppData d = new Store(catalog()).loadReadOnly();
        assertEquals(1, d.version);
        assertNull(d.tag("missing"));
        assertEquals("", d.tagName("missing"));
    }

    @Test
    void IOExceptionPropagatesWhenDirectoryCannotBeCreated() {
        Path file = tmp.resolve("catalog-directory-conflict");
        assertDoesNotThrow(() -> {
            Files.writeString(file, "x");
            Store store = new Store(file.resolve("nested").resolve("catalog.json"));
            assertThrows(IOException.class, () -> store.save(new AppData()));
        });
    }
}
