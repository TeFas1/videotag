# testing.md · 测试规则

**生效范围**：`tests/`、`videotag/dev/`、`tests/scripts/`。

## 必须

1. **必须使用真实断言**：JUnit 用 `org.junit.jupiter.api.Assertions.*`，pytest 用 `assert`；禁止只打印不校验、禁止 `assertTrue(true)` 占位。
2. **必须失败非 0 退出**：JUnit Console、pytest、`dev/SyncUiTest`、`dev/Shot6`、`dev/Shot7` 失败时退出码必须非 0。
   - 检查：`videotag/dev/SyncUiTest.java`、`Shot6.java`、`Shot7.java` 末尾 `System.exit(ok ? 0 : 1)`。
3. **必须数据隔离**：所有测试使用临时数据目录（JUnit `@TempDir`、CLI `-Dvideotag.data=%TEMP%\...`），结束后清理；**禁止**写 `videotag\dist\VideoTag\data`、`release\VideoTag-1.0.0\data` 或 `%APPDATA%\VideoTag`。
4. **必须保持覆盖率门槛**：核心（`videotag.model` + `videotag.store`）LINE ≥ 60%（当前 78.48%）；`tools/` pytest-cov ≥ 60%。
   - 检查：`python tools/coverage_gate.py tests/reports/jacoco-core.xml tests/reports/jacoco-all.xml --core-min 60`。
5. **必须区分三层测试**：单元测试（JUnit/pytest）、集成契约（`--selftest`、`SyncTest`/`TransferTest`/`TagApplyTest`）、图形自检（`SyncUiTest`/`Shot6`/`Shot7`），在 `tests/README.md` 登记。
6. **必须同步报告**：改动测试或覆盖率后重跑并把真实数字写入 `tests/reports/coverage-summary.md`，禁止手填未运行的数字。

## 禁止

- **禁止**跳过或删除失败用例来「变绿」；测试暴露出产品缺陷时优先修产品并补回归用例。
- **禁止**在测试中使用真实用户媒体库、真实 `%APPDATA%` 或网络下载（测试依赖已固定在 `tests/lib/` 与 `requirements-dev.txt`）。
- **禁止**用带 BOM 的参数文件调用 `javac`；写参数文件用 UTF-8 无 BOM。

## 检查方式

```powershell
powershell -ExecutionPolicy Bypass -File D:\project\tests\scripts\run-java-tests.ps1 -RepoRoot D:\project
python -m pytest
python -m pytest --cov=tools --cov-report=term-missing --cov-report=html:tests/reports/pytest-cov
```

## 违反处理

P0 缺陷：任何测试失败或覆盖率低于门槛均阻塞交付，修复并重跑后在报告记录结果。
