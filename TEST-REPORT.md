# APK Forge 0.9.1 测试报告 · 2026-12-29

Linux x86_64 宿主机，基于 APK Forge 0.9.0 提交 6159ecc。使用 JDK 17、Gradle 8.7、AGP 8.5.2、Android SDK 34 与 Build Tools 34.0.0。以下是本次实测范围。

## 日志分析

内置 Java 样例五种故障变体用离线 Gradle 构建，另有一次在线查找不存在版本的日志。预期失败的六次构建均实际失败，表中记录 Java 与 Python 分析器对同一日志的结果，两端一致。正常对照构建成功，没有匹配错误规则。

| 输入 | 判断 | 工程位置 | 日志行 | 相同行出现次数 |
|---|---|---|---:|---:|
| syntax | 找不到代码中用到的名称 | MainActivity.java 第 8 行 | 30 | 1 |
| resource | 缺少 string/absent_title | AndroidManifest.xml 第 2 行 | 35 | 2 |
| script | 当前脚本不认识 missingOption | build.gradle 第 16 行 | 9 | 1 |
| manifest | 组件未明确声明 android:exported | AndroidManifest.xml 第 3 行 | 18 | 1 |
| dependency | 离线缓存中没有所需依赖 | 无明确行号 | 16 | 2 |
| warm | 仓库未找到指定版本 | 无明确行号 | 29 | 1 |

首次离线准备时本机缺少 AAPT2 缓存。已预热正常工程依赖，重新执行上述离线工程。Verification.zip 的 091 目录包含替换宿主路径后的日志、测试和包检查输出。源码内 BUILD.md 给出复核命令。

## 客户端

- 标准版和共存版均执行 :app:assembleDebug，使用原有测试证书重新签名。versionCode 901，最低 API 28。apksigner v3 验签通过，证书 SHA-256 与 0.9.0 对应包一致。各 95 个 ELF 通过静态检查。两个 APK 内的诊断规则与桌面端一致。
- Java 宿主机运行 CompatibilityTest、DisplayTest、EntryHistoryTest、RepairTest 和 DiagnosisTest。包含旧版拒绝 Gradle 语句第 11 行、长日志、重复报错、网络重试、分享内容和未知错误回归。使用 ImportZip 在宿主机实际解压、离线回编本版源码并校验产物。
- Windows x64 便携包在 Linux 解压后用主机 Python 跑完 34 项测试，全部通过。使用 Linux Chromium 和本地服务回放真实资源失败的诊断数据，核对中文、英文、源文件行号、剪贴板内容，以及取消后的页面。前端脚本通过 Node 语法检查。

| 产物 | SHA-256 |
|---|---|
| 标准版 com.yoet.apkforge.arm64.v61 | d305466f6ef9394423fe44e93d3954dd646617040a0a77285b3b2a4ae6606269 |
| 共存版 com.yoet.apkforge.arm64.v61.compat701 | e28c2c9645cdb588e58810c2819ec595925ba0d6c5b092a5d4a196a35c740c99 |
| Windows x64 ZIP | 98c2daf982a3da8df083709b17c765f26ef71046d0472d874cd155417782ee76 |

## 边界

未在 Android 真机或模拟器安装、升级或操作剪贴板，未在 Windows 原生系统启动或构建。未验证实际 4 KB / 16 KB 设备，不据此扩大架构支持声明。本轮未重复执行旧版所有工程矩阵或模型推理。诊断按已知特征排序，同级保留首个匹配。每行分析前 1600 个字符，桌面保存日志达到 32 MiB 后额外检查最近输出。无法覆盖所有插件、超长行或级联错误。完整日志及报告可能含代码片段和本机路径。
