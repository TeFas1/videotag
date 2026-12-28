---
name: videotag-round3-fixes
overview: 修复 VideoTag 第三轮遗留问题：14/15 缩略图侵入顶部按钮条、16 刷新后移动/删除不同步（含启动自动同步）、11 文件夹下拉的“全部视频”改为当前文件夹范围；新增侧栏媒体库/大类/一级标签右键重命名与删除（二次确认）；取消默认“作者”大类；最后重新编译并打包 dist\VideoTag\VideoTag.exe 且保留现有标签数据。
todos:
  - id: fix-card-clip
    content: 新增 UiKit.ClipHost 包裹滚动区，VideoCard 按实际尺寸裁剪，工具条改不透明并加分隔线
    status: pending
  - id: fix-sync-refresh
    content: 增强 LibrarySync 指纹匹配，rescanAll 改为扫描全部在线库并汇总，清理失效选中与文件夹筛选
    status: pending
  - id: startup-autosync
    content: 新增 autoSyncOnStart 设置与启动静默同步，设置页加入开关并同步 Store 读写
    status: pending
    dependencies:
      - fix-sync-refresh
  - id: folder-popup-scope
    content: FolderPopup 顶部行改为当前文件夹（含子文件夹）范围与计数，保留限高与中键滚动
    status: pending
  - id: sidebar-context-menu
    content: 为媒体库、大类、一级标签加右键重命名/删除菜单，删除二次确认并复用 deleteTagFlow
    status: pending
  - id: drop-default-collection
    content: 取消默认作者大类，清理旧数据未改动的默认项，大类管理允许删除全部大类
    status: pending
  - id: verify-and-package
    content: 编译跑自检与截图验收，打包 dist\VideoTag\VideoTag.exe 并安全导入现有标签数据
    status: pending
    dependencies:
      - fix-card-clip
      - fix-sync-refresh
      - startup-autosync
      - folder-popup-scope
      - sidebar-context-menu
      - drop-default-collection
---

## 用户需求

本次围绕 VideoTag（Java + Swing 的 Windows 视频标签管理器）修复第三轮遗留问题，并补齐侧栏管理能力：

### 1. 修复缩略图侵入顶部按钮条（第 14/15 条）

向上滚动、或鼠标悬停在顶部按钮条下方被遮住的卡片上时，缩略图不得再出现在按钮条区域；按钮条与滚动区必须有清晰的视觉边界。

### 2. 修复刷新后移动/删除不同步（第 16 条）

- 在外部移动或删除视频后，点「刷新」应自动清理已删除文件的记录，并把移动后的视频更新到新文件夹位置，原有标签、备注、收藏全部保留。
- 打开软件时也自动做一次同步，不必手动刷新即可看到最新文件位置；硬盘不在时不清理任何记录。
- 支持改名、跨文件夹、跨媒体库的移动识别；文件名相同或大小相同的场景不能误删标签。

### 3. 文件夹下拉列表改为“当前文件夹”范围（第 11 条）

「文件夹：全部」弹层里，每一级列表顶部那一行不再固定为整库的“显示全部视频”，而是“当前文件夹（含子文件夹）的全部视频”；点击后只筛选该文件夹范围，计数同步变化。保留原有能力：只列直接子文件夹、限高、滚轮与鼠标中键滚动、悬停才展开下一级。

### 4. 侧栏右键快捷操作

左侧快捷栏的「媒体库」「浏览大类」「一级标签」支持右键菜单：

- 媒体库：重命名、刷新这个库、重新定位目录、移除（二次确认）。
- 大类：重命名、编辑筛选条件、删除（二次确认，仅删浏览入口，不动视频与标签）。
- 一级标签：重命名、删除（二次确认，提示受影响视频数，并从视频与大类条件中解除引用）。
- 右键不得同时触发左键导航。

### 5. 取消默认「作者」大类

新数据不再自动创建「作者」大类；旧数据中未被用户改动过的默认「作者」大类自动清理，用户自己创建或改过的大类保留；所有大类均可正常删除。

### 6. 交付可双击的 exe（第 17 条）

生成 `dist\VideoTag\VideoTag.exe`（自带运行环境），可发送到桌面快捷方式；打包与首次运行都不能丢失现有标签与媒体库数据，另一份数据留备份。

