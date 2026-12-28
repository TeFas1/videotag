package videotag.store;

import videotag.model.AppData;
import videotag.model.CollectionDef;
import videotag.model.FolderTagRule;
import videotag.model.Library;
import videotag.model.Tag;
import videotag.model.VideoItem;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 数据导出 / 导入 / 合并。
 * <p>
 * 目标：换电脑或换 U 盘时，把一个 catalog.json 带到另一台机器（或另一份数据目录）后，
 * 标签、媒体库、视频记录、浏览大类都能对齐；合并时绝不覆盖本机已有的标签/备注/收藏。
 */
public final class DataTransfer {

    private DataTransfer() {
    }

    public static final class Report {
        public int newLibraries;
        public int newTags;
        public int newVideos;
        public int mergedVideos;
        public int newCollections;
        public int mergedCollections;

        public String text() {
            StringBuilder sb = new StringBuilder();
            sb.append("新增媒体库 ").append(newLibraries).append(" 个");
            sb.append(" · 新增标签 ").append(newTags).append(" 个");
            sb.append(" · 新增视频记录 ").append(newVideos).append(" 条");
            if (mergedVideos > 0) sb.append(" · 合并已有记录 ").append(mergedVideos).append(" 条");
            sb.append(" · 新增大类 ").append(newCollections).append(" 个");
            if (mergedCollections > 0) sb.append(" · 合并大类 ").append(mergedCollections).append(" 个");
            return sb.toString();
        }
    }

    /** 只读加载一个数据文件（绝不修改源文件）。 */
    public static AppData read(Path file) {
        return new Store(file).loadReadOnly();
    }

    /** 导出为单文件（格式与 catalog.json 相同）。 */
    public static void exportTo(AppData data, Path target) throws IOException {
        new Store(target).save(data);
    }

    /** 把 incoming 合并进 current（就地修改 current）。 */
    public static Report mergeInto(AppData current, AppData incoming) {
        Report rep = new Report();

        // 1) 标签：按「级别 + 名称」去重，并建立 id 映射
        Map<String, Tag> tagByKey = new HashMap<>();
        for (Tag t : current.tags) tagByKey.put(tagKey(t), t);
        Map<String, String> tagMap = new HashMap<>();
        for (Tag t : incoming.tags) {
            if (t.name == null || t.name.trim().isEmpty()) continue;
            String key = tagKey(t);
            Tag same = tagByKey.get(key);
            if (same == null) {
                Tag n = new Tag(AppData.newId(), t.name.trim(), t.level);
                n.group = t.group == null ? "" : t.group;
                n.color = t.color == null ? "" : t.color;
                current.addTag(n);
                tagByKey.put(key, n);
                same = n;
                rep.newTags++;
            } else {
                if (isEmpty(same.group) && !isEmpty(t.group)) same.group = t.group;
                if (isEmpty(same.color) && !isEmpty(t.color)) same.color = t.color;
            }
            tagMap.put(t.id, same.id);
        }

        // 2) 媒体库：markerId → 卷序列号+相对卷路径 → rootPath
        Map<String, String> libMap = new HashMap<>();
        for (Library l : incoming.libraries) {
            Library same = findLibrary(current, l);
            if (same == null) {
                Library n = new Library(AppData.newId(), isEmpty(l.name) ? "媒体库" : l.name);
                n.rootPath = l.rootPath == null ? "" : l.rootPath;
                n.markerId = l.markerId == null ? "" : l.markerId;
                n.volumeSerial = l.volumeSerial == null ? "" : l.volumeSerial;
                n.relFromVolume = l.relFromVolume == null ? "" : l.relFromVolume;
                n.lastSeen = l.lastSeen;
                n.lastScan = l.lastScan;
                current.libraries.add(n);
                same = n;
                rep.newLibraries++;
            } else if (isEmpty(same.name) && !isEmpty(l.name)) {
                same.name = l.name;
            }
            libMap.put(l.id, same.id);
        }

        // 3) 视频：按 (库, 相对路径) 合并；一级/二级本机优先，三级取并集
        Map<String, VideoItem> index = new HashMap<>();
        for (VideoItem v : current.videos) index.put(v.libId + "|" + normRel(v.rel), v);
        for (VideoItem v : incoming.videos) {
            String libId = libMap.get(v.libId);
            if (libId == null) continue;
            String rel = v.rel == null ? "" : v.rel;
            if (rel.isEmpty()) continue;
            String key = libId + "|" + normRel(rel);
            VideoItem dst = index.get(key);
            if (dst == null) {
                dst = new VideoItem();
                dst.id = AppData.newId();
                dst.libId = libId;
                dst.rel = rel;
                dst.l1 = mapTag(tagMap, v.l1);
                dst.l2 = mapTag(tagMap, v.l2);
                dst.l3 = mapTags(tagMap, v.l3);
                dst.size = v.size;
                dst.mtime = v.mtime;
                dst.favorite = v.favorite;
                dst.note = v.note == null ? "" : v.note;
                current.videos.add(dst);
                index.put(key, dst);
                rep.newVideos++;
            } else {
                if (dst.l1 == null) dst.l1 = mapTag(tagMap, v.l1);
                if (dst.l2 == null) dst.l2 = mapTag(tagMap, v.l2);
                for (String id : mapTags(tagMap, v.l3)) if (!dst.l3.contains(id)) dst.l3.add(id);
                dst.favorite = dst.favorite || v.favorite;
                if (isEmpty(dst.note) && !isEmpty(v.note)) dst.note = v.note;
                if (dst.size <= 0) dst.size = v.size;
                if (dst.mtime <= 0) dst.mtime = v.mtime;
                rep.mergedVideos++;
            }
        }

        // 4) 大类：按名称合并条件标签
        Map<String, CollectionDef> colByName = new HashMap<>();
        for (CollectionDef c : current.collections) colByName.put(nameKey(c.name), c);
        for (CollectionDef c : incoming.collections) {
            if (isEmpty(c.name)) continue;
            List<String> mapped = mapTags(tagMap, c.tagIds);
            CollectionDef same = colByName.get(nameKey(c.name));
            if (same == null) {
                CollectionDef n = new CollectionDef(AppData.newId(), c.name.trim());
                n.tagIds = mapped;
                n.matchAny = c.matchAny;
                n.groupBy = isEmpty(c.groupBy) ? "NONE" : c.groupBy;
                n.note = c.note == null ? "" : c.note;
                current.collections.add(n);
                colByName.put(nameKey(n.name), n);
                rep.newCollections++;
            } else {
                boolean changed = false;
                for (String id : mapped) {
                    if (!same.tagIds.contains(id)) {
                        same.tagIds.add(id);
                        changed = true;
                    }
                }
                if (("NONE".equals(same.groupBy) || isEmpty(same.groupBy)) && !isEmpty(c.groupBy) && !"NONE".equals(c.groupBy)) {
                    same.groupBy = c.groupBy;
                    changed = true;
                }
                if (isEmpty(same.note) && !isEmpty(c.note)) same.note = c.note;
                if (changed) rep.mergedCollections++;
            }
        }

        // 5) 文件夹标签规则：同一 (库, 目录) 只保留一条
        for (FolderTagRule r : incoming.folderRules) {
            String libId = libMap.get(r.libId);
            if (libId == null || r.dir == null) continue;
            FolderTagRule same = findRule(current, libId, r.dir);
            if (same != null) continue;
            FolderTagRule n = new FolderTagRule();
            n.id = AppData.newId();
            n.libId = libId;
            n.dir = normRel(r.dir);
            n.l1 = mapTag(tagMap, r.l1);
            n.l2 = mapTag(tagMap, r.l2);
            n.l3 = mapTags(tagMap, r.l3);
            n.includeSubfolders = r.includeSubfolders;
            n.createdAt = System.currentTimeMillis();
            if (n.hasAnyTag()) current.folderRules.add(n);
        }

        current.rebuildIndexes();
        return rep;
    }

