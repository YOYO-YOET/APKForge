# APK Forge 0.6.0 · 2026-12-27

## 验收结论 / Scope
Linux x86_64，OpenJDK 21，Gradle 8.7，AGP 8.5.2，Kotlin 1.9.24，SDK 34，Build Tools 34.0.0。用手机端解析器、Gradle 引擎和验签代码在主机运行，配套 Linux 工具及预热缓存，全程离线。38 个不同场景，12 个生成签名 APK，26 个按预期报错或被拒绝。原始 ZIP 前后哈希一致。手机 JDK 17、Android 17 ARM64 的实际执行、安装、界面、首次联网和 SAF 导出尚未验证。
Linux host tests used the mobile planner and engine with Linux executables and an offline cache. 12 signed APKs and 26 expected failures. No Android device or emulator execution, first-run network or storage picker test.

## 复现和修复 / Reproduction
- before.log 中 PASS 表示 0.5.0 如预期拒绝五个样例。首次新版本测试 25 项，23 项符合预期。本地 JAR 和 AAR 样例只有一个应用模块，根脚本还声明 library 插件，之前按模块数启用的离线映射未生效。已改为按声明判断，仍使用同一版本 AGP 8.5.2。保留首次失败日志。
- retest.log 中 18 项均符合预期，其中 15 项是复测，另 3 项是新增的 Kotlin 调用 Java 库、ZIP 头部不一致及嵌套 AAR 越界路径。另有 10 项拒绝测试见 negative.log。未复测场景保留首次结果。各输入及产物 SHA-256 见 matrix.json，完整日志见 cases/。私有工程不随报告分发。
- Six dependency cases passed class definition and invocation checks via dexdump and v2 signature verification via apksigner. See dex-signature.log. The first two offline plugin resolution failures are retained. The last per-case result determines the count.

| 用例 / Case | 实测结果 / Evidence |
|---|---|
| source-jar, kotlin-source-jar | Java 或 Kotlin 应用引用缺失的 libs/core.jar，Gradle 从同名 Java 目录执行 :forgeAuto1:compileJava 和 :forgeAuto1:jar |
| source-project | core 无构建脚本，生成 java-library，执行 :core:compileJava 和 :core:jar |
| recover-include | Android 库漏写 include，在工作副本补入并构建 |
| local-jar, local-aar | 显式 files 引用的基础二进制库进入 DEX |
| java, kotlin, multi, rift, common, no-settings | 标准 Java、Kotlin、多模块、清单型工程、缓存的 Gson 2.10.1、无 settings 工程均生成签名 APK |
| bad-dependency | Gradle 离线缓存缺少指定坐标，保留错误，不替换版本。未验证远程仓库可用性 |
| 其余 / Others | 缺资源、不支持布局、恶意或超限输入等被拦截。详见矩阵 |

## 手机复验 / Device checklist
包名 com.yoet.apkforge.arm64.v6，versionCode 600，新调试证书。与 v4 分开安装，不能继承旧版工具、历史或项目调试密钥。安装包 v2 签名验证通过，zipalign -c 4 通过，94 个 ELF 通过静态对齐检查。无独立恶意代码沙箱，仅构建可信输入。
APK SHA-256 6c6bb3b157500e5899bd80691dac1d0709be7f56d7a936d6f22911710ed6204d

1. 保留旧版，在 OPPO K15 Pro 上安装 APK Forge 0.6。按需同意工具许可并完成环境自检。记录 Android API、ABI、页大小和实际传输。
2. 选「缺 JAR · 从 Java 源码编译」，核对预检显示 java-library，确认后构建，检查 compileJava 和 jar 日志。导出并安装样例，启动后应显示 Mobile + Core。旧版同包名样例若签名不同，避免覆盖或删除有数据的应用。
3. 试「缺 include · 接入库模块」。再试「缺 JAR 和源码」，最后一项必须在运行 Gradle 前停止。保存报告。首次联网成功后再试离线模式。
4. Install separately, run tool checks, build the missing-JAR and missing-include samples and verify Mobile + Core. The sample without the binary or sources must stop before Gradle. Export logs and repeat offline after warming the cache.
