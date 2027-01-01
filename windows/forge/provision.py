"""Opt-in private tools. Fetch only from fixed official metadata endpoints."""

import hashlib
import json
import os
from pathlib import Path
import re
import sys
import shutil
import tempfile
import time
import urllib.request
import xml.etree.ElementTree as XML
import zipfile
from .importer import unpack, MiB

ANDROID = "https://dl.google.com/android/repository/"
GRADLE = "https://downloads.gradle.org/distributions/"


class HttpsRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        if not newurl.startswith("https://"):
            raise ValueError("禁止重定向到非 HTTPS 下载")
        return super().redirect_request(req, fp, code, msg, headers, newurl)


def request(url):
    if not (url.full_url if isinstance(url,urllib.request.Request) else url).startswith("https://"):
        raise ValueError("下载地址无效")
    return urllib.request.build_opener(HttpsRedirect).open(url, timeout=25)


def metadata(url):
    with request(url) as response:
        return response.read(6 * MiB)


def resolve_gradle(home, info, online):
    """Use the producer's Gradle only when neither a wrapper nor a known floor is available."""
    agp=info.get("agp","")
    if info.get("gradle") or info.get("wrapper") or not re.fullmatch(r"\d+(?:\.\d+){1,2}",agp):
        return
    file=home/"tools"/"metadata"/("agp-"+agp+".txt")
    if file.is_file() and file.stat().st_size<32:
        version=file.read_text(encoding="ascii").strip()
    elif online:
        path=f"https://dl.google.com/dl/android/maven2/com/android/tools/build/gradle/{agp}/gradle-{agp}.module"
        record=json.loads(metadata(path))
        if record.get("component",{}).get("version")!=agp:
            raise ValueError("AGP publisher metadata mismatch")
        version=record["createdBy"]["gradle"]["version"]
    else:
        return
    if not isinstance(version,str) or not re.fullmatch(r"\d+(?:\.\d+){1,2}",version):
        raise ValueError("Invalid Gradle version in AGP metadata")
    file.parent.mkdir(parents=True,exist_ok=True)
    if not file.exists():
        temp=file.with_suffix(".tmp")
        temp.write_text(version,encoding="ascii")
        temp.replace(file)
    info.update(gradle=version,official=True,checksum="",distribution=f"gradle-{version}-bin.zip")
    info.setdefault("warnings",[]).append("AGP 发布元数据 / Publisher Gradle "+version)


def android_package(tree, part):
    host = {"win32": "windows", "darwin": "macosx", "linux": "linux"}[sys.platform]
    choices = []
    for pkg in tree.iter("remotePackage"):
        if pkg.get("path") != part or pkg.find("obsolete") is not None:
            continue
        if pkg.find("channelRef").get("ref") != "channel-0":
            continue
        if pkg.find("uses-license").get("ref") != "android-sdk-license":
            continue
        if re.search(r"-ext\d+", pkg.findtext("display-name", "")):
            continue
        for archive in pkg.iter("archive"):
            if archive.findtext("host-os") not in (None, host):
                continue
            url = archive.findtext("complete/url", "")
            if re.fullmatch(r"[\w.-]+\.zip", url):
                choices.append(
                    (
                        int(pkg.findtext("revision/major", "0")),
                        ANDROID + url,
                        archive.findtext("complete/checksum"),
                    )
                )
    if not choices:
        raise ValueError("官方目录没有匹配的稳定包 " + part)
    return max(choices)[1:]


