# APK Forge 0.9.2 复核报告 · 2026-12-29

基线为 GitHub main 提交 1faf145。核对 0.9.1 正式版 9 个附件的大小和 SHA-256，均与本地发行文件一致。两款旧 APK 的签名证书一致。以下为本轮测试，使用 Linux x86_64、JDK 17、Gradle 8.7、AGP 8.5.2、SDK 34 及 Build Tools 34.0.0。

## 真实构建

对内置 Java 示例生成干净对照和五个故障变体。先用命令行 Gradle 直接构建，再分别通过 Android 引擎的原始脚本模式和桌面 Job 的导入、预检及离线构建流程执行。五个故障工程预期构建失败，测试通过表示诊断正确。两端各有一个正常 APK 构建成功并通过签名验证。下表数字为各自完整日志行号，可能随本机缓存而变。

| 工程 | 判断及源码位置 | Android 引擎 | 桌面 Job |
|---|---|---:|---:|
| good | 构建成功 | 验签通过 | 验签通过 |
| syntax | 找不到名称，MainActivity.java 第 8 行 | 316 | 40 |
| resource | 缺少 string/absent_title，AndroidManifest.xml 第 2 行 | 402 | 54 |
| script | 未识别 missingOption，build.gradle 第 16 行 | 171 | 18 |
| manifest | 缺少 android:exported，AndroidManifest.xml 第 3 行 | 281 | 37 |
| dependency | 离线缓存缺少库，无源码位置 | 209 | 22 |

复查中确认，旧引擎会把 Could not find method 归到依赖下载，导致错误提示与诊断卡片冲突。修正后重跑，Android 测试还检查异常文本不再包含该错误归因。桌面测试读取持久化报告并核对原始日志行。两端检查原始 ZIP 哈希不变。

## 日志和规则

- 使用上述 5 份命令行失败日志、新生成的 Kotlin DSL 语法错误日志和 0.9.1 留存的在线缺失依赖日志，共 7 份失败日志在两端回放。类型和位置符合预期。Kotlin DSL 定位 build.gradle.kts 第 3 行。在线日志仅作回归，本轮没有重新联网解析该缺失版本。
- 另用 38 个已知类别样例和一个未知样例校验两个规则实现。样例逐项通过，不能据此推算任意工程的识别率。另测长日志、重复计数、普通 Kotlin 变量 libs、警告误报、重试、凭据过滤和脱敏摘要。
- 桌面源码和解压后的 Windows 便携包均在 Linux 主机 Python 下运行 35 项测试，无跳过。Node 语法检查通过。Chromium 回放资源错误，实际点击中英文复制按钮并读取剪贴板，核对取消页面无残留。
- Java 主机测试含兼容性、入口与历史、主题语言策略、规则修复、AAPT2 入口、日志诊断。另用临时 PKCS12 对示例 APK 签名并验签，工具对该示例 v1 签名提示 META-INF 下的构建元数据不受保护。下列 0.9.2 发行 APK 采用 v3，未出现该警告。

## 发行物

两版均从新的编译目录执行 :app:assembleDebug，versionCode 902，最低 API 28，非可调试。apksigner v3 验签通过。证书 SHA-256 均为 acd38a6cd1d627d3bffb2491ad66f4a57ece58096dc20ef0408239125879340e，与 0.9.1 一致。每包 95 个 ELF 通过静态检查，内置诊断规则和桌面端逐字节一致。

| 产物 | SHA-256 |
|---|---|
| com.yoet.apkforge.arm64.v61 | 8336647a5687850f70981255661f8d09f89e77bb0c1b685642f6e87d12fecc2d |
| com.yoet.apkforge.arm64.v61.compat701 | 934c89403a86e252dc35b0673c98415cc8fe3fd2ab4f2cb62b0fe30d227d3fa9 |
| Windows x64 ZIP | a69baee554c97e8c2c9dfe654c71b63a9c873c30fd5ea7297077c3fe015a6315 |

## 限制

未在 Android 真机、模拟器或 Windows 原生系统上安装、运行或升级。未验证实际 4 KB / 16 KB 设备。没有复测所有工具链版本、原生项目矩阵或模型推理。分析只读取每行前 1600 字符，桌面存盘上限 32 MiB，超出后另查实时尾部。级联报错、非标准插件及未识别的敏感信息仍需人工核对。复核方法见 BUILD.md，样例和输出在 Verification.zip 的 092 目录。
