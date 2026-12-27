"""Generate tiny, buildable fixtures. No source downloads or Gradle execution."""

from pathlib import Path
import shutil
import zipfile

NAMES = ("java", "kotlin", "multi", "flutter", "missing-sdk", "bad-dependency", "plain")
REPOS = """pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); mavenCentral() } }
"""
MANIFEST = """<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application android:label="Forge Sample" android:theme="@android:style/Theme.Material.Light">
        <activity android:name=".MainActivity" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN"/>
                <category android:name="android.intent.category.LAUNCHER"/>
            </intent-filter>
        </activity>
    </application>
</manifest>
"""
JAVA = """package example.forge;
import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;
public class MainActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        TextView label = new TextView(this);
        label.setText("Built with APK Forge");
        label.setTextSize(26);
        label.setGravity(17);
        setContentView(label);
    }
}
"""
KOTLIN = """package example.forge
import android.app.Activity
import android.os.Bundle
import android.widget.TextView
class MainActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        setContentView(TextView(this).apply {
            text = "Kotlin · APK Forge"
            textSize = 26f
            gravity = 17
        })
    }
}
"""


def create(base, case):
    root = Path(base) / case / "nested" / "demo"

    def put(rel, content):
        path = root / rel
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf8")

    if case == "plain":
        put("main.py", "print('No Android here')\n")
        return root
    if case == "flutter":
        put(
            "pubspec.yaml",
            "name: flutter_demo\ndependencies:\n  flutter:\n    sdk: flutter\n",
        )
        put(
            "lib/main.dart",
            "import 'package:flutter/material.dart';\nvoid main() => runApp(const MaterialApp(home: Text('Demo')));\n",
        )
        put("android/settings.gradle", "include ':app'\n")
        put(
            "android/app/build.gradle",
            'plugins { id "com.android.application"; id "dev.flutter.flutter-gradle-plugin" }\n',
        )
        put("android/app/src/main/AndroidManifest.xml", MANIFEST)
        return root
    kotlin, multi = case == "kotlin", case == "multi"
    ext = ".gradle.kts" if kotlin else ".gradle"
    module = "mobile" if multi else "app"
    put(
        "settings" + ext,
        REPOS
        + 'rootProject.name = "Forge-'
        + case
        + '"\n'
        + ('include(":mobile", ":core")' if multi else 'include(":app")')
        + "\n",
    )
    put(
        "gradle/wrapper/gradle-wrapper.properties",
        "distributionUrl=https\\://services.gradle.org/distributions/gradle-8.7-bin.zip\n"
        "distributionSha256Sum=544c35d6bd849ae8a5ed0bcea39ba677dc40f49df7d1835561582da2009b961d\n",
    )
    put(
        "gradle.properties",
        "org.gradle.jvmargs=-Xmx1536m -Dfile.encoding=UTF-8\nandroid.useAndroidX=true\nkotlin.compiler.execution.strategy=in-process\n",
    )
    plugins = '    id("com.android.application") version "8.5.2" apply false\n'
    if kotlin:
        plugins += (
            '    id("org.jetbrains.kotlin.android") version "1.9.24" apply false\n'
        )
    if multi:
        plugins += '    id("com.android.library") version "8.5.2" apply false\n'
        put(
            "core/build.gradle",
            """plugins { id 'com.android.library' }
android {
    namespace 'example.core'
    compileSdk 34
    defaultConfig { minSdk 23 }
}
""",
        )
        put("core/src/main/AndroidManifest.xml", "<manifest/>")
        put(
            "core/src/main/java/example/core/Hello.java",
            'package example.core; public class Hello { public static String msg(){ return "Mobile + Core"; } }\n',
        )
    put("build" + ext, "plugins {\n" + plugins + "}\n")
    body = 'plugins {\n    id("com.android.application")\n'
    if kotlin:
        body += '    id("org.jetbrains.kotlin.android")\n'
    body += """}
android {
    namespace = "example.forge"
    compileSdk = 34
    defaultConfig {
        applicationId = "example.forge.OUTPUT"
        minSdk = 23
        targetSdk = 34
        versionCode = 7
        versionName = "1.2.0"
    }
}
""".replace("OUTPUT", "demo" + case.replace("-", ""))
    if kotlin:
        body += 'android { kotlinOptions { jvmTarget = "1.8" } }\n'
    if multi:
        body += 'dependencies { implementation project(":core") }\n'
    if case == "bad-dependency":
        body += 'dependencies { implementation "com.example.forge:does-not-exist:0.0.987654" }\n'
    put(module + "/build" + ext, body)
    put(module + "/src/main/AndroidManifest.xml", MANIFEST)
    src = (
        JAVA.replace('"Built with APK Forge"', "example.core.Hello.msg()")
        if multi
        else JAVA
    )
    put(
        module
        + "/src/main/java/example/forge/MainActivity"
        + (".kt" if kotlin else ".java"),
        KOTLIN if kotlin else src,
    )
    return root


def generate(base, wrapper=None):
    base = Path(base)
    for case in NAMES:
        root = create(base, case)
        if wrapper and (root / "gradle").exists():
            for name in ("gradlew", "gradlew.bat", "gradle/wrapper/gradle-wrapper.jar"):
                shutil.copyfile(Path(wrapper) / name, root / name)
        with zipfile.ZipFile(
            base / (case + ".zip"), "w", zipfile.ZIP_DEFLATED
        ) as archive:
            for p in sorted((base / case).rglob("*")):
                if p.is_file() and not set(p.relative_to(base / case).parts) & {
                    "build",
                    ".gradle",
                    "local.properties",
                }:
                    archive.write(p, p.relative_to(base))


if __name__ == "__main__":
    import sys

    generate(*sys.argv[1:])
