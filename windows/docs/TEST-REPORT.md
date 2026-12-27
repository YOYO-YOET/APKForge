# APK Forge 0.1.0 验收报告

测试日期为 2026 年 12 月 26 日，北京时间。执行环境为 Debian 13 x86_64、Python 3.12.16、OpenJDK 21.0.13.1、Gradle 8.7、AGP 8.5.2、Kotlin 插件 1.9.24、Android API 34、Build Tools 34.0.0。

## 结果摘要

7 类项目加 1 个 Release 分支的行为符合本轮预期。实际得到了 3 个调试签名通过的 APK 和 1 个未签名 Release APK。另有 2 个预期构建失败和 2 个分析阶段拦截。每次使用独立目录，验收脚本比较了输入 ZIP、导入副本与运行前原件的 SHA-256。

| 用例 | 结果 | 耗时 | 证据 |
| --- | --- | ---: | --- |
| Java / Groovy | Debug 通过 | 39.73 秒 | :app，41 个任务，8,806 字节 |
| Kotlin / Kotlin DSL | Debug 通过 | 52.03 秒 | :app，43 个任务，798,066 字节 |
| 多模块 | Debug 通过 | 31.67 秒 | :mobile 引用 :core 库，64 个任务，9,516 字节 |
| Flutter 特征工程 | 分析时拦截 | — | 识别 pubspec.yaml 及内层 Android 工程，无脚本执行 |
| 缺失构建环境 | 检查失败 | 0.01 秒 | 隔离环境缺少 Gradle 8.7、API 34 和 Build Tools 34.0.0，保留日志 |
| 不存在的 Maven 依赖 | 解析失败 | 33.42 秒 | 标明 com.example.forge:does-not-exist:0.0.987654，未生成 APK |
| 普通 Python 源码 | 分析时拦截 | — | 找不到 Android 工程，无构建任务 |
| Java / Release | 未签名 | 28.87 秒 | 52 个任务，2,296 字节，不可直接安装或发布 |

上述耗时取自一次完整回归，包含解压、分析、Gradle 与产物检查，工具及部分依赖缓存已预热。不能用作全新电脑首次构建的性能承诺。机器可读记录见 [acceptance.json](acceptance.json)。

## 实际执行与复核

1. 从 Android 官方仓库安装 Platform 34 和 Build Tools 34.0.0，下载量分别为 63,180,081 与 61,224,257 字节。从 Gradle 官方源下载 8.7 二进制包 134,184,980 字节。三项均经工具校验、安装并用于回归。Temurin 17 Windows x64 包经官方 GitHub 发布元数据定位，实下载 191,150,540 字节，SHA-256 通过，检查到 java.exe 与 javac.exe。该 Windows JDK 未执行。
2. 先用真实 Gradle 生成 Wrapper 并构建基准工程，再把七类输入作为独立压缩包交给软件的 Job 入口。Gradle 运行前提取原始 Wrapper 版本。没有使用预制 APK、伪日志或模拟任务。测试代理只写入临时 Gradle 配置，未打入发行包。
3. 逐个重新读取全部 APK 的 ZIP、AndroidManifest.xml、classes.dex、CRC 和 SHA-256，调用 aapt 与 apksigner 复核。三个 Debug 包名依次为 example.forge.demojava、example.forge.demokotlin、example.forge.demomulti。均为版本 1.2.0（7），最低 API 23，目标 API 34，无原生 so。对调试包的临时副本添加文件后，签名验证失败并被工具拒绝。未修改交付 APK。
4. 22 项单元与接口测试通过。覆盖路径穿越、设备名、ZIP/TAR 链接、大小和数量限制、重复路径、解压炸弹、目录导入、TAR 相对路径、版本目录、模块和框架识别、错误分类、日志过滤、禁止未授权脚本、超时终止、回环接口鉴权和沙箱配置。
5. 在 Linux Chromium 158 实测桌面与 390 像素布局、真实文件夹导入、Flutter 拦截、Java ZIP 导入、信任开关、预热缓存下离线构建、下载并比对 SHA-256、历史重建、取消和清理。界面最后一次离线 Java 构建耗时 22.5 秒。浏览器测试使用独立的调试证书，文件哈希与命令入口回归可以不同。
6. 修复记录包含测试代理和信任链配置、初始 Kotlin 样例的 JVM 目标冲突，以及错误依赖被普通 JDK 日志误分类。最终完整回归已包含诊断修复。之后补充 TAR 的 ./ 前缀、沙箱入口和清理操作，复跑了单元测试与浏览器流程。

## 限制

- 未在 Windows 或 macOS 原生系统上运行。尝试 Windows 兼容层时遇到底层套接字限制。Windows 便携包只做归档、路径、运行库和模块检查。Windows Sandbox 仅检查生成配置。GitHub Actions 配置未在远端执行。
- 未在实体手机或模拟器安装启动，未验证发布者证书、商店上架、NDK、复杂变体、非标准输出和跨平台框架编译。Flutter 为自建识别夹具，只用于验证外层识别优先于内层 Gradle。
- 本轮 SDK 没有安装 platform-tools。日志出现对应警告，未妨碍 APK 打包。Gradle 依赖图预检触发配置期解析提示，未来版本可将其移到专用任务。
- 证据包中路径替换为本地占位路径以去除机器信息，时间、错误、任务计数、APK 字节和校验值保留。
