# APK Forge 0.8.0 · 2026-12-28

- Android 遇到复杂 Gradle 配置时自动识别原始工程，预检只读，确认可信后运行真实 Gradle。支持常见 Kotlin DSL、Compose、版本目录、嵌套模块和 buildSrc。保留原有受限模式，AI 不自动切换到脚本执行。
- 增加 Gradle 8.9、8.11.1、8.13、SDK 33、35、36 和 Build Tools 35.0.0 的固定版本下载、断点续传、校验和移除。保留 Gradle 8.7、SDK 34、Build Tools 34.0.0 和内置 JDK 17。按可用内存、CPU、存储调整资源，启用 Gradle 构建缓存。
- 增加单 Activity 散装源码整理，从模块备份找回明确匹配的字符串、颜色与尺寸。工作副本预览，不覆盖输入。
- 两端增加 Debug / Release 和 APK / AAB 选择。区分未签名与已验签。Android 支持在构建完成后使用单独的 PKCS12 签署未签名 Release APK。桌面支持已有项目签名。AAB 可另用 JDK 签名。
- 标准版和共存版分别保留 0.7.1 的包名、证书。Android 客户端仅 ARM64。没有新增系统权限，没有打包模型或 NDK。

已安装 APK Forge 0.7.1 请选择 arm64.apk，APK Forge Compat 0.7.1 请选择 Compat-arm64.apk。0.7.0 签名不同，不要为测试卸载旧版。Windows 解压后运行 Start.cmd。

仅信任你审查过的脚本，Gradle 可使用应用权限读写文件和联网。Linux 宿主机完成编译、签名、SDK 与工程回归，未在 Android 或 Windows 实机运行。C++ 为 Linux NDK 交叉编译，未提供手机 NDK。完整记录见 TEST-REPORT。
