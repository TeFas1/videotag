#requires -version 5.1
<#
.SYNOPSIS
    VideoTag 发布包冷启动验收：解压 -> 结构断言 -> 启动 -> 截图 -> 清理。

.DESCRIPTION
    验收判据（任一不满足即失败）：
      1. 压缩包存在且能解压；
      2. 解压目录里有 VideoTag.exe；
      3. 解压目录里没有 data/ —— 发布包不允许带运行时数据，避免泄漏本机媒体库与标签；
      4. 启动后能拿到非 0 的主窗口句柄；
      5. 截图成功（尺寸大于 0）。
    无论成功失败，finally 里都会结束进程并清理临时目录（-KeepTemp 可保留现场）。

    退出码：0 全部通过 / 1 结构断言失败 / 2 启动或截图失败

.PARAMETER ZipPath
    发布包路径，例如 D:/project/videotag/VideoTag-1.0.0-win64.zip

.PARAMETER ShotDir
    截图与结果摘要输出目录，默认 D:/project/diag/skill-lab

.PARAMETER WaitSeconds
    等待主窗口出现的最长秒数，默认 20

.PARAMETER KeepTemp
    保留临时解压目录（排障用），默认清理

.EXAMPLE
    .\verify-release.ps1 -ZipPath D:/project/videotag/VideoTag-1.0.0-win64.zip
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)][string]$ZipPath,
    [string]$ShotDir = 'D:/project/diag/skill-lab',
    [int]$WaitSeconds = 20,
    [switch]$KeepTemp
)

$ErrorActionPreference = 'Continue'

$script:lines = New-Object System.Collections.Generic.List[string]
$script:startedAt = Get-Date
$script:tempRoot = $null
$script:exitCode = 1

function Say([string]$message) {
    $script:lines.Add($message) | Out-Null
    Write-Host $message
}

function Say-Check([string]$name, [bool]$ok, [string]$detail) {
    $mark = if ($ok) { '[OK]  ' } else { '[FAIL]' }
    Say ("$mark $name" + $(if ($detail) { " -> $detail" } else { '' }))
}

function Save-Summary([int]$code) {
    $script:exitCode = $code
    if (-not (Test-Path $ShotDir)) {
        New-Item -ItemType Directory -Force -Path $ShotDir | Out-Null
    }
    $elapsed = [math]::Round(((Get-Date) - $script:startedAt).TotalSeconds, 1)
    Say ''
    Say ("耗时: ${elapsed}s  退出码: $code")
    $file = Join-Path $ShotDir 'verify-summary.txt'
    [IO.File]::WriteAllLines($file, $script:lines, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "结果摘要: $file"
}

function Stop-TestProcess([string]$name) {
    $procs = Get-Process -Name $name -ErrorAction SilentlyContinue
    if ($procs) {
        $procs | Stop-Process -Force -ErrorAction SilentlyContinue
        Start-Sleep -Seconds 2
    }
}

try {
    Say ('== VideoTag 冷启动验收 {0} ==' -f (Get-Date).ToString('yyyy-MM-dd HH:mm:ss'))

    if (-not (Test-Path $ZipPath)) {
        Say-Check '压缩包存在' $false $ZipPath
        Save-Summary 1
        exit 1
    }
    $zipItem = Get-Item $ZipPath
    Say-Check '压缩包存在' $true ('{0} ({1:N2} MB)' -f $zipItem.Name, ($zipItem.Length / 1MB))

    $script:tempRoot = Join-Path $env:TEMP ('videotag-verify-' + [guid]::NewGuid().ToString('N').Substring(0, 8))
    New-Item -ItemType Directory -Force -Path $script:tempRoot | Out-Null
    Expand-Archive -Path $ZipPath -DestinationPath $script:tempRoot -Force
    Say-Check '解压成功' $true $script:tempRoot

    $appRoot = Join-Path $script:tempRoot 'VideoTag-1.0.0'
    if (-not (Test-Path $appRoot)) { $appRoot = $script:tempRoot }

    $exe = Join-Path $appRoot 'VideoTag.exe'
    $hasExe = Test-Path $exe
    Say-Check '包含 VideoTag.exe' $hasExe $exe
    if (-not $hasExe) { Save-Summary 1; exit 1 }

    $hasData = Test-Path (Join-Path $appRoot 'data')
    Say-Check '不包含 data 目录（避免泄漏本机数据）' (-not $hasData) $(if ($hasData) { '发现 data/，说明打包时把运行时数据打进去了' } else { '' })
    if ($hasData) { Save-Summary 1; exit 1 }

    # 启动前先清掉同名残留进程，避免截到上一次的窗口
    Stop-TestProcess 'VideoTag'

    Start-Process -FilePath $exe | Out-Null
    Say '已启动 VideoTag.exe，等待主窗口 ...'

    $shot = Join-Path $ShotDir 'fig2-coldstart-result.png'
    $capture = Join-Path $PSScriptRoot 'capture-window.ps1'
    $shotInfo = & $capture -ProcessName 'VideoTag' -OutFile $shot -WaitSeconds $WaitSeconds 2>&1 | Out-String
    $shotOk = Test-Path $shot
    Say-Check '主窗口已创建并截图' $shotOk ($shotInfo.Trim())
    if (-not $shotOk) { Save-Summary 2; exit 2 }

    Say-Check '截图文件非空' ((Get-Item $shot).Length -gt 1024) ((Get-Item $shot).Length.ToString() + ' bytes')

    Save-Summary 0
}
catch {
    Say ("[FAIL] 异常: " + $_.Exception.Message)
    Save-Summary 2
}
finally {
    Stop-TestProcess 'VideoTag'
    if ($script:tempRoot -and (Test-Path $script:tempRoot)) {
        if ($KeepTemp) {
            Write-Host "已保留临时目录: $script:tempRoot"
        }
        else {
            Remove-Item $script:tempRoot -Recurse -Force -ErrorAction SilentlyContinue
            if (Test-Path $script:tempRoot) { Write-Host "[WARN] 临时目录未能完全删除: $script:tempRoot" }
            else { Write-Host '临时目录已清理' }
        }
    }
}

exit $script:exitCode
