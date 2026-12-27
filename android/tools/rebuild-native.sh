#!/usr/bin/env bash
# Run on Linux x86_64 with NDK r28c. Optional: the source archive contains built binaries.
set -euo pipefail
cd "$(dirname "$0")/.."
CC="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android28-clang"
TARGET=app/src/main/jniLibs/arm64-v8a
"$CC" -O2 -fPIE -pie -Wl,-z,max-page-size=16384 tools/native/java.c -o "$TARGET/libjdkjava.so" -ldl
"$CC" -O2 -fPIE -pie -Wl,-z,max-page-size=16384 tools/native/watch.c -o "$TARGET/libwatch.so"
mkdir -p out
"$CC++" -shared -fPIC -Oz -Wl,-z,max-page-size=16384 -Wl,-soname,libandroid-spawn.so -o out/libandroid-spawn.so tools/native/spawn/posix_spawn.cpp -Wl,--as-needed -nostdlib++
echo "libandroid-spawn.so is built under out/. Replacing the embedded one requires updating the runtime hash."
