新版 0.8.0 见仓库根目录 CHANGELOG.md。

# 0.6.2 · 2026-12-27

- 沿用 0.6.1 包名与签名。应用名 APK Forge，黑底白箱自适应图标，新增 YOET 出品署名。
- 首次确认风险，提供可回看的离线公告。保留独立的 SDK 条款与构建信任确认。
- 支持按文件、按类别和全部清理本地历史。翻页、胶囊与按钮增加回弹反馈。
- Same package and signing certificate as 0.6.1. New icon and credit, first-run consent, offline release notes, selective cleanup and spring feedback.

# 0.6.1 · 2026-12-27

- 修复 AGP 8.5.2 拒绝 libaapt2.so 路径的问题。环境自检与构建共用 aapt2 启动入口，补充中英文错误提示。
- 改为四页横向切换，支持左右滑动和底栏操作。任务日志可回看，页面分别保留滚动位置。
- 旧版调试签名不可用，独立安装。验证范围见本版验收报告。
- AGP and environment checks now use the same aapt2 alias. Four independent horizontal pages replace the continuous feed. Separate install with a new debug certificate.

# 0.6.0 · 2026-12-27

- 缺失本地 JAR 时，可将配套 Java 源码编成 Gradle 库。补入显式引用但漏声明的库模块，检查本地 JAR 与基础 AAR。
- 预检显示工作副本差异、本地库哈希，离线失败提示缺失坐标。新增三个内置测试工程。
- 修正单模块工程离线解析已声明的 Android library 插件问题。独立包名 v6，调试证书变更。
- Compile explicit Java source fallbacks, restore missing includes, check basic local archives, report changes and diagnose offline cache misses. Separate install with a new debug certificate.

# 0.5.0 · 2026-12-27

- 一体式长页与可拖动的底部胶囊，滚动联动定位。主题和语言默认跟随系统，支持分别覆盖。
- 新增清单型 Android 工程、独立模块和部分缺 settings 多模块。保留 Gradle 执行、签名与源码哈希检查。
- Continuous workspace, draggable dock and automatic system appearance/language. Added manifest-based projects and standalone or sibling Android modules without settings.
- See docs/ACCEPTANCE-0.5.0.md for tested limits.

# 0.4.0 · 2026-12-27

- Android 四页导航、独立文档阅读、双语预检与工具缺失量、12 个原生入口检测。
- 桌面单层磨砂、滑动选中态、底部留白、跨启动保存偏好。
- 两端构建前复核 SHA-256，桌面增加签名检查结果，多模块离线适配 AGP 8.5.2 的官方同版本映射。
- Android uses separate tabs and bilingual preflight. Desktop adds a sliding glass dock and saved preferences. Both verify the tested archive hash and handle the offline 8.5.2 library marker.
- Linux 回归见 docs/ACCEPTANCE-0.4.0.md。Android 17 实机、Windows 本机仍待验收。

# 0.3.0 · 2026-12-27

- 统一黑白主题、胶囊交互与极简图标；桌面底栏新增静态磨砂及实色降级。
- 中文与英文界面、指南、法律与隐私说明、兼容矩阵。原始日志保持原语言。
- 导入预检、持久化报告、实际测试后再扩兼容。保留原构建引擎，不改变项目版本。
- Android ARM64 原生安装、构建与 16 KiB 内核尚未实机验收。

# 0.2.0 · 2026-12-27

- 将 Android 预览的手工编译替换为 Gradle 8.7 和 AGP 8.5.2，新增 ARM64 JDK、AAPT2 与受限多模块构建。
- 新增工具包校验、可取消前台服务、日志、结果保存、验签、测试工程和主机验收工具。
- Android 17 实机待验收。旧版可独立保留。
