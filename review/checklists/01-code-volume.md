# 清单 01 · 代码工作量（10 分）

## 检查目标

确认代码工作量真实、结构清晰、无灌水与重复副本；统计口径固定且可复跑。

## 检查步骤

1. 运行统计工具并保存原始输出：
   ```powershell
   python tools/repo_metrics.py --json security/raw/metrics.json
   ```
2. 核对 `security/raw/metrics.txt` 或终端输出中的区域与有效行：
   - 产品源码 `videotag/src`：36 个 Java 文件，有效行 10471（总行 12203 / 空行 1227 / 注释 505 / 有效 10471，以最终复跑为准）；
   - `videotag/dev` 开发测试程序、`tests/java` JUnit、`tests/*.py` pytest、`tools/*.py`、`skills/**/*.ps1` 分别列出；
   - 合计有效行处在 1–5 万档，不靠文档或生成物凑数。
3. 检查重复源码：`videotag/release/VideoTag-1.0.0/` 不应包含 `src/`、`dev/` 源码副本。
4. 抽查有效行定义：Java 的 `//`、`/* */`、`*` 行与 Python/PS 的 `#` 行不计入有效行；空行不计入。
5. 抽查源码是否为真实实现（类/方法完整、有调用链），不得存在大段占位注释或空方法刷行数。

## 通过标准

- [ ] `tools/repo_metrics.py` 可复跑且输出真实数字
- [ ] `videotag/src` 有效行约 1 万级、36 个文件，结构为 `model`/`store`/`ui`
- [ ] release 目录无重复源码
- [ ] 报告中的行数与工具输出完全一致

## 证据

- `python tools/repo_metrics.py` 输出 / `security/raw/metrics.json`
- `review/reports/2026-12-21-audit.md` 复评表
