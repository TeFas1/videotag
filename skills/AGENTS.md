# skills/AGENTS.md · 技能维护规则

本目录存放随仓库交付的 AI 技能。当前技能：`skills/videotag-release/`（VideoTag 发布构建与冷启动验收）。

## 硬性规则

1. **必须**保留 `SKILL.md` 的 YAML frontmatter（`name`、`description`），并包含章节：触发场景、输入、输出、前置条件、工作流步骤、成功判据与退出码、边界与不适用、失败排查。
2. **禁止**在技能文件与脚本中出现迁移前的旧盘符路径；默认仓库路径统一为 `D:/project/videotag`，截图目录为 `D:/project/diag/skill-lab`。
3. **必须**让 `scripts/` 下脚本以显式退出码收尾（0 成功 / 非 0 失败），并在 `SKILL.md` 的退出码表中说明。
4. **禁止**技能在未确认时改写业务源码、删除用户媒体文件或把 `data/` 打进发布包。
5. **必须**在改动技能后同步 `skills/videotag-release/references/` 与 `diag/skill-lab/` 中的历史证据说明，不伪造校验结论。
6. **禁止**在技能说明中写入任何真实密钥、账号或本机私有绝对路径。

## 检查方式

```powershell
# 结构/路径契约测试（pytest 中选择执行）
python -m pytest tests/test_skill.py -q

# 手工检查默认路径与旧盘符残留
Select-String -Path D:\project\skills\videotag-release\scripts\*.ps1 -Pattern 'RepoRoot|ShotDir'
```

## 违反处理

视为 P1 缺陷，在同一个提交/改动中修复；`pytest tests/test_skill.py` 未通过前不得宣称技能可用。
