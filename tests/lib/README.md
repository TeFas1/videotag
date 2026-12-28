# tests/lib · 测试期第三方 jar 清单

以下 jar 仅用于开发/评审阶段的单元测试与覆盖率采集，**不进入产品运行时**（产品仍为零第三方依赖）。

| 文件 | 版本 | 用途 | 许可证 | 下载地址 | SHA-256 |
| --- | --- | --- | --- | --- | --- |
| `junit-platform-console-standalone-1.10.2.jar` | 1.10.2 | JUnit 5 测试运行器（含 Jupiter API） | Eclipse Public License 2.0 | https://repo1.maven.org/maven2/org/junit/platform/junit-platform-console-standalone/1.10.2/junit-platform-console-standalone-1.10.2.jar | `A1DE557821293CE903C213C694165FFF532CF92081BAC4238B9E05B35F04F43F` |
| `org.jacoco.agent-0.8.12-runtime.jar` | 0.8.12 | JaCoCo Java Agent（采集行/分支覆盖） | Eclipse Public License 2.0 | https://repo1.maven.org/maven2/org/jacoco/org.jacoco.agent/0.8.12/org.jacoco.agent-0.8.12-runtime.jar | `115E8E6E6593CA3A9892DFEF695DF4D487C706E59E71E64DC0AB95716EE02622` |
| `org.jacoco.cli-0.8.12-nodeps.jar` | 0.8.12 | JaCoCo 命令行（由 exec 生成 HTML/XML/CSV 报告） | Eclipse Public License 2.0 | https://repo1.maven.org/maven2/org/jacoco/org.jacoco.cli/0.8.12/org.jacoco.cli-0.8.12-nodeps.jar | `594C01125B84864A7FC5A9EFAB19B71B7DE36B27346863F6D7CD0CD45400CEB0` |

复现校验（PowerShell）：

```powershell
Get-FileHash tests\lib\*.jar -Algorithm SHA256 | Format-Table -AutoSize
```
