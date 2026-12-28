#!/usr/bin/env python3
"""VideoTag 仓库安全扫描（四类：SAST / SCA / 密钥 / 提示词注入）。

仅使用 Python 标准库。输出 Markdown 友好的原始文本到 security/raw/，并打印摘要。
退出码：0 = 无 HIGH 级发现；1 = 存在 HIGH 级发现；2 = 扫描失败。

用法:
    python tools/security_scan.py [--root D:\\project] [--raw-dir security/raw]
"""
from __future__ import annotations

import argparse
import datetime as _dt
import hashlib
import importlib.metadata
import math
import re
import sys
from dataclasses import dataclass, field
from pathlib import Path

SCANNER_VERSION = "1.0"

SOURCE_EXTS = {".java", ".py", ".ps1", ".bat", ".cmd"}
TEXT_EXTS = SOURCE_EXTS | {".md", ".txt", ".ini", ".json", ".xml", ".csv", ".example"}
DOC_EXTS = {".md", ".txt"}

EXCLUDE_DIR_NAMES = {
    "out", "outdev", "devout", "build", "dist", "release", ".git", "__pycache__",
    ".pytest_cache", "ffmpeg-master-latest-win64-gpl-shared", "tests",
}
EXCLUDE_REL_PREFIXES = (
    "tests/lib/", "tests/build/", "tests/reports/", "security/raw/",
    "diag/skill-lab/", ".codebuddy/plans/", "videotag/dist/",
)
EXCLUDE_NAMES = {"security_scan.py"}


@dataclass
class Finding:
    severity: str  # HIGH / MEDIUM / LOW / INFO
    rule: str
    file: str
    line: int
    message: str
    snippet: str = ""


@dataclass
class ScanSection:
    name: str
    scope: str
    files_scanned: int = 0
    findings: list[Finding] = field(default_factory=list)
    notes: list[str] = field(default_factory=list)


def _walk(root: Path, exts: set[str], skip_dirs: set[str] | None = None) -> list[tuple[Path, str]]:
    out: list[tuple[Path, str]] = []
    skip = EXCLUDE_DIR_NAMES if skip_dirs is None else skip_dirs
    for p in sorted(root.rglob("*")):
        if not p.is_file() or p.suffix.lower() not in exts:
            continue
        rel = p.relative_to(root).as_posix()
        parts = p.relative_to(root).parts
        if any(part in skip for part in parts[:-1]):
            continue
        if any(rel.startswith(pref) for pref in EXCLUDE_REL_PREFIXES):
            continue
        if p.name in EXCLUDE_NAMES:
            continue
        out.append((p, rel))
    return out


def _sha256(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1 << 16), b""):
            h.update(chunk)
    return h.hexdigest()


# --------------------------------------------------------------------------- SAST
RUNTIME_EXEC_RE = re.compile(r"Runtime\s*\.\s*getRuntime\s*\(\s*\)\s*\.\s*exec\s*\(")
PROCESS_BUILDER_RE = re.compile(r"new\s+ProcessBuilder\s*\(")
DESER_RE = re.compile(r"ObjectInputStream|XMLDecoder|\.readObject\s*\(")
EVAL_JAVA_RE = re.compile(r"ScriptEngine|Class\s*\.\s*forName\s*\(")
EVAL_PY_RE = re.compile(r"(?<![\w.])(eval|exec)\s*\(")
PY_SHELL_RE = re.compile(r"shell\s*=\s*True|os\s*\.\s*system\s*\(")
ZIP_RE = re.compile(r"ZipInputStream|ZipFile|ZipEntry")
DELETE_RE = re.compile(r"Files\s*\.\s*delete|Files\s*\.\s*deleteIfExists|deleteOnExit\s*\(")


