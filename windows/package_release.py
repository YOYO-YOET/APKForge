"""Assemble the standalone desktop app using only verified redistributables.

Run with Python 3.11+ and Zig, and optionally NSIS, on Linux or Windows.
No source archives, browser UI, web servers, private keys or user state in the payload.
"""
import argparse
import hashlib
from pathlib import Path
import os
import re
import shutil
import struct
import subprocess
import sys
import tempfile
import urllib.request
import zipfile

from forge import __version__

ROOT = Path(__file__).resolve().parent
NATIVE = ROOT/"native"
RUNTIME = "https://www.python.org/ftp/python/3.13.12/python-3.13.12-embed-amd64.zip"
DIGEST = "76f238f606250c87c6beac75dccd35ee99070a13490555936abb6cb64ecce3d0"
WHEELS = {
    "PySide6_Essentials-6.8.3-cp39-abi3-win_amd64.whl":"3c0fae5550aff69f2166f46476c36e0ef56ce73d84829eac4559770b0c034b07",
    "shiboken6-6.8.3-cp39-abi3-win_amd64.whl":"bca3a94513ce9242f7d4bbdca902072a1631888e0aa3a8711a52cc5dbe93588f"
}
QT = {"QtCore.pyd","QtGui.pyd","QtWidgets.pyd","Qt6Core.dll","Qt6Gui.dll","Qt6Widgets.dll",
      "pyside6.abi3.dll","plugins/platforms/qwindows.dll","plugins/imageformats/qico.dll"}
CPP = {"msvcp140.dll","msvcp140_1.dll","msvcp140_2.dll","msvcp140_codecvt_ids.dll","concrt140.dll",
       "vcruntime140.dll","vcruntime140_1.dll"}


def digest(path):
    with path.open("rb") as data:
        return hashlib.file_digest(data,"sha256").hexdigest()


def write(path, data):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_bytes(data)


def verify_gui(path):
    data=path.read_bytes()
    at=struct.unpack_from("<I",data,60)[0]
    if data[at:at+6]!=b"PE\0\0\x64\x86" or struct.unpack_from("<H",data,at+24+68)[0]!=2:
        raise ValueError("Launcher must be a Windows x64 GUI application")
    if b"Py_Main" not in data or "python313.dll".encode("utf-16le") not in data:
        raise ValueError("Launcher does not embed the expected CPython entry")


def launcher(output, zig):
    subprocess.run([zig,"cc","-target","x86_64-windows-gnu","-Os","-s","-municode",
                    "-Wl,--subsystem,windows","-fno-sanitize=undefined","launcher.c","launcher.rc",
                    "-lshell32","-luser32","-o",str(output.resolve())],cwd=NATIVE,check=True)
    verify_gui(output)


def acquire(folder):
    folder.mkdir(parents=True,exist_ok=True)
    if any(not (folder/name).is_file() for name in WHEELS):
        subprocess.run([sys.executable,"-m","pip","download","--only-binary=:all:",
                        "--platform","win_amd64","--python-version","313","--implementation","cp","--abi","abi3",
                        "--dest",str(folder),"--no-deps","PySide6-Essentials==6.8.3","shiboken6==6.8.3"],check=True)
    for name, expected in WHEELS.items():
        if digest(folder/name)!=expected:
            raise ValueError("Wheel digest mismatch: "+name)


