"""Optional real browser + SDK smoke. Run from source with Playwright and Chromium installed."""

import argparse
import hashlib
import os
from pathlib import Path
import tempfile
import threading
import zipfile
from playwright.sync_api import sync_playwright
from forge.server import Server
from .samples import generate


def test(ui, folder, screens):
    with Server() as server:
        thread = threading.Thread(target=server.serve_forever, daemon=True)
        thread.start()
        browser = ui.chromium.launch(executable_path=os.getenv("CHROMIUM"), headless=True)
        page = browser.new_page(viewport={"width": 1250, "height": 850})
        errors = []
        page.on("pageerror", lambda e: errors.append(str(e)))
        page.on("console", lambda msg: print(msg.text) if msg.type == "error" else None)
        page.on("dialog", lambda d: d.accept())

        def snap(name):
            if screens:
                page.screenshot(path=str(screens / (name + ".png")), full_page=True)

        def button(name):
            return page.locator(f'[data-action="{name}"]').first

        def upload(name):
            page.set_input_files("#archive", str(folder / (name + ".zip")))
            page.wait_for_selector("#drop", state="detached")

        try:
            page.goto(server.url + "/#" + server.token)
            page.wait_for_selector("#drop")
            snap("home")
            print("home OK", flush=True)
            page.set_viewport_size({"width": 390, "height": 860})
            assert page.evaluate("document.body.scrollWidth <= 390")
            snap("mobile")
            page.set_viewport_size({"width": 1250, "height": 850})
            page.set_input_files("#folder", str(folder / "multi"))
            page.get_by_text("Forge-multi", exact=True).first.wait_for()
            assert ":mobile" in page.locator("main").inner_text()
            button("clean").click()
            page.wait_for_selector("#drop")
            print("folder import OK", flush=True)
            upload("flutter")
            page.get_by_text("Flutter", exact=True).first.wait_for()
            assert not button("build").count()
            print("unsupported blocked", flush=True)
            button("clean").click()
            page.wait_for_selector("#drop")
            upload("java")
            page.wait_for_selector("#trusted")
            assert button("build").is_disabled()
            page.check("#trusted")
            page.check("#offline")
            snap("analysis")
            button("build").click()
            page.wait_for_selector("#log")
            print("build started", flush=True)
            snap("running")
            page.wait_for_selector("#log", state="detached", timeout=300000)
            snap("result")
            print(page.locator("main").inner_text()[:400], flush=True)
            assert "example.forge.demojava" in page.locator("main").inner_text()
            with page.expect_download() as dl:
                page.get_by_text("保存 APK", exact=True).click()
            path = dl.value.path()
            assert zipfile.is_zipfile(path)
            assert (
                hashlib.sha256(path.read_bytes()).hexdigest()
                in page.locator("main").inner_text()
            )
            button("history").click()
            button("report").click()
            page.wait_for_selector(".result")
            button("reopen").click()
            page.wait_for_selector("#trusted")
            page.check("#trusted")
            page.check("#offline")
            button("build").click()
            page.wait_for_selector("#log")
            page.wait_for_timeout(1600)
            button("cancel").click()
            page.get_by_text("已取消", exact=True).wait_for(timeout=25000)
            print("cancel OK", flush=True)
            button("clean").click()
            page.wait_for_selector("#drop")
            snap("history")
            assert not errors, errors
            print("browser smoke PASS", flush=True)
        finally:
            if errors:
                print("page errors:", errors, flush=True)
            browser.close()
            server.shutdown()
            thread.join()


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--screens", type=Path)
    args = parser.parse_args()
    if args.screens:
        args.screens.mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory() as td, sync_playwright() as ui:
        generate(Path(td))
        test(ui, Path(td), args.screens)
