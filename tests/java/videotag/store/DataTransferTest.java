package videotag.store;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import videotag.model.AppData;
import videotag.model.CollectionDef;
import videotag.model.FolderTagRule;
import videotag.model.Library;
import videotag.model.Tag;
import videotag.model.VideoItem;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** 导出/导入/合并/替换语义测试。 */
class DataTransferTest {

    @TempDir
    Path tmp;

    private AppData local() {
        AppData cur = new AppData();
        Tag dance = new Tag("l1-local", "舞蹈", 1);
        Tag fantasy = new Tag("l3-local-fantasy", "奇幻", 3);
        Tag practice = new Tag("l3-local-practice", "练习", 3);
        cur.addTag(dance);
        cur.addTag(fantasy);
        cur.addTag(practice);
        cur.settings.bgDim = 42;

        Library lib = new Library("lib-local", "移动硬盘");
        lib.markerId = "marker-1";
        lib.rootPath = "E:\\videos";
        cur.libraries.add(lib);

        VideoItem keep = new VideoItem();
        keep.id = "v-local";
        keep.libId = lib.id;
        keep.rel = "A/keep.mp4";
        keep.l1 = dance.id;
        keep.l3.add(practice.id);
        keep.note = "本机备注";
        cur.videos.add(keep);

        CollectionDef col = new CollectionDef("col-local", "练习集");
        col.tagIds.add(dance.id);
        cur.collections.add(col);
        cur.rebuildIndexes();
        return cur;
    }

    private AppData incoming() {
        AppData inc = new AppData();
        Tag dance = new Tag("l1-remote", "舞蹈", 1);
        Tag fantasy = new Tag("l3-remote-fantasy", "奇幻", 3);
        Tag music = new Tag("l1-remote-music", "音乐", 1);
        inc.addTag(dance);
        inc.addTag(fantasy);
        inc.addTag(music);
        inc.settings.bgDim = 7;

        Library lib = new Library("lib-remote", "移动硬盘");
        lib.markerId = "marker-1";
        lib.rootPath = "F:\\videos";
        inc.libraries.add(lib);

        VideoItem keep = new VideoItem();
        keep.id = "v-remote";
        keep.libId = lib.id;
        keep.rel = "A/keep.mp4";
        keep.l1 = music.id;
        keep.l3.add(fantasy.id);
        keep.favorite = true;
        inc.videos.add(keep);

        VideoItem fresh = new VideoItem();
        fresh.id = "v-remote-2";
        fresh.libId = lib.id;
        fresh.rel = "B/new.mp4";
        fresh.l1 = dance.id;
        fresh.note = "远程备注";
        inc.videos.add(fresh);

        CollectionDef same = new CollectionDef("col-remote", "练习集");
        same.tagIds.add(fantasy.id);
        inc.collections.add(same);
        CollectionDef extra = new CollectionDef("col-remote-2", "新大类");
        extra.tagIds.add(music.id);
        inc.collections.add(extra);

        FolderTagRule rule = new FolderTagRule();
        rule.id = "rule-remote";
        rule.libId = lib.id;
        rule.dir = "B";
        rule.l3.add(fantasy.id);
        inc.folderRules.add(rule);
        inc.rebuildIndexes();
        return inc;
    }

    @Test
    void mergeKeepsLocalConflictsAndUnionsRemoteTags() {
        AppData cur = local();
        String danceId = cur.tags.get(0).id;
        String fantasyId = cur.tags.get(1).id;
        String practiceId = cur.tags.get(2).id;
        DataTransfer.Report rep = DataTransfer.mergeInto(cur, incoming());

        assertEquals(1, rep.newTags);
        assertEquals(0, rep.newLibraries, "markerId 相同应识别为同一媒体库");
        assertEquals(1, rep.newVideos);
        assertEquals(1, rep.mergedVideos);
        assertEquals(1, rep.newCollections);
        assertEquals(1, rep.mergedCollections);
        assertNotNull(rep.text());
        assertTrue(rep.text().contains("新增媒体库 0 个"));

        Library lib = cur.library("lib-local");
        assertNotNull(lib);
        VideoItem merged = cur.videos.stream()
                .filter(v -> v.libId.equals("lib-local") && v.rel.equals("A/keep.mp4")).findFirst().orElseThrow();
        assertEquals(danceId, merged.l1, "一级标签冲突保留本机");
        assertEquals(2, merged.l3.size());
        assertTrue(merged.l3.contains(practiceId));
        assertTrue(merged.l3.contains(fantasyId));
        assertTrue(merged.favorite);
        assertEquals("本机备注", merged.note);

        VideoItem added = cur.videos.stream().filter(v -> v.rel.equals("B/new.mp4")).findFirst().orElseThrow();
        assertEquals(lib.id, added.libId);
        assertEquals("远程备注", added.note);
        assertEquals("舞蹈", cur.tagName(added.l1));
        assertEquals(42, cur.settings.bgDim, "settings 不被导入覆盖");
        assertEquals(1, cur.collections.stream().filter(c -> c.name.equals("练习集")).count());
        CollectionDef mergedCol = cur.collections.stream().filter(c -> c.name.equals("练习集")).findFirst().orElseThrow();
        assertEquals(2, mergedCol.tagIds.size());
        assertEquals(1, cur.folderRules.size());
        assertEquals("B", cur.folderRules.get(0).dir);
    }

