# 发布目录结构与体积构成

数据采集自本机（2026-12，JDK 21.0.3，jpackage app-image）。体积会随 ffmpeg 版本变化，量级可作参考。

`release/` 与 `dist/` 是本地构建产物，默认不随仓库保留、可删除；仓库交付物是 `VideoTag-1.0.0-win64.zip`，删掉后把 zip 解压回 `videotag/release/` 即可还原 `release/VideoTag-1.0.0/`。

## 目录树

```text
release/VideoTag-1.0.0/      # 本地构建产物：可删，zip 解压可还原
├── VideoTag.exe              # jpackage 启动器（约 450 KB），必须存在
├── app.ico                   # 应用图标
├── app/
│   ├── VideoTag.jar          # 应用本体（约 285 KB），发版时更新
│   ├── .jpackage.xml         # jpackage 元数据
│   ├── VideoTag.cfg          # 启动配置（主类、JVM 参数）
│   └── ffmpeg/               # 缩略图抽帧用，体积大头
│       ├── ffmpeg.exe
│       ├── avcodec-63.dll    # 约 115 MB
│       ├── avfilter-12.dll   # 约 36 MB
│       ├── avformat-63.dll   # 约 22 MB
│       └── ...（avdevice/avutil/swscale/swresample）
├── runtime/                  # 裁剪后的 JRE（约 147 MB）
├── README.md / 使用说明.txt
└── THIRD-PARTY-NOTICES.md
```

`src/`、`dev/`、`*.bat`、`plan.md` 等开发资料不得出现在发布目录（2026-12-21 已清理 48 个重复源码/脚本文件）。

**不要出现** `data/`：那是运行时数据（`catalog.json`、缩略图），在 `dist/VideoTag/data` 或用户目录里，不属于发布包。

## 体积构成（未压缩）

| 部分 | 大小 | 占比 | 说明 |
| --- | --- | --- | --- |
| `app/ffmpeg/` | ≈ 184.8 MB | ≈ 55% | `avcodec-63.dll` 单文件 114.9 MB |
| `runtime/` | ≈ 147.3 MB | ≈ 44% | jpackage 裁剪 JRE |
| `app/VideoTag.jar` | ≈ 0.3 MB | < 1% | 应用本体 |
| `VideoTag.exe` | ≈ 0.45 MB | < 1% | 启动器 |
| 说明文档 `README.md` / `使用说明.txt` / `THIRD-PARTY-NOTICES.md` | < 0.05 MB | < 1% | 运行说明与许可 |

压缩后：`VideoTag-1.0.0-win64.zip` ≈ **126.4 MB**，`Compress-Archive -CompressionLevel Optimal` 耗时约 **20 秒**。

## 瘦身建议（按收益排序）

1. 发布目录不带 `src/`、`dev/`、`plan.md` 等开发资料（已落实）：面向最终用户的包不必带开发资料。
   - 本机若删除 `release/`、`dist/`，交付物仍以 `VideoTag-1.0.0-win64.zip` 为准；需要重压时先解压还原 `release/`。
2. 换精简版 ffmpeg：只保留 `ffmpeg.exe` 与必需 DLL，或用 static build；可省 100 MB 级。
3. 用 `jlink` 自定义 runtime：只打 `java.base`、`java.desktop` 等实际用到的模块，可省几十 MB。
4. 如不需要抽帧，可整体去掉 `app/ffmpeg/`，改为「首次使用时提示下载」。

## 校验要点

- `VideoTag.exe` 必须在包根，不能在子目录；
- `app/VideoTag.jar` 与 `dist/VideoTag/app/VideoTag.jar` 字节数一致（`dist/` 存在时）；
- 包内条目不得有 `data/` 前缀；
- zip 体积小于 1 MB 视为打包失败（多半是 `Compress-Archive` 提前中断）。
