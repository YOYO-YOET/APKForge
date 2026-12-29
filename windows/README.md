# APK Forge 0.9.2 · Windows x64

0.9.2 · 构建失败后，在任务结果查看「哪里出了问题」。先按建议核对标出的文件和行号。日志行号指完整 build.log，和源码行号不同。点「复制脱敏诊断」只复制通用说明和数字。原始日志和完整报告可能含路径、源码和账号信息，分享前请检查。分析在本机运行，不需要模型。

0.9.2 · 在任务页选择智能、快速或完整模式。智能模式会为复杂工程申请运行原始 Gradle 脚本的授权。快速模式仅解析声明，完整模式直接预检原始脚本。AI 和原始脚本不能同时使用。多渠道项目填入 free 或 freeChina 等渠道名，再重新测试。ABI 拆分产生多个文件时手机端请单独构建一个目标。

环境管理中心可单独安装、移除工具。手机固定 JDK 17，支持按需获取 15 个 Gradle 发行包、SDK 30–36 和五个 Build Tools 版本。目录列出可下载的版本，手机运行情况仍需实测。原始脚本能访问应用私有数据与网络。离线选项仅约束依赖解析和工具下载。只运行自己审查过的工程。

导入静态网页 ZIP 时只保留一个 index.html 和同目录下的公开资源。模板启用 JavaScript，不申请联网权限，仅包含常见网页文件。不要放入密钥、内部 JSON 或其他私有数据。生成的包名取决于入口文件内容，修改入口会改变包名。网站后台、Node 构建和原生插件需另行准备。旧式单清单工程可使用 libs 下直接存放的 JAR、AAR 和按 ABI 分类的预编译库。

Windows 可使用现成的 Android Gradle 导出目录。Flutter 需要本地 FLUTTER_ROOT。React Native、Cordova、Capacitor、Unity、Godot 等请先用对应工具导出并备好依赖。不会自动安装框架或执行 npm 安装。


**[中文使用说明](docs/USER-GUIDE.zh.md) | [English guide](docs/USER-GUIDE.en.md) | [法律与隐私](docs/LEGAL.zh.md) | [Legal & privacy](docs/LEGAL.en.md)**

## 0.7.0 可选修复

在导入卡片下选择「仅规则」或 Qwen 模型，默认关闭。修复预检需要已安装 JDK 11+，推荐 17。模型仅在发现可处理的缺失项时才下载到 ~/.apkforge/models。选择框列出下载大小。中断后重新导入会尝试续传。支持清理模型及残片。仅允许官方固定版本及 SHA-256。Windows 版不接受自定义模型。用本地浏览器访问应用时不要分享会话地址。

仅对工作副本新增文件，构建前核对差异。点击「丢弃工作副本」可撤销并重新导入原始文件。原始工程和生成代码的功能仍需人工核验。推理进程以当前用户权限运行。离线构建选项只管理 Gradle，未缓存模型时请选「仅规则」避免下载。此版本仅在 Linux 测试桌面后端与 Chromium，未在 Windows 运行。

0.4.0 提供本地保存的三种主题、中英文、胶囊底栏和玻璃/实色切换、先测试后构建、持久化测试报告与明确的兼容矩阵。历史兼容性证据保留。


本地 Android APK 自动构建工具，版本 0.7.0。适用于原生 Java、Kotlin 和多模块 Android Gradle 工程。界面支持简体中文和英文，使用本机浏览器显示。无需 Android Studio、Node.js 或付费 API。

**使用前请注意**　导入时进行结构分析及不执行项目脚本的环境预检。点击构建会执行项目自己的 Gradle 脚本。普通模式拥有当前用户权限，只用于可信项目。陌生代码请先阅读 [安全边界](SECURITY.md)，在隔离环境内审查。

## Windows x64 快速开始

1. 解压完整的 Windows 便携包，建议选较短的路径，例如 D 盘下的 APKForge。不要直接在压缩软件中运行。
2. 双击 `Start.cmd`。命令窗口会启动本机服务并打开默认浏览器。若浏览器没有自动打开，请在本机使用窗口打印的完整链接，别把链接分享给其他人。
3. 拖入一个源码压缩包，或点击「选择文件夹」。第一次可从便携包的 `examples` 选择 `java.zip`。分析页会显示项目根、应用模块、工具版本和缺失项。
4. 保留 Debug。若提示下载，勾选私有目录安装，按需阅读并同意 Android SDK 协议。仅在确认源码可信后勾选执行授权，点击「准备环境并构建」或「开始构建」。
5. 结果页可保存 APK、查看完整日志与 JSON 报告。APK 已保存在本机，浏览器保存会额外复制一份。通过「构建历史」可重试和清理源码副本。
6. 右上角电源按钮退出本地服务，或在命令窗口按 Ctrl+C。仅关闭浏览器标签页不会停止后台进程。

便携包内置 CPython 3.13.12 x64。JDK、Gradle、SDK 和依赖均按需获取。全新电脑首次构建通常需要数百 MiB 的网络流量，建议预留至少 4 GiB 空闲空间。网络受限时，可以在有网络的电脑上提前配置相同系统与架构的工具，再在目标机器上指定本地路径。不要复制他人的调试密钥或含凭据的缓存。

