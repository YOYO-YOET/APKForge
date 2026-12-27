"""End-to-end build acceptance using the same Job class as the desktop server."""

import argparse
import hashlib
import os
from pathlib import Path
import shutil
import tempfile
from unittest.mock import patch

from forge.engine import Job
from forge.storage import Store, write_json
from .samples import NAMES, generate


def run_case(store, zip_path, mode="Debug", offline=False):
    source = store.new_id()
    original = hashlib.sha256(zip_path.read_bytes()).hexdigest()
    shutil.copyfile(zip_path, store.inputs / (source + ".source"))
    write_json(
        store.inputs / (source + ".json"), dict(name=zip_path.name, kind="archive")
    )
    analysis = Job(store, source).execute()
    assert analysis["state"] == "ready", analysis
    p = analysis["project"]
    name = zip_path.stem
    print(
        name,
        mode,
        p["kind"],
        p["languages"],
        [m["module"] for m in p["modules"]],
        flush=True,
    )
    row = dict(
        case=name,
        mode=mode,
        kind=p["kind"],
        issues=p["issues"],
        envErrors=analysis["env"]["errors"],
    )
    if name in ("flutter", "plain"):
        row["pass"] = bool(p["issues"]) and p["kind"] == (
            "Flutter" if name == "flutter" else "未识别"
        )
        row["state"] = "blocked"
    else:
        job = Job(store, source, dict(mode=mode, offline=offline, trusted=True))
        report = job.execute()
        for key in (
            "state",
            "elapsed",
            "artifacts",
            "diagnosis",
            "id",
            "tasks",
            "total",
        ):
            row[key] = report[key]
        if name in {"bad-dependency", "missing-sdk"}:
            wanted = "依赖" if name == "bad-dependency" else "本机环境"
            row["pass"] = (
                report["state"] == "failed"
                and report["diagnosis"]["category"] == wanted
                and (job.output / "build.log").stat().st_size > 0
            )
        else:
            row["pass"] = report["state"] == (
                "success" if mode == "Debug" else "unsigned"
            ) and (
                len(report["artifacts"]) == 1
                and report["artifacts"][0]["package"] == "example.forge.demo" + name
                and report["artifacts"][0]["versionCode"] == "7"
                and report["artifacts"][0]["min"] == "23"
                and report["artifacts"][0]["target"] == "34"
                and report["artifacts"][0]["signed"] == (mode == "Debug")
                and report["artifacts"][0]["module"]
                == (":mobile" if name == "multi" else ":app")
            )
        if not row["pass"]:
            print("\n".join(report["lines"][-30:]), flush=True)
    assert original == hashlib.sha256(zip_path.read_bytes()).hexdigest()
    assert (
        original
        == hashlib.sha256(
            (store.inputs / (source + ".source")).read_bytes()
        ).hexdigest()
    )
    row["sourceUnchanged"] = True
    print(
        row["state"], row.get("elapsed"), "PASS" if row["pass"] else "FAIL", flush=True
    )
    return row


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--fixtures", type=Path)
    parser.add_argument("--cases", nargs="+", default=[*NAMES, "release"])
    parser.add_argument("--offline", action="store_true")
    parser.add_argument("--out", type=Path, default=Path("acceptance.json"))
    args = parser.parse_args()
    store = Store()
    rows = []
    with tempfile.TemporaryDirectory() as td:
        inputs = args.fixtures or Path(td)
        if not args.fixtures:
            generate(inputs)
        for name in args.cases:
            if name == "missing-sdk":
                isolated = Store(Path(td) / "without-sdk")
                with patch.dict(
                    os.environ,
                    {
                        "ANDROID_HOME": "",
                        "ANDROID_SDK_ROOT": "",
                        "LOCALAPPDATA": td,
                        "HOME": td,
                        "USERPROFILE": td,
                    },
                ):
                    row = run_case(isolated, inputs / (name + ".zip"))
                    shutil.copytree(
                        isolated.output / row["id"], store.output / row["id"]
                    )
            elif name == "release":
                row = run_case(store, inputs / "java.zip", "Release", args.offline)
            else:
                row = run_case(store, inputs / (name + ".zip"), offline=args.offline)
            rows.append(row)
            write_json(args.out, rows)
    return int(not all(r["pass"] for r in rows))


if __name__ == "__main__":
    raise SystemExit(main())
