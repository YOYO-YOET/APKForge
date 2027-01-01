"""Optional repair in a disposable extraction. Paths come only from the local planner."""
import base64
import json
import hashlib
import queue
from pathlib import Path
import shutil
import subprocess
import threading
import urllib.request
from urllib.parse import urlsplit
from . import environment

BIN = Path(__file__).resolve().parents[1] / "native"
MODELS = {
    "05": ("0.5",491400064,"ebb2015119c907b064c512bf053e945850b5875f","1d9614638d18024d0fbb36575a15f1302a3adf044df10345688ec4f6e1c4ff32"),
    "15": ("1.5",1117320768,"f86cb2c1fa58255f8052cc32aeede1b7482d4361","cc324af070c2ecbfd324a30884d2f951a7ff756aba85cb811a6ec436933bb046")
}

class Redirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        u=urlsplit(newurl)
        if u.scheme!="https" or u.port not in (None,443) or not (u.hostname=="huggingface.co" or (u.hostname or "").endswith(".hf.co")):
            raise ValueError("Untrusted model origin")
        return super().redirect_request(req,fp,code,msg,headers,newurl)

def model(job, key):
    ver,size,rev,digest=MODELS[key]
    directory=job.store.home/"models"
    directory.mkdir(exist_ok=True)
    file=directory/(key+".gguf")
    part=file.with_suffix(".part")
    if not file.is_file():
        if job.meta.get("offline"):
            raise ValueError("离线模式缺少模型 / Model not cached")
        job.stage("Qwen2.5-Coder "+ver+"B · "+str(size)+" B")
        pos=part.stat().st_size if part.exists() else 0
        if pos>size:
            part.unlink()
            pos=0
        if pos<size:
            url=f"https://huggingface.co/Qwen/Qwen2.5-Coder-{ver}B-Instruct-GGUF/resolve/{rev}/qwen2.5-coder-{ver}b-instruct-q4_k_m.gguf"
            req=urllib.request.Request(url,headers={"Range":f"bytes={pos}-","Accept-Encoding":"identity"})
            with urllib.request.build_opener(Redirect).open(req,timeout=30) as response:
                if response.status==200:
                    pos=0
                elif response.status!=206 or response.headers.get("Content-Range")!=f"bytes {pos}-{size-1}/{size}":
                    raise ValueError("Unexpected model response")
                with part.open("ab" if pos else "wb") as out:
                    while block:=response.read(256*1024):
                        job.check()
                        pos+=len(block)
                        if pos>size:
                            raise ValueError("Unexpected size")
                        out.write(block)
                        job.set(current=f"Qwen {ver}B · {pos:,} / {size:,} B")
            if pos!=size:
                raise ValueError("Incomplete download")
    src=file if file.exists() else part
    with src.open("rb") as f:
        if hashlib.file_digest(f,"sha256").hexdigest()!=digest:
            src.unlink()
            raise ValueError("Model SHA-256 mismatch")
    if src==part:
        part.replace(file)
    return file

def inside(base, name):
    p=(base/name).resolve()
    if not p.is_relative_to(base.resolve()) or p==base.resolve():
        raise ValueError("Repair path rejected")
    return p

def repair_hash(digest, preview, files, copies):
    data=json.dumps([digest, preview, files, copies], sort_keys=True, ensure_ascii=False, separators=(",",":"))
    return hashlib.sha256(data.encode()).hexdigest()


def apply(job, root, digest):
    mode=job.meta.get("repair","off")
    if mode=="off":
        return
    if job.is_build:
        if job.options.get("repairDigest")!=job.meta.get("repairDigest") or not job.meta.get("repairDigest"):
            raise ValueError("Review the repair diff again")
        if job.meta["repairDigest"] != repair_hash(digest,job.meta["preview"],job.meta["additions"],job.meta["copies"]):
            raise ValueError("Repair changed since review / 预览已变化")
        for rel,content in job.meta["additions"].items():
            job.check()
            p=inside(root,rel)
            p.parent.mkdir(parents=True,exist_ok=True)
            with p.open("xb") as f:
                f.write(content.encode())
        for target,origin in job.meta["copies"]:
            p=inside(root,target)
            p.parent.mkdir(parents=True,exist_ok=True)
            with inside(root,origin).open("rb") as src, p.open("xb") as dest:
                shutil.copyfileobj(src,dest)
        job.set(repair=job.meta["preview"])
        return
    job.stage("APK Forge · "+("AI" if mode in MODELS else "Rules"))
    jdk=next((p for p,v in environment.scan_jdk(job.store.home/"tools") if v>=11),None)
    if not jdk:
        raise ValueError("修复需要 JDK 11+ / JDK 11+ required for repair")
    args=[jdk/"bin"/("java"+environment.EXE),"-Xmx256m","-jar",BIN/"repair.jar",root,digest,"model" if mode in MODELS else "rules"]
    events=queue.Queue()
    with (job.work/"planner.log").open("wb") as log, subprocess.Popen(args,cwd=BIN,creationflags=getattr(subprocess,"CREATE_NO_WINDOW",0),stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=log) as proc:
        def listen():
            for line in proc.stdout:
                events.put(line)
            events.put(None)
        threading.Thread(target=listen,daemon=True).start()
        cached=None
        try:
            while True:
                job.check()
                try:
                    line=events.get(timeout=.2)
                except queue.Empty:
                    continue
                if line is None:
                    break
                cached=cached or model(job,mode)
                job.stage("llama.cpp · Qwen2.5-Coder")
                with subprocess.Popen([BIN/"forgeai.exe",cached],cwd=BIN,creationflags=getattr(subprocess,"CREATE_NO_WINDOW",0),stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=log) as ai:
                    try:
                        data=base64.b64decode(line)
                        while True:
                            job.check()
                            try:
                                out,_=ai.communicate(data,timeout=.5)
                                break
                            except subprocess.TimeoutExpired:
                                data=None
                    finally:
                        if ai.poll() is None:
                            ai.kill()
                if ai.returncode or not out or len(out)>16384:
                    raise ValueError("Local inference failed")
                proc.stdin.write(base64.b64encode(out)+b"\n")
                proc.stdin.flush()
            if proc.wait(timeout=5):
                raise ValueError("Repair failed / 无法生成受限补丁")
        finally:
            if proc.poll() is None:
                proc.kill()
    preview=(job.work/"diff.txt").read_text("utf8")
    changes=job.work/"changes"
    files={p.relative_to(changes).as_posix():p.read_bytes().decode() for p in changes.rglob("*") if p.is_file()}
    copies=[line.split("\t") for line in (job.work/"copies.txt").read_text("utf8").splitlines()]
    checksum=repair_hash(digest,preview,files,copies)
    job.meta.update(preview=preview,additions=files,copies=copies,repairDigest=checksum)
    job.set(repair=preview,repairDigest=checksum)
