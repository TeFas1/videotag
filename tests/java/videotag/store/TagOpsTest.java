package videotag.store;

import org.junit.jupiter.api.Test;
import videotag.model.AppData;
import videotag.model.CollectionDef;
import videotag.model.FolderTagRule;
import videotag.model.VideoItem;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 标签补丁语义与文件夹规则测试。 */
class TagOpsTest {

    private static VideoItem item(String libId, String rel) {
        VideoItem v = new VideoItem();
        v.id = AppData.newId();
        v.libId = libId;
        v.rel = rel;
        return v;
    }

    @Test
    void applyReplacesLevel1And2ButKeepsNullUnchanged() {
        VideoItem v = item("lib", "A/1.mp4");
        v.l1 = "old-l1";
        v.l2 = "old-l2";
        v.l3.add("keep");
        TagOps.apply(v, "new-l1", null, List.of("add", "keep", "add"));
        assertEquals("new-l1", v.l1);
        assertEquals("old-l2", v.l2);
        assertEquals(List.of("keep", "add"), v.l3);
    }

    @Test
    void applyTreatsEmptyStringsAsNoChangeAndIgnoresNulls() {
        VideoItem v = item("lib", "A/2.mp4");
        v.l1 = "l1";
        v.l2 = "l2";
        TagOps.apply(v, "", "", null);
        assertEquals("l1", v.l1);
        assertEquals("l2", v.l2);
        TagOps.apply(v, null, null, Arrays.asList(null, "", "x"));
        assertEquals(List.of("x"), v.l3);
        TagOps.apply(null, "a", "b", List.of("c"));
    }

    @Test
    void applyInitialisesMissingLevel3List() {
        VideoItem v = item("lib", "A/3.mp4");
        v.l3 = null;
        TagOps.apply(v, null, null, List.of("x"));
        assertNotNull(v.l3);
        assertEquals(List.of("x"), v.l3);
    }

    @Test
    void applyAllReturnsCountAndSkipsNullEntries() {
        VideoItem a = item("lib", "A/a.mp4");
        VideoItem b = item("lib", "A/b.mp4");
        List<VideoItem> list = new ArrayList<>(Arrays.asList(a, null, b));
        int n = TagOps.applyAll(list, "l1", "l2", List.of("t3"));
        assertEquals(2, n);
        assertEquals("l1", a.l1);
        assertEquals("l2", b.l2);
        assertEquals(List.of("t3"), b.l3);
        assertEquals(0, TagOps.applyAll(null, "x", "y", List.of("z")));
    }

    @Test
    void folderRuleMatchesExactSubfoldersAndNormalisedSeparators() {
        FolderTagRule r = new FolderTagRule();
        r.dir = "舞蹈\\2024\\";
        r.includeSubfolders = true;
        assertTrue(TagOps.matches(r, "舞蹈/2024"));
        assertTrue(TagOps.matches(r, "舞蹈/2024/期末/a.mp4"));
        assertTrue(TagOps.matches(r, "舞蹈\\2024\\期末"));
        assertFalse(TagOps.matches(r, "舞蹈/2025"));
        assertFalse(TagOps.matches(r, "舞蹈/20240"));
        assertFalse(TagOps.matches(null, "x"));

        FolderTagRule root = new FolderTagRule();
        root.dir = "";
        assertTrue(TagOps.matches(root, "任意/目录"));
    }

    @Test
    void folderRuleWithoutSubfoldersOnlyMatchesOwnDirectory() {
        FolderTagRule r = new FolderTagRule();
        r.dir = "目标";
        r.includeSubfolders = false;
        assertTrue(TagOps.matches(r, "目标"));
        assertFalse(TagOps.matches(r, "目标/子目录"));
        assertFalse(TagOps.matches(r, "目标2"));
    }

    @Test
    void applyFolderRulesHonoursScopeExpiryOldDirAndLibrary() {
        AppData data = new AppData();
        FolderTagRule hit = new FolderTagRule();
        hit.libId = "lib-1";
        hit.dir = "舞蹈";
        hit.l1 = "t-dance";
        hit.l3.add("t-practice");
        hit.includeSubfolders = true;
        data.folderRules.add(hit);

        FolderTagRule otherLib = hit.copy();
        otherLib.libId = "lib-3";
        data.folderRules.add(otherLib);

        FolderTagRule expired = hit.copy();
        expired.expired = true;
        data.folderRules.add(expired);

        FolderTagRule empty = hit.copy();
        empty.dir = "空规则";
        data.folderRules.add(empty);

        VideoItem v = item("lib-1", "舞蹈/2024/a.mp4");
        v.l3.add("keep");
        assertEquals(1, TagOps.applyFolderRules(data, v, null));
        assertEquals("t-dance", v.l1);
        assertEquals(List.of("keep", "t-practice"), v.l3);

        VideoItem sameDir = item("lib-1", "舞蹈/2024/renamed.mp4");
        assertEquals(0, TagOps.applyFolderRules(data, sameDir, "舞蹈/2024"));

        VideoItem other = item("lib-2", "舞蹈/a.mp4");
        assertEquals(0, TagOps.applyFolderRules(data, other, null));

        VideoItem outside = item("lib-1", "电影/a.mp4");
        assertEquals(0, TagOps.applyFolderRules(data, outside, null));
    }

    @Test
    void applyFolderRulesReturnsZeroForNullInputsOrNoRules() {
        assertEquals(0, TagOps.applyFolderRules(null, item("l", "a/b.mp4"), null));
        assertEquals(0, TagOps.applyFolderRules(new AppData(), null, null));
        assertEquals(0, TagOps.applyFolderRules(new AppData(), item("l", "a/b.mp4"), null));
    }

    @Test
    void applyCollectionAppliesSelectedLevel1And2AndAppendsLevel3() {
        AppData data = new AppData();
        data.collections.add(new CollectionDef("col", "合集"));
        VideoItem v1 = item("lib", "A/1.mp4");
        v1.l1 = "old1";
        v1.l2 = "old2";
        v1.l3.add("keep");
        VideoItem v2 = item("lib", "A/2.mp4");
        int n = TagOps.applyCollection(data, List.of(v1, v2), "l1", null, List.of("tag3"));
        assertEquals(2, n);
        assertEquals("l1", v1.l1);
        assertEquals("old2", v1.l2);
        assertEquals(List.of("keep", "tag3"), v1.l3);
        assertEquals("l1", v2.l1);
        assertEquals(0, TagOps.applyCollection(data, List.of(), "l1", "l2", List.of("x")));
        assertEquals(0, TagOps.applyCollection(null, List.of(v1), "l1", "l2", List.of("x")));
    }
}
