# 已踩过的坑（Windows + PowerShell 5.1 + JDK 21）

每条都带「现象 → 原因 → 处理」，按现象检索即可。

## 1. javac 参数文件带 BOM

- 现象：`javac : 错误: 无效文件名: ?D:\project\videotag\src\videotag\Main.java`，退出码 2。
- 原因：PowerShell 5.1 的 `Set-Content -Encoding UTF8` 会写 BOM，`@argfile` 第一行带不可见字符。
- 处理：

```powershell
[IO.File]::WriteAllLines($argFile, $lines, (New-Object System.Text.UTF8Encoding($false)))
```

## 2. jar 不在 PATH

- 现象：`无法将"jar"项识别为 cmdlet、函数、脚本文件或可运行程序的名称`。
- 原因：本机 `javapath` 目录只放了 `java.exe`/`javac.exe` 垫片，没有 `jar.exe`。
- 处理：用 JDK 全路径，或按下面顺序解析：

```powershell
$jar = 'C:\Program Files\Java\jdk-21\bin\jar.exe'
if (-not (Test-Path $jar)) { $jar = Join-Path $env:JAVA_HOME 'bin\jar.exe' }
```

## 3. PowerShell 拆坏 -D 参数

- 现象：`错误: 找不到或无法加载主类 .encoding=UTF-8`。
- 原因：`java -Dstdout.encoding=UTF-8` 中的点号被 PowerShell 当作参数分隔处理。
- 处理：加引号 —— `java "-Dstdout.encoding=UTF-8" ...`。

## 4. 中文输出变成乱码导致判定失败

- 现象：脚本里 `$out -match '失败\s*(\d+)'` 永远不匹配，日志里是 `�Լ�����ͨ�� 22 ��`。
- 原因：子进程按 UTF-8 输出、PowerShell 按控制台代码页解码，中文全毁。
- 处理：① 脚本开头 `[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding($false)`；② 判定不要依赖中文，用退出码 + ASCII 标记（`[ OK ]` / `[FAIL]` / `ALL PASS`）。

## 5. 截图截到别的窗口 / 截图偏移

- 现象：明明启动了 VideoTag，截出来却是 IDE；或截图整体偏移一段。
- 原因：① 窗口未前置；② 进程未声明 DPI 感知，`GetWindowRect` 返回逻辑坐标，而屏幕像素是物理坐标（150% 缩放差 1.5 倍）。
- 处理：`SetProcessDPIAware()` → `ShowWindow(h, 9)` → `SetForegroundWindow(h)` → `Start-Sleep 1200` → `GetWindowRect` → `CopyFromScreen`。见 `scripts/capture-window.ps1`。

## 6. 主窗口句柄为 0

- 现象：`Get-Process VideoTag` 能看到两个进程，其中一个 `MainWindowHandle = 0`。
- 原因：jpackage 的启动器进程先启动，真正的窗口在它拉起的子进程里。
- 处理：按 `Where-Object { $_.MainWindowHandle -ne 0 }` 过滤；不要按 PID 写死。

## 7. 临时目录删不掉

- 现象：`Remove-Item $temp -Recurse -Force` 偶发报「正在被另一进程使用」。
- 原因：刚被杀的进程还持有 exe/jar 文件句柄。
- 处理：`Stop-Process -Force` → `Start-Sleep 2` → 再删；用 `-ErrorAction SilentlyContinue` 并在删除后复查 `Test-Path`，未删掉时打印 WARN 而不是静默。

## 8. 发布包里混进 data

- 现象：解压后发现 `data/catalog.json`，等于把本机媒体库和标签发给别人。
- 原因：曾经在 `release/VideoTag-1.0.0` 里直接运行过 exe，运行时自动建了 `data/`。
- 处理：打包前断言 `Test-Path "$release/data"` 为 False；验证时只在 `%TEMP%` 解压运行，绝不在发布目录里启动 exe。

## 9. PowerShell 5.1 读脚本中文乱码

- 现象：脚本里的中文字符串变成乱码，正则匹配和提示都失效。
- 原因：PS 5.1 对无 BOM 的 `.ps1` 按 ANSI 解码。
- 处理：`.ps1` 存成 **UTF-8 with BOM**：

```powershell
$t = [IO.File]::ReadAllText($p, [Text.Encoding]::UTF8)
[IO.File]::WriteAllText($p, $t, (New-Object System.Text.UTF8Encoding($true)))
```

## 10. 环境没有 pwsh

- 现象：文档里写 `pwsh -File xxx.ps1` 直接报找不到命令。
- 原因：本机只装了 Windows PowerShell 5.1，没有 PowerShell 7。
- 处理：统一用 `powershell -ExecutionPolicy Bypass -File xxx.ps1`。
