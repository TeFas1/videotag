---
name: videotag-release
description: 为 VideoTag 桌面应用（Java 21 + Swing + jpackage）执行发布构建与冷启动验收。当用户要求「打包发布 VideoTag」「出 1.0.0 安装包」「跑一遍发布验收」「冷启动验一下 exe」「改完代码后确认发布包还能启动」时使用。覆盖全量编译、内置自检、dev 单元测试、更新发布包 jar、冷解压结构断言、启动截图与清理，并给每步写明成功判据与退出码。
---

# VideoTag 发布构建与冷启动验收

## 概述

把 VideoTag 每次发版都要重复的「编译 → 回归 → 更新发布 jar → 冷解压验收 → 截图留证 → 清理」固化为三个 PowerShell 脚本，成功判据写死、不依赖记忆。适用于 Windows + JDK 21 环境，仓库默认位于 `D:/project/videotag`（可用 `-RepoRoot` 覆盖）。

## 触发场景

在下列任一情形使用本技能：

- 用户说「打包发布」「出个安装包」「重新压一下 zip」「发版」；
- 用户说「跑一遍发布验收」「冷启动验一下 exe」「确认 exe 还能启动」；
- 改动 `src/` 或 `dev/` 之后，需要确认**编译 + 自检 + 单测**仍全绿，且发布包结构没被污染；
- 需要在交付前产出「启动成功」的可视化证据（截图）。

不适用：修改业务逻辑、调试具体功能 bug、处理磁盘上的视频文件（本技能只改/读构建产物，不碰媒体与用户数据）。

## 输入

| 输入 | 说明 | 默认值 |
| --- | --- | --- |
| `-RepoRoot` | videotag 仓库根（含 `src/videotag/Main.java`） | `D:/project/videotag` |
| `-UpdateJar` | 是否把 `out` 更新进发布包 `app/VideoTag.jar` 与 `dist/VideoTag/app/` 副本 | 关 |
| `-WithZip` | 是否重压 `VideoTag-1.0.0-win64.zip`（需同时 `-UpdateJar`） | 关 |
| `-SkipTests` | 只编译，跳过自检/dev 单测 | 关 |
| `-OutLog` | 构建日志输出文件 | 无 |
| `-ZipPath`（verify） | 待验收 zip 路径 | 必填 |
| `-ShotDir`（verify） | 截图与 `verify-summary.txt` 目录 | `D:/project/diag/skill-lab` |
| `-WaitSeconds`（verify） | 等待主窗口秒数 | 20 |
| `-KeepTemp`（verify） | 保留解压临时目录排障 | 关 |

## 输出

| 产物 | 位置 |
| --- | --- |
| 编译输出 | `out/`（发布用）、`outdev/`（dev 测试用） |
| 发布 jar | `release/VideoTag-1.0.0/app/VideoTag.jar`、`dist/VideoTag/app/VideoTag.jar`（本地构建产物，默认不随仓库保留） |
| 发布包 | `VideoTag-1.0.0-win64.zip` |
| 验收截图 | `<ShotDir>/fig2-coldstart-result.png` |
| 验收摘要 | `<ShotDir>/verify-summary.txt` |
| 构建日志 | `-OutLog` 指定文件（如 `D:/project/diag/skill-lab/build-release.log`） |

## 前置条件

- Windows 10/11，JDK 21（`javac`/`java`/`jar` 在 PATH 或 `%JAVA_HOME%\bin`，脚本会回退到 `C:\Program Files\Java\jdk-21\bin`）；
- 仓库存在 `src/videotag/Main.java` 与 `dev/`；
- 发布目录 `release/VideoTag-1.0.0/` 仅在 `-UpdateJar`/`-WithZip` 时需要（本地构建产物，默认不随仓库保留）：缺失时默认模式仍可用，`-UpdateJar` 打印 `[WARN]` 跳过更新，`-WithZip` 退出码 3；需先还原：`Expand-Archive videotag/VideoTag-1.0.0-win64.zip -DestinationPath videotag/release`，或用 `videotag/build-exe.bat` 重建 `dist/VideoTag/` 后按其布局还原；
- 冷启动验收需要图形桌面（截图依赖真实主窗口）与 `System.Drawing`；
- 打包前 `release/VideoTag-1.0.0/data` 必须不存在（不允许带本机数据）；
- 执行前关闭正在运行的 `VideoTag.exe`，避免 jar 被占用。

## 快速开始

```powershell
# 一条命令跑完：编译 + 自检 + 单测 + 更新发布 jar（不重压 zip）
powershell -ExecutionPolicy Bypass -File "D:/project/skills/videotag-release/scripts/build-release.ps1" -UpdateJar

# 重压 zip（需同时带 -UpdateJar）
powershell -ExecutionPolicy Bypass -File "D:/project/skills/videotag-release/scripts/build-release.ps1" -UpdateJar -WithZip

# 冷启动验收（解压 → 断言 → 启动 → 截图 → 清理）
powershell -ExecutionPolicy Bypass -File "D:/project/skills/videotag-release/scripts/verify-release.ps1" `
    -ZipPath "D:/project/videotag/VideoTag-1.0.0-win64.zip" `
    -ShotDir "D:/project/diag/skill-lab"
```

## 工作流步骤

### 步骤 1 构建与回归（`scripts/build-release.ps1`）

