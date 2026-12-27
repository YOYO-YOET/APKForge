"""Additional packaging fixtures. Only use in an empty fixture directory."""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
import sys
base=Path(sys.argv[1])
def save(case,entries):
    with ZipFile(base/(case+'.zip'),'w',ZIP_DEFLATED) as out:
        for name,data in entries.items():out.writestr('sample/'+name,data)
def load(kind):
    with ZipFile(base/(kind+'.zip')) as z:
        return {n.split('/nested/demo/')[1]:z.read(n) for n in z.namelist() if '/nested/demo/' in n}
j=load('java')
kt=load('kotlin')
save('no-settings',{p:s for p,s in load('multi').items() if not p.startswith('settings')})
save('only-module',{p[4:]:s for p,s in j.items() if p.startswith('app/')})
save('solo-kotlin',{p.replace('app/','mobile/'):s for p,s in kt.items() if p.startswith('app/')})
mf=j['app/src/main/AndroidManifest.xml'].decode().replace('<manifest ','<manifest package="example.forge" android:versionCode="7" android:versionName="1.2.0" ').replace('<application ', '<uses-sdk android:minSdkVersion="23" android:targetSdkVersion="34"/>\n<application ')
src=next(s for p,s in j.items() if p.endswith('.java'))
ks=next(s for p,s in kt.items() if p.endswith('.kt'))
flat={'AndroidManifest.xml':mf,'src/example/forge/MainActivity.java':src}
save('classic',flat)
save('bare-kotlin',{'app/src/main/AndroidManifest.xml':mf,'app/src/main/kotlin/example/forge/MainActivity.kt':ks})
save('unsafe-xml',{**flat,'AndroidManifest.xml':'<!DOCTYPE manifest>'+mf})
save('ambiguous',{**flat,**{'other/'+p:s for p,s in flat.items()}})
save('flat-key',{**flat,'assets/secret.jks':'fixture'})
save('malformed',{**flat,'AndroidManifest.xml':mf.replace('example.forge"', 'example.$forge"')})
save('unsafe-build',{**flat,'build.gradle':'println("unsupported build")'})
save('web-only',{'index.html':'<html></html>'})
