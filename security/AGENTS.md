# AGENTS.md · 安全扫描与报告（security/）

本目录保存四类安全扫描的原始输出（`raw/`）与汇总报告，供评审追溯。上级规则见 `..\AGENTS.md`，执行规则见 `.codebuddy/rules/security.md`。

## 内容清单

| 路径 | 来源 | 说明 |
| --- | --- | --- |
| `raw/sast.txt` | `python tools/security_scan.py` | SAST 原始命中（命令执行、反序列化、动态求值、ZIP、文件删除） |
| `raw/sca.txt` | 同上 | 依赖盘点（运行时导入白名单、测试 jar、Python dev 依赖、ffmpeg/声明） |
| `raw/secrets.txt` | 同上 | 密钥/高熵字符串扫描 |
| `raw/prompt-injection.txt` | 同上 | AGENTS/rules/skills/review/docs 提示词注入扫描 |
| `raw/sast-javac-lint.txt` | `javac -Xlint:all` | 编译告警原始输出 |
| `raw/metrics.txt` / `raw/metrics.json` | `python tools/repo_metrics.py` | 行数统计证据 |
| `安全扫描报告.md` | 人工汇总 | 范围/日期/工具版本/复跑命令/四项结论/修复状态/残余风险 |

## 规则

1. **必须由工具生成原始输出**：`raw/` 下文件不得手工编辑或伪造；每次改代码或规则后重跑 `python tools/security_scan.py` 并更新报告数字。
2. **必须保留真实发现与修复状态**：已修复项写明代码位置、单测与复扫结果；残余风险（如 Swing UI 未做自动化安全测试）如实列出。
3. **禁止**在报告中粘贴真实密钥、个人令牌或用户媒体清单；示例模式用描述替代。
4. **禁止**删除 `raw/` 原始输出或只保留结论；评审需可复跑比对。
5. **必须保证 `HIGH=0` 才能交付**；每次修复后执行：
   ```powershell
   python tools/security_scan.py
   python -m pytest tests/test_security_scan.py -q
   ```
6. **历史证据说明**：`diag/skill-lab/` 中迁移前日志不属于本目录扫描豁免范围之外的篡改对象；不要修改原始日志。

## 检查方式

```powershell
python tools/security_scan.py
python -m pytest tests/test_security_scan.py -q
```

## 违反处理

手工伪造扫描输出、隐瞒 HIGH 级发现或未同步报告按 P0 处理。
