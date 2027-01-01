# APK Forge 0.9.4 · Android 共存版热修复报告

日期：2027-01-02

## 故障定位
用户日志：Android API 37、arm64-v8a、4096 字节页。Gradle 8.7 下载、SHA-256 校验与 274 项解压成功，随后 Setup.install 第 185 行抛出 Invalid tool path。
旧版将绝对路径与规范路径直接比较。Android 的应用目录存在系统级路径别名时，该检查会把正常路径误判为异常。在 Linux JVM 用等价目录别名复现旧判断的失败；未直接读取用户手机实际目录。

## 修复
- 统一以应用受信根目录及相对路径验证工具安装、缓存、删除、运行时、构建产物与资源修复的路径。允许根目录祖先的系统级路径别名；仍拒绝越界、目录遍历、根目录自身符号链接与根内链接（含悬空链接）。
- 安装失败保留已校验的完整下载缓存，重试前再次校验；符合完整性要求时离线复用。
- 增加中英双语路径错误诊断和 PathAliasTest 回归测试。
- 共享 Java 桌面分析桥已重编译，未重新发行 Windows 安装程序。

## 本次验证
| 检查 | 结果 |
|---|---|
| Linux JVM Android 逻辑回归 | 197 条 PASS 输出（包含重复断言和追加测试，不等于 197 个独立用例） |
| 官方 Gradle 8.7 实际归档 | 安装、离线复用通过；SHA-256 与手机日志一致：544c35d6bd849ae8a5ed0bcea39ba677dc40f49df7d1835561582da2009b961d |
| SDK Platform 35、Build Tools 34.0.0 实际归档 | 安装与离线复用通过 |
| 安装失败后的缓存保存、重复使用及外部文件保护 | 通过 |
| Windows 逻辑测试 | Linux 主机 35 项通过 |
| AGP 8.7.3 / Gradle 8.9 / JDK 21 / compileSdk 35 | assembleRelease、lintVitalRelease 成功；使用外部初始化脚本映射同版本官方 AGP 模块 |
| APK CRC、zipalign、ELF 静态检查 | 通过；95 个 AArch64 ELF 的 16 KiB 段对齐通过 |
| APK v3 验签、包名与版本复验 | 通过；证书与已归档 0.9.3 正式共存版完全一致 |
| OPPO Android 17 真机覆盖安装及本地 Gradle 构建 | 尚未实测 |

## Android 发行信息
- 文件：APKForge-0.9.4-Compat-arm64.apk
- 字节数：62162246（59.28 MiB）
- 包名：com.yoet.apkforge.arm64.v61.compat701
- versionCode：904，versionName：0.9.4；minSdk 28，targetSdk 34；arm64-v8a。
- SHA-256：5db926a5611249c09436a6472c2315097d371f0cfbec1fdfaf63328f96c03146
- 签名证书 SHA-256：9beec42255690d427406281f679b6f6ed8d2f4f2d850f137d19ba7d09af898ad
- 同一 0.9.3 新发行证书，支持覆盖升级该签名的 0.9.3；不同于 0.9.2 的历史证书、亦不同于 TEST 证书，不支持直接覆盖这两类旧安装。
- 密钥仍在既有私密归档中，不包含在源码或 APK 交付附件中。建议用户另行安全备份。GitHub 未改动。

## 使用说明及边界
直接安装更新，不要卸载当前同证书 0.9.3 或清除存储。重跑环境自检；旧版若已删除之前的下载，须重新下载一次。路径校验不等于隔离不可信 Gradle 脚本；请仅构建已审核的源码。尚未验证在真实 Android ARM64 设备运行 Gradle 或 16 KiB 页运行时加载，实际表现以手机复测为准。
