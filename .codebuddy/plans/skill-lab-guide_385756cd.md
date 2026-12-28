---
name: skill-lab-guide
overview: 为软件工程课程的「使用与创建技能」实验产出一份可执行的行动指南 md（D:/project/技能实验-行动指南.md），并在指南之外真实落地一个项目自建技能 + 触发截图证据，覆盖作业要求的图1（第三方技能）与图2（自建技能触发）。
todos:
  - id: guide-skeleton
    content: 编写 D:/project/技能实验-行动指南.md 骨架：作业映射、两任务步骤、截图清单、自查表
    status: completed
  - id: skill-init
    content: 用 [skill:skill-creator] 的 init_skill.py 在 ~/.codebuddy/skills 初始化 videotag-release
    status: completed
    dependencies:
      - guide-skeleton
  - id: skill-scripts
    content: 编写 build-release.ps1、verify-release.ps1、capture-window.ps1 三个可执行脚本与退出码约定
    status: completed
    dependencies:
      - skill-init
  - id: skill-docs
    content: 写 SKILL.md 与 references 三份文档（清单、踩坑、产物结构），覆盖触发语句与失败排查
    status: completed
    dependencies:
      - skill-scripts
  - id: skill-validate
    content: 用 quick_validate.py 与 package_skill.py 校验打包，并真实跑通一次编译自检与冷启动验收
    status: completed
    dependencies:
      - skill-docs
  - id: evidence
    content: 用 [skill:docx] 与 [skill:find-skills] 触发第三方技能、触发 videotag-release，截图存入 diag/skill-lab
    status: completed
    dependencies:
      - skill-validate
  - id: guide-finalize
    content: 把真实路径、体积、耗时、截图文件名与成稿素材回填指南，确保文档与产物一致
    status: completed
    dependencies:
      - evidence
---

## 用户要求

依据学校软件工程课的实验文档（`E:\xiazai\实验-使用与创建技能skill.docx`）与超星作业页截图，先生成一份**可执行的行动指南 md**，并在此基础上真实落地自建技能、留下触发证据。

## 交付物

1. `D:/project/技能实验-行动指南.md`（工作区根目录）
2. 真实可用的自建技能包（用户级，本机全局可用）
3. 两组截图证据：图1 使用第三方技能、图2 触发自建技能

## 指南必须对齐的作业要求

- 实验目的：引入第三方技能（查询、安装、使用）；把重复步骤写成技能并在项目中启用
- 实验过程：
- 使用第三方技能并给出截图（文档占位标注「图1 使用第三方的技能截图」）
- 创建技能：说明「经常重复的步骤是什么」→ 给出 `skill.md` 文件内容与 `references/` 内容（如有）→ 给出触发截图（「图2 技能使用截图」）
- 实验总结（成段文字）
- 提交要求：技能 skill.md、文件夹结构说明、项目中触发实例截图，一并放进 Word 上传，结课前完成

## 指南内容深度（已确认）

- **步骤**：按文档顺序给出操作步骤、命令、截图位置与截图规范
- **成稿素材**：可直接粘进 Word 的 SKILL.md 全文、文件夹结构说明、重复步骤分析、实验总结模板、图注
- **落地执行**：不止写文档，要真实创建技能、触发一次、截图留证，并让指南中的路径/命令/产物与真实结果一致

## 自建技能主题（已确认由我推荐）

`videotag-release`（VideoTag 发布打包与验收）：全量编译 → 自检与单测 → 更新发布 jar → 冷解压校验 → 启动截图 → 清理。理由：本项目反复执行次数最多、脚本与踩坑记录最完整、可验证性强，截图证据自然充分。

## 视觉要求

无界面改造；指南为纯 Markdown（标题层级、表格、代码块、检查清单），截图仅作证据，遵循「整屏 + 关键区域局部」两档。

## 一、总体策略

本轮分两条主线：**文档线**（行动指南 md，先出骨架再回填真实数据）与**落地线**（真实创建技能并触发取证）。两者交叉校验——指南里的每条命令、每张截图、每个体积数字都必须来自真实执行结果，避免「文档写一套、实际是另一套」导致作业露馅。

## 二、技术选型

