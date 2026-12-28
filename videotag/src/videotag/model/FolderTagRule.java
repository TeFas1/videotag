package videotag.model;

import java.util.ArrayList;
import java.util.List;

/**
 * 文件夹标签规则：记住某个文件夹“应该带哪些标签”，之后移入这个文件夹的视频自动套用。
 * <p>
 * 规则只按「媒体库 + 相对路径」定位，所以文件夹改名/删除后规则自然失效（不会误套到别的目录），
 * 已经打到视频上的标签不受影响，也不会因为规则失效而被删除。
 */
public class FolderTagRule {

    public String id = "";
    public String libId = "";
    /** 相对媒体库根目录的路径，统一使用 '/'，空串表示库根目录。 */
    public String dir = "";

    /** 一级标签（null = 不修改）。 */
    public String l1;
    /** 二级标签（null = 不修改）。 */
    public String l2;
    /** 三级标签（只增不减）。 */
    public List<String> l3 = new ArrayList<>();

    /** 是否也套用到子文件夹。 */
    public boolean includeSubfolders = true;
    /** 文件夹已不存在（被删除或改名）时置为 true，之后不再套用。 */
    public boolean expired;
    public long createdAt;

    public boolean hasAnyTag() {
        return (l1 != null && !l1.isEmpty())
                || (l2 != null && !l2.isEmpty())
                || (l3 != null && !l3.isEmpty());
    }

    public FolderTagRule copy() {
        FolderTagRule r = new FolderTagRule();
        r.id = id;
        r.libId = libId;
        r.dir = dir;
        r.l1 = l1;
        r.l2 = l2;
        r.l3 = new ArrayList<>(l3);
        r.includeSubfolders = includeSubfolders;
        r.expired = expired;
        r.createdAt = createdAt;
        return r;
    }
}
