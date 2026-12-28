# 评分表模板（Scorecard）

评审日期：YYYY-MM-DD
评审范围：完整复评 / 变更评审（说明范围）
评审依据：`review/standards/grading-rubric.md`
证据收集命令：`python tools/repo_metrics.py`、`powershell -ExecutionPolicy Bypass -File D:\project\tests\scripts\run-java-tests.ps1 -RepoRoot D:\project`、`python -m pytest --cov=tools --cov-report=term-missing`、`python tools/security_scan.py`、`python tools/check_refs.py`

| 维度 | 满分 | 得分 | 证据（命令输出 / 报告路径） | 扣分理由 / 改进项 |
| --- | ---: | ---: | --- | --- |
| 1. 代码工作量 | 10 | | `python tools/repo_metrics.py` 输出 | |
| 2. 代码测试 | 10 | | JUnit 日志、`tests/reports/coverage-summary.md`、pytest-cov | |
| 3. 规格文档 | 20 | | `docs/` 文档、`tools/check_refs.py` = PASS | |
| 4. Skills | 10 | | `skills/videotag-release/SKILL.md`、`tests/test_skill.py` | |
| 5. AGENTS.md | 20 | | 根与模块 `AGENTS.md` 清单 | |
| 6. review 目录 | 10 | | `review/` 结构与报告 | |
| 7. AI 代理配置 | 10 | | `.codebuddy/rules/` 文件清单 | |
| 8. 安全扫描 | 10 | | `security/raw/*.txt`、`security/安全扫描报告.md`、`HIGH=0` | |
| **合计** | **100** | | | |

## 结论

- 总分：__ / 100
- P0 数量：__（必须为 0 才可交付）
- P1 数量：__
- 判定：可交付 / 不可交付
- 复评人：AI 代理（代行静态评审）
