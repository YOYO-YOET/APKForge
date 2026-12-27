"""Launch the local desktop session. Requires Python 3.11+."""

import sys
import os
from pathlib import Path
import shutil
import webbrowser

if sys.version_info < (3, 11):
    sys.exit("Python 3.11+ required")
from forge.server import Server
from forge.storage import Store, write_json


if __name__ == "__main__":
    if os.name != "nt":
        os.umask(0o077)
    sandbox = os.name == "nt" and "--sandbox" in sys.argv
    store = Store()
    if sandbox:
        store.output = Path(r"C:\Export").resolve(strict=True)
    with Server(store) as server:
        if sandbox:
            key = store.new_id()
            shutil.copyfile(
                Path(__file__).parent / "Input.zip", store.inputs / (key + ".source")
            )
            write_json(
                store.inputs / (key + ".json"), dict(name="Input.zip", kind="archive")
            )
            server.launch(key)
        url = server.url + "/#" + server.token
        print(
            "APK Forge | Local session\n"
            + url
            + "\nKeep this window open. Ctrl+C to quit.",
            flush=True,
        )
        if "--no-browser" not in sys.argv:
            webbrowser.open(url)
        try:
            server.serve_forever()
        except KeyboardInterrupt:
            pass
