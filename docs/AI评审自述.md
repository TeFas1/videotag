# 期末 AI 评审自述

本文件按评审要求汇总题目需求映射、真实统计数据、文档/技能/规则清单、安全四项证据与测试亮点。所有数字均来自 2026-12-21 实际命令输出，原始产物位置随文标注。

## 1. 题目需求逐条映射

| 评分维度 | 要求 | 本项目交付 | 证据路径 |
| --- | --- | --- | --- |
| 代码工作量（10） | 真实代码、结构清晰、无灌水、口径可复核 | Java 21 + Swing 产品源码 36 个文件、有效行 10471；`ui/store/model` 分层；release 去除重复源码；`.gitignore` 与统计工具 | `security/raw/metrics.txt`、`videotag/src/`、`tools/repo_metrics.py` |
| 代码测试（10） | 真单元测试框架、真实断言、失败非 0、覆盖率报告 | JUnit 5 9 个测试类 57 用例；pytest 30 用例；JaCoCo 核心 LINE 78.48%、全量如实 12.79%；`tools/` 覆盖 92%；dev 三个脚本失败退出 1 | `tests/reports/coverage-summary.md`、`tests/reports/jacoco-core.xml`、`tests/reports/pytest-cov/index.html` |
| 规格文档（20） | 需求/计划/架构/部署四类规格 + 验收映射 + 索引 | `docs/` 6 份文档：需求分析（FR-01..15、NFR-01..08，每条含实现模块/验收标准/验证方式）、开发计划（Mermaid gantt+WBS）、架构设计（Mermaid 架构与 5 张时序图+选型对比）、部署与配置、答辩手册、本自述；根 README 导航 | `docs/需求分析.md`、`docs/开发计划.md`、`docs/架构设计.md`、`docs/部署与配置.md`、`README.md` |
| Skills（10） | 至少一个可复用技能，结构完整可运行 | `skills/videotag-release/`：SKILL.md（触发场景/输入/输出/前置条件/流程/成功判据与退出码/边界/失败排查）、3 个 PowerShell 脚本、3 份参考文档、`skills/AGENTS.md`；默认路径 D 盘；`tests/test_skill.py` 通过 | `skills/videotag-release/SKILL.md`、`skills/videotag-release/scripts/` |
| AGENTS.md（20） | 根与模块级规则、硬性不变量、可执行 | 根 `AGENTS.md` 10 条硬性不变量（违反即缺陷）+ 目录地图 + 按需加载；13 份模块级 AGENTS：`videotag`、`src`、`model`、`store`、`ui`、`dev`、`diag`、`docs`、`tests`、`review`、`skills`、`security`、`tools`（共 14 份） | `AGENTS.md`、各目录 `AGENTS.md`、`tests/test_repo_docs.py` |
| review 目录（10） | 独立评审体系：规范/分级/清单/模板/报告/按需加载 | `review/README.md`（P0/P1/P2、按需加载表、流程）、`review/standards/`（工程规范、评分标准）、`review/checklists/`（01–08 八份清单）、`review/templates/`（评分表/问题清单/报告）、`review/reports/2026-12-21-audit.md`、`review/AGENTS.md` | `review/README.md`、`review/reports/2026-12-21-audit.md` |
| AI 代理配置（10） | `.codebuddy/rules/` 分模块规则 | README 索引与冲突处理 + `backend.md`、`frontend.md`、`testing.md`、`docs.md`、`security.md`、`release.md`，每条为「必须/禁止 + 检查方式 + 违反处理」 | `.codebuddy/rules/README.md` 及各规则文件 |
| 安全扫描（10） | 可复现扫描工具 + 原始输出 + 四类报告 | `tools/security_scan.py`（标准库，四类扫描）+ `security/raw/` 原始输出 + `security/安全扫描报告.md`（结论/命中/修复/残余风险/限制）+ 3 项真实修复与单测；`HIGH=0` | `security/raw/` 与 `security/安全扫描报告.md` |

## 2. 真实代码行数统计表

口径：有效行 = 总行 − 空行 − 注释行；Java 注释含 `//`、`/* */` 块、`*` 行，Python/PowerShell 含 `#` 行；排除生成物/第三方/重复副本。命令：`python tools/repo_metrics.py`。

| 区域 | 文件数 | 总行 | 空行 | 注释 | 有效行 |
| --- | ---: | ---: | ---: | ---: | ---: |
| 产品源码 `videotag/src` | 36 | 12203 | 1227 | 505 | **10471** |
| 开发测试程序 `videotag/dev` | 12 | 2006 | 232 | 96 | 1678 |
| 诊断工具 `diag` | 1 | 56 | 3 | 0 | 53 |
| JUnit 测试 `tests/java` | 9 | 1210 | 148 | 8 | 1054 |
| pytest 测试 `tests/*.py` | 7 | 555 | 101 | 0 | 454 |
| 仓库工具 `tools/*.py` | 4 | 879 | 108 | 23 | 748 |
| 技能脚本 `skills/**` | 3 | 448 | 71 | 12 | 365 |
| **合计** | **72** | **17357** | **1890** | **644** | **14823** |

产品源码构成：`Main`/`SelfTest` 2 个、`model` 7 个、`store` 9 个、`ui` 18 个，共 36 个 Java 文件。

## 3. 文档清单

