# AGENTS.md · 界面层（src/videotag/ui）

本文件约束 `D:\project\videotag\src\videotag\ui\` 下的代码。上级规则见 `..\AGENTS.md`，项目总则见 `..\..\..\AGENTS.md`。

## 类职责

| 文件 | 职责 |
| --- | --- |
| `MainFrame.java` | 主窗口：侧栏（媒体库 / 浏览大类 / 一级标签 / 文件夹浏览）、顶部搜索与工具条、卡片区与详情联动 |
| `Theme.java` | 深色主题配色、字体、圆角等设计常量 |
| `UiKit.java` | 通用控件工厂与绘制工具（按钮、标签、富文本提示等） |
| `BackgroundPanel.java` | 自绘背景与暗色遮罩（支持用户自定义背景图与遮罩强度） |
| `VideoCard.java` | 视频卡片：缩略图、标题、标签胶囊、收藏与离线标记 |
| `Inspector.java` | 右侧详情栏：改一级/二级/三级标签、备注、收藏 |
| `FileBrowserPanel.java` | 文件夹浏览页：面包屑、文件夹磁贴与视频卡片、方向键焦点、页内打标模式与标签栏 |
| `TagPalette.java` | 一级 / 二级 / 三级标签面板与「+ 新建」，点选即打标 |
| `FolderPopup.java` | 顶部「文件夹：…」子文件夹下拉列表（限高、滚轮、中键拖动、悬停展开下一级） |
| `FolderTile.java` | 文件夹磁贴，底部显示文件夹标签规则胶囊 |
| `FolderTagDialog.java` | 「给此文件夹打标…」对话框与「记住这个文件夹的标签」规则设置 |
| `ManageDialogs.java` | 设置类弹窗：大类管理、文件夹标签规则查看/删除、媒体库管理等 |
| `TagManagePanel.java` | 设置 → 标签管理的集中增删改面板 |
| `TagDrag.java` | 应用内拖拽打标：拖动视频卡片/文件夹磁贴到大类，悬停高亮 |
| `FolderChooser.java` | 自绘深色目录选择器（盘符入口、路径输入、单击选中、双击进入、上一级） |
| `ImageChooser.java` | 自绘深色图片选择器（缩略图墙 + 大图预览） |
| `QuickTagDialog.java` | 快速打标/批量操作相关弹窗 |
| `Icons.java` | 矢量图标绘制 |

> 本目录共 18 个类，与上表一一对应；新增或删除界面类时同步更新本表。

## 约定

1. **主题统一**：颜色、字体、圆角、间距从 `Theme` / `UiKit` 取，不在业务代码里硬编码色值。
2. **自绘选择器**：目录选择用 `FolderChooser`，图片选择用 `ImageChooser`，不要改回 `JFileChooser` 或系统文件对话框。
3. **线程规则**：Swing 组件只在 EDT 创建和修改；扫描、抽帧、保存等耗时操作放到后台线程，完成后回到 EDT 更新界面。
4. **布局自适应**：卡片宽度按可用宽度与「每排数量」计算，窗口缩放/最大化/换显示器不出现列被裁或文字截断。
5. **提示文本**：窄栏中的说明文字用可自动换行的富文本（`UiKit` 的 HTML 标签），不要用会被截断的单行 `JLabel`。
6. **二次确认**：批量覆盖已有一级/二级标签、删除标签/大类/媒体库、重命名或移动视频文件前必须弹确认框并写明影响数量。
7. **拖拽边界**：只接受应用内部拖拽数据类型；从资源管理器拖入的文件不会被当作打标，也不能误吞文件。
8. **危险入口**：界面不提供「删除视频文件」的入口；「从库中移除记录」只删记录不动文件。
9. **文案**：中文界面文案，与 README 术语一致（媒体库、浏览大类、一级/二级/三级标签、打标模式、文件夹标签规则）。
10. **快捷键一致**：打标模式 `← / ↑ 上一个`、`→ / ↓ 跳过`、`Enter 完成并下一个`、`Esc 关闭`，页面内打标与打标大窗口保持一致。
11. **外部进程安全**：`MainFrame.showInExplorer` 必须先用 `isSafeExplorerPath` 拒绝空值、双引号与控制字符，再以参数列表型 `ProcessBuilder("explorer.exe", "/select,\"" + path + "\"")` 调用；禁止拼接未经校验的路径。

## 改动后必须验证

- 界面自动化自检（需图形环境，在 `D:\project\videotag` 下，命令细节见 `..\..\..\dev\AGENTS.md`）：

```powershell
java "-Dfile.encoding=UTF-8" -cp "out;outdev" Shot6
```

- 判据：控制台逐项输出 `[ OK ]`，无 `[FAIL]`（`Shot6` 失败时统计并 `exit(1)`）；检查项目根生成的 `s6-*.png` 截图（打标模式、选中、打标完成、下一张、方向键、规则胶囊、拖拽高亮/完成）无截断、无遮挡、无白屏。
- 涉及打标语义时同时运行 `TagApplyTest`（见 `..\..\..\dev\AGENTS.md`）。
- 路径校验纯函数：`python -m pytest tests/test_java_unit_suite.py -q` 或 JUnit 套件中的 `ExplorerPathTest`（覆盖空值/引号/控制字符拒绝与正常路径放行）。
