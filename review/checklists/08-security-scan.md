# 清单 08 · 安全扫描（10 分）

## 检查目标

具备可复现的安全扫描工具与原始输出，SAST、SCA、密钥、提示词注入四项均有真实结论、命中数、修复状态与残余风险说明。

## 检查步骤

1. 运行扫描并确认退出码 0（无 HIGH）：
   ```powershell
   python tools/security_scan.py
   ```
2. 核对原始输出 `security/raw/`：
   - `sast.txt`：命令执行/ProcessBuilder/反序列化/动态求值/ZIP/文件删除规则；当前 HIGH=0，2 项 MEDIUM（`VolumeUtil` 卷根白名单已校验、`MainFrame` explorer 路径已校验），6 项 LOW；
   - `sca.txt`：运行时 Java 36 个文件导入全部为 `java.*`/`javax.*`/`videotag.*`（零第三方运行时依赖）；列出测试 jar sha256、Python dev 依赖版本、ffmpeg 与第三方声明；
   - `secrets.txt`：0 命中（排除生成物、第三方与历史留档日志）；
   - `prompt-injection.txt`：0 命中（扫描 AGENTS/rules/skills/review/docs）。
3. 核对 `security/raw/sast-javac-lint.txt`：`javac -Xlint:all` 原始告警输出。
4. 核对 `security/安全扫描报告.md`：范围/日期/工具版本/复跑命令；四项分别给出结论、命中数、逐条发现、修复状态与残余风险、限制说明。
5. 运行扫描契约测试：
   ```powershell
   python -m pytest tests/test_security_scan.py -q
   ```
6. 抽查真实修复：`videotag/src/videotag/store/VolumeUtil.java` 卷根正则、`Json.java` 深度上限、`videotag/src/videotag/ui/MainFrame.java` 的 `isSafeExplorerPath` 与引号处理，且对应单测存在。

## 通过标准

- [ ] `tools/security_scan.py` 可复跑且 `HIGH=0`
- [ ] 四类原始输出齐全且非空
- [ ] `security/安全扫描报告.md` 四项结论与命中数真实一致
- [ ] 真实发现均有修复代码、单测与复扫证据
- [ ] `tests/test_security_scan.py` 通过

## 证据

- `security/raw/sast.txt`、`security/raw/sca.txt`、`security/raw/secrets.txt`、`security/raw/prompt-injection.txt`、`security/raw/sast-javac-lint.txt`
- `security/安全扫描报告.md`
