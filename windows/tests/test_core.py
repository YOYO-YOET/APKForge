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
