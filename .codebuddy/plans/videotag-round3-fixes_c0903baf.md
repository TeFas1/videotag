---
name: videotag-round3-fixes
overview: 在原有第三轮修复（缩略图越界、刷新/启动同步、文件夹下拉范围、侧栏右键管理、取消默认“作者”大类）基础上，补充：用自绘深色「文件夹选择器」替换 JFileChooser（解决按钮白字白底看不清、双击无法进入子文件夹），控制 catalog.json 体积并明确 exe 数据目录，最后用 示例演示视频 验收并打包 dist\VideoTag\VideoTag.exe。
todos:
  - id: folder-picker
    content: 用自绘深色目录选择器替换 JFileChooser：盘符、路径输入、双击进入、上一级、按钮清晰，并为图片选择框补齐深色样式
    status: completed
  - id: fix-thumb-clip
    content: 新增 ClipHost 包裹滚动区，VideoCard 按实际尺寸裁剪，工具条改不透明并加分隔线
    status: completed
  - id: sync-engine
    content: 增强 LibrarySync 分级指纹匹配并降为 O(n+m)，rescanAll 扫描全部在线库并清理失效选中与文件夹筛选
    status: completed
  - id: autosync-and-data
    content: 新增启动静默同步与开关，控制 catalog 体积，设置页与 README 标注数据文件位置和大小
    status: completed
    dependencies:
      - sync-engine
  - id: folder-popup-scope
    content: FolderPopup 顶部行改为当前文件夹含子文件夹范围与计数，保留限高、滚轮与中键拖动
    status: completed
  - id: sidebar-context-menu
    content: 为媒体库、大类、一级标签加右键重命名与二次确认删除，并抽出共用 deleteTagFlow
    status: completed
  - id: default-collection
    content: 取消默认作者大类，清理旧数据未改动的默认项，大类管理允许删除全部大类
    status: completed
  - id: verify-and-package
    content: 用示例演示视频跑自检与截图验收，打包 dist\VideoTag\VideoTag.exe 并安全导入现有标签数据
    status: completed
    dependencies:
      - folder-picker
      - fix-thumb-clip
      - sync-engine
      - autosync-and-data
      - folder-popup-scope
      - sidebar-context-menu
      - default-collection
---

## 用户要求

### 一、文件夹浏览页的打标模式（本轮新增）

- 文件夹浏览页内直接提供「打标模式」：选中一个视频后，点击底部的一/二/三级标签即可打标；一级、二级单选替换，三级可多选（再次点击取消）。
- 提供与现有打标弹窗一致的快捷键提示：`← / ↑ 上一个 · → / ↓ 跳过 · Enter 完成并下一个 · Esc 关闭`。
- 非打标状态下，用**上下左右方向键**在「文件夹磁贴 + 视频卡片」之间移动选择；连续的方向键移动要有可见焦点，回车进入文件夹或选中视频。
- 支持一次性给某个文件夹（含/不含子文件夹）的所有视频批量打标；文件夹磁贴需能显示该文件夹的标签。
- 文件夹标签规则（可行性要求）：给文件夹打标时可勾选“记住”，此后**移入该文件夹的视频自动补上这些标签**；文件夹被删除或改名后规则自动失效，已打在视频上的标签不受影响。

### 二、拖到「浏览大类」快速打标（本轮新增）

- 「全部视频」「未打标」「收藏」「文件夹浏览」四个页面中的**视频卡片**和**文件夹磁贴**，都可以拖到左侧「浏览大类」的某个大类上。
- 落到大类后按大类包含的标签打标：一级、二级被设置为大类中对应的标签；大类里的三级标签**追加**到视频，原有其他三级标签保留（例如原有“练习”不被删除）。
- 拖拽过程要有目标高亮反馈；批量覆盖已有一级/二级前需二次确认；完成后给出影响数量统计。文件夹拖入作用于其子树内全部视频。

### 三、上一轮遗留（必须一并完成）

