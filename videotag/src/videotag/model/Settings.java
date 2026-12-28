package videotag.model;

public class Settings {

    /** 自定义背景图片绝对路径，空表示使用默认深色渐变。 */
    public String bgImage = "";
    /** 背景遮罩强度 0-100，越大越暗，保证文字清晰。 */
    public int bgDim = 72;
    public String sortMode = "name";
    public String lastNav = "all";
    /** 旧版本固定卡片宽度；仍作为兜底值，界面现在按「每排几个」自动算宽度。 */
    public int cardWidth = 206;
    /** 窗口模式下每排显示几个视频/文件夹（按可用宽度自动算卡片宽度）。 */
    public int gridColsWindow = 4;
    /** 最大化（全屏）模式下每排显示几个视频/文件夹。 */
    public int gridColsMax = 5;
    /** 启动后自动静默同步媒体库（外部移动/删除文件后不必手动刷新）。 */
    public boolean autoSyncOnStart = true;
}
