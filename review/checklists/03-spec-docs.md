# 清单 03 · 规格文档（20 分）

## 检查目标

四类规格文档齐全、需求可追溯、架构图与部署说明真实可用，根 README 提供导航，无悬空引用。

## 检查步骤

1. 核对文档存在与篇幅：
   - `docs/需求分析.md`：背景/干系人/范围；`FR-01..FR-15` 与 `NFR-01..NFR-08`，每条含实现模块、验收标准、验证方式；与题目要求映射；非目标与假设；
   - `docs/开发计划.md`：里程碑 M0–M5、Mermaid gantt、WBS、4 轮迭代、风险与回滚、交付物；
   - `docs/架构设计.md`：Mermaid 架构图与关键时序图（启动/打标/刷新同步/换盘符/导入导出）、模块边界与依赖规则、持久化与降级、技术选型对比；
   - `docs/部署与配置.md`：环境要求、依赖说明、开发启动、发布包与冷启动验收、数据目录优先级、环境变量与 `.env.example` 对照、降级矩阵、FAQ、安全注意事项；
   - `docs/答辩手册.md`、`docs/AI评审自述.md`、根 `README.md` 索引。
2. 运行引用检查：
   ```powershell
   python tools/check_refs.py
   ```
   要求 `errors=0`、`PASS`；历史留档日志的旧盘符仅允许告警（见 `diag/AGENTS.md`）。
3. 核对需求编号与测试映射：随机抽取 3 条 FR/NFR，确认 `验证方式` 指向的命令或测试文件实际存在并可运行。
4. 核对 `.env.example` 只列真实变量 `JAVA_HOME` 并说明程序运行不读取密钥/环境变量。
5. 核对历史文档（`videotag/plan.md`、`videotag/test.md`）已标注历史性质，`s7-*.png` 与 `ProbeWidth` 等引用已如实处理。

## 通过标准

- [ ] 四类规格文档 + 答辩手册 + 自述 + 根 README 齐全
- [ ] FR-01..15、NFR-01..08 全部存在且带验收/验证方式
- [ ] Mermaid 图存在（gantt、架构/时序）
- [ ] `tools/check_refs.py` PASS，无悬空链接、无未标注的旧盘符
- [ ] `.env.example` 与部署文档一致

## 证据

- `python tools/check_refs.py` 输出
- `docs/` 各文档、根 `README.md`
