# .codebuddy/rules/README.md · AI 代理分模块规则索引

本目录是面向 AI 编码代理的分模块可执行规则。进入对应工作范围时加载相应规则；规则与根 `AGENTS.md` 冲突时，以根 `AGENTS.md` 的安全红线与硬性不变量为准，并在评审报告中记录冲突点。

| 规则文件 | 生效范围 | 触发条件 | 核心约束 |
| --- | --- | --- | --- |
| `backend.md` | `videotag/src/videotag/model/`、`videotag/src/videotag/store/` | 改数据模型、持久化、同步、导入导出、卷识别 | 零第三方依赖、原子写、不改用户文件、JSON 深度上限、卷根白名单 |
| `frontend.md` | `videotag/src/videotag/ui/` | 改 Swing 界面、主题、对话框、自绘控件 | EDT 线程规则、布局不裁剪、危险操作二次确认、外部进程参数校验 |
| `testing.md` | `tests/`、`videotag/dev/` | 新增/修改测试或复测 | 真断言、失败非 0 退出、临时数据目录、覆盖率门槛 |
| `docs.md` | `docs/`、`README.md`、`review/`、各 `AGENTS.md` | 改文档或功能说明 | 编号需求、验收映射、无悬空引用、同步目录结构 |
| `security.md` | `tools/security_scan.py`、`security/`、全部源码 | 改动涉及输入、进程、文件、密钥或扫描 | 禁硬编码密钥、ProcessBuilder 参数白名单、四项扫描复跑 |
| `release.md` | `videotag/release/`、`dist/`（可选本地构建产物）、`VideoTag-1.0.0-win64.zip`、`skills/videotag-release/` | 发布构建或验收 | 同步 jar、zip 禁带 data、冷启动验收、清理重复源码 |

## 加载方式

1. 开始任务前阅读根 `AGENTS.md` 与目标目录的 `AGENTS.md`；
2. 按上表加载一个或多个规则文件；
3. 规则内每条均采用「必须/禁止 + 检查方式 + 违反处理」结构，逐条核对后再提交。

## 冲突处理

- 安全红线（用户数据只读、临时目录隔离、禁止硬编码密钥）优先级最高；
- 模块 `AGENTS.md` 补充具体目录约定，不覆盖根规则；
- 发现规则过时：修改规则文件并在 `review/reports/2026-12-21-audit.md` 复评章节登记。
