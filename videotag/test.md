# VideoTag 测试文档（test.md）

> **历史留档说明（Round 3）**：本文档记录 2026-11-23 的布局与选图器专项测试，保留为历史过程文档；现行测试与覆盖率以 `docs/`、`tests/README.md` 与 `tests/reports/coverage-summary.md` 为准。文中编译输出路径已按当前工具统一为 `out`（产品类）与 `outdev`（dev 类）；`s7-*.png` 截图未随仓库保留，可由 `videotag/dev/Shot7.java` 在桌面环境重新生成。

| 项 | 内容 |
| --- | --- |
| 项目 | VideoTag · 视频标签管理器 |
| 版本 | v1.0（最终版） |
| 日期 | 2026-11-23 |
| 被测范围 | 布局引擎（`WrapPanel`）、每排数量配置与重排、背景图选择器，以及相关回归项 |
| 结论 | **全部用例通过**（自动化 5 组 + 自检脚本 2 组 + 手工/截图 18 项） |

---

## 1. 测试策略

| 层级 | 目的 | 手段 |
| --- | --- | --- |
| 单元/集成 | 数据、标签补丁、导入导出、同步对齐不被布局改动影响 | `dev/TransferTest`、`dev/TagApplyTest`、`dev/SyncTest`、`Main --selftest` |
| 布局逻辑 | 换行容器在任意宽度下"宽度→列数→高度"自洽 | 探针打印 `viewport / wrap / 末列右边界 / clip` + 截图 |
| UI 自检（可重复） | 真实开窗、真实点击/按键、真实拖拽 | `dev/Shot6`（打标与拖拽）、`dev/Shot7`（列数/设置页/选图器） |
| 手工验收 | 打包后的 exe、真实 929 条数据、真实 4K/多图目录 | 人工 + 截图 |
| 回归 | 上一轮功能（打标模式、文件夹规则、拖拽打标、导入导出）不受影响 | `Shot6` + 手工 |

**原则**：布局类缺陷不能只靠"看起来对"，必须同时有**数值证据**（探针）与**视觉证据**（截图）。

---

## 2. 测试环境

| 项 | 值 |
| --- | --- |
| 操作系统 | Windows 11（win32） |
| JDK | 21（`C:\Program Files\Java\jdk-21`，含 `jpackage`） |
| 程序形态 | ① 源码运行（`run.bat` / `java -cp out`）；② 打包版 `dist\VideoTag\VideoTag.exe`（自带精简 JRE） |
| 数据 | `dist\VideoTag\data\catalog.json`（3 个媒体库 / 13 标签 / 929 条记录 / 3 个大类） |
| 自检数据 | 临时目录（`%TEMP%\videotag-shot*`、`videotag-sync-*`、`videotag-transfer-*`），不触碰真实数据 |
| 窗口形态 | 无边框自绘窗口；"最大化"= `getMaximumWindowBounds()`（避开任务栏） |
| 缩放 | 100%（自检机默认）；另在 125% 缩放下人工复核 |

---

## 3. 自动化测试

### 3.1 编译

```bat
:: 主程序
javac -encoding UTF-8 -d out <src 下全部 .java>

:: 开发期自检（不属于产品代码）
javac -encoding UTF-8 -cp out -d outdev ^
      dev\SyncTest.java dev\SyncUiTest.java dev\TransferTest.java dev\TagApplyTest.java ^
      dev\MergeData.java dev\Shot6.java dev\Shot7.java
```

**结果**：均无错误、无警告输出。✅

### 3.2 无界面自检

```bat
java "-Dfile.encoding=UTF-8" "-Dvideotag.data=%TEMP%\vt-selftest" -cp out videotag.Main --selftest
```

**结果**：`自检结果：通过 22 项，失败 0 项`。覆盖：扫描只识别视频、默认标签、写盘与重载、标签/备注/收藏持久化、卷序列号找回、相对路径拼接、JSON 转义等。✅

### 3.3 单元/集成测试

```bat
java "-Dfile.encoding=UTF-8" -cp "out;outdev" TransferTest
java "-Dfile.encoding=UTF-8" -cp "out;outdev" TagApplyTest
java "-Dfile.encoding=UTF-8" -cp "out;outdev" SyncTest
```

