# APK Forge 0.3.0 验收与视觉说明
2026-12-27（北京时间）

## 视觉
桌面使用统一色板，黑/白/系统三种主题、圆角卡片、线性图标、固定底部悬浮胶囊。导航只使用一层静态 backdrop-filter: blur(14px) saturate(135%) 及淡边框、高光、阴影；选中胶囊为高对比色，hover 与 press 用短时颜色或 transform，不渲染持续动画。浏览器不支持模糊、偏好高对比或选择实色时自动/主动降级为实色；prefers-reduced-motion 禁用动画/过渡。截图取自真实 Chromium；没有测量帧率，不承诺设备性能。
Android 原生主题使用同一语义配色、胶囊按钮和系统触摸 ripple，设置持久化，独立帮助/法律页。Android 版不使用实时背景采样，桌面玻璃效果不冒充 Android 原生系统模糊。

## 实际验收 / Actual verification

环境：Linux x86_64 云端、JDK 21、Gradle 8.7、AGP 8.5.2、API 34、Build Tools 34.0.0。真实 Chromium；Android 端的独立预检逻辑在 JVM 实际执行。没有连接 Android 真机，未运行 Android UI 与本机完整构建；Windows 原生及 macOS 也未验收。

| 测试 / Test | 结果 / Result |
|---|---|
| 桌面 Python 单元 / Desktop unit tests | 22/22 PASS |
| Chromium UI | 黑白、英文、持久化、玻璃/实色、窄屏、帮助/法律、导入报告、构建门禁 PASS |
| Java 工程真实构建 | PASS: 41 Gradle tasks, 31.64s, signed APK |
| Kotlin 工程真实构建 | PASS: 43 Gradle tasks, 41.19s, signed APK |
| 多模块初测与联网重试 | FAIL: library 8.5.2 plugin marker inaccessible/missing |
| 多模块补齐后受控复测 | PASS: 64 Gradle tasks, 28.1s, signed APK |
| 缺失依赖 / Missing dependency | PASS: expected failure + diagnosis |
| 普通 ZIP / Invalid project | PASS: blocked |
| Flutter | PASS: explicitly blocked, not supported |
| 缺 SDK | PASS: expected failure |
| Android 预检逻辑 | 6/6 PASS (Java, Kotlin, multi, bad dependency, plain, bilingual labels; no build on Android) |
| Android 安装包 / Application APK | Gradle assembleDebug success, signature v2 verified, ARM64, 94 ELF static alignment checks passed |
| Android 17 OPPO K15 Pro | NOT TESTED |
| Windows portable native launch | NOT TESTED |

首轮 7 项场景 6 项符合预期。多模块因离线缓存缺少 com.android.library 插件标记失败，联网重试仍失败。官方 Google Maven 插件标记 POM 明确依赖 com.android.tools.build:gradle:8.5.2；测试专用 init script 将同版本插件映射到已经缓存的官方模块。没有改动原项目、插件版本或生产代码。该受控复测生成真实验签 APK；默认仓库解析缺失仍未解决，不能说默认环境 7/7 通过。脚本和原始失败日志随附。

First pass: six of seven scenarios behaved as expected. The multi-module build initially failed, and repository retry also failed, because the library plugin marker could not be resolved. The official marker POM maps to the same AGP 8.5.2 artifact; a test-only init script used that exact cached module. The controlled rerun produced a signed APK, without changing the source or production adapter. Default marker resolution remains unverified. Real Chromium exercised the desktop UI; Android was built and statically inspected on Linux, not installed or run on a phone.

## 安装包 / App artifact

- APKForge-0.3.0-arm64.apk, 60,947,957 bytes
- Package: com.yoet.apkforge.arm64.v3, version 0.3.0 (300), minSdk 28, targetSdk 34
- SHA-256: 8072969fdd54609c34f31821d7e64c09020a98a982d788d7f0bc0df30c9c0a5b
- Debug certificate SHA-256: 0fd12e3d9c03ea922169ecae18e25d66ef6c6d9fc4c8bee6adcabc479e5f3f70
- 0.2.0 与 0.3.0 使用不同调试证书，采用独立包名避免覆盖旧数据；缓存相互独立。Separate package to preserve old data; caches are separate.
- 94 ARM64 ELF entries passed static alignment; this is not proof of Android 17 dynamic compatibility.

## 实机复验 / On-device checklist

1. 在 OPPO K15 Pro 安装 APK；切换中英文、黑白、系统主题，退出再打开确认持久化。
2. 导入内置 Java/Kotlin/multi 样例，先导出预检报告；确认缺失项和待解析状态。
3. 准备官方工具链并构建，观察真实下载、日志、取消与异常；每个样例需保存产物/日志/报告并确认签名和 SHA-256。
4. 导入无效 ZIP 和缺失依赖样例，应拒绝或失败，不能产生虚假成功。验证 SAF 导出、16 KiB 内核适配、前台服务权限与系统后台限制。
5. 按证据更新兼容矩阵，未测试版本继续标为待测。
 
Install on the target phone, verify language and theme persistence, run preflight and build for the included Java/Kotlin/multi samples, export APKs and logs, validate hashes and signatures, exercise cancellation and expected failure cases, and verify SAF and Android execution restrictions. Extend the matrix only with recorded evidence.

## 开源对应源码 / Corresponding source
0.3.0 使用未改变的 OpenJDK 二进制归档。对应 GPL/Classpath Exception 源码包仍为 APKForge-0.2.0-OpenJDK-Sources.zip，已在资料库内；分发时应同时提供该源包及原许可。The OpenJDK runtime is unchanged; distribute its corresponding source and notices along with the APK.
