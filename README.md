# APK Forge

0.9.2 · 构建失败后，在任务结果查看「哪里出了问题」。先按建议核对标出的文件和行号。日志行号指完整 build.log，和源码行号不同。点「复制脱敏诊断」只复制通用说明和数字。原始日志和完整报告可能含路径、源码和账号信息，分享前请检查。分析在本机运行，不需要模型。

0.9.2 · 在任务页选择智能、快速或完整模式。智能模式会为复杂工程申请运行原始 Gradle 脚本的授权。快速模式仅解析声明，完整模式直接预检原始脚本。AI 和原始脚本不能同时使用。多渠道项目填入 free 或 freeChina 等渠道名，再重新测试。ABI 拆分产生多个文件时手机端请单独构建一个目标。

环境管理中心可单独安装、移除工具。手机固定 JDK 17，支持按需获取 15 个 Gradle 发行包、SDK 30–36 和五个 Build Tools 版本。目录列出可下载的版本，手机运行情况仍需实测。原始脚本能访问应用私有数据与网络。离线选项仅约束依赖解析和工具下载。只运行自己审查过的工程。

导入静态网页 ZIP 时只保留一个 index.html 和同目录下的公开资源。模板启用 JavaScript，不申请联网权限，仅包含常见网页文件。不要放入密钥、内部 JSON 或其他私有数据。生成的包名取决于入口文件内容，修改入口会改变包名。网站后台、Node 构建和原生插件需另行准备。旧式单清单工程可使用 libs 下直接存放的 JAR、AAR 和按 ABI 分类的预编译库。

Windows 可使用现成的 Android Gradle 导出目录。Flutter 需要本地 FLUTTER_ROOT。React Native、Cordova、Capacitor、Unity、Godot 等请先用对应工具导出并备好依赖。不会自动安装框架或执行 npm 安装。


YOET 出品 · APK Forge 让你在 Android 9 及以上的 ARM64 手机上，或在 Windows x64 电脑上，从检查源码到构建 APK、核验签名，完成一次打包。

如果项目缺少清单、构建脚本或字符串资源，可以先在独立副本中用规则或本地模型补齐文件，查看新增内容后再决定是否构建。安装包不含模型，使用规则模式无需下载模型。

[下载 0.9.2](https://github.com/YOYO-YOET/APKForge/releases/tag/v0.9.2) · [Android](android/README.md) · [Windows](windows/README.md) · [测试范围](TEST-REPORT.md) · [更新日志](CHANGELOG.md)

## 开始

- Android 9 及以上的 ARM64 设备使用 arm64.apk。包名沿用 com.yoet.apkforge.arm64.v61，预览签名不同，不能直接覆盖 0.7.0。0.7.1 标准版和共存版均可选择对应包名升级。0.7.0 用户优先选择 Compat-arm64.apk，同机独立安装，显示为 APK Forge Compat。卸载会清除应用私有数据和本机生成的签名密钥。
- Windows x64 请完整解压 Windows-x64.zip，再双击 Start.cmd。内置 Python，界面使用本机浏览器。修复预检依赖 JDK 11+，建议 17。请勿对外分享本机服务会话链接。
- 需要修改代码请下载 Source.zip。它包含两端源码、预编译运行文件和 llama.cpp 源码归档。OpenJDK 对应源码独立提供。安装包和源码均不内置模型。

## Android 工程兼容性

常规模式支持预编译 JNI 库、ABI 筛选、压缩与打包选项。导入 APK Forge 0.7.0 源码无需修改 ZIP，也无需开启原始模式。

未开启 AI 时，遇到声明解析器无法处理的合法脚本，程序会在预检中标记原始 Gradle 模式。仅在你确认后执行。AI 只在受限路径处理工程。原始脚本能读写或上传私有文件，独立缓存不能隔离系统权限。请审查所有脚本和插件。

支持的工具链与产物见 [更新日志](CHANGELOG.md)。具体测试见 [报告](TEST-REPORT.md)。版本识别以静态声明为依据，动态版本、复杂 flavor、多应用、多产物和非标准输出路径仍可能需要手动调整。手机端不含 NDK、CMake、Flutter 或 Node。Windows 可使用已安装的 NDK 与 CMake。未签名包需要单独签名。启用 Gradle 构建缓存后仍使用干净副本，不复用上次源码目录。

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

Local Android APK builder for ARM64 Android and Windows x64. Repair is optional and off by default. Review proposed additions in a disposable copy before trusting a build. The preview certificate differs from 0.7.0. Do not uninstall an older installation without considering data and key loss. See the release notes and test evidence for limitations.

