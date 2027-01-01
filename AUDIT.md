> **0.9.4 Android 热修复（当前发行）**：见 [本次修复与发行报告](HOTFIX-0.9.4.md)。当前 APK 已按 0.9.3 新发行证书签名。以下 0.9.3、TEST、旧证书和桌面发行记录均为历史资料，不应当作为当前签名说明。

# APK Forge 0.9.3 共存版审计与构建记录

本次范围为 Android 的源码导入、工具下载、Gradle 执行、产物选择、日志、签名流程和桌面逻辑回归。未做全量安全认证。原始源码 ZIP 的 SHA-256 为 cb3e736193afdfb521074fb76d2a2abae3ac5dc26181aacbb8799c9ca139e7fe。

## 审计修改
- Engine 与 MainActivity 在验证未签名 APK 时保存摘要。用户选择密钥后复制出临时快照，签名前再比对摘要，仅签署匹配的快照。减少选文件期间误签已变化产物的风险。此项已编译，未做手机交互测试。
- Job 对以空格分隔的常见签名参数及 Bearer 值增加脱敏。五条新增回归通过。脱敏规则无法覆盖任意项目自定义的输出，分享日志前仍须检查。
- ModelStore 在恢复下载前校验已达到目标字节数的缓存，直接复用匹配内容，丢弃错误内容并重新请求。新增两条本地回归通过。

## 复验
- Linux x86_64，JDK 21，Gradle 8.9，AGP 8.7.3，compileSdk 35，Build Tools 34.0.0。构建时通过外部初始化脚本将 Android 应用插件映射到同版本官方模块。依赖准备后离线 clean、assembleRelease、lintVitalRelease 成功。
- Android 主机脚本输出 138 条 PASS（含重复断言），Windows Python 逻辑测试 35 项通过。未在 Windows 原生环境运行。
- ARM64，minSdk 28，targetSdk 34，com.yoet.apkforge.arm64.v61.compat701，versionCode 902 → 903。APK ZIP CRC、zipalign -c -p 4、内置运行时摘要及 95 个 ELF 的 16 KiB 静态对齐检查通过。
- 未签名 APK 共 62147275 字节，SHA-256 为 729aedc9c75d2bbcebb6e4df0554de86f7ac34500bd4c7061a5ff170ba2f752d。未签名产物不能安装。
- 对旧版 0.9.2 共存 APK 实际验签得到证书 SHA-256 acd38a6cd1d627d3bffb2491ad66f4a57ece58096dc20ef0408239125879340e。离线签名器绑定该指纹与本次 APK 摘要。尚未完成原密钥签名、真机覆盖安装、16 KiB 设备加载或本地模型推理验证。

## 保留的限制
原始 Gradle 脚本可访问应用权限范围内的数据和网络。静态检查、摘要复核和离线模式都不提供脚本隔离，仅运行已审核工程。手机仍不支持 externalNativeBuild，多个拆分 APK 仍需额外处理。旧版 TEST 构建的记录见原测试报告，其证书不适用于本次发布。
