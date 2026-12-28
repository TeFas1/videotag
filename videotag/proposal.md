# VideoTag 方案文档（proposal.md）

| 项 | 内容 |
| --- | --- |
| 项目 | VideoTag · 视频标签管理器 |
| 版本 | v1.0（最终版） |
| 日期 | 2026-11-23 |
| 技术栈 | Java 21 + Swing 自绘（`UiKit` / `Theme` / `Icons`），零第三方依赖；`jpackage` 打包 exe |
| 输入 | `research.md` 的调研结论 |
| 输出 | 可实施的代码改动 + 可验证的验收标准 |

---

## 1. 目标与非目标

### 1.1 目标

| 编号 | 目标 | 可验证结果 |
| --- | --- | --- |
| G1 | 修复"最大化下进入文件夹显示不全" | 任意窗口状态进入任意目录，磁贴右边界 ≤ 可视区右边界，无列被裁 |
| G2 | 每排数量可配置（窗口 / 最大化各自一套） | 默认窗口 4 个、最大化 5 个；设置页可调 2–10；改完立即生效 |
| G3 | 窗口缩放 / 最大化切换后自动重排 | 拖动窗口、最大化、还原后列数与宽度自动适配，滚动位置与选中态保持不变 |
| G4 | 背景图选择改为自绘缩略图墙 | 缩略图网格 + 大图预览 + 双击进入 + 路径/快捷入口，深色风格统一 |
| G5 | 兼容与安全 | 旧 `catalog.json` 直接可用；不改动/移动磁盘上的原图；不引入第三方依赖 |

### 1.2 非目标

- 不做视频/图片的编辑、裁剪、压缩。
- 不引入主题系统、不改侧栏布局、不改标签/大类数据结构。
- 不做缩略图落盘缓存（会话内内存缓存即可）。
- 不改变现有扫描/同步/标签语义（`TagOps` 行为不变）。

---

## 2. 总体方案

```mermaid
graph TD
    A[MainFrame.toggleMax / 窗口缩放] --> B[viewport ComponentListener]
    B --> C[120ms 防抖 Timer]
    C --> D{当前页面}
    D -->|网格页| E[MainFrame.applyCardWidths]
    D -->|文件夹页| F[FileBrowserPanel.applyWidths]
    E --> G[cardWidthFor 可用宽度, 间距]
    F --> G
    G --> H[VideoCard.setCardWidth / FolderTile.setCardWidth]
    H --> I[WrapPanel.doLayout 按自身宽度换行]
    J[设置: 每排数量 ±] --> K[MainFrame.relayoutCards] --> D
    L[UiKit.chooseImage] --> M[ImageChooser]
    M --> N[PicTile 缩略图墙 + Preview 预览]
    M --> O[ImageReader 子采样解码 / 2 线程池]
```

四条主线：

1. **布局引擎**：`UiKit.WrapPanel` 改为"自测量容器"，宽度不再自引用。
2. **密度配置**：`Settings.gridColsWindow/gridColsMax` → `MainFrame.cardWidthFor()` → 卡片/磁贴尺寸。
3. **重排链路**：视口尺寸变化 / 最大化切换 / 设置变更 → 防抖 → 只改尺寸（不重建）。
4. **选图体验**：`ImageChooser` 自绘缩略图墙，替换 `JFileChooser`。

---

## 3. 详细设计

### 3.1 自测量换行容器 `UiKit.WrapPanel`

**契约**

- 继承 `JPanel`，`setLayout(null)`，自己实现 `doLayout()`；
- 实现 `Scrollable`：`getScrollableTracksViewportWidth() = true`，高度不跟随视口；
- 首选宽度 = `min(内容自然宽度, 父容器可用宽度)`；首选高度 = 用**同一宽度**按行累加。

**核心算法**

