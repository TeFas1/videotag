# 期末 AI 评审评分标准（8 维度 / 100 分）

本文件把评审规则固化为可核对的分项与证据要求。总分 100；每项按「证据是否真实、完整、可复跑」打分，无证据的项按 0 分计。

| 维度 | 分值 | 满分要求 | 证据要求 |
| --- | ---: | --- | --- |
| 1. 代码工作量 | 10 | 真实有效代码 1–5 万行，结构清晰，无注释/空壳灌水，无重复源码副本 | `python tools/repo_metrics.py` 输出；源码目录数与文件数；release 不含重复 `src/`/`dev/` |
| 2. 代码测试 | 10 | 真单元测试框架（JUnit 5 + pytest），真实断言、失败非 0 退出；有覆盖率报告与门槛 | `tests/scripts/run-java-tests.ps1` 日志与 `tests/reports/jacoco-core.xml`；`pytest --cov=tools` 报告；`tests/reports/coverage-summary.md` |
| 3. 规格文档 | 20 | 需求分析、开发计划、架构设计、部署与配置四类规格齐全；需求编号、验收映射、Mermaid 图、真实路径 | `docs/需求分析.md`（FR-01..15/NFR-01..08）、`docs/开发计划.md`、`docs/架构设计.md`、`docs/部署与配置.md`；`python tools/check_refs.py` PASS |
| 4. Skills | 10 | 至少一个可复用技能：frontmatter、触发场景、输入/输出、前置条件、步骤、判据/退出码、边界、排查；脚本可运行 | `skills/videotag-release/SKILL.md`、`skills/videotag-release/scripts/`、`skills/AGENTS.md`、`tests/test_skill.py` |
| 5. AGENTS.md | 20 | 根规则含硬性不变量与安全红线；关键模块均有模块级 `AGENTS.md`；规则可执行、能指向验证命令 | 根 `AGENTS.md` + 13 份模块 `AGENTS.md`；`tests/test_repo_docs.py` |
| 6. review 目录 | 10 | 独立评审目录：规范、分级、分项清单、模板、真实评审报告；支持按需加载 | `review/README.md`、`review/standards/`、`review/checklists/`（01–08 八份清单）、`review/templates/`、`review/reports/` |
| 7. AI 代理配置 | 10 | `.codebuddy/rules/` 分模块可执行规则（后端/前端/测试/文档/安全/发布），含检查方式与违反处理 | `.codebuddy/rules/README.md` + 6 份规则文件；`tests/test_repo_docs.py` |
| 8. 安全扫描 | 10 | 可复现工具与原始输出；SAST/SCA/密钥/提示词注入四项均有结论、命中数、修复状态、残余风险 | `tools/security_scan.py`、`security/raw/*.txt`、`security/安全扫描报告.md`、`tests/test_security_scan.py` |

## 评分规则

- 证据缺失、命令无法复跑、数字与真实输出不一致：该子项记 0 分并在问题清单登记。
- 有工具但未保留原始输出或报告只有标题：最多得 50%。
- 存在未修复 P0 缺陷（数据安全、硬编码密钥、测试造假、发布包含 `data/`）：在总分基础上按评审规则扣分且不得评为「可交付」。
- 代码量只统计源码有效行（总行 − 空行 − 注释行），不把文档、生成物、第三方、重复副本计入；不以刷行数为目标。

## 评分记录方式

用 `review/templates/scorecard.md` 记录每项「得分 / 满分 / 证据 / 扣分理由」，总分与 `review/reports/2026-12-21-audit.md` 的复评表一致。各维度细项见 `review/checklists/01-code-volume.md` 至 `review/checklists/08-security-scan.md`。
