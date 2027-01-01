> **审计版状态**　本分支只提供源码，尚未发布原签名安装包。请保留 0.9.2 共存版。下文 TEST 签名及验收记录属于此前的构建。当前结果见 [审计记录](AUDIT.md)。

# APK Forge 0.9.3 · YOET

在 Android ARM64 或 Windows x64 上导入源码、做兼容性检查、预览修复并用 Gradle 生成 APK 或 AAB。软件不会自动上传工程。Gradle 脚本可以访问本地文件和网络，仅授权可信代码。

## 从这里开始

- Android 9 及以上 ARM64 设备使用共存版。首次体验请在没有安装旧共存版的测试设备上安装 TEST 包。使用内置 Java 示例完成工具下载和首次构建，再导入自己的 ZIP。
- 已装 0.9.2 共存版时，请保留原应用。TEST 的证书不同，不能覆盖。持有原密钥者请按 [签名说明](RELEASE.md) 操作。
- Windows 10/11 x64 解压完整便携目录后打开 APKForge.exe，或运行安装程序。首次构建要准备相应的工具链和依赖。
- AI 默认关闭。规则修复优先查找同模块的原始资源。核对预览，确认后在副本中构建。无可靠来源时保留错误提示。

## 文档

[Android 使用说明](android/README.md) · [Windows 使用说明](windows/README.md) · [构建和测试](BUILD.md) · [测试边界](TEST-REPORT.md) · [更新记录](CHANGELOG.md)

## English

Build Android projects on ARM64 Android or Windows x64. Open the full desktop folder and run APKForge.exe. For Android, the TEST build uses a different certificate and cannot update the 0.9.2 Compat release. Keep your old installation. Use the offline signer only if you have its original keystore. See [release notes](RELEASE.md).

自有代码使用 MIT 许可。第三方组件见 [Android](android/THIRD_PARTY.md) 和 [Windows](windows/NOTICE.md)。
