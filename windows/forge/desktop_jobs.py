"""Desktop requests are immutable snapshots. Only one worker may own a tool directory."""
from collections import deque
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass, field
import hashlib
import json
import os
from pathlib import Path
import re
import stat
import threading

from . import environment, provision
from .diagnostics import diagnose, redact
from .engine import Cancelled, Job
from .importer import CHUNK, MAX_ENTRIES, MAX_TOTAL, UPLOAD_LIMIT, safe_parts
from .storage import ID, write_json

# Build outputs should not become inputs. Keep legitimate packages named "build" under src/.
EXCLUDED = {".git", ".gradle", ".idea", ".cxx", "__MACOSX", "__pycache__"}


def regular(path, folder=False):
    st = path.lstat()
    if getattr(st, "st_file_attributes", 0) & stat.FILE_ATTRIBUTE_REPARSE_POINT:
        raise ValueError("Junction / reparse point: " + path.name)
    if not (stat.S_ISDIR if folder else stat.S_ISREG)(st.st_mode):
        raise ValueError("Unsupported file or link: " + path.name)
    return st


def folder_entries(path, check):
    regular(path, True)
    items, size = [], 0

    def onerror(error):
        raise error

    for base, folders, files in os.walk(path, onerror=onerror, followlinks=False):
        check()
        base = Path(base)
        for name in sorted(folders):
            if name in EXCLUDED or (name == "build" and any((base / f).is_file() for f in ("build.gradle", "build.gradle.kts"))):
                folders.remove(name)
                continue
            regular(base / name, True)
        for name in sorted(files):
            check()
            file = base / name
            relative = file.relative_to(path).as_posix()
            safe_parts(relative)
            entry = regular(file)
            size += entry.st_size
            if size > min(MAX_TOTAL, UPLOAD_LIMIT) or len(items) >= MAX_ENTRIES:
                raise ValueError("Folder exceeds import limit / 文件夹超出限制")
            items.append((relative, entry.st_size))
    if not items:
        raise ValueError("Empty folder / 空文件夹")
    return items


def copy_to(path, out, size, check):
    before = regular(path)
    if before.st_size != size or out.tell() + size > UPLOAD_LIMIT:
        raise ValueError("File changed or exceeds 512 MiB / 文件已更改或超过限制")
    with path.open("rb") as stream:
        if not os.path.samestat(before, os.fstat(stream.fileno())):
            raise ValueError("Source changed during import")
        while size:
            check()
            part = stream.read(min(size, CHUNK))
            if not part:
                raise ValueError("Incomplete import / 导入未完成")
            out.write(part)
            size -= len(part)
        if stream.read(1) or before.st_mtime_ns != os.fstat(stream.fileno()).st_mtime_ns:
            raise ValueError("Source changed during import")


def snapshot(store, path, repair, offline, tools, check, previous=""):
    """Also used for rollback. Reimport the same original bytes, never the patched tree."""
    if repair not in ("off", "rules", "05", "15"):
        raise ValueError("Invalid repair mode")
    if previous:
        if not ID.fullmatch(previous):
            raise ValueError("Invalid import")
        meta = json.loads((store.inputs / (previous + ".json")).read_text(encoding="utf8"))
        path, name, kind = store.inputs / (previous + ".source"), meta["name"], meta["kind"]
    else:
        path = Path(path).absolute()
        name, kind = path.name, "folder" if path.is_dir() else "archive"
        if kind == "folder" and store.home.is_relative_to(path.resolve()):
            raise ValueError("Select a project outside the workspace / 请勿导入包含工作区的目录")
    key = store.new_id()
    part = store.inputs / (key + ".part")
    try:
        with part.open("xb") as out:
            if kind == "folder" and not previous:
                files = folder_entries(path, check)
                raw = json.dumps(files, ensure_ascii=False, separators=(",", ":")).encode()
                if len(raw) > 5 * 1024**2:
                    raise ValueError("Folder index too large")
                out.write(len(raw).to_bytes(4, "big"))
                out.write(raw)
                for relative, size in files:
                    copy_to(path / relative, out, size, check)
            else:
                copy_to(path, out, regular(path).st_size, check)
        if previous and meta.get("testedSHA256"):
            with part.open("rb") as data:
                if hashlib.file_digest(data, "sha256").hexdigest() != meta["testedSHA256"]:
                    raise ValueError("Stored input changed / 原始快照已变化，请重新导入")
        check()
        part.rename(part.with_suffix(".source"))
        write_json(part.with_suffix(".json"), dict(name=name, kind=kind, repair=repair, offline=offline, tools=tools))
        return key
    except Exception:
        part.unlink(missing_ok=True)
        store.clean(key)
        raise