## 第一阶段支持范围

| 环节 | 当前实现 |
| --- | --- |
| 导入 | ZIP、TAR.GZ、TGZ、TAR、浏览器文件夹选择、多层目录和压缩包拖放。原始输入保留在导入区。 |
| 识别 | Groovy、Kotlin DSL、Java、Kotlin、静态 include、常见 libs.versions.toml 插件别名。多应用可选一个或全部。 |
| 环境 | JDK、SDK 平台、Build Tools、Gradle 版本、AGP 与 Kotlin 部分兼容规则、磁盘与常见原生工具提示。可主动检测三个官方依赖仓库。 |
| 私有安装 | Windows x64 兼容项目可下载 Temurin 17。按 Wrapper 精确版本匹配官方 Gradle，按可解析的 SDK 要求选择稳定版 Platform 和 Build Tools。下载安装后复检。 |
| 依赖 | 按工程声明的仓库和版本解析选中变体的运行时依赖图，其余插件与编译依赖由 Gradle 自身处理。支持已有缓存的离线构建。 |
| 构建 | 默认 assembleDebug，也可选择 assembleRelease。读取实际 Gradle 任务图和控制台事件，显示阶段、耗时和日志，允许取消。 |
| 产物 | 清除本次工作副本的旧 APK 输出，只收集所选应用模块标准目录内的新 APK。检查 ZIP、CRC、Manifest、包信息、签名与 SHA-256。可保留工程自身输出的多个 APK。 |
| 诊断 | 匹配环境、网络、依赖、Manifest、资源、编译、模块和 APK 验证等常见错误，保留关键日志并给出建议。 |
| 跨平台框架 | 检测到 Flutter、React Native、Capacitor、Cordova、Unity 或 Cocos 特征时提示限制。当前不调用这些框架的构建系统。 |

### 已知边界

- 支持范围以 [实际测试记录](docs/TEST-REPORT.md) 为准。动态 Gradle 表达式、复合构建、自定义应用插件、projectDir 映射、非标准 buildDir 或无应用插件声明的项目可能需要工程作者处理。无法确认应用模块时会停止。
- 依赖面板为静态线索，不能列出所有动态依赖。构建进度来自任务事件，任务权重并不相同。工具下载按字节显示。Gradle 内部下载没有统一的字节进度。预检运行时依赖图可能触发 Gradle 配置期解析性能提示。当前关闭配置缓存。
- 不会替用户升级依赖、强制修改 SDK 版本或生成发布密钥。不会重写 ABI 配置，也不会强制合成 Universal APK。Release 沿用已有配置，不采集签名密码。标准未签名产物单独标注，调试证书或可调试 Release 会被拒绝。验证证书有效性无法确认发布者身份。
- 首次构建需能访问官方工具源与工程指定的依赖仓库。工具使用独立 Gradle 缓存。离线模式不会自动导入 Android Studio 中的全部依赖。私有 Maven 仓库、代理、专用 JDK、NDK、CMake、特殊 SDK 及许可证需要自行配置。缺少匹配的官方组件时会停止。
- 同一数据目录只运行一个服务，一次处理一个构建。导入上限 512 MiB，单文件 512 MiB，最多 30,000 条目，展开总量 1.5 GiB。拒绝过高压缩比、加密、链接、分卷和 ZIP64。浏览器文件夹导入会包括所选目录内浏览器可见的文件，建议先移除旧构建缓存和敏感文件。
- 导入副本只用于重试。每次重新解压到独立目录，必要时仅在工作副本移除 local.properties 的 sdk.dir 行，改用已选择的 ANDROID_HOME。临时目录在任务退出后清理，历史记录中的导入副本可单独清除。日志文件上限 32 MiB，界面只显示最近 180 行。
- 暂未在原生 Windows、macOS、实体 Android 设备运行验收。完整构建链路已在 Linux x64 实测。

## Windows Sandbox 可选入口

在已启用 Windows Sandbox 的兼容系统上，将单个源码包拖到便携版的 `Sandbox.cmd`。默认断网，仅检查结构。输入 `ONLINE` 才允许联网下载工具与依赖，此时脚本也能访问网络。沙箱浏览器内点击「返回任务」。导出位置为用户目录的 APKForge-Sandbox 下本次会话的 Output 文件夹。谨慎对待输出，结束后删除临时会话目录。该入口已验证配置生成，未实测 Windows 沙箱启动。

## 从源码运行

需要 Python 3.11 或更高版本。工具本身只使用标准库。Windows 可以直接运行 Start.cmd，Linux 和 macOS 在项目根目录执行

```bash
python3 start.py
```

无自动浏览器模式可运行 `python3 start.py --no-browser`。服务只监听本机随机端口，手机或其他电脑无法直接连接。不要双击 ui/index.html。

### 环境和数据

