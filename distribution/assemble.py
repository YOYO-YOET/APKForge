"""Restore pinned binaries and produce byte-identical source and preview packages."""
import hashlib
from pathlib import Path
from zipfile import ZipFile, ZipInfo

root = Path(__file__).resolve().parents[1]
d = root/'distribution'
out = root/'out'
out.mkdir(exist_ok=True)
prefix = 'APKForge-0.7.0-'

def join(key):
    return b''.join(f.read_bytes() for f in sorted((d/'parts').glob(key+'.*')))

def restore(key, file, digest):
    data=join(key)
    if hashlib.sha256(data).hexdigest()!=digest:
        raise ValueError('Invalid release payload '+key)
    file.parent.mkdir(exist_ok=True, parents=True)
    file.write_bytes(data)
    return data

runtime=restore('rt',root/'android/app/src/main/assets/arm-runtime.zip','11fee4e556cd604566b76703ff80bb866b2d34ab70c026a1eaed15d7e2860d3f')
restore('llama-src',root/'third_party/llama.cpp-b5046.tar.gz','694c69e7975a5950797e068d896c1fbafc45269c03164a64ae49754273eb5e4d')
restore('jdk-src',out/'APKForge-OpenJDK-Sources.zip','e348f3cb001fbde423f42551ea85d9db93aeb0fc8d5ac40832682fcf308bc401')
restore('winpkg',out/(prefix+'Windows-x64.zip'),'b15dd2fbb860a30d9cc04351836750a0aa303d2421f3b5cb46e4e1edb9c93e0e')
apk=(d/'apk-start').read_bytes()+runtime+(d/'apk-end').read_bytes()
if hashlib.sha256(apk).hexdigest()!='4c641cc060a15ec54d1b69c73ad9bcbb329b7561863fa497b2d450fd06dc51af':
    raise ValueError('Unexpected APK')
(out/(prefix+'arm64.apk')).write_bytes(apk)
for name in ['CHANGELOG','TEST-REPORT']:
    (out/(prefix+name+'.md')).write_bytes((root/(name+'.md')).read_bytes())
with ZipFile(out/(prefix+'Source.zip'),'w') as z:
    for file in sorted((d/'source-files.txt').read_text().splitlines()):
        item=ZipInfo('APKForge/'+file,(2026,12,27,0,0,0))
        item.create_system=3
        item.external_attr=(0o100755 if file.endswith(('gradlew','.sh','.so')) else 0o100644)<<16
        z.writestr(item,(root/file).read_bytes())
with ZipFile(out/(prefix+'Verification.zip'),'w') as z:
    for f in sorted((root/'verification').glob('*')):
        item=ZipInfo(f.name,(2026,12,27,0,0,0));item.create_system=3;item.external_attr=0o100644<<16
        z.writestr(item,f.read_bytes())
