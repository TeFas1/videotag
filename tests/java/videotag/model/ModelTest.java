package videotag.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 数据模型与索引行为测试。 */
class ModelTest {

    @Test
    void videoItemDerivesNameDirectoryExtensionAndTags() {
        VideoItem v = new VideoItem();
        v.libId = "lib";
        v.rel = "A/B/片段.MP4";
        assertEquals("片段.MP4", v.name());
        assertEquals("A/B", v.dir());
        assertEquals("mp4", v.ext());
        assertEquals("lib|A/B/片段.MP4", v.key());
        assertFalse(v.hasAnyTag());

        v.l1 = "t1";
        assertTrue(v.hasAnyTag());
        v.l2 = "t2";
        v.l3.add("t3");
        assertTrue(v.hasLevel3("t3"));
        assertFalse(v.hasLevel3("none"));
        v.clearTags();
        assertNull(v.l1);
        assertNull(v.l2);
        assertTrue(v.l3.isEmpty());
        assertFalse(v.hasAnyTag());

        v.rel = "root.mp4";
        assertEquals("", v.dir());
        assertEquals("root.mp4", v.name());
        v.rel = "noext";
        assertEquals("", v.ext());
    }

    @Test
    void appDataMaintainsTagIndexAndQueries() {
        AppData d = new AppData();
        d.addTag(new Tag("t-b", "电影", 1));
        d.addTag(new Tag("t-a", "动画", 1));
        Tag l2a = new Tag("t-g1", "作者", 2);
        l2a.group = "作者";
        Tag l2b = new Tag("t-g2", "剧名", 2);
        l2b.group = "剧名";
        d.addTag(l2a);
        d.addTag(l2b);
        d.addTag(new Tag("t-l3", "奇幻", 3));

        assertEquals("电影", d.tagName("t-b"));
        assertEquals(2, d.byLevel(1).size());
        assertEquals("动画", d.byLevel(1).get(0).name, "按名称排序");
        assertEquals(2, d.level2Groups().size());
        assertEquals("t-b", d.tag("t-b").id);
        d.removeTag("t-b");
        assertNull(d.tag("t-b"));
        assertEquals("", d.tagName("t-b"));

        Library lib = new Library("lib", "测试");
        d.libraries.add(lib);
        assertEquals(lib, d.library("lib"));
        assertNull(d.library("none"));
        CollectionDef col = new CollectionDef("col", "集合");
        d.collections.add(col);
        assertEquals(col, d.collection("col"));

        VideoItem v1 = new VideoItem();
        v1.libId = "lib";
        VideoItem v2 = new VideoItem();
        v2.libId = "other";
        d.videos.addAll(List.of(v1, v2));
        assertEquals(1, d.videosOfLibrary("lib").size());

        d.rebuildIndexes();
        assertEquals("t-a", d.tag("t-a").id);
    }

    @Test
    void ensureDefaultsFillsTagsAndDropsUntouchedLegacyAuthorCollection() {
        AppData d = new AppData();
        CollectionDef legacy = new CollectionDef("old", "作者");
        legacy.builtin = true;
        legacy.groupBy = "L2";
        d.collections.add(legacy);
        CollectionDef custom = new CollectionDef("mine", "我的合集");
        d.collections.add(custom);

        assertTrue(d.ensureDefaults());
        assertEquals(10, d.tags.size());
        assertEquals(1, d.collections.size());
        assertEquals("我的合集", d.collections.get(0).name);
        assertFalse(d.ensureDefaults(), "第二次补全不应再改动");
    }

    @Test
    void tagLibraryAndSettingsConstructorsSetFields() {
        Tag t = new Tag("id", "舞蹈", 1);
        assertEquals("id", t.id);
        assertEquals("舞蹈", t.name);
        assertEquals(1, t.level);
        assertNotNull(t.display());
        assertNotNull(t.toString());

        Library lib = new Library("lid", "媒体库");
        assertEquals("lid", lib.id);
        assertEquals("媒体库", lib.name);
        assertEquals("", lib.rootPath);

        Settings s = new Settings();
        assertEquals(4, s.gridColsWindow);
        assertEquals(5, s.gridColsMax);
        assertTrue(s.autoSyncOnStart);
        assertEquals("name", s.sortMode);
    }

    @Test
    void folderTagRuleCopyIsDeepAndHasAnyTagDetectsAllLevels() {
        FolderTagRule r = new FolderTagRule();
        r.id = "r";
        r.libId = "lib";
        r.dir = "A";
        assertFalse(r.hasAnyTag());
        r.l1 = "l1";
        assertTrue(r.hasAnyTag());
        r.l2 = "l2";
        r.l3.add("l3");
        FolderTagRule copy = r.copy();
        assertEquals("l1", copy.l1);
        assertEquals("l2", copy.l2);
        copy.l3.add("extra");
        assertEquals(List.of("l3"), r.l3, "copy 的 l3 必须是独立列表");
        assertEquals("r", copy.id);
        assertEquals("lib", copy.libId);
        assertEquals("A", copy.dir);
    }
}