```java
private int availableWidth() {            // 父容器（滚动视口）宽度，退化到自身宽度
    Insets in = getInsets();
    int w = getParent() != null ? getParent().getWidth() : 0;
    if (w <= 0) w = getWidth();
    int usable = w - in.left - in.right;
    return usable > 0 ? usable : 0;
}

private int naturalWidth() {              // 一行放下全部子项所需宽度
    int rowW = 0;
    for (Component m : getComponents()) {
        if (!m.isVisible()) continue;
        if (rowW > 0) rowW += hgap;
        rowW += m.getPreferredSize().width;
    }
    return rowW + hgap * 2 + insets.lr;
}

@Override public Dimension getPreferredSize() {
    int avail = availableWidth(), nat = naturalWidth();
    int w = avail > 0 ? Math.min(nat, avail) : nat;
    return new Dimension(max(1, w), heightFor(max(1, w)));   // 同一个 w 算高度
}

@Override public void doLayout() {        // 只用自身当前宽度
    int limit = contentLimit(getWidth());
    // 逐个子项：超出 limit 就换行，setBounds(x, y, pref.width, pref.height)
}
```

**性质**

- “宽度 → 列数 → 高度”在一次调用内闭合，不存在旧宽度参与计算的情况；
- 无缓存、无状态，任何布局时序下结果一致（O(n) 每次，n 为子项数，实测开销可忽略）；
- `getMinimumSize()` 用 `min(自然宽, 可用宽)` 计算，避免 `BoxLayout` 收缩时出现负值/异常换行。

**兼容性**：`WrapLayout` 类保留（不再被 `WrapPanel` 使用），不影响既有调用点（`Inspector` 标签胶囊、`QuickTagDialog`、`FolderChooser` 盘符、管理弹窗等）。

### 3.2 每排数量与卡片宽度

**配置项（`model/Settings.java`）**

| 字段 | 默认 | 范围 | 含义 |
| --- | --- | --- | --- |
| `gridColsWindow` | 4 | 2–10（`Store.clampCols` 夹取 1–12） | 窗口模式每排几个 |
| `gridColsMax` | 5 | 同上 | 最大化（全屏）模式每排几个 |
| `cardWidth` | 206 | — | 历史字段，仅当可用宽度未知时兜底 |

**宽度公式（`MainFrame.cardWidthFor(usableWidth, gap)`）**

```
cols = maximized ? gridColsMax : gridColsWindow
w    = (usableWidth - gap * (cols - 1)) / cols
w    = clamp(w, 120, 520)
```

- `usableWidth` = 滚动视口 `getExtentSize().width` − 容器 `Insets`（左 18 + 右 8）；
- 再减去 `WrapPanel` 自身左右 `hgap*2`（网格页 14×2、文件夹页 16×2），保证正好放下 `cols` 个；
- 可用宽度未知（尚未布局）时退回 `Settings.cardWidth` 夹取 170–300，避免首帧异常。

**为什么不是"每排固定像素"**：用户换显示器或改缩放后，逻辑宽度变化，固定像素会导致列数漂移；用"列数"表达意图后，宽度自动跟随。

### 3.3 重排触发链路（只改尺寸，不重建）

| 触发 | 入口 | 处理 |
| --- | --- | --- |
| 视口尺寸变化（拖窗、最大化、还原） | `gridScroll/filePage.scroll` 的 `viewport` 加 `ComponentAdapter` | `Timer(120ms).restart()` 防抖 |
| 防抖到点（网格页） | `MainFrame.applyCardWidths()` | 递归收集 `VideoCard` → `setCardWidth(target)` → `gridHost.revalidate()` |
| 防抖到点（文件夹页） | `FileBrowserPanel.applyWidths()` | 遍历 `tiles`/`cards` → `setCardWidth(target)` → `body.revalidate()` |
| 最大化/还原 | `MainFrame.toggleMax()` 末尾 `SwingUtilities.invokeLater` | `revalidate()`；`filesMode` 时 `filePage.onWindowResized()`，否则 `applyCardWidths()` |
| 设置里改每排数量 | `MainFrame.relayoutCards()` | 同上，立即重排当前页 |

**`setCardWidth` 语义（`VideoCard` / `FolderTile`）**

```java
public void setCardWidth(int width) {
    if (width == w) return;                       // 无变化直接跳过，避免抖动
    w = width;
    posterH = round((w - 16) * 9 / 16);           // VideoCard：16:9 缩略图区
    h = 8 + posterH + 10 + 18 + 6 + 22 + 6 + 22 + 8;
    setPreferredSize/Min/Max(new Dimension(w, h));
    revalidate(); repaint();                      // 只改尺寸，不重建组件
}
```

