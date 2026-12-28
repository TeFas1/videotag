# 问题清单模板（Issue List）

评审日期：YYYY-MM-DD
关联报告：`review/reports/` 下对应日期的评审报告

| ID | 级别 | 维度 | 位置 | 问题描述 | 复现/证据命令 | 修复方案 | 状态 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| ISS-01 | P0 | 安全扫描 | `videotag/src/videotag/store/VolumeUtil.java` | 示例：未校验卷根即启动 `cmd /c vol` | `python tools/security_scan.py` | 增加卷根正则白名单并补 JUnit | 已修复 |
| ISS-02 | P1 | 规格文档 | `docs/需求分析.md` | 示例：缺少验收标准列 | `python tools/check_refs.py` | 补 FR/NFR 验收与验证方式 | 已修复 |
| ISS-03 | P2 | 代码测试 | `tests/README.md` | 示例：未说明图形自检依赖桌面 | 人工阅读 | 补充环境说明 | 待处理 |

## 填写约定

- 级别按 `review/README.md`：P0 阻塞、P1 显著缺陷、P2 改进项；
- 状态取值：`待处理` / `修复中` / `已修复（附复测证据）` / `接受风险（附理由）`；
- 每条 P0 修复后必须写明复测命令与退出码；
- 不得删除已关闭的问题行，保留历史便于审计。
