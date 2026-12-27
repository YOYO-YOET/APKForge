import re

SECRET = re.compile(
    r"""(?ix)(?:pass(?:word|wd|phrase)?|keypass|storepass|secret|token|api[_-]?key|private[_-]?key|authorization|credential|signing\.key)\b['"]?\s*(?:[=:]|\s)"""
)
URL_AUTH = re.compile(r"(?i)(https?://)[^\s/]+@")
QUERY = re.compile(r"(https?://[^\s?]+)\?[^\s]+")


def redact(line):
    if SECRET.search(line) or "PRIVATE KEY-----" in line:
        return "[已隐藏含凭据的日志行]"
    return QUERY.sub(r"\1?[已隐藏]", URL_AUTH.sub(r"\1[已隐藏]@", line))[:8000]


RULES = [
    (
        r"Inconsistent JVM-target|jvm target compatibility",
        "构建配置",
        "Java 与 Kotlin 的 JVM 目标版本不一致",
        "核对同一模块的 compileOptions、jvmTarget 或 JVM toolchain，统一目标版本。",
    ),
    (
        r"requires Java|Unsupported class file major|invalid source release|JAVA_HOME|requires JVM|缺少兼容的完整 JDK|No matching toolchains",
        "本机环境",
        "Java 工具链缺失或不兼容",
        "检查 JAVA_HOME，使用与项目 AGP 和 Gradle 版本匹配的完整 JDK。",
    ),
    (
        r"minimum supported gradle|requires Gradle|Gradle version|至少要求 Gradle",
        "构建配置",
        "Gradle 与插件不兼容",
        "核对 Wrapper 与 AGP 的最低版本要求，先在副本中验证。",
    ),
    (
        r"SDK location|SDK 缺少|failed to find target|Build Tools revision|licenses have not been accepted|platforms;android-",
        "本机环境",
        "Android SDK 缺少所需组件",
        "安装日志列出的 Platform 和 Build Tools，检查 SDK 路径及许可。",
    ),
    (
        r"Could not (?:GET|HEAD)|UnknownHostException|PKIX|timed out|connection refused|HTTP status code|SSLHandshake",
        "网络",
        "依赖仓库连接失败",
        "检查代理、证书、仓库地址和网络。离线时需预先缓存所有依赖。",
    ),
    (
        r"duplicate class|conflict was found|Cannot choose between|No matching variant",
        "依赖",
        "依赖版本或变体冲突",
        "比较冲突双方的坐标、版本与发布变体，不要直接删除依赖。",
    ),
    (
        r"Could not find |Could not resolve |No cached version|Plugin .* was not found|Could not download",
        "依赖",
        "依赖或插件无法解析",
        "核对关键日志中的依赖坐标、仓库和版本。离线缓存不足时请联网重试。",
    ),
    (
        r"Manifest merger failed|AndroidManifest.xml.*error",
        "构建配置",
        "Manifest 合并失败",
        "查看错误指出的属性和行号，检查 exported、权限及库清单冲突。",
    ),
    (
        r"Android resource linking failed|Duplicate resources|AAPT.*error|resource .+ not found",
        "源码",
        "Android 资源编译失败",
        "按日志检查 res 目录的文件名、重复资源和缺失引用。",
    ),
    (
        r"^e: |\.kt:\d+|Kotlin compilation|compile\w+Kotlin.*FAILED",
        "源码",
        "Kotlin 编译失败",
        "优先修复首个 .kt 文件报错，核对引用和 Kotlin 插件版本。",
    ),
    (
        r"\.java:\d+|error: cannot find symbol",
        "源码",
        "Java 编译失败",
        "根据文件路径和行号检查语法、类型与缺失的类。",
    ),
    (
        r"not an Android application|project .* not found|task .*not found|cannot locate tasks",
        "模块",
        "未找到应用模块或构建任务",
        "核对 settings.gradle 中的 include、插件声明和构建类型。",
    ),
    (
        r"未找到.*APK|APK 输出|签名|apksigner|aapt |APK 校验",
        "产物",
        "APK 输出或验证失败",
        "检查构建变体、默认输出目录、APK 完整性和签名配置。",
    ),
    (
        r"No space left|磁盘|可用空间",
        "本机环境",
        "磁盘空间不足",
        "清理不再使用的临时文件，保留成功的输出。",
    ),
]


def diagnose(lines, message):
    lines = [s.strip() for s in list(lines) + [message] if s.strip()]
    for pattern, kind, title, fix in RULES:
        hits = [s for s in lines if re.search(pattern, s, re.I)]
        if hits:
            return dict(
                category=kind,
                title=title,
                detail="\n".join(dict.fromkeys(hits[-4:]))[:1500],
                fix=fix,
            )
    hits = [
        s
        for s in lines
        if s.startswith(("> ", "Execution failed", "FAILURE", "Build file"))
    ]
    return dict(
        category="构建",
        title=message,
        detail="\n".join(hits[-5:])[:1500],
        fix="检查完整日志中 What went wrong 或第一处 error。修复源码副本或环境后再试。",
    )
