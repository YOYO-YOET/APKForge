"""Bounded copy into a newly created private directory, never extractall()."""

import gzip
import json
from pathlib import Path
import re
import stat
import struct
import tarfile
import unicodedata
import zipfile

MiB = 1024**2
UPLOAD_LIMIT = 512 * MiB
MAX_TOTAL = 1536 * MiB
MAX_FILE = 512 * MiB
MAX_ENTRIES = 30000
CHUNK = 256 * 1024
RESERVED = re.compile(
    r"^(con|prn|aux|nul|conin\$|conout\$|com[0-9¹²³]|lpt[0-9¹²³])(?:\.|$)", re.I
)


class Invalid(ValueError):
    pass


def safe_parts(name):
    name = unicodedata.normalize("NFC", name.replace("\\", "/")).removesuffix("/")
    parts = name.split("/")
    if (
        len(name) > 500
        or len(parts) > 40
        or any(
            p in ("", ".", "..")
            or p.endswith((" ", "."))
            or RESERVED.match(p)
            or len(p.encode()) > 240
            or re.search(r'[\x00-\x1f<>:"|?*]', p)
            for p in parts
        )
    ):
        raise Invalid("路径越界或名称不安全：" + name[:100])
    return parts


def zip_bounds(path, limit=MAX_ENTRIES):
    # Reject ZIP64 / split archives and huge central directories before Python allocates entries.
    with path.open("rb") as f:
        f.seek(max(0, path.stat().st_size - 65557))
        tail = f.read()
    pos = tail.rfind(b"PK\x05\x06")
    if pos < 0 or len(tail) - pos < 22:
        raise Invalid("ZIP 目录损坏或文件不完整")
    _, disk, first, nd, count, size, offset, length = struct.unpack_from(
        "<4s4H2IH", tail, pos
    )
    if (
        disk
        or first
        or nd != count
        or count > limit
        or size > 24 * MiB
        or offset == 0xFFFFFFFF
        or (pos >= 20 and tail[pos - 20 : pos - 16] == b"PK\x06\x07")
    ):
        raise Invalid("ZIP 分卷、ZIP64 或文件数量超限")


class Sink:
    def __init__(self, root, check, verified_ndk=False):
        self.max_total=6144*MiB if verified_ndk else MAX_TOTAL
        self.max_file=1024*MiB if verified_ndk else MAX_FILE
        self.root, self.check = root, check
        self.count = self.total = 0
        self.seen = set()

    def add(self, name, length, stream=None):
        self.check()
        self.count += 1
        parts = safe_parts(name)
        key = "/".join(parts).casefold()
        if key in self.seen:
            raise Invalid("重复路径：" + key[:100])
        self.seen.add(key)
        self.total += length
        if (
            self.count > MAX_ENTRIES
            or not 0 <= length <= self.max_file
            or self.total > self.max_total
        ):
            raise Invalid("解压体积、单文件或文件数量超限")
        if stream is None:
            return
        target = self.root.joinpath(*parts)
        target.parent.mkdir(parents=True, exist_ok=True)
        with target.open("xb") as out:
            while length:
                self.check()
                block = stream.read(min(length, CHUNK))
                if not block:
                    raise Invalid("文件提前结束")
                length -= len(block)
                out.write(block)


class TarReader:
    def __init__(self, stream, check):
        self.stream, self.check, self.left = stream, check, MAX_TOTAL + 64 * MiB

    def read(self, n):
        self.check()
        if n < 0 or n > self.left or n > 8 * MiB:
            raise Invalid("TAR 数据超限")
        data = self.stream.read(n)
        self.left -= len(data)
        return data


def unpack(path, dest, kind="archive", check=lambda: None, *, verified_ndk=False):
    path, dest = Path(path), Path(dest)
    if verified_ndk and not zipfile.is_zipfile(path):
        raise Invalid("Invalid NDK archive")
    if path.stat().st_size > (2048*MiB if verified_ndk else UPLOAD_LIMIT):
        raise Invalid("导入上限为 512 MiB")
    dest.mkdir(parents=True, exist_ok=False)
    sink = Sink(dest, check, verified_ndk)
    if kind == "folder":
        # A length-prefixed manifest followed by exact file bytes from the folder picker.
        with path.open("rb") as f:
            length = int.from_bytes(f.read(4), "big")
            if not 1 <= length <= 5 * MiB:
                raise Invalid("文件夹索引超限")
            files = json.loads(f.read(length))
            if not isinstance(files, list) or len(files) > MAX_ENTRIES:
                raise Invalid("文件夹索引异常")
            for name, size in files:
                if not isinstance(name, str) or type(size) is not int:
                    raise Invalid("文件夹条目异常")
                sink.add(name, size, f)
            if f.read(1):
                raise Invalid("文件夹长度不匹配")
    elif zipfile.is_zipfile(path):
        zip_bounds(path)
        with zipfile.ZipFile(path) as z:
            for entry in z.infolist():
                mode = stat.S_IFMT(entry.external_attr >> 16)
                if entry.flag_bits & 1 or mode not in (0, stat.S_IFREG, stat.S_IFDIR):
                    raise Invalid("拒绝加密文件、链接和设备文件")
                if entry.file_size > max(8 * MiB, entry.compress_size * 250):
                    raise Invalid("压缩比过高，可能是解压炸弹")
                if entry.is_dir():
                    sink.add(entry.orig_filename, 0)
                else:
                    with z.open(entry) as f:
                        sink.add(entry.orig_filename, entry.file_size, f)
    else:
        with path.open("rb") as f:
            compressed = f.read(2) == b"\x1f\x8b"
        with (gzip.open if compressed else open)(path, "rb") as source:
            with tarfile.open(fileobj=TarReader(source, check), mode="r|") as tar:
                for entry in tar:
                    name = entry.name
                    while name.startswith("./"):
                        name = name[2:]
                    if entry.isdir() and name in ("", "."):
                        continue
                    if entry.isdir():
                        sink.add(name, 0)
                    elif entry.isreg() and not entry.sparse:
                        with tar.extractfile(entry) as f:
                            sink.add(name, entry.size, f)
                    else:
                        raise Invalid("TAR 含链接或特殊条目")
    if not sink.count:
        raise Invalid("源码为空")
    return sink.count, sink.total