    @Test
    void mergeIdentifiesLibrariesByVolumeSerialAndRootPath() {
        AppData cur = new AppData();
        Library byVol = new Library("l-vol", "卷识别");
        byVol.volumeSerial = "1A2B-3C4D";
        byVol.relFromVolume = "videos";
        Library byRoot = new Library("l-root", "路径识别");
        byRoot.rootPath = "D:/Media/";
        cur.libraries.addAll(java.util.List.of(byVol, byRoot));

        AppData inc = new AppData();
        Library inVol = new Library("in-vol", "卷识别-新");
        inVol.volumeSerial = "1a2b-3c4d";
        inVol.relFromVolume = "VIDEOS";
        Library inRoot = new Library("in-root", "路径识别-新");
        inRoot.rootPath = "d:\\media";
        Library brandNew = new Library("in-new", "");
        inc.libraries.addAll(java.util.List.of(inVol, inRoot, brandNew));

        DataTransfer.Report rep = DataTransfer.mergeInto(cur, inc);
        assertEquals(1, rep.newLibraries);
        assertEquals(3, cur.libraries.size());
        assertEquals("媒体库", cur.libraries.stream().filter(l -> l.name.equals("媒体库")).findFirst().orElseThrow().name);
    }

    @Test
    void mergeSkipsInvalidNamesLibrariesAndVideos() {
        AppData cur = new AppData();
        AppData inc = new AppData();
        inc.addTag(new Tag("bad", "  ", 1));
        inc.videos.add(new VideoItem());
        FolderTagRule emptyRule = new FolderTagRule();
        emptyRule.id = "r";
        emptyRule.dir = "A";
        inc.folderRules.add(emptyRule);
        DataTransfer.Report rep = DataTransfer.mergeInto(cur, inc);
        assertEquals(0, rep.newTags);
        assertEquals(0, rep.newVideos);
        assertTrue(cur.folderRules.isEmpty(), "没有任何标签的规则不应导入");
    }

    @Test
    void exportThenReadAndReplaceKeepsLocalSettingsAndRebuildsIndex() throws Exception {
        AppData inc = incoming();
        Path file = tmp.resolve("nested").resolve("export.json");
        DataTransfer.exportTo(inc, file);
        assertTrue(Files.exists(file));
        AppData loaded = DataTransfer.read(file);
        assertEquals(2, loaded.videos.size());
        assertEquals(1, loaded.libraries.size());
        assertEquals("B", loaded.folderRules.get(0).dir);

        AppData cur = local();
        DataTransfer.replaceInto(cur, loaded);
        assertEquals(2, cur.videos.size());
        assertEquals(42, cur.settings.bgDim);
        assertNotNull(cur.tag("l1-remote"));
        assertEquals("舞蹈", cur.tagName("l1-remote"));
    }

    @Test
    void readDoesNotModifySourceFile() throws Exception {
        Path file = tmp.resolve("source.json");
        Files.writeString(file, "{\"libraries\":[],\"tags\":[],\"videos\":[],\"collections\":[]}",
                StandardCharsets.UTF_8);
        long before = Files.getLastModifiedTime(file).toMillis();
        long sizeBefore = Files.size(file);
        AppData d = DataTransfer.read(file);
        assertTrue(d.folderRules.isEmpty());
        assertEquals(sizeBefore, Files.size(file));
        assertEquals(before, Files.getLastModifiedTime(file).toMillis());
    }

    @Test
    void legacyFileWithMissingFieldsLoadsEmptyRules() throws Exception {
        Path legacy = tmp.resolve("legacy.json");
        Files.writeString(legacy, "{\"libraries\":[],\"tags\":[],\"videos\":[],\"collections\":[]}",
                StandardCharsets.UTF_8);
        AppData old = new Store(legacy).loadReadOnly();
        assertTrue(old.folderRules.isEmpty());
        assertEquals(4, old.settings.gridColsWindow);
    }
}
