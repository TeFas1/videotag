package videotag.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 全部持久化数据的聚合根。 */
public class AppData {

    public int version = 1;
    public List<Library> libraries = new ArrayList<>();
    public List<Tag> tags = new ArrayList<>();
    public List<VideoItem> videos = new ArrayList<>();
    public List<CollectionDef> collections = new ArrayList<>();
    /** 文件夹标签规则：记住文件夹该带哪些标签，移入视频自动套用。 */
    public List<FolderTagRule> folderRules = new ArrayList<>();
    public Settings settings = new Settings();

    private final Map<String, Tag> tagMap = new HashMap<>();

    public static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    public void rebuildIndexes() {
        tagMap.clear();
        for (Tag t : tags) tagMap.put(t.id, t);
    }

    public Tag tag(String id) {
        if (id == null || id.isEmpty()) return null;
        return tagMap.get(id);
    }

    public String tagName(String id) {
        Tag t = tag(id);
        return t == null ? "" : t.name;
    }

    public void addTag(Tag t) {
        tags.add(t);
        tagMap.put(t.id, t);
    }

    public void removeTag(String id) {
        tags.removeIf(t -> t.id.equals(id));
        tagMap.remove(id);
    }

    public Library library(String id) {
        for (Library l : libraries) if (l.id.equals(id)) return l;
        return null;
    }

    public CollectionDef collection(String id) {
        for (CollectionDef c : collections) if (c.id.equals(id)) return c;
        return null;
    }

    public List<Tag> byLevel(int level) {
        List<Tag> out = new ArrayList<>();
        for (Tag t : tags) if (t.level == level) out.add(t);
        out.sort(Comparator.comparing(t -> t.name == null ? "" : t.name));
        return out;
    }

    public List<Tag> level2Groups() {
        List<String> seen = new ArrayList<>();
        for (Tag t : tags) {
            if (t.level == 2 && t.group != null && !t.group.isEmpty() && !seen.contains(t.group)) seen.add(t.group);
        }
        seen.sort(String::compareTo);
        return byLevel(2);
    }

    public List<VideoItem> videosOfLibrary(String libId) {
        List<VideoItem> out = new ArrayList<>();
        for (VideoItem v : videos) if (v.libId.equals(libId)) out.add(v);
        return out;
    }

    /**
     * 首次运行时的默认数据：常见一级标签（大类不再默认创建，全部由用户自己加）。
     *
     * @return true 表示数据发生过迁移/补全，调用方可以立即落盘
     */
    public boolean ensureDefaults() {
        boolean changed = false;
        // 兼容旧版本：清掉过去自动创建、且用户从未改动过的“作者”默认大类。
        // 用户改过名字、加过标签条件或自己新建的大类（builtin=false）都会保留。
        changed |= collections.removeIf(c -> c != null && c.builtin
                && (c.name == null || c.name.trim().equals("作者"))
                && (c.tagIds == null || c.tagIds.isEmpty())
                && (c.groupBy == null || c.groupBy.isEmpty() || "L2".equals(c.groupBy)));
        if (tags.isEmpty()) {
            changed = true;
            addTag(new Tag(newId(), "电影", 1));
            addTag(new Tag(newId(), "电视剧", 1));
            addTag(new Tag(newId(), "舞蹈", 1));
            addTag(new Tag(newId(), "动画", 1));
            addTag(new Tag(newId(), "音乐", 1));
            Tag author = new Tag(newId(), "作者", 2);
            author.group = "作者";
            addTag(author);
            Tag playName = new Tag(newId(), "剧名", 2);
            playName.group = "剧名";
            addTag(playName);
            addTag(new Tag(newId(), "奇幻", 3));
            addTag(new Tag(newId(), "中世纪", 3));
            addTag(new Tag(newId(), "练习", 3));
        }
        rebuildIndexes();
        return changed;
    }
}
