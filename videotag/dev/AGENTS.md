# AGENTS.md · 测试与截图脚本（dev/）

本目录是开发期自检与截图脚本，**不属于产品代码**。上级规则见 `..\AGENTS.md`。

## 定位与边界

- `dev\*.java` 只编译到 `outdev\`，不进入 `out\` 与 `app\VideoTag.jar`（jar 只打包 `out` 下的 `videotag\**`）。
- 脚本使用的数据目录必须是临时目录，禁止指向真实 `dist\VideoTag\data` 或 `%APPDATA%\VideoTag`。
- 截图脚本只读取 `示例演示视频\` 建临时媒体库，不改动真实库与视频文件。
- 新增测试或截图脚本时：在文件头注释写明「做什么、成功判据、产出哪些文件」，并更新本文件清单。

## 入口清单

| 入口 | 用途 | 成功判据 / 产出 |
| --- | --- | --- |
| `SyncTest` | 刷新同步：新增/移动/删除/改名/同名替换/跨库认领 | 输出 `ALL PASS` |
| `TransferTest` | 导出/导入合并：标签去重、库识别、冲突保留、规则合并、缺字段兼容 | 输出 `ALL PASS` |
| `TagApplyTest` | `TagOps`：批量补丁、文件夹规则、跨目录移动回调、大类覆盖与三级保留 | 输出 `ALL PASS` |
| `SyncUiTest` | 界面同步：刷新后选中/筛选清理与标签保留 | 输出 `SYNC UI PASS`（需要图形环境）；失败输出 `SYNC UI FAIL` 且退出码 1 |
| `Shot6` | 界面自检：打标模式、点标签、三级追加、方向键、Enter、Esc、规则胶囊、拖拽高亮 | 逐项 `[ OK ]`，失败打印 `[FAIL]` 并累计 `FAILED N`，退出码非 0；项目根生成 `s6-*.png` |
| `Shot2` / `Shot4` / `Shot5` / `Shot7` | 历史/补充界面自检与截图脚本，按需使用 | 各自控制台 `[ OK ]` 与截图；`Shot7` 缺失截图/对话框时累计失败并退出码非 0 |
| `IconExport` | 生成 `app.ico` | 写出图标文件 |
| `MergeData` | 把旧 `out\data` 合并进 `dist\VideoTag\data` | 合并前自动备份 `catalog.before-merge-<时间>.json` |
| `ProbeFfmpeg` | 探测 ffmpeg 是否可用 | 控制台输出探测结果 |

## 编译与运行

在 `D:\project\videotag` 下执行（PowerShell 5.1 可用）：

```powershell
# 1) 先编译产品源码到 out（步骤见 ..\src\AGENTS.md），再编译 dev 到 outdev
$dev = Get-ChildItem dev -File -Filter *.java | ForEach-Object { $_.FullName }
javac -encoding UTF-8 -cp out -d outdev $dev

# 2) 逻辑测试示例（独立临时数据目录）
$d = Join-Path $env:TEMP 'vt-test-data'
Remove-Item $d -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $d | Out-Null
java "-Dvideotag.data=$d" "-Dfile.encoding=UTF-8" "-Dstdout.encoding=UTF-8" -cp "out;outdev" SyncTest
# 同理可运行 TransferTest / TagApplyTest；SyncUiTest 需要图形界面

# 3) 界面自检与截图
java "-Dfile.encoding=UTF-8" "-Dstdout.encoding=UTF-8" -cp "out;outdev" Shot6
```

- PowerShell 5.1 会把未加引号的 `-Dstdout.encoding=UTF-8` 拆坏，`-D` 参数一律加引号或作为独立字符串传入。
- 判定优先看退出码与 ASCII 标记（`ALL PASS` / `SYNC UI PASS` / `SYNC UI FAIL` / `[ OK ]` / `[FAIL]`）；中文输出可能因控制台代码页乱码，必要时先执行 `[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding($false)`。
- 失败退出码约定：`SyncTest`/`TransferTest`/`TagApplyTest` 非 `ALL PASS` 时退出码非 0；`SyncUiTest`、`Shot6`、`Shot7` 统计失败项后以非 0 退出（禁止失败仍 `exit 0`）。
- `javac` 的 `@参数文件` 必须无 BOM（用 `UTF8Encoding($false)` 写），否则报「无效文件名」。
- `jar.exe` 不一定在 PATH，需用 JDK 全路径（如 `C:\Program Files\Java\jdk-21\bin\jar.exe`）。

## 产出物落位

- 界面自检截图 `s6-*.png` 输出到项目根 `D:\project\videotag\`，属于历史验收留档，不要随手删除。
- 技能实验/发布验收类证据放 `D:\project\diag\skill-lab\`（规则见 `..\..\diag\AGENTS.md`）。
- 临时数据目录（`%TEMP%\vt-*`）用完后清理；确认测试进程已结束。
