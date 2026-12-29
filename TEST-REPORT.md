# APK Forge 0.9.0 测试报告 · 2026-12-29

## 客户端交付件

基于公开 main 2a5e2b4 和 0.8.0 Source.zip。在 Linux x86_64、Corretto 17、Gradle 8.7、AGP 8.5.2、SDK 34 和 Build Tools 34.0.0 编译两个 Android 客户端。两次 assembleDebug 通过，构建配置 debuggable=false。沿用上版 ARM64 运行时、原生推理库和 Windows 原生工具，重编 Java 桥，复用已有 Windows CPython。发布工作流还原本地构建产物并独立核验。

| 安装包 | 包名 | SHA-256 |
|---|---|---|
| 标准版 | com.yoet.apkforge.arm64.v61 | c25892a2177c22b8ca815bb7ab7b921d9f7012b548b3ca399abfda551920d370 |
| 共存版 | com.yoet.apkforge.arm64.v61.compat701 | afb3b1da3838cdb1afc1ab5745622e5a03e9488253f252011a313123e6c4f249 |

versionCode 900，最低 API 28。两个 APK 均通过 apksigner v3 验证，证书 SHA-256 与 0.8.0 一致。每包 95 个 ELF 通过 16 KiB 静态对齐，未执行设备覆盖安装、加载和页大小运行测试。

## 宿主机构建

开发过程分批跑真实构建，最终再对 22 组样例重跑预检并对已生成 APK 逐个复验。verification/matrix.txt 记录任务、构建时输入与输出哈希。部分夹具再次生成后 ZIP 时间戳变化，报告使用真实构建日志保留的输入哈希。Gradle 8.7 离线构建使用已预热的真实 Maven 依赖；未将预热过程当作断网首次安装。调试样例部分 META-INF 元数据存在 v1 签名覆盖警告，apksigner 返回成功。

| 样例 | 结果 |
|---|---|
| adt-jar | 通过 · app-debug.apk |
| catalog | 通过 · app-debug.apk |
| classic | 通过 · app-debug.apk |
| compose | 通过 · app-debug.apk |
| flavor | 通过 · app-free-debug.apk |
| java | 通过 · app-debug.apk |
| kotlin | 通过 · app-debug.apk |
| local-aar | 通过 · mobile-debug.apk |
| loose | 通过 · app-debug.apk |
| mapped | 通过 · handset-debug.apk |
| missing | 通过 · app-debug.apk |
| multi | 通过 · mobile-debug.apk |
| native | 通过 · app-debug.apk |
| plugin | 通过 · app-debug.apk |
| sdk30 | 通过 · app-debug.apk |
| sdk31 | 通过 · app-debug.apk |
| sdk32 | 通过 · app-debug.apk |
| sdk33 | 通过 · app-debug.apk |
| sdk35 | 通过 · app-debug.apk |
| sdk36 | 通过 · app-debug.apk |
| site | 通过 · app-debug.apk |
| source-jar | 通过 · mobile-debug.apk |

- SDK 30–36 均生成 APK。AGP 8.5.2 对 35、36 有超出已测试范围的警告。Java Release 另生成未签名 APK 并正确标记，不计入 22 个已验签样例。
- JNI 使用 Linux NDK 26.1.10909125，首轮 CXX1300，修复宿主机 CMake 3.22.1 安装目录后重跑通过。确认包含 arm64-v8a 和 x86_64 的 libmathdemo.so，未运行 JNI。
- 渠道 freeDebug 包名以 .free 结尾。网页 APK 包含 HTML 与 JS，无 .env 和联网权限。未在 WebView 中交互测试。ADT 样例调用 libs/core.jar 方法，source-jar 从源码实际编译库。缺失资源从备份恢复。
- 15 个 Gradle 包用 JDK 17 实际运行 --version，未逐个跑 AGP 工程。24 个可选工具包用 Setup.local 完成校验和导入。见 tools9.log。
- Java 四组程序输出 64 条 PASS 标记，Python unittest 31 项通过。模型修复测试使用受控回调，本次未执行 GGUF 推理。未以合成数据当作推理验证。

## 桌面引擎

Linux 上运行桌面 Python Job。site、paidDebug、映射模块、JNI 和带 unityLibrary 标记的 Gradle 夹具生成已验签 APK。classic 生成未签名 Debug AAB。Windows NDK 与 CMake 官方 ZIP 按 Windows 平台选择，在 Linux 宿主机实际下载、校验、解压并检查入口文件。没有运行 Windows 程序。框架标记用例只验证导出目录识别，未用真实 Flutter、React Native、Unity、Godot、Cordova 或 Capacitor 工程做端到端测试。

## 未验证及限制

未连接 Android 设备或原生 Windows，未测 4 KB / 16 KB 设备、SAF、安装升级、手机工具下载、低内存压力、跨平台 UI 和真实模型。JDK 11/21 自动下载、多版本断点续传及动态脚本需要进一步实测。手机端固定 JDK 17，未集成手机 NDK 或框架 SDK。智能回退仍需信任授权。Gradle 脚本不在独立系统沙箱中，能访问宿主权限范围内的资料和网络。未提供最初出错工程的第 11 行，无法断言该工程已通过。
