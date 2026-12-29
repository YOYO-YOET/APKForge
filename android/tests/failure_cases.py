"""Create deliberately broken variants of the bundled Java sample, only in a new folder."""
from pathlib import Path
from zipfile import ZipFile
import sys
dest=Path(sys.argv[1])
dest.mkdir()
with ZipFile(Path(__file__).parents[1]/'app/src/main/assets/samples/java.zip') as z:
    for name in ('resource','syntax','script','manifest','dependency','good'):
        with ZipFile(dest/(name+'.zip'),'w') as out:
            for path in z.namelist():
                data=z.read(path)
                if path.endswith('MainActivity.java') and name=='syntax':
                    data=data.replace(b'super.onCreate(state);',b'super.onCreate(state);\n        MissingType x = null;')
                if path.endswith('AndroidManifest.xml'):
                    if name=='resource':
                        data=data.replace(b'Forge Sample',b'@string/absent_title')
                    if name=='manifest':
                        data=data.replace(b'android:exported="true"',b'')
                if path.endswith('app/build.gradle'):
                    if name=='script':data+=b'\nandroid { missingOption("test") }\n'
                    if name=='dependency':data+=b"\ndependencies { implementation 'example.invalid:missing-lib:9.9.9' }\n"
                out.writestr(path,data)
