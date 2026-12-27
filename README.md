# APK Forge

YOET 出品 · 在 Android ARM64 或 Windows x64 上检查源码、构建 Android APK、核验签名。

[下载 0.7.0 预览版](https://github.com/YOYO-YOET/APKForge/releases/tag/v0.7.0) · [Android](android/README.md) · [Windows](windows/README.md) · [测试范围](TEST-REPORT.md) · [更新日志](CHANGELOG.md)

## 开始

- Android 9 及以上的 ARM64 设备使用 arm64.apk。包名沿用 com.yoet.apkforge.arm64.v61，预览签名不同，不能直接覆盖 0.6.2。请优先在另一台设备试用。卸载会清除应用私有数据和本机生成的签名密钥。
- Windows x64 请完整解压 Windows-x64.zip，再双击 Start.cmd。内置 Python，界面使用本机浏览器。修复预检依赖 JDK 11+，建议 17。请勿对外分享本机服务会话链接。
- 需要修改代码请下载 Source.zip。它包含两端源码、预编译运行文件和 llama.cpp 源码归档。OpenJDK 对应源码独立提供。安装包和源码均不内置模型。

## 可选补齐

Android 在任务页打开「AI 补齐资源文件」，管理模型后重新测试。内置样例最后一项只有 Activity 核心代码，缺少清单、构建脚本和字符串。Windows 在导入卡片选择补齐方式。两端默认关闭，先在独立副本中扫描，只新增文件，检查差异后再授权构建。无模型时可使用规则模式。官方模型启用后在设备本地推理，无需 API 密钥。下载服务能看到模型请求和依赖坐标。

| 模型 | 文件大小 | SHA-256 |
| --- | ---: | --- |
| Qwen2.5-Coder 0.5B Instruct Q4_K_M | 491400064 B | 1d9614638d18024d0fbb36575a15f1302a3adf044df10345688ec4f6e1c4ff32 |
| Qwen2.5-Coder 1.5B Instruct Q4_K_M | 1117320768 B | cc324af070c2ecbfd324a30884d2f951a7ff756aba85cb811a6ec436933bb046 |

**安全范围**　Android 推理使用隔离进程。Windows 推理在当前用户下运行。生成器从固定模板选择 Gradle 配置与 Manifest，不执行模型生成的脚本。模型仅补短文本、尺寸、颜色和受限的 Java 数值函数或接口。依赖优先使用声明的坐标或真实库，发现同名库需人工核对哈希与授权。仅使用可信工程，特别是桌面端 Gradle 脚本具有当前用户权限。建议先审查脚本和测试代码。原始素材、业务逻辑与复杂布局无法保证恢复。

## 构建与许可证

从 Git 克隆时先执行 python3 distribution/assemble.py 还原分卷。直接下载发布的 Source.zip 可跳过此步。Android 使用 JDK 17、SDK 34、Gradle 8.7、AGP 8.5.2，在 android 目录运行 ./gradlew :app:assembleDebug。Windows 在 windows 目录运行 python package_release.py。原生构建和桥接说明见 [BUILD.md](BUILD.md)。

本项目自有代码遵循 MIT。第三方授权和对应源码见 [Android 第三方说明](android/THIRD_PARTY.md)、[桌面组件](windows/native/NOTICE.md) 和发行附件。Qwen 模型许可为 Apache 2.0。自定义模型应单独核对来源和许可。

## English

Local Android APK builder for ARM64 Android and Windows x64. Repair is optional and off by default. Review proposed additions in a disposable copy before trusting a build. The preview certificate differs from 0.6.2. Do not uninstall an older installation without considering data and key loss. See the release notes and test evidence for limitations.