### 7. 视觉与约束

保持现有深色简洁风格与既有组件体系；不修改、不移动、不删除磁盘上的视频文件；只写 `catalog.json`（含 `.bak`）；中文输入正常。

## 技术栈

沿用现有技术栈，不引入任何第三方依赖：

- 语言与运行时：Java 21（javac/java 21.0.3 已在 PATH）
- UI：Swing 自绘组件（`UiKit`、`Theme`、`Icons`），无边框深色窗口
- 持久化：`store/Store.java` 自写 JSON（原子写 + `catalog.json.bak`）
- 扫描与同步：`Scanner`（只读递归）+ `LibrarySync`（记录对齐）+ `LibraryService`/`VolumeUtil`（卷序列号与 `.videotag.id` 标记找回库）
- 打包：JDK 自带 `jpackage`（`C:\Program Files\Java\jdk-21\bin\jpackage.exe`），脚本 `build-exe.bat`
- 自检：`dev/Shot4.java`（Robot 截图）、`dev/SyncTest.java`（同步单测）、`Main --selftest`

## 实现方案

### A. 14/15 缩略图越界（三层防护）

现状：`MainFrame.buildCenter()` 中 `gridCard` 为 `toolbar`(NORTH) + `gridWrap`(CENTER)，`gridWrap` 内是 `gridScroll`；`UiKit.scroll()` 已使用 `ClipViewport` 裁剪，`VideoCard.paintComponent` 也有 `clipRect`，但 `VideoCard` 用的是构造期固定的 `w/h` 字段，工具条是半透明渐隐，异常重绘时仍会显影。

改动：

1. `UiKit` 新增 `ClipHost`：`JPanel(BorderLayout)`，`setOpaque(false)`，覆写 `paintChildren` 先 `g.clipRect(0,0,getWidth(),getHeight())` 再 `super.paintChildren(g)`；`MainFrame` 用 `ClipHost` 包裹 `gridScroll`，`FileBrowserPanel` 用同一组件包裹其滚动区（写操作级硬裁剪，任何子组件都不可能画到宿主范围外）。
2. `VideoCard`：`clipRect` 改用 `getWidth()/getHeight()`；海报裁剪改为与已有裁剪求交（`g.clip(shape)` 而非覆盖），异步缩略图回调只 `repaint(poster 区域)`，避免整卡重绘外溢。
3. 工具条与文件夹浏览页顶栏改为不透底绘制（实心 `Theme.mix(SURFACE, BG, 0.35f)` 底 + 极轻渐变 + 1px 底部分隔线，`setOpaque(true)`），彻底消除“透出下层内容”的观感。

### B. 16 刷新同步（启动自动同步 + 全库刷新 + 指纹增强）

- `MainFrame.rescanAll()` 改为扫描**全部在线媒体库**：一个 `SwingWorker` 顺序 `Scanner.scan`，EDT 中逐个 `LibrarySync.apply`，汇总「新增 / 移动改名 / 清除」，完成后统一 `commit` + `rebuildSidebar` + `refreshGrid` + `filePage.refresh` + `updateStatus`，只弹一次汇总；离线库完全跳过（不清理记录）。
- 新增 `MainFrame.syncOnStartup()`：窗口显示后 `SwingUtilities.invokeLater` 触发静默同步（不弹模态框），状态栏显示“正在同步…”，有变化再提示一行；`MainFrame` 构造末尾只保留 `refreshAll()`，不在构造函数里阻塞。
- `Settings` 新增 `autoSyncOnStart`（默认 true），`Store` 读写 `autoSyncOnStart`；`ManageDialogs.showSettings` 增加“启动时自动同步媒体库（推荐）”开关。
- `LibrarySync` 指纹分级（每级都要求“唯一”，避免误配）：

1. 相对路径直接命中（刷新 size/mtime）；
2. 文件名 + 字节大小；
3. 大小 + 修改时间（改名场景）；
4. 文件名唯一（大小变化但同名仅一条）；
5. 字节大小唯一（大小相同仅一条）。
跨库认领同样走该分级；保留 `files.isEmpty()` 保护（读不到目录绝不删记录）。构建 `Map` 索引（`name|size`、`size|mtime`、`size`），把原 `findMoved` 的嵌套遍历降为近似 O(n+m)，避免大库（近千条以上）刷新卡顿。

