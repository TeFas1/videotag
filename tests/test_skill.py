"""仓库内技能 skills/videotag-release 的格式、路径与可执行性契约测试。"""
from __future__ import annotations

import re

from conftest import ROOT

SKILL_DIR = ROOT / "skills" / "videotag-release"
LEGACY_DRIVE = re.compile(r"(?i)\b[gG]:[/\\]project\b")


def test_skill_frontmatter_and_required_sections():
    skill_md = SKILL_DIR / "SKILL.md"
    assert skill_md.is_file(), "缺少 skills/videotag-release/SKILL.md"
    text = skill_md.read_text(encoding="utf-8")
    assert text.startswith("---\n"), "SKILL.md 必须以 YAML frontmatter 开头"
    front = text.split("---", 2)[1]
    assert re.search(r"(?m)^name:\s*videotag-release\s*$", front), "frontmatter 缺少 name: videotag-release"
    assert re.search(r"(?m)^description:\s*\S+", front), "frontmatter 缺少 description"
    for section in ("触发场景", "输入", "输出", "前置条件", "工作流", "成功判据", "退出码", "边界", "失败排查"):
        assert section in text, f"SKILL.md 缺少章节关键词: {section}"
    assert "Skill is valid!" in text, "SKILL.md 应保留 quick_validate 校验结论"


def test_skill_scripts_exist_and_default_to_d_drive():
    scripts = SKILL_DIR / "scripts"
    for name in ("build-release.ps1", "verify-release.ps1", "capture-window.ps1"):
        p = scripts / name
        assert p.is_file() and p.stat().st_size > 500, f"缺少技能脚本: {name}"
        assert not LEGACY_DRIVE.search(p.read_text(encoding="utf-8")), f"{name} 仍含旧盘符引用"

    build = (scripts / "build-release.ps1").read_text(encoding="utf-8")
    assert re.search(r"\$RepoRoot\s*=\s*['\"]D:[/\\]project/videotag['\"]", build), \
        "build-release.ps1 默认 RepoRoot 必须指向 D:/project/videotag"
    verify = (scripts / "verify-release.ps1").read_text(encoding="utf-8")
    assert "D:" in verify and not LEGACY_DRIVE.search(verify)


def test_skill_references_and_agents_rules_exist():
    refs = SKILL_DIR / "references"
    for name in ("checklist.md", "pitfalls.md", "artifact-layout.md"):
        p = refs / name
        assert p.is_file() and p.stat().st_size > 200, f"缺少技能参考文档: {name}"
    agents = ROOT / "skills" / "AGENTS.md"
    assert agents.is_file()
    text = agents.read_text(encoding="utf-8")
    assert "skills/videotag-release" in text and "g:" not in text.lower().replace("gif", "")

    skill_text = (SKILL_DIR / "SKILL.md").read_text(encoding="utf-8")
    assert not LEGACY_DRIVE.search(skill_text), "SKILL.md 不得残留旧盘符"
    assert "D:/project" in skill_text or "D:\\project" in skill_text