- 文件夹浏览页点击视频后，左侧卡片高亮不跟随（右侧详情已切换）；离开再返回才正确。
- exe 与 run.bat 的数据互不相干（库、标签、大类不同），需要统一：本机只有一份数据，重建 exe 不丢失。
- 需要可携带的全部标签与记录数据：换电脑、插同一个 U 盘后导入/粘贴数据即可恢复标签、媒体库、大类；也可在导入时合并新增的大类。

### 视觉与边界

保持现有深色简洁风格；不修改、不移动、不删除磁盘上的视频文件；批量与拖拽打标均有确认与结果提示；中文输入正常；旧数据文件可直接加载（缺少新字段时按默认处理）。

## 技术栈

沿用现有工程，不引入第三方依赖：

- Java 21 + Swing 自绘组件（`UiKit`、`Theme`、`Icons`），无边框深色窗口
- 持久化：`store/Json` + `store/Store`（原子写 + `catalog.json.bak`，>1500 条自动紧凑 JSON）
- 扫描与同步：`Scanner`（只读递归）、`LibrarySync`（记录对齐）、`LibraryService`/`VolumeUtil`（卷序列号与 `.videotag.id` 找回库）
- 打包：JDK 自带 `jpackage`，脚本 `build-exe.bat`；自检 `Main --selftest`、`dev/SyncTest`、`dev/SyncUiTest`
- 拖放：Swing `TransferHandler` + `DropTarget`，仅接受应用内自定义 `DataFlavor`（`javaJVMLocalObjectMimeType`），不会误吞系统文件拖拽

## 实现方案

### A. 文件页选中态（缺陷修复）

- `VideoCard` 的选中高亮改为**绘制时**取 `app.selectedVideo() == video`，不再依赖构造时布尔值；`setSelected` 保留但仅作为兜底。
- `MainFrame.selectVideo()`：`filesMode` 时调用新增的 `filePage.syncSelection()`（遍历现有卡片 `repaint`，不重建、不重置滚动）；其他页面仍走 `refreshGrid()`。
- `afterTagChange()`、`toggleFavorite()`：文件页分支只 `filePage.repaint()`（卡片每次绘制都从 `video` 读取，无需重建），避免滚动跳顶。

### B. 文件页打标模式 + 键盘导航

- 新增 `ui/TagPalette.java`：一级/二级单选、三级多选、`+ 新建标签`，`setVideo(VideoItem)`、`setOnChange(Runnable)`；从 `QuickTagDialog` 抽出现有的 `paletteContent/paletteRow/toggle/rebuildPalette` 逻辑，`QuickTagDialog` 改为复用它（行为与文案不变）。
- `FileBrowserPanel` 顶栏新增「打标模式」开关与「给此文件夹打标…」；开启后在 `BorderLayout.SOUTH` 插入 `TagBar`：
- 左侧显示 `当前视频名 · 3 / 17`，中间为 `TagPalette`；
- 右侧「上一个 / 跳过 / 完成并下一个 / 关闭」按钮；
- 底部原文案提示条：`快捷键：← / ↑ 上一个 · → / ↓ 跳过 · Enter 完成并下一个 · Esc 关闭`。
- 键盘：
- 打标态：`←/↑` 上一个、`→/↓` 下一个、`Enter` 完成并下一个、`Esc` 退出；使用 `WHEN_IN_FOCUSED_WINDOW` 绑定，并像 `QuickTagDialog.installKeys()` 那样在焦点属于 `JTextField` 时跳过。
- 非打标态：维护“焦点项”索引（文件夹磁贴 + 视频卡片的视觉顺序）；方向键按中心点做半平面过滤 + 最近距离选择目标（兼容换行网格），回车激活（文件夹进入、视频选中），并 `scrollRectToVisible`；焦点环用 2px `Theme.ACCENT` 描边，与选中填充区分。
- 打标面板内「打开大窗口打标」→ `QuickTagDialog` 增加 `open(app, start, List<VideoItem> queue, String subtitle)` 重载，队列限定为当前文件夹（可选含子文件夹）。

### C. 文件夹批量打标 + 文件夹标签规则

