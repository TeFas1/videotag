@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"

where javac >nul 2>nul
if errorlevel 1 (
    echo [错误] 没有找到 javac，请先安装 JDK 21 或更高版本，并把 bin 目录加入 PATH。
    pause
    exit /b 1
)

if not exist out mkdir out
dir /s /b src\*.java > "%TEMP%\videotag_sources.txt"

echo 正在编译 VideoTag ...
javac -encoding UTF-8 -d out "@%TEMP%\videotag_sources.txt"
if errorlevel 1 (
    echo.
    echo [错误] 编译失败，请检查上面的错误信息。
    pause
    exit /b 1
)

rem ---- 数据统一：本机只有一份数据 ----
rem 优先级：本目录 data（发布包形态，exe 也用它） → dist\VideoTag\data（开发形态） → 默认用户目录。
rem 这样 run.bat 与 VideoTag.exe 看到的永远是同一批媒体库、标签和大类，重建 exe 也不会丢。
set "DATAOPT="
set "DATADIR="
if exist "data\catalog.json" set "DATADIR=%CD%\data"
if not defined DATADIR if exist "dist\VideoTag\data\catalog.json" set "DATADIR=%CD%\dist\VideoTag\data"
if not defined DATADIR if exist "dist\VideoTag\VideoTag.exe" set "DATADIR=%CD%\dist\VideoTag\data"
if defined DATADIR set "DATAOPT=-Dvideotag.data=%DATADIR%"

if defined DATAOPT echo 数据目录：%DATADIR%（与 VideoTag.exe 共用同一份数据）
if not defined DATAOPT echo 数据目录：%APPDATA%\VideoTag（还没有 data 目录，首次运行后自动生成）

if defined DATAOPT (
    start "" javaw "%DATAOPT%" -cp out videotag.Main
) else (
    start "" javaw -cp out videotag.Main
)
exit /b 0
