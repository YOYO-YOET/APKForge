> **0.9.4 Android 热修复（当前发行）**：见 [本次修复与发行报告](HOTFIX-0.9.4.md)。当前 APK 已按 0.9.3 新发行证书签名。以下 0.9.3、TEST、旧证书和桌面发行记录均为历史资料，不应当作为当前签名说明。

# 0.9.3 共存版安装说明

| 字段 | 0.9.2 Compat | 0.9.3 |
|---|---|---|
| 包名 | com.yoet.apkforge.arm64.v61.compat701 | com.yoet.apkforge.arm64.v61.compat701 |
| versionCode | 902 | 903 |
| 最低 API / 目标 API | 28 / 34 | 28 / 34 |
| 签名 | 原证书 | TEST 独立测试证书，UNSIGNED 等待原证书 |

旧证书 SHA-256 为 `acd38a6cd1d627d3bffb2491ad66f4a57ece58096dc20ef0408239125879340e`。

TEST 证书 SHA-256 为 `36a973f8104b7bf1619bc4ea32613a8564d812c75cb717d50071261656f63946`。

## 保留旧版数据

请勿卸载旧版、清除存储或拿 TEST 包尝试覆盖。卸载可能造成工程历史、签名密钥及应用私有文件丢失。TEST 只适用于尚未安装该包名的测试设备，将来也无法直接切换到原签名版。没有旧私钥时，请等待持有者签署正式包。旧 APK 和证书指纹不能代替私钥。

## 持有 0.9.2 共存版原密钥时

1. 在自己的电脑上核对 SHA256SUMS.txt。准备配套的 UNSIGNED.apk 和 OfflineSigner.jar。建议先导出重要记录和密钥备份。
2. 安装桌面 JDK 17。双击 JAR 或执行 `java -jar APKForge-0.9.3-OfflineSigner.jar`。
3. 选择未签名包和原 JKS / PKCS12，输入密钥库密码。私钥密码相同时第二栏留空。全程在本机处理，无需上传密钥或密码。
4. 工具核对未签名包摘要与原证书，生成 APKForge-0.9.3-Compat-arm64.apk 后执行 v3 验签。已有同名文件时停止。把生成的包复制到手机并使用系统安装器更新。若系统不允许更新，请停止并保留原安装。
5. 签名后先在备份设备上检查原有项目、历史、设置和构建密钥，确认无误后再用于日常设备。本次没有原密钥，未执行真实覆盖安装。

交互式终端也可运行 `java -jar APKForge-0.9.3-OfflineSigner.jar input.apk original.jks output.apk`，按提示输入密码。工具只接受配套未签名包。自行重编后按 BUILD.md 重新生成绑定的 JAR。

## Windows

便携版请完整解压后运行 APKForge.exe。安装版使用当前用户的版本独立目录。两者默认共用用户目录下的 .apkforge 工作区。Windows 启动器和安装程序未做 Authenticode 发行者签名，使用前请核对文件摘要。

**English** — Keep 0.9.2 installed. TEST will fail to update it. On a trusted computer with JDK 17, open the offline signer, choose the matching unsigned APK and original Compat keystore, then enter the passwords locally. Only install the verified output. Actual in-place migration has not been tested.
