# AGENTS.md · 存储与数据层（src/videotag/store）

本文件约束 `D:\project\videotag\src\videotag\store\` 下的代码。上级规则见 `..\AGENTS.md`，项目总则见 `..\..\..\AGENTS.md`。

## 类职责

| 文件 | 职责 |
| --- | --- |
| `Json.java` | 极简 JSON 读写（解析深度上限 `MAX_DEPTH = 256`，超限抛 `IllegalArgumentException`），解析结果为 Map / List / String / Long / Double / Boolean / null，禁止引入第三方 JSON 库 |
| `Store.java` | `catalog.json` 的加载与保存：原子写入、保留 `.bak`、记录超过 1500 条自动紧凑输出 |
| `Scanner.java` | 只读扫描媒体库目录，发现视频文件与子目录 |
| `LibraryService.java` | 把逻辑库解析成当前真实磁盘路径；硬盘不在时返回 null（离线） |
| `LibrarySync.java` | 刷新对齐记录：移动/改名保留标签，删除清理，新增建记录 |
| `TagOps.java` | 标签补丁唯一入口：批量打标、文件夹规则、拖到大类共用同一套语义 |
| `DataTransfer.java` | 导出全部数据；导入时合并或替换本机数据 |
| `Thumbs.java` | 调用 ffmpeg 抽帧生成 360p 缩略图并缓存；没有 ffmpeg 时用占位图 |
| `VolumeUtil.java` | 读取卷序列号与相对卷根路径，用于硬盘换盘符后找回媒体库；`serial` 先校验卷根 `^[A-Za-z]:\\?$`，不合法直接返回 null 不启动进程 |

## 硬约束（数据安全优先）

1. **所有 catalog 写入必须经过 `Store`**：原子写入并保留 `catalog.json.bak`，不要在别处直接写 `catalog.json`。
2. **先备份再破坏性操作**：替换/合并导入前写 `catalog.before-import-<时间>.json`；`dev/MergeData` 合并前写 `catalog.before-merge-<时间>.json`。
3. **导入只读源文件**：`DataTransfer` 绝不修改用户选择的导出文件，允许反复导入同一份。
4. **视频文件只读**：扫描、抽帧、读封面都不写入视频所在目录（唯一例外是库根目录的隐藏标记文件 `.videotag.id`，且删除它不影响使用）。
5. **不覆盖同名文件**：重命名/移动遇到目标已存在时直接拒绝。
6. **路径与盘符解耦**：记录身份是「媒体库 ID + 相对路径」，磁盘定位靠 `.videotag.id` → 卷序列号 + 相对卷路径 → 目录路径依次认回。
7. **离线库一律跳过同步**：不清理、不改写硬盘不在场的库记录，标签仍可浏览和编辑。
8. **只在候选唯一时认领**：`LibrarySync` 指纹匹配顺序为 相对路径 → 文件名+大小 → 大小+修改时间 → 唯一文件名 → 唯一大小；有歧义就新建记录，不猜。
9. **标签语义集中在 `TagOps`**：一级/二级「有值就替换，null 表示不修改」；三级只增不减（保留原有其他三级）。文件夹规则、拖拽打标、批量打标都不要另写一套。
10. **合并语义**：标签按「级别 + 名称」去重；一级/二级本机优先、三级取并集、收藏取或、备注本机为空才取；界面设置（settings）不被导入覆盖。
11. **零第三方依赖**：只用 JDK 21 标准库；不要为 JSON、文件锁、哈希等引入外部 jar。
12. **编码**：源码与写出文件统一 UTF-8。
13. **JSON 深度上限**：解析嵌套对象/数组超过 256 层必须抛 `IllegalArgumentException`，防止恶意输入导致 `StackOverflowError`。
14. **外部命令参数白名单**：`VolumeUtil.serial` 只接受 `^[A-Za-z]:\\?$` 的卷根；不合法时不得调用 `cmd /c vol`。
15. **扫描边界**：`Scanner.isVideo` 要求扩展名匹配且文件名含非空主名（`.mp4` 这类隐藏名不算视频）；只读扫描并跳过隐藏/系统/忽略目录。

## 改动后必须验证

在 `D:\project\videotag` 下执行（测试数据用临时目录，禁止指向真实 `dist\VideoTag\data`）：

```powershell
# 编译 src（参数文件必须无 BOM）
$sources = Get-ChildItem src -Recurse -File -Filter *.java | ForEach-Object { $_.FullName }
[IO.File]::WriteAllLines("$env:TEMP\vt_src.txt", $sources, (New-Object System.Text.UTF8Encoding($false)))
javac -encoding UTF-8 -d out "@$env:TEMP\vt_src.txt"

# 内置自检：判据「自检结果：通过 22 项，失败 0 项」，失败时退出码非 0
$d = Join-Path $env:TEMP 'vt-selftest-data'
Remove-Item $d -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $d | Out-Null
java "-Dvideotag.data=$d" "-Dfile.encoding=UTF-8" -cp out videotag.Main --selftest
```

- 改 `LibrarySync` / `Scanner` / `Store` / `VolumeUtil`：加跑 `SyncTest`（判 `ALL PASS`）。
- 改 `DataTransfer`：加跑 `TransferTest`（判 `ALL PASS`）。
- 改 `TagOps`：加跑 `TagApplyTest`（判 `ALL PASS`）。
- 单元测试（工作区根执行）：`powershell -ExecutionPolicy Bypass -File D:\project\tests\scripts\run-java-tests.ps1 -RepoRoot D:\project`（JUnit 5 + JaCoCo，核心覆盖率门槛 LINE ≥ 60%）。
- 改 `VolumeUtil`/`Json`/`Scanner`/`TagOps`/`LibrarySync`/`DataTransfer`/`Store` 后同步 `tests/java/videotag/store/` 下对应 `*Test.java` 并重新运行。
- 测试编译与运行方式见 `..\..\..\dev\AGENTS.md`。
- 不要削弱或删除 `SelfTest` 现有用例来让测试通过；新行为要补用例。
