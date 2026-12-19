"""Exercise the actual installer guard with temporary guest paths."""
import os
from pathlib import Path
import subprocess
import tempfile
import unittest

MODULE = Path(__file__).resolve().parents[1] / "guest/module"


class GuestModuleTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.apk = self.root / "system/app/DreamOSHome/DreamOSHome.apk"
        self.markers = [self.root / p for p in ("system/etc/vmos-logd-profile",
                                                 "vendor/etc/init/vmos-audio.rc")]
        for item in [self.apk, *self.markers]:
            item.parent.mkdir(parents=True, exist_ok=True)
            item.write_bytes(b"fixture")

    def guard(self, **overrides):
        env = dict(os.environ, API="35", ARCH="arm64", MAGISK_VER_CODE="30700",
                   BOOTMODE="true", MODPATH=str(self.root))
        script = (MODULE / "customize.sh").read_text()
        script = script.replace("-f /", '-f "$MODPATH"/')
        return subprocess.run(["sh", "-c", 'abort() { exit 51; }; ui_print() { :; };\n' + script],
                              env={**env, **overrides}, check=False).returncode

    def test_guest(self):
        self.assertEqual(self.guard(), 0)

    def test_incompatible(self):
        for option in (dict(BOOTMODE="false"), dict(API="33"), dict(ARCH="x86_64"),
                       dict(MAGISK_VER_CODE="30600")):
            with self.subTest(option=option):
                self.assertEqual(self.guard(**option), 51)

    def test_missing_files(self):
        for file in [self.apk, *self.markers]:
            file.unlink()
            self.assertEqual(self.guard(), 51)
            file.write_bytes(b"fixture")
