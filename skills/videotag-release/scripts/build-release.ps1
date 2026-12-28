#requires -version 5.1
<#
.SYNOPSIS
    VideoTag 发布构建：全量编译 -> 自检 -> 单元测试 -> 可选更新发布 jar -> 可选重压 zip。

.DESCRIPTION
    这份脚本把「每次改完代码都要重来一遍」的动作固化下来，成功判据写死在这里，不靠人记：
      1. javac 编译 src 全量通过（参数文件必须无 BOM，否则 javac 报「无效文件名」）；
      2. `Main --selftest` 输出「失败 0 项」；
      3. dev 下的 SyncTest / TransferTest / TagApplyTest 均输出 ALL PASS；
      4. -UpdateJar 时把 out 下的 videotag 包更新进发布包与 dist 副本；
      5. -WithZip 时重压 win64 发布包（约 15 秒）。

    退出码：0 成功 / 1 编译失败 / 2 自检或单测失败 / 3 打包失败

.PARAMETER RepoRoot
    videotag 仓库根目录，默认 D:/project/videotag

.PARAMETER UpdateJar
    更新 release\VideoTag-1.0.0\app\VideoTag.jar 以及 dist\VideoTag\app\ 下的副本

.PARAMETER WithZip
    重新生成 VideoTag-1.0.0-win64.zip

.PARAMETER SkipTests
    只编译，不跑自检与单元测试（快速验证编译用）

.PARAMETER OutLog
    把执行日志同时写入该文件

.EXAMPLE
    .\build-release.ps1 -UpdateJar

.EXAMPLE
    .\build-release.ps1 -UpdateJar -WithZip -OutLog D:/project/diag/skill-lab/build.log
#>
[CmdletBinding()]
param(
    [string]$RepoRoot = 'D:/project/videotag',
    [switch]$UpdateJar,
    [switch]$WithZip,
    [switch]$SkipTests,
    [string]$OutLog
)

$ErrorActionPreference = 'Continue'

# 让 java 输出的中文能被正确解码（否则 PowerShell 会按控制台代码页解析成乱码）
try { [Console]::OutputEncoding = New-Object System.Text.UTF8Encoding($false) } catch { }

$script:lines = New-Object System.Collections.Generic.List[string]
$script:startedAt = Get-Date

function Say([string]$message) {
    $line = ('[{0}] {1}' -f (Get-Date).ToString('HH:mm:ss'), $message)
    $script:lines.Add($line) | Out-Null
    Write-Host $line
}

function Save-Log {
    if (-not $OutLog) { return }
    $dir = Split-Path $OutLog -Parent
    if ($dir -and -not (Test-Path $dir)) { New-Item -ItemType Directory -Force -Path $dir | Out-Null }
    [IO.File]::WriteAllLines($OutLog, $script:lines, (New-Object System.Text.UTF8Encoding($false)))
}

function Fail([int]$code, [string]$message) {
    Say "[FAIL] $message"
    Say ('退出码: {0}  耗时: {1}s' -f $code, [math]::Round(((Get-Date) - $script:startedAt).TotalSeconds, 1))
    Save-Log
    exit $code
}

function Resolve-Tool([string]$exe) {
    $cmd = Get-Command $exe -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    $candidates = @()
    if ($env:JAVA_HOME) { $candidates += (Join-Path $env:JAVA_HOME "bin\$exe") }
    $candidates += "C:\Program Files\Java\jdk-21\bin\$exe"
    foreach ($c in $candidates) { if (Test-Path $c) { return $c } }
    $found = Get-ChildItem 'C:\Program Files\Java' -Directory -ErrorAction SilentlyContinue |
        ForEach-Object { Join-Path $_.FullName "bin\$exe" } |
        Where-Object { Test-Path $_ } |
        Select-Object -First 1
    return $found
}

# ---------------------------------------------------------------- 环境检查
Say ('== VideoTag 发布构建 {0} ==' -f (Get-Date).ToString('yyyy-MM-dd HH:mm:ss'))
Say "仓库: $RepoRoot"

$mainJava = Join-Path $RepoRoot 'src\videotag\Main.java'
if (-not (Test-Path $mainJava)) { Fail 1 "找不到源码入口: $mainJava" }

$javac = Resolve-Tool 'javac.exe'
$java = Resolve-Tool 'java.exe'
$jar = Resolve-Tool 'jar.exe'
if (-not $javac) { Fail 1 '找不到 javac.exe，请安装 JDK 21 或把 %JAVA_HOME%\bin 加入 PATH' }
if (-not $java) { Fail 1 '找不到 java.exe' }
Say "javac: $javac"
Say "java : $java"
Say "jar  : $jar"

$out = Join-Path $RepoRoot 'out'
if (-not (Test-Path $out)) { New-Item -ItemType Directory -Force -Path $out | Out-Null }

# ---------------------------------------------------------------- 1. 编译
Say '-- 1/4 全量编译 src'
$sources = Get-ChildItem (Join-Path $RepoRoot 'src') -Recurse -File -Filter *.java | ForEach-Object { $_.FullName }
Say ("源文件数: " + $sources.Count)
$argFile = Join-Path $env:TEMP ('videotag-sources-' + [guid]::NewGuid().ToString('N').Substring(0, 8) + '.txt')
[IO.File]::WriteAllLines($argFile, $sources, (New-Object System.Text.UTF8Encoding($false)))

$compileOut = & $javac -encoding UTF-8 -d $out "@$argFile" 2>&1 | Out-String
Remove-Item $argFile -Force -ErrorAction SilentlyContinue
if ($compileOut.Trim()) { Say $compileOut.Trim() }
if ($LASTEXITCODE -ne 0) { Fail 1 "javac 编译失败（exit=$LASTEXITCODE）" }
Say '编译通过'

