# APK Forge 0.8.0 · 2026-12-28

## 宿主机实测

Linux x86_64，JDK 17、Gradle 8.7、AGP 8.5.2、Build Tools 34.0.0，默认 SDK 34。依赖先由本地转发缓存从 Google Maven 和 Maven Central 获取，回归使用离线缓存。测试调用移动端的 Fileset、Plan.auto、Engine 和产物检查器，修复用例调用 Repair。原 ZIP 校验前后一致。表内数字为 Gradle 任务总量，包含缓存复用，并非独立测试数。详见 verification/matrix.txt。

| 输入或目标 | 任务数 | 结果 |
|---|---:|---|
| Java / Groovy | 32 | 通过，APK 已验签 |
| Kotlin / Kotlin DSL | 34 | 通过，APK 已验签 |
| Compose Runtime 1.6.8，编译器 1.5.14 | 34 | 通过，APK 已验签 |
| 多模块 mobile + core | 49 | 通过，APK 已验签 |
| buildSrc 自定义 Java 插件，版本 2.8.0 | 35 | 通过，APK 已验签 |
| Version Catalog，版本 1.2.71 | 32 | 通过，APK 已验签 |
| 从工程备份恢复缺失字符串 | 32 | 通过，APK 已验签 |
| 单独 MainActivity.java，规则补齐工程 | 32 | 通过，APK 已验签 |
| compileSdk 33 | 32 | 通过，APK 已验签 |
| compileSdk 35 | 32 | 通过，APK 已验签 |
| compileSdk 36 | 32 | 通过，APK 已验签 |
| NDK r26b + CMake 3.22.1，JNI 两个 ABI | 38 | 通过，APK 已验签 |
| Debug AAB | 35 | 结构通过，未签名 |
| Release AAB | 40 | 结构通过，未签名 |
| Release APK，另行使用测试密钥签名 | 42 | 结构通过，未签名 |
| 0.7.1 原始完整源码 ZIP | 46 | 通过，APK 已验签 |

- Compose 样例编译真实 @Composable 函数和 remember，未在设备渲染。API 35/36 项目保留 AGP 8.5.2 超出官方测试范围的警告。API 级别指编译平台。
- 缺失字符串恢复后 aapt 读到 Recovered Label。无备份时不会捏造原文。散装源码样例生成清单、模块和 settings。未重新运行 GGUF 推理。
- 原生工程使用 Linux NDK 交叉编译 arm64-v8a、x86_64 两种 JNI 库，LOAD 段对齐 0x4000。移动端未提供 ARM64 NDK 主机工具，不能推导出手机上可直接编译 C++。
- Debug AAB 首跑被误判为签名损坏。jarsigner 确认它没有签名。修正后重跑，按未签名导出。一次性测试证书签署 Release APK，apksigner 验证通过。另用 JDK 签 AAB，通过共享 Java 验证器，改动 BundleConfig.pb 后被拒绝。覆盖结构和 JAR 签名，不代表已获应用商店认可。
- 7 个额外工具归档经实际下载、固定哈希校验和离线导入。Gradle 8.9、8.11.1、8.13 均运行 --version。未逐一跑完整 AGP 组合。JVM 参数通过高低两组输入测试，未测设备峰值。
- Java 回归输出 48 条 PASS，桌面端 Python 25 项通过。桌面 Gradle 适配器在 Linux 完成真实 Debug APK 和 AAB 构建与检查。Windows x64 便携包复用已校验的嵌入式 Python 和原生组件，更新程序与 Java 桥。未在 Windows 原生运行。
- 两个 Android 客户端版本号 800，最低 API 28，目标 API 34。标准版 46 个任务执行，共存版 12 个执行、34 个最新。apksigner v3、zipalign -c 4 和每包 95 个 ELF 的 16 KiB 静态对齐检查通过。证书与 0.7.1 相同，SHA-256 acd38a6cd1d627d3bffb2491ad66f4a57ece58096dc20ef0408239125879340e。GitHub Actions 对宿主机产物重组、验签、校验和发布。
- 未连接 Android 实机或模拟器。未验证 4 KiB / 16 KiB 内核运行、覆盖安装、手机端工具启动、签名交互、SAF、联网或低内存表现。安装包仅提供 ARM64。
