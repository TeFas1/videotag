package videotag.model;

import java.util.ArrayList;
import java.util.List;

/** 一条视频记录。记录本身与文件解耦，因此硬盘不在时标签依旧保留。 */
public class VideoItem {

    public String id = "";
    public String libId = "";
    /** 相对媒体库根目录的路径，统一使用 '/' 分隔。 */
    public String rel = "";

    public String l1;
    public String l2;
    public List<String> l3 = new ArrayList<>();

    public long size;
    public long mtime;
    public boolean favorite;
    public String note = "";

    public String name() {
        int i = rel.lastIndexOf('/');
        return i >= 0 ? rel.substring(i + 1) : rel;
    }

    public String dir() {
        int i = rel.lastIndexOf('/');
        return i > 0 ? rel.substring(0, i) : "";
    }

    public String ext() {
        String n = name();
        int i = n.lastIndexOf('.');
        return i >= 0 ? n.substring(i + 1).toLowerCase() : "";
    }

    public boolean hasAnyTag() {
        return (l1 != null && !l1.isEmpty())
                || (l2 != null && !l2.isEmpty())
                || (l3 != null && !l3.isEmpty());
    }

    public void clearTags() {
        l1 = null;
        l2 = null;
        if (l3 != null) l3.clear();
    }

    public boolean hasLevel3(String tagId) {
        return l3 != null && l3.contains(tagId);
    }

    public String key() {
        return libId + "|" + rel;
    }
}
