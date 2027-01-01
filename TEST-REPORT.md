> **0.9.4 Android 热修复（当前发行）**：见 [本次修复与发行报告](HOTFIX-0.9.4.md)。当前 APK 已按 0.9.3 新发行证书签名。以下 0.9.3、TEST、旧证书和桌面发行记录均为历史资料，不应当作为当前签名说明。

# APK Forge 0.9.3 测试报告

基线为 YOYO-YOET/APKForge 的 0.9.2 源码，提交 b8eff8d。所有执行结果均来自 Linux x86_64 云主机。下表按运行环境划分，避免把交叉编译、静态检查和目标端实测混在一起。

| 范围 | 结论 |
|---|---|
| Android 软件本体 | AGP 8.7.3、Gradle 8.9、JDK 17、compileSdk 35，离线 assembleRelease 和 lintVitalRelease 成功 |
| Android 引擎 | Linux JVM 运行导入、预检、修复、真实 Gradle 构建与产物检查，覆盖下列样例 |
| Android 手机 | 未连接真机，未执行安装、更新、运行时权限、滑动帧率、内存压力、发热或后台恢复测试 |
| Windows 桌面逻辑 | Linux 上执行 35 项 Python 单测和 Qt 离屏界面自动化。窗口内实际完成两项队列构建并验签 |
| Windows 发行包 | 已交叉打包，验证便携包和安装包内容，未在 Windows 原生系统上启动、安装或卸载 |
| 0.9.2 覆盖更新 | 原版签名私钥缺失。TEST 包确认与原证书不同，不能覆盖原版。尚未生成原证书签名版 |

## 构建与回归

- 主机 JVM 测试脚本 check093.sh 本次输出 131 条 PASS 记录，含低内存预算、4 KB / 16 KB 合成 ELF、资源冲突、恢复预览、日志、历史、取消、断点范围校验、诊断、AAPT2 升级入口等。同一用例可能产生多条检查记录。
- 引擎三批记录共 22 次预期结果，包含重复构建、失败用例及修正后的版本目录复测。最后再用当前代码复验 Java、资源恢复、JNI 三次，均通过。数目不是独立框架数量。依赖使用预热的 Gradle 缓存。
- AGP 8.7.3 的 Java 工程从旧 Wrapper 自动选用 Gradle 8.9，重复构建出现 18 项 FROM-CACHE。Kotlin 1.9.24、Compose 编译器 1.5.14 与 runtime 1.6.8、嵌套模块、版本目录和自定义模块路径均有实际构建。另测本地源码归档、静态网页、free 渠道和未签名产物。Compose 样例验证编译，未做手机画面测试。
- 资源规则从同模块备份恢复字符串与 drawable/logo.xml。后者构建成功后使用 aapt dump resources 确认资源表含 drawable/logo，apksigner 验签通过。两份冲突源、目标已存在时均拒绝写入。
- 真实 JNI 工程用 AGP 8.5.2、Gradle 8.7、NDK 26.1.10909125、CMake 3.22.1 在 Linux 构建，APK 内含 arm64-v8a 与 x86_64 两份 libmathdemo.so。手机仅支持打包预编译库，无法直接运行桌面 NDK 的 externalNativeBuild。
- 受控失败样例涵盖 Java 符号错误 MainActivity.java 第 8 行、缺失资源 AndroidManifest.xml 第 2 行、清单 exported 第 3 行、脚本方法 build.gradle 第 16 行和离线缺依赖。Android 引擎与桌面引擎均识别失败，对照样例生成有效 APK。
- 桌面任务接口复测 Java、嵌套模块、版本目录、Compose、资源恢复、JNI、渠道、AAB 和 Release。最初版本目录样例把 Kotlin 的 toInt() 用于 Groovy，桌面实际构建失败。样例改为 toInteger() 后两端复测通过。AAB 样例原先预期有签名，检查发现无签名，修正测试以核对 unsigned 状态和包内容。另用 jarsigner 加测试签名，桥接器分别返回 UNSIGNED 和 VERIFIED。
- Qt 模拟拖入、选择、队列授权、两项真实构建、日志、签名、切页、主题与语言切换。截图来自 Linux 离屏 Qt。Windows 便携包校验 105 个文件，57 个 PE 文件均为 x64，启动器为 GUI 子系统 2。安装包 7-Zip 完整性检查通过，确认含启动器、桌面代码、嵌入解释器配置及 qwindows.dll。未做 Authenticode 签名。

## 工具、签名和数据

- 实际联网查询 AGP 8.7.3 元数据，下载并校验 Gradle 8.10.1、SDK Platform 29，随后离线复用。Windows 仅解析 Google 目录中的稳定 Windows SDK、Build Tools、NDK 和 CMake 地址。本轮未在 Windows 执行下载安装流程。
- ARM64 JDK 21 包在主机完成校验与解压，未在 Android 启动。默认关闭 AI，补齐流程测试使用受控预测结果，未运行真实 GGUF 模型。版本解析有范围限制，动态 Gradle 脚本需要授信，未承诺任意工具链组合。
- TEST APK 经 apksigner 验证为单签名 v3。zipalign -c -P 16 4 通过。check_apk.py 检查本体与运行时内 95 个 ELF，全部通过静态对齐检查。尚未在 4 KB 或 16 KB 设备运行。
- 0.9.2 共存版和 0.9.3 共用包名 com.yoet.apkforge.arm64.v61.compat701，versionCode 从 902 升到 903，minSdk 28、targetSdk 34。证书指纹及离线操作见 RELEASE.md。交付的签名工具拒绝错误密钥与错误输入，均未生成输出。另用仅供测试的副本绑定测试证书，完成签名和 v3 验签，未用旧私钥测试。
- 原版 8 项发行文件均通过 distribution/0.9.2.sha256 复核，未更新远端发行版。独立源码包包含构建输入和测试代码，不包含用户工程、签名私钥、SDK 缓存或交付安装包。
