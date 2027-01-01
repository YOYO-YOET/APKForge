"""Run only on the deliberately trusted archives produced by the fixture generators."""
import argparse
from pathlib import Path
import hashlib

from forge.desktop_jobs import Request
from forge.storage import Store


def run(store, folder, name):
    case, *options = name.split(":")
    archive = folder / (case + ".zip")
    before = hashlib.sha256(archive.read_bytes()).hexdigest()
    analysis = Request("import", case, str(archive), options=dict(offline=True,repair="rules" if "rules" in options else "off")).run(store)
    assert analysis["state"] == "ready", analysis.get("lines", [])[-6:]
    assert not analysis["project"]["issues"], analysis["project"]["issues"]
    assert not analysis["env"]["errors"], analysis["env"]["errors"]
    if case.endswith("873"):
        assert analysis["env"]["gradle"] == "8.9", analysis["env"]["gradle"]
    result = Request("build", case, source=analysis["source"], options=dict(
        mode="Release" if "release" in options else "Debug", offline=True, trusted=True,
        format="AAB" if "aab" in options else "APK", flavor="free" if case=="flavor" else "",
        repairDigest=analysis.get("repairDigest"))).run(store)
    # The sample configures no JAR signing scheme for its bundle. Check its actual ZIP entries too.
    unsigned = "release" in options or "aab" in options
    assert result["state"] == ("unsigned" if unsigned else "success"), result["lines"][-12:]
    assert result["artifacts"]
    assert before == hashlib.sha256(archive.read_bytes()).hexdigest()
    for artifact in result["artifacts"]:
        data=store.output / result["id"] / "apk" / artifact["file"]
        assert artifact["sha256"] == hashlib.sha256(data.read_bytes()).hexdigest()
        assert artifact["signed"] is not unsigned
        if "aab" in options:
            import zipfile
            with zipfile.ZipFile(data) as bundle:
                assert bundle.testzip() is None and "BundleConfig.pb" in bundle.namelist()
                assert not any(f.upper().startswith("META-INF/") and f.upper().endswith(".SF") for f in bundle.namelist())
        if case == "native":
            assert artifact["abis"] == ["arm64-v8a","x86_64"],artifact["abis"]
        print("PASS",name,result["state"],artifact["file"],artifact["sha256"],artifact.get("abis"),"cache",result.get("cached"),flush=True)


if __name__=="__main__":
    parser=argparse.ArgumentParser()
    parser.add_argument("folder",type=Path)
    parser.add_argument("cases",nargs="+")
    args=parser.parse_args()
    store=Store()
    for name in args.cases:
        run(store,args.folder,name)