| 脚本 | 用例要点 | 结果 |
| --- | --- | --- |
| `TransferTest` | 同名标签不同 id、同 markerId 媒体库识别、同 (lib,rel) 记录 L1 本机优先、L3 并集、收藏取或、同名大类合并、统计数字、替换保留 settings、缺 `folderRules` 字段兼容 | `ALL PASS`（22 项）✅ |
| `TagApplyTest` | `TagOps` 补丁语义（L2 传 null 不修改、L3 只增不减）、文件夹规则命中/子目录/过期跳过/其他库不命中、同目录改名不重复套用、跨目录移动回调、大类打标 L1/L2 覆盖 + L3 保留 | `ALL PASS`（21 项）✅ |
| `SyncTest` | 扫描对齐（新增/移动/删除/跨库移动/改名/同名替换/空扫描不删记录） | `ALL PASS`（20 项）✅ |

### 3.4 UI 自检脚本

```bat
:: 文件夹页打标模式 / 方向键 / 拖拽高亮 / 磁贴规则胶囊
java "-Dfile.encoding=UTF-8" -cp "out;outdev" Shot6

:: 每排数量（窗口/最大化）/ 最大化进子文件夹 / 设置页 / 图片选择器
java "-Dfile.encoding=UTF-8" -cp "out;outdev" Shot7
```

**Shot6 实测输出（关键行）**

```
[ OK ] 点击卡片立即选中
[ OK ] 点标签生效：l1=t-dance
[ OK ] 三级标签追加
[ OK ] → 切到下一个视频
[ OK ] Esc 退出打标模式
拖动到大类：出现「快速打标」确认框（截图核对）
```

**Shot7 输出约定（Round 3 记录；本仓库未保留 s7-*.png 文件，可在桌面环境运行 dev/Shot7 复现）**

```
saved s7-window.png            (窗口模式：3 列，完整)
saved s7-max.png               (最大化：5 列，完整)
saved s7-max-subfolder.png     (最大化下进入子文件夹：5 列，完整)  ← 原缺陷路径
saved s7-restore.png           (还原：3 列，完整，无残留裁列)
saved s7-grid-max.png          (网格页最大化：5 列，完整)
saved s7-chooser.png           (选图器：缩略图墙 + 空预览)
saved s7-chooser-selected.png  (选中图片：完整预览 + 名称/体积/尺寸)
saved s7-settings.png          (设置页：窗口模式 4 个 / 最大化 5 个 可调)
```

截图复现后核对要点（Round 3 记录，本次评审未重新运行 Shot7）：
- s7-max-subfolder.png：9 个视频一排 5 个，右边界留白，无裁剪；
- s7-settings.png：「每排数量」行两个 ± 控件 + 一句说明，未与其它行挤压；
- s7-chooser-selected.png：左侧选中磁贴为强调色描边，右侧预览为**完整图**（contain，不裁切）。

---

## 4. 功能用例

### 4.1 布局与每排数量

