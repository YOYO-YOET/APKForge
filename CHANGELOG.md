# APK Forge 0.9.0 · 2026-12-29

- Android 新增智能、快速、完整三种模式。快速模式仅接收可识别声明。智能模式遇到复杂配置会提示授权，完整模式预检原始 Gradle 工程。启用 AI 时不回退执行原始脚本。
- 手机环境管理中心可逐项下载、校验、删除。Gradle 发行包从 4 个扩到 15 个，SDK 30–36，Build Tools 30.0.3、33.0.1、34.0.0、35.0.0、36.0.0。自动选择新旧 Gradle 启动入口。手机仍使用 JDK 17。
- 两端可填写渠道名、识别常见 projectDir 字面量映射、打包单入口离线网页、导入旧式单清单及 libs 下的 JAR、AAR 和预编译库。模板按 index.html 内容生成包名，无联网权限，请仅打包公开网页资源。
- Windows 增加 JDK 11、17、21 的识别与按需安装选项，识别指定版本的 NDK 和 CMake，支持工具下载续传。没有 Wrapper 时根据已识别的 AGP 选择 Gradle。允许预检已有 Android 导出目录，不会安装第三方框架。
- 标准版 arm64.apk 和共存版 Compat-arm64.apk 分别沿用 0.7.1、0.8.0 对应包名和测试证书。0.7.0 签名不同，请保留原安装和数据。Windows 解压后运行 Start.cmd。

仅在审查过的工程上授权运行脚本。离线选项不能隔离脚本。Linux 宿主机完成编译、验签和样例回归。未实测 Android 设备或原生 Windows。手机未提供 NDK。Flutter、React Native、Unity、Cordova、Capacitor、Godot 仍需自行准备框架依赖和 Gradle 工程，未验证完整框架构建。详见 TEST-REPORT。
