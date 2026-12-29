"""Restore pinned binaries and produce byte-identical source and preview packages."""
import hashlib
from pathlib import Path
from zipfile import ZipFile, ZipInfo

root = Path(__file__).resolve().parents[1]
d = root/'distribution'
out = root/'out'
out.mkdir(exist_ok=True)
prefix = 'APKForge-0.9.2-'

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

from io import BytesIO
# Reuse the pinned Windows runtime and examples. Store replacements without
# compression so the package digest does not depend on the host zlib version.
base=join('winpkg')
if hashlib.sha256(base).hexdigest()!='b15dd2fbb860a30d9cc04351836750a0aa303d2421f3b5cb46e4e1edb9c93e0e':
    raise ValueError('Unexpected desktop runtime')
def put(z,name,data,executable=False):
    info=ZipInfo(name,(2026,12,29,0,0,0))
    info.create_system=3
    info.external_attr=(0o100755 if executable else 0o100644)<<16
    z.writestr(info,data)
with ZipFile(BytesIO(base)) as old, ZipFile(out/(prefix+'Windows-x64.zip'),'w') as z:
    for item in old.namelist():
        path=item.split('/',1)[1]
        data=old.read(item) if path.startswith(('runtime/','examples/','.github/')) else (root/'windows'/path).read_bytes()
        put(z,item,data)
    put(z,"APKForge/forge/diagnostics.tsv",(root/"windows/forge/diagnostics.tsv").read_bytes())
    put(z,"APKForge/tests/diagnosis_ui.py",(root/"windows/tests/diagnosis_ui.py").read_bytes())
    put(z,"APKForge/tests/diagnosis_build.py",(root/"windows/tests/diagnosis_build.py").read_bytes())
for key,label in [('main','arm64'),('side','Compat-arm64')]:
    apk=join('v902-'+key+'-start')+runtime+join('v902-'+key+'-end')
    (out/(prefix+label+'.apk')).write_bytes(apk)
for name in ['CHANGELOG','TEST-REPORT']:
    (out/(prefix+name+'.md')).write_bytes((root/(name+'.md')).read_bytes())
with ZipFile(out/(prefix+'Source.zip'),'w') as z, ZipFile(out/(prefix+'Verification.zip'),'w') as v:
    for file in sorted((d/'source-files.txt').read_text().splitlines()):
        data=(root/file).read_bytes()
        put(z,'APKForge/'+file,data,file.endswith(('gradlew','.sh','.so')))
        if file.startswith('verification/'):
            put(v,file.split('/',1)[1],data)
