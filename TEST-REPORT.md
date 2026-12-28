# APK Forge 0.7.1 测试报告 · 2026-12-28

## 复现与回归

Linux x86_64、Corretto JDK 17、Gradle 8.7、AGP 8.5.2、Android SDK 34。宿主机通过本地转发缓存获取 Google Maven 和 Maven Central 依赖，正式回归使用已缓存依赖离线执行。没有 Android 设备、模拟器或原生 Windows 环境。

- 直接输入原版 APKForge-0.7.0-Source.zip，90,225,050 字节。SHA-256 为 202315cd34c711d9a1fb71a16d43dc024f229d33459847848d7f5feba8efbce8，构建前后相同。
- 旧版在 :app/build.gradle 第 11 行拒绝 ndk 块，另有三条 android.R 系统资源误报。新版规则扫描无新增文件、无上述误报。经 Fileset、Repair、Plan、Engine 实际构建工作副本，不启用原始脚本模式。46 项 Gradle 任务全部执行，输出 0.7.0 APK 通过 v2 验签与 95 个 ELF 对齐检查。详见 verification/self.txt。该产物用于回归，不作为新版交付。
- 独立 Java 样例用 tests/catalog_case.py 添加版本目录，由原始模式导入，32 项任务执行成功。APK 通过 v1/v2 验签，aapt 读出 1.2.71，确认使用了 TOML 中的值。详见 verification/custom.txt。
- Java 测试共输出 48 条 PASS，覆盖 Kotlin DSL 解析、ABI 路径、注释、资源、原始脚本保留、预检、依赖、修复、取消、历史与显示策略。修复测试使用固定预测值，未重跑 GGUF 推理。
- 桌面 Python 测试 25 项通过，Linux 运行新版 repair.jar 扫描 Android 源码没有新增建议。未实际运行 Windows 可执行文件。

## 交付件

- 标准版 46 项任务执行，共存版 12 项执行、34 项已是最新。两包 versionCode 701，minSdk 28，targetSdk 34。两包均经 apksigner 验证 v3，通过 zipalign -c 4 与 95 个 ELF 对齐检查。Gradle 提示部分 API 已弃用，未安装 platform-tools，使用指定的 SDK AAPT2。
- 新测试证书 SHA-256 为 acd38a6cd1d627d3bffb2491ad66f4a57ece58096dc20ef0408239125879340e，无法覆盖旧签名。共存版包名增加 .compat701，名称 APK Forge Compat。
- 未验证 Android 实机安装、低内存自举、手机联网和后台服务。原始脚本模式仅识别顶层应用模块，目标为 assembleDebug 且要求唯一的标准 Debug APK。保留 ZIP 路径、容量、工具运行参数和产物校验。原始脚本有应用权限，独立缓存不提供系统沙箱。
