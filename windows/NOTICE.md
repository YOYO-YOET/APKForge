# APK Forge 0.9.3 · YOET

Windows 10/11 x64. Extract the entire portable folder and double-click APKForge.exe. Imported projects, history and tool caches live in %USERPROFILE%\.apkforge by default. Builds run under your current account. Only authorize trusted Gradle scripts and plugins. The installer uses a version-specific per-user directory. Removing the software leaves the workspace intact.

Windows 10/11 x64。完整解压便携目录，双击 APKForge.exe。工程快照、历史与工具缓存默认保存在 %USERPROFILE%\.apkforge。构建使用当前用户权限，仅授权可信项目。安装程序按版本隔离，仅为当前用户安装。卸载后保留工作目录。

## Components

* APK Forge is distributed under the MIT license in LICENSE.
* The Windows GUI uses CPython 3.13.12, Python Software Foundation License. See runtime/LICENSE.txt and https://www.python.org/downloads/release/python-31312/ for the corresponding source and license notices including OpenSSL and libffi.
* Qt 6.8.3, PySide6 Essentials 6.8.3 and Shiboken6 6.8.3 are unmodified dynamically linked components provided under LGPL v3. See licenses/LGPL-3.0.txt and licenses/GPL-3.0.txt. These libraries can be replaced with compatible modified versions under runtime/PySide6 and runtime/shiboken6. You may debug and reverse engineer modifications to these libraries under those terms. No proprietary restrictions on those rights are imposed here.
* Corresponding source for Qt Base including plugins and third-party notices is available from https://download.qt.io/archive/qt/6.8/6.8.3/submodules/qtbase-everywhere-src-6.8.3.tar.xz . The Qt for Python source including Shiboken is at https://download.qt.io/official_releases/QtForPython/pyside6/PySide6-6.8.3-src/ and https://code.qt.io/cgit/pyside/pyside-setup.git/tag/?h=v6.8.3 . Upstream build instructions are in the source trees. Exact Windows wheel names and SHA-256 values are in package_release.py in the APK Forge source.
* The Visual C++ runtime DLLs are the unmodified redistributable components included in the official Python and Qt for Python Windows packages. Microsoft license terms apply.
* See native/NOTICE.md and native/LICENSE.* for the optional AI engine and model licenses. The model files are not bundled. The desktop GUI uses the shared Java planner in native/repair.jar.
* The installer uses NSIS. See https://nsis.sourceforge.io/License .

Google Android SDK, Gradle, Temurin and Maven downloads have independent licenses. Android SDK terms are available at https://developer.android.com/studio/terms .
