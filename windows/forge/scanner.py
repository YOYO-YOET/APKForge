from pathlib import Path
import os
import re
import tomllib

from .adapters import detect
from .dependencies import inventory
from .environment import MIN_GRADLE, num

BUILDS = ("build.gradle.kts", "build.gradle")
SETTINGS = ("settings.gradle.kts", "settings.gradle")
SKIP = {".git", ".gradle", "node_modules", "build", ".idea", "__MACOSX", ".dart_tool"}


def read(p):
    if not p.is_file():
        return ""
    with p.open("rb") as f:
        return f.read(512 * 1024).decode("utf-8-sig", "replace")


def first(p, names):
    return next((p / n for n in names if (p / n).is_file()), p / names[-1])


def grab(pattern, text):
    m = re.search(pattern, text, re.M)
    return m[1] if m else ""


def clean(text):
    return re.sub(r"(?s)/\*.*?\*/|(?m:^\s*//[^\n]*)", "", text)


def sdk(text, key):
    return grab(r"\b" + key + r"""(?:Version)?\s*(?:[=(]\s*)?["']?(\d{1,3})\b""", text)


def plugin_table(catalog):
    plugins = {}
    for name, obj in catalog.get("plugins", {}).items():
        if not isinstance(obj, dict):
            continue
        v = obj.get("version", "")
        if isinstance(v, dict):
            v = catalog.get("versions", {}).get(v.get("ref"), "")
        plugins[re.sub("[-_]", ".", name)] = (obj.get("id"), str(v))
    return plugins


def module_info(directory, root, plugins):
    p = first(directory, BUILDS)
    text = clean(read(p))
    aliases = re.findall(r"alias\s*\(\s*libs\.plugins\.([\w.]+)\s*\)", text)
    applied = any(
        plugins.get(a, (None,))[0] == "com.android.application"
        for a in aliases
        if not re.search(
            r"alias\s*\(\s*libs\.plugins\." + re.escape(a) + r"\s*\)\s*apply\s+false",
            text,
        )
    )
    app = applied or bool(
        re.search(
            r"""(?:\bid\s*\(?\s*|apply\s+plugin\s*:\s*|apply\s*\(\s*plugin\s*=\s*)['"]com\.android\.application['"](?:[ \t]*\))?(?![^\n;}]*\bapply\s+false)""",
            text,
        )
    )
    rel = directory.relative_to(root)
    return dict(
        path=rel.as_posix(),
        module=":" + ":".join(rel.parts),
        application=app,
        dsl="Kotlin DSL" if p.suffix == ".kts" else "Groovy",
        compile=sdk(text, "compileSdk"),
        min=sdk(text, "minSdk"),
        target=sdk(text, "targetSdk"),
        buildTools=grab(r"""buildToolsVersion\s*=?\s*["']([\d.]+)""", text),
        manifest=(directory / "src/main/AndroidManifest.xml").is_file(),
    ), text


