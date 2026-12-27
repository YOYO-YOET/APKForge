# APK Forge Android 0.5.0 • 2026-12-27

## 结论 / Scope
Linux x86_64，JDK 21，Gradle 8.7，AGP 8.5.2，Kotlin 1.9.24，SDK/Build Tools 34。本次使用手机端相同 Plan、Layouts、Engine、Fileset、apksig 代码，配合主机 JDK、AAPT2 和已预热的离线缓存。预期失败和拒绝也计入通过场景。尚未验证 Android 17 ARM64 真机、首次联网、拖动流畅度、系统语言切换与 SAF 导出。
The Linux host ran the mobile build engine with Linux tools and a warm offline cache. No Android hardware or emulator UI was used. Signature and 16 KiB ELF inspection are static checks only.

## 原始故障 / Reproduction
TheRift-v0.6.1-Source.zip 有 115 项，9,259,557 字节，展开 11,454,240 字节。与用户日志完全匹配，无法仅凭日志确认哈希。0.4.0 在检测根工程时拒绝。before.log 的 PASS 指旧版按预期拒绝。0.5.0 识别 game/AndroidManifest.xml、java、res、assets，创建受限 Gradle 工作副本，未运行 build.sh、build-arm64.sh 或 C++ 程序。原 ZIP 比对一致。所有 35 个 assets 文件与 APK 内容逐字节相同。APK 元数据及签名已校验，未启动游戏。
The earlier parser rejected this matching archive. The new adapter built a signed Debug APK via Gradle. It retains cn.mukui.rift.voyage, version 0.6.1 (61), minSdk 26, targetSdk 36 and the launcher. Compile SDK remains 34. Dependencies requiring newer APIs may fail. The game's debugging certificate may not match an installed game. Preserve existing saves.
Input SHA-256 4a1d454a85fd9f6d3eabaa564c977252a81c1b8d7dcba925dd286303b8608b7f
Game APK SHA-256 12c2dd3ee1ac313801e083e1d4bd2d1ba92c07367c1cc66b32c95da7e2751465

## 迭代 / Test matrix
首次 28 项中 27 项达到预期。无脚本 Kotlin 模板中 Java 与 Kotlin 目标不一致，修复为在新模板中显式设定 JVM 1.8。未修改用户的 Gradle 声明。重新执行 13 项，包括全部新增布局及安全负例，均符合预期。其余 15 项保留首次结果。详见 matrix.json 与各场景日志。
Of 28 distinct cases, 27 matched expectations on the first run. The generated Kotlin template used the wrong JVM target. After aligning it to Java 8, all 13 targeted reruns passed. The other 15 cases were not rerun. 11 cases produced signed APKs. 17 covered errors, rejection or cancellation.
- 新增正例 / New successes: rift, classic, bare-kotlin, only-module, solo-kotlin, no-settings.
- 其他正例 / Existing successes: java, kotlin, multi, legacy, common.
- 未进入构建的新增反例 / Blocked: unsafe-xml, ambiguous, flat-key, malformed, unsafe-build, web-only.
- 其他负例 / Expected negatives: plain, invalid, flutter, injection, slip, duplicate, bomb, bad-sdk, cancel, bad-dependency, broken-java.

## 安装包 / App
com.yoet.apkforge.arm64.v4, versionCode 500, Android ARM64, debug certificate shared with the supplied 0.4.0, v2 verified, 94 ELF files statically aligned. APK SHA-256 a75a257214bbc0abb1153f95ab5538268eab066a7bd9468ac4276a1c11e74894
新界面首次进入时将两项显示偏好重置为系统，支持独立手动设置。JVM 测试覆盖系统日夜模式、中英文和其他语言回退、选中胶囊的边界计算。实际系统设置、手势、语音辅助与动画仍须真机验证。
On device, update without uninstalling 0.4.0. Check automatic theme and language, independent overrides, scroll and drag, then import a trusted sample, authorize the build, export the verified APK and retain logs. Test Android 17 process execution and storage access. Do not extend compatibility claims without evidence.
