# APK Forge 0.6.2 · YOET 出品
2026-12-27 · Android ARM64 · versionCode 602

## 安装包 / Package
名称 APK Forge。com.yoet.apkforge.arm64.v61，最低 API 28。与 0.6.1 的包名、调试签名证书一致，版本号 601 → 602，可按更新方式安装。保留设备数据取决于安装方式，请勿卸载或清除数据。0.6.0 仍为独立应用。
Same application ID and signing certificate as the supplied 0.6.1 build. Install over it. No real-device installation was performed.
- APK SHA-256  4f52c84cbf64fed8713350d6ebc40e8a6cf8c73f97291ac85bea5766567a0389
- Certificate SHA-256  29dcc0d3323a2b8dd1e5228b66e83170f4742267dd984cc1650938cc28e4f485
- APK Signature Scheme v2 verified. zipalign -c 4 passed. 94 ARM64 ELF files passed static checks.
- Android Lint · 0 errors, 10 warnings. 详情见 lint-results-debug.txt。有关 ChromeOS、可用空间、自定义控件、资源配置等提示仍保留。

## 实测 / Host tests
Linux x86_64，JDK 21，AGP 8.5.2，Gradle 8.7，SDK 34，已预热缓存，离线构建。JVM 测试覆盖首次使用、未同意时重启、公告状态、历史分类与排序、单删、批删、全部清理、清理前快照、越界和软链接、正在构建的目录、日志内存清理。测试在临时目录中创建文件，保留源码 ZIP、导出文件、调试密钥样本与缓存样本。中英文、主题及翻页逻辑和 AAPT2 入口也通过测试。完整结果见 unit.log。
Java, Kotlin, multi-module and Java source fallback builds produced signed APKs. Missing dependency, cancellation, prohibited script and plain ZIP matched expected outcomes. See cases/, cases.log and matrix.json. Checks exercised the host engine, file operations and state decisions, not Android UI gestures.

## 手机验收 / Device checklist
尚未连接 OPPO K15 Pro。实际安装、图标遮罩、交互动效、TalkBack、文件选择器和 ARM64 端完整构建仍需验证。
1. 用 0.6.1 创建一条记录，覆盖安装 0.6.2，检查应用名无版本、黑底白箱、开发者和原历史记录。
2. 首次打开不勾选时无法继续，查看法律全文，退出重开仍应要求确认。确认后查看图文公告并进入工作台。重开不重复提示，铃铛可回看。
3. 测试中英文及日夜模式。左右翻页，检查公告、历史与设置，关闭系统动画再试。
4. 导出一份示例 APK，单删它的日志，检查 APK 和报告仍在。仅清理报告后再清空全部。确认导出副本、工具缓存仍在。重新构建 Java 样例。
Update over 0.6.1, verify consent and release notes, revisit via the bell, test both locales and themes, export a sample and test individual, category and full cleanup. Verify the external export remains and rebuild a sample on device.
