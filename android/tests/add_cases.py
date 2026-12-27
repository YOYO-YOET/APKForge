import zipfile,sys
from pathlib import Path
d=Path(sys.argv[1])
for case in ('common','cancel','injection','slip','bomb','duplicate','bad-sdk','broken-java','invalid'):
    with zipfile.ZipFile(d/'java.zip') as src, zipfile.ZipFile(d/(case+'.zip'),'w',zipfile.ZIP_DEFLATED) as dest:
        if case=='slip': dest.writestr('../outside',"x")
        if case=='bomb': dest.writestr('large',b'0'*(9*1024**2))
        if case=='duplicate': dest.writestr('Test','x');dest.writestr('test','y')
        if case=='invalid': dest.writestr('invalid/settings.gradle',"include(':missing')"); continue
        for name in src.namelist():
            data=src.read(name)
            if name.endswith('/app/build.gradle'):
                if case=='injection': data+=b"\nSystem.getenv()\n"
                if case=='common':data+=b'\ndependencies { implementation "com.google.code.gson:gson:2.10.1" }\n'
                if case=='bad-sdk':data=data.replace(b'compileSdk = 34',b'compileSdk = 99')
            if name.endswith('.java'):
                if case=='broken-java': data+=b'\nnot java;\n'
                if case=='common':data=data.replace(b'"Built with APK Forge"',b'new com.google.gson.Gson().toJson("ok")')
            dest.writestr(name,data)
