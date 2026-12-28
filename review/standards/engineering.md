# 工程规范（Engineering Standards）

本规范适用于 `D:\project` 全部代码、脚本、文档与 AI 配置；违反项按 `review/README.md` 的 P0/P1/P2 分级处理。

## 1. 技术栈与依赖

- 产品运行时：**Java 21 + Swing，零第三方依赖**，只允许 `java.*`、`javax.*`、`videotag.*` 导入。
- 构建：`javac` + 批处理/PowerShell 脚本，不引入 Maven/Gradle；外部 `ffmpeg` 为可选增强，缺失时应用必须降级运行。
- 开发/测试期依赖：JUnit Platform Console 1.10.2、JaCoCo 0.8.12 固定在 `tests/lib/`；Python 依赖固定在 `requirements-dev.txt`（仅 pytest/pytest-cov）。测试依赖不得进入 `videotag/release/`（本地构建产物，可选、可删）或发布 zip。

## 2. 编码与文件格式

- 源码与文档统一 UTF-8；Markdown 使用无 BOM UTF-8；PowerShell 5.1 脚本（含中文）使用 UTF-8 with BOM 以兼容解析。
- `javac` 源文件参数文件必须无 BOM（`UTF8Encoding($false)`），否则报「无效文件名」。
- 新增代码遵循现有包结构与命名：`videotag.model`（纯数据）、`videotag.store`（持久化/同步/扫描）、`videotag.ui`（Swing 界面）。
- 依赖方向只允许 `ui → store → model`；`model` 不依赖 `store`/`ui`。

## 3. 数据安全红线

- 真实用户数据：`videotag/dist/VideoTag/data`、`videotag/release/VideoTag-1.0.0/` 下的 data 目录（这两处是本地构建产物，默认不随仓库保留、可删；若存在）与 `%APPDATA%\VideoTag`；这些位置只读，不得在测试或构建中改写。
- 所有测试、自检、演示使用临时数据目录（`@TempDir` 或 `-Dvideotag.data=%TEMP%\...`），结束后清理。
- 持久化必须原子写并保留 `.bak`；JSON 解析限制嵌套深度 256；外部输入字段跳过无效值而不是崩溃。
- 扫描只读，不移动/删除用户媒体文件；删除类应用操作必须二次确认。

## 4. 外部进程与安全

- 仅允许参数列表型 `ProcessBuilder`；禁止 `Runtime.exec`、Python `shell=True`、`os.system`。
- `VolumeUtil.serial` 仅接受匹配 `^[A-Za-z]:\\?$` 的卷根，否则直接返回 `null` 不启动进程。
- `MainFrame.showInExplorer` 必须经 `isSafeExplorerPath` 校验路径并加引号后调用 `explorer.exe`。
- 禁止硬编码密钥/口令/私钥；`.env.example` 只列真实生效的 `JAVA_HOME` 并明确程序运行不读取密钥。

## 5. 测试与覆盖率

- 单元测试：JUnit 5（`tests/java/`）+ pytest（`tests/test_*.py`），必须真实断言、失败非 0 退出。
- 覆盖率：核心范围 `videotag.model.* + videotag.store.*` 的 LINE ≥ 60%；`tools/` 的 pytest-cov ≥ 60%。Swing UI 由 `dev/` 图形自检与人工截图覆盖，作为显式 waiver 记录。
- 三层测试职责：单元（逻辑）、契约/集成（`--selftest` 与 `dev/*Test`）、图形自检（`Shot6`/`Shot7`/`SyncUiTest`），见 `tests/README.md`。
- 测试或修复缺陷后重跑并把真实数字写入 `tests/reports/coverage-summary.md`，不同步报告视为缺陷。

## 6. 文档与规格

- `docs/` 四类规格文档（需求分析、开发计划、架构设计、部署与配置）+ 答辩手册 + AI 评审自述；根 `README.md` 提供入口索引。
- 需求使用 `FR-01..FR-15`、`NFR-01..NFR-08` 编号，每条写明实现模块、验收标准、验证方式。
- 所有 Markdown 链接与行内路径必须可解析，仓库不得引用迁移前旧盘符路径；`python tools/check_refs.py` 必须 PASS。
- 历史材料（`videotag/plan.md`、`videotag/test.md`、历史日志）标注历史性质，不与现行规格混淆。

## 7. AGENTS.md 与 AI 配置

- 根 `AGENTS.md` 列出硬性不变量并索引下级规则；每个工程目录（`docs/`、`tests/`、`review/`、`skills/`、`security/`、`tools/` 及 `videotag/` 各源码模块）必须有 `AGENTS.md`。
- `.codebuddy/rules/` 按 backend/frontend/testing/docs/security/release 分模块，每条写成「必须/禁止 + 检查方式 + 违反处理」。
- 技能入库后路径指向 D 盘，章节齐全（触发场景/输入/输出/前置条件/流程/判据与退出码/边界/排查）。
- 评审后同步更新清单与报告，不得删除 `.codebuddy/`。

## 8. 评审与可追溯

- 评分证据只取自真实命令输出；报告记录日期、命令、退出码与原始输出路径（`security/raw/`、`tests/reports/`）。
- P0 缺陷清零才可交付；已修复项保留修复位置与复测证据。