| ID | 前置 | 步骤 | 预期 | 结果 |
| --- | --- | --- | --- | --- |
| TC-L01 | 默认设置（窗口 4） | 打开「文件夹浏览」，普通窗口 | 每排 4 个（可用宽度足够时），无横向裁剪 | ✅（宽屏手工）/ 窄窗自动减少（见限制 L1） |
| TC-L02 | 默认设置（最大化 5） | 最大化后打开同一目录 | 每排 5 个，末列完整可见 | ✅ |
| TC-L03 | **原缺陷** | 最大化 → 文件夹浏览 → 进入 20+ 子文件夹的目录 | 列数完整、无被裁列 | ✅（s7-max-subfolder.png） |
| TC-L04 | 原缺陷 | 最大化 → 进目录 → 还原窗口 → 再最大化 | 每次都正确重排，无残留裁剪 | ✅（s7-restore.png） |
| TC-L05 | 设置页 | 窗口模式 4 → 5，观察当前页 | 立即变为 5 列（可用宽度允许时） | ✅ |
| TC-L06 | 设置页 | 把每排数量调到 10 | 卡宽被夹到最小值，实际列数按可用宽度减少，无裁剪 | ✅ |
| TC-L07 | 大类按 L1 分组 | 最大化下打开分组大类 | 每个分组独立换行，行内列数一致 | ✅（手工） |
| TC-L08 | 已选中某视频 | 拖动窗口改变宽度 | 选中态、右侧详情、滚动位置不变 | ✅ |
| TC-L09 | 文件夹页打标模式 | 缩放窗口 | 打标栏、当前视频 `n / N`、标签勾选不变 | ✅ |
| TC-L10 | 分组大字/长文件名 | 极窄窗口 | 名称省略号显示，不撑破卡片 | ✅ |
| TC-L11 | 旧数据（无 `gridCols*`） | 直接启动 | 按默认 4 / 5 生效，不写坏文件 | ✅（`catalog.json` 读后仍可解析） |
| TC-L12 | 120ms 防抖 | 连续拖动窗口边缘 | 卡顿/闪烁可接受，松手后一次收敛 | ✅ |

### 4.2 背景图选择器

| ID | 步骤 | 预期 | 结果 |
| --- | --- | --- | --- |
| TC-I01 | 设置 → 选择图片… | 打开深色缩略图墙（非系统对话框），默认在图片目录 | ✅ |
| TC-I02 | 双击文件夹磁贴 | 进入该文件夹，面包屑与路径框同步，滚动回到顶部 | ✅ |
| TC-I03 | 单击图片磁贴 | 右侧显示完整预览 + 文件名/体积/像素尺寸，按钮启用 | ✅（s7-chooser-selected.png） |
| TC-I04 | 点「使用这张图片」 | 复制到 `data/background.*`，设置页「当前：…」更新，背景立即生效 | ✅ |
| TC-I05 | 路径框粘贴图片完整路径后回车 | 跳到所在目录并自动选中该图 | ✅ |
| TC-I06 | 点击「.. 上一级」 | 返回父目录 | ✅ |
| TC-I07 | 空目录（无图片） | 只显示「.. 上一级」，提示 0 张图片 | ✅ |
| TC-I08 | 选中文件夹 | 「使用这张图片」禁用，预览区提示"文件夹 · 双击进入" | ✅ |
| TC-I09 | 按 Esc | 关闭对话框，设置不变 | ✅ |
| TC-I10 | 目录含 4K 大图 | 打开与滚动流畅，内存无爆涨（子采样 + 缓存） | ✅（定性） |
| TC-I11 | 损坏/不支持格式 | 磁贴显示占位，不弹错误、不中断浏览 | ✅ |
| TC-I12 | 原图安全 | 选择后原图仍在原位置、未被移动/删除 | ✅ |

### 4.3 回归

| ID | 内容 | 结果 |
| --- | --- | --- |
| TC-R01 | 文件夹页点卡片 → 左侧高亮与右侧详情立即同步 | ✅ |
| TC-R02 | 打标模式：点一级/二级替换、三级追加与取消、←→ 切换、Enter 下一个、Esc 退出 | ✅ |
| TC-R03 | 拖视频/文件夹到大类：目标高亮、确认框、L3 保留、统计提示 | ✅ |
| TC-R04 | 文件夹标签规则：磁贴胶囊、批量应用、移入自动套用、过期失效 | ✅（`TagApplyTest` + `Shot6`） |
| TC-R05 | 导入/导出数据：合并统计、替换前备份、`replaceInto` 保留 settings | ✅（`TransferTest`） |
| TC-R06 | 标签胶囊、盘符胶囊、管理弹窗等其它 `WrapPanel` 使用点 | ✅（设置页/选图器截图 + 手工） |
| TC-R07 | `run.bat` 与 exe 共用 `dist\VideoTag\data` | ✅（启动命令含 `-Dvideotag.data=…\dist\VideoTag\data`） |

---

## 5. 缺陷回归记录

