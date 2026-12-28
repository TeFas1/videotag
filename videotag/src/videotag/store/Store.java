package videotag.store;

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
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 数据仓库：读写 catalog.json。
 * 采用“先写临时文件再原子替换”，并保留一份 .bak，避免崩溃导致标签丢失。
 */
public class Store {

    private final Path file;

    public Store(Path file) {
        this.file = file;
    }

    public Path file() {
        return file;
    }

    public static Path appDir() {
        // 打包版（jpackage）启动器会传入 -Dvideotag.data=<数据目录>（exe 同级的 data）
        String dataDir = System.getProperty("videotag.data", "").trim();
        if (!dataDir.isEmpty()) return Paths.get(dataDir).toAbsolutePath().normalize();
        // 兼容：只给了应用目录时，数据放在其下的 data
        String home = System.getProperty("videotag.home", "").trim();
        if (!home.isEmpty()) return Paths.get(home).resolve("data").toAbsolutePath().normalize();
        // 便携模式：exe/jar 同目录存在 portable.txt 时，数据放同目录 data/
        try {
            Path base = Paths.get(Store.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path dir = Files.isDirectory(base) ? base : base.getParent();
            if (dir != null && Files.exists(dir.resolve("portable.txt"))) return dir.resolve("data");
        } catch (Exception ignored) {
        }
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win")) {
            String appdata = System.getenv("APPDATA");
            if (appdata != null && !appdata.isEmpty()) return Paths.get(appdata, "VideoTag");
        }
        return Paths.get(System.getProperty("user.home"), ".videotag");
    }

    public static Store defaultStore() {
        return new Store(appDir().resolve("catalog.json"));
    }

    public AppData load() {
        AppData data = loadReadOnly();
        if (data.ensureDefaults()) {
            // 兼容迁移（如去掉旧的默认“作者”大类）后立刻落盘，避免每次启动重复判断
            try {
                save(data);
            } catch (IOException e) {
                System.err.println("[VideoTag] 迁移数据后保存失败: " + e.getMessage());
            }
        }
        return data;
    }

    /**
     * 只读加载：不做任何写盘，也不补默认标签。
     * 用于「导入数据文件」——绝不能修改用户选中的源文件。
     */
    public AppData loadReadOnly() {
        Path read = file;
        if (!Files.exists(read)) {
            Path bak = file.resolveSibling("catalog.json.bak");
            if (Files.exists(bak)) read = bak;
        }
        if (!Files.exists(read)) return new AppData();
        try {
            return parse(Files.readString(read, StandardCharsets.UTF_8));
        } catch (Exception e) {
            // 主文件损坏时尝试备份
            try {
                Path bak = file.resolveSibling("catalog.json.bak");
                if (Files.exists(bak)) return parse(Files.readString(bak, StandardCharsets.UTF_8));
            } catch (Exception ignored) {
            }
            System.err.println("[VideoTag] 读取数据库失败: " + e.getMessage());
            return new AppData();
        }
    }

    private static AppData parse(String text) throws Exception {
        AppData data = new AppData();
        Map<String, Object> root = Json.parseObject(text);
        data.version = (int) Json.num(root, "version", 1);
        for (Object o : Json.arr(root, "libraries")) data.libraries.add(readLibrary(Json.obj(o)));
        for (Object o : Json.arr(root, "tags")) data.tags.add(readTag(Json.obj(o)));
        for (Object o : Json.arr(root, "videos")) data.videos.add(readVideo(Json.obj(o)));
        for (Object o : Json.arr(root, "collections")) data.collections.add(readCollection(Json.obj(o)));
        for (Object o : Json.arr(root, "folderRules")) data.folderRules.add(readFolderRule(Json.obj(o)));
        data.settings = readSettings(Json.obj(root.get("settings")));
        data.rebuildIndexes();
        return data;
    }

    public void save(AppData data) throws IOException {
        Files.createDirectories(file.getParent());
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("version", (long) data.version);

        List<Object> libs = new ArrayList<>();
        for (Library l : data.libraries) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", l.id);
            m.put("name", l.name);
            m.put("rootPath", l.rootPath);
            m.put("markerId", l.markerId);
            m.put("volumeSerial", l.volumeSerial);
            m.put("relFromVolume", l.relFromVolume);
            m.put("lastSeen", l.lastSeen);
            m.put("lastScan", l.lastScan);
            libs.add(m);
        }
        root.put("libraries", libs);

