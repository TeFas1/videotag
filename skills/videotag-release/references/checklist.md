# VideoTag 发布验收清单

交付前逐条勾选。任一项不满足，先修再发。

## A. 代码与回归（编译期）

- [ ] A1 `src` 下全部 `.java` 编译通过，`javac` 退出码 0
- [ ] A2 编译参数文件无 BOM（否则 javac 报「无效文件名」）
- [ ] A3 `Main --selftest` 退出码 0，输出「通过 22 项，失败 0 项」
- [ ] A4 `dev/SyncTest` 输出 `ALL PASS`（新增/移动/删除/改名/同名替换/跨库认领）
- [ ] A5 `dev/TransferTest` 输出 `ALL PASS`（导出导入、合并去重、替换保留 settings）
- [ ] A6 `dev/TagApplyTest` 输出 `ALL PASS`（批量打标、文件夹规则、大类覆盖 L1/L2 且保留 L3）
- [ ] A7 `dev/SyncUiTest` 输出 `SYNC UI PASS`（需要图形界面，手工跑）

## B. 发布产物（打包期）

- [ ] B1 `release/VideoTag-1.0.0/app/VideoTag.jar` 已更新（jar 内自检 22 项通过）
- [ ] B2 `dist/VideoTag/app/VideoTag.jar` 与 B1 字节数一致
- [ ] B3 `release/VideoTag-1.0.0/data` **不存在**
- [ ] B4 压缩包存在且体积合理（本机约 126.4 MB）
- [ ] B5 压缩包条目里没有 `data/` 前缀
- [ ] B6 `VideoTag.exe` 在包根目录

## C. 冷启动（运行期）

- [ ] C1 解压到临时目录成功
- [ ] C2 解压目录含 `VideoTag.exe`
- [ ] C3 解压目录不含 `data/`
- [ ] C4 启动后能取到非 0 主窗口句柄（启动器进程句柄为 0 属正常，真正窗口在子进程）
- [ ] C5 窗口截图成功，尺寸等于窗口物理尺寸（本机 150% 缩放下为 2190x1380）
- [ ] C6 `finally` 已结束进程，临时目录已删除

## D. 数据一致性（发版后）

- [ ] D1 `run.bat` 与 `VideoTag.exe` 指向同一份数据（`dist\VideoTag\data`）
- [ ] D2 首启会自动生成 `data/catalog.json`，不覆盖既有数据
- [ ] D3 重建 exe 后媒体库、标签、大类、文件夹规则全部还在

## E. 交付evidence

- [ ] E1 `verify-summary.txt` 五条断言全 `[OK]`、退出码 0
- [ ] E2 `fig2-coldstart-result.png` 清晰可读，能看出窗口标题与版本
- [ ] E3 构建日志（`-OutLog`）保留，含耗时与 jar 字节数
