#!/usr/bin/env python3
"""JaCoCo XML 覆盖率摘要与阈值门禁。

用法:
    python tools/coverage_gate.py tests/reports/jacoco-core.xml tests/reports/jacoco-all.xml --core-min 60

退出码:
    0  通过
    1  低于阈值
    2  输入文件缺失或无法解析
"""
from __future__ import annotations

import argparse
import sys
import xml.etree.ElementTree as ET
from pathlib import Path


def read_counters(xml_path: Path) -> dict[str, tuple[int, int]]:
    """从 JaCoCo XML 的 <report> 根节点读取计数器 -> {type: (missed, covered)}。"""
    root = ET.parse(xml_path).getroot()
    out: dict[str, tuple[int, int]] = {}
    for c in root.findall("counter"):
        out[c.attrib["type"]] = (int(c.attrib["missed"]), int(c.attrib["covered"]))
    return out


def pct(missed: int, covered: int) -> float:
    total = missed + covered
    return 0.0 if total == 0 else covered * 100.0 / total


def fmt(name: str, counters: dict[str, tuple[int, int]]) -> str:
    lines = []
    for key in ("LINE", "BRANCH", "METHOD", "INSTRUCTION"):
        if key in counters:
            m, c = counters[key]
            lines.append(f"  {key:<12}{c:>5}/{m + c:<5} {pct(m, c):6.2f}%")
    return name + "\n" + "\n".join(lines)


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description="JaCoCo 覆盖率摘要与阈值校验")
    ap.add_argument("core_xml", type=Path, help="核心范围（model+store）XML")
    ap.add_argument("all_xml", nargs="?", type=Path, help="全量范围 XML（可选）")
    ap.add_argument("--core-min", type=float, default=60.0, help="核心 LINE 覆盖率下限（百分比）")
    ap.add_argument("--branch-min", type=float, default=0.0, help="核心 BRANCH 覆盖率下限（百分比）")
    args = ap.parse_args(argv)

    paths = [p for p in (args.core_xml, args.all_xml) if p is not None]
    for p in paths:
        if not p.is_file():
            print(f"ERROR: 找不到覆盖率报告: {p}", file=sys.stderr)
            return 2

    try:
        core = read_counters(args.core_xml)
    except ET.ParseError as e:
        print(f"ERROR: 无法解析 {args.core_xml}: {e}", file=sys.stderr)
        return 2
    print(fmt("[core: videotag.model + videotag.store]", core))

    if args.all_xml is not None:
        try:
            allc = read_counters(args.all_xml)
        except ET.ParseError as e:
            print(f"ERROR: 无法解析 {args.all_xml}: {e}", file=sys.stderr)
            return 2
        print(fmt("[all: videotag.*]", allc))

    if "LINE" not in core:
        print("ERROR: 核心报告中缺少 LINE 计数器", file=sys.stderr)
        return 2
    line_pct = pct(*core["LINE"])
    branch_pct = pct(*core["BRANCH"]) if "BRANCH" in core else 100.0
    ok = line_pct >= args.core_min and branch_pct >= args.branch_min
    print(f"[gate] 核心 LINE {line_pct:.2f}% (要求 >= {args.core_min:.2f}%) · "
          f"BRANCH {branch_pct:.2f}% (要求 >= {args.branch_min:.2f}%)")
    print("[gate] PASS" if ok else "[gate] FAIL")
    return 0 if ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
