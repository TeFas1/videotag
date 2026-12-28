# 清单 05 · AGENTS.md（20 分）

## 检查目标

根规则包含硬性不变量与安全红线，全部关键模块都有可执行的模块级 `AGENTS.md`，且规则与真实验证入口一致。

## 检查步骤

1. 核对根 `AGENTS.md`：
   - 硬性不变量编号清单（「违反即缺陷」），覆盖数据只读与临时目录隔离、零第三方依赖、UTF-8 无 BOM 参数文件、测试失败非 0 退出、无硬编码密钥、文档路径必须存在、禁止旧盘符、新增目录必须带 `AGENTS.md`、不删 `.codebuddy/`；
   - 目录地图包含 `docs/`、`tests/`、`review/`、`skills/`、`security/`、`tools/` 与下级规则索引；
   - 指向 `review/README.md` 的按需加载说明。
2. 核对模块级 `AGENTS.md` 覆盖：
   - `videotag/AGENTS.md`、`videotag/src/AGENTS.md`、`videotag/src/videotag/model/AGENTS.md`、`videotag/src/videotag/store/AGENTS.md`、`videotag/src/videotag/ui/AGENTS.md`、`videotag/dev/AGENTS.md`、`diag/AGENTS.md`；
   - `docs/AGENTS.md`、`tests/AGENTS.md`、`review/AGENTS.md`、`skills/AGENTS.md`、`security/AGENTS.md`、`tools/AGENTS.md`。
3. 检查每条规则可执行：包含「必须/禁止」、验证命令或证据路径；`VolumeUtil` 白名单、`Json` 深度限制、explorer 路径校验、dev 退出码修复已在对应模块规则中体现。
4. 运行自动检查：
   ```powershell
   python -m pytest tests/test_repo_docs.py -q
   ```
5. 抽查规则中的命令与路径真实存在（由 `tools/check_refs.py` 辅助校验）。

## 通过标准

- [ ] 根 `AGENTS.md` 含编号硬性不变量与安全红线
- [ ] 14 份 `AGENTS.md` 全部存在且非空壳
- [ ] 模块规则与实际代码修复一致（VolumeUtil/Json/explorer/退出码）
- [ ] 文档覆盖测试通过

## 证据

- 根 `AGENTS.md` 与 13 份模块级 `AGENTS.md`
- `python -m pytest tests/test_repo_docs.py -q` 输出
