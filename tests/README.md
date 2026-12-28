# tests/ · 测试说明与运行手册

本目录是 VideoTag 的测试基础设施。产品运行时不依赖这里的任何 jar 或 Python 包。

## 三层测试

| 层级 | 内容 | 入口 | 运行环境 |
| --- | --- | --- | --- |
| 单元测试 | Java 核心逻辑（model/store）、UI 路径校验纯函数；Python 工具函数 | `tests/java/`、`tests/scripts/run-java-tests.ps1`、`tests/test_audit_tools.py` | JDK 21 + Python 3.13，无头可运行 |
| 契约/集成 | `--selftest` 22 项、文档/技能/安全契约、JUnit 结果契约 | `tests/test_selftest_cli.py`、`test_repo_docs.py`、`test_skill.py`、`test_security_scan.py`、`test_java_unit_suite.py` | 同上 |
| 图形自检与 dev 回归 | `SyncTest`/`TransferTest`/`TagApplyTest`（无界面），`SyncUiTest`/`Shot6`/`Shot7`（需要桌面环境） | `videotag/dev/` 与 `skills/videotag-release/scripts/build-release.ps1` | Windows 桌面会话 |

## 依赖与复现

- JUnit 5 / JaCoCo jar 固定在 `tests/lib/`（来源、版本、许可证与 SHA-256 见 `tests/lib/README.md`），无需联网。
- Python 开发依赖见 `requirements-dev.txt`：
  ```powershell
  pip install -r D:\project\requirements-dev.txt
  ```
- 首次运行若 PowerShell 5.1 对中文脚本报解析错，确认 `tests/scripts/run-java-tests.ps1` 为 UTF-8 with BOM（仓库版本已带 BOM）。

## 运行命令

```powershell
# 1) Java 编译 + JUnit + JaCoCo 核心/全量报告 + 覆盖率高门槛
powershell -ExecutionPolicy Bypass -File D:\project\tests\scripts\run-java-tests.ps1 -RepoRoot D:\project

# 2) pytest 全量 + tools 覆盖率
python -m pytest
python -m pytest --cov=tools --cov-report=term-missing --cov-report=html:D:\project\tests\reports\pytest-cov

# 3) 只跑工具单测
python -m pytest tests/test_audit_tools.py -q
```

`run-java-tests.ps1` 的退出码：`0` 全部通过且覆盖率达标；`1` 编译失败；`2` JUnit 失败；`3` JaCoCo 报告失败；`4` 覆盖率低于阈值。

## 当前门槛与实测（2026-12-21）

| 指标 | 门槛 | 实测 | 证据 |
| --- | ---: | --- | --- |
| JUnit 用例 | 全部通过、0 跳过 | 57 个用例，57 通过，0 失败 | `tests/reports/junit-console.log`、`tests/reports/junit/TEST-*.xml` |
| 核心 LINE（`model` + `store`） | ≥ 60% | **78.48%**（959/1222） | `tests/reports/jacoco-core.xml` |
| 核心 BRANCH | 记录 | 63.66%（578/908） | 同上 |
| 核心 METHOD / INSTRUCTION | 记录 | 78.05% / 79.80% | 同上 |
| 全量 LINE（`videotag.*`，含 Swing UI） | 如实记录 | 12.79%（965/7546） | `tests/reports/jacoco-all.xml`、`coverage-summary.md` |
| `tools/` pytest-cov | ≥ 60% | 见 `tests/reports/pytest-cov/` 与 `coverage-summary.md` | `python -m pytest --cov=tools` |
| `--selftest` | 22 通过 / 0 失败 | 22/0，退出码 0 | `tests/test_selftest_cli.py` |
| dev 回归 | 三个 `ALL PASS` | SyncTest / TransferTest / TagApplyTest 全部 `ALL PASS` | `diag/skill-lab/verify-d/build-release.log` |

**覆盖率口径与 waiver**：核心口径聚焦 `videotag.model.* + videotag.store.*` 的可测试业务逻辑；`videotag.ui.*` 与 `Main`/`SelfTest` 依赖 Swing/桌面环境，无头单元测试只覆盖少量纯函数（如 `ExplorerPathTest`），其行为由 `videotag/dev/` 图形自检与人工截图验收覆盖，因此全量 LINE 偏低是如实记录而非隐藏。`LibraryService` 与 `Thumbs` 依赖真实文件系统/外部进程，其分支由 `--selftest`、`SyncTest`/`SyncUiTest` 与 `ProbeFfmpeg` 间接覆盖。

## 测试目录

```
tests/
├─ conftest.py              公共夹具（JDK、命令执行、JUnit XML 解析、JUnit 套件）
├─ test_java_unit_suite.py  JUnit + JaCoCo 契约
├─ test_selftest_cli.py     --selftest 22/0 与临时数据隔离
├─ test_repo_docs.py        文档/需求编号/AGENTS/review/rules/引用完整性
├─ test_security_scan.py    四类扫描 HIGH=0 与报告完整性
├─ test_skill.py            技能 frontmatter/章节/D 盘默认路径
├─ test_audit_tools.py      tools/*.py 单元测试
├─ java/videotag/           JUnit 5 测试源码（9 个类）
├─ lib/                     固定测试 jar 与说明
├─ scripts/run-java-tests.ps1
└─ reports/                 JUnit XML、JaCoCo、coverage-summary、pytest-cov
```
