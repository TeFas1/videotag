@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"

where javac >nul 2>nul
if errorlevel 1 (
    echo [错误] 没有找到 javac，请先安装 JDK 21 或更高版本。
    pause
    exit /b 1
)

if not exist out mkdir out
dir /s /b src\*.java > "%TEMP%\videotag_sources.txt"
echo 正在编译 ...
javac -encoding UTF-8 -d out "@%TEMP%\videotag_sources.txt"
if errorlevel 1 (
    echo [错误] 编译失败。
    pause
    exit /b 1
)

echo 正在打包 VideoTag.jar ...
> "%TEMP%\videotag_manifest.txt" echo Main-Class: videotag.Main
jar --create --file VideoTag.jar --manifest "%TEMP%\videotag_manifest.txt" -C out .
if errorlevel 1 (
    echo [错误] 打包失败。
    pause
    exit /b 1
)

echo.
echo 完成：VideoTag.jar
echo 双击即可运行（需要已安装 JDK / JRE 21）。
pause
