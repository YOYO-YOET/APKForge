# 第三方组件

应用自有代码按 MIT 提供。Gradle Wrapper 和发行版 8.9、Android Gradle Plugin 8.7.3、apksig 8.5.2、Kotlin 插件 1.9.24 使用 Apache-2.0，插件和 Gradle 发行版由使用者下载。Gradle 的附加条款及通告见 licenses/LICENSE、NOTICE。Google SDK 单独下载，遵循 Android SDK 许可。

APK 中的 OpenJDK 17.0.21.1 来自 Termux 软件仓库的 Bionic 构建，GPL-2.0，具体文件的 Classpath Exception、例外及第三方通告在 arm-runtime.zip 的 jdk/legal。对应源包 APKForge-OpenJDK-Sources.zip 包含 jdk17u、Termux 打包配方和补丁、JLI 启动源码与 apksig 源码。分发二进制时请同步保留对应源码和许可。OpenJDK 作为独立进程运行，已裁减桌面功能和 jmods。公共 CA 信任库由 ca-certificates-java 提供，基于 Mozilla CA 集合。

tools/termux-lock.json 列出 https://packages.termux.dev/apt/termux-main/ 下原始包路径、版本、SHA-256 与主页。该仓库可能滚动更新。源码交付已包含实际使用的运行时文件。无需安装 Termux 应用。

| 组件 | 许可或来源 |
| --- | --- |
| AAPT2 16.0.0.4-4 | AOSP / termux/android-build-tools，Apache-2.0，依赖另列 |
| abseil-cpp 20260817.0 | Apache-2.0 |
| libprotobuf 36.2、utf8_range | BSD-3-Clause、MIT |
| libc++ 30 | Apache-2.0 with LLVM exceptions |
| libandroid-shmem、libandroid-spawn | 随附 BSD 系列文本，spawn 由 NDK 重编 |
| libexpat、fmt、libpng、zlib | MIT、MIT、libpng、zlib |

精确条款按 licenses/ 及 JDK 内各组件文本执行。Android NDK r28c、Linux JDK 21、QEMU 和 Android 15 系统库仅用于开发或验收，不把模拟器镜像打进 APK。Gson 2.10.1 仅为验收样例依赖。

## 0.7.0 端侧推理

- ggml-org/llama.cpp b5046，MIT。保留 native/LICENSE.llama.cpp，完整上游归档哈希 694c69e7975a5950797e068d896c1fbafc45269c03164a64ae49754273eb5e4d。原生桥接源码在 native/infer.cpp。
- Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF 和 Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF，官方 Q4_K_M，Apache-2.0。可选联网下载，未重新分发模型权重。版本、下载路径、长度与预期摘要在 ModelStore.java。自行导入的 GGUF 遵循其独立许可。
- Windows 客户端用 LLVM-MinGW 20241217 交叉编译，许可随 windows/native 分发。CPython 嵌入版保留 runtime/LICENSE.txt。Android 用 NDK r27c 静态链接 libc++，见 licenses/libcxx.txt。

## 0.9.3

org.tukaani:xz:1.10 用于解压可选的 ARM64 JDK 21 工具包。SHA-256 为 95c63c1a55b22dd6453890a419cc1a640f790bbf7d8ae82db1e30aefefb08888。许可证 0BSD，详见 https://tukaani.org/xz/java.html 。可选 JDK 21 来自 Termux，按需下载，未包含在发行包中。
