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

rem ---- 找到 jpackage（打包成 exe 需要它，JDK 自带）----
set "JP="
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\jpackage.exe" set "JP=%JAVA_HOME%\bin\jpackage.exe"
if not defined JP for /f "delims=" %%P in ('where jpackage 2^>nul') do set "JP=%%P"
if not defined JP for /d %%D in ("%ProgramFiles%\Java\jdk*") do if exist "%%~fD\bin\jpackage.exe" set "JP=%%~fD\bin\jpackage.exe"
if not defined JP for /d %%D in ("%ProgramFiles%\Eclipse Adoptium\jdk*") do if exist "%%~fD\bin\jpackage.exe" set "JP=%%~fD\bin\jpackage.exe"
if not defined JP (
    echo [错误] 没有找到 jpackage.exe。
    echo        它随 JDK 一起安装（例如 C:\Program Files\Java\jdk-21\bin）。
    pause
    exit /b 1
)
echo 使用 jpackage: %JP%
for %%I in ("%JP%") do set "JDKBIN=%%~dpI"
if exist "%JDKBIN%jar.exe" set "JARTOOL=%JDKBIN%jar.exe"
if not defined JARTOOL if exist "%JDKBIN%jar" set "JARTOOL=%JDKBIN%jar"
if not defined JARTOOL set "JARTOOL=jar"

if not exist build mkdir build
if exist build\classes rmdir /s /q build\classes
if exist build\jar rmdir /s /q build\jar
mkdir build\classes
mkdir build\jar

echo 正在编译 ...
dir /s /b src\*.java > "%TEMP%\videotag_sources.txt"
javac -encoding UTF-8 -d build\classes "@%TEMP%\videotag_sources.txt"
if errorlevel 1 (
    echo [错误] 编译失败。
    pause
    exit /b 1
)

echo 正在打包 VideoTag.jar ...
> "%TEMP%\videotag_manifest.txt" echo Main-Class: videotag.Main
"%JARTOOL%" --create --file build\jar\VideoTag.jar --manifest "%TEMP%\videotag_manifest.txt" -C build\classes .
if errorlevel 1 (
    echo [错误] 打包失败。
    pause
    exit /b 1
)

rem ---- 保留已有数据（dist\VideoTag\data），重建时不能丢标签 ----
if exist build\keepdata rmdir /s /q build\keepdata
if exist "dist\VideoTag\data" (
    echo 正在备份现有数据 ...
    move "dist\VideoTag\data" "build\keepdata" >nul
)

if not exist app.ico (
    echo [提示] 缺少 app.ico，使用默认图标。
    set "ICONOPT="
) else (
    set "ICONOPT=--icon app.ico"
)

if exist dist rmdir /s /q dist
mkdir dist

echo 正在生成 exe（首次会复制一份精简 JRE，需要一两分钟）...
"%JP%" --type app-image ^
  --name VideoTag ^
  --app-version 1.0.0 ^
  --vendor VideoTag ^
  --description "VideoTag 视频标签管理器" ^
  --input build\jar ^
  --main-jar VideoTag.jar ^
  --main-class videotag.Main ^
  %ICONOPT% ^
  --java-options "-Dvideotag.data=$APPDIR\..\data" ^
  --java-options "-Dfile.encoding=UTF-8" ^
  --dest dist
if errorlevel 1 (
    echo [错误] 生成 exe 失败。
    pause
    exit /b 1
)

if exist build\keepdata goto :restore_data

rem ---- 首次生成时：在 用户数据目录 与 开发版 out\data 中，
rem      自动选择“最后修改时间最新”的一份导入，另一份留作备份，绝不丢标签 ----
set "APPCAT=%APPDATA%\VideoTag\catalog.json"
set "DEVCAT=out\data\catalog.json"
set "APPTIME="
set "DEVTIME="
if exist "%APPCAT%" for %%A in ("%APPCAT%") do set "APPTIME=%%~tA"
if exist "%DEVCAT%" for %%B in ("%DEVCAT%") do set "DEVTIME=%%~tB"
echo 检测到数据最后修改时间：用户目录 [%APPTIME%] / 开发目录 [%DEVTIME%]

set "SRCDIR="
set "OTHERDIR="
if not defined APPTIME goto :try_dev_data
if not defined DEVTIME goto :use_app_data
if "%DEVTIME%" GTR "%APPTIME%" goto :try_dev_data

:use_app_data
set "SRCDIR=%APPDATA%\VideoTag"
set "OTHERDIR=out\data"
goto :do_import

:try_dev_data
if not exist out\data goto :no_data
set "SRCDIR=out\data"
set "OTHERDIR=%APPDATA%\VideoTag"

:do_import
echo 正在导入数据：%SRCDIR%
if not exist "dist\VideoTag\data" mkdir "dist\VideoTag\data"
copy /y "%SRCDIR%\catalog.json" "dist\VideoTag\data\catalog.json" >nul
if exist "%SRCDIR%\catalog.json.bak" copy /y "%SRCDIR%\catalog.json.bak" "dist\VideoTag\data\catalog.json.bak" >nul
if exist "%SRCDIR%\thumbs" xcopy "%SRCDIR%\thumbs" "dist\VideoTag\data\thumbs" /E /I /Q /Y >nul
if exist "%OTHERDIR%\catalog.json" copy /y "%OTHERDIR%\catalog.json" "dist\VideoTag\data\catalog.imported-backup.json" >nul
goto :data_ready

:no_data
echo [提示] 没有找到可导入的标签数据，将以空白数据启动。
goto :data_ready

:restore_data
echo 正在恢复现有数据 ...
move "build\keepdata" "dist\VideoTag\data" >nul

:data_ready

rem ---- 内置 ffmpeg（可选）：独立可执行程序，GPLv3，详见 THIRD-PARTY-NOTICES.md ----
rem 放在 app\ffmpeg 下，程序以子进程方式调用，不链接其 DLL。
rem 目录不存在时跳过，程序会自动改用系统 PATH 中的 ffmpeg（或显示占位图）。
set "FFSRC=ffmpeg-master-latest-win64-gpl-shared"
if exist "%FFSRC%\bin\ffmpeg.exe" (
    echo 正在内置 ffmpeg（缩略图功能）...
    if not exist "dist\VideoTag\app\ffmpeg" mkdir "dist\VideoTag\app\ffmpeg"
    copy /y "%FFSRC%\bin\ffmpeg.exe" "dist\VideoTag\app\ffmpeg\ffmpeg.exe" >nul
    copy /y "%FFSRC%\bin\*.dll" "dist\VideoTag\app\ffmpeg\" >nul
    if exist "%FFSRC%\LICENSE.txt" copy /y "%FFSRC%\LICENSE.txt" "dist\VideoTag\app\ffmpeg\LICENSE.txt" >nul
    if exist "THIRD-PARTY-NOTICES.md" copy /y "THIRD-PARTY-NOTICES.md" "dist\VideoTag\app\ffmpeg\README-FFMPEG.txt" >nul
    echo ffmpeg 已内置：dist\VideoTag\app\ffmpeg
) else (
    echo [提示] 未找到 %FFSRC%\bin\ffmpeg.exe，跳过内置 ffmpeg（程序会使用系统 PATH 中的 ffmpeg）。
)

echo.
echo 完成：dist\VideoTag\VideoTag.exe
echo 数据目录：dist\VideoTag\data   （整个 dist\VideoTag 文件夹可复制到任意位置）
echo 创建桌面快捷方式：右键 VideoTag.exe -^> 发送到 -^> 桌面快捷方式
pause
exit /b 0
