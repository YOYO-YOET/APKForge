"""Loopback only. One capability per launch, no CORS, no arbitrary paths/commands."""

from concurrent.futures import ThreadPoolExecutor
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import os
from pathlib import Path
import secrets
import shutil
import subprocess
import sys
import threading
from urllib.parse import quote, urlsplit, parse_qs
import urllib.request

from . import __version__, environment
from .engine import Job
from .importer import CHUNK, UPLOAD_LIMIT
from .storage import ID, Store, write_json

PREFS = {"theme": ("light","dark","system"), "lang": ("zh","en"), "glass": ("glass","solid")}


def read_display(home):
    try:
        data = json.loads((home / "display.json").read_text(encoding="utf8"))
        if isinstance(data, dict):
            return {k:data[k] for k,values in PREFS.items() if data.get(k) in values}
    except (ValueError, OSError):
        pass
    return {}


UI = Path(__file__).resolve().parent.parent / "ui"
ASSETS = {
    "/": ("index.html", "text/html"),
    "/app.js": ("app.js", "text/javascript"),
    "/i18n.js": ("i18n.js", "text/javascript"),
    "/guide.js": ("guide.js", "text/javascript"),
    "/style.css": ("style.css", "text/css"),
    "/mark.svg": ("mark.svg", "image/svg+xml"),
}


def lock_home(home):
    lock = (home / "server.lock").open("a+b")
    try:
        if os.name == "nt":
            import msvcrt

            lock.seek(0)
            msvcrt.locking(lock.fileno(), msvcrt.LK_NBLCK, 1)
        else:
            import fcntl

            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
    except OSError:
        lock.close()
        raise RuntimeError("此目录已有运行中的 APK Forge 窗口。")
    return lock


class Server(ThreadingHTTPServer):
    daemon_threads = True

    def __init__(self, store=None):
        self.store = store or Store()
        self.file_lock = lock_home(self.store.home)
        self.store.recover()
        self.token = secrets.token_urlsafe(32)
        self.lock = threading.Lock()
        self.active = self.thread = None
        super().__init__(("127.0.0.1", 0), Handler)
        self.host = "127.0.0.1:" + str(self.server_port)
        self.url = "http://" + self.host

    def idle(self):
        if self.thread and self.thread.is_alive():
            raise ValueError("有任务正在运行，请先等待或取消")

    def launch(self, key, options=None):
        self.idle()
        self.active = Job(self.store, key, options)
        self.thread = threading.Thread(target=self.active.execute, daemon=False)
        self.thread.start()
        return self.active.snapshot()

    def server_close(self):
        if self.thread and self.thread.is_alive():
            self.active.stop.set()
            self.thread.join()
        super().server_close()
        self.file_lock.close()


def probe(url):
    try:
        with urllib.request.urlopen(
            urllib.request.Request(url, method="HEAD"), timeout=6
        ) as r:
            return f"HTTP {r.status}"
    except Exception:
        return "连接失败"


