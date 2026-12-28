# frontend.md · Swing 界面层规则

**生效范围**：`videotag/src/videotag/ui/`（18 个类，含 `MainFrame`、`UiKit`、`Theme` 与各对话框）。

## 必须

1. **必须遵守 EDT 规则**：Swing 组件创建与更新在事件分发线程执行；耗时扫描/缩略图/ffmpeg 调用放到 `SwingWorker` 或后台线程，完成后 `SwingUtilities.invokeLater` 回到 EDT。
   - 检查：改动方法内搜索 `SwingWorker`、`invokeLater`；`--selftest` 无死锁。
2. **必须使用统一主题与组件**：颜色/字体走 `Theme`，自绘控件走 `UiKit`，不散落硬编码色值。
   - 检查：代码评审 + `review/checklists/02-testing.md` 中的 UI 自检项。
3. **必须保证布局可缩放不裁剪**：新增控件需在 100%/125%/150% DPI 与最小窗口尺寸下可见、可点击。
   - 检查：`videotag/dev/Shot6.java` 布局断言；启动截图人工核对。
4. **必须对外部命令做参数校验**：`MainFrame.showInExplorer` 的路径经 `isSafeExplorerPath` 拒绝双引号/控制字符后才能传给 `explorer.exe /select,"..."`，且使用参数列表型 `ProcessBuilder`。
   - 检查：`tests/java/videotag/ui/ExplorerPathTest.java` + `python tools/security_scan.py`。
5. **必须二次确认破坏性操作**：删除标签、清理缺失记录、覆盖导入等需 `UiKit.confirm` 确认。
   - 检查：代码搜索 `confirm` 调用；`videotag/test.md` 用例。

## 禁止

- **禁止**在 `ui` 包直接做文件扫描或 JSON 解析（应调用 `store` 层）。
- **禁止**在 EDT 中执行 `Process.waitFor`、递归扫描大目录或同步等待 ffmpeg。
- **禁止**用 `Runtime.exec` 拼接字符串启动外部程序。
- **禁止**无确认地删除或移动用户媒体文件。

## 检查方式

```powershell
# 编译 + 自检（验证 UI 静态初始化未破坏自检）
java -Dvideotag.data=%TEMP%\vt-self -cp D:\project\videotag\out videotag.Main --selftest
# 图形自检（需桌面环境）
java -cp "D:\project\videotag\out;D:\project\videotag\outdev" Shot6
python tools/security_scan.py
```

## 违反处理

P1 缺陷；涉及外部命令参数未校验或用户数据误删风险时升级为 P0，修复前不得发布。
