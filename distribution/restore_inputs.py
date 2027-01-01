"""Rehydrate build inputs from repository parts. Source ZIP includes both files."""
import hashlib
from pathlib import Path
from tempfile import NamedTemporaryFile

ROOT = Path(__file__).resolve().parents[1]
INPUTS = {
    "rt": ("android/app/src/main/assets/arm-runtime.zip", "11fee4e556cd604566b76703ff80bb866b2d34ab70c026a1eaed15d7e2860d3f"),
    "llama-src": ("third_party/llama.cpp-b5046.tar.gz", "694c69e7975a5950797e068d896c1fbafc45269c03164a64ae49754273eb5e4d"),
}


def restore(key, path, expected):
    target = ROOT / path
    if target.is_file():
        with target.open("rb") as stream:
            if hashlib.file_digest(stream, "sha256").hexdigest() != expected:
                raise ValueError("Existing input differs, left unchanged: " + path)
    else:
        target.parent.mkdir(parents=True, exist_ok=True)
        h = hashlib.sha256()
        with NamedTemporaryFile(dir=target.parent, delete=False) as f:
            temp = Path(f.name)
        try:
            with temp.open("wb") as output:
                for part in sorted((ROOT / "distribution/parts").glob(key + ".*")):
                    data = part.read_bytes()
                    h.update(data)
                    output.write(data)
            if h.hexdigest() != expected:
                raise ValueError("Missing or invalid parts: " + key)
            temp.rename(target)
        finally:
            temp.unlink(missing_ok=True)
    print("OK", path)


if __name__ == "__main__":
    for key, (path, expected) in INPUTS.items():
        restore(key, path, expected)
