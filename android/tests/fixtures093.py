"""Reproducible variants of the signed-off source fixtures. No user code needed."""
from pathlib import Path
from zipfile import ZipFile
import sys

target = Path(sys.argv[1])
target.mkdir(parents=True, exist_ok=True)
samples = Path(__file__).resolve().parents[1] / 'app/src/main/assets/samples'


def variant(kind, name, *, catalog=False, compose=False, nested=False, no_wrapper=False):
    with ZipFile(samples / (kind + '.zip')) as src, ZipFile(target / (name + '.zip'), 'w') as out:
        root = next(p.split('settings.gradle')[0] for p in src.namelist() if 'settings.gradle' in p)
        for path in src.namelist():
            data = src.read(path)
            if no_wrapper and '/wrapper/' in path:
                continue
            if '.gradle' in path:
                data = data.replace(b'8.5.2', b'8.7.3')
                data = data.replace(b'compileSdk = 34', b'compileSdk = 35').replace(b'compileSdk 34', b'compileSdk 35')
            if nested:
                path = path.replace('/core/', '/features/core/')
                if '.gradle' in path:
                    data = data.replace(b':core', b':features:core')
            if catalog:
                data = data.replace(b'id("com.android.application") version "8.7.3"', b'alias(libs.plugins.mobile)')
                data = data.replace(b'id("com.android.application")', b'alias(libs.plugins.mobile)')
                data = data.replace(b'compileSdk = 35', b'compileSdk = libs.versions.api.get().toInteger()' if path.endswith('.gradle') else b'compileSdk = libs.versions.api.get().toInt()')
                if path.endswith('/app/build.gradle'):
                    data += b'\ndependencies { implementation(libs.gson) }\n'
            if compose and path.endswith('/app/build.gradle.kts'):
                data += b'''
android {
    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
}
dependencies { implementation("androidx.compose.runtime:runtime:1.6.8") }
'''
            if compose and path.endswith('MainActivity.kt'):
                data += b'''
@androidx.compose.runtime.Composable
fun Greeting(name: String): String = androidx.compose.runtime.remember(name) { "Hello " + name }
'''
            out.writestr(path, data)
        if catalog:
            out.writestr(root + 'gradle/libs.versions.toml', '''[versions]
androidPlugin = "8.7.3"
api = "35"
gson = "2.10.1"
[plugins]
mobile = { id = "com.android.application", version.ref = "androidPlugin" }
[libraries]
gson = { module = "com.google.code.gson:gson", version.ref = "gson" }
''')


variant('java', 'java873')
variant('java', 'catalog873', catalog=True, no_wrapper=True)
variant('multi', 'multi873')
variant('multi', 'nested873', nested=True)
variant('kotlin', 'kotlin873')
variant('kotlin', 'compose873', compose=True)


# Recover exactly one misplaced drawable without replacing application code.
with ZipFile(target / 'java873.zip') as src, ZipFile(target / 'restored873.zip', 'w') as out:
    for path in src.namelist():
        data = src.read(path)
        if path.endswith('/src/main/AndroidManifest.xml'):
            module = path.split('/src/main/')[0]
            data = data.replace(b'<application ', b'<application android:icon="@drawable/logo" ')
            out.writestr(module + '/backup/res/drawable/logo.xml',
                         '<shape xmlns:android="http://schemas.android.com/apk/res/android"><solid android:color="#214154"/></shape>')
        out.writestr(path, data)
