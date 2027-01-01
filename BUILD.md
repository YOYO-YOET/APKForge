> **0.9.4 Android 热修复（当前发行）**：见 [本次修复与发行报告](HOTFIX-0.9.4.md)。当前 APK 已按 0.9.3 新发行证书签名。以下 0.9.3、TEST、旧证书和桌面发行记录均为历史资料，不应当作为当前签名说明。

当前 0.9.4 可使用下方构建流程生成未签名的 release APK；历史 OfflineSigner.jar 绑定旧版本和旧证书，不适用于本次签名。使用 Android SDK 的 apksigner 与当前私密归档中的发布 PKCS#12 密钥签名。签名后通过 apksigner verify --verbose --print-certs 确认报告中的证书指纹。

# 0.9.3 构建与复验

在源码根目录执行。示例使用 Bash、Python 3.11+、JDK 17。Android SDK 准备 platforms;android-35 与 build-tools;34.0.0，设置 ANDROID_HOME。Gradle Wrapper 为 8.9，AGP 为 8.7.3。首次联网下载依赖，后续可在缓存完整时追加 --offline。

## Android

    python3 distribution/restore_inputs.py
    (cd android && bash gradlew :app:assembleRelease)
    apk=android/app/build/outputs/apk/release/app-release-unsigned.apk
    python3 android/tools/check_apk.py "$apk"
    python3 android/tools/signing/build.py "$apk" OfflineSigner.jar

源码 ZIP 已附带运行时与 llama.cpp 源档。Git 仓库由分卷恢复这两项，已有文件必须通过校验。历史 assemble.py 只适用于 0.9.2。Release 默认为未签名。原证书签名及安装见 RELEASE.md。调试设备另可运行 :app:assembleDebug，它使用本机调试密钥。

## 桌面桥与发行包

    J=android/app/src/main/java/com/yoet/apkforge/mobile
    bridge=$(mktemp -d)
    javac --release 11 -encoding UTF-8 -d "$bridge" "$J"/{BundleCheck,Fileset,Job,Repair,Plan,Toolchain,VersionCatalog,Layouts,LocalLibraries,ElfPages}.java windows/native/Bridge.java
    jar --create --file windows/native/repair.jar --main-class com.yoet.apkforge.mobile.Bridge -C "$bridge" .
    python3 windows/package_release.py --zig zig --out dist --makensis makensis
    python3 -m pip install pefile
    python3 windows/tests/portable.py dist/*Portable.zip

打包器使用 Zig 交叉编译 x64 Windows GUI 启动器，并校验 Python 3.13.12 嵌入包及 PySide6 Essentials / shiboken6 6.8.3 Windows 轮子。已有官方文件时可传 --runtime 和 --wheels。仅制作便携包时省略 --makensis makensis。源码运行可在虚拟环境中安装 PySide6 6.8.3 再执行 python3 windows/desktop.py。

## 测试

    bash android/tests/check093.sh
    (cd windows && python3 -m unittest discover -v)
    cases=$(mktemp -d)
    python3 android/tests/fixtures093.py "$cases"
    bash android/tests/check093.sh ImportZip "$cases/restored873.zip" "$cases/work" rules

上述 ImportZip 仅执行解包、修复并生成工作副本。运行真实离线构建时，另设绝对路径 BASE，在其下准备 sdk、gradle-8.9、gradle-cache 和 watch。SDK 要含 API 35 与 Build Tools 34.0.0，缓存须有对应 AGP、插件及依赖。用新的输出目录。运行桌面窗口自动化需要预热测试专用工作区 FORGE_HOME 和依赖。

    gcc -O2 android/tools/native/watch.c -o "$BASE/watch"
    bash android/tests/check093.sh ImportZip "$cases/java873.zip" "$cases/build" auto "$BASE" assembleDebug
    (cd windows && QT_QPA_PLATFORM=offscreen python3 -m tests.desktop_ui "$cases" "$cases/screens" --build)

网络集成测试可执行 bash android/tests/check093.sh ToolDownloadTest "$cases/tools"。此命令会使用网络下载 Gradle 和 SDK，须事先同意相关许可。仓库工作树制作来源包可运行 python3 distribution/source093.py dist/Source.zip，目标文件须尚不存在。

## 重新编译可选推理模块

源码包自带可用的运行时文件。下列步骤用于重编推理模块及桌面桥。先在源码根目录解压 third_party/llama.cpp-b5046.tar.gz。Android 使用 NDK r27c，Windows 跨编译使用 LLVM-MinGW 20241217 UCRT 工具链并将 bin 加入 PATH。使用 CMake 3.31.6 及 Ninja。

    cmake -G Ninja -S android/native -B arm -DLLAMA_DIR="$PWD/llama.cpp-b5046" -DCMAKE_BUILD_TYPE=Release -DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake" -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-28 -DANDROID_STL=c++_static
    cmake --build arm --target forgeai
    cp arm/libforgeai.so android/app/src/main/jniLibs/arm64-v8a/
    cmake -G Ninja -S android/native -B win -DLLAMA_DIR="$PWD/llama.cpp-b5046" -DCMAKE_BUILD_TYPE=Release -DCMAKE_SYSTEM_NAME=Windows -DCMAKE_SYSTEM_PROCESSOR=x86_64 -DCMAKE_C_COMPILER=x86_64-w64-mingw32-clang -DCMAKE_CXX_COMPILER=x86_64-w64-mingw32-clang++ -DCMAKE_RC_COMPILER=x86_64-w64-mingw32-windres -DGGML_AVX2=OFF -DGGML_F16C=OFF -DGGML_FMA=OFF -DGGML_AVX=OFF -DGGML_BMI2=OFF
    cmake --build win --target forgeai
    cp win/forgeai.exe windows/native/
