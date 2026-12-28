# AGENTS.md · 测试体系（tests/）

本目录包含 JUnit 5 单元测试、pytest 编排/契约/工具测试、固定测试依赖 jar 与真实报告。上级规则见 `..\AGENTS.md`，测试执行规则见 `.codebuddy/rules/testing.md`。

## 目录职责

| 路径 | 说明 |
| --- | --- |
| `java/videotag/model/` | 纯模型与默认值测试（`ModelTest`） |
| `java/videotag/store/` | 核心逻辑测试：`JsonTest`、`StoreTest`、`TagOpsTest`、`LibrarySyncTest`、`DataTransferTest`、`ScannerTest`、`VolumeUtilTest` |
| `java/videotag/ui/` | `ExplorerPathTest`（explorer 路径校验纯函数） |
| `test_*.py` | pytest：`test_java_unit_suite.py`、`test_selftest_cli.py`、`test_repo_docs.py`、`test_security_scan.py`、`test_skill.py`、`test_audit_tools.py` |
| `conftest.py` | JDK 定位、命令执行、JUnit XML 解析与 JUnit 套件夹具 |
| `scripts/run-java-tests.ps1` | 编译 src/测试 → JUnit + JaCoCo Agent → HTML/XML/CSV 报告 → `tools/coverage_gate.py` |
| `lib/` | 固定版本 jar 与 `README.md`（版本、URL、许可证、SHA-256） |
| `reports/` | 运行产物：JUnit XML、JaCoCo 核心/全量、`coverage-summary.md`、pytest-cov |

## 硬性规则

1. **必须使用真实断言与隔离数据**：JUnit 用 `@TempDir`，CLI 测试用 `-Dvideotag.data=<tmp_path>`；禁止触碰真实用户数据目录。
2. **必须失败非 0 退出**：任何测试失败时 JUnit/pytest/脚本必须返回非 0；禁止吞掉异常或无条件 `exit 0`。
3. **必须同步报告**：测试数、通过数、覆盖率变化后更新 `tests/reports/coverage-summary.md` 与 `review/checklists/02-testing.md` 中的引用，只填真实输出。
4. **禁止修改测试依赖来源不明**：新增 jar 必须更新 `tests/lib/README.md` 并记录 SHA-256；`pip install` 版本固定到 `requirements-dev.txt`。
5. **禁止削弱测试掩盖缺陷**：测试失败先判断是产品缺陷还是测试预期错误；产品缺陷优先修产品并补回归用例。
6. **必须保持脚本编码正确**：`scripts/run-java-tests.ps1` 含中文，保存为 UTF-8 with BOM；`javac` 参数文件无 BOM。
7. **测试文件变动后**：至少运行 `python -m pytest tests/test_audit_tools.py -q` 与 JUnit 脚本；覆盖率门槛为核心 LINE ≥ 60%、tools ≥ 60%。

## 检查方式

```powershell
powershell -ExecutionPolicy Bypass -File D:\project\tests\scripts\run-java-tests.ps1 -RepoRoot D:\project
python -m pytest --cov=tools --cov-report=term-missing --cov-report=html:D:\project\tests\reports\pytest-cov
```

## 违反处理

测试造假、删改用例或污染真实数据按 P0 处理；报告与真实结果不一致按 P1 处理。
