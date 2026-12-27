# APK Forge ARM64 0.2.0 验收记录

2026-12-27，北京时间。结论为可安装格式的工程测试包，尚未通过目标手机端到端验收。没有连接手机或运行完整 Android 系统。以下测试使用生成的公开示例，不涉及用户私有源码。

## 交付应用

- APKForge-0.2.0-arm64.apk，60,914,205 字节，包名 com.yoet.apkforge.arm64，minSdk 28，targetSdk 34，arm64-v8a，版本码 200。调试证书，非商店发行签名。
- SHA-256 为 99005a6d9c79ebee599fa8e07838a01133aed5a2f9aa7e42a1169f6fedb98996。
- Linux JDK 21、Gradle 8.7、AGP 8.5.2。首次离线缺 lint-gradle 31.5.2，联网取得匹配版本后重建。最终应用 assembleDebug 与 lintVital 成功。apksigner 验证 v2 通过，aapt 能读包信息，zipalign 35 的 -c -P 16 4 通过。APK 与内层运行时共 94 个 AArch64 ELF 的 PT_LOAD 全部满足 16 KiB 静态对齐。没有动态验证 4 KiB 或 16 KiB Android 17 内核。

## Linux x86_64 上的共享引擎

在隔离工作目录执行 tests/host.sh，使用同一套解压、声明过滤、准备、任务调度、输出判定与 apksig 代码，宿主 JDK 21、x86_64 AAPT2，依赖离线缓存。二轮 16 项均符合预期。记录见 host/acceptance.log。该轮之后在应用上增加了在线字节显示和 Android 专用一次性 JVM 参数，主机用例没有跑过手机 UI 和这些手机专用参数。

| 测试 | 结果 |
| --- | --- |
| Java、Kotlin DSL、多模块 mobile + core | 实际产出并验签，分别 19、32、36 秒 |
| Gson 2.10.1、旧预览示例 | 实际调用依赖或补齐根配置后构建通过，16、15 秒 |
| 不存在的依赖、Java 语法错误 | Gradle 返回失败并保留具体坐标或行号 |
| 普通源码、无效 settings、Flutter、错误 SDK 版本 | 构建前拒绝 |
| 未知脚本、路径穿越、大小写重复、压缩炸弹 | 拒绝 |
| 取消 | 约 1 秒停止，未报告成功 |

初始多模块离线缓存少 com.android.library 插件标记，联网预热原版本后复跑通过。工具包使用真实官方 ZIP 本地导入并校验，非手机联网实测。另用真实 Maven Central 请求验证 transfers.gradle，解析 6 个文件并记录字节事件。完整日志中的工作目录用统一变量替换。fixtures/ 为样本。校验数据见 SHA256SUMS 和各 .verify.txt。

## Linux 上的 ARM64 用户态模拟

QEMU AArch64、Android 15 Bionic 系统库、ARM64 OpenJDK 17.0.21.1、ARM64 AAPT2、Gradle 8.7，Linux 文件系统和内核。用主机脚本将子进程转交 QEMU，Gradle 依赖缓存已经预热。没有 Android 安装器、ART UI、SAF、SELinux 或 ColorOS 后台管理。测试用桥接脚本未打入 APK。

- Java 一次性 Gradle JVM 完成 32 个任务，10 分 42 秒，进程正常返回。arm1.log 与 java-single-use.apk。
- Java 进程内模式完成 32 个任务，8 分 35 秒。多模块补缓存后完成 49 个任务，7 分 42 秒。两者生成的文件均通过独立验签。进程内模式存在退出挂起，不能记为端到端通过。见 arm2.log、multi-retry.log。两个 Java APK 哈希相同。
- 对挂起取线程栈，Gradle 在等待文件锁 UDP 监听器关闭，独立复现见 udp.log 与 probe.log。交付版在手机用 --no-daemon 配合独立的一次性工作 JVM，监控进程负责终止同组子进程。仅 Java 的一次性路径在模拟环境有正常退出记录。最终参数组合及多模块退出仍需真机复核。应用坚持零退出码后再验签。
- Kotlin DSL 在 ARM64 模拟环境仅记录到项目配置阶段，arm-kotlin.log 是过程快照，未计通过。缺失依赖、无效工程和取消等结果来自 Linux 主机，不能代替 ARM64。

## OPPO K15 Pro 实机验收

1. 安装上述 APK。启动「准备并自检」。保存日志，核对 Android API、页大小、JDK 和 AAPT2 版本、Gradle 启动及三个工具包 SHA-256。首次允许联网，确保 Google Maven、Maven Central 和 Gradle 仓库可访问。
2. 依次执行内置 Java、Kotlin、多模块，等待退出码 0 与「已验签」，导出到本地下载目录，安装并启动每个测试 APK。核对包名和显示内容。断网再试已缓存工程。
3. 运行内置缺失依赖和普通源码、导入 fixtures 中的异常包。应明确失败，无可导出的新 APK。中途取消后再构建，检查历史日志、旧产物和原 ZIP 哈希。
4. 分别在真实 4 KiB 与 16 KiB Android 环境复核。若出现权限拒绝、JVM 链接失败、进程退出挂起或导出异常，保留完整脱敏日志。上述步骤目前均待验证。