def default_project():
    return dict(agp="8.7.3", gradle="8.9", distribution="gradle-8.9-bin.zip",
                official=True, checksum="", modules=[dict(compile="35", buildTools="34.0.0")])


def inspection(home, info, online=False):
    info = dict(info or default_project())
    provision.resolve_gradle(home, info, online)
    return info, environment.inspect(info, home)


@dataclass(eq=False)
class Request:
    kind: str
    name: str
    path: str = ""
    source: str = ""
    options: dict = field(default_factory=dict)
    job: object = None
    result: dict = field(default_factory=dict)
    stop: threading.Event = field(default_factory=threading.Event)
    note: str = ""
    progress: object = None

    def check(self):
        if self.stop.is_set():
            raise Cancelled()

    def cancel(self):
        self.stop.set()
        if self.job:
            self.job.stop.set()

    def status(self):
        if self.result:
            return self.result
        if self.job:
            return self.job.snapshot()
        return dict(name=self.name, state="running" if self.note else "queued", stage=self.note,
                    download=self.progress, lines=[self.note] if self.note else [])

    def run(self, store):
        key = None
        try:
            self.check()
            if self.kind in ("check", "install"):
                self.note = "Environment / 构建环境"
                home = store.home
                install = self.kind == "install"
                if install and (self.options.get("offline") or not self.options.get("acceptSDK")):
                    raise ValueError("Downloads not authorized / 未授权下载")
                info, env = inspection(home, self.options.get("project"), install)
                if install and env["install"]:
                    def update(part, done, total):
                        self.progress = dict(part=part, done=done, total=total)
                    provision.install(home, info, env["install"], self.check,
                                      lambda line: setattr(self, "note", line), update)
                    env = environment.inspect(info, home)
                self.check()
                return dict(name=self.name, state="needs_tools" if env["errors"] else "available",
                            stage=self.note, env=env, project=info, lines=env["errors"] + env["warnings"])
            if self.kind == "import":
                self.note = "Import / 导入"
                key = snapshot(store, self.path, self.options.get("repair", "off"),
                               self.options.get("offline", False), self.options.get("tools", False),
                               self.check, self.source)
                self.job = Job(store, key)
            elif self.kind == "build":
                if not re.fullmatch(r"[A-Za-z][A-Za-z0-9_]{0,63}|", self.options.get("flavor", "")):
                    raise ValueError("Invalid flavor / 无效渠道")
                self.job = Job(store, self.source, dict(self.options))
            else:
                raise ValueError("Unknown task")
            if self.stop.is_set():
                self.job.stop.set()
            return self.job.execute()
        except Cancelled:
            if key and not self.job:
                store.clean(key)
            return dict(name=self.name, state="cancelled", lines=[])
        except Exception as exc:
            if key and not self.job:
                store.clean(key)
            message = redact(str(exc) or type(exc).__name__)
            return dict(name=self.name, state="failed", lines=[message], diagnosis=diagnose([message], numbered=False))


class SerialQueue:
    """All queue mutations happen on the UI thread. A worker never touches a widget."""
    def __init__(self, store):
        self.store = store
        self.executor = ThreadPoolExecutor(max_workers=1, thread_name_prefix="forge")
        self.pending = deque()
        self.current = None
        self.future = None

    def add(self, request):
        self.pending.append(request)
        if self.current is None:
            self.advance()
        return request

    def advance(self):
        completed = None
        if self.future and self.future.done():
            completed = self.current
            completed.result = self.future.result()
            self.current = self.future = None
        if not self.current and self.pending:
            self.current = self.pending.popleft()
            self.future = self.executor.submit(self.current.run, self.store)
        return completed

    def cancel(self, request):
        request.cancel()
        if request in self.pending:
            self.pending.remove(request)
            request.result = dict(name=request.name, state="cancelled", lines=[])

    def abort(self):
        for request in list(self.pending):
            self.cancel(request)
        if self.current:
            self.current.cancel()

    def close(self):
        self.abort()
        self.executor.shutdown(wait=True, cancel_futures=True)