def install(home, info, parts, check, log, progress):
    tools = home / "tools"
    tools.mkdir(exist_ok=True)
    tree = None
    for part in parts:
        check()
        category, v = part.split(";")
        log("准备下载 " + part)
        if category == "gradle":
            name = info["distribution"]
            if name not in (f"gradle-{v}-bin.zip", f"gradle-{v}-all.zip"):
                raise ValueError("Gradle distribution mismatch")
            if not info["official"] or not re.fullmatch(
                r"gradle-[\d.]+-(bin|all)\.zip", name
            ):
                raise ValueError("只允许官方 Gradle 发行版")
            url = GRADLE + name
            digest = metadata(url + ".sha256").decode().strip().split()[0]
            if info["checksum"] and digest.lower() != info["checksum"].lower():
                raise ValueError("项目与官方 Gradle SHA-256 不一致")
            target = tools / ("gradle-" + v)
        elif category == "jdk" and v in ("11","17","21"):
            release = json.loads(
                metadata(
                    f"https://api.github.com/repos/adoptium/temurin{v}-binaries/releases/latest"
                )
            )
            pkg = next(
                (
                    a
                    for a in release["assets"]
                    if a["name"].startswith(f"OpenJDK{v}U-jdk_x64_windows_hotspot_")
                    and a["name"].endswith(".zip")
                ),
                None,
            )
            if not pkg:
                raise ValueError("Temurin 缺少 Windows x64 JDK")
            url = pkg["browser_download_url"]
            digest = (pkg.get("digest") or "").removeprefix("sha256:")
            if not url.startswith(
                f"https://github.com/adoptium/temurin{v}-binaries/"
            ) or not url.endswith(".zip"):
                raise ValueError("无法确认 Temurin 来源")
            if not digest:
                digest=metadata(url+".sha256.txt").decode("ascii").split()[0]
            target = tools / ("jdk-"+v)
        elif category in {"platforms", "build-tools", "cmake", "ndk"} and re.fullmatch(
            r"(android-)?[\d.]+", v
        ):
            if tree is None:
                tree = XML.fromstring(metadata(ANDROID + "repository2-1.xml"))
            url, digest = android_package(tree, part)
            target = tools / "sdk" / category / v
        else:
            raise ValueError("不支持自动安装 " + part)
        if target.exists():
            raise ValueError("目标已存在，未覆盖，请先检查 " + str(target))
        if not re.fullmatch(r"[a-fA-F0-9]{64}", digest) and not (
            category in {"platforms", "build-tools", "cmake", "ndk"}
            and re.fullmatch(r"[a-fA-F0-9]{40}", digest)
        ):
            raise ValueError("官方元数据缺少校验值")
        h = hashlib.sha256() if len(digest) == 64 else hashlib.sha1()
        with tempfile.TemporaryDirectory(dir=tools) as temp:
            folder = Path(temp)
            path, extracted = tools/(digest+".part"), folder/"extracted"
            limit=(2048 if category=="ndk" else 512)*MiB
            if path.is_symlink():
                raise ValueError("Invalid cache path")
            size=path.stat().st_size if path.exists() else 0
            if size>limit:
                path.unlink()
                size=0
            req=urllib.request.Request(url,headers={"Accept-Encoding":"identity"})
            if size:
                req.add_header("Range",f"bytes={size}-")
            try:
                response=request(req)
            except urllib.error.HTTPError as e:
                if e.code!=416 or not size:
                    raise
                path.unlink()
                size=0
                response=request(url)
            with response:
                if response.status==200:
                    size=0
                elif response.status==206:
                    interval=re.fullmatch(r"bytes (\d+)-(\d+)/(\d+)",response.headers.get("Content-Range",""))
                    if not interval or int(interval[1])!=size or int(interval[2])+1!=int(interval[3]):
                        raise ValueError("Content-Range mismatch")
                else:
                    raise ValueError("Unexpected download status")
                length=int(response.headers.get("Content-Length") or 0)
                total=(size+length if length else 0) if response.status==200 else int(interval[3])
                if total>limit or shutil.disk_usage(tools).free<max(0,total-size)+(3072 if category=="ndk" else 512)*MiB:
                    raise ValueError("下载超限或可用空间不足")
                stamp=0
                with path.open("ab" if size else "wb") as out:
                    while True:
                        check()
                        block=response.read(256*1024)
                        if not block:
                            break
                        size+=len(block)
                        if size>limit:
                            raise ValueError("工具包超出下载上限")
                        out.write(block)
                        if time.monotonic()-stamp>0.25:
                            progress(part,size,total)
                            stamp=time.monotonic()
                if total and size!=total:
                    raise ValueError("Incomplete download")
            progress(part,size,total)
            with path.open("rb") as stream:
                while block:=stream.read(MiB):
                    check()
                    h.update(block)
            if h.hexdigest()!=digest.lower():
                path.unlink()
                raise ValueError("下载校验失败 "+part)
            log(f"{part} 下载 {size:,} 字节，校验通过，正在安装")
            unpack(path,extracted,check=check,verified_ndk=category=="ndk")
            if os.name != "nt":
                with zipfile.ZipFile(path) as z:
                    for e in z.infolist():
                        if not e.is_dir() and (e.external_attr >> 16) & 0o111:
                            (extracted / e.filename).chmod(0o755)
            children = list(extracted.iterdir())
            if category=="cmake" and (extracted/"bin"/("cmake.exe" if sys.platform=="win32" else "cmake")).is_file():
                children=[extracted]
            if len(children) != 1 or not children[0].is_dir():
                raise ValueError("官方安装包结构异常")
            target.parent.mkdir(parents=True, exist_ok=True)
            children[0].rename(target)
            path.unlink()
        log("已安装 " + part)
    progress("", 0, 0)
