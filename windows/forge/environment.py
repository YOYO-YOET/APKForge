"""Inspect trusted local installation locations without executing any project files."""

import os
import platform
from pathlib import Path
import re
import shutil
import sys

EXE = ".exe" if os.name == "nt" else ""
MIN_GRADLE = {
    "7.0": "7.0.2",
    "7.1": "7.2",
    "7.2": "7.3.3",
    "7.3": "7.4",
    "7.4": "7.5",
    "8.0": "8.0",
    "8.1": "8.0",
    "8.2": "8.2",
    "8.3": "8.4",
    "8.4": "8.6",
    "8.5": "8.7",
    "8.6": "8.7",
    "8.7": "8.9",
    "8.8": "8.10.2",
    "8.9": "8.11.1",
    "8.10": "8.11.1",
    "8.11": "8.13",
    "8.12": "8.13",
    "8.13": "8.13",
    "9.0": "9.1.0",
    "9.1": "9.3.1",
    "9.2": "9.4.1",
}
MIN_AGP = {
    "1.7": "7.2",
    "1.8": "7.4",
    "1.9": "8.0",
    "2.0": "8.5",
    "2.1": "8.6",
    "2.2": "8.10",
    "2.3": "8.13.2",
    "2.4": "9.1.0",
}
JVM = {
    17: "7.3",
    18: "7.5",
    19: "7.6",
    20: "8.3",
    21: "8.5",
    22: "8.8",
    23: "8.10",
    24: "8.14",
    25: "9.1",
}
WIN64 = sys.platform == "win32" and platform.machine().lower() in ("amd64", "x86_64")


def num(s):
    return tuple((list(map(int, re.findall(r"\d+", str(s))[:3])) + [0, 0, 0])[:3])


def get_home():
    return (
        Path(os.getenv("FORGE_HOME") or Path.home() / ".apkforge")
        .expanduser()
        .resolve()
    )


def scan_jdk(private):
    env = os.environ
    found = shutil.which("javac")
    homes = [
        env.get("JAVA_HOME"),
        Path(found).resolve().parent.parent if found else None,
        Path(env.get("ProgramFiles", r"C:\Program Files"))
        / "Android/Android Studio/jbr",
        "/Applications/Android Studio.app/Contents/jbr/Contents/Home",
        *[env.get("JAVA_HOME_"+str(v)) for v in (11,17,21)],
        *sorted(private.glob("jdk-*"), reverse=True),
    ]
    for home in dict.fromkeys(homes):
        if not home:
            continue
        path = Path(home).expanduser()
        if not all((path / "bin" / (x + EXE)).is_file() for x in ("javac", "java")):
            continue
        try:
            version = re.search(
                r'JAVA_VERSION="(?:1\.)?(\d+)',
                (path / "release").read_text(encoding="utf8"),
            )
        except OSError:
            continue
        if version:
            yield path.resolve(), int(version[1])


def scan_gradle(private, requested):
    found = shutil.which("gradle")
    places = [
        os.environ.get("GRADLE_HOME"),
        Path(found).resolve().parent.parent if found else None,
        *private.glob("gradle-*"),
    ]
    dist = (
        Path(os.getenv("GRADLE_USER_HOME", Path.home() / ".gradle")) / "wrapper/dists"
    )
    if requested:
        places.extend(dist.glob("gradle-" + requested + "-*/*/gradle-" + requested))
    for path in places:
        if not path:
            continue
        for jar in (Path(path) / "lib").glob("gradle-launcher-*.jar"):
            version = re.fullmatch(r"gradle-launcher-([\d.]+)\.jar", jar.name)
            if version and (not requested or requested == version[1]):
                cli=jar.with_name("gradle-gradle-cli-main-"+version[1]+".jar")
                return str((cli if cli.is_file() else jar).resolve()), version[1]
    return "", ""


