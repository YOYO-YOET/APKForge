0.9.2 · After a failed build, see What went wrong in the result. Check the suggested file and line first. The build.log line is separate from the source line. Copy safe summary includes only built-in text and counters. Check full reports and logs for paths, code and credentials before sharing. Analysis runs locally without a model.

0.9.2 · Smart mode requests approval before running original scripts. Quick accepts managed declarations only. Full inspects trusted scripts directly. AI excludes original scripts. Type a flavor such as free or freeChina and retest before building. On mobile select one output for split APKs.

Build environments lets you install or remove individual packages. Android uses JDK 17 and offers 15 Gradle distributions, SDK 30–36 and five Build Tools versions. Availability does not imply successful device tests. Review scripts before granting access to app files and network. Offline mode only affects dependency resolution and tool downloads.

Use one index.html with public assets beneath it. The offline template enables JavaScript without requesting Internet permission. Only common web assets are included. Keep private files and confidential JSON out. Editing index.html changes the generated application ID. Backends, Node builds and native bridges are outside this template. Legacy single-manifest projects may use JAR, AAR and ABI-specific prebuilt libraries in libs.

Windows can build existing Android Gradle exports. Set FLUTTER_ROOT for Flutter. Prepare framework dependencies and exports first for React Native, Cordova, Capacitor, Unity and Godot. APK Forge does not install these frameworks or run npm install.

0.9.2 offers Debug and Release APK and AAB. Retest after switching.  Original scripts require trust and cannot run in AI mode. Scripts can access and upload private data even offline. Sign unsigned Release APKs via PKCS12 after building. Use project signing or an external signer for AAB.

0.9.2 uses a different test certificate. No in-place update from 0.7.0. Uninstalling may remove private data and keys. Enable repair under Tasks, choose a model and retest. Review changes or discard before building. Without a model only rules run. Isolated local inference may suggest incorrect additions.

# APK Forge 0.9.2 User guide

## First launch and local history
Review the risks on first launch. Open the full notice if needed. Check the box and confirm to see release notes, or decline to exit. Android SDK terms and build authorization remain separate. Reopen announcements from the bell or Settings.
Open History and filter by All, APK, Logs or Reports. Tap a file to export it, tap its bin to delete it, or delete all items in the selected category. Check the size and count before confirming. Source ZIPs, exports, signing keys and tool caches are kept.

## Missing libraries
Try Built-in samples → Missing JAR · compile Java sources. Review Working copy in the report. Confirm trust and select Prepare & build. Check the log for :forgeAuto1:compileJava, :forgeAuto1:jar and the app assembleDebug task. Export requires a verified signature. Changes stay in a temporary workspace.
For implementation(files("libs/core.jar")), the module’s libs/core.jar takes precedence. If missing, supply only standalone Java files in libs/core/src/main/java/ in the same module. This convention authorizes Gradle java-library to compile the supplied sources for Java 8 and link the result in place of the missing file. Check version, provenance and permissions. No JAR is written to or exported from your original project.
When settings.gradle(.kts) exists and project(":core") is explicit, a missing sibling library include can be added. Android library scripts must pass validation. Without a build script, provide only standalone Java files under core/src/main/java/ with no Android resources, other files or external dependencies. Up to 24 modules. Kotlin apps can call generated Java libraries.
Single-file declarations accept implementation, api, compileOnly and runtimeOnly where supported by the Android plugin. Only direct libs/ JARs and basic AARs are recognized. AARs require a manifest and classes.jar. R.txt, public.txt and standard AAR metadata are allowed. No resource directories with files, native libraries or other nested archives. Service registrations, some special names and abnormal archives are rejected. Limits are 32 MiB per library, 8 MiB per regular entry, 24 MiB for classes.jar, 128 MiB expanded in total, 20,000 entries and 64 libraries. These checks cannot establish trust.
Maven versions are preserved. If the offline cache lacks a dependency, check its coordinates in the report and retry online if permitted. If a version is unavailable or source or permission is missing, restore the authorized files or correct the declaration and retest. No version guessing, dependency deletion or stubs.
Install 0.7.0 over the original 0.6.1. Version 0.6.0 remains a separate install with separate caches and keys.

