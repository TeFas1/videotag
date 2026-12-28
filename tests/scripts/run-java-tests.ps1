#requires -version 5.1
<#
.SYNOPSIS
    VideoTag JUnit 5 单元测试 + JaCoCo 覆盖率报告。
.DESCRIPTION
    1. 编译 src -> out；2. 编译 tests/java -> tests/build/classes；
    3. 用 JUnit Platform Console 运行测试（真断言，失败非 0 退出）；
    4. 用 JaCoCo 生成核心范围（model+store）与全量（videotag.*）覆盖率报告；
    5. 调用 tools/coverage_gate.py 做阈值校验（核心 LINE >= 60%）。
#>
param(
    [string]$RepoRoot = 'D:\project'
)
$ErrorActionPreference = 'Continue'
try { [Console]::OutputEncoding = New-Object System.Text.UTF8Encoding($false) } catch { }

$vt = Join-Path $RepoRoot 'videotag'
$tests = Join-Path $RepoRoot 'tests'
$out = Join-Path $vt 'out'
$lib = Join-Path $tests 'lib'
$junitJar = Join-Path $lib 'junit-platform-console-standalone-1.10.2.jar'
$agentJar = Join-Path $lib 'org.jacoco.agent-0.8.12-runtime.jar'
$cliJar = Join-Path $lib 'org.jacoco.cli-0.8.12-nodeps.jar'
$reports = Join-Path $tests 'reports'
$classes = Join-Path $tests 'build\classes'
$execFile = Join-Path $reports 'jacoco.exec'
$utf8NoBom = New-Object System.Text.UTF8Encoding($false)

foreach ($p in @($out, $classes, $reports, (Join-Path $reports 'junit'))) {
    if (-not (Test-Path -LiteralPath $p)) { New-Item -ItemType Directory -Force -Path $p | Out-Null }
}
foreach ($jar in @($junitJar, $agentJar, $cliJar)) {
    if (-not (Test-Path -LiteralPath $jar)) { Write-Host "[FAIL] 缺少依赖: $jar"; exit 1 }
}

function Resolve-Tool([string]$exe) {
    $cmd = Get-Command $exe -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    foreach ($c in @((Join-Path $env:JAVA_HOME "bin\$exe"), "C:\Program Files\Java\jdk-21\bin\$exe")) {
        if ($c -and (Test-Path -LiteralPath $c)) { return $c }
    }
    return $null
}
$javac = Resolve-Tool 'javac.exe'
$java = Resolve-Tool 'java.exe'
if (-not $javac -or -not $java) { Write-Host '[FAIL] 找不到 javac/java（需要 JDK 21）'; exit 1 }

# 1) 编译产品源码
$srcList = Join-Path $env:TEMP ('vt-src-' + [guid]::NewGuid().ToString('N').Substring(0, 8) + '.txt')
$sources = Get-ChildItem -LiteralPath (Join-Path $vt 'src') -Recurse -File -Filter *.java | ForEach-Object { $_.FullName }
[IO.File]::WriteAllLines($srcList, $sources, $utf8NoBom)
$c1 = & $javac -encoding UTF-8 -d $out "@$srcList" 2>&1 | Out-String
Remove-Item $srcList -Force -ErrorAction SilentlyContinue
if ($c1.Trim()) { Write-Host $c1.Trim() }
if ($LASTEXITCODE -ne 0) { Write-Host "[FAIL] src 编译失败 (exit=$LASTEXITCODE)"; exit 1 }
Write-Host "[OK] src 编译通过（$($sources.Count) 个文件）"

# 2) 编译测试源码
if (Test-Path -LiteralPath $classes) { Remove-Item -LiteralPath $classes -Recurse -Force }
New-Item -ItemType Directory -Force -Path $classes | Out-Null
$testList = Join-Path $env:TEMP ('vt-test-' + [guid]::NewGuid().ToString('N').Substring(0, 8) + '.txt')
$tFiles = Get-ChildItem -LiteralPath (Join-Path $tests 'java') -Recurse -File -Filter *.java | ForEach-Object { $_.FullName }
[IO.File]::WriteAllLines($testList, $tFiles, $utf8NoBom)
$c2 = & $javac -encoding UTF-8 -cp "$out;$junitJar" -d $classes "@$testList" 2>&1 | Out-String
Remove-Item $testList -Force -ErrorAction SilentlyContinue
if ($c2.Trim()) { Write-Host $c2.Trim() }
if ($LASTEXITCODE -ne 0) { Write-Host "[FAIL] 测试编译失败 (exit=$LASTEXITCODE)"; exit 1 }
Write-Host "[OK] 测试编译通过（$($tFiles.Count) 个文件）"

# 3) 运行 JUnit（带 JaCoCo agent）
Remove-Item $execFile -Force -ErrorAction SilentlyContinue
$consoleLog = Join-Path $reports 'junit-console.log'
$junitOut = & $java "-javaagent:$agentJar=destfile=$execFile,includes=videotag.*" -jar $junitJar execute --class-path "$out;$classes" --scan-class-path --reports-dir (Join-Path $reports 'junit') --details=summary 2>&1 | Out-String
$junitCode = $LASTEXITCODE
[IO.File]::WriteAllText($consoleLog, $junitOut, $utf8NoBom)
Write-Host (($junitOut -split "`r?`n" | Select-Object -Last 16) -join "`n")
if ($junitCode -ne 0) { Write-Host "[FAIL] JUnit 测试失败 (exit=$junitCode)"; exit 2 }
Write-Host '[OK] JUnit 测试全部通过'

# 4) JaCoCo 报告
function New-Report([string]$name, [string[]]$classDirs) {
    $dir = Join-Path $reports $name
    if (Test-Path -LiteralPath $dir) { Remove-Item -LiteralPath $dir -Recurse -Force }
    $rargs = @('-jar', $cliJar, 'report', $execFile, '--sourcefiles', (Join-Path $vt 'src'))
    foreach ($d in $classDirs) { $rargs += @('--classfiles', $d) }
    $rargs += @('--html', $dir, '--xml', "$dir.xml", '--csv', "$dir.csv")
    $o = & $java @rargs 2>&1 | Out-String
    if ($o.Trim()) { Write-Host $o.Trim() }
    if ($LASTEXITCODE -ne 0) { Write-Host "[FAIL] 生成 JaCoCo 报告失败: $name"; exit 3 }
    Write-Host "[OK] 覆盖率报告: $dir"
}
New-Report 'jacoco-core' @((Join-Path $out 'videotag\model'), (Join-Path $out 'videotag\store'))
New-Report 'jacoco-all' @((Join-Path $out 'videotag'))

# 5) 覆盖率阈值校验
$gate = Join-Path $RepoRoot 'tools\coverage_gate.py'
if (Test-Path -LiteralPath $gate) {
    & python $gate (Join-Path $reports 'jacoco-core.xml') (Join-Path $reports 'jacoco-all.xml') --core-min 60
    if ($LASTEXITCODE -ne 0) { Write-Host '[FAIL] 覆盖率未达阈值'; exit 4 }
}

Write-Host '[OK] 全部完成'
exit 0