- 新增 `model/FolderTagRule.java`：`{id, libId, dir, l1, l2, List<String> l3, includeSubfolders, expired, createdAt}`；`AppData` 增加 `folderRules`，`Store` 读写该数组（缺字段时为空列表，兼容旧文件）。
- 新增 `ui/FolderTagDialog.java`（`UiKit.DarkDialog`）：
- 一级/二级单选（含“不修改”）、三级多选（只增不减）；
- 范围：`仅当前文件夹（N 个）` / `含子文件夹（M 个）`，默认含子文件夹（与磁贴计数一致）；
- 复选：`记住这个文件夹的标签（以后移入的视频自动套用）`；
- 应用前二次确认（写明影响数量、将覆盖的一级/二级），完成后 `commit` 一次并提示“已为 N 个视频更新标签”。
- 统一补丁函数 `TagOps.apply(VideoItem, l1, l2, addL3)`（新类 `store/TagOps` 或 `MainFrame` 私有静态），批量、规则、拖拽三处共用。
- 自动套用：
- `LibrarySync.apply` 增加带回调的重载（保留原 4 参重载给测试）：对**新增**记录与**目录变化**的移动记录回调 `(VideoItem v, String oldDir)`，在 `claim()` 之前记录旧 `rel`；
- `MainFrame` 在回调里按 `(libId, v.dir())` 匹配规则（同目录或 `includeSubfolders` 且前缀匹配）并打标；应用内 `moveVideo()` 成功后同样触发；
- 只处理新增/移入记录，用户手动删除的标签不会在下次扫描被加回；再次移入会重新套用。
- 失效检测：库在线时若 `lib.root + rule.dir` 已不是目录 → `expired = true`；过期不再套用、已打标签不动，扫描汇总提示“N 个文件夹标签规则已失效”。
- 入口与展示：文件夹磁贴右键「打开 / 给此文件夹打标… / 查看规则 / 删除规则」；磁贴底部显示规则标签小胶囊；设置 → 数据管理增加「文件夹标签规则…」列表（库、路径、标签、状态、删除）。

### D. 拖拽到浏览大类

- 新增 `ui/TagDrop.java`：定义 `DataFlavor`（`TagDropPayload`：`List<VideoItem> videos` 或 `{libId, dir}` 文件夹）、`TransferHandler` 工厂、`canImport` 校验。
- 拖拽源：
- `VideoCard`：`mousePressed` 记录起点，`mouseDragged` 超过 5px 调 `getTransferHandler().exportAsDrag(...)`；单击/双击/右键逻辑不变。
- `FolderTile`（改为包内可见或独立类）：同样的拖动阈值；导航从 `mousePressed` 改到 `mouseClicked`，避免拖动误进入。
- 放置目标：`UiKit.NavItem` 增加 `setTagDropHandler(Consumer<TagDropPayload>)`，内部 `setDropTarget(new DropTarget(this, ACTION_COPY, listener))` 设置 `dropHover` 并 `repaint`；`paintComponent` 在 `dropHover` 时绘制 `Theme.ACCENT` 描边 + 淡色底；只接受本应用 flavor。
- 应用：`MainFrame.applyCollectionTags(CollectionDef c, List<VideoItem> videos)`：
- 按 `data.tag(c.tagIds)` 分组；L3 全量追加（保留原有其他 L3）；
- L1/L2 唯一时直接设置；多个时弹深色单选（含“不修改”）；为空则不动；
- 若将覆盖与现有不同的一级/二级，先确认并给出数量；
- 一次 `commit`，再 `refreshGrid()`（或文件页 `refresh()`）与 `rebuildSidebar()`，提示统计（如“已为 3 个视频打标：一级=舞蹈、二级=1、新增三级=AAA”）。
- 文件夹拖入：取 `folderVideos(dir, includeSub=true)`（复用 `scopeVideos`），空则提示。

### E. 上一轮遗留（数据一致性与可携带数据）

