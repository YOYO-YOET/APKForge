"""Build the source and Windows portable ZIPs from an allowlist."""

import argparse
import hashlib
from pathlib import Path
import tempfile
import urllib.request
import zipfile
from forge import __version__
from tests.samples import generate

ROOT = Path(__file__).resolve().parent
PYTHON_URL = "https://www.python.org/ftp/python/3.13.12/python-3.13.12-embed-amd64.zip"
PYTHON_SHA256 = "76f238f606250c87c6beac75dccd35ee99070a13490555936abb6cb64ecce3d0"


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--runtime", type=Path, help="Local official embeddable ZIP")
    parser.add_argument("--out", type=Path, default=ROOT / "dist")
    parser.add_argument("--source-only", action="store_true")
    args = parser.parse_args()
    args.out.mkdir(parents=True, exist_ok=True)
    files = [
        "start.py",
        "native/repair.jar","native/Bridge.java","native/forgeai.exe","native/LICENSE.llama.cpp","native/LICENSE.Qwen","native/NOTICE.md","native/LICENSE.LLVM",
        "Start.cmd",
        "windows_sandbox.py",
        "Sandbox.cmd",
        "README.md",
        "LICENSE",
        "CHANGELOG.md",
        "SECURITY.md",
        "pyproject.toml",
        "package_release.py",
        ".gitignore",
    ]
    for sub, exts in [
        ("forge", {".py", ".tsv"}),
        ("ui", {".js", ".html", ".css", ".svg"}),
        ("tests", {".py"}),
        (".github", {".yml", ".md"}),
        ("docs", {".md", ".json"}),
    ]:
        files.extend(
            p.relative_to(ROOT).as_posix()
            for p in sorted((ROOT / sub).rglob("*"))
            if p.is_file() and p.suffix in exts
        )
    with tempfile.TemporaryDirectory() as temp:
        temp = Path(temp)
        for name in ["Source"] if args.source_only else ["Source", "Windows-x64"]:
            path = args.out / f"APKForge-{__version__}-{name}.zip"
            with zipfile.ZipFile(path, "w", zipfile.ZIP_DEFLATED, compresslevel=7) as z:
                for file in files:
                    p = ROOT / file
                    if p.is_symlink() or not p.resolve().is_relative_to(ROOT):
                        raise ValueError("Refusing non-project file " + file)
                    content = p.read_bytes()
                    if file.endswith(".cmd"):
                        content = content.replace(b"\r\n", b"\n").replace(b"\n", b"\r\n")
                    z.writestr("APKForge/" + file, content)
                if name == "Windows-x64":
                    py = args.runtime
                    if not py:
                        py = temp / "runtime.zip"
                        urllib.request.urlretrieve(PYTHON_URL, py)
                    if hashlib.sha256(py.read_bytes()).hexdigest() != PYTHON_SHA256:
                        raise ValueError("Unexpected Windows runtime digest")
                    with zipfile.ZipFile(py) as runtime:
                        for member in runtime.namelist():
                            data = runtime.read(member)
                            if member == "python313._pth":
                                data = b"python313.zip\r\n.\r\n..\r\n"
                            z.writestr("APKForge/runtime/" + member, data)
                    generate(temp / "samples")
                    for example in ("java", "kotlin", "multi"):
                        z.write(
                            temp / "samples" / (example + ".zip"),
                            "APKForge/examples/" + example + ".zip",
                        )
            with zipfile.ZipFile(path) as z:
                if z.testzip():
                    raise RuntimeError("Damaged archive")
            print(path.name, path.stat().st_size, hashlib.sha256(path.read_bytes()).hexdigest())


if __name__ == "__main__":
    main()