| 设置 | 用途 |
| --- | --- |
| JAVA_HOME | 包含 bin/java 和 bin/javac 的完整 JDK。也检查 PATH 和常见 Android Studio JBR 路径。 |
| ANDROID_HOME | Android SDK 根目录，兼容 ANDROID_SDK_ROOT 和常用安装路径。所需平台与构建工具必须在同一个 SDK 中。 |
| GRADLE_HOME | 已解压的 Gradle 二进制发行版目录。还会检查 PATH、工具私有目录、既有 Wrapper 缓存。 |
| FORGE_HOME | 全部数据目录。默认是用户主目录下的 .apkforge。可在启动前更改。 |
| FORGE_TIMEOUT | 单任务超时秒数，默认 1800。 |

构建前只读解析 Wrapper 配置，不执行压缩包中提供的 Wrapper 脚本或 JAR。私有安装只允许明确匹配的官方发行版。找不到版本声明时需要本地 Gradle。便携包示例保留 Wrapper 版本声明，省去 Wrapper JAR，因此分析时会有提示。

构建子进程使用独立的 `FORGE_HOME/gradle-cache`。如需配置企业代理，可在其中的 gradle.properties 使用标准 Gradle 代理配置。请勿将代理凭据提交到代码库。Python 下载使用系统代理环境，同一网络下 Python 与 Gradle 的证书信任设置可能不同。

| 数据目录 | 内容 |
| --- | --- |
| Output/任务编号/apk | 已验证的独立产物，任务间不覆盖 |
| Output/任务编号 | build.log、report.json |
| imports、work | 导入原件及临时解压目录 |
| tools、gradle-cache | 按需安装的私有工具、Gradle 依赖 |
| profile、tmp | 构建用户目录、调试证书及临时文件 |

源码开发、检查和打包命令如下。Windows 可将 python3 换为 py -3。

```bash
python3 -m unittest discover -v
python3 -m tests.samples ./examples-local
python3 -m tests.acceptance --out acceptance.json
python3 package_release.py --source-only
python3 package_release.py
```

实际验收前准备 JDK 17 或 21、Gradle 8.7、SDK Platform 34 和 Build Tools 34.0.0。验收脚本只自动信任随项目生成的测试工程，禁止将 `--fixtures` 指向未知源码。可选浏览器用例需要单独安装开发测试依赖 Playwright 和 Chromium，先运行在线验收预热本工具缓存，再执行 `python3 -m tests.ui_smoke`。可用 CHROMIUM 指定浏览器路径。请使用独立 FORGE_HOME 运行测试。

便携版打包脚本校验 Windows 嵌入式 Python ZIP，支持 `--runtime 本地文件.zip`，输出写入 dist。正常运行不需要打包脚本或测试依赖。

## 源码目录与扩展

| 路径 | 职责 |
| --- | --- |
| start.py、Start.cmd、windows_sandbox.py | 本地启动、退出和可选沙箱配置 |
| forge/server.py、ui/ | 本机 HTTP 接口、会话鉴权、中文操作界面 |
| forge/importer.py、scanner.py | 归档防护和工程静态分析 |
| forge/environment.py、provision.py | 环境探测、兼容检查、私有安装 |
| forge/adapters/、dependencies.py | 框架特征、Gradle 适配器、依赖预检 |
| forge/engine.py、process.py | 任务调度、阶段日志、取消与超时 |
| forge/apk.py、diagnostics.py、storage.py | 产物校验、错误解释、报告和历史 |
| tests/、docs/、.github/ | 测试样例、架构计划、验收数据、CI 和 Issue 模板 |

新增框架时，在 adapters 中添加检测特征和单独的构建入口，再由 scanner 和 engine 分发。共用导入、进程、校验和存储模块。具体顺序见 [开发计划](docs/PLAN.md)。

## 许可证与参考

原创代码采用 [MIT](LICENSE)。Windows 包携带 CPython 的 runtime/LICENSE.txt，嵌入式包仅调整模块搜索路径。JDK、Gradle 和 Android SDK 由本机按需获取，各自许可独立适用。测试样例中使用 Gradle Wrapper 的版本随验证包提供上游许可和 NOTICE。无内置付费服务。

- [Android Gradle Plugin 8.5 兼容要求](https://developer.android.com/build/releases/agp-8-5-0-release-notes)
- [Gradle 与 JVM 兼容表](https://docs.gradle.org/current/userguide/compatibility.html)
- [Kotlin 与 Android 工具链版本](https://developer.android.com/build/kotlin-support)
- [Gradle Wrapper 校验](https://docs.gradle.org/current/userguide/gradle_wrapper.html)
- [Android SDK 许可](https://developer.android.com/studio/terms)
- [apksigner](https://developer.android.com/tools/apksigner)
- [Windows Sandbox 配置](https://learn.microsoft.com/en-us/windows/security/application-security/application-isolation/windows-sandbox/windows-sandbox-configure-using-wsb-file)
- [CPython 3.13.12](https://www.python.org/downloads/release/python-31312/)
- [Temurin 17 官方发行版](https://github.com/adoptium/temurin17-binaries/releases)


历史实测见 [0.4.0 验收报告](docs/ACCEPTANCE-0.4.0.md)，此前的报告仅作历史记录。
