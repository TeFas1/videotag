# VideoTag · 期末评审导航

VideoTag 是 Windows 桌面端本地视频标签管理工具：**Java 21 + Swing，运行时零第三方依赖**，面向移动硬盘频繁拔插场景（标签保存在本机、换盘符自动找回）。本仓库同时包含面向期末 AI 评审的完整工程化材料：规格文档、单元测试与覆盖率、Skills、AGENTS.md、review 体系、`.codebuddy/rules` 与四项安全扫描。

> 工作区：`D:\project`（历史遗留的 G 盘工作区已废弃）。所有验证命令在本目录下执行。

## 1. 目录地图

| 路径 | 内容 |
| --- | --- |
| `videotag/` | 主项目：`src/`（36 个 Java 源文件）、`dev/`（12 个开发回归/图形自检程序）、构建脚本、发布产物 `release/`/`dist/`/`VideoTag-1.0.0-win64.zip` |
| `docs/` | 现行规格文档（需求、计划、架构、部署、答辩手册、AI 评审自述） |
| `tests/` | JUnit 5 单元测试（`tests/java`）、pytest 编排/契约/工具测试、固定测试 jar、真实报告（`tests/reports`） |
| `tools/` | 仓库工具：行数统计、引用检查、四类安全扫描、覆盖率门禁 |
| `skills/` | 仓库内技能 `videotag-release`（发布构建与冷启动验收） |
| `review/` | 评审规范、评分标准、8 份检查清单、模板、审计与复评报告 |
| `security/` | 四项安全扫描原始输出与安全扫描报告 |
| `.codebuddy/rules/` | 分模块 AI 代理规则（backend/frontend/testing/docs/security/release） |
| `AGENTS.md` 系列 | 根规则（含硬性不变量）与 13 份模块级规则 |
| `diag/` | 诊断工具与技能实验留档（`skill-lab/`；新验收证据在 `diag/skill-lab/verify-d/`） |

## 2. 8 维度材料入口

| 评分维度 | 分值 | 材料入口 |
| --- | ---: | --- |
| 代码工作量 | 10 | `videotag/src/`（36 文件，有效行 10471）、`python tools/repo_metrics.py`、`security/raw/metrics.txt` |
| 代码测试 | 10 | [tests/README.md](tests/README.md)、[coverage-summary.md](tests/reports/coverage-summary.md)、`tests/scripts/run-java-tests.ps1`、`tests/test_*.py` |
| 规格文档 | 20 | [需求分析](docs/需求分析.md)、[开发计划](docs/开发计划.md)、[架构设计](docs/架构设计.md)、[部署与配置](docs/部署与配置.md)、[答辩手册](docs/答辩手册.md)、[AI评审自述](docs/AI评审自述.md) |
| Skills | 10 | [SKILL.md](skills/videotag-release/SKILL.md)、[skills/AGENTS.md](skills/AGENTS.md)、`skills/videotag-release/scripts/` |
| AGENTS.md | 20 | [AGENTS.md](AGENTS.md)、`videotag/AGENTS.md`、各模块 `AGENTS.md`（共 14 份） |
| review 目录 | 10 | [review/README.md](review/README.md)、[审计与复评报告](review/reports/2026-12-21-audit.md)、`review/standards/`、`review/checklists/` |
| AI 代理配置 | 10 | [.codebuddy/rules/README.md](.codebuddy/rules/README.md)、backend/frontend/testing/docs/security/release 六份规则 |
| 安全扫描 | 10 | [安全扫描报告](security/安全扫描报告.md)、`security/raw/sast.txt`、`security/raw/sca.txt`、`security/raw/secrets.txt`、`security/raw/prompt-injection.txt`、`security/raw/sast-javac-lint.txt` |

## 3. 快速验证命令