- 指南：纯 Markdown，命令统一 PowerShell 形式（环境为 Windows PowerShell 5.1）
- 技能：遵循 CodeBuddy 技能规范，用户级路径 `C:\Users\lqr\.codebuddy\skills\videotag-release\`（该目录当前不存在，需新建）
- 脚手架与校验：复用内置 `skill-creator` 的 `init_skill.py` / `quick_validate.py` / `package_skill.py`（位于 `g:\codebuddy\CodeBuddy CN\resources\app\extensions\genie\out\extension\builtin\skill-creator\scripts\`，已核实存在）
- 技能内脚本：PowerShell（`.ps1`），直接复用本项目已验证的 Java 发布流程；不引入新依赖
- 触发证据：真实调用技能执行一次发布验收，并对 CodeBuddy 会话窗口 + 产物目录截屏

## 三、行动指南 md 结构（`D:/project/技能实验-行动指南.md`）

1. **一页速览**：作业要求 → 交付物 → 评分点映射表；总耗时估计（约 40–60 分钟）
2. **第 0 步 建证据目录**：`D:/project/diag/skill-lab/`，约定截图命名 `fig1-*.png`、`fig2-*.png`
3. **任务一 使用第三方技能**：查询（`find-skills` 检索 / 浏览 marketplace 目录）→ 确认已装（`docx`、`pdf`、`xlsx` 等）→ 触发（用 `docx` 读取作业文档、用 `xlsx` 生成自检结果表、用 `pdf` 输出验收单，任选其一为主线）→ 截图规范与「图1」说明文字成稿
4. **任务二 创建技能**：

- 4.1 重复步骤盘点：列出本项目 5 类重复动作（编译回归、打包发布、冷启动验收、截图留证、数据备份），说明为何选「发布打包与验收」
- 4.2 技能设计：名称、触发语句示例、脚本职责、references 内容
- 4.3 创建步骤：`init_skill.py` → 编辑 SKILL.md → 写 scripts/references → `quick_validate.py` → `package_skill.py`
- 4.4 **SKILL.md 全文成稿**（可直接粘进 Word 的代码块）
- 4.5 **文件夹结构说明成稿**（树状图 + 每个文件作用一句话）
- 4.6 **references 成稿**（验收清单、踩坑记录）
- 4.7 触发实例：自然语言触发语句 + 执行命令 + 产物清单 + 「图2」说明文字

5. **实验总结模板**：3 段式（做了什么 / 收获与难点 / 改进方向），留可替换数字
6. **提交前自查表**：勾选项（skill.md 已贴、结构说明已贴、图1/图2 清晰可读、路径不暴露隐私、Word 另存提交）
7. **常见坑速查**：PowerShell 写参数文件必须无 BOM；`jar` 不在 PATH 需用 JDK 全路径；`-Dstdout.encoding=UTF-8` 在 PS 中必须加引号；中文/空格路径加引号；截图前需 `SetProcessDPIAware` + `SetForegroundWindow` 否则截到别的窗口；结束进程后再删临时目录

## 四、自建技能设计（`videotag-release`）

**触发语义**：用户说「打包发布 VideoTag / 出 1.0.0 安装包 / 帮我跑一遍发布验收 / 冷启动验一下 exe」时启用。

**职责边界**：只做「编译 → 自检 → 更新发布 jar → 冷解压验收 → 截图 → 清理」，不修改业务代码、不删除磁盘视频文件；重新压缩 126 MB 整包为可选开关（默认关闭以控时长）。

**脚本契约（PowerShell 参数）**：

```
# scripts/build-release.ps1
#   -RepoRoot <D:/project/videotag>  -UpdateJar:<bool>  -WithZip:<bool>  -OutLog <path>
#   退出码 0 成功 / 1 编译失败 / 2 自检或单测失败 / 3 打包失败

# scripts/verify-release.ps1
#   -ZipPath <VideoTag-1.0.0-win64.zip> | -AppDir <release/VideoTag-1.0.0>
#   -ShotDir <D:/project/diag/skill-lab>  -WaitSeconds 14  -KeepTemp:<bool>
#   校验：exe 存在、data 不存在、主窗口句柄非 0；输出 fig2-coldstart-*.png + 结果摘要

# scripts/capture-window.ps1
#   -ProcessName VideoTag  -OutFile <png>  -Foreground:<bool>
#   DPI 感知 + SetForegroundWindow + CopyFromScreen
```

**SKILL.md 结构**：frontmatter（name、description 用第三人称说明「何时使用」）→ 快速开始（一条命令跑完）→ 分步流程（每步命令 + 成功判据）→ 失败排查 → 产物清单 → references 索引。

**references/**：`checklist.md`（发布验收 12 条清单）、`pitfalls.md`（BOM、jar 路径、PS 引号、DPI 截图、临时目录清理）、`artifact-layout.md`（发布目录结构与体积构成：app/ffmpeg≈184 MB、runtime≈147 MB、压缩后≈126 MB）。

## 五、验证与取证

1. `quick_validate.py` 通过；`package_skill.py` 生成 zip 且校验通过
2. 真实触发一次：`verify-release.ps1 -ZipPath ... -ShotDir D:/project/diag/skill-lab` 全流程跑通，输出截图与摘要
3. 图1：用 `docx` 技能读取 `E:\xiazai\实验-使用与创建技能skill.docx`（真实触发第三方技能），整屏截图
4. 图2：触发 `videotag-release` 的会话截图 + 生成物截图（两张拼为图2a/图2b）
5. 回填：把真实体积、耗时、截图文件名、退出码写回指南，确保文档与结果一致

## 六、执行注意

- 先建 `~\.codebuddy\skills\`，用 `init_skill.py videotag-release` 生成骨架，再覆盖内容，避免手写目录漏 `assets/` 处理
- 脚本内所有路径用参数注入并 `Test-Path` 断言，失败即 `exit 1` 并打印修复建议，禁止静默继续
- 验收脚本必须 `try/finally` 结束进程与清理 `%TEMP%` 目录，避免残留进程占用 jar 导致后续失败
- 不重新构建 exe（耗时且无必要），默认仅更新 `release/.../app/VideoTag.jar` 与 `dist/VideoTag/app/` 副本
- 截图不得出现个人隐私路径（用户目录名可接受，但避免暴露无关文件）；指南中对绝对路径做「示例」标注

## 七、架构与数据流

```mermaid
graph LR
    A[技能触发: 打包发布/跑验收] --> B[scripts/build-release.ps1]
    B --> C[out/ 编译产物]
    B --> D[release/app/VideoTag.jar]
    B --> E{WithZip?}
    E -->|是| F[VideoTag-1.0.0-win64.zip]
    A --> G[scripts/verify-release.ps1]
    F --> G
    G --> H[capture-window.ps1 截图]
    H --> I[diag/skill-lab/fig2-*.png]
    G --> J[结果摘要: 结构断言/耗时/退出码]
    J --> K[技能实验-行动指南.md 回填]