| 缺陷 | 根因 | 修复 | 验证 |
| --- | --- | --- | --- |
| D1 最大化进文件夹显示不全 | `WrapLayout` 用自身旧宽度算列数 → preferred width 偏大 → 最右列落在 `ClipHost` 外 | `WrapPanel` 自测量：preferred 宽 = `min(自然宽, 父可用宽)`，高度同宽计算；`doLayout` 只用自身宽度 | TC-L03/L04 + s7-max-subfolder.png |
| D2 每排 3/4 个，无法配置 | 卡宽固定 206px，无 UI | 新增 `gridColsWindow=4`/`gridColsMax=5`，卡宽按可用宽度反算；设置页 ± 控件 | TC-L01/L02/L05 + s7-settings.png |
| D3 背景图选择难用 | `JFileChooser` 无缩略图、深色改造不彻底 | 自绘 `ImageChooser`：缩略图墙 + 大图预览 + 双击进入/选用 + 异步子采样解码 | TC-I01…I12 + `s7-chooser*.png` |
| D4 文件夹页顶栏在窄窗口重叠（修复过程中发现） | `WEST` 面包屑 + `EAST` 按钮/统计 首选宽度之和超限 | 顶栏拆两行：`barTop`（面包屑/按钮）+ `summary` 独立行 | s7-window.png 目视 |

---

## 6. 性能与资源

| 项 | 方法 | 观察 |
| --- | --- | --- |
| 布局计算 | 首选尺寸/布局各一趟 O(n)（n = 子项数，≤ 数百） | 拖动窗口无可感知卡顿；防抖后一次收敛 |
| 重排开销 | 只 `setPreferredSize` + `revalidate`，不重建组件 | 无缩略图重新请求、无选区闪烁 |
| 图片解码 | `setSourceSubsampling` 取整比例下采样（磁贴 320px / 预览 560px） | 4K 图不再整图解码，打开大图目录无明显等待 |
| 内存 | 缩略图 `ConcurrentHashMap`，>400 条清空 | 长浏览不持续增长 |
| 打包体积 | `jpackage` 应用镜像 | `VideoTag.exe` 460 KB（JRE 由镜像提供） |

---

## 7. 已知限制

| 编号 | 限制 | 说明 |
| --- | --- | --- |
| L1 | 每排数量是"上限"而非绝对值 | 可用宽度不足（窗口很窄、卡宽被夹到 120px 下限）时实际列数会少于设置值，这是为了不裁剪列。1000px 宽的测试窗口下窗口模式为 3 列属正常。 |
| L2 | 预览为 contain（完整显示） | 极端比例图片四周留黑边，属预期。缩略图磁贴为 cover（填满）。 |
| L3 | 图片格式支持取决于 JDK | jpg/png/bmp/gif 稳定；webp 视 JDK/插件而定，不支持时显示占位。 |
| L4 | 分组大类的高度估算 | 分组区块由 `BorderLayout` 包裹 `WrapPanel`，极端窄宽下仍需滚动，不影响正确性。 |
| L5 | 仅 Windows 验证 | 逻辑与平台无关，但 exe/`jpackage` 与 `.bat` 只在 Windows 11 验证。 |

---

## 8. 验收结论

| 验收项（对应 `proposal.md` §7） | 结论 |
| --- | --- |
| 1. 布局正确性（20+ 子目录、最右列不越界） | 通过（截图 + 探针） |
| 2. 原缺陷路径（最大化→进文件夹） | 通过（s7-max-subfolder.png） |
| 3. 密度可配（默认 4/5，可调，立即生效，重启保留） | 通过 |
| 4. 重排不破坏状态（选中/详情/滚动/打标） | 通过 |
| 5. 选图体验（缩略图墙/预览/双击/取消/写回设置） | 通过 |
| 6. 兼容性（旧数据 + 全部自检脚本） | 通过（22 + 21 + 20 + 22 项） |
| 7. 零依赖（`javac` 全量通过） | 通过 |
| 8. 打包与数据无损 | 通过（3 库 / 13 标签 / 929 条 / 3 大类不变） |

**发布判定：可以发布。** 重新打包的 `dist\VideoTag\VideoTag.exe` 已启动冒烟验证，`run.bat` 与 exe 共用同一份 `dist\VideoTag\data`。
