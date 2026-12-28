import videotag.model.AppData;
import videotag.model.CollectionDef;
import videotag.model.FolderTagRule;
import videotag.model.Library;
import videotag.model.Tag;
import videotag.model.VideoItem;
import videotag.store.DataTransfer;
import videotag.store.Store;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 开发期自检（不属于产品代码）：导出 / 合并 / 替换。
 * 重点验证换电脑时最怕出错的地方：
 * 同名标签不同 id、同一媒体库换了 id、同一条记录的一级标签冲突、三级标签并集、同名大类合并。
 */
public class TransferTest {

    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        // ---------- 本机数据
        AppData cur = new AppData();
        Tag dance = new Tag("l1-local", "舞蹈", 1);
        Tag fantasy = new Tag("l3-local-fantasy", "奇幻", 3);
        Tag practice = new Tag("l3-local-practice", "练习", 3);
        cur.addTag(dance);
        cur.addTag(fantasy);
        cur.addTag(practice);
        cur.settings.bgDim = 42;

        Library libLocal = new Library("lib-local", "移动硬盘");
        libLocal.markerId = "marker-1";
        libLocal.rootPath = "E:\\videos";
        cur.libraries.add(libLocal);

        VideoItem keep = new VideoItem();
        keep.id = "v-local";
        keep.libId = libLocal.id;
        keep.rel = "A/keep.mp4";
        keep.l1 = dance.id;
        keep.l3.add(practice.id);
        keep.note = "本机备注";
        cur.videos.add(keep);

        CollectionDef col = new CollectionDef("col-local", "练习集");
        col.tagIds.add(dance.id);
        cur.collections.add(col);
        cur.rebuildIndexes();

        // ---------- 导入文件：同样的内容，但 id 全是新的
        AppData inc = new AppData();
        Tag dance2 = new Tag("l1-remote", "舞蹈", 1);
        Tag fantasy2 = new Tag("l3-remote-fantasy", "奇幻", 3);
        Tag music2 = new Tag("l1-remote-music", "音乐", 1);
        inc.addTag(dance2);
        inc.addTag(fantasy2);
        inc.addTag(music2);
        inc.settings.bgDim = 7;                    // 不应影响本机

        Library libRemote = new Library("lib-remote", "移动硬盘");
        libRemote.markerId = "marker-1";           // 同一个库：靠 markerId 认出来
        libRemote.rootPath = "F:\\videos";         // 盘符变了也不影响
        inc.libraries.add(libRemote);

        VideoItem remoteKeep = new VideoItem();
        remoteKeep.id = "v-remote";
        remoteKeep.libId = libRemote.id;
        remoteKeep.rel = "A/keep.mp4";
        remoteKeep.l1 = music2.id;                 // 冲突：本机已有“舞蹈”，应保留本机
        remoteKeep.l3.add(fantasy2.id);            // 新增三级：并集
        remoteKeep.favorite = true;                // 收藏取或
        inc.videos.add(remoteKeep);

        VideoItem remoteNew = new VideoItem();
        remoteNew.id = "v-remote-2";
        remoteNew.libId = libRemote.id;
        remoteNew.rel = "B/new.mp4";
        remoteNew.l1 = dance2.id;
        inc.videos.add(remoteNew);

        CollectionDef col2 = new CollectionDef("col-remote", "练习集");   // 同名大类：合并条件
        col2.tagIds.add(fantasy2.id);
        inc.collections.add(col2);
        CollectionDef col3 = new CollectionDef("col-remote-2", "新大类");
        col3.tagIds.add(music2.id);
        inc.collections.add(col3);

        FolderTagRule rule = new FolderTagRule();
        rule.id = "rule-remote";
        rule.libId = libRemote.id;
        rule.dir = "B";
        rule.l3.add(fantasy2.id);
        rule.includeSubfolders = true;
        inc.folderRules.add(rule);
        inc.rebuildIndexes();

        DataTransfer.Report rep = DataTransfer.mergeInto(cur, inc);
        check("新增标签 1 个（奇幻已存在同名）", rep.newTags == 1, rep.newTags);
        check("媒体库靠 markerId 认出，不新增", rep.newLibraries == 0, rep.newLibraries);
        check("新增记录 1 条", rep.newVideos == 1, rep.newVideos);
        check("合并已有记录 1 条", rep.mergedVideos == 1, rep.mergedVideos);
        check("新增大类 1 个", rep.newCollections == 1, rep.newCollections);
        check("合并同名大类 1 个", rep.mergedCollections == 1, rep.mergedCollections);

