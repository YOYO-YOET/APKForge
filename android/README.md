# APK Forge ARM64 0.9.2

0.9.2 · 构建失败后，在任务结果查看「哪里出了问题」。先按建议核对标出的文件和行号。日志行号指完整 build.log，和源码行号不同。点「复制脱敏诊断」只复制通用说明和数字。原始日志和完整报告可能含路径、源码和账号信息，分享前请检查。分析在本机运行，不需要模型。

0.9.2 · 在任务页选择智能、快速或完整模式。智能模式会为复杂工程申请运行原始 Gradle 脚本的授权。快速模式仅解析声明，完整模式直接预检原始脚本。AI 和原始脚本不能同时使用。多渠道项目填入 free 或 freeChina 等渠道名，再重新测试。ABI 拆分产生多个文件时手机端请单独构建一个目标。

环境管理中心可单独安装、移除工具。手机固定 JDK 17，支持按需获取 15 个 Gradle 发行包、SDK 30–36 和五个 Build Tools 版本。目录列出可下载的版本，手机运行情况仍需实测。原始脚本能访问应用私有数据与网络。离线选项仅约束依赖解析和工具下载。只运行自己审查过的工程。

导入静态网页 ZIP 时只保留一个 index.html 和同目录下的公开资源。模板启用 JavaScript，不申请联网权限，仅包含常见网页文件。不要放入密钥、内部 JSON 或其他私有数据。生成的包名取决于入口文件内容，修改入口会改变包名。网站后台、Node 构建和原生插件需另行准备。旧式单清单工程可使用 libs 下直接存放的 JAR、AAR 和按 ABI 分类的预编译库。

Windows 可使用现成的 Android Gradle 导出目录。Flutter 需要本地 FLUTTER_ROOT。React Native、Cordova、Capacitor、Unity、Godot 等请先用对应工具导出并备好依赖。不会自动安装框架或执行 npm 安装。


面向 Android ARM64 的本地 Gradle 构建器。测试版，采用调试证书。包名 com.yoet.apkforge.arm64.v61。沿用 0.7.1 对应包名和证书。卸载会移除应用内数据和密钥。未连接 OPPO K15 Pro，Android 17 安装、进程权限、下载与导出尚待实机验收。

## 0.7.0 本地补齐

任务页开启「AI 补齐资源文件」，点「管理模型与缓存」，选用模型后重新测试。仅规则无需模型。可从「内置测试工程」选择最后一项。先查看新增文件，再信任构建或回滚。模型为可选下载，未打包。启用后可能在报告、预览中保留生成内容，不要公开含有私有数据的报告。

## YOET 出品 · 首次进入

先阅读使用风险并决定是否同意。未确认时不会打开工作台。确认后展示本版公告，进入工作台后可点右上角铃铛重看。SDK 许可和运行构建脚本的确认仍单独进行。
应用名称固定为 APK Forge。通过右上角历史图标筛选 APK、日志和测试报告。点击文件导出，点垃圾桶删除单个文件，或使用底部清理当前分类。全部分类下可清除所有构建记录。删除前核对文件名、数量及大小，已导出的副本、原始 ZIP、工具缓存和签名密钥不在清理范围内。
项目自有代码遵循 MIT，允许按许可条件再分发。注意核对发布者和签名，防止冒名与篡改。第三方组件见 THIRD_PARTY.md。完整中英文说明见 app/src/main/assets/docs/。

## AAPT2 启动路径

Android 安装器保留 libaapt2.so。Engine 在私有工具目录生成 aapt2-entry/aapt2 符号链接，确认链接和已安装文件指向同一目标。自检和 Gradle 使用同一入口。避免将链接解析回 .so 再写入 Gradle 属性。手机无需重命名文件或 Root。测试方法和限制见 docs/ACCEPTANCE-0.6.2.md。0.6.0 属于不同包名，无法共享缓存及签名密钥。

## 手机使用

