import videotag.model.AppData;
import videotag.model.Library;
import videotag.model.VideoItem;
import videotag.store.LibrarySync;
import videotag.store.Scanner;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** 开发期自检（不属于产品代码）：扫描结果与记录的对齐（新增 / 移动 / 删除）。 */
public class SyncTest {

    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        Path base = Files.createTempDirectory("videotag-sync");
        Path root = base.resolve("lib");
        makeFile(root.resolve("A/keep.mp4"), 100);
        makeFile(root.resolve("A/move.mp4"), 200);
        makeFile(root.resolve("B/gone.mp4"), 300);
        makeFile(root.resolve("B/other.mp4"), 400);

        AppData data = new AppData();
        Library lib = new Library(AppData.newId(), "测试库");
        lib.rootPath = root.toString();
        data.libraries.add(lib);

        VideoItem keep = item(data, lib, "A/keep.mp4", 100);
        VideoItem move = item(data, lib, "A/move.mp4", 200);
        move.l1 = "tag-l1";
        move.l3.add("tag-l3");
        VideoItem gone = item(data, lib, "B/gone.mp4", 300);
        VideoItem other = item(data, lib, "B/other.mp4", 400);

        // 用户操作：移动 A/move.mp4 -> B/，删除 B/gone.mp4，新增 C/new.mp4
        Files.createDirectories(root.resolve("B"));
        Files.move(root.resolve("A/move.mp4"), root.resolve("B/move.mp4"));
        Files.delete(root.resolve("B/gone.mp4"));
        makeFile(root.resolve("C/new.mp4"), 500);

        List<File> files = Scanner.scan(root.toFile());
        int[] r = LibrarySync.apply(data, lib, root.toFile(), files, (l, v) -> {
            File f = new File(l.rootPath, v.rel.replace('/', File.separatorChar));
            return !f.isFile();
        });

        check("新增数量", r[0] == 1, r[0]);
        check("移动数量", r[1] == 1, r[1]);
        check("删除数量", r[2] == 1, r[2]);
        check("路径未移动的保持不变", "A/keep.mp4".equals(keep.rel), keep.rel);
        check("移动后新路径", "B/move.mp4".equals(move.rel), move.rel);
        check("移动后标签保留", "tag-l1".equals(move.l1) && move.l3.contains("tag-l3"), move.l1);
        check("移动后仍是同一条记录", data.videos.contains(move), true);
        check("已删除记录被移除", !data.videos.contains(gone), gone.rel);
        check("未受影响的记录还在", data.videos.contains(other), other.rel);
        check("新增记录落到新目录", hasRel(data, "C/new.mp4"), "C/new.mp4");

        // 跨库移动：库 2 的记录文件已不存在，指纹与库 1 中的新文件一致
        Path root2 = base.resolve("lib2");
        Files.createDirectories(root2);
        Library lib2 = new Library(AppData.newId(), "旧库");
        lib2.rootPath = root2.toString();
        data.libraries.add(lib2);
        VideoItem orphan = item(data, lib2, "old/x.mp4", 600);
        orphan.l1 = "keep-tag";
        makeFile(root.resolve("C/x.mp4"), 600);

        List<File> files2 = Scanner.scan(root.toFile());
        int[] r2 = LibrarySync.apply(data, lib, root.toFile(), files2, (l, v) -> {
            File f = new File(l.rootPath, v.rel.replace('/', File.separatorChar));
            return !f.isFile();
        });
        check("跨库移动被认领", r2[1] == 1, r2[1]);
        check("跨库移动后归属新库", lib.id.equals(orphan.libId) && "C/x.mp4".equals(orphan.rel), orphan.rel);
        check("跨库移动标签保留", "keep-tag".equals(orphan.l1), orphan.l1);

        // 改名（大小与修改时间都不变）
        makeFile(root.resolve("D/rename.mp4"), 700);
        VideoItem renamed = item(data, lib, "D/rename.mp4", 700);
        renamed.l1 = "keep-rename";
        Files.move(root.resolve("D/rename.mp4"), root.resolve("D/rename-after.mp4"));
        int[] r4 = LibrarySync.apply(data, lib, root.toFile(), Scanner.scan(root.toFile()),
                (l, v) -> !new File(l.rootPath, v.rel.replace('/', File.separatorChar)).isFile());
        check("改名后路径更新", "D/rename-after.mp4".equals(renamed.rel), renamed.rel);
        check("改名后标签保留", "keep-rename".equals(renamed.l1), renamed.l1);
        check("改名计为移动", r4[1] == 1, r4[1]);

        // 同名但内容被替换（大小变化）
        makeFile(root.resolve("E/replace.mp4"), 800);
        VideoItem replaced = item(data, lib, "E/replace.mp4", 800);
        replaced.l1 = "keep-replace";
        replaced.mtime = 1L;
        makeFile(root.resolve("E/replace.mp4"), 900);
        int[] r5 = LibrarySync.apply(data, lib, root.toFile(), Scanner.scan(root.toFile()),
                (l, v) -> !new File(l.rootPath, v.rel.replace('/', File.separatorChar)).isFile());
        check("同名替换后标签保留", "keep-replace".equals(replaced.l1), replaced.l1);
        check("同名替换更新大小", replaced.size == 900, replaced.size);
        check("同名替换按路径命中（不算移动）", r5[1] == 0, r5[1]);

        // 目录读不到（扫描结果为空）时不能删除任何记录
        int before = data.videos.size();
        int[] r3 = LibrarySync.apply(data, lib, root.toFile(), List.of(), (l, v) -> true);
        check("空扫描不删记录", r3[2] == 0 && data.videos.size() == before, data.videos.size());

        System.out.println(failed == 0 ? "ALL PASS" : ("FAILED " + failed));
        System.exit(failed == 0 ? 0 : 1);
    }

    private static VideoItem item(AppData data, Library lib, String rel, long size) {
        VideoItem v = new VideoItem();
        v.id = AppData.newId();
        v.libId = lib.id;
        v.rel = rel;
        v.size = size;
        data.videos.add(v);
        return v;
    }

    private static boolean hasRel(AppData data, String rel) {
        for (VideoItem v : data.videos) if (rel.equals(v.rel)) return true;
        return false;
    }

    private static void makeFile(Path p, int bytes) throws Exception {
        Files.createDirectories(p.getParent());
        StringBuilder sb = new StringBuilder();
        while (sb.length() < bytes) sb.append('x');
        Files.writeString(p, sb.substring(0, bytes), StandardCharsets.UTF_8);
    }

    private static void check(String name, boolean ok, Object actual) {
        if (!ok) failed++;
        System.out.println(name + " = " + actual + " -> " + (ok ? "OK" : "FAIL"));
    }
}
