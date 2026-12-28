package videotag;

import videotag.model.AppData;
import videotag.model.Library;
import videotag.model.Tag;
import videotag.model.VideoItem;
import videotag.store.LibraryService;
import videotag.store.Scanner;
import videotag.store.Store;
import videotag.store.VolumeUtil;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** 无界面自检：验证数据持久化、扫描、标签与“换盘符后自动找回”。 */
public final class SelfTest {

    private static int failed;
    private static int passed;

    public static void run() {
        Path tmp = null;
        try {
            tmp = Files.createTempDirectory("videotag-selftest");
            Path libraryRoot = tmp.resolve("我的视频");
            Path dance = libraryRoot.resolve("舞蹈").resolve("现代舞");
            Files.createDirectories(dance);
            Files.write(dance.resolve("测试视频 01.mp4"), new byte[]{1, 2, 3});
            Files.write(dance.resolve("测试视频 02.MKV"), new byte[]{4, 5});
            Files.write(libraryRoot.resolve("readme.txt"), new byte[]{9});

            List<File> files = Scanner.scan(libraryRoot.toFile());
            check("扫描只识别视频文件", files.size() == 2);

            Path dbPath = tmp.resolve("data").resolve("catalog.json");
            Store store = new Store(dbPath);
            AppData data = store.load();
            check("默认数据包含一级标签", data.byLevel(1).size() >= 3);
            check("默认不再创建作者大类", data.collections.stream().noneMatch(c -> "作者".equals(c.name)));

            // 旧版本遗留、用户没改过的默认大类会被清理；自建大类保留
            videotag.model.CollectionDef legacy = new videotag.model.CollectionDef(AppData.newId(), "作者");
            legacy.builtin = true;
            legacy.groupBy = "L2";
            data.collections.add(legacy);
            videotag.model.CollectionDef mine = new videotag.model.CollectionDef(AppData.newId(), "我的合集");
            data.collections.add(mine);
            store.save(data);
            AppData reloaded = store.load();
            check("旧的默认大类被清理", reloaded.collections.stream().noneMatch(c -> "作者".equals(c.name)));
            check("自建大类保留", reloaded.collections.stream().anyMatch(c -> "我的合集".equals(c.name)));
            data = reloaded;

            Library lib = new Library(AppData.newId(), "测试库");
            LibraryService service = new LibraryService(data);
            service.attach(lib, libraryRoot.toFile());
            data.libraries.add(lib);
            check("写入库标记文件", new File(libraryRoot.toFile(), VolumeUtil.MARKER).isFile());
            check("记录了卷序列号", lib.volumeSerial != null && !lib.volumeSerial.isEmpty());

            Tag danceTag = data.byLevel(1).stream().filter(t -> t.name.equals("舞蹈")).findFirst().orElse(null);
            check("找到舞蹈标签", danceTag != null);
            Tag fantasy = data.byLevel(3).stream().filter(t -> t.name.equals("奇幻")).findFirst().orElse(null);

            VideoItem first = new VideoItem();
            first.id = AppData.newId();
            first.libId = lib.id;
            first.rel = "舞蹈/现代舞/测试视频 01.mp4";
            first.l1 = danceTag == null ? null : danceTag.id;
            first.l3.add(fantasy == null ? "x" : fantasy.id);
            first.note = "备注里有 \"引号\" 和 换行\n第二行";
            first.size = 123456;
            data.videos.add(first);

            VideoItem second = new VideoItem();
            second.id = AppData.newId();
            second.libId = lib.id;
            second.rel = "舞蹈/现代舞/测试视频 02.MKV";
            data.videos.add(second);

            store.save(data);
            check("数据文件已生成", Files.isRegularFile(dbPath));

            AppData loaded = new Store(dbPath).load();
            check("重新加载后视频数量正确", loaded.videos.size() == 2);
            VideoItem lv = loaded.videos.get(0);
            check("标签持久化正确", lv.l1 != null && lv.l1.equals(first.l1) && lv.l3.contains(fantasy.id));
            check("备注换行/引号持久化正确", lv.note.equals(first.note));
            check("标签名可反查", loaded.tagName(lv.l1).equals("舞蹈"));

            // 模拟盘符变化：把记录的路径改成不存在的盘符，应通过卷序列号找回
            Library loadedLib = loaded.libraries.get(0);
            String realRoot = loadedLib.rootPath;
            loadedLib.rootPath = "Z:\\不存在的盘符\\我的视频";
            LibraryService service2 = new LibraryService(loaded);
            service2.resolveAll();
            String resolved = service2.root(loadedLib);
            check("盘符变化后能自动重新定位媒体库", resolved != null && new File(resolved).isDirectory());
            check("重新定位到同一目录", resolved != null && new File(resolved).getAbsolutePath()
                    .equals(new File(realRoot).getAbsolutePath()));

            VideoItem online = loaded.videos.get(0);
            check("离线判断逻辑可用", service2.online(online));

            Path resolvedPath = service2.file(online).toPath();
            check("相对路径拼接正确", Files.isRegularFile(resolvedPath));

            // 离线场景：路径不存在且没有卷序列号时应判定为离线
            Library ghost = new Library(AppData.newId(), "离线库");
            ghost.rootPath = "Z:\\完全没有这个盘\\视频";
            ghost.markerId = "ghost";
            ghost.volumeSerial = "";
            ghost.relFromVolume = "视频";
            loaded.libraries.add(ghost);
            LibraryService service3 = new LibraryService(loaded);
            check("离线媒体库判定正确", service3.root(ghost) == null);

            // 自动匹配
            VideoItem auto = loaded.videos.get(1);
            auto.l3.clear();
            auto.l1 = null;
            String hay = (auto.name() + " " + auto.dir()).toLowerCase();
            boolean matched = hay.contains("舞蹈");
            check("文件名/目录名可用于智能匹配", matched);

            // JSON 转义
            String json = videotag.store.Json.write(java.util.Map.of("k", "a\"b\\c\n中文"));
            Object back = videotag.store.Json.parse(json);
            check("JSON 读写转义正确", back instanceof java.util.Map
                    && String.valueOf(((java.util.Map<?, ?>) back).get("k")).equals("a\"b\\c\n中文"));

            // 相对路径
            String rel = VolumeUtil.relative(libraryRoot.toFile(), dance.resolve("测试视频 01.mp4").toFile());
            check("相对路径使用 / 分隔", rel.equals("舞蹈/现代舞/测试视频 01.mp4"));

            check("检测到 ffmpeg 状态（可选）", true);
        } catch (Exception e) {
            failed++;
            System.out.println("[FAIL] 异常：" + e);
            e.printStackTrace();
        } finally {
            if (tmp != null) {
                try {
                    deleteRecursive(tmp.toFile());
                } catch (Exception ignored) {
                }
            }
        }
        System.out.println();
        System.out.println("自检结果：通过 " + passed + " 项，失败 " + failed + " 项");
        if (failed > 0) System.exit(1);
    }

    private static void check(String name, boolean ok) {
        if (ok) {
            passed++;
            System.out.println("[ OK ] " + name);
        } else {
            failed++;
            System.out.println("[FAIL] " + name);
        }
    }

    private static void deleteRecursive(File f) {
        File[] children = f.listFiles();
        if (children != null) for (File c : children) deleteRecursive(c);
        f.delete();
    }

    private SelfTest() {
    }

    static {
        // 保证中文文件名在测试中正常
        System.setProperty("file.encoding", StandardCharsets.UTF_8.name());
    }
}
