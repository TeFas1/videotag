"""pytest 公共夹具：定位仓库、JDK 与生成物，运行 JUnit 套件并解析报告。"""
from __future__ import annotations

import os
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET
from dataclasses import dataclass
from pathlib import Path

import pytest

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT))


def _find_tool(name: str) -> str:
    exe = name + (".exe" if os.name == "nt" else "")
    found = shutil.which(exe) or shutil.which(name)
    if found:
        return found
    java_home = os.environ.get("JAVA_HOME")
    if java_home:
        candidate = Path(java_home) / "bin" / exe
        if candidate.exists():
            return str(candidate)
    raise RuntimeError(f"找不到 {name}（需要 JDK 21 并配置 PATH 或 JAVA_HOME）")


@pytest.fixture(scope="session")
def java_exe() -> str:
    return _find_tool("java")


@pytest.fixture(scope="session")
def javac_exe() -> str:
    return _find_tool("javac")


def run_cmd(cmd: list[str], timeout: int = 180, cwd: Path | None = None,
            env: dict[str, str] | None = None) -> subprocess.CompletedProcess[str]:
    merged = os.environ.copy()
    if env:
        merged.update(env)
    return subprocess.run(
        cmd, cwd=str(cwd or ROOT), env=merged, timeout=timeout,
        capture_output=True, text=True, encoding="utf-8", errors="replace",
    )


@dataclass
class JunitSummary:
    returncode: int
    output: str
    tests: int
    failures: int
    errors: int
    skipped: int


def parse_junit_xml(reports_dir: Path) -> tuple[int, int, int, int]:
    tests = failures = errors = skipped = 0
    files = sorted(reports_dir.glob("TEST-*.xml"))
    for f in files:
        root = ET.parse(f).getroot()
        tests += int(root.attrib.get("tests", 0))
        failures += int(root.attrib.get("failures", 0))
        errors += int(root.attrib.get("errors", 0))
        skipped += int(root.attrib.get("skipped", 0))
    return tests, failures, errors, skipped


@pytest.fixture(scope="session")
def junit_suite() -> JunitSummary:
    """调用 tests/scripts/run-java-tests.ps1 跑完整 JUnit + JaCoCo 流程。"""
    if os.name == "nt":
        cmd = ["powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File",
               str(ROOT / "tests" / "scripts" / "run-java-tests.ps1"), "-RepoRoot", str(ROOT)]
    else:
        pytest.skip("run-java-tests.ps1 仅支持 Windows PowerShell")
    proc = run_cmd(cmd, timeout=300)
    out = proc.stdout + proc.stderr
    reports = ROOT / "tests" / "reports" / "junit"
    tests, failures, errors, skipped = parse_junit_xml(reports)
    return JunitSummary(proc.returncode, out, tests, failures, errors, skipped)
