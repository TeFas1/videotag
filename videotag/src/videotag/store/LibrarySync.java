package videotag.store;

import videotag.model.AppData;
import videotag.model.Library;
import videotag.model.VideoItem;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;

/**
 * 扫描结果与库内记录的对齐逻辑（不依赖 UI）。
 * <p>
 * 移动/改名识别按“可信度从高到低”分级匹配，并且只在候选唯一时才认领，
 * 避免把不同视频的标签串到一起：
 * <ol>
 *   <li>相对路径直接命中（只刷新大小/时间）</li>
 *   <li>文件名 + 字节大小</li>
 *   <li>字节大小 + 修改时间（改名场景）</li>
 *   <li>文件名唯一（大小变化）</li>
 *   <li>字节大小唯一</li>
 * </ol>
 * 跨媒体库移动复用同样的判断；文件确实消失才删除记录。
 * 索引全部用 HashMap，整体近似 O(n+m)，千条级媒体库刷新不再卡顿。
 */
public final class LibrarySync {

    private LibrarySync() {
    }

    /** 新出现 / 跨目录移动的记录回调（用于自动套用文件夹标签规则）。 */
    public interface MovedListener {
        void onPlaced(VideoItem v, String oldDir);
    }

    public static int[] apply(AppData data, Library lib, File root, List<File> files,
                              BiPredicate<Library, VideoItem> fileMissing) {
        return apply(data, lib, root, files, fileMissing, null);
    }

    /**
     * @param fileMissing 判断「这条记录对应的文件是否已经不在」（只在库在线时才可信）
     * @return {新增, 移动/改名, 删除}
     */
    public static int[] apply(AppData data, Library lib, File root, List<File> files,
                              BiPredicate<Library, VideoItem> fileMissing, MovedListener listener) {
        // 一个文件都没扫到多半是目录读不了，绝不能因此清空记录
        if (files == null || files.isEmpty()) return new int[]{0, 0, 0};

        Map<String, String> before = new HashMap<>();
        if (listener != null) {
            for (VideoItem v : data.videos) before.put(v.id, v.rel);
        }

        Map<String, VideoItem> pending = new LinkedHashMap<>();
        for (VideoItem v : data.videos) if (lib.id.equals(v.libId)) pending.put(v.rel, v);

        List<File> fileList = new ArrayList<>();
        List<String> relList = new ArrayList<>();
        for (File f : files) {
            String rel = relative(root, f);
            if (rel == null) continue;
            VideoItem hit = pending.remove(rel);
            if (hit != null) {
                hit.size = f.length();
                hit.mtime = f.lastModified();
            } else {
                fileList.add(f);
                relList.add(rel);
            }
        }

        boolean[] claimed = new boolean[fileList.size()];
        Set<VideoItem> leftRecords = new LinkedHashSet<>(pending.values());
        int moved = 0;

        // 1) 文件名 + 大小（同名同大小视为同一份文件，允许重复）
        Map<String, ArrayDeque<Integer>> byNameSize = new HashMap<>();
        for (int i = 0; i < fileList.size(); i++) {
            byNameSize.computeIfAbsent(nameSize(fileList.get(i).getName(), fileList.get(i).length()),
                    k -> new ArrayDeque<>()).add(i);
        }
        for (VideoItem v : new ArrayList<>(leftRecords)) {
            ArrayDeque<Integer> q = byNameSize.get(nameSize(v.name(), v.size));
            if (q == null) continue;
            while (!q.isEmpty()) {
                int i = q.poll();
                if (claimed[i]) continue;
                claim(i, v, fileList, relList, claimed);
                leftRecords.remove(v);
                moved++;
                break;
            }
        }

        // 2) 大小 + 修改时间（改名；两侧都唯一才认领）
        moved += matchUnique(fileList, relList, claimed, leftRecords, lib, root, true);
        // 3) 文件名唯一（大小变化，例如被重新编码/替换）
        moved += matchUnique(fileList, relList, claimed, leftRecords, lib, root, false);
        // 4) 大小唯一（最后兜底，仍需两侧唯一）
        moved += matchUniqueBySize(fileList, relList, claimed, leftRecords, lib, root);

        // 5) 其余文件：可能来自别的媒体库，也可能是真正的新视频
        int added = 0;
        Map<String, ArrayDeque<VideoItem>> orphans = null;
        for (int i = 0; i < fileList.size(); i++) {
            if (claimed[i]) continue;
            File f = fileList.get(i);
            if (orphans == null) orphans = orphanIndex(data, lib, fileMissing);
            VideoItem orphan = poll(orphans, nameSize(f.getName(), f.length()));
            if (orphan != null) {
                orphan.libId = lib.id;
                orphan.rel = relList.get(i);
                orphan.size = f.length();
                orphan.mtime = f.lastModified();
                moved++;
            } else {
                VideoItem v = new VideoItem();
                v.id = AppData.newId();
                v.libId = lib.id;
                v.rel = relList.get(i);
                v.size = f.length();
                v.mtime = f.lastModified();
                data.videos.add(v);
                added++;
            }
        }

        // 6) 剩下没有任何文件的记录 = 文件已被删除
        int removed = 0;
        for (VideoItem v : leftRecords) {
            data.videos.remove(v);
            removed++;
        }

        // 7) 通知“新出现或跨目录移动”的记录（同目录改名不触发，避免反复套用标签）
        // 先收集快照再回调，回调里若增删记录也不会打乱遍历
        if (listener != null) {
            List<VideoItem> snapshot = new ArrayList<>(data.videos);
            for (VideoItem v : snapshot) {
                String old = before.get(v.id);
                if (old == null) {
                    listener.onPlaced(v, null);
                } else {
                    String oldDir = dirOf(old);
                    if (!oldDir.equals(v.dir())) listener.onPlaced(v, oldDir);
                }
            }
        }
        return new int[]{added, moved, removed};
    }

