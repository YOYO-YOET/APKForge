# APK Forge 0.4.0 · 验收记录 / Verification
2026-12-27 · Linux x86_64 · OpenJDK 21 · Gradle 8.7 · AGP 8.5.2 · SDK 34 · Build Tools 34.0.0 · Kotlin 1.9.24

## 范围 / Scope
本轮实测在 Linux 上执行。手机构建引擎使用 Linux JDK/AAPT2 与同一套 Java 源码，未启动 Android 应用。真实 Chromium 只用于桌面 UI。Windows x64 包通过 ZIP 校验，未在 Windows 上运行。没有在 OPPO K15 Pro 或 Android 17 模拟器上验收。下表中的通过含符合预期的拒绝或报错。
All execution took place on Linux x86_64. The mobile host harness uses the shared Java build engine with Linux JDK and AAPT2. Android installation, ARM64 execution, Windows launch, Android UI and device performance remain unverified. Expected rejections count as passing negative tests.

| 范围 / Suite | 实测 / Observed |
|---|---|
| Python 单元测试 / Units | 23/23, including rejection of untested and replaced sources |
| Chromium / Desktop | Theme, language, saved preferences after local storage reset, reduced motion, high contrast, blur fallback, navigation clearance 320/360/390/768/1280px, legal page, source report, JSON download passed |
| Chromium / End-to-end | Folder import, Flutter rejection, trusted Java build, download with SHA-256 check, history, cancellation and cleanup passed |
| 桌面构建 / Desktop jobs | 7/7 expected outcomes after fix. Multi 19.98s, Java 21.03s, Kotlin 37.03s, all signed. Missing dependency, missing SDK failed as expected. Plain and Flutter blocked. |
| 手机预检 / Mobile preflight on JVM | 7/7 checks across five archives, language and launcher inventory. Missing native files intentionally simulated with empty folder. |
| 手机构建引擎 / Mobile engine on host | 16/16 expected outcomes. Signed Java, Kotlin, multi, Gson 2.10.1, legacy. Expected issues: plain, invalid, Flutter, unsupported script, traversal, duplicate, expansion limit, API mismatch, cancellation, missing dependency, broken Java. |
| 安装包 / App APK | Gradle assembleDebug, v2 signature, zipalign -c 4, 94 static ELF alignment checks passed. No on-device conclusion. |

## 修复记录 / Regression
首轮桌面 6/7。多模块离线缺失 com.android.library 插件标记。按 Google Maven 标记的 POM，将 8.5.2 精确映射到缓存的 com.android.tools.build:gradle:8.5.2。先用测试脚本验证，再写入两端离线多模块适配器。桌面仅在目标缓存中缺少该 POM 且有同版本 AGP JAR 时启用。移除测试脚本后重新运行七项桌面回归，均符合预期。未修改用户源码及版本。未验收首次在线解析或任意其他 AGP 组合。
Initial desktop run had one missing library plugin marker. An isolated retry confirmed the same-version mapping specified in the marker POM. The offline multi-module adapters now implement that exact mapping. All seven desktop cases were rerun without the test init script. This requires a populated cache and does not establish online or other-version support.

## 视觉 / Visual behavior
桌面玻璃底栏独立预留空间，单层静态 14px 模糊、内高光和阴影，选中胶囊通过 transform 移动。键盘焦点有描边。高对比、低透明偏好或不支持时使用实色，可在设置中手动关闭模糊。减少动效偏好会关闭过渡。手机采用四个原生标签、触摸涟漪和轻量切换，无实时背景采样。未测帧率。
Desktop reserves space for one translucent dock with static blur, highlights and a moving selection capsule. Solid fallback supports user settings, high contrast and unsupported browsers. Reduced motion disables transitions. Android uses native tabs, ripple and lightweight movement. Frame rates were not measured.

## 安装与下一轮 / Device checklist
APKForge-0.4.0-arm64.apk · com.yoet.apkforge.arm64.v4 · versionCode 400 · minSdk 28 · targetSdk 34
SHA-256 2fd0c7a45bfc0b290375af9871fb2397dcd656923c16a8e8aa37190ca85ed5da
使用新调试证书，独立包名保留原数据，工具缓存与调试密钥不共享。先在手机选择项目 → 内置测试工程 → Java。记录版本、ABI、页大小与可用空间，切换主题和语言后重启。导出预检，检查缺失量，准备环境并自检。确认信任后构建 Java、Kotlin、多模块；验证导出与安装、签名和哈希。再试取消、无效 ZIP、缺失依赖。用 TEST-TEMPLATE.md 记录，确认目标平台真实通过后再扩矩阵。
This debug build installs separately with its own keys and cache. On hardware, verify startup, preferences, native process permissions, 4/16 KiB runtime behavior, downloads, offline use, sample builds, cancellation, failure reports, SAF export and installation. Record evidence using TEST-TEMPLATE.md before extending compatibility.

## 证据 / Evidence
Verification.zip contains desktop runs before and after the fix, screenshots, browser test records, host build logs, preflight reports, signature inspection and hashes. Mobile negative tests use controlled fixtures. Logs retain original compiler language. Only run trusted builds. Desktop process permissions and mobile shared app UID are not independent sandboxes.