1. 确认仓库根存在 `src/videotag/Main.java`，否则退出码 1。
2. 解析 `javac`/`java`/`jar`：优先 PATH，其次 `%JAVA_HOME%\bin`，再回退 JDK 21 安装目录。
3. 把源文件列表写入**无 BOM** 参数文件，再执行 `javac -encoding UTF-8 -d out @文件`（带 BOM 会报「无效文件名」）。
4. 用临时数据目录执行 `java -Dvideotag.data=<临时目录> -cp out videotag.Main --selftest`，判据取退出码 + ASCII 标记 `[ OK ]`/`[FAIL]`，不依赖中文输出编码。
5. 编译 `dev/*.java` 到 `outdev`，依次运行 `SyncTest`、`TransferTest`、`TagApplyTest`，要求退出码 0 且输出 `ALL PASS`。

成功判据：编译 0 错误；自检 22 项通过、0 失败（退出码 0）；三个 dev 单测均 `ALL PASS`。

### 步骤 2 更新发布包 jar（`-UpdateJar`）

1. `jar --update --file release/VideoTag-1.0.0/app/VideoTag.jar -C out videotag`（只更新 `videotag` 包，避免带入 `out/data`、`out/demo`）；发布 jar 不存在时打印 `[WARN]` 跳过（先还原发布目录）。
2. 把同一份 jar 复制到 `dist/VideoTag/app/VideoTag.jar`。

成功判据：两处 jar 字节数一致；用该 jar 跑 `--selftest` 仍为 22 项通过。

### 步骤 3 重压发布包（`-WithZip`，可选）

1. 打包前断言 `release/VideoTag-1.0.0/data` 不存在，存在则直接失败。
2. `Compress-Archive -CompressionLevel Optimal` 生成 `VideoTag-1.0.0-win64.zip`。

成功判据：zip 大于 1 MB，且解压后不含 `data/`。

### 步骤 4 冷启动验收（`scripts/verify-release.ps1`）

1. 解压 zip 到 `%TEMP%\videotag-verify-<随机>`。
2. 结构断言：`VideoTag.exe` 存在；`data/` 不存在。
3. 清理同名残留进程后启动 exe。
4. 调 `scripts/capture-window.ps1`：DPI 感知 + `ShowWindow` + `SetForegroundWindow` + `CopyFromScreen`，输出 `fig2-coldstart-result.png`。
5. 结果写入 `<ShotDir>/verify-summary.txt`；`finally` 结束进程、删除临时目录（`-KeepTemp` 可保留现场）。

成功判据：五条断言全部 `[OK]`，退出码 0，临时目录已清理。

## 成功判据与退出码

| 脚本 | 退出码 0 | 退出码 1 | 退出码 2 | 退出码 3 |
| --- | --- | --- | --- | --- |
| `build-release.ps1` | 全部步骤通过 | 入口缺失/编译失败 | 自检或 dev 单测失败 | 更新 jar/打包失败 |
| `verify-release.ps1` | 五条断言全部通过 | zip 缺失/解压/结构断言失败 | 启动或截图失败 | — |

## 边界与不适用

- 只编译与打包，**不改业务代码**；需要改代码时先与用户确认。
- 不移动、不删除磁盘上的视频文件；不导入/合并用户数据；不触碰 `%APPDATA%\VideoTag` 与发布目录外的用户数据。
- 默认不重打 exe（`jpackage` 耗时数分钟），只更新 jar；完整重打走 `videotag/build-exe.bat`。
- 发布包出现 `data/` 视为阻塞性错误，必须停下修复。
- 不替代仓库的 JUnit/pytest 测试：全量单元测试请另跑 `tests/scripts/run-java-tests.ps1` 与 `pytest`。

## 失败排查

| 症状 | 先看 | 处理 |
| --- | --- | --- |
| javac 报「无效文件名: \ufeff…」 | 参数文件是否带 BOM | 用 `UTF8Encoding($false)` 写参数文件 |
| `无法将"jar"项识别为…` | PATH 无 `jar.exe` | 走 `%JAVA_HOME%\bin` 或 JDK 全路径 |
| 自检输出乱码导致判定失败 | 控制台编码 | 判据使用退出码 + `[ OK ]`/`[FAIL]` 标记 |
| 截图截到别的窗口 | 是否 DPI 感知、窗口是否前置 | 使用 `capture-window.ps1`，不要裸调 `CopyFromScreen` |
| 解压目录出现 `data/` | 打包时带入运行时数据 | 移走 `data` 再打包，运行时数据放 `dist\VideoTag\data` |
| `找不到发布目录: …release\VideoTag-1.0.0`（退出码 3） | 本机删过 `release/` | 解压 `VideoTag-1.0.0-win64.zip` 到 `videotag/release/` 还原，或重跑 `build-exe.bat` |
| 临时目录删不掉 | 进程仍占用 jar/exe | `Stop-Process -Force` 后等待再删 |
| 脚本被 PowerShell 5.1 报语法错 | 文件编码无 BOM 时中文被按 ANSI 解析 | 保持脚本 UTF-8 with BOM |

完整踩坑记录见 `references/pitfalls.md`。

## 校验记录

- 技能结构校验（`quick_validate.py`）：frontmatter、命名、章节与脚本引用检查通过，结论 `Skill is valid!`。
- 仓库内版本已将全部默认路径改为 `D:/project`；历史打包 zip 未随仓库保留（避免旧路径副本），需要时可用 `build-release.ps1 -UpdateJar -WithZip` 重新生成。

## 参考文档

- `references/checklist.md` —— 发布验收清单（结构、回归、可视化、数据一致性）。
- `references/pitfalls.md` —— 已踩过的坑与修复方式（BOM、jar 路径、PowerShell 引号、DPI 截图、进程占用、编码）。
- `references/artifact-layout.md` —— 发布目录结构与体积构成、瘦身建议。