class Handler(BaseHTTPRequestHandler):
    server_version = "APKForge"

    def log_message(self, *args):
        pass

    def headers_for(self, code, kind, n, name=None):
        self.send_response(code)
        self.send_header("Content-Type", kind)
        self.send_header("Content-Length", str(n))
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("X-Frame-Options", "DENY")
        self.send_header("Referrer-Policy", "no-referrer")
        self.send_header(
            "Content-Security-Policy",
            "default-src 'self'; frame-ancestors 'none'; base-uri 'none'; object-src 'none'; form-action 'none'",
        )
        if name:
            self.send_header(
                "Content-Disposition", "attachment; filename*=UTF-8''" + quote(name)
            )
        self.end_headers()

    def reply(self, data, status=200):
        body = json.dumps(data, ensure_ascii=False).encode()
        self.headers_for(status, "application/json; charset=utf-8", len(body))
        self.wfile.write(body)

    def send_file(self, path, kind="application/octet-stream", download=True):
        if not path.is_file() or path.is_symlink():
            raise ValueError("文件不存在")
        with path.open("rb") as f:
            self.headers_for(
                200, kind, path.stat().st_size, path.name if download else None
            )
            shutil.copyfileobj(f, self.wfile, CHUNK)

    def auth(self, api=True):
        valid = (
            self.headers.get("Host") == self.server.host
            and self.headers.get("Origin", self.server.url) == self.server.url
            and self.headers.get("Sec-Fetch-Site", "none") in ("none", "same-origin")
            and (
                not api
                or secrets.compare_digest(
                    self.headers.get("X-Forge", "").encode(), self.server.token.encode()
                )
            )
        )
        if not valid:
            self.reply({"error": "请从启动器打开本地窗口"}, 403)
        return valid

    def do_GET(self):
        if not self.auth(self.path not in ASSETS):
            return
        try:
            if self.path in ASSETS:
                name, kind = ASSETS[self.path]
                self.send_file(UI / name, kind + "; charset=utf-8", False)
            elif self.path == "/api/display":
                self.reply(read_display(self.server.store.home))
            elif self.path == "/api/home":
                self.reply(
                    dict(
                        version=__version__,
                        env=environment.inspect(home=self.server.store.home),
                        history=self.server.store.history(),
                        output=str(self.server.store.output),
                    )
                )
            elif self.path == "/api/status":
                job = self.server.active
                self.reply(job.snapshot() if job else None)
            else:
                self.reply({"error": "未知请求"}, 404)
        except (ValueError, OSError) as exc:
            self.reply({"error": str(exc)}, 400)

    def do_POST(self):
        if not self.auth():
            return
        server, store = self.server, self.server.store
        self.connection.settimeout(60)
        try:
            parts = urlsplit(self.path)
            n = int(self.headers.get("Content-Length", "0"))
            if self.headers.get("Transfer-Encoding") or not 0 <= n <= UPLOAD_LIMIT:
                raise ValueError("导入上限 512 MiB")
            if parts.path == "/api/import":
                if n == 0:
                    raise ValueError("未选择文件")
                args = parse_qs(parts.query)
                name = args.get("name", ["工程"])[0][:160]
                kind = args.get("kind", ["archive"])[0]
                if kind not in ("archive", "folder"):
                    raise ValueError("导入形式不支持")
                with server.lock:
                    server.idle()
                    key = store.new_id()
                    temp = store.inputs / (key + ".part")
                    try:
                        with temp.open("xb") as f:
                            while n > 0:
                                block = self.rfile.read(min(n, CHUNK))
                                if not block:
                                    raise ValueError("传输中断")
                                f.write(block)
                                n -= len(block)
                        temp.rename(temp.with_suffix(".source"))
                        write_json(
                            temp.with_suffix(".json"), dict(name=name, kind=kind, repair=args.get("repair",["off"])[0] if args.get("repair",["off"])[0] in ("rules","05","15") else "off")
                        )
                        result = server.launch(key)
                    finally:
                        temp.unlink(missing_ok=True)
                self.reply(result)
                return
            if n > 8192:
                raise ValueError("参数过长")
            data = json.loads(self.rfile.read(n) or b"{}")
            if not isinstance(data, dict):
                raise ValueError("参数错误")
            key = str(data.get("id", ""))
            route = parts.path
            if route == "/api/remove-models":
                with server.lock:
                    server.idle()
                    for k in ("05","15"):
                        for ext in ("gguf","part"):
                            (store.home/"models"/(k+"."+ext)).unlink(missing_ok=True)
                self.reply({})
                return
            if route == "/api/display":
                if set(data) != set(PREFS) or any(data[k] not in values for k,values in PREFS.items()):
                    raise ValueError("Invalid display preference")
                with server.lock:
                    write_json(store.home / "display.json", data)
                self.reply({})
                return
            if route == "/api/probe":
                urls = [
                    "https://dl.google.com/dl/android/maven2/com/android/tools/build/gradle/maven-metadata.xml",
                    "https://repo.maven.apache.org/maven2/",
                    "https://plugins.gradle.org/m2/",
                ]
                with ThreadPoolExecutor(3) as pool:
                    self.reply(
                        dict(
                            zip(
                                ["Google Maven", "Maven Central", "Plugin Portal"],
                                pool.map(probe, urls),
                            )
                        )
                    )
                return
            if route == "/api/purge":
                if data.get("confirm") is not True:
                    raise ValueError("需要确认清理")
                with server.lock:
                    server.idle()
                    for path in store.inputs.glob("*.source"):
                        if ID.fullmatch(path.stem):
                            store.clean(path.stem)
                    server.active = None
                self.reply({})
                return
            if route == "/api/exit":
                with server.lock:
                    server.idle()
                self.reply({"closed": True})
                threading.Thread(target=server.shutdown, daemon=True).start()
                return
            if not ID.fullmatch(key):
                raise ValueError("编号无效")
            if route in ("/api/build", "/api/reopen", "/api/clean", "/api/cancel"):
                with server.lock:
                    if route == "/api/cancel":
                        if server.active and server.active.id == key:
                            server.active.stop.set()
                        self.reply({})
                    elif route == "/api/clean":
                        server.idle()
                        store.clean(key)
                        if server.active and server.active.source == key:
                            server.active = None
                        self.reply({})
                    elif route == "/api/build":
                        if not any(r["source"] == key and r["state"] == "ready" for r in store.history()):
                            raise ValueError("请先完成源码导入测试")
                        if data.get("trusted") is not True:
                            raise ValueError("请先确认源码可信")
                        self.reply(server.launch(key, data))
                    else:
                        self.reply(server.launch(key))
                return
            output = store.output / key
            report = store.report(key)
            if route == "/api/report":
                report["retained"] = (
                    store.inputs / (report["source"] + ".source")
                ).is_file()
                self.reply(report)
            elif route == "/api/open":
                if output.is_symlink() or not output.is_dir():
                    raise ValueError("目录不存在")
                if os.name == "nt":
                    os.startfile(str(output))
                else:
                    subprocess.Popen(
                        [
                            "open" if sys.platform == "darwin" else "xdg-open",
                            str(output),
                        ]
                    )
                self.reply({})
            elif route == "/api/file":
                item = data.get("file")
                if item in ("build.log", "report.json"):
                    path = output / item
                elif isinstance(item, str) and item in [
                    a["file"] for a in report["artifacts"]
                ]:
                    path = output / "apk" / item
                else:
                    raise ValueError("未找到指定产物")
                if not path.resolve().is_relative_to(output.resolve()):
                    raise ValueError("路径越界")
                self.send_file(path)
            else:
                self.reply({"error": "未知请求"}, 404)
        except (OSError, ValueError, KeyError, TypeError, RuntimeError) as exc:
            self.reply({"error": str(exc)}, 400)
