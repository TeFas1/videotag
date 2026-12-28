# backend.md · 数据层与存储层规则

**生效范围**：`videotag/src/videotag/model/`、`videotag/src/videotag/store/`。

## 必须

1. **必须保持零第三方运行时依赖**：只允许 `java.*`、`javax.*` 与 `videotag.*` 导入。
   - 检查：`python tools/security_scan.py`（SCA 段 `sca-thirdparty-import` 应为 0）。
2. **必须原子写与备份**：`Store.save` 先写临时文件再替换，已有主文件时保留 `.bak`。
   - 检查：`tests/java/videotag/store/StoreTest.java`（JUnit）。
3. **必须校验外部命令参数**：`VolumeUtil.serial` 仅接受 `^[A-Za-z]:\\?$` 的卷根，不合法直接返回 `null`，不得启动 `cmd /c vol`。
   - 检查：`tests/java/videotag/store/VolumeUtilTest.java` 与 `security/raw/sast.txt`。
4. **必须限制 JSON 解析嵌套深度**（`Json.MAX_DEPTH = 256`），超限抛 `IllegalArgumentException`。
   - 检查：`JsonTest` 深度用例。
5. **必须保持同步与合并语义**：`DataTransfer.mergeInto` 中 L1/L2 本机优先、L3 取并集、settings 不被覆盖；`LibrarySync` 歧义时不得认领。
   - 检查：`LibrarySyncTest`、`DataTransferTest`、`TagOpsTest`。

## 禁止

- **禁止**修改或删除用户媒体目录中的文件；存储层只读写应用数据目录（`-Dvideotag.data` / `%APPDATA%\VideoTag`）。
- **禁止**把 `settings`、收藏、备注在导入合并时用远端覆盖本机（除非用户显式选择「替换导入」）。
- **禁止**在 `model` 包引入 `store`/`ui` 依赖（依赖方向只能 `ui → store → model`）。
- **禁止**用注释或空壳代码刷行数。

## 检查方式

```powershell
powershell -ExecutionPolicy Bypass -File D:\project\tests\scripts\run-java-tests.ps1 -RepoRoot D:\project
java -Dvideotag.data=%TEMP%\vt-self -cp D:\project\videotag\out videotag.Main --selftest
python tools/security_scan.py
```

## 违反处理

视为 P0/P1 缺陷（数据安全类为 P0），立即修复并重跑 JUnit、`--selftest` 与安全扫描，在评审报告问题清单登记。
