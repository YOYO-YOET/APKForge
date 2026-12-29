0.9.0 · 在任务页选择智能、快速或完整模式。智能模式会为复杂工程申请运行原始 Gradle 脚本的授权。快速模式仅解析声明，完整模式直接预检原始脚本。AI 和原始脚本不能同时使用。多渠道项目填入 free 或 freeChina 等渠道名，再重新测试。ABI 拆分产生多个文件时手机端请单独构建一个目标。

环境管理中心可单独安装、移除工具。手机固定 JDK 17，支持按需获取 15 个 Gradle 发行包、SDK 30–36 和五个 Build Tools 版本。目录列出可下载的版本，手机运行情况仍需实测。原始脚本能访问应用私有数据与网络。离线选项仅约束依赖解析和工具下载。只运行自己审查过的工程。

导入静态网页 ZIP 时只保留一个 index.html 和同目录下的公开资源。模板启用 JavaScript，不申请联网权限，仅包含常见网页文件。不要放入密钥、内部 JSON 或其他私有数据。生成的包名取决于入口文件内容，修改入口会改变包名。网站后台、Node 构建和原生插件需另行准备。旧式单清单工程可使用 libs 下直接存放的 JAR、AAR 和按 ABI 分类的预编译库。

Windows 可使用现成的 Android Gradle 导出目录。Flutter 需要本地 FLUTTER_ROOT。React Native、Cordova、Capacitor、Unity、Godot 等请先用对应工具导出并备好依赖。不会自动安装框架或执行 npm 安装。

# APK Forge 0.4.0 使用说明

## 快速开始
桌面端解压 Windows x64 ZIP 并运行 Start.cmd（含 Python）；Linux/macOS 使用 Python 3.11+ 运行 start.py。Android 端安装 ARM64 APK，建议保留 3 GiB 以上空间。源码、缓存与构建结果默认在本机处理；联网获取工具和依赖时仓库可见请求。
1. 导入源码并等待预检报告。报告包含归档、根工程、版本、工具齐全性、空间、待解析依赖；静态检测不执行项目脚本。
2. 核对缺失项。桌面端选择匹配的 JDK/SDK/Gradle，支持的缺失工具可按需下载；Android 端点“准备并自检”或导入官方工具包。接受 SDK 许可后方可下载 SDK。
3. 预检通过结构识别后，选择可信项目执行真实构建。两端重新检查同一个源码包的 SHA-256，缺失环境可准备后复检。Gradle 解析依赖并实际编译。离线模式要求已有缓存，且不能限制脚本自主联网。
4. 查看真实日志、退出状态和 APK 签名/哈希。成功后导出 APK、日志及报告；失败时按具体错误修复副本或工具，再测试。保留原始源码。不要用未签名 Release APK 作为可安装发行版。

## 支持的源码包
桌面端支持 ZIP、TAR、TAR.GZ/TGZ、本地目录，导入上限 512 MiB；识别嵌套的 Android Gradle Groovy/Kotlin DSL、多应用及多库模块。需有效 settings.gradle(.kts)、build.gradle(.kts)、应用插件和 Android 工程，Gradle/AGP/JDK/SDK 按原项目版本匹配。识别动态配置存在局限；未知插件、NDK、复杂变体需额外环境和实际测试。Debug 与已有签名配置的 Release 可尝试。
Android 端 ZIP 上限 192 MiB，展开 384 MiB，单文件 80 MiB，2 万项。固定 Gradle 8.7、AGP 8.5.2、compileSdk 34、Build Tools 34.0.0、JDK 17、Kotlin 1.9.24。支持一个 application 模块及顶层 library 模块、Java/Kotlin、明确版本 Maven 依赖、project 依赖、标准 src/main/AndroidManifest.xml 与资源。仅受限声明式 Groovy/Kotlin DSL；拒绝 buildSrc、版本目录、自定义脚本、未知插件、AIDL/NDK、Release 签名、多变体、Flutter 等。设备为 Android ARM64（minSdk 28），Android 17/16 KiB 内核仍需实机测试。

## 手机操作
在“项目”中选择 ZIP 或内置样例。自动切换至“任务”，查看模块、依赖声明、可用空间与工具文件。“环境”列出三个工具包和具体缺失量，可联网准备或手工导入。完成自检后回到“任务”，重新测试即可刷新源码检查。点击“准备并构建”确认信任。任务完成后点“保存 APK 到…”，历史入口可导出先前报告与日志。可在“设置”切换外观、语言或阅读法律说明。
首次工具包共 258,589,318 字节，另计插件和依赖。离线缓存未预热时先联网。Release APK 可单独签名。新版独立安装，不继承旧版缓存与调试证书。导出日志前检查敏感信息。
## 工程结构与测试状态
标准示例为根目录 settings.gradle(.kts)、build.gradle(.kts)、app/build.gradle(.kts)、app/src/main/AndroidManifest.xml 和 app/src/main/java/ 或 kotlin/。库模块也要在 settings 中声明。源码外层允许嵌套目录。单独的 APK、反编译资源目录不满足要求。
桌面有 AGP 7.0–7.4、8.0–8.13 与 9.0 的最低 Gradle 检查规则，仅表示可检查。构建回归基线为 Gradle 8.7、AGP 8.5.2、JDK 21、SDK 34、Build Tools 34.0.0、Kotlin 1.9.24。离线多模块构建可把 com.android.library 8.5.2 映射至同版本 AGP，仍需已有依赖缓存。
PRESENT 只表示检测到文件，PENDING 表示尚待执行，MISSING 表示缺失，FAILED 表示实际失败，PASS 仅对该检查项有效。预检未执行项目代码，实际构建才验证依赖、编译与签名。通过只适用于已测环境和样例。
## 兼容性矩阵
| 范围 | 桌面 Linux x86_64 | ARM64 用户态模拟（0.2.0） | Android 17 真机 |
|---|---|---|---|
| Java · AGP 8.5.2 / API 34 | 已测 | 产物与一次性 JVM 正常退出已测 | 待测 |
| Kotlin 1.9.24 / Kotlin DSL | 已测 | 未完成 | 待测 |
| Java 多模块 | 已测 | 产物验签通过；旧进程退出挂起 | 待测 |
| 缺失依赖、无效包 | 已测（预期失败） | 未验收 | 待测 |
| Flutter、React Native、Unity | 不承诺构建 | 未支持 | 不支持 |
| 16 KiB ELF 对齐 | 不适用 | 静态检查通过 | 动态待测 |

此表的 ARM64 记录来自 0.2.0；升级 UI 不自动提升兼容性。Windows/macOS 原生运行和 Android 安装、权限、网络、SAF 导出仍需对应设备复验。

## 扩展兼容性
为新版本或框架引入最小可复现样例，记录 ZIP SHA-256、工具版本、依赖/网络、实际命令及完整日志。缺失的工具先补齐，保持项目版本。真实构建、APK 验签、回归测试及目标平台运行通过后才能更新矩阵；无证据保持“待测”。报告应记录测试层级、版本组合、检查结果、异常、修复、复测、产物哈希及未验证范围。

## 主题和导航
设置可切换白色、黑色、跟随系统和中英文。桌面底栏用单一静态半透明磨砂、内高光、轻阴影、圆角及选中胶囊；支持实色降级、减少动态效果和高对比度。Android 采用不实时捕捉背景的圆润胶囊布局，降低渲染负担。原始编译器输出保留原语言。
