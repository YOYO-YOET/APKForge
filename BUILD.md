# 0.9.2 构建记录

源码包自带可用的运行时文件。下列步骤用于重编推理模块及桌面桥。先在源码根目录解压 third_party/llama.cpp-b5046.tar.gz。Android 使用 NDK r27c，Windows 跨编译使用 LLVM-MinGW 20241217 UCRT 工具链并将 bin 加入 PATH。使用 CMake 3.31.6 及 Ninja。

    cmake -G Ninja -S android/native -B arm -DLLAMA_DIR="$PWD/llama.cpp-b5046" -DCMAKE_BUILD_TYPE=Release -DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake" -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-28 -DANDROID_STL=c++_static
    cmake --build arm --target forgeai
    cp arm/libforgeai.so android/app/src/main/jniLibs/arm64-v8a/
    cmake -G Ninja -S android/native -B win -DLLAMA_DIR="$PWD/llama.cpp-b5046" -DCMAKE_BUILD_TYPE=Release -DCMAKE_SYSTEM_NAME=Windows -DCMAKE_SYSTEM_PROCESSOR=x86_64 -DCMAKE_C_COMPILER=x86_64-w64-mingw32-clang -DCMAKE_CXX_COMPILER=x86_64-w64-mingw32-clang++ -DCMAKE_RC_COMPILER=x86_64-w64-mingw32-windres -DGGML_AVX2=OFF -DGGML_F16C=OFF -DGGML_FMA=OFF -DGGML_AVX=OFF -DGGML_BMI2=OFF
    cmake --build win --target forgeai
    cp win/forgeai.exe windows/native/
    J=android/app/src/main/java/com/yoet/apkforge/mobile
    mkdir -p bridge
    javac --release 11 -encoding UTF-8 -d bridge "$J"/{BundleCheck,Fileset,Job,Repair,Plan,Layouts,LocalLibraries}.java windows/native/Bridge.java
    jar --create --file windows/native/repair.jar --main-class com.yoet.apkforge.mobile.Bridge -C bridge .
    (cd android && ./gradlew :app:assembleDebug)
    (cd windows && python -m unittest discover -v && python package_release.py)

Linux 宿主机测试可在上述基础上运行以下命令。真实模型测试另外传入宿主机编译的 forgeai 与官方 GGUF 的绝对路径作为 RepairTest 参数。首次 Gradle 构建需要访问仓库。

    javac --release 11 -encoding UTF-8 -cp bridge -d bridge "$J"/{ModelStore,Setup,Preflight}.java android/tests/RepairTest.java
    java -cp bridge com.yoet.apkforge.mobile.RepairTest

项目不会分发私钥。重新编译需使用自己的签名。预览 APK 由 Gradle 构建，再由 Android SDK apksigner 使用独立测试证书签名。发行工作流将已签名 APK 的头、未压缩的运行时和尾部还原为完全相同的字节，避免重复存储同一个 59 MB 运行时。Windows 便携包及第三方源码采用同样的分卷管理。工作流执行哈希、APK 签名、ELF 和 ZIP 检查，发布本地构建的产物。

## 0.9.2 验证

在 Android 源码副本中将应用标签替换为 APK Forge Compat，并给 Gradle 加 -I "$PWD/tools/side-by-side.gradle" 即可生成共存版。普通版直接执行 assembleDebug。交付件统一使用单独的测试证书。私钥不在仓库或下载包内。

在 android 目录以 JDK 17 运行以下指令，最后一行传入 0.7.0 的原始 Source.zip 路径和不存在的临时目录。去掉 rules 可测试关闭修复的路径。追加已配置的 HostAcceptance 工具目录可启动离线编译和 APK 验签。可用 python3 tests/catalog_case.py custom.zip 生成版本目录样例并用 original 替代 rules 测试原始模式。

    P=app/src/main/java/com/yoet/apkforge/mobile
    CP=app/libs/apksig-8.5.2.jar
    javac --release 11 -cp "$CP" -d /tmp/forgechecks "$P"/{BundleCheck,Fileset,Job,Plan,Repair,LocalLibraries,Layouts,Engine,Setup,ModelStore}.java tests/{CompatibilityTest,ImportZip,HostAcceptance}.java
    java -cp /tmp/forgechecks:$CP com.yoet.apkforge.mobile.CompatibilityTest
    java -cp /tmp/forgechecks:$CP com.yoet.apkforge.mobile.ImportZip "$ZIP" "$NEW_DIR" rules

### 0.9.2 真实样例

