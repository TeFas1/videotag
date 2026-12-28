# AGENTS.md · 源码总则（src/）

本文件约束 `D:\project\videotag\src\` 下的全部源码。项目总则见 `..\AGENTS.md`。

## 包结构与职责

```
src\videotag\
├─ Main.java          程序入口（Swing 启动；--selftest 跑无界面自检）
├─ SelfTest.java      内置自检（22 项，覆盖持久化、扫描、离线判定、换盘符找回等）
├─ model\             7 个数据类：AppData、Tag、VideoItem、Library、CollectionDef、FolderTagRule、Settings
├─ store\             9 个存储/数据类：Json、Store、Scanner、LibraryService、LibrarySync、TagOps、DataTransfer、Thumbs、VolumeUtil
└─ ui\                18 个界面类：主窗口、主题、卡片、详情、打标、文件夹浏览、选择器、弹窗等
```

- `model` 是纯数据模型，只放字段与简单判断，不读写文件、不碰 Swing。
- `store` 负责持久化、扫描、同步、标签补丁与导入导出，不依赖 `ui`。
- `ui` 只通过 `store` 与 `model` 读写数据，不直接读写 `catalog.json`。
- 下级细则：`model\AGENTS.md`、`store\AGENTS.md`、`ui\AGENTS.md`。
- 性能/安全约束：`Json` 解析深度上限 256；`VolumeUtil.serial` 卷根白名单校验；`MainFrame.isSafeExplorerPath` 校验 explorer 路径。

## 通用硬约束

1. **零第三方依赖**：只用 JDK 21 标准库，不引入任何外部 jar / 构建工具；`javac` 直接可编译。
2. **编码 UTF-8**：所有 `.java` 用 UTF-8 保存；编译加 `-encoding UTF-8`；界面文案与注释用中文。
3. **不改用户文件**：扫描、抽帧、读封面只读；不删除视频文件；不覆盖同名文件。
4. **写入走 Store**：任何 catalog 变更最终经 `Store.save`（原子写 + `.bak`），不另写持久化逻辑。
5. **标签语义走 TagOps**：一级/二级「有值替换、null 不改」，三级只增不减；不要在各处重复实现。
6. **路径身份**：视频记录 = 媒体库 ID + 相对路径，与盘符无关；不要用绝对路径作为记录主键。
7. **Swing 线程**：界面更新在 EDT；后台任务用工作线程并在完成后切回 EDT。

## 修改后必须验证

在 `D:\project\videotag` 下执行：

```powershell
# 1) 全量编译（参数文件必须无 BOM，UTF8Encoding($false) 才不带 BOM）
$sources = Get-ChildItem src -Recurse -File -Filter *.java | ForEach-Object { $_.FullName }
[IO.File]::WriteAllLines("$env:TEMP\vt_src.txt", $sources, (New-Object System.Text.UTF8Encoding($false)))
javac -encoding UTF-8 -d out "@$env:TEMP\vt_src.txt"

# 2) 内置自检（用临时数据目录，不要指向真实 data）
$d = Join-Path $env:TEMP 'vt-selftest-data'
Remove-Item $d -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $d | Out-Null
java "-Dvideotag.data=$d" "-Dfile.encoding=UTF-8" -cp out videotag.Main --selftest
```

- 编译判据：退出码 0、无错误输出。
- 自检判据：最后一行「自检结果：通过 22 项，失败 0 项」，且退出码 0。不要靠删改 `SelfTest` 用例让测试变绿；新增行为要补用例。
- 按改动范围加跑对应测试（均在 `D:\project\videotag` 下，先编译 dev 到 `outdev`，详见 `..\dev\AGENTS.md`）：
  - 改 `store` 的同步/扫描/存储 → `SyncTest`（`ALL PASS`）、`SyncUiTest`（`SYNC UI PASS`）
  - 改 `DataTransfer` → `TransferTest`（`ALL PASS`）
  - 改 `TagOps` 或打标相关 → `TagApplyTest`（`ALL PASS`）
  - 改界面 → `Shot6`（全部 `[ OK ]`）并检查 `s6-*.png`
- 单元测试（工作区根执行）：
  - JUnit 5 + JaCoCo：`powershell -ExecutionPolicy Bypass -File D:\project\tests\scripts\run-java-tests.ps1 -RepoRoot D:\project`（57 用例全绿、核心 LINE ≥ 60%）；
  - pytest 契约/自检/工具：`python -m pytest`（含 `tests/test_selftest_cli.py`、`tests/test_repo_docs.py`）；
  - 改 `model` 字段时同步 `tests/java/videotag/model/ModelTest.java`；改 `VolumeUtil`/`Json`/`MainFrame` 安全校验时同步 `tests/java/videotag/store/VolumeUtilTest.java`、`JsonTest.java`、`tests/java/videotag/ui/ExplorerPathTest.java`。
