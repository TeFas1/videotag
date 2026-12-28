# 清单 07 · AI 代理配置（.codebuddy/rules，10 分）

## 检查目标

`.codebuddy/rules/` 提供按模块加载的可执行规则，与根 `AGENTS.md`、模块 `AGENTS.md` 层级清晰且无冲突。

## 检查步骤

1. 核对文件：`README.md`、`backend.md`、`frontend.md`、`testing.md`、`docs.md`、`security.md`、`release.md`。
2. 检查 `README.md`：含生效范围/触发条件表、加载方式、冲突处理（根安全红线优先）。
3. 逐份检查规则可执行性：每条使用「必须/禁止 + 检查方式 + 违反处理」，包含具体路径、命令或阈值：
   - backend：零依赖、原子写、VolumeUtil 白名单、Json 深度 256、同步/合并语义；
   - frontend：EDT、Theme/UiKit、布局不裁剪、explorer 参数校验、破坏性操作二次确认；
   - testing：真断言、失败非 0 退出、临时数据目录、覆盖率门槛、三层测试；
   - docs：FR/NFR 编号、验收映射、`check_refs.py`、禁止悬空引用与旧盘符；
   - security：禁硬编码密钥、ProcessBuilder 约束、四项扫描复跑、`HIGH=0`；
   - release：jar 同步、zip 禁带 data、冷启动验收、清理重复源码。
4. 检查与 `review/checklists/`、`AGENTS.md` 的交叉引用均指向真实文件。
5. 运行检查：
   ```powershell
   python -m pytest tests/test_repo_docs.py -q
   ```

## 通过标准

- [ ] 6 份模块规则 + README 齐全
- [ ] 每条规则含必须/禁止、检查方式、违反处理
- [ ] 规则与代码修复、测试命令一致，无空泛口号
- [ ] 目录索引与冲突处理明确

## 证据

- `.codebuddy/rules/` 全部文件
- `python -m pytest tests/test_repo_docs.py -q` 输出
