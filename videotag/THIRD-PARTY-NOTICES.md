# 第三方组件声明（Third-Party Notices）

本软件（VideoTag）自身代码不包含任何第三方库（`javac` 编译，零外部依赖）。
发布包中额外附带了一个**独立的第三方可执行程序 FFmpeg**，用于生成视频缩略图。

---

## 1. FFmpeg

| 项 | 内容 |
| --- | --- |
| 组件 | FFmpeg（`ffmpeg.exe` 及其运行时 DLL） |
| 版本 | `ffmpeg version N-128790-g9bee1e603c-20261111`（构建标记 `20261111`） |
| 构建类型 | Windows x86_64 **shared**（动态链接 DLL） |
| 构建选项（关键项） | `--enable-gpl --enable-version3 --enable-shared --enable-libx264 --enable-libx265 …` |
| 许可证 | **GNU General Public License v3（GPLv3）**，全文见 `app/ffmpeg/LICENSE.txt` |
| 上游项目 | https://ffmpeg.org/ · 源码：https://github.com/FFmpeg/FFmpeg |
| 预编译包来源 | BtbN / FFmpeg-Builds（`ffmpeg-master-latest-win64-gpl-shared`）<br>https://github.com/BtbN/FFmpeg-Builds |
| 是否修改 | **未做任何修改**，原样随包分发 |

### 1.1 本软件如何使用 FFmpeg

VideoTag **不链接**、也不加载 FFmpeg 的任何库（`avcodec` / `avformat` / `avutil` …）。
仅以**独立子进程**方式调用命令行：

```bat
ffmpeg -y -ss 2 -i "<视频文件>" -frames:v 1 -vf scale=360:-2 -loglevel quiet "<缩略图.jpg>"
```

因此 FFmpeg 与 VideoTag 是两个独立程序（mere aggregation）。VideoTag 的界面、
数据格式与 FFmpeg 的许可证互不影响；FFmpeg 仍完整地遵循 GPLv3。

### 1.2 GPLv3 合规说明

随包分发 FFmpeg 时，我们做了以下事项：

1. 保留原始二进制（未修改、未剥离签名/版权信息）；
2. 在 `app/ffmpeg/LICENSE.txt` 随附 **GPLv3 许可证全文**；
3. 在本文件中写明**版本、构建选项、来源与源码获取方式**：
   - FFmpeg 源码：https://ffmpeg.org/download.html 或 https://github.com/FFmpeg/FFmpeg
   - 对应的预编译构建脚本与源码说明：https://github.com/BtbN/FFmpeg-Builds
4. 不声称对 FFmpeg 拥有著作权，也不把它描述为 VideoTag 的一部分。

### 1.3 如何移除或替换 FFmpeg

- **移除**：删除 `app/ffmpeg` 整个目录即可。程序会自动退回"使用系统 PATH 中的 ffmpeg"，
  若系统中也没有，则只显示占位图（不影响标签、搜索、浏览等任何其他功能）。
- **替换为自编译版本**：把新的 `ffmpeg.exe`（含其依赖 DLL）放到 `app/ffmpeg/` 覆盖即可。
- **使用系统 ffmpeg**：删除 `app/ffmpeg`，并把 `ffmpeg.exe` 加入 PATH。

程序内的探测顺序：
`-Dvideotag.ffmpeg` 系统属性 → 环境变量 `VIDEOTAG_FFMPEG` → 内置
（`app\ffmpeg\ffmpeg.exe`、数据目录 `ffmpeg\ffmpeg.exe`）→ 系统 PATH。

### 1.4 免责

FFmpeg 是独立的第三方程序，其行为、稳定性与许可合规由 FFmpeg 项目及其构建方负责。
若你所在地区或使用场景对该许可证有额外限制，请删除 `app/ffmpeg` 目录后再分发/使用。
