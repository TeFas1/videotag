# 清单 04 · Skills（10 分）

## 检查目标

至少一个随仓库交付、可复用、可运行、边界清晰的 AI 技能。

## 检查步骤

1. 核对目录：`skills/videotag-release/SKILL.md`、`scripts/`（`build-release.ps1`、`verify-release.ps1`、`capture-window.ps1`）、`references/`（`checklist.md`、`pitfalls.md`、`artifact-layout.md`）、`skills/AGENTS.md`。
2. 检查 `SKILL.md`：
   - YAML frontmatter 含 `name: videotag-release` 与触发型 `description`；
   - 章节包含触发场景、输入、输出、前置条件、工作流步骤、成功判据与退出码、边界与不适用、失败排查；
   - 保留 `quick_validate.py` 校验结论 `Skill is valid!`，并说明历史 zip 未入库。
3. 检查路径：脚本与文档中默认 `-RepoRoot` 为 `D:/project/videotag`、`-ShotDir` 为 `D:/project/diag/skill-lab`，不得残留旧盘符。
4. 运行契约测试：
   ```powershell
   python -m pytest tests/test_skill.py -q
   ```
5. 抽查技能可执行性：脚本以显式退出码收尾（0 成功 / 1 编译或结构失败 / 2 自检单测或启动截图失败 / 3 打包失败），且成功判据、前置条件与 `skills/videotag-release/references/checklist.md` 一致。

## 通过标准

- [ ] `SKILL.md` frontmatter 与全部必需章节存在
- [ ] 3 个脚本与 3 个参考文档存在，默认路径指向 D 盘
- [ ] `tests/test_skill.py` 通过
- [ ] 技能边界明确（不改业务代码、不碰媒体文件、不带 data 打包）

## 证据

- `skills/videotag-release/SKILL.md`
- `python -m pytest tests/test_skill.py -q` 输出
