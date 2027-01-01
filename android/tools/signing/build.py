"""Build with JDK 17. Bind to an inspected, unsigned release APK."""
import argparse
import hashlib
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory
import zipfile

base = Path(__file__).resolve().parent
parser = argparse.ArgumentParser()
parser.add_argument("apk", type=Path)
parser.add_argument("jar", type=Path)
args = parser.parse_args()
lib = base.parents[1] / "app/libs/apksig-8.5.2.jar"
with args.apk.open("rb") as stream:
    digest = hashlib.file_digest(stream, "sha256").hexdigest()
with TemporaryDirectory() as folder:
    subprocess.run(["javac", "--release", "11", "-encoding", "UTF-8", "-cp", str(lib), "-d", folder,
                    str(base / "CompatSigner.java")], check=True)
    with zipfile.ZipFile(lib) as jar, zipfile.ZipFile(args.jar, "w", zipfile.ZIP_DEFLATED) as out:
        out.writestr("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\r\nMain-Class: CompatSigner\r\n\r\n")
        for name in jar.namelist():
            if name.endswith(".class"):
                out.writestr(name, jar.read(name))
        out.write(Path(folder) / "CompatSigner.class", "CompatSigner.class")
        out.writestr("unsigned.sha256", digest)
        out.write(base.parents[1] / "app/src/main/assets/licenses/Qwen-Apache-2.0.txt", "LICENSE-apksig.txt")
print("Bound to SHA-256", digest)
