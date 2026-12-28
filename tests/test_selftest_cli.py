"""内置自检 `Main --selftest` 契约测试（使用临时数据目录，不触碰真实用户数据）。"""
from __future__ import annotations

from pathlib import Path

from conftest import ROOT, run_cmd


def test_selftest_passes_22_checks_with_isolated_data_dir(java_exe, tmp_path):
    data_dir = tmp_path / "vt-data"
    proc = run_cmd([
        java_exe, "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8",
        f"-Dvideotag.data={data_dir}",
        "-cp", str(ROOT / "videotag" / "out"), "videotag.Main", "--selftest",
    ], timeout=120)
    out = proc.stdout + proc.stderr
    assert proc.returncode == 0, out[-2000:]
    assert out.count("[ OK ]") == 22, f"应通过 22 项自检，实际 {out.count('[ OK ]')}:\n{out}"
    assert "[FAIL]" not in out
    assert "自检结果：通过 22 项，失败 0 项" in out
    # SelfTest 在自身临时目录中完成全部读写并在结束时清理，不应写入 -Dvideotag.data 指定位置或真实数据目录
    assert not data_dir.exists(), "自检应使用自身临时目录并在结束后清理，不应写入外部数据目录"
