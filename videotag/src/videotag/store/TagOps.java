package videotag.store;

import videotag.model.AppData;
import videotag.model.FolderTagRule;
import videotag.model.VideoItem;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * 标签补丁的唯一入口：批量打标、文件夹规则自动套用、拖到大类快速打标共用同一套语义。
 * <p>
 * 语义固定为：一级 / 二级“有值就替换，null 表示不修改”；三级只增不减（原有其他三级保留）。
 * 只改内存数据，是否落盘由调用方统一 commit 一次。
 */
public final class TagOps {

    private TagOps() {
    }

    /** 给一条记录套用标签；l1/l2 传 null 或空串表示不修改，addL3 为要追加的三级标签。 */
    public static void apply(VideoItem v, String l1, String l2, Collection<String> addL3) {
        if (v == null) return;
        if (l1 != null && !l1.isEmpty()) v.l1 = l1;
        if (l2 != null && !l2.isEmpty()) v.l2 = l2;
        if (addL3 == null || addL3.isEmpty()) return;
        if (v.l3 == null) v.l3 = new ArrayList<>();
        for (String id : addL3) {
            if (id != null && !id.isEmpty() && !v.l3.contains(id)) v.l3.add(id);
        }
    }

    /** 批量套用，返回处理条数（不做任何确认，调用方负责）。 */
    public static int applyAll(Collection<VideoItem> list, String l1, String l2, Collection<String> addL3) {
        if (list == null) return 0;
        int n = 0;
        for (VideoItem v : list) {
            if (v == null) continue;
            apply(v, l1, l2, addL3);
            n++;
        }
        return n;
    }

    /**
     * 新出现 / 跨目录移动之后自动套用文件夹标签规则。
     *
     * @param oldDir 移动前的目录（新增记录传 null）；同目录改名不再重复套用
     * @return 命中的规则条数
     */
    public static int applyFolderRules(AppData data, VideoItem v, String oldDir) {
        if (data == null || v == null || data.folderRules.isEmpty()) return 0;
        String d = norm(v.dir());
        int applied = 0;
        for (FolderTagRule r : data.folderRules) {
            if (r == null || r.expired || !r.hasAnyTag()) continue;
            if (!r.libId.equals(v.libId)) continue;
            if (!matches(r, d)) continue;
            if (oldDir != null && norm(oldDir).equals(d)) continue;
            apply(v, r.l1, r.l2, r.l3);
            applied++;
        }
        return applied;
    }

    /** 目录是否落在规则范围内（includeSubfolders 为真时含所有子目录）。 */
    public static boolean matches(FolderTagRule r, String dir) {
        if (r == null) return false;
        String root = norm(r.dir);
        String d = norm(dir);
        if (root.isEmpty()) return true;             // 媒体库根目录的规则覆盖全部
        if (d.equalsIgnoreCase(root)) return true;
        return r.includeSubfolders && d.toLowerCase(java.util.Locale.ROOT)
                .startsWith(root.toLowerCase(java.util.Locale.ROOT) + "/");
    }

    /**
     * 把一个大类的标签套到一组视频上：
     * 一级/二级取用户选定的一个（null 表示不修改），三级全部追加（保留原有其他三级）。
     */
    public static int applyCollection(AppData data, Collection<VideoItem> list,
                                      String l1, String l2, List<String> addL3) {
        if (data == null || list == null || list.isEmpty()) return 0;
        return applyAll(list, l1, l2, addL3);
    }

    private static String norm(String dir) {
        if (dir == null) return "";
        String s = dir.replace('\\', '/').trim();
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }
}
