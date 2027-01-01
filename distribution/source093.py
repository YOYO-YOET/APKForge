"""Create a source-only snapshot from the repository working tree."""
from pathlib import Path
import argparse
import hashlib
import subprocess
import zipfile
from restore_inputs import ROOT, INPUTS, restore


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("output", type=Path)
    output = parser.parse_args().output
    names = {".gitignore", "README.md", "LICENSE", "BUILD.md", "RELEASE.md", "TEST-REPORT.md",
             "CHANGELOG.md", "AUDIT.md", "HOTFIX-0.9.4.md", "distribution/restore_inputs.py", "distribution/source093.py",
             ".github/workflows/release.yml"}
    for key, (name, digest) in INPUTS.items():
        restore(key, name, digest)
        names.add(name)
    tracked = subprocess.check_output(["git", "ls-files", "-co", "--exclude-standard", "-z",
                                      "--", "android", "windows"], cwd=ROOT)
    names.update(p.decode() for p in tracked.split(b"\0") if p)
    output.parent.mkdir(exist_ok=True, parents=True)
    with zipfile.ZipFile(output, "x", zipfile.ZIP_DEFLATED, compresslevel=6) as z:
        for name in sorted(names):
            path = ROOT / name
            if path.is_symlink() or not path.resolve().is_relative_to(ROOT):
                raise ValueError(name)
            if (path.suffix.lower() in {".p12",".pfx",".jks",".pem",".key",".pass",".keystore",".apk",".aab",".pyc",".idsig"}
                or path.name.startswith(".env") or path.name=="local.properties" or
                set(path.parts) & {"__pycache__", ".gradle", "build"}):
                raise ValueError(name)
            mode = zipfile.ZIP_STORED if path.suffix in {".zip", ".gz", ".jar"} else zipfile.ZIP_DEFLATED
            z.write(path, "APKForge/"+name, compress_type=mode)
    with zipfile.ZipFile(output) as z:
        if len(z.namelist())!=len(names) or z.testzip() is not None:
            raise ValueError("CRC or count mismatch")
        for name in names:
            with (ROOT/name).open("rb") as src, z.open("APKForge/"+name) as dest:
                if hashlib.file_digest(src,"sha256").digest()!=hashlib.file_digest(dest,"sha256").digest():
                    raise ValueError(name)
    print("Verified", len(names), "source files")


if __name__ == "__main__":
    main()
