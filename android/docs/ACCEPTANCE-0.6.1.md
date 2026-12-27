# APK Forge 0.6.1 · 2026-12-27

## 故障复现 / Reproduction

用户提供的 0.6.0 手机日志在 Aapt2FromMaven.kt 第 102 行终止。检查缓存的 AGP 8.5.2 类可见，插件先按 FN_AAPT2 检查自定义路径后缀，再取父目录。在 Linux x86_64 上复制 SDK Build Tools 34.0.0 中的 aapt2，命名为 libaapt2.so。旧版自检能读取版本，但同一个 Java ZIP 在配置阶段触发同一错误。原始失败见 old-build.log。

修复后仍由系统安装原生可执行文件。Engine 在应用私有目录生成名称为 aapt2 的链接，校验目标和执行权限，自检及 Gradle 共享入口。应用安装路径改变时自动重建链接。文件冲突会停止，不覆盖普通文件。导入的工程和工具版本不变。
The old version passed the binary version check but failed the AGP filename check. The private alias now points to the installed binary. Tests cover stale links, missing targets, name collisions and rejection of symlinked parents.

## 实测 / Tested

Linux x86_64，JDK 21，Gradle 8.7，AGP 8.5.2，Kotlin 1.9.24，SDK 34，离线预热缓存。手机引擎的路径处理逻辑与主机共用，主机可执行文件为 Linux 版。9 个场景均符合预期。原 ZIP 前后 SHA-256 一致。详细信息见 matrix.json、validation.log 和 cases/。
The five positive tests each started the AAPT2 daemon through the alias, completed assembleDebug and passed signature verification. Four negative or cancellation tests produced no APK. No Android device or emulator test was performed.

| 场景 / Case | 结果 / Result |
|---|---|
| java | Signed APK · v2 |
| kotlin | Signed APK · v2 |
| multi | Signed APK · v2 |
| rift | Signed APK · v2 |
| source-jar | Signed APK · v2 |
| bad-dependency | PASS bad-dependency 29s IOException · 依赖或插件解析失败。检查版本、仓库网络和离线缓存 · 1 |
| cancel | PASS cancel 1s 已取消 |
| injection | PASS injection 0s IOException · 拒绝未知 Gradle 语句 · :app / build.gradle 第 16 行，未执行脚本 |
| plain | PASS plain 0s IOException · 缺少 Android 清单和 Gradle 工程，请检查是否选中了正确的 ZIP |

## 代码审查 / Review

- Android Lint 首轮 5 个错误，9 个警告。统一布局方向常量，移除重复原生库解压声明并检查 APK，增加备份与设备迁移排除规则。复检结果为 0 errors, 9 warnings。剩余警告逐项见 lint-results-debug.txt。
- 横滑只在水平距离达到阈值且明显大于垂直距离时启动。四页独立保留滚动位置。底栏可点按、拖动，设置内的语言与主题选择条独立接收拖动。启动任务和点按构建通知转到任务页。查看上方日志时停止强制滚底。
- JVM tests cover the direction and distance rules, flicks, page bounds, theme, locale, bilingual reports and launcher inventory. Device rendering, TalkBack, touch dispatch and animation smoothness remain unverified.
- Android 应用采用新调试签名及包名 com.yoet.apkforge.arm64.v61，versionCode 601。0.6.0 私钥在当前环境不可用。保留旧版，工具缓存和生成 APK 的调试密钥不共享。94 个 ARM64 ELF 文件通过静态对齐检查。仅构建信任的项目，未提供独立恶意脚本沙箱。

APK SHA-256  6dafdea84f356a55dcc41376523d1bd24a2488ce21f033d5b961c3b0306d3ebc

Certificate SHA-256  29dcc0d3323a2b8dd1e5228b66e83170f4742267dd984cc1650938cc28e4f485

## OPPO K15 Pro 实机验收 / On-device checks

1. 保留旧应用，打开 0.6.1。在环境页准备工具，等待自检。检查日志中 AAPT2 路径以 aapt2-entry/aapt2 结尾。
2. 使用内置 Java 工程，等待预检后点准备并构建。确认日志越过原来的插件初始化阶段，能执行 processDebugResources、assembleDebug、验签并导出。再导入原先出错的 ZIP。
3. 左右翻四页，拖动底栏和主题、语言选择条。查看长报告、通知跳转、取消、重新构建和历史导出。检查保留页内位置以及切换页面不终止构建。
4. On Android 17 ARM64 verify installation, first-run downloads, JDK 17, AAPT2, SAF export and actual swipes. Retest the original archive. Preserve the first failing task and full log if a new issue occurs.
