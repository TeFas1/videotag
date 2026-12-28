# review/ · VideoTag 评审体系

本目录把期末 AI 评审的 8 个维度拆成可执行的检查清单、评分标准、报告模板与真实评审记录。评审时先读本文件确定范围，再按需加载对应清单，避免一次性加载全部文档。

## 目录

| 路径 | 用途 |
| --- | --- |
| `review/README.md` | 总索引、严重级别、按需加载表、评审流程 |
| `review/AGENTS.md` | 评审体系的维护规则 |
| `review/standards/engineering.md` | 工程规范（零依赖、UTF-8、数据安全、测试、文档、AI 配置） |
| `review/standards/grading-rubric.md` | 8 维度 100 分评分标准与证据要求 |
| `review/checklists/01-code-volume.md` | 维度 1：代码工作量 |
| `review/checklists/02-testing.md` | 维度 2：代码测试 |
| `review/checklists/03-spec-docs.md` | 维度 3：规格文档 |
| `review/checklists/04-skills.md` | 维度 4：Skills |
| `review/checklists/05-agents-md.md` | 维度 5：AGENTS.md |
| `review/checklists/06-review-folder.md` | 维度 6：review 目录 |
| `review/checklists/07-codebuddy-config.md` | 维度 7：AI 代理配置（.codebuddy/rules） |
| `review/checklists/08-security-scan.md` | 维度 8：安全扫描 |
| `review/templates/scorecard.md` | 8 维度打分表模板 |
| `review/templates/issue-list.md` | 问题清单模板 |
| `review/templates/review-report.md` | 评审报告模板 |
| `review/reports/2026-12-21-audit.md` | 改造前静态审计（38/100）与改造后复评对比 |

## 严重级别定义

| 级别 | 定义 | 典型示例 | 处理要求 |
| --- | --- | --- | --- |
| **P0** | 阻塞交付：安全红线、数据损坏、测试/扫描虚假结论、核心功能不可用 | 修改真实用户数据；硬编码密钥；测试失败仍退出 0；发布包带 `data/`；悬空引用导致文档不可信 | 立即修复，修复前禁止发布；评审报告必须列出 |
| **P1** | 显著缺陷：规范违背、可维护性/可验证性明显受损 | 无覆盖率报告；缺失模块 `AGENTS.md`；规则文件空泛；技能默认路径错误 | 当前迭代修复并补验证 |
| **P2** | 改进项：不影响正确性的优化 | 文案统一、清单补充示例、截图重拍 | 排期修复或记录接受原因 |

## 按需加载表

| 任务 | 先读 | 再按需读 |
| --- | --- | --- |
| 改 `model/` 或 `store/` | 根 `AGENTS.md`、`.codebuddy/rules/backend.md` | `review/checklists/02-testing.md`、`08-security-scan.md` |
| 改 `ui/` | 根 `AGENTS.md`、`.codebuddy/rules/frontend.md` | `review/checklists/02-testing.md` |
| 新增/修改测试 | `.codebuddy/rules/testing.md`、`tests/README.md` | `review/checklists/02-testing.md` |
| 改文档/规格 | `.codebuddy/rules/docs.md`、`docs/AGENTS.md` | `review/checklists/03-spec-docs.md` |
| 改技能 | `skills/AGENTS.md`、`.codebuddy/rules/release.md` | `review/checklists/04-skills.md` |
| 安全相关改动 | `.codebuddy/rules/security.md`、`security/AGENTS.md` | `review/checklists/08-security-scan.md` |
| 发布打包 | `.codebuddy/rules/release.md`、`skills/videotag-release/SKILL.md` | `review/templates/review-report.md` |
| 完整复评 | `review/standards/grading-rubric.md` | 8 份清单 + `review/templates/scorecard.md` |

## 评审流程

1. **确定范围**：按任务或发版读取对应 `AGENTS.md` 与规则；完整复评加载 `review/standards/grading-rubric.md`。
2. **收集证据**：只使用真实命令输出（`python tools/repo_metrics.py`、`tests/scripts/run-java-tests.ps1`、`pytest`、`python tools/security_scan.py`、`python tools/check_refs.py`、`verify-release.ps1`），不得手填估算。
3. **逐项核对清单**：对 8 个维度逐条记录「通过/不通过/证据路径」。
4. **打分**：用 `review/templates/scorecard.md` 给出总分与扣分理由。
5. **登记问题**：用 `review/templates/issue-list.md` 记录级别、位置、修复状态；P0 必须清零后才能宣称可交付。
6. **归档**：完整报告写入 `review/reports/YYYY-MM-DD-*.md`，同步更新 `review/checklists/` 中失效的命令或阈值。
