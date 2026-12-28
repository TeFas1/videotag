#!/usr/bin/env python3
"""仓库引用与文档完整性检查。

检查项：
1. 必需文件/目录存在（AGENTS.md 覆盖、review/rules/skills/docs/security/tests 等）；
2. 所有 Markdown 相对链接指向的本地文件存在；
3. Markdown 行内代码中的路径（含 `/` 或 `\\` 且带已知扩展名/顶层目录）存在；
   本地构建产物目录（`videotag/release/`、`videotag/dist/`）视为可选，不要求存在；
4. 旧盘符残留（迁移前 G 盘工作区路径；历史留档日志 allowlist 仅告警）。

用法:
    python tools/check_refs.py [--root D:\\project] [--json PATH]
退出码: 0 无错误（允许历史留档告警）；1 存在错误。
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

REQUIRED_FILES = [
    "AGENTS.md",
    "README.md",
    ".env.example",
    ".gitignore",
    "pytest.ini",
    "requirements-dev.txt",
    "docs/AGENTS.md",
    "docs/需求分析.md",
    "docs/开发计划.md",
    "docs/架构设计.md",
    "docs/部署与配置.md",
    "docs/答辩手册.md",
    "docs/AI评审自述.md",
    "review/AGENTS.md",
    "review/README.md",
    "review/standards/engineering.md",
    "review/standards/grading-rubric.md",
    "review/checklists/01-code-volume.md",
    "review/checklists/02-testing.md",
    "review/checklists/03-spec-docs.md",
    "review/checklists/04-skills.md",
    "review/checklists/05-agents-md.md",
    "review/checklists/06-review-folder.md",
    "review/checklists/07-codebuddy-config.md",
    "review/checklists/08-security-scan.md",
    "review/templates/scorecard.md",
    "review/templates/issue-list.md",
    "review/templates/review-report.md",
    "review/reports/2026-12-21-audit.md",
    ".codebuddy/rules/README.md",
    ".codebuddy/rules/backend.md",
    ".codebuddy/rules/frontend.md",
    ".codebuddy/rules/testing.md",
    ".codebuddy/rules/docs.md",
    ".codebuddy/rules/security.md",
    ".codebuddy/rules/release.md",
    "skills/AGENTS.md",
    "skills/videotag-release/SKILL.md",
    "skills/videotag-release/scripts/build-release.ps1",
    "skills/videotag-release/scripts/verify-release.ps1",
    "skills/videotag-release/scripts/capture-window.ps1",
    "security/AGENTS.md",
    "security/安全扫描报告.md",
    "tests/AGENTS.md",
    "tests/README.md",
    "tests/conftest.py",
    "tools/AGENTS.md",
    "tools/repo_metrics.py",
    "tools/check_refs.py",
    "tools/security_scan.py",
    "tools/coverage_gate.py",
    "videotag/src/videotag/model/AGENTS.md",
    "videotag/src/videotag/store/AGENTS.md",
    "videotag/src/videotag/ui/AGENTS.md",
    "videotag/src/AGENTS.md",
    "videotag/dev/AGENTS.md",
    "videotag/AGENTS.md",
    "diag/AGENTS.md",
]

# 历史证据允许保留迁移前盘符；仅告警不报错
LEGACY_ALLOWLIST_PREFIXES = (
    "diag/skill-lab/build-release",
    "diag/skill-lab/verify-summary.txt",
)

SKIP_DIRS = {
    "out", "outdev", "devout", "build", "dist", "release", ".git", "__pycache__",
    ".pytest_cache", "ffmpeg-master-latest-win64-gpl-shared", "tests/lib",
}
SKIP_PATH_PARTS = {("tests", "reports"), ("tests", "build"), ("security", "raw")}

TEXT_EXTS = {".md", ".txt", ".py", ".ps1", ".bat", ".java", ".json", ".ini", ".xml", ".csv", ".cmd", ".sh", ".log"}
LEGACY_RE = re.compile(r"(?i)\b[gG]:[/\\]project\b")

# 本地构建产物（jpackage / 发布目录）：可删可再生，文档引用不要求磁盘上存在
OPTIONAL_OUTPUT_PREFIXES = ("videotag/release/", "videotag/dist/")

TOP_DIRS = ("videotag", "docs", "tests", "tools", "review", "skills", "security", "diag", ".codebuddy")
KNOWN_EXTS = (".md", ".java", ".py", ".ps1", ".bat", ".jar", ".png", ".txt", ".json", ".zip",
              ".xml", ".csv", ".ini", ".ico", ".docx", ".example", ".class")

LINK_RE = re.compile(r"!?\[[^\]]*\]\(([^)\s]+)(?:\s+\"[^\"]*\")?\)")
CODE_RE = re.compile(r"`([^`\n]+)`")


def iter_files(root: Path):
    for p in sorted(root.rglob("*")):
        if not p.is_file():
            continue
        rel = p.relative_to(root)
        parts = rel.parts
        if any(part in SKIP_DIRS for part in parts[:-1]):
            continue
        if len(parts) > 1 and (parts[0], parts[1]) in SKIP_PATH_PARTS:
            continue
        yield p, rel.as_posix()


def resolve_ref(root: Path, md_file: Path, token: str) -> Path | None:
    """把引用解析为磁盘路径；找不到返回 None。"""
    t = token.strip().strip("`")
    if not t or t.startswith(("http://", "https://", "mailto:", "#", "data:", "file://")):
        return None
    t = t.split("#", 1)[0].split("?", 1)[0]
    if not t:
        return None
    t = t.replace("\\", "/")
    # 去掉行号后缀 :123 或 :12-15
    t = re.sub(r":\d+(-\d+)?$", "", t)
    candidates = []
    p = Path(t)
    if p.is_absolute():
        candidates.append(p)
    else:
        candidates.append(md_file.parent / p)
        candidates.append(root / p)
    for c in candidates:
        if c.exists():
            return c
    return None


def is_checkable_code_token(tok: str) -> bool:
    """只校验带目录前缀（仓库顶层目录或 ./ ../）的行内路径，避免把类名/包名当路径。"""
    t = tok.strip()
    if len(t) < 3 or " " in t or any(ch in t for ch in "*<>{}|$=();,"):
        return False
    if t.startswith(("http://", "https://", " -", "-D", "--")):
        return False
    t2 = t.replace("\\", "/")
    if "/" not in t2:
        return False
    if t.startswith(("./", "../")):
        return True
    first = t2.split("/", 1)[0]
    return first in TOP_DIRS


def check_repo(root: Path) -> dict:
    errors: list[str] = []
    warnings: list[str] = []
    checked_links = 0
    checked_codes = 0

    missing = [f for f in REQUIRED_FILES if not (root / f).exists()]
    for f in missing:
        errors.append(f"缺少必需文件: {f}")

    for p, rel in iter_files(root):
        if p.suffix.lower() not in TEXT_EXTS:
            continue
        try:
            text = p.read_text(encoding="utf-8")
        except UnicodeDecodeError:
            continue

        # 旧盘符扫描（跳过 Markdown 之外不需要？统一扫描文本）
        if LEGACY_RE.search(text):
            allow = any(rel.startswith(pref) for pref in LEGACY_ALLOWLIST_PREFIXES)
            for i, line in enumerate(text.splitlines(), 1):
                if LEGACY_RE.search(line):
                    msg = f"旧盘符残留 {rel}:{i}: {line.strip()[:120]}"
                    (warnings if allow else errors).append(msg)

        if p.suffix.lower() != ".md":
            continue

        # Markdown 链接
        for i, line in enumerate(text.splitlines(), 1):
            for m in LINK_RE.finditer(line):
                token = m.group(1).strip()
                if not token or token.startswith(("http://", "https://", "mailto:", "#")):
                    continue
                if any(ch in token for ch in "<>{}*"):
                    continue
                checked_links += 1
                if resolve_ref(root, p, token) is None:
                    errors.append(f"悬空链接 {rel}:{i}: ({token})")

        # 行内代码中的路径引用
        in_fence = False
        for i, line in enumerate(text.splitlines(), 1):
            if line.strip().startswith("```"):
                in_fence = not in_fence
                continue
            if in_fence:
                continue
            for m in CODE_RE.finditer(line):
                tok = m.group(1).strip()
                if not is_checkable_code_token(tok):
                    continue
                # 纯命令/示例跳过
                if tok.startswith(("python ", "powershell ", "java ", "javac ", "pytest", "pip ")):
                    continue
                # 运行期产物路径（如 catalog.json、thumbs）不强制存在
                base = tok.replace("\\", "/").rstrip("/").split("/")[-1]
                if base in {"catalog.json", "catalog.json.bak"} or tok.startswith("tests/reports/"):
                    continue
                # 本地构建产物目录（可删可再生）不强制存在
                if tok.replace("\\", "/").startswith(OPTIONAL_OUTPUT_PREFIXES):
                    continue
                checked_codes += 1
                if resolve_ref(root, p, tok) is None:
                    errors.append(f"悬空路径引用 {rel}:{i}: `{tok}`")

    return {
        "root": str(root),
        "ok": not errors,
        "checked_links": checked_links,
        "checked_code_paths": checked_codes,
        "error_count": len(errors),
        "warning_count": len(warnings),
        "errors": errors,
        "warnings": warnings,
    }


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description="仓库引用与文档完整性检查")
    ap.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    ap.add_argument("--json", type=Path, dest="json_path")
    args = ap.parse_args(argv)
    res = check_repo(args.root.resolve())
    print(f"[check_refs] root={res['root']}")
    print(f"[check_refs] 本地链接 {res['checked_links']} 个 · 行内代码路径 {res['checked_code_paths']} 个")
    for w in res["warnings"]:
        print(f"[WARN] {w}")
    for e in res["errors"]:
        print(f"[ERROR] {e}")
    print(f"[check_refs] errors={res['error_count']} warnings={res['warning_count']} -> "
          + ("PASS" if res["ok"] else "FAIL"))
    if args.json_path:
        args.json_path.parent.mkdir(parents=True, exist_ok=True)
        args.json_path.write_text(json.dumps(res, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return 0 if res["ok"] else 1


if __name__ == "__main__":
    raise SystemExit(main())
