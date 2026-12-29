"""Generate dependency fixtures. The app actually calls example.core.Hello.msg()."""
import io, subprocess, sys, tempfile, zipfile
from pathlib import Path
out=Path(sys.argv[1])
with zipfile.ZipFile(out/'multi.zip') as z:
    src={n:z.read(n) for n in z.namelist() if not n.endswith('/')}
base=next(n[:-len('settings.gradle')] for n in src if n.endswith('settings.gradle'))
src={n[len(base):]:d for n,d in src.items() if n.startswith(base) and not n.endswith(('gradlew','.bat','.jar'))}
src['settings.gradle']=src['settings.gradle'].replace(b', ":core"',b'')
def store(name,files):
    with zipfile.ZipFile(out/(name+'.zip'),'w',zipfile.ZIP_DEFLATED) as z:
        for n,d in files.items():z.writestr('test/'+n,d)
def archive(files):
    stream=io.BytesIO()
    with zipfile.ZipFile(stream,'w',zipfile.ZIP_DEFLATED) as z:
        for n,d in files.items():z.writestr(n,d)
    return stream.getvalue()
store('recover-include',src)
store('unsafe-recovery',{**src,'core/build.gradle':src['core/build.gradle']+b'\nexec { }'})
noLib={n:d for n,d in src.items() if not n.startswith('core/')}
store('absent-project',noLib)
java='src/main/java/example/core/Hello.java'
code=src['core/'+java]
store('source-project',{**noLib,'core/'+java:code})
store('source-mixed',{**noLib,'core/'+java:code,'core/src/main/res/values/strings.xml':b'<resources/>'})
with tempfile.TemporaryDirectory() as tmp:
    f=Path(tmp)/'Hello.java'
    f.write_bytes(code)
    subprocess.run(['javac','-proc:none','--release','8','-d',tmp,str(f)],check=True)
    compiled=(Path(tmp)/'example/core/Hello.class').read_bytes()
jar=archive({'example/core/Hello.class':compiled})
def local(name,more,path='libs/core.jar'):
    files=noLib.copy()
    files['mobile/build.gradle']=files['mobile/build.gradle'].replace(b'project(":core")',f'(files("{path}"))'.encode())
    store(name,{**files,**more})
local('source-jar',{'mobile/libs/core/'+java:code})
local('local-jar',{'mobile/libs/core.jar':jar})
local('missing-jar',{})
local('unsafe-path',{},'libs/../core.jar')
local('bad-jar',{'mobile/libs/core.jar':b'broken'})
local('processor-jar',{'mobile/libs/core.jar':archive({'example/core/Hello.class':compiled,'META-INF/services/javax.annotation.processing.Processor':b'test'})})
local('slip-jar',{'mobile/libs/core.jar':archive({'../Hello.class':compiled})})
local('bomb-jar',{'mobile/libs/core.jar':archive({'bad.class':bytes(9*1024*1024)})})
local('local-aar',{'mobile/libs/core.aar':archive({'classes.jar':jar,'AndroidManifest.xml':b'<manifest package="example.core" />','R.txt':b''})},'libs/core.aar')
local('split-jar',{'mobile/libs/core.jar':jar.replace(b'example/core/Hello.class',b'example/core/Other.class',1)})
local('unsafe-aar',{'mobile/libs/core.aar':archive({'classes.jar':archive({'../x.class':compiled}),'AndroidManifest.xml':b'<manifest package="example.core" />'})},'libs/core.aar')
with zipfile.ZipFile(out/'kotlin.zip') as z:
    kroot=next(n[:-len('settings.gradle.kts')] for n in z.namelist() if n.endswith('settings.gradle.kts'))
    kotlin={n[len(kroot):]:z.read(n) for n in z.namelist() if n.startswith(kroot) and not n.endswith(('/','gradlew','.bat','.jar'))}
kotlin['app/build.gradle.kts']+=b'\ndependencies { implementation(files("libs/core.jar")) }\n'
kotlin['app/libs/core/'+java]=code
kt=next(n for n in kotlin if n.endswith('MainActivity.kt'))
assert 'Kotlin · APK Forge'.encode() in kotlin[kt]
kotlin[kt]=kotlin[kt].replace('"Kotlin · APK Forge"'.encode(),b'example.core.Hello.msg()')
store('kotlin-source-jar',kotlin)
# ADT project calling a real class from libs/core.jar.
manifest=noLib['mobile/src/main/AndroidManifest.xml'].replace(b'<manifest ',b'<manifest package="example.forge" ').replace(b'<application ',b'<uses-sdk android:minSdkVersion="23" android:targetSdkVersion="34"/><application ')
activity=next(s for k,s in noLib.items() if k.endswith('MainActivity.java'))
store('adt-jar',{'project.properties':b'target=android-34','src/example/forge/MainActivity.java':activity,'AndroidManifest.xml':manifest,'libs/core.jar':jar})
