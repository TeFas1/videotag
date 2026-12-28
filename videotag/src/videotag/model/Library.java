package videotag.model;

/** 一个媒体库（通常是移动固态硬盘上的某个文件夹）。 */
public class Library {

    public String id = "";
    public String name = "";
    /** 最近一次成功定位到的绝对路径。 */
    public String rootPath = "";
    /** 写在库根目录的 .videotag.id，用于确认“这就是同一个库”。 */
    public String markerId = "";
    /** 卷序列号，例如 1A2B-3C4D，盘符变化时用来找回。 */
    public String volumeSerial = "";
    /** 相对卷根的路径，用于盘符变化后重建绝对路径。 */
    public String relFromVolume = "";
    public long lastSeen;
    public long lastScan;

    public Library() {
    }

    public Library(String id, String name) {
        this.id = id;
        this.name = name;
    }
}
