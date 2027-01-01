"""One Gradle invocation resolves the real task graph and assembles all selected variants."""

from pathlib import Path
import re
import os
import shutil

from ..dependencies import init_script
from ..environment import EXE, num
from ..process import run


def build(job, root, info, env, modules, mode, offline, child):
    bundle = (getattr(job, "options", None) or {}).get("format") == "AAB"
    output = "build/outputs/bundle" if bundle else "build/outputs/apk"
    flavor=(getattr(job,"options",None) or {}).get("flavor","")
    if not re.fullmatch(r"[A-Za-z][A-Za-z0-9_]{0,63}|",flavor):
        raise ValueError("无效渠道 / Invalid flavor")
    variant=flavor[:1].upper()+flavor[1:]+mode
    workers = max(1, min(4, (os.cpu_count() or 2) // 2))
    if shutil.disk_usage(root).free < 3 * 1024**3:
        workers = 1
    local = root / "local.properties"
    if local.is_file():
        # Preserve the original in the immutable import. Remove only SDK path lines in the working copy.
        data = local.read_bytes()
        new = re.sub(rb"(?m)^[ \t]*sdk\.dir[ \t]*[:=][^\r\n]*(?:\r?\n)?", b"", data)
        if new != data:
            job.log(
                "仅工作副本移除 local.properties 的 sdk.dir 行，改用已检测的 ANDROID_HOME。原件保留。"
            )
            local.write_bytes(new)
    if info.get("kind")=="Flutter":
        flutter=Path(os.environ["FLUTTER_ROOT"]).resolve()
        if not (flutter/"packages/flutter_tools/gradle").is_dir():
            raise ValueError("Invalid FLUTTER_ROOT")
        data=local.read_bytes() if local.exists() else b""
        data=re.sub(rb"(?m)^\s*flutter\.sdk\s*[:=].*$",b"",data)
        local.write_bytes(data+b"\nflutter.sdk="+flutter.as_posix().encode("ascii","backslashreplace")+b"\n")
        child["FLUTTER_ROOT"]=str(flutter)
    for module in modules:
        old = root / module["path"] / output
        if old.is_dir():
            shutil.rmtree(old)
            job.log("已从本次工作副本排除上次生成的产物目录")
    script = job.work / "resolve.gradle"
    init_script(script)
    # Route a missing plugin marker only to an already cached AGP of exactly the requested version.
    cache = Path(child["GRADLE_USER_HOME"]) / "caches/modules-2/files-2.1"
    agp=info.get("agp","")
    if offline and re.fullmatch(r"\d+(?:\.\d+){1,2}",agp) and any(
            (cache / "com.android.tools.build/gradle" / agp).glob(f"*/gradle-{agp}.jar")):
        for plugin in ("com.android.application","com.android.library"):
            if any((cache / plugin / (plugin+".gradle.plugin") / agp).glob("*/*.pom")):
                continue
            with script.open("a",encoding="utf8") as f:
                f.write(f"""
beforeSettings {{ s ->
    s.pluginManagement.resolutionStrategy.eachPlugin {{
        if (requested.id.id == '{plugin}' && requested.version == '{agp}') {{
            useModule('com.android.tools.build:gradle:{agp}')
        }}
    }}
}}
""")
            job.log(f"Offline: {plugin} {agp} → com.android.tools.build:gradle:{agp}")
    tasks = [m["module"].rstrip(":") + (":bundle" if bundle else ":assemble") + variant for m in modules]
    command = [
        Path(env["jdk"]) / "bin" / ("java" + EXE),
        "-Dfile.encoding=UTF-8",
        "-Duser.home=" + child["HOME"],
        "-cp",
        env["launcher"],
        "org.gradle.launcher.GradleMain",
        "--console=plain",
        "--no-daemon",
        f"--max-workers={workers}",
        "--build-cache",
        "--no-watch-fs",
        "-I",
        script,
        "-Pandroid.builder.sdkDownload=false",
    ]
    if num(env["gradle"]) >= (6, 6, 0):
        command.append("--no-configuration-cache")
    if env.get("compiler"):
        command.append("-Porg.gradle.java.installations.paths="+env["compiler"])
    if workers==1:
        command.append("-Pkotlin.compiler.execution.strategy=in-process")
    if offline:
        command.extend(["--offline","-Porg.gradle.java.installations.auto-download=false"])
    command.extend(tasks)
    job.stage("正在检查项目依赖")
    job.log(
        "Gradle "
        + env["gradle"]
        + " · "
        + " ".join(tasks)
        + (" · 离线模式" if offline else "")
    )

    def line(s):
        job.log(s)
        if s.startswith("FORGE_GRAPH ") and s[12:].isdigit():
            job.set(total=int(s[12:]))
        if s == "FORGE_READY":
            job.stage("正在准备构建任务")
        if s.startswith("> Task "):
            name = s.split(" ")[2]
            job.set(tasks=job.data["tasks"] + 1, current=name, cached=job.data.get("cached",0)+int("FROM-CACHE" in s or "UP-TO-DATE" in s))
            if re.search(r":package\w*(Debug|Release)$", name):
                job.stage("正在生成 APK / AAB")
            elif job.data["stage"] != "正在生成 APK / AAB":
                job.stage("正在编译项目")

    status = run(command, root, child, job.check, line)
    if status != 0:
        raise RuntimeError("Gradle 构建失败，退出码 " + str(status))
    job.check()
    job.stage("正在查找 APK / AAB")
    result = []
    for m in modules:
        directory = root / m["path"] / output
        candidates = [
            p
            for p in directory.rglob("*.aab" if bundle else "*.apk")
            if any(x.lower().endswith(mode.lower()) for x in p.relative_to(directory).parts[:-1])
            and (not flavor or "".join(p.relative_to(directory).parts[:-1]).lower()==variant.lower())
            and "androidtest"
            not in [x.lower() for x in p.relative_to(directory).parts[:-1]]
        ]
        if not candidates:
            raise RuntimeError(
                m["module"] + " 未找到本次 " + mode + " APK，请检查自定义输出目录"
            )
        for p in sorted(candidates):
            if (
                not p.resolve().is_relative_to(root.resolve())
                or p.is_symlink()
                or not p.is_file()
                or p.stat().st_nlink != 1
            ):
                raise RuntimeError("APK 输出指向非独立文件")
            result.append((m["module"], p))
    return result
