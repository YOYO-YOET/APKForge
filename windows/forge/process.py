"""No shell, bounded log pipe, whole-process-group cancellation."""

import os
from pathlib import Path
import signal
import subprocess
import threading
import queue


def child_env(home, env):
    keep = {
        "SYSTEMROOT",
        "WINDIR",
        "COMSPEC",
        "PATHEXT",
        "NUMBER_OF_PROCESSORS",
        "PROCESSOR_ARCHITECTURE",
        "LANG",
        "LC_ALL",
        "TZ",
        "OS",
        "SYSTEMDRIVE",
        "PATH",
    }
    values = {k: v for k, v in os.environ.items() if k.upper() in keep}
    profile = home / "profile"
    temp = home / "tmp"
    for d in (
        profile,
        temp,
        profile / ".android",
        profile / "Local",
        profile / "Roaming",
    ):
        d.mkdir(parents=True, exist_ok=True)
    values.update(
        HOME=str(profile),
        USERPROFILE=str(profile),
        LOCALAPPDATA=str(profile / "Local"),
        APPDATA=str(profile / "Roaming"),
        TMPDIR=str(temp),
        TEMP=str(temp),
        TMP=str(temp),
        ANDROID_USER_HOME=str(profile / ".android"),
        ANDROID_HOME=env["sdk"],
        ANDROID_SDK_ROOT=env["sdk"],
        JAVA_HOME=env["jdk"],
        GRADLE_USER_HOME=str(home / "gradle-cache"),
        PATH=str(Path(env["jdk"]) / "bin") + os.pathsep + os.environ.get("PATH", ""),
    )
    return values


def kill_tree(p):
    if os.name == "nt":
        cmd = Path(os.environ["SystemRoot"]) / "System32/taskkill.exe"
        try:
            subprocess.run(
                [str(cmd), "/PID", str(p.pid), "/T", "/F"],
                timeout=10,
                creationflags=subprocess.CREATE_NO_WINDOW,
                stdout=subprocess.DEVNULL,
                stderr=subprocess.DEVNULL,
            )
        except (OSError, subprocess.TimeoutExpired):
            pass
        if p.poll() is None:
            p.kill()
    else:
        try:
            os.killpg(p.pid, signal.SIGKILL)
        except ProcessLookupError:
            pass


def run(command, cwd, env, check, receive):
    check()
    p = subprocess.Popen(
        [str(x) for x in command],
        cwd=cwd,
        env=env,
        stdin=subprocess.DEVNULL,
        stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT,
        start_new_session=os.name != "nt",
        creationflags=subprocess.CREATE_NO_WINDOW if os.name == "nt" else 0,
    )
    output = queue.Queue(maxsize=256)
    done = threading.Event()

    def pump():
        with p.stdout:
            while not done.is_set():
                line = p.stdout.readline(32768)
                while not done.is_set():
                    try:
                        output.put(line, timeout=0.1)
                        break
                    except queue.Full:
                        pass
                if not line:
                    break

    threading.Thread(target=pump, daemon=True).start()
    try:
        while True:
            check()
            try:
                line = output.get(timeout=0.15)
            except queue.Empty:
                continue
            if not line:
                break
            receive(line.decode("utf8", "replace").rstrip("\r\n"))
        while p.poll() is None:
            check()
            try:
                p.wait(timeout=0.2)
            except subprocess.TimeoutExpired:
                pass
        return p.returncode
    except BaseException:
        kill_tree(p)
        p.wait(timeout=10)
        raise
    finally:
        done.set()
