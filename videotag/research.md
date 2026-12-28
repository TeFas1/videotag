# VideoTag 调研文档（research.md）

| 项 | 内容 |
| --- | --- |
| 项目 | VideoTag · 视频标签管理器（Java 21 + Swing，零第三方依赖） |
| 文档版本 | v1.0（最终版） |
| 日期 | 2026-11-23 |
| 本轮范围 | ① 最大化状态进入文件夹时"文件夹显示不全"；② 每排数量与分辨率不匹配；③ 背景图选择不便利 |
| 关联文档 | `proposal.md`（方案）、`plan.md`（计划）、`test.md`（测试） |

---

## 1. 背景与目标

VideoTag 是一个面向"视频放在移动硬盘、经常拔插"场景的本地视频标签工具：

- **数据形态**：`AppData`（`model/AppData.java`）= 媒体库 `Library` + 分级标签 `Tag` + 视频记录 `VideoItem` + 浏览大类 `CollectionDef` + 文件夹标签规则 `FolderTagRule` + `Settings`。
- **记录定位**：每条 `VideoItem` 用 `libId + rel`（相对媒体库根的路径）定位，与盘符无关；`LibraryService`/`VolumeUtil` 负责换盘符找回。
- **界面**：无边框深色窗口，自绘组件（`Theme`、`UiKit`、`Icons`）；`MainFrame` 承载侧栏导航（`UiKit.NavItem`）、网格页（`gridHost`/`gridScroll`）、文件夹浏览页（`FileBrowserPanel`）、详情面板（`Inspector`）、状态栏。
- **持久化**：`store/Store` 原子写 `catalog.json` + `catalog.json.bak`；>1500 条自动紧凑 JSON。

本轮不是新增业务功能，而是**解决三个直接影响日常使用的体验缺陷**，并顺带把"浏览密度"变成可配置项。

---

## 2. 问题调研（用户反馈的现象与复现条件）

### 2.1 缺陷 A：最大化状态下进入某个文件夹，文件夹显示不全

| 观察 | 结论 |
| --- | --- |
| 最大化后进入 `100-作者分区`：磁贴排成 4 列，**最右一列被右侧详情栏边缘裁掉** | 内容宽度大于可见宽度 |
| 同一目录用窗口模式打开：3 列，完整 | 小窗下不会触发 |
| 先窗口模式，再切最大化：正常 | 时序相关，说明是"宽度缓存过期" |
| `示例演示视频/CCC-D`（28 个子文件夹）最大化下却正常 | 同为宽屏却不复现，进一步说明与具体目录无关，而是布局计算的时序差异 |

**关键判断**：不是文件扫描/数据问题（数量、排序都对），而是**排版宽度**问题——换行容器按"更大的旧宽度"算出了列数，外层被裁剪。

### 2.2 缺陷 B：每排数量与显示器/缩放不匹配

- 用户笔电默认分辨率与缩放下：窗口模式一排 3 个、最大化一排 4 个；期望窗口 4 个、最大化 5 个。
- 现有实现里卡片宽度是**固定像素**：`Settings.cardWidth`（默认 206），网格页 `clamp(170,300)`、文件夹页 `clamp(160,272)`。
- 固定卡宽 + 可用宽度变化 ⇒ 每排数量只能"被动随宽度浮动"，用户无法按自己的显示器设定，也无法在不同 DPI 下保持一致观感。

### 2.3 缺陷 C：背景图选择不便利

- 现用 `javax.swing.JFileChooser`（`UiKit.chooseImage`），靠 `styleNativeDialog` 递归改深色。
- 问题：
  1. **无缩略图**：只能凭文件名挑图，背景图这类"看图选图"的场景几乎不可用；
  2. Windows L&F 下按钮/下拉框仍易出现浅底浅字，观感割裂；
  3. 需要自己找目录、输入文件名，与"选一张好看的背景"这一轻量意图不匹配。
- 用户期望参考网易云音乐的"封面墙"式选择：大缩略图网格 + 右侧预览，点选即用。

---

## 3. 现状代码调研

### 3.1 渲染链路

```
MainFrame
├─ gridCard（网格页）
│   ├─ toolbar()
│   └─ ClipHost（硬裁剪，防止卡片画到工具条上）
│       └─ JScrollPane(gridScroll)
│           └─ ScrollColumn gridHost（BoxLayout.Y_AXIS，getScrollableTracksViewportWidth = true）
│               └─ WrapPanel（hgap=14）→ VideoCard(width=固定值)
└─ filePage（FileBrowserPanel，文件夹浏览页）
    ├─ 顶栏 bar（面包屑 + 按钮）
    ├─ ClipHost → JScrollPane → ScrollColumn body（BoxLayout.Y_AXIS）
    │     └─ WrapPanel（hgap=16）→ FolderTile / VideoCard（width=固定值）
    └─ 打标栏 tagBar（SOUTH，可显隐）
```

### 3.2 缺陷 A 的根因分析