- `Store` 增加 `loadReadOnly()`（解析但不触发 `ensureDefaults` 落盘），供导入使用。
- 新增 `store/DataTransfer.java`：
- `exportTo(AppData, Path)`、`read(Path)`；
- `mergeInto(AppData current, AppData incoming)` 返回统计：标签按 `(level, name)` 去重并建立 id 映射；库按 `markerId` → `(volumeSerial+relFromVolume)` → 归一化 `rootPath`；视频按 `(libId, rel)` 合并（L1/L2 本机优先，L3 并集，收藏取或，备注本机为空才取）；大类按名称合并 `tagIds`（映射去重）；不导入 `settings`；
- `replaceInto(...)`：替换四类数据后 `rebuildIndexes()`，保留本机 `settings`。
- 设置 → 数据管理新增「导出全部数据…」（选文件夹，写 `VideoTag-data-yyyyMMdd-HHmm.json`）与「导入数据…」（`UiKit.chooseDataFile`：`JFileChooser` + `*.json` + `styleNativeDialog`；选择合并/替换/取消；替换前备份 `catalog.before-import-<时间>.json`），完成后 `libs.invalidateAll()/resolveAll()`、`commit()`、`refreshAll()`、提示统计。
- 数据统一：`run.bat` 若存在 `dist\VideoTag\data\catalog.json` 则以 `-Dvideotag.data` 指向它（本机一份数据）；`build-exe.bat` 首装导入改为“最后修改时间最新”并打印来源；一次性执行 `out\data` → `dist\data` 合并（备份 `catalog.before-merge-<时间>.json`，`out\data` 保留不动）。

## 实现注意

- 批量写标签只 `commit` 一次；UI 侧只做一次重建/重绘，避免 N 次全量刷新导致卡顿。
- 拖拽只处理 `TagDrop` flavor；`canImport` 中拒绝外部文件，`dropHover` 必须在 `dragExit/drop` 清理，防止高亮残留。
- 规则匹配为 `O(rules)`；`LibrarySync` 回调只对新增/跨目录移动触发，不改变现有分级指纹与 O(n+m) 复杂度。
- 键盘绑定需在输入框聚焦时不拦截方向键/回车（参照 `QuickTagDialog.bind`）；不得影响搜索框、标签名输入、路径输入。
- 新字段写入 `catalog.json` 后旧版本读到会忽略（当前读取按 key 取值），保持向后兼容；`Settings`/`AppData` 缺字段一律给默认值。
- 文件夹规则按“相对路径 + 库 id”匹配；改名/删除即失效是预期行为，不追踪重命名目标。
- 不触碰视频文件；替换导入与批量覆盖均需二次确认并保留备份。
- 深色风格统一使用 `UiKit` 的 `FlatButton/Chip/RoundedPanel/DarkDialog/Form`。

## 架构与数据流

```mermaid
graph TD
    A[VideoCard / FolderTile] -->|TransferHandler + TagDrop flavor| B[NavItem 大类条目]
    B --> C[MainFrame.applyCollectionTags]
    C --> D[TagOps.apply]
    D --> E[AppData.videos]
    E --> F[commit + refreshGrid/FilePage]
    G[FileBrowserPanel 打标模式] --> H[TagPalette]
    H --> D
    I[FolderTagDialog] --> D
    I --> J[AppData.folderRules]
    K[LibrarySync 回调/新增/移入] --> L[MainFrame.applyFolderRules]
    J --> L
    L --> D
    M[设置-导入导出] --> N[DataTransfer]
    N --> E
```

## 目录结构