def sdk_locations(private):
    for folder in (
        os.getenv("ANDROID_HOME"),
        os.getenv("ANDROID_SDK_ROOT"),
        Path(os.getenv("LOCALAPPDATA", Path.home())) / "Android/Sdk",
        Path.home() / "Android/Sdk",
        Path.home() / "Library/Android/sdk",
        private / "sdk",
    ):
        if folder and Path(folder).is_dir():
            yield Path(folder).resolve()


def check_sdk(root, levels, builds):
    platforms = {
        d.name[8:]
        for d in (root / "platforms").glob("android-*")
        if all(
            (d / f).is_file()
            for f in ("android.jar", "source.properties", "framework.aidl")
        )
    }
    tools = sorted(
        [
            d.name
            for d in (root / "build-tools").glob("*")
            if re.fullmatch(r"\d+\.\d+\.\d+", d.name)
            and all(
                (d / f).is_file()
                for f in (
                    "aapt" + EXE,
                    "aapt2" + EXE,
                    "lib/apksigner.jar",
                    "lib/d8.jar",
                    "source.properties",
                )
            )
        ],
        key=num,
    )
    missing = ["platforms;android-" + v for v in sorted(levels - platforms)]
    missing += ["build-tools;" + v for v in sorted(builds - set(tools))]
    if not tools and not builds:
        missing.append("Build Tools")
    if not platforms and not levels:
        missing.append("SDK Platform")
    return dict(
        sdk=str(root),
        platforms=sorted(platforms, key=num),
        tools=tools,
        missing=missing,
    )


