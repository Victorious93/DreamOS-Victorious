from pathlib import Path
import tempfile
import unittest
from zipfile import ZipFile

from host.signed_build import check, compare, identities, unpack, ROOT, PACKAGES


class SigningTests(unittest.TestCase):
    def test_exact_signers(self):
        pins = {"guest": "g", "host": "h"}
        for role, package in PACKAGES.items():
            expected = "h" if role == "host" else "g"
            check(role, package, [expected], pins)
            for bad in ([], ["unexpected"], [expected, expected]):
                with self.assertRaises(ValueError):
                    check(role, package, bad, pins)
            with self.assertRaises(ValueError):
                check(role, "other", [expected], pins)

    def test_downgrade(self):
        previous = dict.fromkeys(PACKAGES, 5)
        compare(previous, previous)
        compare(previous, dict.fromkeys(PACKAGES, 6))
        for role in PACKAGES:
            with self.assertRaises(ValueError):
                compare(previous, {**previous, role: 4})

    def test_no_init_in_repo(self):
        with self.assertRaises(ValueError):
            identities(ROOT / "private", True)

    def test_no_overwrite(self):
        with tempfile.TemporaryDirectory() as tmp:
            with self.assertRaises(FileExistsError):
                identities(Path(tmp), True)

    def test_ambiguous_payload(self):
        with tempfile.TemporaryDirectory() as tmp:
            src = Path(tmp) / "app.apk"
            dst = Path(tmp) / "payload.apk"
            with ZipFile(src, "w") as z:
                z.writestr("a.apk", b"first")
                z.writestr("b.apk", b"second")
            for pattern in ("absent", ".*apk"):
                with self.assertRaises(ValueError):
                    unpack(src, pattern, dst)
            self.assertFalse(dst.exists())
            unpack(src, r"a\.apk", dst)
            self.assertEqual(dst.read_bytes(), b"first")
