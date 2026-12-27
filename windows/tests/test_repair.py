from pathlib import Path
import shutil, tempfile, unittest, hashlib
from types import SimpleNamespace
from forge import repair
from forge.environment import scan_jdk

class RepairFlow(unittest.TestCase):
    def test_copy_and_replay(self):
        with tempfile.TemporaryDirectory() as d:
            home=Path(d).resolve()
            if not any(v>=11 for p,v in scan_jdk(home)):
                self.skipTest('Requires JDK 11+')
            meta={'repair':'rules'}
            job=SimpleNamespace(store=SimpleNamespace(home=home),work=home/'test',meta=meta,
                is_build=False,stage=lambda *a:None,check=lambda:None,set=lambda **kw:None)
            def fixture(root):
                src=root/'app/src/main/java/dev/demo/MainActivity.java'
                src.parent.mkdir(parents=True)
                src.write_text('package dev.demo;\npublic class MainActivity extends android.app.Activity {}')
            root=job.work/'src'
            fixture(root)
            repair.apply(job,root,"sample")
            self.assertIn('settings.gradle',meta['additions'])
            self.assertIn('app/src/main/AndroidManifest.xml',meta['additions'])
            self.assertIn('app/build.gradle',meta['additions'])
            job.is_build=True
            job.options={}
            dest=home/'replay/src'
            fixture(dest)
            with self.assertRaises(ValueError):
                repair.apply(job,dest,"sample")
            job.options={'repairDigest':meta['repairDigest']}
            repair.apply(job,dest,"sample")
            for name in meta['additions']:
                self.assertEqual((root/name).read_bytes(),(dest/name).read_bytes())
    def test_reject_escape(self):
        with self.assertRaises(ValueError):
            repair.inside(Path.cwd(),'../outside')