| 文档 | 内容 |
| --- | --- |
| `README.md` | 评审导航索引：目录地图、8 维度材料入口、快速验证命令、真实指标表 |
| `docs/需求分析.md` | 背景/干系人/范围；FR-01..FR-15、NFR-01..NFR-08（实现模块/验收标准/验证方式）；题目映射；非目标与假设 |
| `docs/开发计划.md` | M0–M5 里程碑与 Mermaid gantt、WBS 17 项、四轮迭代、风险与回滚、交付物 |
| `docs/架构设计.md` | Mermaid 架构图 + 启动/打标/同步/换盘符/导入导出时序图、模块边界、数据模型与持久化、降级矩阵、6 项技术选型对比 |
| `docs/部署与配置.md` | 环境要求、依赖说明、开发启动、发布包与冷启动验收、数据目录优先级、环境变量对照、降级矩阵、FAQ、安全注意事项 |
| `docs/答辩手册.md` | 3 分钟介绍、15 个追问口径、演示命令顺序、注意事项 |
| `docs/AI评审自述.md` | 本文件 |
| 根 `.env.example` / `.gitignore` | 只列真实 `JAVA_HOME` 并说明运行不读密钥；忽略构建/测试/备份与真实数据目录（当前无 git 仓库） |
| `videotag/README.md` | 主项目用户手册（已补工程导航、测试与降级说明） |
| `videotag/plan.md`、`videotag/test.md` 等 | Round 3 历史过程文档，已标注历史性质并修正路径/悬空引用 |

## 4. 技能清单

| 技能 | 文件 | 验证 |
| --- | --- | --- |
| `videotag-release` | `skills/videotag-release/SKILL.md`；`scripts/build-release.ps1`、`verify-release.ps1`、`capture-window.ps1`；`references/checklist.md`、`pitfalls.md`、`artifact-layout.md`；`skills/AGENTS.md` | `pytest tests/test_skill.py`（3 项通过）；2026-12-21 用仓库内脚本重建 jar/zip 并完成冷启动验收：`diag/skill-lab/verify-d/build-release.log`、`verify-summary.txt`、`fig2-coldstart-result.png` |

## 5. AGENTS.md 与规则清单

- **AGENTS.md（14 份）**：`AGENTS.md`（根）、`videotag/AGENTS.md`、`videotag/src/AGENTS.md`、`videotag/src/videotag/model/AGENTS.md`、`videotag/src/videotag/store/AGENTS.md`、`videotag/src/videotag/ui/AGENTS.md`、`videotag/dev/AGENTS.md`、`diag/AGENTS.md`、`docs/AGENTS.md`、`tests/AGENTS.md`、`review/AGENTS.md`、`skills/AGENTS.md`、`security/AGENTS.md`、`tools/AGENTS.md`。
- **`.codebuddy/rules/`（7 个文件）**：`README.md`、`backend.md`、`frontend.md`、`testing.md`、`docs.md`、`security.md`、`release.md`。
- 校验：`pytest tests/test_repo_docs.py` 检查根不变量、模块覆盖、review/rules 完整性与引用完整性。

## 6. 安全四项证据

| 类别 | 结论 | 命中数 | 证据 |
| --- | --- | --- | --- |
| SAST | 无 HIGH；2 项 MEDIUM 为已校验的受控外部调用，6 项 LOW 已复核 | 8（MEDIUM 2 / LOW 6） | `security/raw/sast.txt`、`security/raw/sast-javac-lint.txt`（91 告警/0 错误） |
| SCA | 运行时零第三方依赖；测试依赖版本与哈希固定；ffmpeg 可选并附声明 | 11 条 INFO | `security/raw/sca.txt`、`tests/lib/README.md`、`videotag/THIRD-PARTY-NOTICES.md` |
| 密钥/凭证 | 0 命中；`.env.example` 仅 `JAVA_HOME` | 0 | `security/raw/secrets.txt` |
| 提示词注入 | 0 命中；AGENTS/rules/skills/docs 均已扫描 | 0 | `security/raw/prompt-injection.txt` |

真实修复：`VolumeUtil` 卷根白名单（防命令参数注入）、`Json` 深度上限 256（防栈溢出）、`MainFrame.isSafeExplorerPath` + 引号参数（explorer 路径注入防护）、dev 脚本失败非 0 退出。复跑：`python tools/security_scan.py`（退出码 0，HIGH=0）与 `pytest tests/test_security_scan.py`。

## 7. 测试与覆盖率高亮数字

- JUnit 5：**57 用例全部通过**；核心（`model` + `store`）LINE **78.48%**（959/1222）、BRANCH 63.66%（578/908）、METHOD 78.05%、INSTRUCTION 79.80%；门禁阈值 LINE ≥ 60% PASS。
- 全量 `videotag.*` LINE 12.79%（965/7546），已如实记录并说明 Swing UI waiver（图形自检与人工截图验证）。
- pytest：**30 用例全部通过**；`tools/` 覆盖率 **92%**（551 语句/45 未覆盖），阈值 ≥ 60%。
- 内置自检：22 项通过 / 0 失败（临时数据目录，退出码 0）。
- dev 回归：SyncTest / TransferTest / TagApplyTest 全部 `ALL PASS`；SyncUiTest/Shot6/Shot7 失败非 0 退出。
- 发布验收：zip 126.19 MB，解压后含 `VideoTag.exe` 且无 `data/`，冷启动截图 2190×1380，耗时 10.3 s，退出码 0，临时目录已清理。
- 引用检查：`python tools/check_refs.py` 通过（0 悬空引用/0 未豁免旧盘符）。

## 8. 结论与未完成/残余项

- 改造前自估 38/100，改造后自估 **96/100**（8 维度明细见 `review/reports/2026-12-21-audit.md`）；自估分最终以课程评审为准。
- 残余风险：Swing UI 无头覆盖有限；`Shot6`/`Shot7`/`SyncUiTest` 本次未全部重跑（依赖桌面环境与人工核对）；`javac -Xlint:all` 仍有 91 条告警仅记录未消除；测试依赖未做在线 CVE 查询；历史留档日志的旧盘符仅作 allowlist 告警；工作区无 git 仓库，未做提交历史审计。
