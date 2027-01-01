#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${OUT:?Set OUT to absolute scratch directory}" "${SDK_ZIPS:?Provide gradle.zip platform.zip build.zip directory}" "${CACHE:?Provide prefilled Gradle 8.7 cache path}"
mkdir -p "$OUT"/{classes,gradle-cache/caches,inputs}
P=app/src/main/java/com/yoet/apkforge/mobile
JAR='app/libs/*'
gcc -O2 tools/native/watch.c -o "$OUT/watch"
javac -encoding UTF-8 -cp "$JAR" -d "$OUT/classes" "$P"/{Words,ArmJdk,DistributionIndex,Toolchain,VersionCatalog,ElfPages,BundleCheck,Engine,Setup,ModelStore,Job,Fileset,Plan,LocalLibraries,Layouts,DisplayPolicy,EntryPolicy,HistoryStore}.java tests/{HostAcceptance,AaptEntryTest,DisplayTest,EntryHistoryTest}.java
host_runner(){ java -cp "$OUT/classes:$JAR" com.yoet.apkforge.mobile.HostAcceptance "$OUT" "$@"; }
if [ ! -d "$OUT/gradle-cache/caches/modules-2" ];then cp -r "$CACHE/caches/modules-2" "$OUT/gradle-cache/caches/"; fi
python3 tests/samples.py "$OUT/inputs" .
python3 tests/add_cases.py "$OUT/inputs"
python3 tests/layouts.py "$OUT/inputs"
python3 tests/dependency_cases.py "$OUT/inputs"
cp tests/legacy.zip "$OUT/inputs/"
host_runner install "$SDK_ZIPS"/{gradle,platform,build}.zip app/src/main/assets/arm-runtime.zip
java -cp "$OUT/classes:$JAR" com.yoet.apkforge.mobile.DisplayTest
java -cp "$OUT/classes:$JAR" com.yoet.apkforge.mobile.EntryHistoryTest
java -cp "$OUT/classes:$JAR" com.yoet.apkforge.mobile.AaptEntryTest "$OUT/sdk/build-tools/34.0.0/aapt2"
mkdir -p "$OUT/native"
cp "$OUT/sdk/build-tools/34.0.0/aapt2" "$OUT/native/libaapt2.so"
java -Dforge.aapt="$OUT/native/libaapt2.so" -cp "$OUT/classes:$JAR" com.yoet.apkforge.mobile.HostAcceptance "$OUT" "$OUT/inputs" java
host_runner "$OUT/inputs" plain invalid flutter injection slip duplicate bomb bad-sdk cancel java multi bad-dependency kotlin common legacy broken-java classic bare-kotlin only-module solo-kotlin no-settings unsafe-xml ambiguous flat-key malformed unsafe-build web-only source-jar source-project recover-include local-jar local-aar missing-jar bad-jar absent-project source-mixed processor-jar unsafe-recovery slip-jar bomb-jar unsafe-path split-jar unsafe-aar kotlin-source-jar
if [ -n "${ANDROID_HOME:-}" ] && [ -x "$ANDROID_HOME/build-tools/34.0.0/dexdump" ]; then
    python3 tests/check_libraries.py "$OUT/results" "$ANDROID_HOME/build-tools/34.0.0"
fi
