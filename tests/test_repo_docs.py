"""规格文档、AGENTS 覆盖与引用完整性契约测试。"""
from __future__ import annotations

import re

from conftest import ROOT
from tools import check_refs


def test_required_top_level_files_exist():
    for name in ("README.md", "AGENTS.md", ".env.example", ".gitignore", "pytest.ini",
                 "requirements-dev.txt", "tools/coverage_gate.py", "tools/check_refs.py",
                 "tools/repo_metrics.py", "tools/security_scan.py"):
        assert (ROOT / name).is_file(), f"缺少文件: {name}"


def test_spec_docs_exist_and_have_numbered_requirements():
    docs = ROOT / "docs"
    for name in ("需求分析.md", "开发计划.md", "架构设计.md", "部署与配置.md", "答辩手册.md", "AI评审自述.md"):
        p = docs / name
        assert p.is_file() and p.stat().st_size > 500, f"规格文档缺失或过短: docs/{name}"

    req = (docs / "需求分析.md").read_text(encoding="utf-8")
    for i in range(1, 16):
        assert f"FR-{i:02d}" in req, f"需求分析缺少 FR-{i:02d}"
    for i in range(1, 9):
        assert f"NFR-{i:02d}" in req, f"需求分析缺少 NFR-{i:02d}"
    assert req.count("验收标准") >= 15, "每条 FR 应有验收标准"
    assert req.count("验证方式") >= 15, "每条 FR 应有验证方式"
    assert "实现模块" in req

    arch = (docs / "架构设计.md").read_text(encoding="utf-8")
    assert "```mermaid" in arch and ("sequenceDiagram" in arch or "graph" in arch)
    deploy = (docs / "部署与配置.md").read_text(encoding="utf-8")
    assert "JAVA_HOME" in deploy and "videotag.data" in deploy
    plan = (docs / "开发计划.md").read_text(encoding="utf-8")
    assert "```mermaid" in plan and "gantt" in plan


def test_root_readme_indexes_all_dimensions():
    text = (ROOT / "README.md").read_text(encoding="utf-8")
    for needle in ("docs/", "tests/", "skills/", "review/", ".codebuddy/rules/", "security/", "AGENTS.md"):
        assert needle in text, f"根 README 缺少入口: {needle}"


def test_env_example_documents_only_real_variables():
    text = (ROOT / ".env.example").read_text(encoding="utf-8")
    assert "JAVA_HOME" in text
    assert re.search(r"(?m)^\s*JAVA_HOME=", text), ".env.example 应给出 JAVA_HOME 示例键"
    assert "不读取" in text and "密钥" in text, "需说明程序运行不读取密钥/环境变量"
    code_lines = [l for l in text.splitlines() if l.strip() and not l.strip().startswith("#")]
    assert len(code_lines) == 1, "只应有一个真实生效的示例变量（JAVA_HOME）"


def test_agents_md_covers_all_modules_and_invariants():
    for rel in ("AGENTS.md", "videotag/AGENTS.md", "videotag/src/AGENTS.md",
                "videotag/src/videotag/model/AGENTS.md", "videotag/src/videotag/store/AGENTS.md",
                "videotag/src/videotag/ui/AGENTS.md", "videotag/dev/AGENTS.md",
                "diag/AGENTS.md", "docs/AGENTS.md", "tests/AGENTS.md", "review/AGENTS.md",
                "skills/AGENTS.md", "security/AGENTS.md", "tools/AGENTS.md"):
        p = ROOT / rel
        assert p.is_file() and p.stat().st_size > 300, f"缺少或过短的 AGENTS.md: {rel}"
    root_agents = (ROOT / "AGENTS.md").read_text(encoding="utf-8")
    assert "硬性不变量" in root_agents and "违反即缺陷" in root_agents
    for i in range(1, 9):
        assert f"{i}." in root_agents, "根 AGENTS.md 不变量应使用编号清单"


def test_review_folder_and_rules_are_complete():
    for i, slug in enumerate(("01-code-volume", "02-testing", "03-spec-docs", "04-skills",
                              "05-agents-md", "06-review-folder", "07-codebuddy-config",
                              "08-security-scan"), 1):
        p = ROOT / "review" / "checklists" / f"{slug}.md"
        assert p.is_file() and p.stat().st_size > 200, f"缺少评审清单: {p.name}"
    for rel in ("review/standards/engineering.md", "review/standards/grading-rubric.md",
                "review/templates/scorecard.md", "review/templates/issue-list.md",
                "review/templates/review-report.md", "review/reports/2026-12-21-audit.md"):
        assert (ROOT / rel).is_file(), f"缺少评审材料: {rel}"
    rules = ROOT / ".codebuddy" / "rules"
    for name in ("README.md", "backend.md", "frontend.md", "testing.md", "docs.md", "security.md", "release.md"):
        p = rules / name
        assert p.is_file() and p.stat().st_size > 200, f"缺少规则文件: {name}"
        if name != "README.md":
            text = p.read_text(encoding="utf-8")
            assert "禁止" in text or "必须" in text, f"{name} 需写成可执行规则"


def test_repository_has_no_dangling_refs_or_legacy_drive():
    res = check_refs.check_repo(ROOT)
    assert res["ok"], "引用检查失败:\n" + "\n".join(res["errors"][:30])
    assert res["error_count"] == 0
    assert res["checked_links"] >= 20, "引用检查应实际扫描到文档链接"
