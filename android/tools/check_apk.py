"""Check every ELF in both the APK and the nested JDK. Verify the runtime archive hash."""
from pathlib import Path
import sys, json, zipfile, hashlib, io
from check_elf_alignment import inspect_elf

with zipfile.ZipFile(sys.argv[1]) as apk:
    embedded=apk.read("assets/arm-runtime.zip")
    assert hashlib.sha256(embedded).hexdigest()=="11fee4e556cd604566b76703ff80bb866b2d34ab70c026a1eaed15d7e2860d3f"
    elfs={}
    with zipfile.ZipFile(io.BytesIO(embedded)) as arm:
        for z in (apk,arm):
            for p in z.namelist():
                with z.open(p) as fp:
                    if fp.read(4)==b"\x7fELF":
                        elfs[p]=inspect_elf(z.read(p))
        assert not any(n.startswith('jdk/bin/') for n in arm.namelist())
    for name in ("libaapt2.so","libjdkjava.so","libwatch.so"):
        assert "lib/arm64-v8a/"+name in elfs
    passed=all(e["aligned"] for e in elfs.values())
    print(json.dumps({"elf_count":len(elfs),"passed":passed,"entries":elfs},indent=2))
    if not passed: sys.exit(1)
