import json
import os
from pathlib import Path
import re
import shutil
import uuid
from datetime import datetime

from .environment import get_home

ID = re.compile(r"\d{8}-\d{6}-[a-f0-9]{12}")


def write_json(path, data):
    temp = path.with_suffix(".tmp")
    temp.write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf8")
    os.replace(temp, path)


class Store:
    def __init__(self, home=None):
        self.home = Path(home or get_home()).resolve()
        self.output, self.work, self.inputs = [
            self.home / name for name in ("Output", "work", "imports")
        ]
        for path in (self.output, self.work, self.inputs):
            path.mkdir(parents=True, exist_ok=True, mode=0o700)

    def new_id(self):
        return datetime.now().strftime("%Y%m%d-%H%M%S-") + uuid.uuid4().hex[:12]

    def report(self, key):
        if not ID.fullmatch(key):
            raise ValueError("任务编号无效")
        return json.loads(
            (self.output / key / "report.json").read_text(encoding="utf8")
        )

    def history(self):
        rows = []
        for folder in sorted(self.output.iterdir(), reverse=True):
            if not ID.fullmatch(folder.name):
                continue
            try:
                item = self.report(folder.name)
                rows.append(
                    {
                        k: item.get(k)
                        for k in (
                            "id",
                            "name",
                            "state",
                            "mode",
                            "started",
                            "elapsed",
                            "source",
                            "stage",
                        )
                    }
                )
            except (OSError, ValueError):
                continue
            if len(rows) >= 100:
                break
        return rows

    def recover(self):
        for folder in self.work.iterdir():
            if not ID.fullmatch(folder.name):
                continue
            try:
                r = self.report(folder.name)
                if r.get("state") == "running":
                    r.update(state="interrupted", stage="上次任务异常中断")
                    write_json(self.output / folder.name / "report.json", r)
            except (OSError, ValueError):
                pass
            shutil.rmtree(folder, ignore_errors=True)
        for path in self.inputs.glob("*.part"):
            if ID.fullmatch(path.stem):
                path.unlink(missing_ok=True)

    def clean(self, key):
        if not ID.fullmatch(key):
            raise ValueError("编号无效")
        for ext in (".source", ".json"):
            (self.inputs / (key + ext)).unlink(missing_ok=True)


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