- 同步后收尾：若 `folderFilter` 指向的目录已无视频则重置为 null 并更新按钮；若 `selected` 已被清除则清空 Inspector；若 `navKey` 是 `col:` 且大类已被删除则回退 `all`。

### C. 11 文件夹下拉的顶部行语义

`FolderPopup.buildWindow(level, dir)` 的顶部行改为按层级区分：

- `dir` 为空（库根）：文案“显示全部视频”，数量 `app.scopeVideoCount()`，点击 `applyFolderFilter(null)`，选中态 `folderFilter == null`。
- `dir` 非空：文案“此文件夹全部视频（含子文件夹）”，数量 `app.folderVideoCount(dir)`，点击 `applyFolderFilter(dir)`，选中态 `dir.equals(app.folderFilter())`，tooltip 显示相对路径。
其余保持：只列直接子文件夹、`MAX_HEIGHT=320`、滚轮 + `UiKit.middleDragScroll`、200ms 悬停才展开下一级。

### D. 侧栏右键菜单

- `UiKit.NavItem` 增加右键支持：新增 `onContextMenu(BiConsumer) `（或等价的 `setContextHandler`），在 `mousePressed`/`mouseReleased` 判断 `isPopupTrigger()` 后回调并 `return`；同时把现有 `mouseClicked` 限制为 `BUTTON1`，修正“右键也会导航”的问题。
- `MainFrame` 把 `navItem` 拆成 `libNavItem` / `collectionNavItem` / `l1NavItem` 三种，用 `UiKit.styleMenu` + `UiKit.menuItem` 构建菜单：
- 媒体库：重命名…、刷新这个媒体库、重新定位目录…、移除媒体库…（复用 `removeLibrary`，已二次确认）。
- 大类：重命名…、编辑筛选条件…（复用 `ManageDialogs.showCollectionEditor`）、删除大类…（`UiKit.confirm` 二次确认，`collections.remove` + 若正在浏览则回退 `all`）。
- 一级标签：重命名…、删除标签…（`UiKit.confirm` 带受影响视频数，清空 `VideoItem.l1`、从 `l2/l3` 与 `CollectionDef.tagIds` 解除引用后 `removeTag`，若正在浏览则回退 `all`）。
- 重命名统一用 `UiKit.prompt`（系统标题栏弹窗，中文输入法可靠），校验空值与本级重名；成功后 `commit()` + `rebuildSidebar()` / `refreshAll()` + `updateStatus()`。
- 把一级标签删除逻辑从 `TagManagePanel` 私有方法上提为 `MainFrame.deleteTagFlow(Tag)`，`TagManagePanel` 改为调用同一实现，保证菜单与标签管理页行为一致（DRY）。

### E. 取消默认「作者」大类

- `AppData.ensureDefaults()` 删除 `collections.isEmpty()` 时创建 `作者`（`builtin=true`、`groupBy=L2`）的整段逻辑。
- 迁移清理：仅在“确实未被改动”时移除，即 `c.builtin && (tagIds 为空) && ("L2".equals(groupBy) 或空)`；用户改过名字、加了标签条件的大类保留。
- `ManageDialogs.showCollectionManager` 去掉 `builtin` 的“（默认）”标记与删除按钮禁用逻辑，所有大类都可删除；`CollectionDef.builtin` 字段保留以兼容旧 JSON。
- `MainFrame.validNav()` 已能把失效的 `col:` 导航回退到 `all`，无需改动。

### F. exe 打包与数据保护

- 修改 `build-exe.bat` 首次导入策略：若 `dist\VideoTag\data` 不存在，则在 `%APPDATA%\VideoTag\catalog.json`（当前 887 条、媒体库 `chong`）与 `out\data\catalog.json`（演示库 6 条）中选视频数更多的一份导入，另一份复制为 `catalog.imported-backup.json`；同时复制 `.bak`。已有 `dist\VideoTag\data` 时保持“备份 → 打包 → 恢复”原逻辑，绝不覆盖现有标签。
- 执行 `build-exe.bat` 生成 `dist\VideoTag\VideoTag.exe`（`--type app-image`，自带精简 JRE）；数据目录 `dist\VideoTag\data`，整个 `dist\VideoTag` 可整体复制。
- exe 图标沿用已存在的 `app.ico`（黑底白 V，`--icon app.ico`）。