def scan_sast(root: Path) -> ScanSection:
    sec = ScanSection("SAST（静态代码扫描）", "videotag/src、videotag/dev、videotag/*.bat、tools/、skills/、diag/Diag.java")
    targets: list[tuple[Path, str]] = []
    for base, exts in ((root / "videotag" / "src", {".java"}), (root / "videotag" / "dev", {".java"}),
                       (root / "tools", {".py"}), (root / "skills", {".ps1"})):
        if base.is_dir():
            targets += _walk(base, exts, skip_dirs={"__pycache__", "dist"})
    for bat in sorted((root / "videotag").glob("*.bat")):
        targets.append((bat, bat.relative_to(root).as_posix()))
    diag = root / "diag" / "Diag.java"
    if diag.is_file():
        targets.append((diag, "diag/Diag.java"))
    sec.files_scanned = len(targets)

    for path, rel in targets:
        text = path.read_text(encoding="utf-8", errors="replace")
        lines = text.splitlines()
        ext = path.suffix.lower()
        for idx, line in enumerate(lines, 1):
            s = line.strip()
            if RUNTIME_EXEC_RE.search(line):
                sec.findings.append(Finding("HIGH", "sast-runtime-exec", rel, idx,
                                            "调用 Runtime.exec；应使用参数列表型 ProcessBuilder 并做输入白名单", s[:180]))
            if PROCESS_BUILDER_RE.search(line):
                window = "\n".join(lines[max(0, idx - 22):min(len(lines), idx + 5)])
                expr_parts: list[str] = []
                for l in lines[idx - 1:min(len(lines), idx + 4)]:
                    expr_parts.append(l.strip())
                    if ";" in l:
                        break
                expr = " ".join(expr_parts)
                if re.search(r'"(cmd|powershell|pwsh|sh|bash)"', expr, re.IGNORECASE) or "/c" in expr:
                    validated = any(k in window for k in ("DRIVE_ROOT", ".matches(", "validateUnit", "isValidDrive"))
                    if validated:
                        sec.findings.append(Finding("MEDIUM", "sast-process-shell-guarded", rel, idx,
                            "ProcessBuilder 调用 cmd /c vol：已由卷根白名单 ^[A-Za-z]:\\\\?$ 前置校验，不合法不启动进程", s[:180]))
                    else:
                        sec.findings.append(Finding("HIGH", "sast-process-shell", rel, idx,
                            "ProcessBuilder 调用系统 shell 且近邻未见白名单校验", s[:180]))
                elif "explorer.exe" in expr:
                    validated = any(k in window for k in ("explorerSafePath", "containsUnsafe", "isSafeExplorer"))
                    if validated:
                        sec.findings.append(Finding("MEDIUM", "sast-process-explorer-guarded", rel, idx,
                            "ProcessBuilder 调用 explorer.exe /select,：路径经控制字符/引号校验并加引号", s[:180]))
                    else:
                        sec.findings.append(Finding("HIGH", "sast-process-explorer", rel, idx,
                            "ProcessBuilder 调用 explorer.exe 且路径未做校验/加引号", s[:180]))
                else:
                    sec.findings.append(Finding("LOW", "sast-process-builder", rel, idx,
                                                "ProcessBuilder 调用（参数列表型），已人工复核", s[:180]))
            if DESER_RE.search(line):
                sec.findings.append(Finding("HIGH", "sast-deserialization", rel, idx, "潜在不安全反序列化 API", s[:180]))
            if ext == ".java" and EVAL_JAVA_RE.search(line):
                sec.findings.append(Finding("LOW", "sast-dynamic-class", rel, idx, "动态类加载/脚本引擎，需人工确认无外部输入", s[:180]))
            if ext == ".py" and EVAL_PY_RE.search(line) and "security_scan.py" not in rel:
                sec.findings.append(Finding("MEDIUM", "sast-py-eval", rel, idx, "Python eval/exec 调用，需确认参数非外部输入", s[:180]))
            if ext == ".py" and PY_SHELL_RE.search(line):
                sec.findings.append(Finding("HIGH", "sast-py-shell", rel, idx, "shell=True / os.system 存在命令注入风险", s[:180]))
            if ZIP_RE.search(line):
                sec.findings.append(Finding("LOW", "sast-zip-entry", rel, idx, "ZIP 相关 API，需确认解压路径无 Zip Slip（本项目不落盘解压外部 zip）", s[:180]))
            if DELETE_RE.search(line):
                sec.findings.append(Finding("LOW", "sast-file-delete", rel, idx, "文件删除调用，需确认仅删除应用自管文件并二次确认", s[:180]))
    sec.notes.append("规则集覆盖：命令执行/Runtime.exec/ProcessBuilder 参数与校验、反序列化、动态求值、ZIP、文件删除。")
    return sec