旧实现中，`WrapPanel` 使用自定义 `WrapLayout`（`UiKit.WrapLayout`）：

```java
// 旧实现（简化）
private Dimension layoutSize(Container target, boolean preferred) {
    int targetWidth = target.getWidth();                 // ← 关键：读自身旧宽度
    while (targetWidth == 0 && c.getParent() != null) {  // 自身为 0 时向上找
        c = c.getParent();
        targetWidth = c.getWidth();
    }
    ... // 按 targetWidth 计算每行能放几个
}
public void layoutContainer(Container target) {
    int maxWidth = target.getWidth() - ...;              // ← 同样用自身宽度
}
```

问题链条：

1. `WrapPanel` 是 `BoxLayout.Y_AXIS` 容器的子项，**宽度 = 其 preferredSize.width**（不是拉伸到父宽）；
2. `preferredSize` 又由 `WrapLayout.layoutSize` 用 `target.getWidth()`（**上一次布局的宽度**）算出；
3. 宽屏（最大化）时首次布局算出"能放 4 列"，得到较宽的 preferred width 与较大的高度；
4. 窗口变窄 / 页面在新尺寸下重建时，只要没有"先让自身变窄"的事件，`preferredSize` 就仍然是那个偏大的值 ⇒ 列数按偏大宽度算 ⇒ 最右一列落在 `ClipHost` 之外被裁掉。

`BoxLayout` 只在容器被 `invalidate/validate` 时重新询问 preferred size，而"面板宽度变化"这件事在 `CardLayout` 切换页面 + 视图重建的组合里并不保证按正确顺序发生（这也解释了"先窗口再全屏正常"、"某些目录正常"的时序差异）。

**结论**：`WrapLayout` 以"自身宽度"为输入、又用自身宽度决定 preferred width，构成自引用；修复方向是**让首选宽度由父容器可用宽度决定，且两者用同一个数计算高度**。

### 3.3 缺陷 B 的根因分析

- `refreshGrid()` 与 `FileBrowserPanel.refresh()` 都用常量卡宽：
  - 网格页：`Math.max(170, Math.min(300, data.settings.cardWidth))`
  - 文件夹页：`Math.max(160, Math.min(272, data.settings.cardWidth))`
- 每排数量 = `floor(可用宽度 / (卡宽 + 间距))`，完全由像素决定，与"我想一排看几个"无关；
- `Settings.cardWidth` 也没有 UI 可调（历史遗留字段），用户无法修正。

**结论**：把"每排数量"提升为一等配置项，卡片宽度由 `可用宽度 / 列数` 反算，并保留合理夹取区间。

### 3.4 缺陷 C 的现状与可复用资产

| 资产 | 说明 | 可否复用 |
| --- | --- | --- |
| `UiKit.DarkDialog` | 无边框深色弹窗，含标题栏、`body()`、`buttons()` | 复用 |
| `UiKit.WrapPanel` | 自动换行容器 | 修复后复用 |
| `UiKit.clipHost` / `UiKit.scroll` / `middleDragScroll` | 硬裁剪滚动区、滚轮/中键拖动 | 复用 |
| `FolderChooser` | 已实现的自绘深色**目录**选择器（盘符、路径输入、双击进入、上一级） | 交互模式可参考，但只选目录 |
| `Thumbs` | 视频缩略图（ffmpeg / 同名封面） | 不适用（图片解码走 ImageIO） |
| `UiKit.styleNativeDialog` | 给 JFileChooser 递归上深色 | 降级为兜底（仍用于数据文件导入） |

---

## 4. 方案调研与技术选型

### 4.1 换行布局：如何让宽度不再"自引用"

| 方案 | 做法 | 优点 | 缺点 | 结论 |
| --- | --- | --- | --- | --- |
| A1 修正 `WrapLayout`（缓存 + 监听 resize） | 在 `WrapPanel` 上监听自身 resize，强制 `revalidate()` | 改动小 | 治标：宽度仍可能没被正确设置（BoxLayout 用 preferred 定宽），循环依赖仍在 | 否 |
| A2 **自测量容器**（无 LayoutManager） | `WrapPanel` 自己实现 `doLayout()`，用 `getWidth()` 排布；`getPreferredSize()` 返回 `min(自然宽, 父宽)` 并用同一宽度算高 | 语义清晰、无循环依赖、任何时序都自洽 | 需自行处理 `getMinimum/MaximumSize` | **采用** |
| A3 改用 `GridLayout` / `GridBagLayout` + 列数 | 固定列数网格 | 列数精确 | 高度需按行数动态、无法自然换行、与现有 WrapPanel 调用点不兼容 | 否 |
| A4 引入 JavaFX / 第三方布局库 | — | — | 违背"零依赖"与现有深色自绘体系 | 否 |

**选择 A2**：`WrapPanel` 首选宽度 = `min(内容自然宽度, 父容器可用宽度)`，高度按同一宽度计算；`doLayout()` 只用 `getWidth()`。这样"宽度 → 列数 → 高度"始终一致，不存在旧值。