## Navigation and additional source layouts
Swipe left or right between Project, Task, Tools and Settings, or tap or drag the bottom capsule. Long content scrolls within its page. Starting a job opens Task. Switching pages keeps the job running. On first use of 0.7.0 the theme and language follow the system. Chinese locales use Simplified Chinese and all others use English. Manual choices persist until System is selected again.
Native Android sources without Gradle need one AndroidManifest.xml with a package, application, uses-sdk and numeric minSdkVersion. Supply java/, kotlin/ or classic src/ beside the manifest, optionally res/ and assets/. Valid versions and targetSdk are retained. Defaults are versionCode 1, versionName 1.0 and targetSdk equal to minSdk. The compile platform stays at 34. Newer API references may fail.
Without settings, a standalone Android module or sibling modules under one root may be recognized. Only approved plugin and script declarations are accepted. Missing standalone plugin versions may use AGP 8.5.2 and Kotlin 1.9.24. The report shows the conversion method. Generated configuration stays in the temporary workspace.
The manifest adapter does not run included build scripts, infer external dependencies or compile C/C++. Ambiguous manifests, dynamic SDK values and custom build logic are unsupported. Keep signing material out of the archive.

## Getting started
On desktop, extract the Windows x64 ZIP and run Start.cmd (Python included); on Linux/macOS run start.py with Python 3.11+. On Android install the ARM64 APK and allow at least 3 GiB of free space. Sources, caches and results are handled locally by default; repositories see requests for tools and dependencies.
1. Import a source and wait for its preflight report. It covers the archive, root project, versions, tool availability, storage and pending dependencies. Static inspection runs no project scripts.
2. Review missing items. On desktop select matching JDK/SDK/Gradle; supported missing tools can be downloaded. On Android use Prepare & check or import official tool ZIPs. Accept the SDK license before downloading the SDK.
3. After project structure passes inspection, authorize a trusted project for a real build. Both apps recheck the SHA-256 of the same archive; missing tools can be prepared and rechecked. Gradle resolves dependencies and actually compiles the project. Offline mode needs existing caches and cannot restrict scripts from using the network independently.
4. Review real logs, exit status and APK signature/hash. Export APKs, logs and reports on success. On failure, fix the copy or tools and retest using the reported error. Retain original source. Never treat an unsigned Release APK as an installable release.

## Supported sources
Desktop accepts ZIP, TAR, TAR.GZ/TGZ and local folders, up to 512 MiB. It recognizes nested Android Gradle Groovy/Kotlin DSL projects with multiple application/library modules. Valid settings.gradle(.kts), build.gradle(.kts), an application plugin and Android project are required. Match Gradle/AGP/JDK/SDK to the project's original versions. Dynamic configuration recognition has limits; unknown plugins, NDK and complex variants require extra tools and real tests. Debug and Release using existing signing configuration may be attempted.

## On your phone
Choose a ZIP or sample under Project. Task opens automatically with modules, declared dependencies, free space and tool files. Tools lists the three packages and missing sizes. Prepare online or import the ZIPs manually. Return to Task and retest to refresh the source report after setup. Select Prepare & build and confirm trust. After success, select Save APK… or use History to export prior reports and logs. Settings includes appearance, language and legal notices.
Initial tool archives total 258,589,318 bytes, plus plugins and dependencies. Connect first to populate the cache. Release APKs can be signed separately. Review logs for sensitive data before sharing.
## Layout and test states
A typical project contains settings.gradle(.kts), build.gradle(.kts), app/build.gradle(.kts), app/src/main/AndroidManifest.xml and app/src/main/java/ or kotlin/. Prefer explicit library includes in settings. Enclosing folders are allowed. An APK alone, extracted resources cannot be built as Android source.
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
