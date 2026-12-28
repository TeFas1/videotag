# docs.md · 文档与规格规则

**生效范围**：`docs/`、根 `README.md`、`review/`、各目录 `AGENTS.md`、`videotag/*.md`。

## 必须

1. **必须使用编号需求**：功能需求 `FR-01..FR-15`、非功能需求 `NFR-01..NFR-08` 写在 `docs/需求分析.md`，每条包含实现模块、验收标准、验证方式。
2. **必须保持验收映射**：需求编号与测试/自检/截图证据一一对应，真实数字从命令输出复制。
3. **必须保证路径引用可解析**：文档中 Markdown 链接与行内代码路径必须指向真实存在的文件或目录。
   - 检查：`python tools/check_refs.py` 必须输出 `PASS`（errors=0）。
4. **必须保持目录结构与文档一致**：新增/删除目录或脚本时同步根 `README.md` 目录地图、`videotag/README.md` 与相应 `AGENTS.md`。
5. **必须使用 UTF-8 无 BOM 写 Markdown**，相对路径使用 `/` 分隔。
6. **必须区分历史与现状**：历史计划/日志需标注「历史留档」；`videotag/plan.md`、`videotag/test.md` 作为 round3 记录保留，不冒充最新规格。

## 禁止

- **禁止**在文档中引用不存在的文件（如未生成的截图或已删除的 `dev/ProbeWidth`）。
- **禁止**在文档、脚本或规则中引用迁移前的旧盘符路径。
- **禁止**在文档中写入未实际运行的测试数字、覆盖率或扫描结论。
- **禁止**把 `.codebuddy/` 标注为临时缓存或删除历史计划目录。

## 检查方式

```powershell
python tools/check_refs.py
python -m pytest tests/test_repo_docs.py -q
```

## 违反处理

悬空引用或旧盘符残留属于 P0 文档缺陷，修复到 `check_refs` 通过为止；虚假数字按评审违规处理并在报告更正。
