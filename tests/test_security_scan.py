"""运行 tools/security_scan.py，断言四项扫描产出且无 HIGH 级发现。"""
from __future__ import annotations

from conftest import ROOT
from tools import security_scan


def test_security_scan_produces_four_reports_without_high_findings(tmp_path):
    raw_dir = tmp_path / "raw"
    sections = security_scan.write_raw(ROOT, raw_dir)
    assert set(sections) == {"sast", "sca", "secrets", "prompt-injection"}
    assert security_scan.high_count(sections) == 0, "不得存在 HIGH 级安全发现"

    for name in ("sast.txt", "sca.txt", "secrets.txt", "prompt-injection.txt"):
        p = raw_dir / name
        assert p.is_file() and p.stat().st_size > 80, f"缺少原始报告: {name}"
        text = p.read_text(encoding="utf-8")
        assert "scanner: tools/security_scan.py" in text and "findings:" in text

    sast = (raw_dir / "sast.txt").read_text(encoding="utf-8")
    assert "VolumeUtil.java" in sast, "SAST 应记录 VolumeUtil 命令调用且为受控 MEDIUM"
    assert "sast-process-explorer-guarded" in sast, "SAST 应记录 MainFrame explorer 已校验"
    assert "[HIGH]" not in sast

    secrets = (raw_dir / "secrets.txt").read_text(encoding="utf-8")
    assert "无命中" in secrets or "findings: 0" in secrets
    prompt = (raw_dir / "prompt-injection.txt").read_text(encoding="utf-8")
    assert "无命中" in prompt or "findings: 0" in prompt

    sca = (raw_dir / "sca.txt").read_text(encoding="utf-8")
    assert "零第三方运行时依赖" in sca


def test_committed_security_report_has_four_sections():
    report = ROOT / "security" / "安全扫描报告.md"
    assert report.is_file(), "缺少 security/安全扫描报告.md"
    text = report.read_text(encoding="utf-8")
    for needle in ("SAST", "SCA", "密钥", "提示词注入", "raw/sast.txt", "raw/sca.txt",
                   "raw/secrets.txt", "raw/prompt-injection.txt"):
        assert needle in text, f"安全报告缺少: {needle}"


def test_scanner_cli_exit_zero_on_real_repo(tmp_path):
    rc = security_scan.main(["--root", str(ROOT), "--raw-dir", str(tmp_path / "raw")])
    assert rc == 0
