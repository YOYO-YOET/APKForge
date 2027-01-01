# 0.9.3

改用 Qt 原生窗口和 x64 GUI 启动器。增加多项目拖入、串行任务、日志、环境检查和修复预览。支持 AGP 8.7.3 选择 Gradle 8.9，改进版本目录、工具链检测及离线缓存。

新版 0.8.0 见仓库根目录 CHANGELOG.md。

# 0.7.1

修复 android.R 资源误报，更新扫描桥。

# 0.7.0

新增本地可选补齐、缺失文件预览与副本重放、蓝色操作区和缓存清理。修复英文 JDK 错误提示。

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

# 更新日志

## 0.1.0 · 2026-12-26

- 首个本地 MVP，提供中文工作台、构建历史、下载与报告。
- 加入 ZIP、TAR、TAR.GZ 和文件夹导入，以及多层目录、Java、Kotlin、多模块和常见版本目录识别。
- 加入工具探测、按需下载、Gradle 依赖图预检、构建与取消、错误分类、APK 解析和签名检查。
- 加入 Windows 便携打包脚本、实验性 Windows Sandbox 启动器和自动化测试。
- 修复依赖错误被正常 JDK 版本日志遮蔽的问题。
