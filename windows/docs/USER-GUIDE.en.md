0.9.2 · After a failed build, see What went wrong in the result. Check the suggested file and line first. The build.log line is separate from the source line. Copy safe summary includes only built-in text and counters. Check full reports and logs for paths, code and credentials before sharing. Analysis runs locally without a model.

0.9.2 · Smart mode requests approval before running original scripts. Quick accepts managed declarations only. Full inspects trusted scripts directly. AI excludes original scripts. Type a flavor such as free or freeChina and retest before building. On mobile select one output for split APKs.

Build environments lets you install or remove individual packages. Android uses JDK 17 and offers 15 Gradle distributions, SDK 30–36 and five Build Tools versions. Availability does not imply successful device tests. Review scripts before granting access to app files and network. Offline mode only affects dependency resolution and tool downloads.

Use one index.html with public assets beneath it. The offline template enables JavaScript without requesting Internet permission. Only common web assets are included. Keep private files and confidential JSON out. Editing index.html changes the generated application ID. Backends, Node builds and native bridges are outside this template. Legacy single-manifest projects may use JAR, AAR and ABI-specific prebuilt libraries in libs.

Windows can build existing Android Gradle exports. Set FLUTTER_ROOT for Flutter. Prepare framework dependencies and exports first for React Native, Cordova, Capacitor, Unity and Godot. APK Forge does not install these frameworks or run npm install.

# APK Forge 0.4.0 User guide

## Getting started
On desktop, extract the Windows x64 ZIP and run Start.cmd (Python included); on Linux/macOS run start.py with Python 3.11+. On Android install the ARM64 APK and allow at least 3 GiB of free space. Sources, caches and results are handled locally by default; repositories see requests for tools and dependencies.
1. Import a source and wait for its preflight report. It covers the archive, root project, versions, tool availability, storage and pending dependencies. Static inspection runs no project scripts.
2. Review missing items. On desktop select matching JDK/SDK/Gradle; supported missing tools can be downloaded. On Android use Prepare & check or import official tool ZIPs. Accept the SDK license before downloading the SDK.
3. After project structure passes inspection, authorize a trusted project for a real build. Both apps recheck the SHA-256 of the same archive; missing tools can be prepared and rechecked. Gradle resolves dependencies and actually compiles the project. Offline mode needs existing caches and cannot restrict scripts from using the network independently.
4. Review real logs, exit status and APK signature/hash. Export APKs, logs and reports on success. On failure, fix the copy or tools and retest using the reported error. Retain original source. Never treat an unsigned Release APK as an installable release.

## Supported sources
Desktop accepts ZIP, TAR, TAR.GZ/TGZ and local folders, up to 512 MiB. It recognizes nested Android Gradle Groovy/Kotlin DSL projects with multiple application/library modules. Valid settings.gradle(.kts), build.gradle(.kts), an application plugin and Android project are required. Match Gradle/AGP/JDK/SDK to the project's original versions. Dynamic configuration recognition has limits; unknown plugins, NDK and complex variants require extra tools and real tests. Debug and Release using existing signing configuration may be attempted.
Android accepts ZIP up to 192 MiB, 384 MiB extracted, 80 MiB per file and 20,000 entries. Fixed Gradle 8.7, AGP 8.5.2, compileSdk 34, Build Tools 34.0.0, JDK 17 and Kotlin 1.9.24. Supports one application with top-level library modules, Java/Kotlin, fixed Maven coordinates, project dependencies, standard src/main/AndroidManifest.xml and resources. Only a restricted declarative Groovy/Kotlin DSL subset; buildSrc, version catalogs, custom scripts, unknown plugins, AIDL/NDK, Release signing, multiple variants and Flutter are rejected or unsupported. Android ARM64 (minSdk 28); Android 17/16 KiB kernels still require device testing.

## On your phone
Choose a ZIP or sample under Project. Task opens automatically with modules, declared dependencies, free space and tool files. Tools lists the three packages and missing sizes. Prepare online or import the ZIPs manually. Return to Task and retest to refresh the source report after setup. Select Prepare & build and confirm trust. After success, select Save APK… or use History to export prior reports and logs. Settings includes appearance, language and legal notices.
Initial tool archives total 258,589,318 bytes, plus plugins and dependencies. Connect first to populate the cache. Release APKs can be signed separately. This version installs separately and does not inherit previous caches or debug keys. Review logs for sensitive data before sharing.
## Layout and test states
A typical project contains settings.gradle(.kts), build.gradle(.kts), app/build.gradle(.kts), app/src/main/AndroidManifest.xml and app/src/main/java/ or kotlin/. Declare library modules in settings too. Enclosing folders are allowed. An APK alone, extracted resources cannot be built as Android source.
Desktop checks minimum Gradle versions for AGP 7.0–7.4, 8.0–8.13 and 9.0. These are inspection rules only. The regression baseline is Gradle 8.7, AGP 8.5.2, JDK 21, SDK 34, Build Tools 34.0.0 and Kotlin 1.9.24. Offline multi-module builds can map com.android.library 8.5.2 to the same AGP version, with cached dependencies still required.
PRESENT indicates detected files, PENDING awaits execution, MISSING indicates an absent item, FAILED indicates an actual failure and PASS applies only to that check. Preflight runs no project code. Actual builds verify dependencies, compilation and signatures. Results apply only to tested samples and environments.
## Compatibility matrix
| Scope | Desktop Linux x86_64 | ARM64 user-mode emulation (0.2.0) | Android 17 device |
|---|---|---|---|
| Java · AGP 8.5.2 / API 34 | Tested | Artifact and single-use JVM exit tested | Pending |
| Kotlin 1.9.24 / Kotlin DSL | Tested | Incomplete | Pending |
| Java multi-module | Tested | Signed artifact; old process exit hung | Pending |
| Missing dependency, invalid archive | Tested (expected failure) | Not accepted | Pending |
| Flutter, React Native, Unity | Build not promised | Unsupported | Unsupported |
| 16 KiB ELF alignment | N/A | Static check passed | Dynamic test pending |

ARM64 evidence is from 0.2.0. A UI update does not increase compatibility. Native Windows/macOS execution and Android installation, permissions, networking and SAF export still require platform testing.

## Extending compatibility
Create a minimal reproducible fixture for each new version or framework. Record ZIP SHA-256, tool versions, dependencies/network, commands and full logs. Fill missing tools first and retain project versions. Update the matrix only after real build, APK signature verification, regression tests and target-platform execution pass; otherwise keep Pending. Reports record test layer, version combination, checks, errors, repair, retest, artifact hash and unverified scope.

## Theme and navigation
Settings switch light, dark, system and Chinese/English. The desktop dock uses one static translucent frosted surface, inner highlight, subtle shadow, rounded corners and a selected capsule. Solid fallback, reduced motion and high contrast are supported. Android uses rounded capsules without continuously capturing the background to reduce rendering load. Raw compiler output retains its original language.
