import videotag.model.AppData;
import videotag.model.CollectionDef;
import videotag.model.FolderTagRule;
import videotag.model.Library;
import videotag.model.VideoItem;
import videotag.store.LibrarySync;
import videotag.store.Scanner;
import videotag.store.TagOps;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 开发期自检（不属于产品代码）：标签补丁语义、文件夹规则自动套用、大类拖拽打标。
 */
public class TagApplyTest {

    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        patchSemantics();
        folderRules();
        collectionDrops();
        crossDirMoveTriggersRules();
        System.out.println(failed == 0 ? "ALL PASS" : ("FAILED " + failed));
        System.exit(failed == 0 ? 0 : 1);
    }

    // ---------------------------------------------------------- 基础语义

    private static void patchSemantics() {
        VideoItem v = item("lib", "A/1.mp4");
        v.l1 = "old-l1";
        v.l2 = "old-l2";
        v.l3.add("keep-l3");

        TagOps.apply(v, "new-l1", null, List.of("add-l3", "keep-l3"));
        check("一级被替换", "new-l1".equals(v.l1), v.l1);
        check("二级传 null 不修改", "old-l2".equals(v.l2), v.l2);
        check("三级只增不减", v.l3.size() == 2 && v.l3.contains("keep-l3") && v.l3.contains("add-l3"), v.l3);

        List<VideoItem> many = new ArrayList<>();
        many.add(item("lib", "A/2.mp4"));
        many.add(item("lib", "A/3.mp4"));
        int n = TagOps.applyAll(many, "l1", "l2", List.of("x"));
        check("批量返回条数", n == 2, n);
        check("批量生效", "l1".equals(many.get(1).l1) && many.get(1).l3.contains("x"), many.get(1).l1);
    }

    // ---------------------------------------------------------- 文件夹规则

    private static void folderRules() {
        AppData data = new AppData();
        VideoItem v = item("lib-1", "舞蹈/2024/a.mp4");
        data.videos.add(v);

        FolderTagRule rule = new FolderTagRule();
        rule.libId = "lib-1";
        rule.dir = "舞蹈";
        rule.l1 = "tag-dance";
        rule.includeSubfolders = true;
        data.folderRules.add(rule);

        int n = TagOps.applyFolderRules(data, v, null);
        check("子目录命中规则", n == 1 && "tag-dance".equals(v.l1), n + "/" + v.l1);

        VideoItem again = item("lib-1", "舞蹈/a.mp4");
        again.l1 = "tag-dance";
        check("同目录改名不重复套用", TagOps.applyFolderRules(data, again, "舞蹈") == 0,
                TagOps.applyFolderRules(data, again, "舞蹈"));

        VideoItem otherLib = item("lib-2", "舞蹈/a.mp4");
        check("其他媒体库不套用", TagOps.applyFolderRules(data, otherLib, null) == 0, otherLib.l1);

        VideoItem outside = item("lib-1", "电影/a.mp4");
        check("范围外不套用", TagOps.applyFolderRules(data, outside, null) == 0, outside.l1);

        rule.includeSubfolders = false;
        VideoItem deep = item("lib-1", "舞蹈/2024/b.mp4");
        check("不含子文件夹时不命中深层", TagOps.applyFolderRules(data, deep, null) == 0, deep.l1);
        VideoItem shallow = item("lib-1", "舞蹈/c.mp4");
        check("仅本层仍命中", TagOps.applyFolderRules(data, shallow, null) == 1, shallow.l1);

        rule.expired = true;
        VideoItem afterExpire = item("lib-1", "舞蹈/c.mp4");
        check("过期规则不再套用", TagOps.applyFolderRules(data, afterExpire, null) == 0, afterExpire.l1);
    }

    // ---------------------------------------------------------- 大类拖拽

    private static void collectionDrops() {
        AppData data = new AppData();
        CollectionDef col = new CollectionDef("col", "舞蹈合集");
        col.tagIds.add("l1-dance");
        col.tagIds.add("l2-author");
        col.tagIds.add("l3-aaa");
        data.collections.add(col);

        VideoItem v1 = item("lib", "A/1.mp4");
        v1.l1 = "l1-old";
        v1.l2 = "l2-old";
        v1.l3.add("l3-practice");
        VideoItem v2 = item("lib", "A/2.mp4");

        List<VideoItem> targets = List.of(v1, v2);
        int n = TagOps.applyCollection(data, targets, "l1-dance", "l2-author", List.of("l3-aaa"));
        check("批量打标条数", n == 2, n);
        check("一级被大类覆盖", "l1-dance".equals(v1.l1), v1.l1);
        check("二级被大类覆盖", "l2-author".equals(v1.l2), v1.l2);
        check("三级追加且保留原有", v1.l3.size() == 2
                && v1.l3.contains("l3-practice") && v1.l3.contains("l3-aaa"), v1.l3);
    }

    // ---------------------------------------------------------- 跨目录移动触发规则

    private static void crossDirMoveTriggersRules() throws Exception {
        Path base = Files.createTempDirectory("videotag-rules");
        Path root = base.resolve("lib");
        Files.createDirectories(root.resolve("目标"));
        Files.createDirectories(root.resolve("来源"));
        Files.write(root.resolve("来源/move.mp4"), new byte[128]);
        Files.write(root.resolve("目标/new.mp4"), new byte[64]);

        AppData data = new AppData();
        Library lib = new Library("lib-r", "规则库");
        lib.rootPath = root.toString();
        data.libraries.add(lib);

        VideoItem moved = item(lib.id, "来源/move.mp4");
        moved.size = 128;
        data.videos.add(moved);

        FolderTagRule rule = new FolderTagRule();
        rule.libId = lib.id;
        rule.dir = "目标";
        rule.includeSubfolders = true;
        rule.l3.add("l3-target");
        data.folderRules.add(rule);

        // 用户把文件移到“目标”目录
        Files.move(root.resolve("来源/move.mp4"), root.resolve("目标/move.mp4"));
        List<File> files = Scanner.scan(root.toFile());
        List<String> events = new ArrayList<>();
        int[] r = LibrarySync.apply(data, lib, root.toFile(), files, (l, v) -> {
            File f = new File(l.rootPath, v.rel.replace('/', File.separatorChar));
            return !f.isFile();
        }, (v, oldDir) -> {
            events.add(v.rel + "|" + oldDir);
            TagOps.applyFolderRules(data, v, oldDir);
        });

        check("跨目录移动被识别", r[1] == 1, r[1]);
        check("回调收到旧的目录", events.contains("目标/move.mp4|来源"), events);
        check("移动后自动套用规则", moved.l3.contains("l3-target"), moved.l3);
        check("新文件也触发回调", events.contains("目标/new.mp4|null"), events);

        // 同目录改名：不触发回调，避免标签被反复覆盖
        Files.move(root.resolve("目标/new.mp4"), root.resolve("目标/new-renamed.mp4"));
        events.clear();
        LibrarySync.apply(data, lib, root.toFile(), Scanner.scan(root.toFile()), (l, v) -> {
            File f = new File(l.rootPath, v.rel.replace('/', File.separatorChar));
            return !f.isFile();
        }, (v, oldDir) -> events.add(v.rel + "|" + oldDir));
        check("同目录改名不触发规则", events.isEmpty(), events);
    }

    // ---------------------------------------------------------- 工具

    private static VideoItem item(String libId, String rel) {
        VideoItem v = new VideoItem();
        v.id = AppData.newId();
        v.libId = libId;
        v.rel = rel;
        v.size = 1;
        return v;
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
