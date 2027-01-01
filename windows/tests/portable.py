"""Validate PE imports, archive hashes and the isolated interpreter layout on any host."""
from pathlib import Path
from zipfile import ZipFile
import hashlib
import sys
import pefile

with ZipFile(sys.argv[1]) as archive:
    files = archive.namelist()
    assert len(set(item.lower() for item in files)) == len(files)
    assert all(item.startswith("APKForge/") and ".." not in Path(item).parts for item in files)
    assert not any(item.endswith((".cmd", "/server.py", ".html")) for item in files)
    assert archive.testzip() is None
    for line in archive.read("APKForge/SHA256SUMS.txt").decode().splitlines():
        digest, name = line.split("  ", 1)
        assert digest == hashlib.sha256(archive.read("APKForge/" + name)).hexdigest(), name
    assert archive.read("APKForge/runtime/python313._pth").splitlines() == [b"python313.zip", b".", b".."]
    binaries = [item for item in files if item.lower().endswith((".pyd", ".exe", ".dll"))]
    names = {Path(item).name.lower() for item in binaries}
    assert {"qwindows.dll","qt6widgets.dll","python313.dll","python3.dll","apkforge.exe","qico.dll"} <= names
    external = set()
    for item in binaries:
        pe = pefile.PE(data=archive.read(item), fast_load=True)
        assert pe.FILE_HEADER.Machine == 0x8664, item
        if item == "APKForge/APKForge.exe":
            assert pe.OPTIONAL_HEADER.Subsystem == 2
        pe.parse_data_directories(directories=[1,13])
        for field in ["DIRECTORY_ENTRY_IMPORT","DIRECTORY_ENTRY_DELAY_IMPORT"]:
            for dep in getattr(pe,field,[]):
                lib = dep.dll.decode().lower()
                if lib not in names and not lib.startswith(("api-ms-", "ext-ms-")):
                    external.add(lib)
        pe.close()
    print(len(files), "files validated,", len(binaries), "x64 PE files, GUI subsystem 2")
    print("External DLLs:", sorted(external))
    assert not any(lib.startswith(("qt6","python","shiboken","pyside","msvcp","vcruntime","libcrypto","libssl")) for lib in external)