**收益**：重排不触发缩略图重取、不重置选中态、不跳动滚动条（`refreshGrid` 的滚动恢复逻辑完全不参与）。

### 3.4 文件夹页顶栏响应式

原布局把"面包屑 + 两个按钮 + 统计文字"都塞进 `BorderLayout` 的 `WEST/EAST`，窗口窄时 `WEST` 与 `EAST` 的首选宽度之和超过可用宽度 → 互相重叠（实测 1000px 窗口下按钮压住面包屑）。

**方案**：`bar` 改为两行：

```
bar (BorderLayout)
├─ NORTH: barTop (BorderLayout) = left(上一级 + 面包屑) | right(给此文件夹打标… / 打标模式)
└─ SOUTH: summary(统计文字，独立一行，11f MUTED)
```

统计文字不再与按钮争抢宽度，窄窗口也整齐。

### 3.5 图片选择器 `ui/ImageChooser`

**结构**

```
DarkDialog 940×660「选择背景图片」(BorderLayout)
├─ NORTH: 上一级 | 路径输入(回车跳转) | 刷新
│          常用位置[图片/桌面/下载/文档] + 当前路径
├─ CENTER: 左 缩略图墙(ClipHost + WrapPanel) | 右 预览列(252×176 预览 + 名称/体积/尺寸)
└─ SOUTH: 操作提示
└─ buttons: 取消 | 使用这张图片（未选中禁用）
```

**磁贴 `PicTile`（152×132）**

- 缩略图区 144×92（圆角裁剪、`UiKit.paintCover`），下方文件名（省略号）+ 类型/体积；
- 文件夹磁贴画矢量文件夹图标；`..　上一级` 用别名磁贴；
- 交互：单击选中（更新右侧预览）、双击文件夹进入 / 双击图片直接选用；悬停与选中态用 `Theme.ACCENT` 描边区分。

**缩略图管线**

```java
requestImage(file, max, onReady):
    命中 CACHE → 直接回调（EDT 上）
    否则提交 POOL(2 daemon 线程) → load(file, max) → CACHE.put → SwingUtilities.invokeLater(onReady)

load(file, max):                       // 只读、下采样
    ImageIO.createImageInputStream → ImageReader.setInput(in, true, true)
    scale = max(1, max(w/max, h/max))
    readParam.setSourceSubsampling(scale, scale, 0, 0)
    reader.read(0, readParam)
```

- 磁贴请求 320px、右侧预览请求 560px；
- 缓存 `ConcurrentHashMap<String, Image>`，超过 400 条整体清空（防长浏览爆内存）；
- 解码失败（格式不支持/损坏）静默降级为"加载中/占位"，不抛异常、不中断浏览。

**API**

```java
public static File choose(Window owner);                    // 从上次位置/系统图片目录开始
public static File choose(Window owner, File initial);      // 指定起点（图片则选中，目录则进入）
```

`UiKit.chooseImage(Window)` 改为委托 `ImageChooser.choose(owner)`，调用方（设置页）零改动。

**键盘**：`Enter` 激活当前选中项（文件夹进入 / 图片确定），`Esc` 取消；焦点在路径输入框时不拦截。

### 3.6 数据模型与兼容

| 变更 | 文件 | 兼容策略 |
| --- | --- | --- |
| 新增 `gridColsWindow` / `gridColsMax` | `model/Settings.java`、`store/Store.java` | 写入 settings 对象；读取 `Json.num(..., 默认)` 并 `clampCols(1..12)`；旧文件缺字段 → 4 / 5 |
| `cardWidth` 保留 | 同上 | 仅作可用宽度未知时的兜底（170–300 夹取），不再作为主配置 |

**不新增**任何 JSON 顶层结构，因此旧版本读到新文件也只是忽略这两个 key。

---

## 4. 接口清单

