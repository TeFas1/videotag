# 清单 06 · review 目录（10 分）

## 检查目标

存在独立、结构完整、可按需加载的评审体系，并有真实评审记录。

## 检查步骤

1. 核对结构：
   - `review/README.md`：目录、P0/P1/P2 定义、按需加载表、评审流程；
   - `review/AGENTS.md`：维护规则（禁止虚报数字、保留历史记录）；
   - `review/standards/engineering.md`、`review/standards/grading-rubric.md`；
   - `review/checklists/` 下 8 份清单 `01`–`08`；
   - `review/templates/scorecard.md`、`issue-list.md`、`review-report.md`；
   - `review/reports/2026-12-21-audit.md`：改造前 38 分审计（16 项问题）与改造后复评表、真实证据。
2. 检查按需加载是否可用：从 `review/README.md` 的按需加载表任选一行，确认所列文件存在且内容对应。
3. 检查报告真实性：报告中的数字（行数、覆盖率、测试数、扫描命中）与 `tests/reports/`、`security/raw/`、工具输出一致。
4. 检查分级管理：P0 问题均已修复并给出复测证据；未完成项明确列为残余风险。
5. 运行文档完整性与引用检查：
   ```powershell
   python -m pytest tests/test_repo_docs.py -q
   python tools/check_refs.py
   ```

## 通过标准

- [ ] 规范、清单、模板、报告、维护规则齐全
- [ ] 评分表与审计报告一致，证据路径真实
- [ ] 按需加载表可直接定位文件
- [ ] `tests/test_repo_docs.py` 通过

## 证据

- `review/` 目录结构与 `review/reports/2026-12-21-audit.md`
- `python -m pytest tests/test_repo_docs.py -q` 输出
