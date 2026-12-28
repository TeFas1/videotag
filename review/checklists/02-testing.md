# 清单 02 · 代码测试（10 分）

## 检查目标

确认存在真实单元测试框架、真实断言、失败非 0 退出、覆盖率报告与门槛，且测试使用隔离数据目录。

## 检查步骤

1. 运行 Java 测试与覆盖率主流程：
   ```powershell
   powershell -ExecutionPolicy Bypass -File D:\project\tests\scripts\run-java-tests.ps1 -RepoRoot D:\project
   ```
   确认：退出码 0；JUnit 找到并全部通过（当前 57 个）；`[gate] PASS`。
2. 检查覆盖率真实数字（`tests/reports/coverage-summary.md`）：
   - 核心（`videotag.model` + `videotag.store`）LINE 78.48%（959/1222），BRANCH 63.66%，METHOD 78.05%，INSTRUCTION 79.80%；
   - 全量 `videotag.*` LINE 约 12.79%（含未由无头单测覆盖的 Swing UI 与启动类），如实记录并写明 waiver。
3. 运行 Python 测试与 `tools/` 覆盖率：
   ```powershell
   python -m pytest --cov=tools --cov-report=term-missing --cov-report=html:tests/reports/pytest-cov
   ```
   确认：pytest 全绿；`tools/` 覆盖率 ≥ 60%。
4. 运行内置自检（临时数据目录）：
   ```powershell
   java -Dfile.encoding=UTF-8 -Dvideotag.data=%TEMP%\vt-review -cp D:\project\videotag\out videotag.Main --selftest
   ```
   确认：22 项 `[ OK ]`、0 个 `[FAIL]`、退出码 0；结束后删除临时目录。
5. 检查失败退出码：`videotag/dev/SyncUiTest.java`、`Shot6.java`、`Shot7.java` 失败时 `System.exit(1)`；抽查 JUnit 失败用例并非被忽略。
6. 核对三层测试文档：`tests/README.md` 说明单元测试 / 契约集成（`--selftest`、`SyncTest`/`TransferTest`/`TagApplyTest`）/ 图形自检（`SyncUiTest`、`Shot6`、`Shot7`）及运行环境要求。

## 通过标准

- [ ] JUnit 测试全部通过且失败时非 0 退出
- [ ] 核心 LINE ≥ 60%（实测 78.48%），报告中有 JaCoCo XML/HTML/CSV
- [ ] pytest 全部通过，`tools/` 覆盖率 ≥ 60%
- [ ] `--selftest` 22/0；dev 三测 `ALL PASS`
- [ ] 测试全部使用临时数据目录，不触碰真实用户数据

## 证据

- `tests/reports/junit-console.log`、`tests/reports/junit/TEST-*.xml`
- `tests/reports/jacoco-core.xml`、`tests/reports/jacoco-all.xml`、`tests/reports/coverage-summary.md`
- `tests/reports/pytest-cov/index.html`
