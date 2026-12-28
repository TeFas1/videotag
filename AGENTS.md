# AGENTS.md · 工作区根（D:\project）

本文件是 `D:\project` 工作区的总规则；进入子目录时同时遵守下级 `AGENTS.md` 与 `.codebuddy/rules/` 中对应模块规则。

## 工作目录与语言

- **只在 `D:\project` 读写**。历史遗留的 G 盘工作区已废弃：不得读取、写入或在文档/脚本中引用旧盘符路径（历史实验日志按 `diag/AGENTS.md` 仅作留档并列入检查豁免）。
- 交流与文档使用中文；命令中的路径使用 Windows 形式 `D:\project\...`，文档相对路径使用 `/`。

## 硬性不变量（违反即缺陷，按 P0 缺陷处理）

1. **用户数据只读**：不得修改、清空或覆盖真实用户数据：`videotag/dist/VideoTag/data/`、`videotag/release/VideoTag-1.0.0/` 下的 data 目录（这两处是本地构建产物，默认不随仓库保留、可删；若存在则只读）与 `%APPDATA%/VideoTag`；任何测试、自检、演示必须使用临时数据目录（`-Dvideotag.data=%TEMP%\...` 或 JUnit `@TempDir`），结束后清理。
2. **零第三方运行时依赖**：`videotag/src` 只允许导入 `java.*`、`javax.*`、`videotag.*`；测试依赖仅限 `tests/lib/` 与 `requirements-dev.txt`，不得进入发布包或 `videotag/release/VideoTag-1.0.0/app/VideoTag.jar`（发布目录重建后同样适用）。
3. **UTF-8 与参数文件无 BOM**：源码与文档用 UTF-8；调用 `javac` 的 `@参数文件` 必须无 BOM（`UTF8Encoding($false)`）；含中文的 PowerShell 5.1 脚本保存为 UTF-8 with BOM。
4. **测试真实且失败非 0 退出**：JUnit/pytest/`--selftest`/`dev` 脚本必须有真实断言与判据；失败时必须非 0 退出；禁止跳过、删除或削弱用例来让测试变绿，禁止虚报测试数/覆盖率。
5. **禁止硬编码密钥与危险执行**：不得写入密码、token、私钥；禁止 `Runtime.exec` 与拼接 shell；外部进程只用参数列表型 `ProcessBuilder` 并前置校验（卷根白名单、explorer 路径校验）。
6. **文档引用必须真实可解析**：Markdown 链接与行内代码路径必须指向存在的文件/目录；不得引用已删除的 `ProbeWidth` 或未生成的截图；`python tools/check_refs.py` 必须 PASS。
7. **禁止引用旧盘符**：活动文档、脚本、规则、技能中统一使用 `D:/project` / `D:\project`，不得出现废弃的 G 盘路径（历史留档日志仅告警）。
8. **新增目录必须带 AGENTS.md**：任何新增的工程目录/模块须同时新增对应 `AGENTS.md`，并在根目录地图登记。
9. **不删 `.codebuddy` 与验收留档**：`.codebuddy/` 是项目数据（含历史计划）；不得删除 `diag/skill-lab/template-backup.docx`、既有 `fig*.png`、`videotag/s6-*.png`、`videotag/release-test.png` 等留档。
10. **发布包禁止带 data**：`release\VideoTag-1.0.0\` 与 `VideoTag-1.0.0-win64.zip` 不得包含 `data/`、真实媒体库或测试 jar；发布前必须跑冷启动验收。`release\`、`dist\` 是本地构建产物，默认不随仓库保留、可删，交付物以 `VideoTag-1.0.0-win64.zip` 为准；需要时用 `build-exe.bat` 重建 `dist`，或把 zip 解压回 `videotag\release\` 还原。

## 目录地图

| 路径 | 内容 | 下级规则 |
| --- | --- | --- |
| `videotag\` | VideoTag 主项目：Java 21 + Swing 桌面应用（36 个源文件，有效行约 1.04 万），含 `src\`、`dev\`、发布产物与 round3 历史文档 | `videotag\AGENTS.md` |
| `docs\` | 现行规格文档：需求分析、开发计划、架构设计、部署与配置、答辩手册、AI 评审自述 | `docs\AGENTS.md` |
| `tests\` | JUnit 5 单元测试（`tests/java/`）、pytest 编排/契约/工具测试、固定测试 jar、真实报告（`tests/reports/`） | `tests\AGENTS.md` |
| `tools\` | 仓库工程工具（Python 标准库）：`repo_metrics.py`、`check_refs.py`、`security_scan.py`、`coverage_gate.py` | `tools\AGENTS.md` |
| `skills\` | 随仓库交付的技能：`skills/videotag-release/`（发布构建与冷启动验收） | `skills\AGENTS.md` |
| `review\` | 评审体系：规范、评分标准、8 份清单、模板、审计与复评报告 | `review\AGENTS.md` |
| `security\` | 四类安全扫描原始输出（`security/raw/`）与安全扫描报告 | `security\AGENTS.md` |
| `.codebuddy\rules\` | AI 代理分模块可执行规则（backend/frontend/testing/docs/security/release） | `.codebuddy\rules\README.md` |
| `.codebuddy\plans\` | IDE 历史计划文件（历史留档），**不要删除 `.codebuddy`** | `.codebuddy\plans\README.md` |
| `diag\` | 诊断工具与技能实验证据（`skill-lab\`） | `diag\AGENTS.md` |
| `技能实验-行动指南.md` / `实验-使用与创建技能skill.docx` | 技能实验行动指南与作业文档 | — |

## 按需加载

- 完整评审或改稿前：读 `review/README.md` 的按需加载表，选择对应清单与 `.codebuddy/rules/` 规则。
- 改后端/数据层：`.codebuddy/rules/backend.md` + `videotag/src/videotag/store/AGENTS.md` + `videotag/src/videotag/model/AGENTS.md`。
- 改界面：`.codebuddy/rules/frontend.md` + `videotag/src/videotag/ui/AGENTS.md`。
- 改测试/文档/安全/发布：分别加载 `.codebuddy/rules/testing.md`、`docs.md`、`security.md`、`release.md`。

## 改动后的验证入口

```powershell
# 1) Java 单体测试 + 覆盖率 + 门禁（JUnit 5 + JaCoCo）
powershell -ExecutionPolicy Bypass -File D:\project\tests\scripts\run-java-tests.ps1 -RepoRoot D:\project

# 2) pytest（契约/工具/技能/文档）+ tools 覆盖率
python -m pytest --cov=tools --cov-report=term-missing --cov-report=html:D:\project\tests\reports\pytest-cov

# 3) 行数、引用、安全四项扫描
python tools/repo_metrics.py
python tools/check_refs.py
python tools/security_scan.py

# 4) 发布包重建与冷启动验收（改动源码或发布材料后）
powershell -ExecutionPolicy Bypass -File D:\project\skills\videotag-release\scripts\build-release.ps1 -RepoRoot D:/project/videotag -UpdateJar -WithZip
powershell -ExecutionPolicy Bypass -File D:\project\skills\videotag-release\scripts\verify-release.ps1 -ZipPath D:/project/videotag/VideoTag-1.0.0-win64.zip -ShotDir D:/project/diag/skill-lab/verify-d
```

- 改 `videotag` 代码：按 `videotag\AGENTS.md` 跑编译、`Main --selftest`（22 项通过、0 失败）与对应 dev 单测。
- 改 `diag` 留档或作业文档：确认原文件已备份，证据文件名与 `diag\AGENTS.md` 一致。
