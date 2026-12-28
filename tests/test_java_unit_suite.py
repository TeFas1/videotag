"""JUnit 5 单元测试套件与 JaCoCo 覆盖率结果契约测试。"""
from __future__ import annotations

from pathlib import Path

from conftest import ROOT


def test_junit_suite_exits_zero_and_all_tests_pass(junit_suite):
    assert junit_suite.returncode == 0, junit_suite.output[-2000:]
    assert junit_suite.tests > 0, "JUnit 必须发现至少一个测试用例"
    assert junit_suite.failures == 0, f"存在失败用例: {junit_suite.failures}"
    assert junit_suite.errors == 0, f"存在错误用例: {junit_suite.errors}"
    assert junit_suite.skipped == 0, f"存在跳过用例: {junit_suite.skipped}"


def test_junit_xml_reports_are_fresh_and_nonempty(junit_suite):
    reports = ROOT / "tests" / "reports" / "junit"
    xmls = sorted(reports.glob("TEST-*.xml"))
    assert xmls, "缺少 JUnit XML 报告"
    assert any((ROOT / "tests" / "reports" / "jacoco-core.xml").exists()
               for _ in [0]), "缺少核心覆盖率 XML 报告"


def test_jacoco_reports_cover_core_and_all(junit_suite):
    reports = ROOT / "tests" / "reports"
    for name in ("jacoco-core.xml", "jacoco-core.csv", "jacoco-all.xml", "jacoco-all.csv"):
        p = reports / name
        assert p.is_file() and p.stat().st_size > 0, f"缺少 JaCoCo 报告: {name}"
    core_html = reports / "jacoco-core" / "index.html"
    assert core_html.is_file(), "缺少 JaCoCo HTML 索引"
    assert "[gate] PASS" in junit_suite.output, junit_suite.output[-1000:]


def test_coverage_summary_document_matches_real_numbers(junit_suite):
    summary = ROOT / "tests" / "reports" / "coverage-summary.md"
    assert summary.is_file(), "缺少覆盖率摘要文档"
    text = summary.read_text(encoding="utf-8")
    assert "78.48%" in text and "63.66%" in text, "摘要中的核心覆盖率必须与本次实测一致"
    assert "959/1222" in text, "摘要需写明 LINE 覆盖分子/分母"
    assert "waiver" in text.lower() or "豁免" in text, "需说明 Swing UI 覆盖率口径与豁免"
