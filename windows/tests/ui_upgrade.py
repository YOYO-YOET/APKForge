"""Actual Chromium browser smoke for the 0.4 interface and preflight export."""
import json
import os
from pathlib import Path
import tempfile
import threading
from playwright.sync_api import sync_playwright
from forge.server import Server
from forge.storage import Store
from .samples import generate

def run():
    output=Path(os.environ["SCREEN_DIR"])
    output.mkdir(parents=True,exist_ok=True)
    with tempfile.TemporaryDirectory() as temp, sync_playwright() as pw:
        root=Path(temp)
        generate(root/"samples")
        with Server(Store(root/"store")) as server:
            thread=threading.Thread(target=server.serve_forever,daemon=True);thread.start()
            try:
                browser=pw.chromium.launch(executable_path=os.environ["CHROMIUM"],headless=True,args=["--no-sandbox","--disable-gpu","--no-zygote"])
                page=browser.new_page(viewport={"width":1280,"height":900},device_scale_factor=1)
                errors=[];page.on("pageerror",lambda e:errors.append(str(e)))
                page.goto(server.url+"/#"+server.token)
                page.wait_for_selector("#drop")
                page.screenshot(path=str(output/"desktop-light-zh.png"),full_page=True)
                def english():
                    leaks=page.evaluate("""() => [...document.querySelectorAll('main,header,nav,.foot')].flatMap(root => root.innerText.split('\\n')).filter(s=>/[一-龥]/.test(s))""")
                    assert not leaks, leaks
                def nav(name):page.locator(f'#dock [data-action="{name}"]').click()
                nav("settings")
                page.select_option("#theme","dark")
                page.select_option("#language","en")
                assert page.locator("html").get_attribute("data-theme")=="dark"
                assert page.locator("html").get_attribute("lang")=="en"
                assert page.get_by_role("heading",name="Settings").count()==1
                page.select_option("#glass","solid")
                assert page.locator("html").get_attribute("data-glass")=="solid"
                assert page.locator("#dock").evaluate("(e)=>getComputedStyle(e).backdropFilter")=="none"
                page.select_option("#glass","glass")
                nav("home");page.wait_for_selector("#drop")
                assert page.get_by_role("heading",name="Build Android apps").count()==1
                english()
                page.screenshot(path=str(output/"desktop-dark-en.png"),full_page=True)
                assert page.locator("#dock").evaluate("(e)=>getComputedStyle(e).backdropFilter")!="none"
                page.set_viewport_size({"width":390,"height":844})
                assert page.evaluate("document.documentElement.scrollWidth <= 390")
                page.screenshot(path=str(output/"desktop-compact.png"),full_page=True)
                for width in (320,360,390,768,1280):
                    page.set_viewport_size({"width":width,"height":850})
                    assert page.evaluate("document.querySelector('#workspace').scrollWidth <= innerWidth"),width
                    assert page.evaluate("document.querySelector('#workspace').getBoundingClientRect().bottom <= document.querySelector('#dock').getBoundingClientRect().top"),width
                page.emulate_media(reduced_motion="reduce",contrast="more")
                assert page.locator("#dock").evaluate("(e)=>getComputedStyle(e).backdropFilter")=="none"
                assert page.locator("#dock").evaluate("(e)=>getComputedStyle(e,'::before').transitionDuration")=="0s"
                page.emulate_media(reduced_motion="no-preference",contrast="no-preference")
                page.set_viewport_size({"width":1280,"height":900})
                nav("guide");assert page.get_by_text("Compatibility matrix",exact=True).count()==1
                page.locator('[data-action="legal"]').click();assert page.get_by_text("User data and security",exact=True).count()==1
                page.screenshot(path=str(output/"desktop-legal-en.png"),full_page=True)
                nav("home");page.wait_for_selector("#drop")
                page.set_input_files("#archive",str(root/"samples/java.zip"))
                page.wait_for_selector(".preflight")
                assert page.get_by_text("Source preflight report",exact=True).count()==1
                assert page.locator('[data-action="build"]').is_disabled()
                with page.expect_download() as download:page.get_by_text("Export JSON",exact=True).click()
                report=json.loads(download.value.path().read_text())
                checks={x["key"]:x["state"] for x in report["preflight"]["checks"]}
                assert checks["archive"]=="pass" and checks["dependencies"]=="pending"
                english()
                assert len(report["sourceSHA256"])==64 and checks["verification"]=="pending"
                page.locator(".preflight").evaluate("(e)=>e.scrollIntoView()")
                page.screenshot(path=str(output/"desktop-preflight-en.png"),full_page=True)
                nav("settings");page.select_option("#language","zh")
                nav("history");page.wait_for_selector(".history")
                page.locator(".history").first.click();page.wait_for_selector("#trusted")
                assert page.get_by_text("源码测试报告",exact=True).count()==1
                page.screenshot(path=str(output/"desktop-preflight-zh.png"),full_page=True)
                nav("home");page.wait_for_selector("#drop");page.set_input_files("#archive",str(root/"samples/plain.zip"))
                page.wait_for_selector(".preflight");assert page.locator('[data-action="build"]').count()==0
                assert not errors,errors
                # Preferences survive reload.
                page.evaluate("async()=>{await saveDisplay;localStorage.clear()}")
                page.reload();page.wait_for_selector("#drop")
                assert page.locator("html").get_attribute("data-theme")=="dark"
                print("PASS: themes, English text checks, saved settings restored after clearing browser storage, reduced motion/contrast, dock clearance at 320–1280px, dock blur/fallback, compact layout, guide/legal, ZIP preflight, JSON export, build gate, unsupported source.")
                browser.close()
            finally:
                server.shutdown();thread.join()
if __name__=="__main__":run()
