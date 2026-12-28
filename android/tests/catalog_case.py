"""Derive a Gradle version-catalog fixture from the built-in Java sample."""
from zipfile import ZipFile
from pathlib import Path
import sys
with ZipFile(Path(__file__).parents[1]/'app/src/main/assets/samples/java.zip') as src, ZipFile(sys.argv[1],'w') as out:
    for name in src.namelist():
        data=src.read(name)
        if name.endswith('/app/build.gradle'):
            data=data.replace(b'versionName = "1.2.0"',b'versionName = libs.versions.demo.get()')
        if name.endswith('/settings.gradle'):
            out.writestr(name.removesuffix('settings.gradle')+'gradle/libs.versions.toml','[versions]\ndemo = "1.2.71"\n')
        out.writestr(name,data)
