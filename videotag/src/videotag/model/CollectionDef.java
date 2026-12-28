package videotag.model;

import java.util.ArrayList;
import java.util.List;

/**
 * 浏览大类：用户自定义的标签组合入口。
 * 例如“舞蹈”= 标签[舞蹈]；"舞蹈+现代舞" = 标签[舞蹈, 现代舞] 全部满足。
 * groupBy 可让结果按某一级标签分组显示（默认“作者”大类按二级标签分组）。
 */
public class CollectionDef {

    public String id = "";
    public String name = "";
    public List<String> tagIds = new ArrayList<>();
    /** false = 必须同时满足所有标签；true = 满足任一标签即可。 */
    public boolean matchAny = false;
    /** NONE / L1 / L2 / L3 */
    public String groupBy = "NONE";
    public boolean builtin = false;
    public String note = "";

    public CollectionDef() {
    }

    public CollectionDef(String id, String name) {
        this.id = id;
        this.name = name;
    }
}
