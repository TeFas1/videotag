# VideoTag 计划文档（plan.md）

| 项 | 内容 |
| --- | --- |
| 项目 | VideoTag · 视频标签管理器 |
| 版本 | v1.0（最终版） |
| 日期 | 2026-11-23 |
| 目标 | 按 `proposal.md` 交付：布局修复、每排数量配置、图片选择器重做 |
| 结论 | 全部任务已完成并通过验收（详见 `test.md`） |

---

## 1. 范围与里程碑

```mermaid
gantt
    dateFormat  YYYY-MM-DD
    axisFormat  %m-%d
    title VideoTag 迭代计划（实际执行）
    section 调研
    现状代码与缺陷定位        :done, r1, 2026-11-18, 1d
    section 实施
    布局引擎重写              :done, i1, 2026-11-21, 1d
    每排数量与重排链路        :done, i2, after i1, 1d
    设置页与顶栏响应式        :done, i3, after i2, 1d
    图片选择器                :done, i4, after i3, 1d
    section 验收
    自动化测试与截图自检      :done, t1, 2026-11-23, 1d
    打包 exe 与数据核对       :done, t2, after t1, 1d
```

| 里程碑 | 交付物 | 完成判据 | 状态 |
| --- | --- | --- | --- |
| M1 缺陷定位 | 根因结论（`research.md` §3.2/3.3） | 能解释"最大化异常、窗口正常、部分目录正常"的时序差异 | ✅ |
| M2 布局修复 | `UiKit.WrapPanel` 自测量实现 | 任意尺寸/时序下无列裁剪 | ✅ |
| M3 密度配置 | `Settings` 两字段 + `cardWidthFor` + 设置页控件 | 默认 4/5，可调，立即生效 | ✅ |
| M4 选图重做 | `ui/ImageChooser` | 缩略图墙 + 预览 + 双击进入/选用 | ✅ |
| M5 验收发布 | 测试报告 + 重新打包的 exe | 全部自动化用例通过、数据无损 | ✅ |

---

## 2. 任务分解

| ID | 任务 | 主要产出 | 依赖 | 预估 | 状态 |
| --- | --- | --- | --- | --- | --- |
| T1 | 复现与定位缺陷 A | 探针脚本（打印 viewport / wrap / 末列右边界）、根因结论 | — | 0.5d | ✅ |
| T2 | 重写 `UiKit.WrapPanel` | `availableWidth/naturalWidth/heightFor/getPreferredSize/doLayout` | T1 | 1d | ✅ |
| T3 | 卡片/磁贴支持动态宽度 | `VideoCard#setCardWidth`、`FolderTile#setCardWidth` | T2 | 0.5d | ✅ |
| T4 | 每排数量配置 | `Settings.gridColsWindow/gridColsMax`、`Store` 读写 + `clampCols` | — | 0.5d | ✅ |
| T5 | 卡片宽度反算与重排链路 | `MainFrame#gridColumns/cardWidthFor/applyCardWidths/relayoutCards`、viewport 监听 + 120ms 防抖、`toggleMax` 后重排 | T2,T3,T4 | 1d | ✅ |
| T6 | 文件夹页接入 + 顶栏响应式 | `FileBrowserPanel#usableWidth/cardWidth/applyWidths/onWindowResized`、统计行独立 | T5 | 0.5d | ✅ |
| T7 | 设置页「每排数量」控件 | `ManageDialogs#colsStepper/applyCols` | T4,T5 | 0.5d | ✅ |
| T8 | 图片选择器 | `ui/ImageChooser`（磁贴墙 + 预览 + 异步解码）、`UiKit#chooseImage` 委托 | T2 | 1.5d | ✅ |
| T9 | 文档与回归 | `research/proposal/plan/test.md`、`README` 更新、`dev/Shot7` 自检脚本 | T2–T8 | 0.5d | ✅ |
| T10 | 打包与数据核对 | `dist\VideoTag\VideoTag.exe` 重建、`catalog.json` 完整性校验 | T9 | 0.5d | ✅ |

---

## 3. 实施步骤（含验证点）

### 阶段一：定位（T1）

1. 阅读渲染链路：`MainFrame.gridCard/ClipHost/ScrollColumn/WrapPanel` 与 `FileBrowserPanel` 同类结构。
2. 写临时探针（`dev/ProbeWidth`，验收后已删除）：打印 `filePage / viewport extent / wrap bounds / 末列右边界 / clip bounds`，分别在窗口与最大化下运行。
3. 验证点：最大化下 `wrap` 宽度大于 `clip` 可视宽度时，末列右边界必然越过 `clip` —— 与截图一致。

### 阶段二：布局引擎（T2/T3）

1. `WrapPanel` 改为 `setLayout(null)` + 自实现 `doLayout()`；`getPreferredSize()` 取 `min(自然宽, 父可用宽)`，高度用同一宽度算。
2. `VideoCard`/`FolderTile` 的 `w/h/posterH` 由 `final` 改为可变，新增 `setCardWidth`。
3. 验证点：临时探针（ProbeWidth，验收后已删除）重跑，末列右边界均 ≤ `wrap` 宽 − `hgap`（窗口 408 ≤ 424；最大化 1100 ≤ 1117）。

### 阶段三：密度与重排（T4/T5/T6）

