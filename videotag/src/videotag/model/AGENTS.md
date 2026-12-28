# AGENTS.md · 数据模型（src/videotag/model）

本文件约束 `D:\project\videotag\src\videotag\model\` 下的纯数据模型。上级规则见 `..\AGENTS.md`，项目总则见 `..\..\..\AGENTS.md`。

## 定位

`model` 包只包含数据结构、默认值与简单判断，**不读写文件、不碰 Swing、不调用外部进程**；依赖方向只能 `ui → store → model`，`model` 不依赖任何其它包。

| 文件 | 职责 |
| --- | --- |
| `AppData.java` | 根聚合对象：标签、媒体库、视频、大类、文件夹规则、设置；`ensureDefaults()`、`newId()`、按名/ID 查找与标签校验 |
| `Tag.java` | 标签：`id`、`name`、`level`(1/2/3)、`group`、`color` |
| `VideoItem.java` | 视频记录：`libId + rel` 唯一键，`l1`/`l2`/`l3[]`、`favorite`、`note`、`size`、`mtime` 与显示辅助方法 |
| `Library.java` | 媒体库：`id`、`name`、`rootPath`、`volumeSerial`、`relFromVolume`、`markerId` |
| `CollectionDef.java` | 浏览大类聚合定义 |
| `FolderTagRule.java` | 文件夹前缀自动打标规则（目录、目标标签、作用范围、过期） |
| `Settings.java` | 界面/行为设置（由 `Store` 读取并夹取到合法范围） |

## 硬性规则

1. **必须保持纯数据**：禁止在 `model` 中新增文件 IO、`java.nio.file`、`javax.swing`、`ProcessBuilder` 或网络调用。
2. **必须保持视频键稳定**：视频身份是 `(libId, rel)`，`rel` 使用 `/` 分隔、与盘符无关；禁止用绝对路径做键。
3. **必须给缺省值**：新增字段时在构造器/`ensureDefaults()` 提供默认值，保证旧 `catalog.json` 缺字段仍可加载。
4. **禁止改动标签语义**：一级/二级互斥、三级并集的运算逻辑属于 `store/TagOps`，`model` 只存字段与简单判断。
5. **必须同步测试**：新增/修改模型字段后更新或补充 `tests/java/videotag/model/ModelTest.java`，并确认 `Main --selftest` 22 项通过。
6. **禁止引入第三方注解/库**；保持 Java 21 标准库、UTF-8 源码。

## 检查方式

```powershell
powershell -ExecutionPolicy Bypass -File D:\project\tests\scripts\run-java-tests.ps1 -RepoRoot D:\project
java -Dfile.encoding=UTF-8 -Dvideotag.data=%TEMP%\vt-self -cp D:\project\videotag\out videotag.Main --selftest
```

## 违反处理

违反纯数据约束或引入第三方依赖按 P1 缺陷处理；破坏旧数据兼容性（缺字段崩溃、改变唯一键）按 P0 处理并立即回滚修复。
