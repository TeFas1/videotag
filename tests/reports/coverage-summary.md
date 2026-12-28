# 测试覆盖率摘要（2026-12-21）

本文件记录真实运行结果，数据来自 `tests/reports/jacoco-core.xml`、`tests/reports/jacoco-all.xml` 与 `python -m pytest --cov=tools` 输出；复跑命令：

```powershell
powershell -ExecutionPolicy Bypass -File D:\project\tests\scripts\run-java-tests.ps1 -RepoRoot D:\project
python -m pytest --cov=tools --cov-report=term-missing --cov-report=html:D:\project\tests\reports\pytest-cov
```

## 1. JUnit 5 单元测试

- 用例：57 个，全部通过（0 失败、0 错误、0 跳过）；测试类 9 个（`ModelTest`、`JsonTest`、`StoreTest`、`TagOpsTest`、`LibrarySyncTest`、`DataTransferTest`、`ScannerTest`、`VolumeUtilTest`、`ExplorerPathTest`）。
- 运行范围：`videotag.model.*`、`videotag.store.*`、`videotag.ui.MainFrame.isSafeExplorerPath` 纯函数。
- 原始产物：`tests/reports/junit-console.log`、`tests/reports/junit/TEST-*.xml`。

## 2. JaCoCo 覆盖率

### 2.1 核心范围（`videotag.model` + `videotag.store`）

| 指标 | 覆盖/总数 | 覆盖率 |
| --- | ---: | ---: |
| LINE | 959/1222 | **78.48%** |
| BRANCH | 578/908 | 63.66% |
| METHOD | 128/164 | 78.05% |
| INSTRUCTION | 5508/6902 | 79.80% |

`tools/coverage_gate.py` 门禁：核心 LINE ≥ 60% → **PASS**（实际 78.48%）。

### 2.2 全量范围（`videotag.*`，含 Swing UI）

| 指标 | 覆盖/总数 | 覆盖率 |
| --- | ---: | ---: |
| LINE | 965 / 7546 | 12.79% |
| BRANCH | 590 / 3520 | 16.76% |
| METHOD | 130 / 1054 | 12.33% |
| INSTRUCTION | 5548 / 41278 | 13.44% |

**口径与 waiver 说明**：

- 全量统计包含 `videotag.ui.*`（18 个 Swing 类，约占产品代码行数 76%）与 `Main`/`SelfTest`。这些组件依赖真实桌面窗口与图形事件，无头 JUnit 无法有意义地覆盖；仅 `MainFrame.isSafeExplorerPath` 纯函数由 `ExplorerPathTest` 覆盖。
- Swing UI 行为由 `videotag/dev/` 图形自检与人工截图验收（`Shot6` 生成 `s6-*.png`、`SyncUiTest` 校验 `SYNC UI PASS`），并在 `docs/需求分析.md` 对应 FR 的「验证方式」中登记。
- `LibraryService`（67 行，文件系统/离线解析）与 `Thumbs`（134 行，ffmpeg 子进程与缓存）在核心范围内未直接覆盖，由 `--selftest`（22 项）、`SyncTest`/`SyncUiTest`、`TagApplyTest` 与 `ProbeFfmpeg` 间接验证。
- 不将 UI 行数从分母剔除来抬高数字，核心与全量两套口径同时如实公布。

## 3. Python 侧（pytest / pytest-cov）

- `python -m pytest`：30 个 pytest 用例全部通过（含 JUnit 套件契约、`--selftest` 22/0、文档与 AGENTS 覆盖、技能格式、安全扫描四项、工具函数单测）。
- `tools/` 覆盖率：**92%**（551 条语句，45 条未覆盖）：`check_refs.py` 82%、`coverage_gate.py` 93%、`repo_metrics.py` 95%、`security_scan.py` 96%；HTML 报告位于 `tests/reports/pytest-cov/index.html`，门禁要求 ≥ 60%。

## 4. 其他验证证据

| 验证 | 结果 | 证据 |
| --- | --- | --- |
| `Main --selftest`（临时数据目录） | 22 项 `[ OK ]`，0 `[FAIL]`，退出码 0 | `tests/test_selftest_cli.py`、`diag/skill-lab/verify-d/build-release.log` |
| dev 回归（SyncTest / TransferTest / TagApplyTest） | 全部 `ALL PASS` | `diag/skill-lab/verify-d/build-release.log` |
| 发布冷启动验收 | 5 条断言全 `[OK]`，退出码 0，10.3 s，无 `data/` | `diag/skill-lab/verify-d/verify-summary.txt`、`diag/skill-lab/verify-d/fig2-coldstart-result.png` |