        VideoItem merged = find(cur, libLocal.id, "A/keep.mp4");
        check("记录仍只有一条", merged != null && countRel(cur, "A/keep.mp4") == 1, countRel(cur, "A/keep.mp4"));
        check("一级标签保留本机", merged != null && dance.id.equals(merged.l1), merged == null ? "" : merged.l1);
        check("三级标签取并集", merged != null && merged.l3.size() == 2
                && merged.l3.contains(practice.id) && merged.l3.contains(fantasy.id), merged == null ? -1 : merged.l3.size());
        check("收藏取或", merged != null && merged.favorite, merged != null && merged.favorite);
        check("备注保留本机", merged != null && "本机备注".equals(merged.note), merged == null ? "" : merged.note);
        check("导入的设置不覆盖本机", cur.settings.bgDim == 42, cur.settings.bgDim);
        check("同 tagName 只有一条", countTagByName(cur, "舞蹈", 1) == 1, countTagByName(cur, "舞蹈", 1));

        CollectionDef mergedCol = null;
        for (CollectionDef c : cur.collections) if ("练习集".equals(c.name)) mergedCol = c;
        check("同名大类合并条件", mergedCol != null && mergedCol.tagIds.size() == 2,
                mergedCol == null ? -1 : mergedCol.tagIds.size());
        check("新大类被加入", hasCollection(cur, "新大类"), hasCollection(cur, "新大类"));
        check("文件夹规则合并 1 条", cur.folderRules.size() == 1, cur.folderRules.size());
        check("规则目录归一化", "B".equals(cur.folderRules.get(0).dir), cur.folderRules.get(0).dir);

        // ---------- 真落盘再读回：确认导出文件能被独立加载
        Path tmp = Files.createTempDirectory("videotag-transfer");
        Path file = tmp.resolve("export.json");
        DataTransfer.exportTo(inc, file);
        AppData loaded = DataTransfer.read(file);
        check("导出文件可独立加载", loaded.videos.size() == 2 && loaded.libraries.size() == 1,
                loaded.videos.size() + "/" + loaded.libraries.size());

        // ---------- 替换：settings 保留本机
        DataTransfer.replaceInto(cur, loaded);
        check("替换后记录数对齐", cur.videos.size() == 2, cur.videos.size());
        check("替换后保留本机设置", cur.settings.bgDim == 42, cur.settings.bgDim);
        check("替换后标签重建索引", cur.tag("l1-remote") != null, cur.tag("l1-remote") == null ? "null" : "ok");

        // ---------- 旧数据文件（缺字段）也能加载
        Path legacy = tmp.resolve("legacy.json");
        Files.writeString(legacy, "{\"libraries\":[],\"tags\":[],\"videos\":[],\"collections\":[]}");
        AppData old = new Store(legacy).loadReadOnly();
        check("缺 folderRules 字段按空处理", old.folderRules.isEmpty(), old.folderRules.size());

        System.out.println(failed == 0 ? "ALL PASS" : ("FAILED " + failed));
        System.exit(failed == 0 ? 0 : 1);
    }

    private static VideoItem find(AppData data, String libId, String rel) {
        for (VideoItem v : data.videos) if (v.libId.equals(libId) && rel.equals(v.rel)) return v;
        return null;
    }

    private static int countRel(AppData data, String rel) {
        int n = 0;
        for (VideoItem v : data.videos) if (rel.equals(v.rel)) n++;
        return n;
    }

    private static int countTagByName(AppData data, String name, int level) {
        int n = 0;
        for (Tag t : data.tags) if (t.level == level && name.equals(t.name)) n++;
        return n;
    }

    private static boolean hasCollection(AppData data, String name) {
        for (CollectionDef c : data.collections) if (name.equals(c.name)) return true;
        return false;
    }

    private static void check(String label, boolean ok, Object actual) {
        if (ok) {
            System.out.println("  ok   " + label);
        } else {
            failed++;
            System.out.println("  FAIL " + label + "  → " + actual);
        }
    }
}