# ---------------------------------------------------------------- 2. 自检
if (-not $SkipTests) {
    Say '-- 2/4 内置自检'
    $dataDir = Join-Path $env:TEMP ('videotag-selftest-' + [guid]::NewGuid().ToString('N').Substring(0, 8))
    New-Item -ItemType Directory -Force -Path $dataDir | Out-Null
    $selfOut = & $java "-Dvideotag.data=$dataDir" '-Dfile.encoding=UTF-8' "-Dstdout.encoding=UTF-8" -cp $out videotag.Main --selftest 2>&1 | Out-String
    $selfCode = $LASTEXITCODE
    Say $selfOut.Trim()
    # 判据不依赖中文：SelfTest 失败时 System.exit(1)，并且失败项会打印 [FAIL]
    $okCount = ([regex]::Matches($selfOut, '\[ OK \]')).Count
    $failCount = ([regex]::Matches($selfOut, '\[FAIL\]')).Count
    if ($selfCode -ne 0) { Fail 2 "自检退出码 $selfCode（存在失败项）" }
    if ($failCount -gt 0) { Fail 2 "自检有 $failCount 项失败" }
    if ($okCount -lt 1) { Fail 2 '自检输出无法识别（没有 [ OK ] 行，可能 java 启动失败）' }
    Say "自检通过：$okCount 项"

    # ------------------------------------------------------------ 3. 单元测试
    Say '-- 3/4 dev 单元测试'
    $devDir = Join-Path $RepoRoot 'dev'
    if (-not (Test-Path $devDir)) {
        Say '跳过：没有 dev 目录'
    }
    else {
        $outdev = Join-Path $RepoRoot 'outdev'
        if (-not (Test-Path $outdev)) { New-Item -ItemType Directory -Force -Path $outdev | Out-Null }
        $devSources = Get-ChildItem $devDir -File -Filter *.java | ForEach-Object { $_.FullName }
        $devOut = & $javac -encoding UTF-8 -cp $out -d $outdev $devSources 2>&1 | Out-String
        if ($devOut.Trim()) { Say $devOut.Trim() }
        if ($LASTEXITCODE -ne 0) { Fail 1 'dev 测试代码编译失败' }

        foreach ($t in @('SyncTest', 'TransferTest', 'TagApplyTest')) {
            $cp = "$out;$outdev"
            $tOut = & $java '-Dfile.encoding=UTF-8' "-Dstdout.encoding=UTF-8" -cp $cp $t 2>&1 | Out-String
            $tCode = $LASTEXITCODE
            Say ("[$t] " + ($tOut.Trim() -replace "`r`n", ' | '))
            if ($tCode -ne 0) { Fail 2 "$t 退出码 $tCode" }
            if ($tOut -notmatch 'ALL\s*PASS') { Fail 2 "$t 未输出 ALL PASS" }
        }
        Say '单元测试通过（SyncUiTest 需要图形界面，手工执行）'
    }
}
else {
    Say '-- 2/4 自检与单元测试已按 -SkipTests 跳过'
    Say '-- 3/4 同第 2 步'
}

# ---------------------------------------------------------------- 4. 更新 jar / 重压 zip
Say '-- 4/4 更新发布产物'
if ($UpdateJar) {
    $releaseJar = Join-Path $RepoRoot 'release\VideoTag-1.0.0\app\VideoTag.jar'
    if (-not (Test-Path $releaseJar)) {
        Say "[WARN] 发布包 jar 不存在，跳过更新: $releaseJar"
    }
    else {
        if (-not $jar) { Fail 3 '找不到 jar.exe，无法更新发布包内的 jar' }
        $jarOut = & $jar --update --file $releaseJar -C $out videotag 2>&1 | Out-String
        if ($jarOut.Trim()) { Say $jarOut.Trim() }
        if ($LASTEXITCODE -ne 0) { Fail 3 '更新 release 内的 VideoTag.jar 失败' }
        Say ('已更新 ' + $releaseJar + ' (' + (Get-Item $releaseJar).Length + ' bytes)')

        $distJar = Join-Path $RepoRoot 'dist\VideoTag\app\VideoTag.jar'
        if (Test-Path (Split-Path $distJar -Parent)) {
            Copy-Item $releaseJar $distJar -Force
            Say ('已同步 ' + $distJar)
        }
    }

    if ($WithZip) {
        $releaseDir = Join-Path $RepoRoot 'release\VideoTag-1.0.0'
        if (-not (Test-Path $releaseDir)) { Fail 3 "找不到发布目录: $releaseDir" }
        if (Test-Path (Join-Path $releaseDir 'data')) {
            Fail 3 '发布目录里出现 data/，请先移走再打包（发布包不允许带运行时数据）'
        }
        $zip = Join-Path $RepoRoot 'VideoTag-1.0.0-win64.zip'
        Remove-Item $zip -Force -ErrorAction SilentlyContinue
        $zipStart = Get-Date
        Compress-Archive -Path $releaseDir -DestinationPath $zip -CompressionLevel Optimal -ErrorAction Stop
        $zipItem = Get-Item $zip -ErrorAction SilentlyContinue
        if (-not $zipItem -or $zipItem.Length -lt 1MB) { Fail 3 '压缩包生成失败或体积异常' }
        Say ('已生成 ' + $zipItem.Name + (' ({0:N2} MB, {1:N1}s)' -f ($zipItem.Length / 1MB), ((Get-Date) - $zipStart).TotalSeconds))
    }
}
else {
    Say '未指定 -UpdateJar，发布包保持不变'
}

$elapsed = [math]::Round(((Get-Date) - $script:startedAt).TotalSeconds, 1)
Say ''
Say "全部完成，耗时 ${elapsed}s"
Save-Log
exit 0