在 android 目录下执行，OUT 为新的绝对目录。模型无需下载。需预先安装 JDK 17、Gradle、SDK 与所需 Maven 依赖。HostAcceptance 的临时根目录需包含 sdk、gradle-8.7、gradle-cache 及由 tools/native/watch.c 编译的 watch。原生样例另需 NDK 26.1.10909125 与 CMake 3.22.1。Gradle 缓存不在源码中分发。

    mkdir -p "$OUT/inputs"
    cp app/src/main/assets/samples/*.zip "$OUT/inputs/"
    python3 tests/matrix.py "$OUT/inputs"
    python3 tests/layouts.py "$OUT/inputs"
    python3 tests/dependency_cases.py "$OUT/inputs"
    python3 tests/catalog_case.py "$OUT/inputs/catalog.zip"
    python3 tests/compose.py "$OUT/inputs/kotlin.zip" "$OUT/inputs/compose.zip"
    for n in java kotlin multi compose catalog plugin loose missing native sdk30 sdk31 sdk32 sdk33 sdk35 sdk36 mapped site classic adt-jar source-jar local-aar; do
      mode=auto
      case "$n" in loose|missing) mode=rules;; esac
      java -cp /tmp/forgechecks:$CP com.yoet.apkforge.mobile.ImportZip "$OUT/inputs/$n.zip" "$OUT/check-$n" "$mode" "$OUT" assembleDebug
    done

同一输入可换新目录执行 assembleRelease、bundleDebug、bundleRelease。签名测试使用独立的一次性测试密钥，切勿将私钥、口令或含密钥的工程上传到仓库。

渠道测试在 ImportZip 参数 assembleDebug 后追加 free，输入选择 flavor.zip。Gradle 版本检查使用发行包 lib 中的 gradle-gradle-cli-main-版本.jar，旧版本使用 gradle-launcher-版本.jar，执行 org.gradle.launcher.GradleMain --version。Windows 原生工具测试需在 Windows x64 运行。Linux 验证只覆盖安装包选择、下载、校验和解压，以及 Linux 本机 NDK 实际交叉编译。

## 复核离线诊断

在源码根目录运行以下命令。测试数据为样例工程的 Gradle 输出，已替换宿主目录。可用 python3 android/tests/failure_cases.py 新目录 另行生成五个故障包及正常对照。将包解压到独立目录，在各自 settings.gradle 所在位置执行 gradle --offline --stacktrace :app:assembleDebug，需先缓存正常样例的工具链和依赖。

    P=android/app/src/main/java/com/yoet/apkforge/mobile
    mkdir -p checks
    javac --release 11 -encoding UTF-8 -d checks "$P"/{Diagnosis,Job,Fileset}.java android/tests/DiagnosisTest.java
    java -cp checks com.yoet.apkforge.mobile.DiagnosisTest android/app/src/main/assets/diagnostics.tsv android/tests/diagnosis-cases.tsv verification/092/{syntax,resource,script,manifest,dependency,warm,kts}.log
    cmp android/app/src/main/assets/diagnostics.tsv windows/forge/diagnostics.tsv
    (cd windows && python3 -m unittest discover -v)
    (cd windows && python3 -m tests.diagnosis_ui ../verification/092/resource.log)

最后一项需安装 Playwright 和 Chromium，可设置 CHROMIUM 环境变量指定可执行文件。诊断数据随安装包分发，不需要连接远程分析服务。

## 0.9.2 构建流程复测

用本版 failure_cases.py 生成样例到新的目录，以下命令只对这些已知测试工程运行脚本。CASES 为样例目录，TOOLS 为上述 HostAcceptance 工具目录，WORK 为新目录，均用绝对路径。桌面端另需在 PATH、JAVA_HOME 和 ANDROID_HOME 准备对应工具，并预热 FORGE_HOME/gradle-cache。

    A=android/app/src/main/java/com/yoet/apkforge/mobile
    CP=android/app/libs/apksig-8.5.2.jar
    javac --release 11 -encoding UTF-8 -cp "$CP" -d checks "$A"/{Diagnosis,BundleCheck,Fileset,Job,Plan,Repair,LocalLibraries,Layouts,Engine,Setup,ModelStore,Preflight}.java android/tests/{HostAcceptance,DiagnosisBuildTest}.java
    for pair in good:success resource:missing script:method syntax:symbol manifest:exported dependency:offline; do
        n=$(echo "$pair"|cut -d: -f1)
        expected=$(echo "$pair"|cut -d: -f2)
        java -cp "checks:$CP" com.yoet.apkforge.mobile.DiagnosisBuildTest "$TOOLS" "$CASES/$n.zip" "$WORK/$n" android/app/src/main/assets/diagnostics.tsv "$expected"
    done
    (cd windows && python3 -m tests.diagnosis_build "$CASES")

Kotlin DSL 故障复现可在新目录放入空 settings.gradle.kts 和第三行内容为 val name = 的 build.gradle.kts，然后执行 gradle --offline --stacktrace help。预期脚本编译失败。
