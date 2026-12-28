#!/usr/bin/env python3
"""统计仓库各区域代码行数（总行 / 空行 / 注释行 / 有效行）。

口径（与 review/checklists/01-code-volume.md 一致）：
- 只统计源码文件：Java(*.java)、Python(*.py)、PowerShell(*.ps1)；
- 空行：仅含空白；
- 注释行：Java 的 `//`、`/* ... */` 块内行（含 `*` 开头与 `*/`）；Python/PowerShell 的 `#` 开头行；
- 有效行 = 总行 - 空行 - 注释行（含代码后行尾注释，仍算有效行）；
- 默认区域与排除生成/第三方产物目录（out/outdev/devout/build/dist/release/ffmpeg/tests/build 等）。

用法:
    python tools/repo_metrics.py [--root D:\\project] [--json PATH] [--md PATH]
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

# (key, 展示名, 相对根目录路径, 扩展名集合)
AREAS: list[tuple[str, str, str, tuple[str, ...]]] = [
    ("product_src", "产品源码 videotag/src", "videotag/src", (".java",)),
    ("dev_tests", "开发测试程序 videotag/dev", "videotag/dev", (".java",)),
    ("diag", "诊断工具 diag", "diag", (".java",)),
    ("tests_java", "JUnit 测试 tests/java", "tests/java", (".java",)),
    ("tests_py", "pytest 测试 tests/*.py", "tests", (".py",)),
    ("tools", "仓库工具 tools/*.py", "tools", (".py",)),
    ("skills", "技能脚本 skills/**", "skills", (".ps1",)),
]


def count_file(path: Path) -> dict[str, int]:
    """返回 {total, blank, comment, code, effective_lines: [...]}（effective_lines 不输出）。"""
    text = path.read_text(encoding="utf-8", errors="replace")
    lines = text.splitlines()
    total = len(lines)
    blank = comment = 0
    ext = path.suffix.lower()
    in_block = False
    for raw in lines:
        s = raw.strip()
        if not s:
            blank += 1
            continue
        if ext == ".java":
            if in_block:
                comment += 1
                if "*/" in s:
                    in_block = False
                continue
            if s.startswith("//"):
                comment += 1
                continue
            if s.startswith("/*"):
                comment += 1
                if "*/" not in s[2:]:
                    in_block = True
                continue
            if s.startswith("*"):
                comment += 1
                continue
        else:  # .py / .ps1
            if s.startswith("#"):
                comment += 1
                continue
        # 其余为有效行
    effective = total - blank - comment
    return {"total": total, "blank": blank, "comment": comment, "effective": effective}


def collect(root: Path) -> dict:
    result: dict = {"root": str(root), "areas": []}
    for key, label, rel, exts in AREAS:
        base = root / rel
        files = []
        if base.is_dir():
            for p in sorted(base.rglob("*")):
                if not p.is_file() or p.suffix.lower() not in exts:
                    continue
                relparts = p.relative_to(root).parts
                if any(part in {"build", "out", "outdev", "devout", "__pycache__", ".pytest_cache"}
                       for part in relparts[:-1]):
                    continue
                if key == "tests_py" and p.parent.name == "scripts":
                    continue
                files.append(p)
        rows = []
        sums = {"files": 0, "total": 0, "blank": 0, "comment": 0, "effective": 0}
        for f in files:
            c = count_file(f)
            rel_path = f.relative_to(root).as_posix()
            c["path"] = rel_path
            rows.append(c)
            sums["files"] += 1
            for k in ("total", "blank", "comment", "effective"):
                sums[k] += c[k]
        result["areas"].append({"key": key, "label": label, "path": rel, "summary": sums, "files": rows})
    return result


def to_markdown(data: dict) -> str:
    lines = [
        "# 代码行数统计",
        "",
        "口径：有效行 = 总行 - 空行 - 注释行；注释行含 Java `//`、`/* */` 块、`*` 行，Python/PowerShell `#` 行。",
        "生成命令：`python tools/repo_metrics.py`",
        "",
        "| 区域 | 文件数 | 总行 | 空行 | 注释 | 有效行 |",
        "| --- | ---: | ---: | ---: | ---: | ---: |",
    ]
    all_sum = {"files": 0, "total": 0, "blank": 0, "comment": 0, "effective": 0}
    for a in data["areas"]:
        s = a["summary"]
        lines.append(f"| {a['label']} | {s['files']} | {s['total']} | {s['blank']} | {s['comment']} | {s['effective']} |")
        for k in all_sum:
            all_sum[k] += s[k]
    lines.append(f"| **合计** | **{all_sum['files']}** | **{all_sum['total']}** | "
                 f"**{all_sum['blank']}** | **{all_sum['comment']}** | **{all_sum['effective']}** |")
    return "\n".join(lines) + "\n"


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description="统计仓库代码行数")
    ap.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    ap.add_argument("--json", type=Path, dest="json_path")
    ap.add_argument("--md", type=Path, dest="md_path")
    args = ap.parse_args(argv)

    data = collect(args.root.resolve())
    md = to_markdown(data)
    sys.stdout.write(md)
    if args.json_path:
        args.json_path.parent.mkdir(parents=True, exist_ok=True)
        args.json_path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    if args.md_path:
        args.md_path.parent.mkdir(parents=True, exist_ok=True)
        args.md_path.write_text(md, encoding="utf-8")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
