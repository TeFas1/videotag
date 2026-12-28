#requires -version 5.1
<#
.SYNOPSIS
    按进程名截取主窗口（DPI 感知 + 窗口前置），保存 PNG 并输出尺寸。

.DESCRIPTION
    Windows 下直接用 CopyFromScreen 截图有两个常见坑：
    1) 进程未声明 DPI 感知时，GetWindowRect 返回的是逻辑坐标，截出来的图会偏移；
    2) 窗口没有前置时，截到的是被挡住的其它窗口。
    本脚本先调用 SetProcessDPIAware，再 ShowWindow + SetForegroundWindow，最后按物理坐标截图。

.PARAMETER ProcessName
    进程名（不含 .exe），默认 VideoTag。

.PARAMETER OutFile
    PNG 输出路径，父目录不存在会自动创建。

.PARAMETER WaitSeconds
    等待主窗口句柄出现的最长秒数，默认 20 秒。

.EXAMPLE
    .\capture-window.ps1 -ProcessName VideoTag -OutFile D:/project/diag/skill-lab/shot.png
#>
[CmdletBinding()]
param(
    [string]$ProcessName = 'VideoTag',
    [Parameter(Mandatory = $true)][string]$OutFile,
    [int]$WaitSeconds = 20
)

$ErrorActionPreference = 'Stop'

Add-Type -AssemblyName System.Drawing

if (-not ('VtWin32' -as [type])) {
    Add-Type -TypeDefinition @'
using System;
using System.Runtime.InteropServices;

public class VtWin32
{
    [DllImport("user32.dll")] public static extern bool SetProcessDPIAware();
    [DllImport("user32.dll")] public static extern bool ShowWindow(IntPtr hWnd, int nCmdShow);
    [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr hWnd);
    [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr hWnd, out RECT lpRect);

    public struct RECT { public int Left; public int Top; public int Right; public int Bottom; }
}
'@
}

[void][VtWin32]::SetProcessDPIAware()

# 等待主窗口句柄出现（启动器进程的句柄为 0，真正的窗口在子进程上）
$deadline = (Get-Date).AddSeconds($WaitSeconds)
$proc = $null
while ((Get-Date) -lt $deadline) {
    $proc = Get-Process -Name $ProcessName -ErrorAction SilentlyContinue |
        Where-Object { $_.MainWindowHandle -ne 0 } |
        Select-Object -First 1
    if ($proc) { break }
    Start-Sleep -Milliseconds 400
}
if (-not $proc) {
    throw "在 $WaitSeconds 秒内没有等到 $ProcessName 的主窗口"
}

$handle = $proc.MainWindowHandle
[void][VtWin32]::ShowWindow($handle, 9)        # SW_RESTORE
[void][VtWin32]::SetForegroundWindow($handle)
Start-Sleep -Milliseconds 1200

$rect = New-Object 'VtWin32+RECT'
[void][VtWin32]::GetWindowRect($handle, [ref]$rect)
$width = $rect.Right - $rect.Left
$height = $rect.Bottom - $rect.Top
if ($width -le 0 -or $height -le 0) {
    throw "窗口尺寸异常：${width}x${height}"
}

$dir = Split-Path $OutFile -Parent
if ($dir -and -not (Test-Path $dir)) {
    New-Item -ItemType Directory -Force -Path $dir | Out-Null
}

$bmp = New-Object System.Drawing.Bitmap -ArgumentList $width, $height
$graphics = [System.Drawing.Graphics]::FromImage($bmp)
try {
    $graphics.CopyFromScreen($rect.Left, $rect.Top, 0, 0, (New-Object System.Drawing.Size -ArgumentList $width, $height))
    $bmp.Save($OutFile, [System.Drawing.Imaging.ImageFormat]::Png)
}
finally {
    $graphics.Dispose()
    $bmp.Dispose()
}

Write-Output "截图已保存: $OutFile (${width}x${height})"