1. `Settings` 增两字段；`Store.write/readSettings` 增两 key + `clampCols(1..12)`。
2. `MainFrame`：`gridColumns()`、`cardWidthFor(usable, gap)`、`gridUsableWidth()`、`applyCardWidths()`、`relayoutCards()`、`cardWidthTimer(120ms)`。
3. `gridScroll.getViewport()` 加 `ComponentAdapter`；`toggleMax()` 末尾 `invokeLater` 重排。
4. `FileBrowserPanel`：`cardWidth()` 改用 `app.cardWidthFor`，新增 `applyWidths()/onWindowResized()` 与自身防抖 Timer。
5. 验证点：窗口 → 最大化 → 还原 → 最大化下进入子文件夹，四组截图列数分别为 3/5/3/5 且无裁剪（1000px 测试窗下窗口为 3 列属正常，见 `test.md` 的已知限制）。

### 阶段四：设置页与顶栏（T6/T7）

1. 设置页新增「每排数量」行：`窗口模式 － 4 个 ＋`、`最大化 － 5 个 ＋`，范围 2–10，变更即 `commit()` + `relayoutCards()`。
2. 文件夹页顶栏拆成两行（`barTop` + `summary`），修复窄窗口按钮压住面包屑。
3. 验证点：`dev/Shot7` 截图中设置页控件完整可读、顶栏无重叠。

### 阶段五：图片选择器（T8）

1. 新建 `ui/ImageChooser`：`DarkDialog` + `ClipHost`（左缩略图墙）+ 右预览列。
2. `PicTile`（152×132）自绘缩略图/文件夹图标/名称/体积，单击选中、双击进入或选用。
3. 异步管线：`ImageReader` + `setSourceSubsampling`，2 线程 daemon 池，`ConcurrentHashMap` 缓存（>400 清空），EDT 回调刷新。
4. 顶部：上一级、路径输入回车跳转（`setScrollOffset(0)` 保证从头显示）、刷新、常用位置胶囊（图片/桌面/下载/文档）。
5. 键盘：Enter 激活、Esc 取消（文本框聚焦时不拦截）。
6. `UiKit.chooseImage` 委托 `ImageChooser.choose`，设置页零改动。
7. 验证点：`dev/Shot7` 截图显示缩略图墙 + 选中后右侧完整预览 + 「使用这张图片」按钮态正确。

### 阶段六：验收与发布（T9/T10）

1. 全量编译 + 全部自动化测试（见 `test.md` §3）。
2. 更新 `README.md`（每排数量、选图新交互、布局自适应说明）。
3. `build-exe.bat` 重建 exe（先备份 `dist\VideoTag\data`、打包后恢复）。
4. 校验 `catalog.json`：库/标签/记录/大类数量与打包前一致；启动 exe 冒烟测试。

---

## 4. 风险与应对

| 风险 | 影响 | 应对 | 结果 |
| --- | --- | --- | --- |
| `WrapPanel` 自测量与 `BoxLayout` 协作异常（宽度 0、无限重排） | 首帧错位/闪烁 | `availableWidth()` 多级兜底（父宽→自身宽→调用方给的兜底卡宽）；`doLayout` 内不调用 `revalidate` | 未出现 |
| 重排过度频繁（拖动窗口） | 卡顿 | 120ms 防抖 + `setCardWidth` 相同宽度直接 return | 未出现 |
| 设置项写入影响旧数据 | 旧版本读不了 | 仅新增 settings 内 key，缺失即默认 | 已验证 |
| 修改布局影响其他 `WrapPanel` 使用点（标签胶囊、盘符、管理弹窗） | 胶囊换行错乱 | 全部使用点做回归截图与自检 | 正常 |
| 图片解码阻塞 EDT | 打开目录卡死 | 全部解码在后台池；EDT 只做 `setImage/repaint` | 正常 |
| 打包覆盖用户数据 | 标签丢失 | 沿用备份→打包→恢复流程，打包前后校验条数 | 无损（3 库 / 929 条） |
| 用户程序正在运行导致打包失败 | 构建中断 | 打包前检查 `VideoTag.exe` / `javaw` 进程 | 已检查，未运行 |

**回滚策略**：本次改动均为增量（新增方法 + 替换 `WrapPanel` 实现 + 新增类），若出现不可接受问题，可单独回退：
1. `UiKit.WrapPanel` 回退到 `WrapLayout` 版本（其余改动仍可编译）；
2. `Settings` 两字段保留但不使用（默认值不会影响旧逻辑）；
3. `UiKit.chooseImage` 切回 `JFileChooser` 实现，`ImageChooser` 类可留存不引用。

---

## 5. 交付物清单

| 类型 | 文件 |
| --- | --- |
| 源码（改） | `src/videotag/ui/UiKit.java`、`VideoCard.java`、`FolderTile.java`、`FileBrowserPanel.java`、`MainFrame.java`、`ManageDialogs.java` |
| 源码（新） | `src/videotag/ui/ImageChooser.java` |
| 模型/存储（改） | `src/videotag/model/Settings.java`、`src/videotag/store/Store.java` |
| 自检脚本（新） | `dev/Shot7.java`（布局列数 + 设置页 + 选图器截图自检） |
| 文档 | `research.md`、`proposal.md`、`plan.md`、`test.md`、`README.md`（更新） |
| 产物 | `dist\VideoTag\VideoTag.exe`（重建）、`dist\VideoTag\data\catalog.json`（不变） |

---

## 6. 后续可选项（不在本轮范围）

- 「每排数量」增加"自动（按宽度断点）"模式；
- 图片选择器记住上次目录并支持"最近使用"分组；
- 文件夹页支持按名称/数量/时间排序切块；
- 缩略图落盘缓存（跨会话复用），进一步降低大目录首次打开耗时。
