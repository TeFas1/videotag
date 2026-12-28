# AGENTS.md · 诊断与实验证据（diag/）

本目录存放诊断工具与实验证据，属于**留档材料**，不是产品代码。上级规则见 `..\AGENTS.md`。

## 内容清单

| 路径 | 说明 | 是否可覆盖 |
| --- | --- | --- |
| `Diag.java` / `Diag.class` | 命令行诊断小工具源码与编译产物 | 可修改源码后重编译 |
| `skill-lab\template-backup.docx` | 作业 Word 模板的原始备份，用于回滚 | **不可覆盖、不可删除** |
| `skill-lab\fig1-thirdparty-skill.png` | 第三方技能（docx）触发截图（裁剪版） | 不覆盖已交付证据 |
| `skill-lab\fig1-full.png` | 图1 的未裁剪原图 | 保留 |
| `skill-lab\fig2-skill-trigger.png` | 自建技能 `videotag-release` 脚本执行截图 | 不覆盖已交付证据 |
| `skill-lab\fig2-coldstart-result.png` | 冷启动验收后的 VideoTag 主窗口截图（2190×1380，迁移前留档） | 不覆盖已交付证据 |
| `skill-lab\verify-summary.txt` | 迁移前冷启动验收摘要（历史留档，含旧盘符记录） | 不修改 |
| `skill-lab\build-release.log` / `build-release-withzip.log` | 迁移前构建与重压包日志（历史留档） | 不修改 |
| `skill-lab\verify-d\` | 2026-12-21 在 D 盘工作区重跑发布技能的新证据：`build-release.log`、`verify-summary.txt`、`fig2-coldstart-result.png` | 可随新验收追加/重建 |
| `skill-lab\find-skills-search.txt` | SkillHub 语义检索结果留证 | 保留 |
| `skill-lab\截图指引.md` | 截图与交付状态说明 | 状态变化时更新 |
| `..\技能实验-行动指南.md` | 技能实验行动指南（位于上级目录） | 状态变化时更新 |
| `..\实验-使用与创建技能skill.docx` | 已填入内容的作业 Word 文档（位于上级目录） | 修改前先保留备份 |

## 规则

1. 已有证据文件只增不改；确需替换时先备份原文件（加 `-old` 或日期后缀）。
2. 新增证据命名：截图 `fig<序号>-<用途>.png`；日志跟命令同名（如 `build-release.log`）；摘要用 `verify-summary.txt`。
3. 临时文件（裁剪图 `_*.png`、调试截图 `_probe*.png`、临时 PDF）用完即删，不留在本目录。
4. 不从本目录启动长期进程；测试产生的 `VideoTag.exe` 进程与 `%TEMP%\vt-*` 目录在验收结束后清理。
5. **历史留档说明**：`skill-lab` 下迁移前的 `build-release*.log` 与 `verify-summary.txt` 保留了旧工作区盘符作为历史记录，不在原文件上改写；`tools/check_refs.py` 对它们只告警不报错。新产生的脚本、日志与文档一律使用 `D:\project` 路径，禁止新写入旧盘符引用。
6. 重新执行发布验收时输出到新的子目录（如 `diag/skill-lab/verify-d`），避免覆盖既有 `fig*.png` 与历史摘要。