```text
videotag/
├── src/videotag/
│   ├── model/
│   │   ├── FolderTagRule.java      # [NEW] 文件夹标签规则实体（库、相对目录、一/二/三级标签、是否含子目录、是否失效）
│   │   └── AppData.java            # [MODIFY] 增加 folderRules 列表与规则查询辅助；读写默认值
│   ├── store/
│   │   ├── Store.java              # [MODIFY] 读写 folderRules；新增 loadReadOnly（导入时不回写源文件）
│   │   ├── LibrarySync.java        # [MODIFY] 增加带“新增/跨目录移动”回调的 apply 重载（保留原 4 参重载）
│   │   ├── TagOps.java             # [NEW] 统一标签补丁：设置一级/二级、追加三级、保留其他三级
│   │   └── DataTransfer.java       # [NEW] 导出、读取、合并（标签/库/记录/大类去重）、替换、统计
│   └── ui/
│       ├── VideoCard.java          # [MODIFY] 选中态绘制时取 app.selectedVideo()；新增拖拽源（阈值 5px）
│       ├── FileBrowserPanel.java   # [MODIFY] syncSelection、打标模式与 TagBar、方向键空间导航、磁贴右键与规则标签、拖拽源
│       ├── FolderTile.java         # [NEW] 从 FileBrowserPanel 抽出文件夹磁贴：点击进入、右键菜单、拖拽、规则胶囊
│       ├── TagPalette.java         # [NEW] 一/二/三级标签面板（从 QuickTagDialog 抽出，两处复用）
│       ├── FolderTagDialog.java    # [NEW] 文件夹批量打标：范围、标签、是否记住规则、二次确认
│       ├── FolderRuleManager.java  # [NEW] 文件夹标签规则列表（查看状态、删除）
│       ├── TagDrop.java            # [NEW] DataFlavor、TagDropPayload、TransferHandler 工厂、flavor 校验
│       ├── MainFrame.java          # [MODIFY] selectVideo 分支、applyCollectionTags、applyFolderRules、导出/导入入口、扫描后规则失效检测、moveVideo 钩子
│       ├── QuickTagDialog.java     # [MODIFY] 复用 TagPalette；新增 open(app,start,queue,subtitle) 重载
│       ├── ManageDialogs.java      # [MODIFY] 设置页加入导出/导入、文件夹规则管理入口
│       └── UiKit.java              # [MODIFY] NavItem 支持放置回调与 dropHover 高亮；新增 chooseDataFile
├── dev/
│   ├── TransferTest.java           # [NEW] 合并/替换/标签映射/库识别/大类合并/统计
│   ├── TagApplyTest.java           # [NEW] 批量打标、规则自动套用、跨目录移动、过期跳过、大类打标 L1/L2 覆盖与 L3 并集
│   └── Shot6.java                  # [NEW] 文件页打标模式/方向键/拖拽高亮/磁贴规则标签截图自检
├── run.bat                         # [MODIFY] 存在 dist\VideoTag\data 时以 -Dvideotag.data 复用之
├── build-exe.bat                   # [MODIFY] 首装导入按最后修改时间选择；提示来源
└── README.md                       # [MODIFY] 打标模式、文件夹规则（含可行性/限制）、拖拽打标、数据统一与换机同步步骤
```

## 关键接口

```java
// ui/TagDrop.java
public static final DataFlavor FLAVOR;
public static TransferHandler source(Supplier<TagDropPayload> supplier);
public static boolean isTagDrop(TransferSupport support);

// store/LibrarySync.java（新增重载，旧签名保持）
public static int[] apply(AppData data, Library lib, File root, List<File> files,
                          BiPredicate<Library, VideoItem> fileMissing,
                          BiConsumer<VideoItem, String> onAddedOrMovedAcrossDir);

// model/FolderTagRule.java
public class FolderTagRule {
    public String id, libId, dir, l1, l2;
    public List<String> l3 = new ArrayList<>();
    public boolean includeSubfolders, expired;
    public long createdAt;
}
```

## 验收

1. 编译与回归：`javac` 全量通过；`Main --selftest`、`dev/SyncTest`、`dev/SyncUiTest` 全部通过。
2. 单测：`TransferTest`（同名标签不同 id、同 marker 库、同 (lib,rel) 记录 L1 冲突、L3 并集、同名大类合并、统计数字；replace 保留 settings）；`TagApplyTest`（批量补丁、规则命中/子目录/过期跳过、跨目录移动触发、大类打标覆盖 L1/L2 且保留其他 L3）。
3. 交互（`dev/Shot6` 截图）：点击文件页卡片立即高亮；打标模式下点标签生效、方向键切换、Enter 下一个；批量打标对话框与结果；磁贴显示规则胶囊；拖动视频/文件夹到侧栏大类时高亮、放开后统计提示。
4. 数据：把 `out\data` 合并进 `dist\data` 后，run.bat 与 exe 显示同一批库/标签/大类；导出文件到新数据目录导入后完全一致；重建 `dist\VideoTag\VideoTag.exe` 并启动核对。