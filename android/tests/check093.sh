#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
classes=$(mktemp -d)
trap 'rm -r -- "$classes"' EXIT
J=android/app/src/main/java/com/yoet/apkforge/mobile
javac --release 11 -encoding UTF-8 -cp 'android/app/libs/*' -d "$classes" "$J"/{Words,BundleCheck,Engine,ElfPages,ArmJdk,DistributionIndex,Setup,ModelStore,Job,Fileset,Plan,Toolchain,VersionCatalog,LocalLibraries,Layouts,DisplayPolicy,EntryPolicy,HistoryStore,Repair,Diagnosis,Preflight,ReleaseKey}.java android/tests/{HostAcceptance,AaptEntryTest,DisplayTest,EntryHistoryTest,CompatibilityTest,DiagnosisBuildTest,DiagnosisTest,ImportZip,PreflightAcceptance,RepairTest,SignerTest,ToolDownloadTest,Regression093,PathAliasTest}.java windows/native/Bridge.java
run_suite() {
    java -cp "$classes:android/app/libs/*" "com.yoet.apkforge.mobile.$@"
}
for suite in CompatibilityTest DisplayTest EntryHistoryTest RepairTest Regression093 PathAliasTest
do
    run_suite "$suite"
done
run_suite DiagnosisTest android/app/src/main/assets/diagnostics.tsv android/tests/diagnosis-cases.tsv
if [ -x "${ANDROID_HOME:-}/build-tools/34.0.0/aapt2" ]; then
    run_suite AaptEntryTest "$ANDROID_HOME/build-tools/34.0.0/aapt2"
fi
if [ "$#" -gt 0 ]; then
    run_suite "$@"
fi
