"""Run trusted failure_cases.py fixtures offline using the actual desktop Job."""
from pathlib import Path
import hashlib
import shutil
import sys
from forge.engine import Job
from forge.storage import Store, write_json


def run(folder):
    store = Store()
    expected = {"good": None, "syntax": "symbol", "resource": "missing",
                "script": "method", "manifest": "exported", "dependency": "offline"}
    for name, code in expected.items():
        archive = folder / (name + ".zip")
        original = hashlib.sha256(archive.read_bytes()).hexdigest()
        source = store.new_id()
        shutil.copyfile(archive, store.inputs / (source + ".source"))
        write_json(store.inputs / (source + ".json"), dict(name=archive.name, kind="archive"))
        analysis = Job(store, source).execute()
        assert analysis["state"] == "ready" and not analysis["env"]["errors"], analysis.get("stage")
        job = Job(store, source, dict(mode="Debug", offline=True, trusted=True))
        result = job.execute()
        d = result["diagnosis"]
        assert store.report(job.id)["diagnosis"] == d
        assert hashlib.sha256(archive.read_bytes()).hexdigest() == original
        if code is None:
            assert result["state"] == "success" and d is None and result["artifacts"][0]["signed"]
            print("PASS good verified APK", flush=True)
            continue
        assert result["state"] == "failed" and d["code"] == code, d
        lines = (job.output / "build.log").read_text(encoding="utf8").splitlines()
        assert d["logLine"] > 0 and d["detail"] in lines[d["logLine"] - 1]
        print("PASS", name, code, d["location"], "log", d["logLine"], flush=True)


if __name__ == "__main__":
    run(Path(sys.argv[1]))
