# APK Forge 0.7.0 预览版验收记录

2026-12-27 · Linux x86_64 宿主机，JDK 17、Gradle 8.7、AGP 8.5.2、SDK 34、NDK r27c。附件和源码 verification 目录包含实际输出。

| 项目 | 结果 | 范围 |
| --- | --- | --- |
| Android 应用 | 通过 | assembleDebug 成功。最终增量构建 46 项任务，11 项执行、35 项最新。编译器提示使用了弃用 API。 |
| 最终 APK | 通过 | 包名 com.yoet.apkforge.arm64.v61，版本 700，minSdk 28，targetSdk 34，zipalign 和 APK v3 验签通过。运行时 SHA-256 与基线一致，95 个 ELF 的 LOAD 对齐检查通过。 |
| 0.6.2 覆盖安装 | 不兼容 | 旧证书摘要 29dcc0d3323a2b8dd1e5228b66e83170f4742267dd984cc1650938cc28e4f485，新证书摘要 2bc3f01fd1906a4ad185a5538022cc260a8bc6323d6c285831e0ebc9b291bb11。旧私钥不可用。 |
| 模型推理 | 宿主机通过 | 两个官方 GGUF 校验通过，llama.cpp CPU 原生程序真实返回 Morning Garden 和 Good morning!。不代表手机或 Windows 性能。 |
| 缺失工程样例 | 宿主机通过 | 单 Activity 缺少清单、配置与字符串。首次 0.5B 原样复述资源名，已调整过滤与提示词。最终输出 Welcome!。补齐副本通过 Plan、真实 Gradle assembleDebug 32 项任务及 APK 验签。未运行生成应用。 |
| Android JVM 测试 | 通过 | URL 限制、模拟 Range 响应、错误哈希清理、拒绝覆盖和越界、拒绝危险表达式与空实现、取消、重试上限、历史清理、滑动策略、AAPT2 入口。 |
| Windows 桌面后端 | Linux 通过 | Python unittest 25 项通过，含桥接模块、预检差异重放和边界检查。Windows x64 EXE 已交叉编译，CPython 嵌入包按固定摘要验证。 |
| 桌面界面 | Chromium 通过 | 两种语言、深浅色、宽度 320–1280、减弱动画、导入预检、JSON 导出、构建授权和拒绝不支持工程。 |

## 未完成的验证及边界

没有连接 Android 真机，也没有运行 Windows 系统。未验证安装、Android 隔离服务和文件描述符传递、Windows 原生推理、手机断网续传、自定义模型兼容、实际设备内存峰值或手势手感。普通 Gradle 依赖由 Gradle 自行缓存，不能保证每一个 Maven 文件都有独立的续传与固定哈希。模型和工具包使用独立文件校验。未做完整生产安全审计。

本版仅尝试受限的增补，不承诺恢复任意业务逻辑或原始美术。模型生成仅限基础值资源、简单数值类或接口。Gradle 和清单使用受控模板。类生成只处理部分显式导入。构建日志反馈范围有限。Android 网络异常最多自动重试一次，生成最多四次调用。没有泛化的编译错误自主修复循环。桌面端不支持自定义模型，未验证任意工程的端到端构建。
