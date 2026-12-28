# release.md · 发布与打包规则

**生效范围**：`videotag/release/`、`videotag/dist/`、`VideoTag-1.0.0-win64.zip`、`skills/videotag-release/`。

**产物口径**：`videotag/release/`、`videotag/dist/` 是本地构建产物（可选，默认不随仓库保留、可删），删除不影响源码运行与任何测试；交付物是 `VideoTag-1.0.0-win64.zip`。删除后需要更新发布 jar 或重压 zip 时先还原：在 `videotag` 目录执行 `Expand-Archive VideoTag-1.0.0-win64.zip -DestinationPath release`，或重跑 `build-exe.bat` 重建 `dist/`。

## 必须

1. **必须同步发布 jar**：改动 `src/` 后按 `skills/videotag-release/scripts/build-release.ps1 -UpdateJar` 更新 `release/VideoTag-1.0.0/app/VideoTag.jar`，并保持 `dist/VideoTag/app/VideoTag.jar` 字节一致。
2. **必须保证 zip 不含运行时数据**：打包前断言 `release/VideoTag-1.0.0/data` 不存在；`VideoTag-1.0.0-win64.zip` 解压后不得出现 `data/`。
   - 检查：`verify-release.ps1` 的「不包含 data 目录」断言为 `[OK]`。
3. **必须冷启动验收**：重压 zip 后运行 `verify-release.ps1 -ZipPath ... -ShotDir D:/project/diag/skill-lab`，确认 `VideoTag.exe` 存在、主窗口启动、截图非空、临时目录已清理、退出码 0。
4. **必须清理重复源码**：`release/VideoTag-1.0.0/` 只保留可运行产物（`app/`、`runtime/`、`VideoTag.exe` 等），不保留 `src/`、`dev/` 的源码副本。
5. **必须记录验收证据**：新日志与 `verify-summary.txt` 使用 D 盘路径；历史 g 盘日志保留并标注为迁移前留档（`diag/AGENTS.md`）。

## 禁止

- **禁止**把本机 `data/`、`catalog.json`、用户媒体文件或 `%APPDATA%\VideoTag` 内容打进发布包。
- **禁止**在 `VideoTag.exe` 运行时覆盖 jar（先关闭进程）。
- **禁止**在发布目录新建 `AGENTS.md` 或放置测试源码。
- **禁止**跳过 `--selftest` 与 dev 回归直接宣称发布包可用。

## 检查方式

```powershell
powershell -ExecutionPolicy Bypass -File D:\project\skills\videotag-release\scripts\build-release.ps1 -RepoRoot D:/project/videotag -UpdateJar -WithZip
powershell -ExecutionPolicy Bypass -File D:\project\skills\videotag-release\scripts\verify-release.ps1 -ZipPath D:/project/videotag/VideoTag-1.0.0-win64.zip -ShotDir D:/project/diag/skill-lab
```

## 违反处理

P0 发布阻断：zip 含 `data/`、exe 无法启动或 jar 未同步时必须停止交付，修复并重新验收。
