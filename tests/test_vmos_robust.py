"""Robustness tests for the VMOS ROM zip tools (synthetic ROMs only)."""
import io
import json
import tempfile
import unittest
import zipfile
from pathlib import Path
from unittest import mock

from dreamos import vmos
from dreamos.vmos import apply_overlay, check_rom, diff_roms, edit_build_prop, list_rom
from tests.test_vmos import PROP, _info, fake_rom_bytes


class VmosRobustTests(unittest.TestCase):
    def setUp(self):
        self._t = tempfile.TemporaryDirectory()
        self.d = Path(self._t.name)

    def tearDown(self):
        self._t.cleanup()

    def overlay(self):
        o = self.d / "ov"
        (o / "apps").mkdir(parents=True, exist_ok=True)
        (o / "apps" / "Hello.apk").write_bytes(b"APK")
        (o / "overlay.json").write_text(json.dumps({
            "schema": 1, "build_prop": {"set": {"ro.dreamos.version": "1"}},
            "files": [{"src": "apps/Hello.apk", "dest": "system/app/Hello/Hello.apk"}]}))
        return o

    def zip_of(self, name, entries):
        p = self.d / name
        with zipfile.ZipFile(p, "w") as z:
            for info, data in entries:
                z.writestr(info, data)
        return p

    def test_chunked_copy_preserves_large_entry(self):
        big = bytes(range(256)) * 4096  # 1 MiB
        src = self.d / "src.zip"
        src.write_bytes(fake_rom_bytes(extra=[("system/lib/big.so", big)]))
        with mock.patch.object(vmos, "CHUNK", 1000):
            out = apply_overlay(src, self.overlay(), self.d / "out.zip")
        with zipfile.ZipFile(out) as z:
            self.assertEqual(z.read("system/lib/big.so"), big)
        d = diff_roms(src, out)
        self.assertEqual(d["changed"], ["system/build.prop"])
        self.assertEqual(d["mode_changed"], [])

    def test_non_utf8_build_prop_survives_repack(self):
        prop = b"# caf\xe9 \xff\nro.build.version.sdk=25\nro.product.model=VM\n"
        src = self.zip_of("src.zip", [(_info("system/build.prop"), prop)])
        self.assertTrue(check_rom(src).as_dict()["ok"])
        out = apply_overlay(src, self.overlay(), self.d / "out.zip")
        with zipfile.ZipFile(out) as z:
            data = z.read("system/build.prop")
        self.assertTrue(data.startswith(b"# caf\xe9 \xff\n"))
        self.assertIn(b"ro.dreamos.version=1", data)

    def test_crlf_build_prop_keeps_crlf(self):
        self.assertEqual(edit_build_prop("a=1\r\nb=2\r\n", {"b": "3"}, []), "a=1\r\nb=3\r\n")
        self.assertEqual(edit_build_prop("a=1\nb=2", {"c": "3"}, []), "a=1\nb=2\n# DreamOS Victorious overlay\nc=3\n")

    def test_check_missing_file_reports_error(self):
        r = check_rom(self.d / "nope.zip")
        self.assertFalse(r.as_dict()["ok"])
        self.assertTrue(any("cannot read" in e for e in r.errors))

    def test_corrupt_inner_zip_blames_inner(self):
        p = self.zip_of("rom.zip", [(_info("inner.zip", stored=True), b"PK\x03\x04garbage-not-a-zip")])
        r = check_rom(p)
        self.assertEqual(r.nested_kind, "zip")
        self.assertTrue(any("inner.zip" in e and "not a valid zip" in e for e in r.errors), r.errors)

    def test_dir_entries_added_only_when_rom_uses_them(self):
        dirs = [(_info("system/", 0o755), b""), (_info("system/build.prop"), PROP)]
        with_dirs = self.zip_of("d.zip", dirs)
        without = self.d / "f.zip"
        without.write_bytes(fake_rom_bytes())
        out1 = apply_overlay(with_dirs, self.overlay(), self.d / "o1.zip")
        out2 = apply_overlay(without, self.overlay(), self.d / "o2.zip")
        with zipfile.ZipFile(out1) as z:
            names = z.namelist()
            self.assertIn("system/app/", names)
            self.assertIn("system/app/Hello/", names)
            self.assertLess(names.index("system/app/Hello/"), names.index("system/app/Hello/Hello.apk"))
            self.assertEqual(names.count("system/"), 1)
        with zipfile.ZipFile(out2) as z:
            self.assertFalse([n for n in z.namelist() if n.endswith("/")])

    def test_list_directory_streams(self):
        tree = self.d / "tree"
        (tree / "system").mkdir(parents=True)
        (tree / "system" / "f").write_bytes(b"x" * 5000)
        with mock.patch.object(vmos, "CHUNK", 64):
            inv = list_rom(tree)
        self.assertEqual(inv["system/f"]["size"], 5000)


if __name__ == "__main__":
    unittest.main()
