# 评审报告模板（Review Report）

## 1. 基本信息

- 日期：YYYY-MM-DD
- 评审类型：静态审计 / 复评 / 发布前评审
- 仓库范围：`D:\project`（历史遗留的 G 盘工作区已废弃，不再引用）
- 评审依据：`review/standards/grading-rubric.md` 与 8 份清单

## 2. 执行摘要

- 总分：__ / 100（改造前 __ / 100）
- P0：__ 个（未清理项：无 / 列出）
- 结论：可交付 / 不可交付；限制与未验证项如实列出。

## 3. 8 维度评分

| 维度 | 满分 | 改造前 | 改造后 | 关键证据 |
| --- | ---: | ---: | ---: | --- |
| 代码工作量 | 10 | | | |
| 代码测试 | 10 | | | |
| 规格文档 | 20 | | | |
| Skills | 10 | | | |
| AGENTS.md | 20 | | | |
| review 目录 | 10 | | | |
| AI 代理配置 | 10 | | | |
| 安全扫描 | 10 | | | |
| 合计 | 100 | | | |

## 4. 真实命令结果

| 命令 | 退出码 | 关键输出 | 原始产物 |
| --- | ---: | --- | --- |
| 编译 `javac -encoding UTF-8` | | | |
| `tests/scripts/run-java-tests.ps1` | | 测试数/通过数/覆盖率 | `tests/reports/` |
| `python -m pytest` | | 通过数/覆盖率 | `tests/reports/pytest-cov/` |
| `python tools/repo_metrics.py` | | 有效行 | `security/raw/metrics.txt` |
| `python tools/check_refs.py` | | errors=0 | |
| `python tools/security_scan.py` | | HIGH=0 | `security/raw/` |
| `verify-release.ps1` | | 冷启动断言 | `diag/skill-lab/verify-summary.txt` |

## 5. 问题清单摘要

按 `review/templates/issue-list.md` 登记，列出 P0/P1 修复状态与残余风险。

## 6. 残余风险与未验证项

- 无法在当前环境执行的项目（如需要人工观察的 UI 细节）必须显式列出；
- 覆盖率 waiver 与口径说明。