## 实现注意

- 所有 I/O（扫描、卷序列号查询）必须在 `SwingWorker` 后台线程，EDT 只做数据合并与 UI 刷新；自动同步不得阻塞启动。
- `LibrarySync` 的“唯一匹配”必须严格：候选数大于 1 时不做猜测（防止把不同视频的标签串到一起）；`files.isEmpty()` 时直接返回零变更。
- 同步只在“库在线且扫描到文件”时删除失效记录；离线库一律跳过，保护“硬盘拔掉标签不丢”的核心承诺。
- 新增菜单后 `rebuildSidebar()` 会重建组件，右键菜单必须在重建后仍绑定（在 `rebuildSidebar` 内构造时绑定，而非缓存在字段上）。
- 不改动 `Store` 的原子写与 `.bak` 机制；`autoSyncOnStart` 写入缺失时按默认 true 处理，保证老 JSON 兼容。
- 工具条改不透明后需检查与 `BackgroundPanel` 自定义背景图的观感，保持“深色、简洁、按钮清晰”。

## 目录结构

```text
videotag/
├── src/videotag/
│   ├── model/
│   │   ├── AppData.java            # [MODIFY] 去掉默认“作者”大类创建；加载时清理未改动的 builtin 默认项
│   │   └── Settings.java           # [MODIFY] 新增 autoSyncOnStart（默认 true）
│   ├── store/
│   │   ├── LibrarySync.java        # [MODIFY] 指纹分级匹配（name+size / size+mtime / 唯一 name / 唯一 size），Map 索引 O(n+m)，跨库认领复用
│   │   └── Store.java              # [MODIFY] 读写 autoSyncOnStart，保持原子写与 .bak
│   └── ui/
│       ├── UiKit.java              # [MODIFY] 新增 ClipHost（paintChildren 硬裁剪）；NavItem 右键回调；左键限定 BUTTON1
│       ├── MainFrame.java          # [MODIFY] ClipHost 包裹 gridScroll；rescanAll 扫描全部在线库并汇总；syncOnStartup 静默同步；同步后重置 folderFilter/selected；侧栏三类右键菜单与重命名/删除流程；deleteTagFlow
│       ├── VideoCard.java          # [MODIFY] 用 getWidth/getHeight 裁剪；海报裁剪求交；只重绘海报区域
│       ├── FolderPopup.java        # [MODIFY] 顶部行按当前目录计算文案/数量/筛选目标
│       ├── FileBrowserPanel.java   # [MODIFY] 滚动区套 ClipHost；顶栏改不透明底
│       ├── ManageDialogs.java      # [MODIFY] 设置页新增启动自动同步开关；大类管理允许删除全部大类、去掉“（默认）”标记
│       └── TagManagePanel.java     # [MODIFY] 删除标签复用 MainFrame.deleteTagFlow，行为与右键菜单一致
├── dev/
│   └── Shot5.java                  # [NEW] 开发期截图自检：滚动/悬停边界、文件夹弹窗、侧栏右键菜单（不参与产品代码）
├── build-exe.bat                   # [MODIFY] 首次导入优选视频数更多的 catalog（APPDATA 与 out/data），另一份留备份；其余流程不变
└── README.md                       # [MODIFY] 更新默认大类说明、启动自动同步、右键管理、刷新同步语义与 exe 使用说明
```

## 验收方式

1. 编译：`javac -encoding UTF-8 -d build\classes` 全量通过，无编译错误。
2. 自检：`java -cp build\classes videotag.Main --selftest`；`dev/SyncTest` 重新编译后跑通“移动 / 改名 / 删除 / 跨库 / 空扫描不删”用例。
3. 可视化：运行 `dev/Shot5` 在“滚动到中部、回到顶部、悬停顶部边界卡片、打开文件夹弹窗、右键三类侧栏条目”条件下截图，确认缩略图不越界、弹层限高可滚动、菜单显示正确。
4. 数据：在演示库中移动/删除若干 mp4，点刷新核对汇总数字与新位置，确认标签不变；重启后再次打开确认自动同步生效。
5. 产物：`dist\VideoTag\VideoTag.exe` 可双击启动，`dist\VideoTag\data` 内含原媒体库与标签，可发送到桌面快捷方式。