```powershell
Set-Location D:\project

# 1) JUnit 5 单元测试 + JaCoCo 覆盖率 + 门槛（57 用例，核心 LINE 78.48%）
powershell -ExecutionPolicy Bypass -File D:\project\tests\scripts\run-java-tests.ps1 -RepoRoot D:\project

# 2) pytest（30 用例）+ tools 覆盖率（92%）
python -m pytest --cov=tools --cov-report=term-missing --cov-report=html:D:\project\tests\reports\pytest-cov

# 3) 工程度量、引用检查与安全四项扫描
python tools/repo_metrics.py
python tools/check_refs.py
python tools/security_scan.py

# 4) 内置自检（22 项通过 / 0 失败，临时数据目录）
java -Dfile.encoding=UTF-8 -Dvideotag.data=%TEMP%\vt-self -cp D:\project\videotag\out videotag.Main --selftest

# 5) 发布包重建 + 冷启动验收（需要桌面图形环境）
powershell -ExecutionPolicy Bypass -File D:\project\skills\videotag-release\scripts\build-release.ps1 -RepoRoot D:/project/videotag -UpdateJar -WithZip
powershell -ExecutionPolicy Bypass -File D:\project\skills\videotag-release\scripts\verify-release.ps1 -ZipPath D:/project/videotag/VideoTag-1.0.0-win64.zip -ShotDir D:/project/diag/skill-lab/verify-d
```

（`-ShotDir` 输出到 `diag/skill-lab/verify-d`，避免覆盖 `diag/skill-lab/` 下的历史验收截图与摘要。）

## 4. 真实指标（2026-12-21 实测）

| 指标 | 实测结果 | 证据 |
| --- | --- | --- |
| 产品源码 | 36 个 Java 文件，总行 12203 / 空行 1227 / 注释 505 / **有效行 10471** | `security/raw/metrics.txt` |
| 全仓有效代码（源码+dev+测试+工具+技能） | 由 `python tools/repo_metrics.py` 输出（72 个文件，有效行 14823） | `security/raw/metrics.json` |
| 发布包重复源码 | 已清理 `release/VideoTag-1.0.0/` 下 `src/`、`dev/` 48 个文件 | `videotag/release/VideoTag-1.0.0/` |
| JUnit 5 | **57 个用例全部通过**（0 失败/0 跳过） | `tests/reports/junit-console.log` |
| 核心覆盖率（model+store） | LINE **78.48%**（959/1222）· BRANCH 63.66% · METHOD 78.05% | `tests/reports/jacoco-core.xml` |
| 全量覆盖率（含 Swing UI） | LINE 12.79%（965/7546），口径与 waiver 见覆盖率摘要 | `tests/reports/coverage-summary.md` |
| pytest | **30 个用例全部通过**；`tools/` 覆盖率 **92%**（551 语句，45 未覆盖） | `tests/reports/pytest-cov/index.html` |
| 内置自检 | 22 项通过 / 0 失败，退出码 0 | `tests/test_selftest_cli.py`、`diag/skill-lab/verify-d/build-release.log` |
| dev 回归 | SyncTest / TransferTest / TagApplyTest 全部 `ALL PASS` | `diag/skill-lab/verify-d/build-release.log` |
| 安全扫描 | 四类扫描 **HIGH=0**：SAST 8（MEDIUM 2/LOW 6）、SCA 11 INFO、密钥 0、提示词注入 0 | `security/raw/`、`security/安全扫描报告.md` |
| 引用检查 | `check_refs.py` PASS：0 悬空引用、0 未豁免旧盘符 | `python tools/check_refs.py` |
| 发布冷启动验收 | 5 条断言全 `[OK]`，耗时 10.3 s，退出码 0；zip 126.19 MB，无 `data/` | `diag/skill-lab/verify-d/verify-summary.txt`、`diag/skill-lab/verify-d/fig2-coldstart-result.png` |

## 5. 评审与使用建议

- 先读 [review/reports/2026-12-21-audit.md](review/reports/2026-12-21-audit.md) 了解改造前 38 分审计（16 项问题）与改造后 8 维度复评对比；
- 再按 [docs/答辩手册.md](docs/答辩手册.md) 的命令顺序复跑演示；
- 修改代码前遵循根 [AGENTS.md](AGENTS.md) 的硬性不变量，并按任务加载 `.codebuddy/rules/` 对应规则；
- 完整规格以 [docs/需求分析.md](docs/需求分析.md) 与 [docs/架构设计.md](docs/架构设计.md) 为准；`videotag/plan.md`、`videotag/test.md` 为 Round 3 历史留档。
