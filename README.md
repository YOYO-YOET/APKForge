# APK Forge

**Local-first Android APK build studio for ARM64 devices.**

APK Forge aims to let users import an Android project archive, prepare a local toolchain, run a real Gradle build, verify the resulting APK, and export it without uploading project source code to a third-party build server.

> **Development status: early preview.** The current Android Mobile prototype is not yet a complete Gradle-based builder. Java/Kotlin Gradle builds, dependency resolution, multi-module builds, and Android 17 / 16 KiB page-size device validation remain in progress. Do not treat preview builds as production-ready.

## Project goals

- Native Android ARM64 application; no PC, Root, or Termux required.
- Real Gradle builds for Java, Kotlin, and multi-module Android projects.
- Local source processing and clear toolchain download progress.
- APK signature verification and SHA-256 reporting.
- Safe archive extraction, build cancellation, actionable diagnostics.
- Chinese-first interface, with extensible localization.

## Repository layout

- `desktop/` — desktop-side prototype and reusable orchestration logic.
- `mobile/` — Android application (in development).
- `docs/` — architecture, test reports, security and compatibility notes.
- `.github/workflows/` — CI and release automation.

## Build status

The source and UI prototype have been reviewed, but a new installable APK has **not** yet been produced from the latest UI revision. The previous Linux x86_64 test results are not Android ARM64 device validation.

See [BUILD-STATUS.md](docs/BUILD-STATUS.md) for verified results and outstanding blockers.

## License

Apache-2.0. Third-party components retain their own licenses; see [THIRD_PARTY.md](THIRD_PARTY.md).