def inspect(info=None, home=None):
    home = home or get_home()
    home.mkdir(parents=True, exist_ok=True)
    private = home / "tools"
    info = info or {}
    errors, warnings, install = [], [], []
    agp, kotlin = info.get("agp", ""), info.get("kotlin", "")
    gradle = info.get("gradle", "")
    launcher, installed = scan_gradle(private, gradle)
    gv = gradle or installed
    av = ".".join(agp.split(".")[:2])
    jmin = (
        17
        if num(agp) >= (8, 0, 0) or num(gv) >= (9, 0, 0)
        else 11
        if num(agp) >= (7, 0, 0)
        else 0
    )

    def compatible(v):
        return v >= jmin and (not gv or v not in JVM or num(gv) >= num(JVM[v]))

    level=int(info.get("javaLevel") or 0)
    preferred=int(info.get("javaTarget") or (21 if level>17 else 11 if jmin==11 else 17))
    jmin=max(jmin,level)
    candidates=sorted(scan_jdk(private),key=lambda item:item[1]!=preferred)
    path, version = next(((p, v) for p, v in candidates if compatible(v)), (None, None))
    if not path:
        errors.append(
            "缺少兼容的完整 JDK"
            + (
                f"（至少 {jmin}，已检测 {', '.join(str(v) for _, v in candidates) or '无'}）"
                if jmin
                else ""
            )
        )
        if WIN64:
            choice=next((v for v in (preferred,17,11,21) if v in (11,17,21) and compatible(v)),None)
            if choice:
                install.append("jdk;"+str(choice))
    compiler=next((p for p,v in candidates if v==preferred),None)
    if info.get("javaTarget") and not compiler:
        errors.append(f"Java toolchain {preferred} · 缺少指定 JDK")
        if WIN64 and preferred in (11,17,21) and f"jdk;{preferred}" not in install:
            install.append(f"jdk;{preferred}")
    elif compiler and preferred!=version:
        warnings.append(f"Java toolchain {preferred} · Gradle JVM {version}")
    if not launcher:
        if gradle and info.get("official"):
            install.append("gradle;" + gradle)
        errors.append("缺少本地 Gradle " + (gradle or "发行版"))
    if agp and av not in MIN_GRADLE:
        warnings.append("AGP 版本不在内置兼容表中，需由 Gradle 实际验证。")
    if av in MIN_GRADLE and gv and num(gv) < num(MIN_GRADLE[av]):
        errors.append(f"AGP {agp} 至少要求 Gradle {MIN_GRADLE[av]}，项目声明 {gv}")
    kmin = MIN_AGP.get(".".join(kotlin.split(".")[:2]))
    if kmin and agp and num(agp) < num(kmin):
        errors.append(f"Kotlin {kotlin} 的 Android 工具链至少需要 AGP {kmin}")
    levels = {m["compile"] for m in info.get("modules", []) if m["compile"]}
    builds = {m["buildTools"] for m in info.get("modules", []) if m["buildTools"]}
    if agp and num(agp)>=(7,0,0):
        baseline = (
            "36.0.0"
            if num(agp) >= (9, 0, 0)
            else "35.0.0"
            if num(agp) >= (8, 8, 0)
            else (
                "34.0.0"
                if num(agp) >= (8, 2, 0)
                else "33.0.1"
                if num(agp) >= (8, 1, 0)
                else "30.0.3"
            )
        )
        if not builds or any(num(b)<num(baseline) for b in builds):
            builds.add(baseline)
    if info and not levels:
        warnings.append("compileSdk 使用动态值或缺失，需由 Gradle 确认。")
    native_defaults={}
    if info.get("nativeBuild"):
        if "CMake" in info.get("native",[]): native_defaults["cmake"]="3.22.1"
        # Defaults from the Android Gradle Plugin release notes. Explicit module versions win.
        for floor, default_ndk in (("9.0","28.2.13676358"),("8.7","27.0.12077973"),
                                  ("8.4","26.1.10909125"),("8.0","25.1.8937393")):
            if num(agp)>=num(floor):
                native_defaults["ndk"]=default_ndk
                break
    def sdk_info(folder):
        result=check_sdk(folder,levels,builds)
        for tool in ("ndk","cmake"):
            v=info.get(tool+"Version") or native_defaults.get(tool)
            if v and re.fullmatch(r"\d+(?:\.\d+){1,3}",v):
                folder_path=Path(folder)/tool/v
                required=(["source.properties","build/cmake/android.toolchain.cmake"] if tool=="ndk" else ["bin/cmake"+EXE, "bin/ninja"+EXE])
                if tool=="ndk" and os.name=="nt":
                    required.append("toolchains/llvm/prebuilt/windows-x86_64/bin/clang.exe")
                if not all((folder_path/name).is_file() for name in required):
                    result["missing"].append(tool+";"+v)
        return result
    candidates=[sdk_info(s) for s in sdk_locations(private)]
    sdk = (
        min(candidates, key=lambda c: len(c["missing"]))
        if candidates
        else sdk_info(private / "sdk")
    )
    if sdk["missing"]:
        errors.append("SDK 缺少 " + "、".join(sdk["missing"]))
        if levels and builds:
            install.extend(sdk_info(private / "sdk")["missing"])
    for tool in info.get("native", []):
        sub = "ndk" if tool == "NDK" else "cmake"
        if not info.get(sub+"Version") and not any((Path(sdk["sdk"]) / sub).glob("*/source.properties")):
            warnings.append("可能需要额外安装 " + tool + "，请核对工程要求。")
    if (
        os.getenv("ANDROID_HOME")
        and os.getenv("ANDROID_SDK_ROOT")
        and os.getenv("ANDROID_HOME") != os.getenv("ANDROID_SDK_ROOT")
    ):
        warnings.append(
            "ANDROID_HOME 与 ANDROID_SDK_ROOT 不一致，子进程将统一使用选定 SDK。"
        )
    free = shutil.disk_usage(home).free // (1024**2)
    if free < 512:
        errors.append("本地可用空间低于 512 MiB。")
    elif free < 4096:
        warnings.append("可用空间不足 4 GiB，下载或编译可能失败。")
    return dict(
        **sdk,
        jdk=str(path or ""),
        compiler=str(compiler or "") if info.get("javaTarget") else "",
        java=version,
        required=jmin,
        launcher=launcher,
        gradle=installed,
        free=free,
        errors=errors,
        warnings=warnings,
        install=install,
    )