### 4.2 每排数量：如何定义"窗口 / 最大化"

| 方案 | 做法 | 评价 |
| --- | --- | --- |
| B1 继续用固定卡宽，只加滑杆 | 用户拖宽度 | 仍需反复试，换 DPI 又得重调 | 否 |
| B2 每排数量（窗口 / 最大化各一套）+ 反算卡宽 | 用户说"我要一排 4 个" | 直觉、与 DPI 无关、实现简单 | **采用** |
| B3 响应式断点（<1200 三列、<1600 四列…） | 硬编码断点 | 不同笔记本/缩放差异大，不可控 | 否 |

**选择 B2**：`Settings.gridColsWindow`（默认 4）/ `gridColsMax`（默认 5），卡宽 = `(可用宽度 - 间距) / 列数`，夹取 120–520 px；"最大化"沿用现有 `MainFrame.maximized` 标志（自绘标题栏的最大化/还原）。

### 4.3 图片选择器：如何做到"看图选图"

| 方案 | 做法 | 优点 | 缺点 | 结论 |
| --- | --- | --- | --- | --- |
| C1 继续 JFileChooser，加 accessory 预览 | 右侧挂预览面板 | 复用系统导航 | 缩略图列表仍是小图标；深色改造脆弱；不同 L&F 表现不一 | 否 |
| C2 调用系统"打开"对话框（Shell） | `Desktop.open` / PowerShell | 有缩略图 | 不可控、阻塞、返回值难拿、跨语言 | 否 |
| C3 **自绘深色缩略图墙** | `UiKit.WrapPanel` + 自绘磁贴 + 右侧大图预览 + 路径/快捷入口 | 观感统一、可预览、可双击进入、可键盘操作 | 需自行实现目录遍历与异步解码 | **采用** |

**选择 C3**，与既有 `FolderChooser` 的交互习惯保持一致（路径输入回车、上一级、双击进入），降低学习成本。

### 4.4 图片缩略图解码：性能与内存

| 方案 | 评价 |
| --- | --- |
| D1 `ImageIO.read(file)` 全量解码 | 目录里几十张 4K 图会瞬间吃掉数百 MB，EDT 卡死 | 否 |
| D2 `ImageReadParam.setSourceSubsampling` 按需下采样 | 只解码到 ~320px，内存与耗时都可控 | **采用** |
| D3 落盘缩略图缓存 | 更快，但要管理缓存目录与失效 | 本期不需要（会话内内存缓存足够） |
| D4 交给 ffmpeg | 图片不是视频，无必要 | 否 |

**选择 D2**：`ImageChooser.load(File, max)` 用 `ImageReader` + `setSourceSubsampling` 取整比例下采样；缩略图 320px、预览 560px；`ConcurrentHashMap` 会话内缓存（>400 条清空）；解码在固定 2 线程 daemon 池上执行，完成后 `SwingUtilities.invokeLater` 回 EDT 刷新。

---

## 5. 约束与风险调研

| 约束 / 风险 | 调研结论 | 应对 |
| --- | --- | --- |
| DPI 缩放（125% / 150%） | Swing 逻辑像素与设备像素分离，`getWidth()` 已是逻辑像素，公式天然适配 | 用"每排数量"而非像素 |
| 无边框自绘窗口的最大化 | 走 `GraphicsEnvironment.getMaximumWindowBounds()`（避开任务栏），非 `setExtendedState(MAXIMIZED_BOTH)` | 以 `MainFrame.maximized` 为唯一判据，`toggleMax()` 后主动重排 |
| 滚动位置 | 重建卡片会跳回顶部 | 缩放时**只改尺寸不重建**（`setCardWidth`），保持选中态/滚动/缩略图 |
| 旧数据兼容 | `catalog.json` 可能没有新字段 | 读取按 key 取值 + 默认值（`gridColsWindow=4`、`gridColsMax=5`），缺失即默认 |
| 磁盘文件安全 | 选图是纯读取 | 只在用户确认后**复制**到数据目录 `background.*`，不移动/删除原图 |
| 大目录 | 图片文件夹可能上千项 | 缩略图异步 + 下采样 + 缓存；目录项不预加载 |
| exe 打包 | `jpackage` 应用镜像，数据目录 `dist\VideoTag\data` | 重建时备份/恢复数据（`build-exe.bat` 既有逻辑） |

---

## 6. 结论

1. "文件夹显示不全"是**布局自引用**导致的宽度过期，应以"自测量容器"从根上修掉，而不是加 `revalidate` 打补丁。
2. "每排几个"应当成为**用户可配置项**（窗口 / 最大化两套），卡片宽度由可用宽度反算，才能跨 DPI、跨显示器稳定。
3. 背景图选择应当**自绘缩略图墙**（看图选图），并复用现有 `WrapPanel` / `DarkDialog` / `ClipHost`，零新增依赖。
4. 三项改动都必须满足既有硬约束：不重建组件即完成重排、旧数据可直接加载、不触碰磁盘上的原图、深色风格统一。
