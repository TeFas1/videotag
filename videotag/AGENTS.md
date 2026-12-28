# AGENTS.md · VideoTag 项目

VideoTag 是 Windows 桌面端视频标签管理工具：**Java 21 + Swing，零第三方依赖**，编译即用；面向移动硬盘频繁拔插场景，标签保存在本机，盘符变化后自动找回媒体库。

工作目录固定为 `D:\project\videotag`；历史遗留的 G 盘工作区已废弃，不要引用或写入。上级规则见 `D:\project\AGENTS.md`。

## 目录职责

| 路径 | 说明 |
| --- | --- |
| `src\` | 产品源码（36 个 `.java`，有效行约 1.04 万）：`videotag\` 入口与自检、`model\` 7 个、`store\` 9 个、`ui\` 18 个 |
| `dev\` | 开发期测试与截图脚本，不属于产品代码（规则见 `dev\AGENTS.md`） |
| `run.bat` | 编译并启动开发版（数据目录优先级：程序旁 `data\` → `dist\VideoTag\data\` → `%APPDATA%\VideoTag`） |
| `build-jar.bat` | 编译并打包 `VideoTag.jar` |
| `build-exe.bat` | 编译并用 `jpackage` 生成 `dist\VideoTag\VideoTag.exe`（自带精简 JRE，打包时备份/恢复 `data`） |
| `README.md` | 用户手册与功能说明（含测试/文档导航入口） |
| `research.md` / `proposal.md` / `plan.md` / `test.md` | Round 3 过程文档（历史留档）：调研、方案、计划、测试 |
| `THIRD-PARTY-NOTICES.md` | 第三方组件（ffmpeg，GPLv3）声明 |
| `out\` / `outdev\` / `devout\` / `build\` | 编译与打包中间产物，可重建 |
| `dist\` / `release\` | **本地构建产物（可选，默认不随仓库保留、可删）**：`build-exe.bat` 生成 `dist`，发布包解压可还原 `release`；存在时 `dist\VideoTag\data` 是真实用户数据，**不得随意改动**；`release\VideoTag-1.0.0` 只保留运行产物与必要说明 |
| `VideoTag-1.0.0-win64.zip` | 交付用发布压缩包（由 `release\VideoTag-1.0.0` 压缩，不得包含 `data\`） |
| `ffmpeg-master-latest-win64-gpl-shared\` | ffmpeg 二进制来源，第三方文件，不修改 |
| `示例演示视频\` | 演示素材，供 `Shot*` 脚本建临时库使用 |
| `s6-*.png` / `release-test.png` | 界面自检与发布验收截图留档 |

## 工作区级工程材料（位于 `D:\project`）

| 路径 | 内容 |
| --- | --- |
| `docs/` | 现行规格：需求分析、开发计划、架构设计、部署与配置、答辩手册、AI 评审自述 |
| `tests/` | JUnit 5 单元测试（`tests/java`）、pytest 契约/工具测试、`scripts/run-java-tests.ps1`、`reports/` |
| `tools/` | `repo_metrics.py`、`check_refs.py`、`security_scan.py`、`coverage_gate.py` |
| `skills/videotag-release/` | 发布构建与冷启动验收技能（`build-release.ps1`、`verify-release.ps1`、`capture-window.ps1`） |
| `review/` | 评审规范、清单、模板与审计/复评报告 |
| `security/` | 四项安全扫描原始输出与安全扫描报告 |
| `.codebuddy/rules/` | 分模块 AI 代理规则（backend/frontend/testing/docs/security/release） |

## 构建与回归

在 `D:\project\videotag` 下执行（PowerShell）：

```powershell
# 全量编译（@参数文件必须无 BOM）
$sources = Get-ChildItem src -Recurse -File -Filter *.java | ForEach-Object { $_.FullName }
[IO.File]::WriteAllLines("$env:TEMP\vt_src.txt", $sources, (New-Object System.Text.UTF8Encoding($false)))
javac -encoding UTF-8 -d out "@$env:TEMP\vt_src.txt"

# 内置自检（临时数据目录）
$d = Join-Path $env:TEMP 'vt-selftest-data'
Remove-Item $d -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $d | Out-Null
java "-Dvideotag.data=$d" "-Dfile.encoding=UTF-8" -cp out videotag.Main --selftest

# dev 测试编译到 outdev 后：SyncTest / TransferTest / TagApplyTest 判 ALL PASS
$dev = Get-ChildItem dev -File -Filter *.java | ForEach-Object { $_.FullName }
javac -encoding UTF-8 -cp out -d outdev $dev
$d2 = Join-Path $env:TEMP 'vt-test-data'
Remove-Item $d2 -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $d2 | Out-Null
java "-Dvideotag.data=$d2" "-Dfile.encoding=UTF-8" -cp "out;outdev" SyncTest