1. 安装 APKForge-0.7.0-arm64.apk。无需 Root、电脑、Termux 或账号。建议保留至少 3 GiB 可用空间。
2. 先用「内置测试工程 → Java」或「选择源码 ZIP 并测试」。等待预检报告，查看缺失项。然后选择「准备并构建」，仅对可信工程确认；构建前会重新计算同一 ZIP 的 SHA-256。首次需阅读并接受 [Android SDK 许可协议](https://developer.android.com/studio/terms)。首次工具包合计 258,589,318 字节，Gradle 插件和依赖另计。仅在按需解析时联网。建议接电并保持应用在前台。
3. 下载受限时可从下表取得三个原始 ZIP，在「导入工具包」多选，不解压。首次解析插件和库仍需访问 Google Maven、Maven Central 或 Gradle Plugin Portal。离线模式只使用已安装文件和预热缓存，缺失会明确失败。
4. 等待 Gradle 退出、验签并读取包信息，再点「保存 APK 到…」。文件选择器中选本机目录。构建日志与已验证的历史文件可分别导出。应用被系统终止后重新打开，历史文件仍可导出，临时副本在下次任务开始时清理。

| 官方下载 | 字节 |
| --- | ---: |
| [gradle-8.7-bin.zip](https://downloads.gradle.org/distributions/gradle-8.7-bin.zip) | 134184980 |
| [platform-34-ext7_r03.zip](https://dl.google.com/android/repository/platform-34-ext7_r03.zip) | 63180081 |
| [build-tools_r34-linux.zip](https://dl.google.com/android/repository/build-tools_r34-linux.zip) | 61224257 |

工具包按固定长度与 SHA-256 校验，见 Setup.java。不要从不明来源取得重新打包的工具。Gradle 下载监听器上报单次传输量和已读取的仓库字节，不预估整张依赖图的进度。

## 缺库时怎么处理
试用「内置测试工程 → 缺 JAR · 从 Java 源码编译」。在预检的「工作副本」中核对变更，确认信任后点「准备并构建」。日志中应能看到 :forgeAuto1:compileJava、:forgeAuto1:jar 和应用 assembleDebug。只有验签通过才能导出。全部变更限于临时副本。
如果模块声明 implementation(files("libs/core.jar"))，优先使用模块下的 libs/core.jar。缺文件时，仅在同模块有 libs/core/src/main/java/ 且 core 目录内只有独立 Java 源文件时，才用 Gradle java-library 按 Java 8 编译并接入。这个目录约定代表你同意用这些源码替代缺失的库。请核对版本、来源和授权。不会改写或导出原项目中的 JAR。
如果已有 settings.gradle(.kts) 并显式引用 project(":core")，可补入漏写的同级库。带脚本的 Android 库仍须通过检查。缺脚本时仅接受 core/src/main/java/ 下独立 Java 源码，不能含 Android 资源、其他文件或外部依赖。最多 24 个模块。Kotlin 应用可以调用生成的 Java 库。
单文件声明支持 implementation、api、compileOnly 和 runtimeOnly，实际可用范围由 Android 插件决定。只识别 libs/ 直属 JAR 和基础 AAR。AAR 需清单和 classes.jar，允许 R.txt、public.txt 及标准 AAR 元数据，不含资源目录、原生库和其他嵌套包。拒绝服务注册、部分特殊文件名及异常归档。每个库最多 32 MiB，普通条目 8 MiB，classes.jar 24 MiB，累计展开 128 MiB、2 万项、64 个库。校验不能证明代码可信。
Maven 依赖按声明版本解析。离线缺缓存时核对报告中的坐标，允许联网后关闭离线模式重试。仓库没有该版本、缺源码或授权时，需要补回正确文件或修正声明，再导入测试。不会猜版本、删除依赖或生成空实现。
更新 0.6.1 时请勿卸载原应用。0.6.0 和本版仍是独立应用。

## 新增兼容布局

- 一个 AndroidManifest.xml 和同级 java/、kotlin/ 或传统 src/，可带 res/、assets/。清单须有 application、合法 package、uses-sdk 与数字 minSdkVersion。工作区生成受控 Gradle 配置，compileSdk 34，保留 targetSdk，不运行附带脚本。不能自动推断依赖、资源生成或 NDK 步骤。
- 无 settings 的独立模块和同级多模块，可识别 build.gradle 或 build.gradle.kts 及 src/main/AndroidManifest.xml。模块验证规则保持不变。
- 导入预检只判断结构与工具文件。运行环境、依赖、编译及签名需要实际执行确认。参阅 app/src/main/assets/docs/USER-GUIDE.en.md 和 USER-GUIDE.zh.md。
- JVM 偏好测试可用 javac -d /tmp/forge-tests app/src/main/java/com/yoet/apkforge/mobile/DisplayPolicy.java tests/DisplayTest.java 后执行 java -cp /tmp/forge-tests com.yoet.apkforge.mobile.DisplayTest。

## 支持范围

- 以 app/src/main/assets/samples 中的 Java、Kotlin 与多模块 ZIP 为基准。识别嵌套根目录和常见 Groovy/Kotlin DSL，固定 Gradle 8.7、AGP 8.5.2、compileSdk 34、Kotlin 插件 1.9.24。支持一个 application 和顶层 Android library、明确版本的 Maven 坐标、project 依赖、Java/Kotlin、XML 与资源。输出 assembleDebug，由 AGP 管理应用私有调试证书。卸载构建器可能丢失该证书。
- 仅接收可识别的声明式子集。未知语句、版本目录、任意插件、buildSrc、签名配置、原生工具调用、AIDL、复杂变体等会拒绝或不支持。无 Release、Flutter、NDK、跨平台运行时或任意 Gradle 脚本支持。仅复制模块 src 和受检声明，模块外文件、生成目录及 Wrapper 不进入构建。旧版单 app 示例在临时副本补齐根脚本。完整规则见 Plan.java 与 Layouts.java。
- ZIP 上限 192 MiB，解压 384 MiB，单文件 80 MiB，2 万项，深度 48。拒绝穿越、重复路径与异常压缩比，条目以普通文件创建。不写入原始 ZIP。授权源码与导出走 Android SAF。构建进程上限 50 分钟，任务检查上限 60 分钟。
- 工具不主动上传源码。下载服务可见请求与依赖坐标。构建进程与应用共享 UID，选取可信工程和依赖至关重要。没有独立虚拟机或恶意代码安全保证。不要在源码内放私钥或口令。日志会脱敏常见字段，分享前请检查编译器输出。清除历史不会清除工具链与签名证书。
- SDK Build Tools 使用官方 Linux 包中的目录结构、元数据和 JAR，未赋予其中 x86 程序执行权限。资源编译强制使用单独随 APK 安装的 Bionic ARM64 AAPT2。依赖其他桌面 ELF、特定 JDK 模块或外部命令的工程可能失败。Android 17 和 16 KiB 内核的运行兼容性需实测。

## 开发与复现

本仓库含运行时归档、NDK 可执行入口、原生源码、apksig、Gradle Wrapper，无需自行寻找 Termux 包。开发机准备 JDK 17 或 21、Android SDK Platform 34 和 Build Tools 34.0.0，设置 ANDROID_HOME。在解压后的项目根目录执行：

```sh
./gradlew --no-daemon :app:assembleDebug
python3 tools/check_apk.py app/build/outputs/apk/debug/app-debug.apk
```

Windows 用 gradlew.bat。自建 APK 使用本地调试签名，和交付包可能不同。先导出已有数据。NDK 重编入口见 tools/rebuild-native.sh，须设置 ANDROID_NDK_HOME 指向 r28c。对应 OpenJDK 源码和发行包补丁单独随附。不要提交密钥、构建缓存、用户工程、真实用户日志或 SDK。

Linux 复验使用 tests/host.sh，需 Bash、Python 3、gcc、JDK 21 和已预热 Gradle 缓存。OUT 指向新建的绝对临时目录，SDK_ZIPS 指向上述三包分别命名为 gradle.zip、platform.zip、build.zip 的目录，CACHE 指向已缓存 AGP、application 和 library 插件标记、Kotlin 1.9.24、Gson 2.10.1 的 Gradle 用户目录。tests/samples.py 产生示例，tests/add_cases.py 产生负例。测试执行真实 Gradle 与 apksig。详见 docs/ACCEPTANCE.md。

## 架构与旧版审查

桌面版 forge/adapters/gradle.py 的任务定位、GradleMain 入口、分离缓存、进程状态和诊断思路迁入 Engine。旧 Android 预览的 ECJ 与手动 D8 链路无法表达 Kotlin 插件与模块图，已经移除。保留配色、图标、界面组件、SAF 交互、ZIP 防护、apksig 验签和旧版示例。原工程未覆盖。

- MainActivity / ForgeService 管理中英文 UI、前台任务、SAF、历史记录、终止和清理。
- Job / Fileset / Plan 管理日志、导入、受限声明与工作副本。Setup 负责固定源下载、哈希与原子安装。
- Engine 运行 Gradle，要求零退出码、唯一新产物、Manifest、DEX 和签名通过，手机还需 PackageManager 读取成功。
- tools/native 提供 JLI 入口、父进程退出或取消时清理子进程组的监控器。可执行文件由安装器解出，应用私有目录仅生成入口链接并保存 JDK 数据与动态库。见 [Android 执行限制](https://developer.android.com/about/versions/10/behavior-changes-10) 与 [页大小](https://developer.android.com/guide/practices/page-sizes)。

本项目代码采用 MIT。第三方许可见 THIRD_PARTY.md 和 licenses。


## 0.6.2 界面与文档
项目、任务、环境和设置分为四个独立页面。左右滑动，或点击、拖动底部胶囊翻页。长内容在当前页中滚动。全新安装后，外观及语言默认跟随系统，中文系统使用简中，其余自动使用英文。在设置中切换白色、黑色、跟随系统与中英文，所有任务仍由原 Gradle 构建引擎处理。使用说明与法律说明在应用内独立入口，也见 app/src/main/assets/docs/USER-GUIDE.{zh,en}.md 和 LEGAL.{zh,en}.md。预检报告可以独立导出，工具缺失及依赖待验证均明确标记。请参阅 docs/ACCEPTANCE-0.6.2.md（历史验收）与 docs/ACCEPTANCE.md（0.2.0 历史记录）。

OpenJDK 对应源码沿用 APKForge-0.2.0-OpenJDK-Sources.zip。