def scan(base):
    base = Path(base)
    roots, dirs, langs, native = [], [], set(), set()
    for current, sub, files in os.walk(base):
        here = Path(current)
        sub[:] = [s for s in sub if s not in SKIP]
        names = set(files + sub)
        kind = detect(names, lambda n: read(here / n))
        if kind or names.intersection(SETTINGS):
            roots.append((here, kind or "Android Gradle"))
        if names.intersection(BUILDS):
            dirs.append(here)
        for f in files:
            if f.endswith(".kt"):
                langs.add("Kotlin")
            if f.endswith(".java"):
                langs.add("Java")
            if f.endswith(".dart"):
                langs.add("Dart")
            if f == "CMakeLists.txt":
                native.update(("NDK", "CMake"))
            if f == "Android.mk":
                native.add("NDK")
    if not roots and dirs:
        roots = [
            (d, "Android Gradle")
            for d in dirs
            if not any(other in d.parents for other in dirs)
        ]
    roots = [(p, k) for p, k in roots if not any(q in p.parents for q, _ in roots)]
    out = dict(
        name=base.name,
        kind="未识别",
        languages=sorted(langs),
        modules=[],
        issues=[],
        warnings=[],
        native=sorted(native),
    )
    if not roots:
        out["issues"].append(
            "没有找到 settings.gradle(.kts)、build.gradle(.kts) 或可识别的 Android 工程。"
        )
        return out
    if len(roots) > 1:
        out["issues"].append(
            "检测到多个独立工程，请单独导入其中一个："
            + "、".join(str(p.relative_to(base)) for p, _ in roots[:5])
        )
        return out
    root, kind = roots[0]
    out.update(name=root.name, root=root.relative_to(base).as_posix(), kind=kind)
    if kind != "Android Gradle":
        exports = [d for d in (root,root/"android",root/"platforms/android",root/"android/build") if first(d, SETTINGS).is_file()]
        if len(exports)!=1:
            out["issues"].append(kind+" · 请先导出唯一 Android Gradle 工程 / Export one Android project")
            return out
        if kind=="Flutter" and not os.environ.get("FLUTTER_ROOT"):
            out["issues"].append("Flutter · 请配置 FLUTTER_ROOT，并先准备项目依赖")
        if kind in ("React Native","Capacitor") and not (root/"node_modules").is_dir():
            out["warnings"].append("请核对 node_modules 和 Node.js，不会自动执行 npm 安装")
        root=exports[0]
        out["root"]=root.relative_to(base).as_posix()
        out["warnings"].append(kind+" · 仅构建已有 Android 导出目录，框架依赖须提前准备 / Android export only")
        if root.name=="build":
            dirs=[d.parent for d in root.rglob("build.gradle*") if d.name in BUILDS and d.is_file()]
    settings = clean(read(first(root, SETTINGS)))
    out["name"] = (
        grab(r"""rootProject\.name\s*=\s*["']([^"']+)""", settings) or root.name
    )
    try:
        catalog = tomllib.loads(read(root / "gradle/libs.versions.toml"))
        aliases = plugin_table(catalog)
    except (ValueError, TypeError, AttributeError):
        catalog, aliases = {}, {}
        out["warnings"].append("版本目录解析失败，需检查 libs.versions.toml。")
    includes = set()
    for block in re.findall(
        r"(?ms)^\s*include\b[ \t]*(?:\((.*?)\)|([^\n;]+))", settings
    ):
        for name in re.findall(r"""['"](:?[\w.:-]+)['"]""", "".join(block)):
            includes.add(":" + name.lstrip(":"))
    if len(dirs) > 300:
        out["issues"].append("工程模块过多，超出本版扫描上限 300。")
        return out
    paths = {}
    for module,folder in re.findall(r"""(?m)^\s*project\s*\(\s*["'](:[\w:-]+)["']\s*\)\s*\.projectDir\s*=\s*(?:file\s*\(|(?:new\s+)?File\s*\(\s*(?:rootDir|settingsDir)\s*,)\s*["'](?:\./)?([\w./-]+)["']\s*\)""",settings):
        if not re.fullmatch(r"[\w-][\w.-]*(/[\w-][\w.-]*)*",folder) or folder in paths:
            out["issues"].append("Invalid or ambiguous projectDir")
            return out
        paths[folder]=module
    scripts = [settings]
    for d in sorted(dirs):
        if d != root and (
            root not in d.parents or "buildSrc" in d.relative_to(root).parts
        ):
            continue
        info, script = module_info(d, root, aliases)
        info["module"]=paths.get(info["path"],info["module"])
        if not info["compile"]:
            values = catalog.get("versions", {})
            ref = grab(r"compileSdk(?:Version)?\s*=?\s*libs[.]versions[.]([a-zA-Z0-9_]+)", script)
            if ref and str(values.get(ref,"")).isdigit():
                info["compile"] = str(values[ref])
        scripts.append(script)
        if info["module"] == ":" and not info["application"]:
            continue
        if includes and info["module"] not in includes and info["module"] != ":":
            continue
        if re.fullmatch(r":(?:[\w.-]+(?::[\w.-]+)*)?", info["module"]):
            out["modules"].append(info)
    text = "\n".join(scripts)
    versions = {pid: v for pid, v in aliases.values() if isinstance(pid, str)}
    agp = grab(
        r"""(?:com\.android\.(?:application|library)['"]\s*\)?\s*version\s*\(?\s*['"]|com\.android\.tools\.build:gradle:)([\d.]+)""",
        text,
    ) or versions.get("com.android.application", "")
    kotlin = grab(
        r"""(?:org\.jetbrains\.kotlin\.android['"]\s*\)?\s*version\s*\(?\s*['"]|kotlin\(["']android['"]\)\s*version\s*['"]|kotlin-gradle-plugin:)([\d.]+)""",
        text,
    ) or versions.get("org.jetbrains.kotlin.android", "")
    wrapper = read(root / "gradle/wrapper/gradle-wrapper.properties")
    url = grab(r"^\s*distributionUrl\s*=\s*(\S+)", wrapper).replace("\\:", ":")
    version = grab(r"/gradle-([0-9]+(?:\.[0-9]+){1,2})-(?:all|bin)\.zip$", url)
    if url and not version:
        out["issues"].append("无法确定 Wrapper 指定的稳定 Gradle 版本，已停止。")
    if url and not re.match(
        r"https://(?:services|downloads)\.gradle\.org/distributions/", url
    ):
        out["warnings"].append(
            "自定义 Wrapper 地址不会被执行或下载，仅匹配本地 Gradle。"
        )
    replaced = False
    minimum = MIN_GRADLE.get(".".join(agp.split(".")[:2]), "")
    if version and minimum and num(version)<num(minimum) and re.fullmatch(
            r"https://(?:services|downloads)\.gradle\.org/distributions/gradle-[\d.]+-(?:all|bin)\.zip",url):
        out["warnings"].append(f"AGP {agp} · Gradle {version} → {minimum} · 仅在工作副本中调整")
        version, replaced = minimum, True
        url = f"https://downloads.gradle.org/distributions/gradle-{version}-bin.zip"
    if not url:
        version=MIN_GRADLE.get(".".join(agp.split(".")[:2]),"")
        if version:
            url="https://downloads.gradle.org/distributions/gradle-"+version+"-bin.zip"
            out["warnings"].append("未声明 Wrapper，按 AGP 推断 Gradle "+version)
        else:
            out["warnings"].append("未声明 Wrapper，优先使用 AGP 发布元数据或本地 Gradle")
    if not (root / "gradle/wrapper/gradle-wrapper.jar").is_file():
        out["warnings"].append("缺少 Wrapper JAR，将直接使用匹配的 Gradle 发行版。")
    if not any(m["application"] for m in out["modules"]):
        out["issues"].append(
            "没有确认到 com.android.application 模块，可能只有库，或使用了自定义插件、动态目录映射。"
        )
    if "externalNativeBuild" in text:
        native.add("NDK")
        if "cmake" in text:
            native.add("CMake")
    if not any(m["manifest"] for m in out["modules"] if m["application"]):
        out["warnings"].append(
            "未发现标准 src/main/AndroidManifest.xml，请核对自定义源集。"
        )
    out.update(
        agp=agp,
        kotlin=kotlin,
        gradle=version,
        wrapper=bool(grab(r"^\s*distributionUrl\s*=\s*(\S+)",wrapper)),
        ndkVersion=grab(r"""\bndkVersion\s*=?\s*["']([\d.]+)["']""",text),
        cmakeVersion=grab(r"""(?s)\bcmake\s*\{[^{}]*?\bversion\s*=?\s*["']([\d.]+)["']""",text),
        javaTarget=grab(r"(?:JavaLanguageVersion\.of|jvmToolchain)\s*\(\s*(\d{1,2})\s*\)",text),
        javaLevel=grab(r"(?:JavaVersion\.VERSION_|jvmTarget\s*=\s*[\"']|sourceCompatibility\s*=?\s*)(\d{1,2})\b",text),
        nativeBuild="externalNativeBuild" in text,
        compose=bool(re.search(r"\bcompose\s*(?:=\s*)?true|org\.jetbrains\.kotlin\.plugin\.compose",text)),
        native=sorted(native),
        official=bool(
            re.fullmatch(
                r"https://(?:services|downloads)\.gradle\.org/distributions/gradle-[\d.]+-(?:bin|all)\.zip",
                url,
            )
        ),
        distribution=url.split("/")[-1] if version else "",
        checksum="" if replaced else grab(r"^\s*distributionSha256Sum\s*=\s*(\S+)", wrapper),
        dependencies=inventory(text, catalog),
        localProperties=(root / "local.properties").is_file(),
    )
    return out
