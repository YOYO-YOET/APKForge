import hashlib
from pathlib import Path
import re
import zipfile

from .environment import EXE
from .process import run
from .importer import MiB
from .scanner import grab


def verify(path, mode, env, child, check):
    size = path.stat().st_size
    if not 0 < size <= 2048 * MiB:
        raise ValueError("APK 输出大小异常")
    if path.suffix == ".aab":
        bridge = Path(__file__).resolve().parents[1] / "native" / "repair.jar"
        lines = []
        status = run([Path(env["jdk"])/"bin"/("java"+EXE), "-Xmx256m", "-jar", bridge, "--verify-bundle", path.resolve()],
                     path.parent, child, check, lines.append)
        if status != 0 or not lines or lines[-1].strip() not in ("VERIFIED","UNSIGNED"):
            raise ValueError("AAB verification failed: " + " ".join(lines)[-320:])
        signed = lines[-1].strip() == "VERIFIED"
        h = hashlib.sha256()
        with path.open("rb") as f:
            for block in iter(lambda: f.read(MiB), b""):
                check()
                h.update(block)
        with zipfile.ZipFile(path) as z:
            abis = sorted({n.split("/")[2] for n in z.namelist() if re.fullmatch(r"[^/]+/lib/[^/]+/[^/]+[.]so",n)})
        return dict(package="Android App Bundle", versionName="—",versionCode="—", min="—", target="—", abis=abis,
                    size=size,sha256=h.hexdigest(),signed=signed,signature="JAR verified" if signed else "UNSIGNED · 未签名",certificate="",mode=mode)
    with zipfile.ZipFile(path) as z:
        names = z.namelist()
        if names.count("AndroidManifest.xml") != 1 or len(set(names)) != len(names):
            raise ValueError("APK 校验失败，清单缺失或包含重复条目")
        if sum(i.file_size for i in z.infolist()) > 4096 * MiB:
            raise ValueError("APK 校验体积超限")
        for item in z.infolist():
            check()
            with z.open(item) as f:
                while f.read(MiB):
                    check()
        abis = sorted(
            {n.split("/")[1] for n in names if re.fullmatch(r"lib/[\w-]+/[^/]+\.so", n)}
        )
        v1 = any(
            n.upper().startswith("META-INF/")
            and n.upper().endswith((".RSA", ".DSA", ".EC", ".SF"))
            for n in names
        )
    h = hashlib.sha256()
    sigblock = False
    with path.open("rb") as f:
        tail = b""
        while data := f.read(MiB):
            check()
            h.update(data)
            sigblock |= b"APK Sig Block 42" in tail + data
            tail = data[-16:]
    tools = Path(env["sdk"]) / "build-tools" / env["tools"][-1]

    def capture(args):
        lines = []
        status = run(
            args,
            path.parent,
            child,
            check,
            lambda s: lines.append(s) if len(lines) < 2000 else None,
        )
        return status, "\n".join(lines)

    status, badging = capture([tools / ("aapt" + EXE), "dump", "badging", path])
    package = grab(r"^package: name='([^']+)'", badging)
    code = grab(r"versionCode='(\d+)'", badging)
    if status or not package or not code:
        raise ValueError("aapt 无法读取有效包名和版本号：" + badging[:300])
    status, sign = capture(
        [
            Path(env["jdk"]) / "bin" / ("java" + EXE),
            "-jar",
            tools / "lib/apksigner.jar",
            "verify",
            "--print-certs",
            path,
        ]
    )
    cert = grab(r"certificate SHA-256 digest: ([\da-fA-F]{64})", sign)
    if status == 0 and cert:
        signature = "签名验证通过"
        if "CN=Android Debug" in sign:
            signature = "调试证书 · 验证通过"
        if mode == "Release" and (
            "CN=Android Debug" in sign or "application-debuggable" in badging
        ):
            raise ValueError("Release 含调试签名或可调试标志，已拒绝作为发布产物")
    elif (
        mode == "Release"
        and not sigblock
        and not v1
        and path.name.endswith("-unsigned.apk")
        and "DOES NOT VERIFY" in sign
        and "application-debuggable" not in badging
    ):
        signature = "未签名 · 不能直接安装或发布"
    else:
        raise ValueError("apksigner 验证失败：" + sign[:400])
    return dict(
        package=package,
        versionName=grab(r"versionName='([^']*)'", badging),
        versionCode=code,
        min=grab(r"^sdkVersion:'([^']+)'", badging),
        target=grab(r"^targetSdkVersion:'([^']+)'", badging),
        abis=abis,
        size=size,
        sha256=h.hexdigest(),
        signed=bool(cert and status == 0),
        signature=signature,
        certificate=cert,
        mode=mode,
    )
