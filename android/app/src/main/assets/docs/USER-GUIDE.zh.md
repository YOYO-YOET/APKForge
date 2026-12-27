0.7.0 使用独立测试签名，不能直接覆盖 0.6.2。卸载前请注意私有数据和密钥可能丢失。任务页开启 AI 后，管理模型并重新测试。先复核差异，再决定构建或回滚。无模型时只用规则。推理在隔离进程执行，模型可能误判，新增文件不等同于原功能。

# APK Forge 0.7.0 使用说明

## 首次进入与历史文件
首次启动请先阅读风险提示，可查看完整说明。自愿勾选并确认后进入公告页，不同意可退出。确认不代替 Android SDK 许可或单次构建授权。点铃铛或在设置中重看公告。
点右上角历史图标，选择全部、APK、日志或报告。轻点文件导出，点垃圾桶单独删除，或用底部操作删除当前分类的全部文件。确认前请检查数量和大小。不会删除原始 ZIP、已导出的副本、签名密钥或工具缓存。

## 缺库时怎么处理
试用「内置测试工程 → 缺 JAR · 从 Java 源码编译」。在预检的「工作副本」中核对变更，确认信任后点「准备并构建」。日志中应能看到 :forgeAuto1:compileJava、:forgeAuto1:jar 和应用 assembleDebug。只有验签通过才能导出。全部变更限于临时副本。
如果模块声明 implementation(files("libs/core.jar"))，优先使用模块下的 libs/core.jar。缺文件时，仅在同模块有 libs/core/src/main/java/ 且 core 目录内只有独立 Java 源文件时，才用 Gradle java-library 按 Java 8 编译并接入。这个目录约定代表你同意用这些源码替代缺失的库。请核对版本、来源和授权。不会改写或导出原项目中的 JAR。
如果已有 settings.gradle(.kts) 并显式引用 project(":core")，可补入漏写的同级库。带脚本的 Android 库仍须通过检查。缺脚本时仅接受 core/src/main/java/ 下独立 Java 源码，不能含 Android 资源、其他文件或外部依赖。最多 24 个模块。Kotlin 应用可以调用生成的 Java 库。
单文件声明支持 implementation、api、compileOnly 和 runtimeOnly，实际可用范围由 Android 插件决定。只识别 libs/ 直属 JAR 和基础 AAR。AAR 需清单和 classes.jar，允许 R.txt、public.txt 及标准 AAR 元数据，不含资源目录、原生库和其他嵌套包。拒绝服务注册、部分特殊文件名及异常归档。每个库最多 32 MiB，普通条目 8 MiB，classes.jar 24 MiB，累计展开 128 MiB、2 万项、64 个库。校验不能证明代码可信。
Maven 依赖按声明版本解析。离线缺缓存时核对报告中的坐标，允许联网后关闭离线模式重试。仓库没有该版本、缺源码或授权时，需要补回正确文件或修正声明，再导入测试。不会猜版本、删除依赖或生成空实现。
0.6.2 可直接覆盖同签名的 0.6.1。与 0.6.0 仍分开安装，缓存和签名密钥相互独立。

## 新版界面与源码兼容
左右滑动切换项目、任务、环境和设置，也可点按或拖动底部胶囊。长内容仅在当前页内滚动。启动任务后自动切到任务页，翻页不会取消构建。首次进入 0.6.2 时，主题和语言都跟随系统，中文环境显示简体中文，其余显示英文。手动选择会保留，选“跟随系统”恢复自动切换。
支持不带 Gradle 的 Android 原生源码。ZIP 中应只有一个 AndroidManifest.xml，声明 package、application、uses-sdk 及数字 minSdkVersion，旁边提供 java/、kotlin/ 或传统 src/ 目录，可附 res/ 和 assets/。保留有效的版本号与 targetSdk。缺省值为 versionCode 1、versionName 1.0、targetSdk 与 minSdk 相同。编译平台固定 34，需要更高版本的接口可能无法编译。
没有 settings 时，可识别单独的 Android 模块或同一根目录下带构建脚本的兄弟模块。仅支持可受检的插件和声明。缺失的单模块插件版本可能使用 AGP 8.5.2、Kotlin 1.9.24。预检报告列出转换方式。仅在临时目录生成配置，原文件不改动。
无 Gradle 布局不执行附带的构建脚本，不推断外部依赖，也不编译 C/C++。不支持纯网页 ZIP、多清单歧义、SDK 动态值和自定义构建逻辑。原生库及签名文件请勿放入待导入目录。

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
首次工具包共 258,589,318 字节，另计插件和依赖。离线缓存未预热时先联网。手机只生成调试签名 APK。导出日志前检查敏感信息。
## 工程结构与测试状态
标准示例为根目录 settings.gradle(.kts)、build.gradle(.kts)、app/build.gradle(.kts)、app/src/main/AndroidManifest.xml 和 app/src/main/java/ 或 kotlin/。建议在 settings 中完整声明库模块。源码外层允许嵌套目录。单独的 APK、反编译资源目录和普通网页压缩包不满足要求。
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
