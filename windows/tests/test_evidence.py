import unittest
import tempfile
from pathlib import Path
from unittest.mock import patch
from forge.engine import Job
from forge.storage import Store, write_json
from .samples import generate

class Evidence(unittest.TestCase):
    def test_source_binding(self):
        with tempfile.TemporaryDirectory() as td:
            root = Path(td)
            generate(root)
            store = Store(root / "store")
            key = store.new_id()
            src = store.inputs / (key + ".source")
            src.write_bytes((root / "java.zip").read_bytes())
            write_json(src.with_suffix(".json"), dict(name="java.zip",kind="archive"))
            with patch("forge.adapters.gradle.build") as build:
                first = Job(store,key,dict(trusted=True)).execute()
                self.assertEqual(first["state"],"failed")
                checked = Job(store,key).execute()
                self.assertEqual(checked["state"],"ready")
                src.write_bytes((root / "kotlin.zip").read_bytes())
                changed = Job(store,key,dict(trusted=True)).execute()
                self.assertNotEqual(checked["sourceSHA256"],changed["sourceSHA256"])
                self.assertEqual(changed["state"],"failed")
                self.assertIn("重新导入", " ".join(changed["lines"]))
                build.assert_not_called()