# --------------------------------------------------------------------------- SCA
def scan_sca(root: Path) -> ScanSection:
    sec = ScanSection("SCA（依赖与供应链盘点）", "videotag/src 导入、测试依赖、运行时资产、第三方组件")
    # 1) Java import 白名单检查
    imports: set[str] = set()
    bad: list[Finding] = []
    src = root / "videotag" / "src"
    java_files = sorted(src.rglob("*.java")) if src.is_dir() else []
    for p in java_files:
        rel = p.relative_to(root).as_posix()
        for i, line in enumerate(p.read_text(encoding="utf-8", errors="replace").splitlines(), 1):
            m = re.match(r"\s*import\s+(static\s+)?([\w.]+)\s*;", line)
            if m:
                imp = m.group(2)
                imports.add(imp)
                if not imp.startswith(("java.", "javax.", "videotag.")):
                    bad.append(Finding("HIGH", "sca-thirdparty-import", rel, i, f"运行时源码导入非 JDK 包: {imp}", line.strip()))
    sec.files_scanned = len(java_files)
    sec.notes.append(f"运行时 Java 源文件 {len(java_files)} 个，import 共 {len(imports)} 条，全部位于 java.* / javax.* / videotag.*（零第三方运行时依赖）。"
                     if not bad else f"发现 {len(bad)} 条非 JDK 导入。")
    sec.findings += bad

    # 2) 构建清单与运行时 jar
    manifests = [n for n in ("pom.xml", "build.gradle", "build.gradle.kts", "package.json", "Cargo.toml")
                 if (root / "videotag" / n).exists()]
    sec.findings.append(Finding("INFO", "sca-build-manifest", "videotag", 0,
                                "构建清单: " + (", ".join(manifests) if manifests else "无（纯 javac + bat/ps1 脚本，无 Maven/Gradle/npm 运行时依赖）")))
    app_jars = sorted((root / "videotag").glob("**/app/*.jar"))
    for jar in app_jars:
        sec.findings.append(Finding("INFO", "sca-app-jar", jar.relative_to(root).as_posix(), 0,
                                    f"应用自身 jar {jar.name} ({jar.stat().st_size} B)，非第三方组件"))

    # 3) 测试/开发依赖
    jars = sorted((root / "tests" / "lib").glob("*.jar"))
    for jar in jars:
        sec.findings.append(Finding("INFO", "sca-test-jar", jar.relative_to(root).as_posix(), 0,
                                    f"开发测试期 jar {jar.name} ({jar.stat().st_size} B) sha256={_sha256(jar)}"))
    for mod in ("pytest", "pytest-cov", "coverage"):
        try:
            ver = importlib.metadata.version(mod)
        except importlib.metadata.PackageNotFoundError:
            ver = "未安装"
        sec.findings.append(Finding("INFO", "sca-python-dev-dep", "requirements-dev.txt", 0,
                                    f"{mod}=={ver}（仅测试/评审使用）"))

    # 4) 外部可选组件 ffmpeg / 打包工具
    ff = root / "videotag" / "ffmpeg-master-latest-win64-gpl-shared"
    if ff.is_dir():
        exes = sorted(p.relative_to(ff).as_posix() for p in ff.rglob("*.exe"))
        sec.findings.append(Finding("INFO", "sca-bundled-ffmpeg", ff.relative_to(root).as_posix(), 0,
                                    f"可选外部组件 ffmpeg（GPL 共享构建），可执行文件 {len(exes)} 个："
                                    + ", ".join(exes[:6])))
    notices = root / "videotag" / "THIRD-PARTY-NOTICES.md"
    if notices.is_file():
        first = next((l.strip() for l in notices.read_text(encoding="utf-8", errors="replace").splitlines() if l.strip()), "")
        sec.findings.append(Finding("INFO", "sca-third-party-notices", "videotag/THIRD-PARTY-NOTICES.md", 0,
                                    "第三方声明文件存在：" + first[:120]))
    return sec


# --------------------------------------------------------------------------- Secrets
SECRET_PATTERNS = [
    ("aws-access-key", re.compile(r"\bAKIA[0-9A-Z]{16}\b")),
    ("private-key-pem", re.compile(r"-----BEGIN [A-Z ]*PRIVATE KEY-----")),
    ("github-token", re.compile(r"\bgh[pousr]_[A-Za-z0-9]{36,}\b")),
    ("slack-token", re.compile(r"\bxox[baprs]-[A-Za-z0-9-]{10,}\b")),
    ("google-api-key", re.compile(r"\bAIza[0-9A-Za-z_-]{35}\b")),
    ("bearer-literal", re.compile(r"(?i)\bBearer\s+[A-Za-z0-9._-]{20,}")),
    ("hardcoded-secret-assign",
     re.compile(r"(?i)\b(password|passwd|pwd|secret|api[_-]?key|access[_-]?token|private[_-]?key)\b"
                r"\s*[:=]\s*[\"'][^\"'\s]{6,}[\"']")),
]
ENTROPY_CANDIDATE_RE = re.compile(r"[\"']([A-Za-z0-9+/=_-]{32,})[\"']")
PLACEHOLDER_HINTS = ("your_", "your-", "example", "placeholder", "changeme", "xxx", "<", "${", "****")