```

## 八、目录结构

```text
D:/project/
├── 技能实验-行动指南.md                  # [NEW] 主交付：作业要求映射、两任务步骤、SKILL.md 与结构说明成稿、截图清单、总结模板、自查表、常见坑
├── diag/
│   └── skill-lab/                        # [NEW] 证据目录
│       ├── fig1-thirdparty-skill.png     # [NEW] 第三方技能（docx）触发截图
│       ├── fig2-skill-trigger.png        # [NEW] 自建技能触发会话截图
│       ├── fig2-coldstart-result.png     # [NEW] 冷启动验收产物与结果摘要
│       └── verify-summary.txt            # [NEW] 脚本输出的断言/耗时/退出码摘要
└── videotag/                             # [MODIFY-仅读取] 不修改业务代码

C:/Users/lqr/.codebuddy/skills/
└── videotag-release/                     # [NEW] 用户级自建技能
    ├── SKILL.md                          # [NEW] frontmatter(name/description) + 快速开始 + 分步流程 + 失败排查 + references 索引
    ├── scripts/
    │   ├── build-release.ps1             # [NEW] 无 BOM 参数文件编译、selftest/单测、更新发布 jar、可选重压 zip；分阶段退出码
    │   ├── verify-release.ps1            # [NEW] 冷解压/直接校验 exe 与 data 断言、启动、截图、finally 清理
    │   └── capture-window.ps1            # [NEW] DPI 感知窗口截图工具函数（被 verify 调用）
    ├── references/
    │   ├── checklist.md                  # [NEW] 发布验收清单（结构/自检/可视化/数据一致性）
    │   ├── pitfalls.md                   # [NEW] 已踩坑与修复（BOM、jar 全路径、PS 引号、DPI 截图、进程占用）
    │   └── artifact-layout.md            # [NEW] 发布目录结构、体积构成与瘦身建议
    └── dist/
        └── videotag-release.zip          # [NEW] package_skill.py 产出的可分发包（用于证明校验通过）
```

## 九、关键接口

```
# scripts/verify-release.ps1 参数面（供指南与 SKILL.md 引用，保持一致）
param(
  [Parameter(Mandatory=$true)][string]$ZipPath,
  [string]$ShotDir = "D:/project/diag/skill-lab",
  [int]$WaitSeconds = 14,
  [switch]$KeepTemp
)
# 行为：解压 → 断言 exe 存在、data 不存在 → 启动 → 等待主窗口 → 截图 → 结束进程 → 清理临时目录
# 输出：$ShotDir/fig2-coldstart-result.png、$ShotDir/verify-summary.txt；退出码 0/1/2
```

## Agent Extensions

### Skill

- **skill-creator**
- Purpose: 用其 `init_skill.py` 初始化 `videotag-release` 骨架，用 `quick_validate.py` / `package_skill.py` 完成规范校验与打包，并按其「技能解剖/渐进式披露」规范撰写 SKILL.md 与 references
- Expected outcome: 生成符合规范的技能目录，校验通过并产出 `videotag-release.zip`

### Skill

- **docx**
- Purpose: 真实触发第三方技能——读取 `E:\xiazai\实验-使用与创建技能skill.docx` 提取正文与占位结构，作为图1 证据；同时为后续把素材填进 Word 交作业提供路径
- Expected outcome: 成功的第三方技能调用截图（图1），并可由指南引用该次调用作为「安装并使用第三方技能」的实例

### Skill

- **find-skills**
- Purpose: 演示作业要求的「查询技能」环节——检索并说明如何发现/安装外部技能，形成可截图的查询过程
- Expected outcome: 检索结果截图或输出记录，写入指南的任务一「查询」步骤