| 类 / 方法 | 类型 | 作用 |
| --- | --- | --- |
| `UiKit.WrapPanel#getPreferredSize` | 重写 | 首选宽 = `min(自然宽, 父可用宽)`，高度同宽计算 |
| `UiKit.WrapPanel#doLayout` | 重写 | 按自身宽度逐行排布子项 |
| `VideoCard#setCardWidth(int)` / `#cardWidth()` | 新增 | 动态改宽，只改尺寸 |
| `FolderTile#setCardWidth(int)` / `#cardWidth()` | 新增 | 同上 |
| `MainFrame#gridColumns()` | 新增 | 当前模式（窗口/最大化）的每排数量 |
| `MainFrame#cardWidthFor(int usable, int gap)` | 新增 | 由可用宽度反算卡宽（夹取 120–520） |
| `MainFrame#applyCardWidths()` | 新增 | 网格页重排（不重建） |
| `MainFrame#relayoutCards()` | 新增 | 设置变更后重排当前页 |
| `FileBrowserPanel#onWindowResized()` | 新增 | 文件夹页重排 |
| `ManageDialogs#colsStepper(app, maximize)` | 新增（私有） | 设置页「－ N 个 ＋」控件 |
| `ImageChooser#choose(Window)` / `#choose(Window, File)` | 新增 | 选背景图 |
| `UiKit#chooseImage(Window)` | 改实现 | 委托 `ImageChooser` |

---

## 5. 边界与异常处理

| 场景 | 预期行为 |
| --- | --- |
| 窗口窄到放不下 `cols` 个（卡宽 < 120） | 允许实际列数少于设置值，不出现横向裁剪 |
| 视口宽度为 0（首帧/页面隐藏） | 退回 `Settings.cardWidth` 或父容器宽度，绝不出现 0 宽卡片 |
| 拖拽窗口连续 resize | 120ms 防抖，最多一次重排，不闪烁 |
| 文件夹页处于打标模式时缩放 | 只改尺寸，打标栏/队列/当前视频保持不变 |
| 图片目录为空 | 缩略图墙只显示".. 上一级"，提示"0 张图片" |
| 图片解码失败（webp 缺插件、文件损坏） | 磁贴显示"加载中/占位"，右侧提示体积，不弹错误框 |
| 路径输入非法 | 底部提示"目录不存在：…"，不改变当前目录 |
| 选中目录而非图片 | "使用这张图片"禁用，避免误把目录当图片 |
| 用户取消 | 返回 `null`，设置页不做任何修改 |
| 原图安全 | 仅在确认后复制到 `data/background.<ext>`，绝不移动/删除原图 |

---

## 6. 性能考量

| 点 | 措施 | 预期 |
| --- | --- | --- |
| 布局计算 | 首选尺寸/布局各 O(n)，无缓存但 n ≤ 数百 | 单次 < 5ms，滚动时不重复 |
| 重排 | 只 `setPreferredSize` + `revalidate`，不重建组件 | 无缩略图重取、无 GC 峰值 |
| 缩略图解码 | 子采样 + 2 线程池 + 内存缓存 | 4K 图解码内存从 ~48MB/张降到 ~1MB/张 |
| 大目录 | 不预加载，磁贴可见即请求，缓存命中直接绘制 | 打开含数百图片的目录仍流畅 |

---

## 7. 验收标准

1. **布局正确性**：窗口模式与最大化各进入 20+ 子文件夹的目录，最右列右边界 ≤ 可视区右边界（截图与探针双验证）。
2. **缺陷复现路径**：最大化 → 打开文件夹浏览 → 进入子文件夹，列数完整、无裁剪（原缺陷路径）。
3. **密度可配**：默认窗口 4 / 最大化 5；设置页 ± 可改，改完当前页面立即生效，重启后保留。
4. **重排不破坏状态**：缩放/切换后选中视频、详情面板、滚动位置与打标模式状态不变。
5. **选图体验**：打开即见缩略图墙；单击出预览（完整图 + 尺寸 + 体积）；双击文件夹进入、双击图片直接返回；Esc 取消；选中后设置页背景立即生效。
6. **兼容性**：旧 `catalog.json`（无新字段）直接加载为 4 / 5；`--selftest`、`SyncTest`、`SyncUiTest`、`TransferTest`、`TagApplyTest` 全通过。
7. **零依赖**：`javac` 全量编译通过，未新增任何第三方 jar。