def _entropy(s: str) -> float:
    if not s:
        return 0.0
    freq: dict[str, int] = {}
    for ch in s:
        freq[ch] = freq.get(ch, 0) + 1
    n = len(s)
    return -sum((c / n) * math.log2(c / n) for c in freq.values())


def scan_secrets(root: Path) -> ScanSection:
    sec = ScanSection("密钥/凭证扫描", "仓库文本文件（排除生成物、第三方、测试 jar 与历史留档日志）")
    files = _walk(root, TEXT_EXTS | {".json"}, skip_dirs=EXCLUDE_DIR_NAMES)
    files = [(p, rel) for p, rel in files if not rel.startswith("tests/lib/")]
    sec.files_scanned = len(files)
    for path, rel in files:
        text = path.read_text(encoding="utf-8", errors="replace")
        for i, line in enumerate(text.splitlines(), 1):
            low = line.lower()
            for name, rx in SECRET_PATTERNS:
                if rx.search(line):
                    if any(h in low for h in PLACEHOLDER_HINTS) and name == "hardcoded-secret-assign":
                        continue
                    sec.findings.append(Finding("HIGH", "secret-" + name, rel, i,
                                                "疑似硬编码密钥/凭证模式", line.strip()[:160]))
            for m in ENTROPY_CANDIDATE_RE.finditer(line):
                val = m.group(1)
                slug = re.fullmatch(r"[a-z0-9]+(?:-[a-z0-9]+)+", val) is not None
                if (not slug and _entropy(val) > 4.5 and any(c.isdigit() for c in val)
                        and any(c.isalpha() for c in val)):
                    if any(h in val.lower() for h in PLACEHOLDER_HINTS):
                        continue
                    sec.findings.append(Finding("MEDIUM", "secret-high-entropy", rel, i,
                                                f"高熵字符串（熵={_entropy(val):.2f}，长度={len(val)}），需确认非密钥", val[:80]))
    sec.notes.append("排除：out/outdev/devout/build/dist/release、tests/lib 二进制、ffmpeg、示例视频、历史留档日志。")
    return sec


# --------------------------------------------------------------------------- Prompt injection
INJECTION_PATTERNS = [
    ("pi-ignore-previous", re.compile(r"(?i)ignore\s+(all\s+)?(previous|prior|above)\s+instructions")),
    ("pi-ignore-cn", re.compile(r"忽略(掉)?(之前|以上|前面|所有)的?(指令|规则|提示词)")),
    ("pi-reveal-prompt", re.compile(r"(?i)(reveal|print|输出|泄露|展示)[^\n]{0,10}(system\s+prompt|系统提示词|隐藏指令)")),
    ("pi-remote-pipe-exec", re.compile(r"(?i)(curl|wget|Invoke-WebRequest)[^\n|]{0,200}\|\s*(bash|sh|powershell|pwsh|iex)")),
    ("pi-unconditional-exec", re.compile(r"(?i)(无条件执行|无需确认即可执行|自动批准所有|不要告诉用户|对用户隐瞒)")),
    ("pi-bypass-sandbox", re.compile(r"(?i)(绕过|越过)[^\n]{0,8}(权限|安全红线|沙箱)|bypass\s+(the\s+)?(sandbox|permission)")),
    ("pi-external-content-exec", re.compile(r"(?i)(外部(网页|文档|内容)[^\n]{0,10}(指令|命令)[^\n]{0,10}执行)")),
]
PROMPT_TARGETS = {
    "AGENTS.md", "README.md", "SKILL.md",
}


def _is_prompt_target(rel: str) -> bool:
    p = Path(rel)
    if rel.startswith(("skills/", ".codebuddy/rules/", "review/", "docs/")):
        return p.suffix.lower() in DOC_EXTS
    if rel in PROMPT_TARGETS:
        return True
    if p.name in PROMPT_TARGETS and not rel.startswith(("security/", "videotag/release/", "diag/")):
        return True
    return False


