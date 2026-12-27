"""Verify the library definition AND a real call in the built DEX for each dependency sample."""
from pathlib import Path
import subprocess,sys,hashlib

results,tools=map(Path,sys.argv[1:3])
for name in ('source-jar','source-project','recover-include','local-jar','local-aar','kotlin-source-jar'):
    directory=results/name
    apk,=directory.glob('*.apk')
    build=(directory/'build.log').read_text()
    assert 'BUILD SUCCESSFUL' in build
    digest=hashlib.sha256(apk.read_bytes()).hexdigest()
    assert digest in build
    print(name,digest)
    if name in ('source-jar','source-project','kotlin-source-jar'):
        module='core' if name=='source-project' else 'forgeAuto1'
        for task in ('compileJava','jar'):
            target=f'> Task :{module}:{task}'
            assert target in build.splitlines(),target
            print(target)
    if name=='kotlin-source-jar':
        assert '> Task :app:compileDebugKotlin' in build
    dex=subprocess.check_output([str(tools/'dexdump'),'-d',str(apk)],text=True,errors='replace')
    for needle in ("Class descriptor  : 'Lexample/core/Hello;'",'invoke-static {}, Lexample/core/Hello;.msg:'):
        print(next(line.strip() for line in dex.splitlines() if needle in line))
    signature=subprocess.check_output([str(tools/'apksigner'),'verify','--verbose','--print-certs',str(apk)],text=True)
    assert 'v2 scheme (APK Signature Scheme v2): true' in signature
    print(signature)
