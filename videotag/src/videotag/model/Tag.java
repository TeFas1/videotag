package videotag.model;

/** 分级标签。level 1 / 2 / 3，其中 1、2 级每个视频最多一个，3 级不限。 */
public class Tag {

    public String id = "";
    public String name = "";
    public int level = 3;
    /** 仅二级标签使用，例如“作者”“剧名”，用于“作者大类”这类按组浏览。 */
    public String group = "";
    public String color = "";

    public Tag() {
    }

    public Tag(String id, String name, int level) {
        this.id = id;
        this.name = name;
        this.level = level;
    }

    public String display() {
        return name == null ? "" : name;
    }

    @Override
    public String toString() {
        return name;
    }
}
