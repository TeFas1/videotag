# AGENTS.md · 仓库工程工具（tools/）

本目录是仅依赖 Python 标准库的仓库工具，服务于度量、引用检查、安全扫描与覆盖率门禁。上级规则见 `..\AGENTS.md`。

## 工具清单

| 文件 | 作用 | 主要输出 | 退出码 |
| --- | --- | --- | --- |
| `repo_metrics.py` | 统计各区域总行/空行/注释/有效行 | Markdown 表格；可选 `--json` / `--md` | 0 |
| `check_refs.py` | 校验必需文件、Markdown 链接、行内代码路径、旧盘符残留 | PASS/FAIL 与错误列表；可选 `--json` | 0 通过 / 1 存在错误 |
| `security_scan.py` | SAST / SCA / 密钥 / 提示词注入四类扫描 | `security/raw/*.txt`（`--raw-dir` 可覆盖） | 0 无 HIGH / 1 有 HIGH / 2 失败 |
| `coverage_gate.py` | 解析 JaCoCo XML 并校验阈值 | 核心/全量覆盖率摘要 | 0 通过 / 1 低于阈值 / 2 输入错误 |

## 规则

1. **必须零第三方依赖**：只用 Python 标准库，不得引入 requests/yaml 等；禁止网络访问。
2. **必须只读仓库**：除显式输出路径（`security/raw`、`tests/reports`、`--json/--md`）外不得写文件；扫描不得执行仓库中的业务代码。
3. **必须真实可复跑**：输出包含扫描器版本、日期、范围、命中计数与文件:行号；不得硬编码「通过」结论。
4. **禁止弱化规则来消除真实告警**：发现真实缺陷时先修产品并补测试；仅允许对明确的误报改进规则（例如连字符目录名不作为高熵密钥），并在 `security/安全扫描报告.md` 说明。
5. **必须让工具函数可被 pytest 单测调用**：`tests/test_audit_tools.py` 直接 import 工具函数；改动后运行：
   ```powershell
   python -m pytest tests/test_audit_tools.py tests/test_security_scan.py -q
   ```
6. **必须同步文档**：新增/修改工具或阈值时更新 `docs/部署与配置.md`、`review/checklists/` 相关清单与根 `README.md`。
7. **历史留档 allowlist 仅限** `diag/skill-lab` 的迁移前构建/验收日志（`LEGACY_ALLOWLIST_PREFIXES`），不得扩大范围。

## 检查方式

```powershell
python tools/repo_metrics.py
python tools/check_refs.py
python tools/security_scan.py
python tools/coverage_gate.py tests/reports/jacoco-core.xml tests/reports/jacoco-all.xml --core-min 60
python -m pytest tests/test_audit_tools.py -q
```

## 违反处理

工具崩溃、扫描漏报真实高危、或通过修改规则掩盖缺陷按 P0 处理；文档/阈值不同步按 P1 处理。