    private static String dirOf(String rel) {
        if (rel == null) return "";
        int i = rel.lastIndexOf('/');
        return i > 0 ? rel.substring(0, i) : "";
    }

    // ------------------------------------------------------------ 唯一匹配

    /**
     * @param byMtime true = 大小+修改时间；false = 文件名（忽略大小写）
     */
    private static int matchUnique(List<File> files, List<String> rels, boolean[] claimed,
                                   Set<VideoItem> records, Library lib, File root, boolean byMtime) {
        if (records.isEmpty()) return 0;

        Map<String, Integer> fileIndex = new HashMap<>();
        Map<String, Integer> fileCount = new HashMap<>();
        for (int i = 0; i < files.size(); i++) {
            if (claimed[i]) continue;
            File f = files.get(i);
            if (byMtime && f.length() <= 0) continue;
            String key = byMtime
                    ? f.length() + "|" + f.lastModified()
                    : f.getName().toLowerCase(Locale.ROOT);
            fileIndex.put(key, i);
            fileCount.merge(key, 1, Integer::sum);
        }

        Map<String, List<VideoItem>> recIndex = new HashMap<>();
        for (VideoItem v : records) {
            if (byMtime && v.size <= 0) continue;
            String key = byMtime
                    ? v.size + "|" + v.mtime
                    : v.name().toLowerCase(Locale.ROOT);
            recIndex.computeIfAbsent(key, k -> new ArrayList<>()).add(v);
        }

        int matched = 0;
        for (Map.Entry<String, List<VideoItem>> e : recIndex.entrySet()) {
            if (e.getValue().size() != 1) continue;
            Integer idx = fileIndex.get(e.getKey());
            if (idx == null || claimed[idx]) continue;
            if (fileCount.getOrDefault(e.getKey(), 0) != 1) continue;
            VideoItem v = e.getValue().get(0);
            claim(idx, v, files, rels, claimed);
            records.remove(v);
            matched++;
        }
        return matched;
    }

    private static int matchUniqueBySize(List<File> files, List<String> rels, boolean[] claimed,
                                         Set<VideoItem> records, Library lib, File root) {
        if (records.isEmpty()) return 0;

        Map<Long, Integer> fileIndex = new HashMap<>();
        Map<Long, Integer> fileCount = new HashMap<>();
        for (int i = 0; i < files.size(); i++) {
            if (claimed[i]) continue;
            long size = files.get(i).length();
            if (size <= 0) continue;
            fileIndex.put(size, i);
            fileCount.merge(size, 1, Integer::sum);
        }

        Map<Long, List<VideoItem>> recIndex = new HashMap<>();
        for (VideoItem v : records) {
            if (v.size <= 0) continue;
            recIndex.computeIfAbsent(v.size, k -> new ArrayList<>()).add(v);
        }

        int matched = 0;
        for (Map.Entry<Long, List<VideoItem>> e : recIndex.entrySet()) {
            if (e.getValue().size() != 1) continue;
            Integer idx = fileIndex.get(e.getKey());
            if (idx == null || claimed[idx]) continue;
            if (fileCount.getOrDefault(e.getKey(), 0) != 1) continue;
            VideoItem v = e.getValue().get(0);
            claim(idx, v, files, rels, claimed);
            records.remove(v);
            matched++;
        }
        return matched;
    }

    private static void claim(int index, VideoItem v,
                              List<File> files, List<String> rels, boolean[] claimed) {
        File f = files.get(index);
        claimed[index] = true;
        v.rel = rels.get(index);
        v.size = f.length();
        v.mtime = f.lastModified();
    }

    // ------------------------------------------------------------ 跨库认领

    /** 其他媒体库中“文件已不在”的记录，按「文件名|大小」建索引，供跨库移动认领。 */
    private static Map<String, ArrayDeque<VideoItem>> orphanIndex(AppData data, Library target,
                                                                  BiPredicate<Library, VideoItem> fileMissing) {
        Map<String, ArrayDeque<VideoItem>> index = new HashMap<>();
        for (VideoItem v : data.videos) {
            if (v.libId.equals(target.id)) continue;
            Library other = data.library(v.libId);
            if (other == null) continue;
            if (fileMissing != null && !fileMissing.test(other, v)) continue;
            index.computeIfAbsent(nameSize(v.name(), v.size), k -> new ArrayDeque<>()).add(v);
        }
        return index;
    }

    private static VideoItem poll(Map<String, ArrayDeque<VideoItem>> index, String key) {
        ArrayDeque<VideoItem> q = index.get(key);
        return q == null || q.isEmpty() ? null : q.poll();
    }

    // ------------------------------------------------------------ 工具

    private static String nameSize(String name, long size) {
        return name.toLowerCase(Locale.ROOT) + "|" + size;
    }

    private static String relative(File root, File f) {
        try {
            return VolumeUtil.relative(root, f);
        } catch (Exception e) {
            return null;
        }
    }
}
