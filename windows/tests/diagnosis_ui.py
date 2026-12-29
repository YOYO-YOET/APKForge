"""Replay an actual resource failure through the browser and test the clipboard."""
import os
import sys
import threading
from pathlib import Path
from playwright.sync_api import sync_playwright
from forge.server import Server
from forge.diagnostics import diagnose

def test(log):
    with log.open(encoding="utf-8") as f:
        d = diagnose(f)
    assert d["code"] == "missing"
    with Server() as server, sync_playwright() as ui:
        threading.Thread(target=server.serve_forever, daemon=True).start()
        browser = ui.chromium.launch(executable_path=os.getenv("CHROMIUM"), headless=True)
        page = browser.new_page(permissions=["clipboard-read", "clipboard-write"])
        errors = []
        page.on("pageerror", lambda e: errors.append(str(e)))
        page.goto(server.url + "/#" + server.token)
        page.wait_for_selector("#drop")
        for lang, key in [("zh","shareZh"),("en","shareEn")]:
            page.evaluate("""([lang,d])=>{
                localStorage.setItem("forge.lang",lang);
                show({id:"test",name:"sample",mode:"Debug",stage:"aapt",state:"failed",elapsed:3,
                      artifacts:[],diagnosis:d});
            }""",[lang,d])
            body = page.locator("main").inner_text()
            assert d["location"] in body and d["titleEn" if lang=="en" else "title"] in body
            page.locator('[data-action="copy-diagnosis"]').click()
            clip = page.evaluate("navigator.clipboard.readText()")
            assert clip == d[key] and "absent_title" not in clip
            print("PASS",lang,"render, line and safe clipboard")
        page.evaluate("""()=>show({id:"task",state:"cancelled",name:"demo",mode:"Debug",
                         stage:"cancelled",elapsed:0,artifacts:[]})""")
        assert not page.locator('[data-action="copy-diagnosis"]').count()
        assert not errors, errors
        print("PASS cancelled, no stale diagnosis")
        browser.close()

if __name__ == "__main__":
    test(Path(sys.argv[1]))
