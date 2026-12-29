import io
import json
from pathlib import Path
import os
import stat
import sys
import tarfile
import tempfile
import threading
import time
import unittest
import zipfile
from http.client import HTTPConnection
from unittest.mock import patch

from forge.diagnostics import diagnose, redact
from forge.environment import inspect
from forge.engine import Job
from forge.importer import Invalid, unpack
from forge.process import run
from forge.scanner import scan
from forge.server import Server
from forge.storage import Store, write_json
from .samples import create, generate


class Core(unittest.TestCase):
    def setUp(self):
        t = tempfile.TemporaryDirectory()
        self.addCleanup(t.cleanup)
        self.t = Path(t.name)
        self.z, self.dest = self.t / "test.zip", self.t / "out"

    def test_zip_slip_and_devices(self):
        for i, name in enumerate(
            (
                "../out.txt",
                "/abs",
                "C:/abs",
                "x\\..\\x",
                "foo:ads",
                "aux.txt",
                "COM1",
                ". /a",
                "a/./b",
                "a//b",
            )
        ):
            with self.subTest(name=name):
                with zipfile.ZipFile(self.z, "w") as z:
                    z.writestr(name, b"x")
                with self.assertRaises(Invalid):
                    unpack(self.z, self.t / str(i))
        self.assertFalse((self.t / "out.txt").exists())

    def test_zip_symlink(self):
        link = zipfile.ZipInfo("link")
        link.external_attr = (stat.S_IFLNK | 0o777) << 16
        with zipfile.ZipFile(self.z, "w") as z:
            z.writestr(link, "../outside")
        with self.assertRaises(Invalid):
            unpack(self.z, self.dest)

    def test_case_duplicate(self):
        with zipfile.ZipFile(self.z, "w") as z:
            z.writestr("App/File", "")
            z.writestr("app/FILE", "")
        with self.assertRaises(Invalid):
            unpack(self.z, self.dest)

    def test_bomb(self):
        with zipfile.ZipFile(self.z, "w", zipfile.ZIP_DEFLATED) as z:
            z.writestr("a", b"\0" * (9 * 1024 * 1024))
        with self.assertRaises(Invalid):
            unpack(self.z, self.dest)

    def test_count_and_bytes(self):
        with zipfile.ZipFile(self.z, "w") as z:
            z.writestr("a", "one")
            z.writestr("b", "two")
        for k in ("MAX_TOTAL", "MAX_ENTRIES", "MAX_FILE"):
            with patch("forge.importer." + k, 1):
                with self.assertRaises(Invalid):
                    unpack(self.z, self.t / k)

    def test_tar_without_dot(self):
        with tarfile.open(self.z, "w:gz") as z:
            info = tarfile.TarInfo("folder/example")
            info.size = 3
            z.addfile(info, io.BytesIO(b"abc"))
        unpack(self.z, self.dest)
        self.assertEqual((self.dest / "folder/example").read_bytes(), b"abc")

    def test_tar_common_prefix(self):
        with tarfile.open(self.z, "w:gz") as z:
            folder = tarfile.TarInfo(".")
            folder.type = tarfile.DIRTYPE
            z.addfile(folder)
            z.addfile(tarfile.TarInfo("./app/settings.gradle"), io.BytesIO())
        unpack(self.z, self.dest)
        self.assertTrue((self.dest / "app/settings.gradle").is_file())

    def test_sandbox_config(self):
        from windows_sandbox import config

        tree = config(self.t / "a&b", self.t / "out", False)
        self.assertEqual(tree.findtext("Networking"), "Disable")
        self.assertEqual(tree.findtext("ClipboardRedirection"), "Disable")
        self.assertEqual(
            [n.text for n in tree.findall("MappedFolders/MappedFolder/ReadOnly")],
            ["true", "false"],
        )
        self.assertEqual(
            tree.findtext("MappedFolders/MappedFolder/HostFolder"), str(self.t / "a&b")
        )

    def test_tar_link(self):
        with tarfile.open(self.z, "w:gz") as z:
            info = tarfile.TarInfo("root/link")
            info.type = tarfile.SYMTYPE
            info.linkname = "../outside"
            z.addfile(info)
        with self.assertRaises(Invalid):
            unpack(self.z, self.dest)

    def test_folder_protocol(self):
        data = json.dumps([["foo/build.gradle", 3], ["foo/file.kt", 2]]).encode()
        self.z.write_bytes(len(data).to_bytes(4, "big") + data + b"abcde")
        unpack(self.z, self.dest, "folder")
        self.assertEqual((self.dest / "foo/file.kt").read_bytes(), b"de")

    def test_scan_multi(self):
        create(self.t, "multi")
        p = scan(self.t)
        self.assertEqual(p["root"], "multi/nested/demo")
        self.assertEqual(p["gradle"], "8.7")
        self.assertEqual(len(p["modules"]), 2)
        self.assertEqual(
            [m["module"] for m in p["modules"] if m["application"]], [":mobile"]
        )
        self.assertEqual(p["agp"], "8.5.2")

    def test_export_roots(self):
        for name,marker in [("Unity","unityLibrary"),("Godot","project.godot"),
                            ("React Native","package.json"),("Cordova","config.xml"),("Capacitor","capacitor.config.ts")]:
            with self.subTest(name=name):
                base=self.t/name
                root=create(base,"java")
                (root/marker).write_text({"config.xml":"<widget/>","package.json":'{"react-native":"1"}'}.get(marker,""))
                report=scan(base)
                self.assertEqual(report["kind"],name)
                self.assertFalse(report["issues"])

    def test_mapped_module(self):
        root=create(self.t,"java")
        (root/"settings.gradle").write_text("include ':client'\nproject(':client').projectDir=file('app')")
        self.assertEqual(scan(self.t)["modules"][0]["module"],":client")
        (root/"settings.gradle").write_text("project(':client').projectDir=file('../app')")
        self.assertTrue(scan(self.t)["issues"])

    def test_infer_without_wrapper(self):
        root=create(self.t,"java")
        (root/"gradle/wrapper/gradle-wrapper.properties").unlink()
        report=scan(self.t)
        self.assertEqual(report["gradle"],"8.7")
        self.assertTrue(report["official"])
        self.assertFalse(report["wrapper"])

    def test_native_versions(self):
        root=create(self.t,"java")
        with (root/"app/build.gradle").open("a") as f:
            f.write('android { ndkVersion "26.1.10909125"; externalNativeBuild { cmake { version "3.22.1" } } }')
        report=scan(self.t)
        self.assertEqual(report["ndkVersion"],"26.1.10909125")
        self.assertEqual(report["cmakeVersion"],"3.22.1")

    def test_jdk_selection(self):
        with patch("forge.environment.scan_jdk",return_value=[(Path("jdk17"),17),(Path("jdk21"),21)]):
            self.assertEqual(inspect(dict(agp="8.5.2",gradle="8.7",javaTarget="21"),self.t)["java"],21)
            self.assertEqual(inspect(dict(agp="8.0.2",gradle="8.0.2",javaTarget="21"),self.t)["java"],17)

    def test_cli_main(self):
        from forge.environment import scan_gradle
        root=self.t/"gradle-8.13"/"lib"
        root.mkdir(parents=True)
        (root/"gradle-launcher-8.13.jar").touch()
        cli=root/"gradle-gradle-cli-main-8.13.jar"
        cli.touch()
        with patch.dict(os.environ,GRADLE_HOME=str(root.parent)):
            self.assertEqual(scan_gradle(self.t,"8.13"),(str(cli),"8.13"))

    def test_kotlin(self):
        create(self.t, "kotlin")
        p = scan(self.t)
        self.assertEqual(p["languages"], ["Kotlin"])
        self.assertEqual(p["kotlin"], "1.9.24")
        self.assertEqual(p["modules"][0]["dsl"], "Kotlin DSL")

    def test_catalog(self):
        root = create(self.t, "kotlin")
        (root / "build.gradle.kts").write_text(
            "plugins { alias(libs.plugins.android.application) apply false }"
        )
        (root / "app/build.gradle.kts").write_text(
            "plugins { alias(libs.plugins.android.application) }"
        )
        (root / "gradle/libs.versions.toml").write_text(
            '[versions]\nagp="8.5.2"\n[plugins]\nandroid-application={id="com.android.application", version.ref="agp"}'
        )
        p = scan(self.t)
        self.assertEqual(p["agp"], "8.5.2")
        self.assertEqual(
            [m["module"] for m in p["modules"] if m["application"]], [":app"]
        )

    def test_framework_block(self):
        create(self.t, "flutter")
        p = scan(self.t)
        self.assertEqual(p["kind"], "Flutter")
        self.assertTrue(p["issues"])

    def test_unknown(self):
        create(self.t, "plain")
        self.assertTrue(scan(self.t)["issues"])

    def test_multi_root(self):
        create(self.t, "java")
        create(self.t, "multi")
        self.assertIn("多个", scan(self.t)["issues"][0])

    def test_incompatible(self):
        env = inspect(dict(agp="8.5.2", gradle="7.3", kotlin="2.2.0"), self.t)
        self.assertTrue(any("至少要求 Gradle" in v for v in env["errors"]))
        self.assertTrue(any("Kotlin" in v for v in env["errors"]))

    def test_safe_summary(self):
        line = "e: file:///private_user/gated.kt:21:3 Unresolved reference: gated"
        d = diagnose([line] * 2 + ["detail"] * 600 + ["App.java:46: error: cannot find symbol"], "exit 1")
        self.assertEqual((d["code"], d["location"], d["count"], d["logLine"]), ("symbol","gated.kt:21",2,1))
        for key in ("shareZh","shareEn"):
            self.assertNotIn("private_user", d[key])
            self.assertNotIn("gated", d[key])

    def test_first_specific_error(self):
        examples = [
            ("拒绝未知 Gradle 语句 · :app / build.gradle 第 11 行，未执行脚本", "script", "build.gradle:11"),
            ("Build file '/demo/app/build.gradle.kts' line: 13\n> Could not find method abc()", "method", "build.gradle.kts:13"),
            ("Android resource linking failed\nAndroidManifest.xml:2:5 AAPT: error: resource string/name (aka com.app:string/name) not found.", "missing","AndroidManifest.xml:2"),
            ("Could not resolve all files\nNo cached version of demo:lib:9", "offline", ""),
            ("at failed(Engine.java:315)\nFAILURE: Build failed", "unknown", ""),
            ("Could not GET https://test.invalid\nPKIX path building failed", "tls", ""),
            ("Manifest merger failed\nandroid:exported needs to be explicitly specified", "exported", ""),
        ]
        for raw, code, location in examples:
            with self.subTest(code=code):
                d = diagnose(raw.splitlines())
                self.assertEqual((d["code"],d["location"]), (code, location))

    def test_disk_and_live_tail(self):
        from forge.diagnostics import diagnose_job
        import tempfile
        with tempfile.TemporaryDirectory() as folder:
            log = Path(folder) / "build.log"
            log.write_text("header\nfoo.java:7: error: cannot find symbol\n"+"detail\n"*600)
            self.assertEqual(diagnose_job(log, ["exit 1"], "exit 1", False)["logLine"], 2)
            d = diagnose_job(log, ["No space left on device"], "exit 1", True)
            self.assertEqual((d["code"], d["logLine"]), ("disk", 0))

    def test_diagnostic_regressions(self):
        cases = [
            ("warning: helper throws OutOfMemoryError\nFoo.java:7: error: cannot find symbol","symbol","Foo.java:7"),
            ("w: file:///Foo.kt:1:1 OutOfMemoryError\nFoo.java:8: error: illegal start","source","Foo.java:8"),
            ("e: file:///foo/Foo.kt:3:7: Unresolved reference: libs","symbol","Foo.kt:3"),
            ("e: file:///foo/build.gradle.kts:3:7: Unresolved reference: libs","catalog","build.gradle.kts:3"),
            ("Build file '/foo/build.gradle.kts' line: 7\nScript compilation error:","dsl","build.gradle.kts:7"),
        ]
        for raw,code,location in cases:
            d=diagnose(raw.splitlines())
            self.assertEqual((d["code"],d["location"]), (code,location))
        self.assertNotIn("gated",redact("HTTPS://user:gated@test.invalid/x?a=gated"))
        self.assertNotIn("gated",redact("Authorization: Bearer gated"))

    def test_diagnostic_priority(self):
        diag = diagnose(
            ["JDK 21 · SDK ['34']", "Could not find group:artifact:9."], "exit 1"
        )
        self.assertEqual(diag["category"], "依赖")
        self.assertIn("group:artifact:9", diag["detail"])
        self.assertEqual(
            diagnose(["Manifest merger failed"], "exit 1")["category"], "构建配置"
        )
        self.assertEqual(
            diagnose(["Inconsistent JVM-target compatibility"], "exit 1")["category"],
            "构建配置",
        )

    def test_redaction(self):
        for text in (
            "storePassword = 'privateValue'",
            "keyPassword privateValue",
            "token: privateValue",
            "https://name:privateValue@example.com",
            "https://example.com?sig=privateValue",
        ):
            self.assertNotIn("privateValue", redact(text))

    def test_untrusted_never_executes(self):
        generate(self.t)
        store = Store(self.t / "data")
        key = store.new_id()
        (store.inputs / (key + ".source")).write_bytes(
            (self.t / "java.zip").read_bytes()
        )
        write_json(store.inputs / (key + ".json"), dict(kind="archive", name="demo"))
        with patch("forge.adapters.gradle.build") as invoke:
            r = Job(store, key, {"trusted": False}).execute()
            invoke.assert_not_called()
        self.assertEqual(r["state"], "failed")
        self.assertFalse(list(store.work.iterdir()))

    def test_timeout_stops_process(self):
        start = time.monotonic()

        def check():
            if time.monotonic() - start > 0.3:
                raise TimeoutError()

        with self.assertRaises(TimeoutError):
            run(
                [sys.executable, "-c", "import time; time.sleep(30)"],
                self.t,
                os.environ.copy(),
                check,
                lambda s: None,
            )
        self.assertLess(time.monotonic() - start, 12)

    def test_http_auth(self):
        with Server(Store(self.t)) as server:
            thread = threading.Thread(target=server.serve_forever, daemon=True)
            thread.start()
            try:
                for headers, wanted in (
                    ({}, 403),
                    ({"X-Forge": server.token}, 200),
                    ({"X-Forge": server.token, "Origin": "https://example.org"}, 403),
                    ({"X-Forge": server.token, "Host": "bad.invalid"}, 403),
                ):
                    c = HTTPConnection("127.0.0.1", server.server_port, timeout=5)
                    c.request("GET", "/api/home", headers=headers)
                    response = c.getresponse()
                    response.read()
                    self.assertEqual(response.status, wanted)
                    c.close()
            finally:
                server.shutdown()
                thread.join()


if __name__ == "__main__":
    unittest.main()