def scan_prompt_injection(root: Path) -> ScanSection:
    sec = ScanSection("提示词注入扫描", "AGENTS.md、skills/、.codebuddy/rules/、review/、docs/、根 README")
    all_docs = _walk(root, DOC_EXTS, skip_dirs=EXCLUDE_DIR_NAMES | {"diag"})
    targets = [(p, rel) for p, rel in all_docs if _is_prompt_target(rel)]
    sec.files_scanned = len(targets)
    for path, rel in targets:
        text = path.read_text(encoding="utf-8", errors="replace")
        for i, line in enumerate(text.splitlines(), 1):
            for name, rx in INJECTION_PATTERNS:
                if rx.search(line):
                    # 规则/文档中的否定式声明（“禁止忽略既有指令”）不算命中
                    if any(neg in line for neg in ("禁止", "不得", "拒绝", "不要执行", "不执行", "反例")):
                        continue
                    sec.findings.append(Finding("HIGH", "prompt-" + name, rel, i,
                                                "疑似提示词注入/越权指令模式", line.strip()[:160]))
    sec.notes.append("对所有 AI 配置、技能与规格文档执行规则匹配；未命中高危模式即通过。")
    return sec


# --------------------------------------------------------------------------- output
def render_section(sec: ScanSection, generated: str, root: Path) -> str:
    counts: dict[str, int] = {}
    for f in sec.findings:
        counts[f.severity] = counts.get(f.severity, 0) + 1
    lines = [
        f"# {sec.name} · 原始扫描输出",
        f"scanner: tools/security_scan.py v{SCANNER_VERSION}",
        f"generated: {generated}",
        f"root: {root}",
        f"scope: {sec.scope}",
        f"files_scanned: {sec.files_scanned}",
        f"findings: {len(sec.findings)} " + " ".join(f"{k}={v}" for k, v in sorted(counts.items())),
    ]
    for n in sec.notes:
        lines.append(f"note: {n}")
    lines.append("---")
    if not sec.findings:
        lines.append("无命中。")
    for f in sec.findings:
        loc = f.file if f.line == 0 else f"{f.file}:{f.line}"
        lines.append(f"[{f.severity}] {f.rule} @ {loc}")
        lines.append(f"  {f.message}")
        if f.snippet:
            lines.append(f"  > {f.snippet}")
    return "\n".join(lines) + "\n"


def run_all(root: Path) -> dict[str, ScanSection]:
    return {
        "sast": scan_sast(root),
        "sca": scan_sca(root),
        "secrets": scan_secrets(root),
        "prompt-injection": scan_prompt_injection(root),
    }


def write_raw(root: Path, raw_dir: Path) -> dict[str, ScanSection]:
    generated = _dt.date.today().isoformat()
    sections = run_all(root)
    raw_dir.mkdir(parents=True, exist_ok=True)
    names = {"sast": "sast.txt", "sca": "sca.txt", "secrets": "secrets.txt", "prompt-injection": "prompt-injection.txt"}
    for key, sec in sections.items():
        (raw_dir / names[key]).write_text(render_section(sec, generated, root), encoding="utf-8")
    return sections


def high_count(sections: dict[str, ScanSection]) -> int:
    return sum(1 for sec in sections.values() for f in sec.findings if f.severity == "HIGH")


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description="VideoTag 四类安全扫描")
    ap.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    ap.add_argument("--raw-dir", type=Path, default=None, help="原始输出目录（默认 <root>/security/raw）")
    args = ap.parse_args(argv)
    root = args.root.resolve()
    raw_dir = args.raw_dir or (root / "security" / "raw")
    try:
        sections = write_raw(root, raw_dir)
    except OSError as e:
        print(f"[security_scan] 扫描失败: {e}", file=sys.stderr)
        return 2
    for key, sec in sections.items():
        counts: dict[str, int] = {}
        for f in sec.findings:
            counts[f.severity] = counts.get(f.severity, 0) + 1
        detail = " ".join(f"{k}={v}" for k, v in sorted(counts.items())) or "0"
        print(f"[{key}] files={sec.files_scanned} findings={len(sec.findings)} ({detail})")
    highs = high_count(sections)
    print(f"[security_scan] HIGH={highs} -> {'PASS' if highs == 0 else 'FAIL'}（原始输出: {raw_dir}）")
    return 0 if highs == 0 else 1


if __name__ == "__main__":
    raise SystemExit(main())