def payload(dest, exe, runtime, wheels):
    verify_gui(exe)
    if digest(runtime)!=DIGEST:
        raise ValueError("Unexpected embedded Python digest")
    acquire(wheels)
    dest.mkdir()
    shutil.copy2(exe,dest/"APKForge.exe")
    paths=[Path(file) for file in ("desktop.py","LICENSE","NOTICE.md","README.md","CHANGELOG.md","SECURITY.md",
        "native/APKForge.ico","native/repair.jar","native/forgeai.exe","native/NOTICE.md",
        "native/LICENSE.llama.cpp","native/LICENSE.Qwen","native/LICENSE.LLVM")]
    for group,extensions in (("forge",{".py",".tsv"}),("licenses",{".txt"})):
        paths.extend(p.relative_to(ROOT) for p in sorted((ROOT/group).rglob("*"))
                     if p.is_file() and p.suffix in extensions and p.name!="server.py")
    for rel in paths:
        file=ROOT/rel
        if file.is_symlink() or not file.resolve().is_relative_to(ROOT):
            raise ValueError("Unexpected payload input "+str(file))
        write(dest/rel,file.read_bytes())
    samples=ROOT.parent/"android/app/src/main/assets/samples"
    for name in ("java","kotlin","multi","ai-repair"):
        write(dest/"samples"/(name+".zip"),(samples/(name+".zip")).read_bytes())
    base=dest/"runtime"
    with zipfile.ZipFile(runtime) as z:
        for name in z.namelist():
            data=z.read(name)
            if name=="python313._pth":
                data=b"python313.zip\r\n.\r\n..\r\n"
            write(base/name,data)
    for filename in WHEELS:
        with zipfile.ZipFile(wheels/filename) as z:
            for name in z.namelist():
                package,_,target=name.partition("/")
                if package not in ("PySide6","shiboken6"):
                    continue
                files=QT if package=="PySide6" else {"Shiboken.pyd","shiboken6.abi3.dll"}
                if target in files|CPP or re.fullmatch(r"[_a-zA-Z0-9]+\.py",target):
                    write(base/name,z.read(name))
    for rel in QT:
        if not (base/"PySide6"/rel).is_file():
            raise FileNotFoundError(rel)
    write(dest/"SHA256SUMS.txt","".join(
        digest(p)+"  "+p.relative_to(dest).as_posix()+"\n" for p in sorted(dest.rglob("*")) if p.is_file()
    ).encode())


def installer(payload, target, makensis, temp):
    remove=temp/"remove.nsh"
    with remove.open("w",encoding="utf8") as out:
        for path in sorted(payload.rglob("*"),reverse=True):
            name=str(path.relative_to(payload)).replace("/","\\")
            print(('Delete' if path.is_file() else 'RMDir')+' "$INSTDIR\\'+name+'"',file=out)
    switch="/" if os.name=="nt" else "-"
    subprocess.run([makensis,switch+"V2",switch+"DOUTPUT="+str(target.resolve()),
                    switch+"DPAYLOAD="+str(payload.resolve()),switch+"DREMOVE_LIST="+str(remove.resolve()),
                    "installer.nsi"],cwd=NATIVE,check=True)
    if not target.is_file() or target.stat().st_size<10_000_000:
        raise ValueError("Installer payload missing")


def main():
    p=argparse.ArgumentParser()
    p.add_argument("--runtime",type=Path)
    p.add_argument("--wheels",type=Path)
    p.add_argument("--launcher",type=Path)
    p.add_argument("--zig",default="zig")
    p.add_argument("--makensis",help="Optional makensis executable")
    p.add_argument("--out",type=Path,default=ROOT/"dist")
    args=p.parse_args()
    args.out.mkdir(parents=True,exist_ok=True)
    with tempfile.TemporaryDirectory(dir=args.out) as folder:
        temp=Path(folder).resolve()
        exe=args.launcher or temp/"APKForge.exe"
        if not args.launcher:
            launcher(exe,args.zig)
        runtime=args.runtime or temp/"python.zip"
        if not args.runtime:
            urllib.request.urlretrieve(RUNTIME,runtime)
        dest=temp/"APKForge"
        payload(dest,exe,runtime,args.wheels or temp/"wheels")
        stem=f"APKForge-{__version__}-Windows-x64"
        target=args.out/(stem+"-Portable.zip")
        with zipfile.ZipFile(temp/target.name,"w",zipfile.ZIP_DEFLATED,compresslevel=6) as z:
            for file in sorted(dest.rglob("*")):
                if file.is_file():
                    z.write(file,file.relative_to(temp).as_posix())
        with zipfile.ZipFile(temp/target.name) as z:
            if z.testzip() is not None:
                raise ValueError("Portable archive CRC failure")
        (temp/target.name).replace(target)
        print(digest(target),target.name,flush=True)
        if args.makensis:
            target=args.out/(stem+"-Setup.exe")
            installer(dest,temp/target.name,args.makensis,temp)
            (temp/target.name).replace(target)
            print(digest(target),target.name,flush=True)


if __name__=="__main__":
    main()
