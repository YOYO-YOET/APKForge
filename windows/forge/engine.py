import hashlib
import copy
from collections import deque
import json
import os
from pathlib import Path
import shutil
import threading
import time
from datetime import datetime

from . import __version__, apk, environment, provision
from .adapters import gradle
from .diagnostics import redact, diagnose, diagnose_job
from .importer import unpack
from .process import child_env, run
from .scanner import scan
from .storage import ID, write_json
from .preflight import inspect as preflight


class Cancelled(Exception):
    pass


class Job:
    def __init__(self, store, source, options=None):
        if not ID.fullmatch(source):
            raise ValueError("不存在的源码")
        self.store, self.options = store, options
        self.source = source
        self.archive = store.inputs / (source + ".source")
        self.meta = json.loads(
            (store.inputs / (source + ".json")).read_text(encoding="utf8")
        )
        if not self.archive.is_file():
            raise ValueError("源码已清理，请重新导入")
        self.id = store.new_id()
        self.work = store.work / self.id
        self.output = store.output / self.id
        self.is_build = options is not None
        self.stop = threading.Event()
        self.lock = threading.RLock()
        self.lines = deque(maxlen=500)
        self.size = 0
        self.in_private_key = False
        self.start = time.monotonic()
        self.data = dict(
            version=__version__,
            id=self.id,
            source=source,
            state="running",
            stage="正在解压源码",
            name=self.meta["name"],
            started=datetime.now().astimezone().isoformat(timespec="seconds"),
            mode=options.get("mode", "Debug") if options else "",
            tasks=0,
            total=0,
            elapsed=0,
            current="",
            artifacts=[],
            diagnosis=None,
            download=None,
            steps=[],
        )
        if self.output:
            self.output.mkdir()
            (self.output / "build.log").touch()
            write_json(self.output / "report.json", self.data)
        self.deadline = self.start + int(os.environ.get("FORGE_TIMEOUT", "1800"))

    def set(self, **kw):
        with self.lock:
            self.data.update(kw)

    def log(self, s):
        with self.lock:
            if "-----BEGIN" in s and "PRIVATE KEY" in s:
                self.in_private_key = True
            line = "[已隐藏密钥]" if self.in_private_key else redact(str(s))
            if "-----END" in s and "PRIVATE KEY" in s:
                self.in_private_key = False
            self.lines.append(line)
            if self.output and self.size < 32 * 1024 * 1024:
                self.size += len(line.encode("utf8")) + 1
                with (self.output / "build.log").open("a", encoding="utf8") as f:
                    f.write(line + "\n")
                    if self.size >= 32 * 1024 * 1024:
                        f.write("日志已达到 32 MiB 上限\n")

    def stage(self, title):
        with self.lock:
            if self.data["steps"] and self.data["stage"] == title:
                return
            self.data["steps"].append(
                dict(name=title, at=round(time.monotonic() - self.start, 2))
            )
            self.set(stage=title)
            self.log("» " + title)

    def check(self):
        if self.stop.is_set():
            raise Cancelled()
        if time.monotonic() > self.deadline:
            raise TimeoutError("超过构建时间限制，已中止")

    def snapshot(self):
        with self.lock:
            result = copy.deepcopy(self.data)
            if result["state"] == "running":
                result["elapsed"] = round(time.monotonic() - self.start, 1)
            result["lines"] = list(self.lines)[-180:]
            return result

    def execute(self):
        state, title = "failed", "构建失败" if self.is_build else "导入失败"
        try:
            state, title = self._execute()
        except Cancelled:
            state, title = "cancelled", "任务已取消"
            self.log(title)
        except Exception as exc:
            msg = redact(str(exc) or type(exc).__name__)
            self.log(msg)
            log_path = self.output / "build.log" if self.output else None
            self.set(diagnosis=diagnose_job(log_path, self.lines, msg, self.size >= 32 * 1024 * 1024))
            if not self.is_build and "preflight" not in self.data:
                self.set(preflight=dict(schema=1, phase="static", state="blocked", checks=[dict(key="archive", state="missing", detail=msg)], missing=[], issues=[msg], errors=[], warnings=[]))
        finally:
            if self.work.exists():
                try:
                    shutil.rmtree(self.work)
                except OSError:
                    self.log("工作副本清理不完整，下次启动将重试。")
            if not self.is_build and state != "ready":
                self.store.clean(self.source)
            with self.lock:
                if self.is_build and state in ("failed", "cancelled"):
                    report = self.data.get("preflight")
                    if report:
                        report.update(state=state, phase="build")
                        diagnosis = self.data.get("diagnosis") or {}
                        if state == "failed":
                            category = diagnosis.get("category")
                            target = "dependencies" if category == "依赖" else "execution"
                            if self.data["stage"] in ("正在验证 APK / AAB", "正在查找 APK / AAB"):
                                target = "verification"
                            if not report["errors"] and not report["issues"]:
                                for item in report["checks"]:
                                    if item["key"] == target:
                                        item.update(state="failed", detail=diagnosis.get("title", title))
                            report["errors"] = report["errors"] + [diagnosis.get("title", title)]
                self.set(
                    elapsed=round(time.monotonic() - self.start, 2),
                    state=state,
                    current="",
                    stage=title,
                    download=None,
                )
                if self.output:
                    write_json(self.output / "report.json", self.data)
        return self.snapshot()

    def prepare_bridge(self):
        """Only the signed-off tool download option may bootstrap the desktop repair bridge."""
        jdk=next((p for p,v in environment.scan_jdk(self.store.home/"tools") if v>=11),None)
        if not jdk and environment.WIN64 and self.meta.get("tools") and not self.meta.get("offline"):
            self.stage("正在准备本地工具")
            provision.install(self.store.home, {}, ["jdk;17"], self.check, self.log,
                              lambda part,done,total:self.set(download=dict(part=part,done=done,total=total)))
            jdk=next((p for p,v in environment.scan_jdk(self.store.home/"tools") if v>=11),None)
        return jdk

    def _execute(self):
        self.stage("正在解压源码")
        base = self.work / "src"
        # Build exactly the bytes that passed import. Never unpack a reopened source.
        self.work.mkdir(exist_ok=True, parents=True)
        snapshot = self.work / "snapshot"
        digest = hashlib.sha256()
        with self.archive.open("rb") as src, snapshot.open("xb") as dest:
            while part := src.read(1024 * 1024):
                self.check()
                if dest.tell() + len(part) > 512 * 1024 * 1024:
                    raise ValueError("导入上限 512 MiB")
                digest.update(part)
                dest.write(part)
        sha = digest.hexdigest()
        self.set(sourceSHA256=sha)
        if self.is_build and self.meta.get("testedSHA256") != sha:
            raise ValueError("源码包已变化或未经预检，请重新导入")
        count, size = unpack(snapshot, base, self.meta["kind"], self.check)
        snapshot.unlink()
        self.log(f"导入 {count} 个条目，{size:,} 字节")
        self.stage("正在分析项目结构")
        from .repair import apply
        if not self.is_build and self.meta.get("repair","off")!="off":
            self.prepare_bridge()
        apply(self,base,sha)
        info = scan(base)
        if info["kind"]=="未识别" and any(f.name in ("index.html","AndroidManifest.xml") for f in base.rglob("*")):
            from .repair import BIN
            jdk=self.prepare_bridge()
            if not jdk:
                raise ValueError("转换需要本机 JDK 11+ / JDK 11+ required")
            dest=self.work/"converted"
            command=[jdk/"bin"/("java"+environment.EXE),"-Xmx256m","-jar",BIN/"repair.jar","--layout",base,dest]
            if run(command,BIN,child_env(self.store.home,dict(jdk=str(jdk),sdk="")),self.check,self.log):
                raise ValueError("无法转换该工程，请查看日志 / Layout conversion failed")
            base=dest
            info=scan(base)
            info["warnings"].append("已在副本生成 Gradle 工程 / Converted in a private copy")
        if info["name"] == "src":
            info["name"] = Path(self.meta["name"]).stem
        online=bool(self.is_build and self.options.get("install") and self.options.get("trusted") is True and not self.options.get("offline"))
        provision.resolve_gradle(self.store.home,info,online)
        self.set(project=info, name=info["name"])
        self.check()
        self.stage("正在检测构建环境")
        env = environment.inspect(info, self.store.home)
        self.set(env=env, preflight=preflight(info, env))
        issues = info["issues"]
        if not self.is_build:
            runtime = None
            if not issues and not env["errors"]:
                self.stage("正在检查本机工具启动")
                child = child_env(self.store.home, env)
                check_end = time.monotonic() + 45
                def check_tool():
                    self.check()
                    if time.monotonic() > check_end:
                        raise TimeoutError("工具启动超时")
                java = Path(env["jdk"]) / "bin" / ("java" + environment.EXE)
                aapt2 = Path(env["sdk"]) / "build-tools" / env["tools"][-1] / ("aapt2" + environment.EXE)
                commands = [[java, "-version"], [aapt2, "version"], [java, "-cp", env["launcher"], "org.gradle.launcher.GradleMain", "--version"]]
                try:
                    runtime = all(run(c, self.work, child, check_tool, self.log) == 0 for c in commands)
                except Cancelled:
                    raise
                except (OSError, TimeoutError) as exc:
                    self.log(str(exc))
                    runtime = False
                if not runtime:
                    env["errors"].append("本机工具启动检查失败，请查看完整日志。")
            self.set(env=env, preflight=preflight(info, env, runtime))
            if issues or env["errors"]:
                self.set(diagnosis=diagnose([*issues, *env["errors"]], numbered=False))
            if not issues:
                self.meta["testedSHA256"] = sha
                write_json(self.archive.with_suffix(".json"), self.meta)
            return ("ready", "分析完成")
        opt = self.options
        if issues:
            raise ValueError(issues[0])
        if opt.get("trusted") is not True:
            raise ValueError("未确认源码可信，未执行脚本")
        mode = self.data["mode"]
        if opt.get("format", "APK") not in ("APK", "AAB") or mode not in ("Debug", "Release"):
            raise ValueError("未知构建类型")
        modules = [
            m
            for m in info["modules"]
            if m["application"]
            and (not opt.get("module") or opt["module"] == m["module"])
        ]
        if not modules:
            raise ValueError("请选择已识别的应用模块")
        if opt.get("install") and env["install"]:
            if opt.get("offline"):
                raise ValueError("离线模式禁止下载工具")
            if (
                any(
                    x.startswith(("platforms;", "build-tools;", "ndk;", "cmake;")) for x in env["install"]
                )
                and opt.get("acceptSDK") is not True
            ):
                raise ValueError("安装 SDK 前需阅读并同意 Android SDK 许可")
            self.stage("正在准备本地工具")
            provision.install(
                self.store.home,
                info,
                env["install"],
                self.check,
                self.log,
                lambda part, done, total: self.set(
                    download=dict(part=part, done=done, total=total)
                ),
            )
            self.stage("正在复检构建环境")
            env = environment.inspect(info, self.store.home)
            self.set(env=env, preflight=preflight(info, env))
        if env["errors"]:
            raise ValueError("；".join(env["errors"]))
        self.log(
            f"JDK {env['java']} · SDK {env['platforms']} · Build Tools {env['tools']}"
        )
        child = child_env(self.store.home, env)
        root = base / info["root"]
        pending = gradle.build(
            self, root, info, env, modules, mode, bool(opt.get("offline")), child
        )
        self.stage("正在验证 APK / AAB")
        results = []
        staged = self.work / "verified"
        staged.mkdir()
        for module, path in pending:
            self.check()
            filename = path.name
            if (staged / filename).exists():
                filename = f"{len(results)}-" + filename
            target = staged / filename
            shutil.copyfile(path, target)
            details = apk.verify(target, mode, env, child, self.check)
            results.append(dict(file=filename, module=module, **details))
            self.log(
                f"{filename} · {details['package']} · {details['signature']} · SHA256 {details['sha256']}"
            )
        self.check()
        if not results:
            raise ValueError("未找到本次生成的 APK")
        staged.rename(self.output / "apk")
        self.set(artifacts=results)
        self.data["preflight"].update(phase="built", state="verified" if all(a["signed"] for a in results) else "unsigned")
        for check in self.data["preflight"]["checks"]:
            if check["key"] == "verification":
                signed = all(a["signed"] for a in results)
                check.update(state="pass" if signed else "unsigned", detail="Signature verified" if signed else "Unsigned output")
            if check["key"] in ("runtime", "dependencies", "execution"):
                check.update(state="pass", detail="Actual Gradle build completed")
        return (
            ("success", "构建完成")
            if all(x["signed"] for x in results)
            else ("unsigned", "生成未签名产物")
        )