        List<Object> tags = new ArrayList<>();
        for (Tag t : data.tags) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.id);
            m.put("name", t.name);
            m.put("level", (long) t.level);
            m.put("group", t.group == null ? "" : t.group);
            m.put("color", t.color == null ? "" : t.color);
            tags.add(m);
        }
        root.put("tags", tags);

        List<Object> vids = new ArrayList<>();
        for (VideoItem v : data.videos) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", v.id);
            m.put("lib", v.libId);
            m.put("rel", v.rel);
            m.put("l1", v.l1);
            m.put("l2", v.l2);
            m.put("l3", new ArrayList<Object>(v.l3));
            m.put("size", v.size);
            m.put("mtime", v.mtime);
            m.put("fav", v.favorite);
            m.put("note", v.note == null ? "" : v.note);
            vids.add(m);
        }
        root.put("videos", vids);

        List<Object> cols = new ArrayList<>();
        for (CollectionDef c : data.collections) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.id);
            m.put("name", c.name);
            m.put("tagIds", new ArrayList<Object>(c.tagIds));
            m.put("matchAny", c.matchAny);
            m.put("groupBy", c.groupBy);
            m.put("builtin", c.builtin);
            m.put("note", c.note == null ? "" : c.note);
            cols.add(m);
        }
        root.put("collections", cols);

        List<Object> rules = new ArrayList<>();
        for (FolderTagRule r : data.folderRules) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.id);
            m.put("lib", r.libId);
            m.put("dir", r.dir == null ? "" : r.dir);
            m.put("l1", r.l1);
            m.put("l2", r.l2);
            m.put("l3", new ArrayList<Object>(r.l3));
            m.put("includeSubfolders", r.includeSubfolders);
            m.put("expired", r.expired);
            m.put("createdAt", r.createdAt);
            rules.add(m);
        }
        root.put("folderRules", rules);

        Map<String, Object> st = new LinkedHashMap<>();
        st.put("bgImage", data.settings.bgImage == null ? "" : data.settings.bgImage);
        st.put("bgDim", (long) data.settings.bgDim);
        st.put("sortMode", data.settings.sortMode);
        st.put("lastNav", data.settings.lastNav);
        st.put("cardWidth", (long) data.settings.cardWidth);
        st.put("gridColsWindow", (long) data.settings.gridColsWindow);
        st.put("gridColsMax", (long) data.settings.gridColsMax);
        st.put("autoSyncOnStart", data.settings.autoSyncOnStart);
        root.put("settings", st);

        // 记录数很多时改用紧凑 JSON，避免 catalog.json 因缩进膨胀（体积约为美观格式的 65%-70%）
        String text = Json.write(root, data.videos.size() <= 1500);
        Path tmp = file.resolveSibling("catalog.json.tmp");
        Files.writeString(tmp, text, StandardCharsets.UTF_8);
        if (Files.exists(file)) {
            try {
                Files.copy(file, file.resolveSibling("catalog.json.bak"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
            }
        }
        try {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception e) {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    // ------------------------------------------------------------- mapping

    private static Library readLibrary(Map<String, Object> m) {
        Library l = new Library();
        l.id = Json.str(m, "id", AppData.newId());
        l.name = Json.str(m, "name", "媒体库");
        l.rootPath = Json.str(m, "rootPath", "");
        l.markerId = Json.str(m, "markerId", "");
        l.volumeSerial = Json.str(m, "volumeSerial", "");
        l.relFromVolume = Json.str(m, "relFromVolume", "");
        l.lastSeen = Json.num(m, "lastSeen", 0);
        l.lastScan = Json.num(m, "lastScan", 0);
        return l;
    }

    private static Tag readTag(Map<String, Object> m) {
        Tag t = new Tag();
        t.id = Json.str(m, "id", AppData.newId());
        t.name = Json.str(m, "name", "");
        t.level = (int) Json.num(m, "level", 3);
        t.group = Json.str(m, "group", "");
        t.color = Json.str(m, "color", "");
        return t;
    }

    private static VideoItem readVideo(Map<String, Object> m) {
        VideoItem v = new VideoItem();
        v.id = Json.str(m, "id", AppData.newId());
        v.libId = Json.str(m, "lib", "");
        v.rel = Json.str(m, "rel", "");
        v.l1 = emptyToNull(Json.str(m, "l1", ""));
        v.l2 = emptyToNull(Json.str(m, "l2", ""));
        for (Object o : Json.arr(m, "l3")) if (o instanceof String && !((String) o).isEmpty()) v.l3.add((String) o);
        v.size = Json.num(m, "size", 0);
        v.mtime = Json.num(m, "mtime", 0);
        v.favorite = Json.bool(m, "fav", false);
        v.note = Json.str(m, "note", "");
        return v;
    }

    private static CollectionDef readCollection(Map<String, Object> m) {
        CollectionDef c = new CollectionDef();
        c.id = Json.str(m, "id", AppData.newId());
        c.name = Json.str(m, "name", "大类");
        for (Object o : Json.arr(m, "tagIds")) if (o instanceof String) c.tagIds.add((String) o);
        c.matchAny = Json.bool(m, "matchAny", false);
        c.groupBy = Json.str(m, "groupBy", "NONE");
        c.builtin = Json.bool(m, "builtin", false);
        c.note = Json.str(m, "note", "");
        return c;
    }

    private static FolderTagRule readFolderRule(Map<String, Object> m) {
        FolderTagRule r = new FolderTagRule();
        r.id = Json.str(m, "id", AppData.newId());
        r.libId = Json.str(m, "lib", "");
        r.dir = Json.str(m, "dir", "");
        r.l1 = emptyToNull(Json.str(m, "l1", ""));
        r.l2 = emptyToNull(Json.str(m, "l2", ""));
        for (Object o : Json.arr(m, "l3")) if (o instanceof String && !((String) o).isEmpty()) r.l3.add((String) o);
        r.includeSubfolders = Json.bool(m, "includeSubfolders", true);
        r.expired = Json.bool(m, "expired", false);
        r.createdAt = Json.num(m, "createdAt", 0);
        return r;
    }

    private static Settings readSettings(Map<String, Object> m) {
        Settings s = new Settings();
        s.bgImage = Json.str(m, "bgImage", "");
        s.bgDim = (int) Json.num(m, "bgDim", 72);
        s.sortMode = Json.str(m, "sortMode", "name");
        s.lastNav = Json.str(m, "lastNav", "all");
        s.cardWidth = (int) Json.num(m, "cardWidth", 206);
        s.gridColsWindow = clampCols((int) Json.num(m, "gridColsWindow", 4));
        s.gridColsMax = clampCols((int) Json.num(m, "gridColsMax", 5));
        s.autoSyncOnStart = Json.bool(m, "autoSyncOnStart", true);
        return s;
    }

    private static int clampCols(int n) {
        return Math.max(1, Math.min(12, n));
    }

    private static String emptyToNull(String s) {
        return s == null || s.isEmpty() ? null : s;
    }
}