    /** 完全替换（就地修改 current）；settings 保留本机。 */
    public static void replaceInto(AppData current, AppData incoming) {
        current.libraries.clear();
        current.libraries.addAll(incoming.libraries);
        current.tags.clear();
        current.tags.addAll(incoming.tags);
        current.videos.clear();
        current.videos.addAll(incoming.videos);
        current.collections.clear();
        current.collections.addAll(incoming.collections);
        current.folderRules.clear();
        current.folderRules.addAll(incoming.folderRules);
        current.rebuildIndexes();
    }

    // ------------------------------------------------------------ 工具

    private static Library findLibrary(AppData data, Library l) {
        if (!isEmpty(l.markerId)) {
            for (Library c : data.libraries) {
                if (l.markerId.equals(c.markerId)) return c;
            }
        }
        if (!isEmpty(l.volumeSerial) && !isEmpty(l.relFromVolume)) {
            for (Library c : data.libraries) {
                if (l.volumeSerial.equalsIgnoreCase(c.volumeSerial)
                        && normRel(l.relFromVolume).equalsIgnoreCase(normRel(c.relFromVolume))) return c;
            }
        }
        if (!isEmpty(l.rootPath)) {
            for (Library c : data.libraries) {
                if (normPath(l.rootPath).equalsIgnoreCase(normPath(c.rootPath))) return c;
            }
        }
        return null;
    }

    private static FolderTagRule findRule(AppData data, String libId, String dir) {
        for (FolderTagRule r : data.folderRules) {
            if (libId.equals(r.libId) && normRel(r.dir).equalsIgnoreCase(normRel(dir))) return r;
        }
        return null;
    }

    private static String tagKey(Tag t) {
        return t.level + "|" + (t.name == null ? "" : t.name.trim().toLowerCase(Locale.ROOT));
    }

    private static String nameKey(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }

    private static String normRel(String s) {
        if (s == null) return "";
        return s.replace('\\', '/').trim();
    }

    private static String normPath(String s) {
        if (s == null) return "";
        String p = s.replace('\\', '/').trim();
        while (p.endsWith("/")) p = p.substring(0, p.length() - 1);
        return p;
    }

    private static String mapTag(Map<String, String> tagMap, String id) {
        if (id == null || id.isEmpty()) return null;
        return tagMap.get(id);
    }

    private static List<String> mapTags(Map<String, String> tagMap, List<String> ids) {
        List<String> out = new ArrayList<>();
        if (ids == null) return out;
        for (String id : ids) {
            String mapped = tagMap.get(id);
            if (mapped != null && !out.contains(mapped)) out.add(mapped);
        }
        return out;
    }

    private static boolean isEmpty(String s) {
        return s == null || s.trim().isEmpty();
    }
}