# JUnit 5 单元测试 + JaCoCo 覆盖率（工作区根执行）
powershell -ExecutionPolicy Bypass -File D:\project\tests\scripts\run-java-tests.ps1 -RepoRoot D:\project
```

- 判据汇总：编译退出码 0；自检「通过 22 项，失败 0 项」；`SyncTest` / `TransferTest` / `TagApplyTest` 输出 `ALL PASS`；`SyncUiTest` 输出 `SYNC UI PASS` 且失败退出码 1；`Shot6` 全部 `[ OK ]` 且失败退出码 1；JUnit 57 用例全绿、核心 LINE 覆盖率 ≥ 60%（当前 78.48%）；pytest 全绿。
- 也可以双击 `run.bat` 或 `build-jar.bat` 走脚本内同样的 `javac` 流程（脚本会用 `dir /s /b src\*.java` 生成无 BOM 的参数文件）。

## 数据规则（不可违反）

- **数据目录优先级**：显式 `-Dvideotag.data` → 程序目录 `data\catalog.json` → `dist\VideoTag\data\`（仅当 `dist` 存在时）→ `%APPDATA%\VideoTag`；`run.bat` 与 `VideoTag.exe` 在打包后共用 `dist\VideoTag\data`。删掉 `dist\` 后源码运行自动回退到 `%APPDATA%\VideoTag`（不影响测试）。
- 测试、自检、单测一律通过 `-Dvideotag.data=<临时目录>` 或 `@TempDir` 隔离，**绝不**指向 `dist\VideoTag\data`、`release\VideoTag-1.0.0\data` 或 `%APPDATA%\VideoTag`。
- 不删除、不改名、不写入用户的视频文件；不手改、不清空真实 `catalog.json`（备份用 `.bak` / `catalog.before-*.json`）。
- 软件写入真实数据的唯一入口是程序自身（`Store` 原子写 + `.bak`）；命令行 `dev/MergeData` 合并前自动备份。
- 发布目录 `release\VideoTag-1.0.0\` 内不允许出现 `data\`；验收时解压到干净临时目录启动，确认 exe 存在且包内无 `data`。
- `release\`、`dist\` 是本地构建产物，可删除；交付物以 `VideoTag-1.0.0-win64.zip` 为准（解压即可运行）。需要重压 zip 或 `-UpdateJar` 时先还原 `release\`：`Expand-Archive VideoTag-1.0.0-win64.zip -DestinationPath release`。
- 外部命令白名单：`VolumeUtil.serial` 仅接受 `^[A-Za-z]:\\?$` 的卷根；`MainFrame.showInExplorer` 必须经 `isSafeExplorerPath` 校验并加引号。

## 发布与验收

1. 改完源码：跑完上面的编译 + 自检 + 单测 + JUnit/pytest。
2. 更新发布包内的 `app\VideoTag.jar`（`release\VideoTag-1.0.0\app\VideoTag.jar`）并同步 `dist\VideoTag\app\VideoTag.jar`（`release\` 缺失时跳过，先按上文还原）。
3. 重新生成 `VideoTag-1.0.0-win64.zip`（`Compress-Archive ... -CompressionLevel Optimal`，约 126 MB / 20 秒）；不要在发布目录带 `data\`。
4. 冷启动验收：解压 zip 到 `%TEMP%` 下新目录 → 断言 `VideoTag.exe` 存在、`data` 不存在 → 启动 exe → 等待主窗口句柄非 0 并截图 → 结束进程、删除临时目录。
5. 推荐直接使用仓库内技能脚本（默认路径已指向 D 盘）：

```powershell
powershell -ExecutionPolicy Bypass -File D:\project\skills\videotag-release\scripts\build-release.ps1 -RepoRoot D:/project/videotag -UpdateJar -WithZip
powershell -ExecutionPolicy Bypass -File D:\project\skills\videotag-release\scripts\verify-release.ps1 `
    -ZipPath D:/project/videotag/VideoTag-1.0.0-win64.zip -ShotDir D:/project/diag/skill-lab/verify-d
```

## 代码约定

- Java 21、UTF-8、零第三方依赖；中文界面文案与注释；新增功能同步更新 `README.md` 与 `docs/`。
- 包分层与修改后验证见 `src\AGENTS.md`；模型规则见 `src\videotag\model\AGENTS.md`；存储层细则见 `src\videotag\store\AGENTS.md`；界面层细则见 `src\videotag\ui\AGENTS.md`；测试脚本见 `dev\AGENTS.md`。
- 改代码前先确认没有正在运行的 `VideoTag.exe` / `java` 实例，避免 `out\`、`dist\` 文件被占用。
