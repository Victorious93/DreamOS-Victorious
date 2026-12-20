"""Unit tests for the DreamOS single-app dual-ROM host packager (synthetic fixtures only)."""
import hashlib
import importlib.util
from pathlib import Path
import tempfile
import unittest
from zipfile import ZipFile, ZIP_STORED

ROOT = Path(__file__).resolve().parents[1]
SPEC = importlib.util.spec_from_file_location("package_host", ROOT / "host/package_host.py")
PKG = importlib.util.module_from_spec(SPEC)
assert SPEC and SPEC.loader
SPEC.loader.exec_module(PKG)


def make_synthetic_inputs(tmp: Path) -> tuple[Path, Path, Path, Path, str]:
    base_apk = tmp / "vmos-base.apk"
    with ZipFile(base_apk, "w") as zf:
        zf.writestr("AndroidManifest.xml", b"synthetic-manifest")
        zf.writestr("classes.dex", b"synthetic-base-dex")
        zf.writestr("META-INF/CERT.RSA", b"old-sig")
    dex = tmp / "classes2.dex"
    dex.write_bytes(b"synthetic-dashboard-dex")
    build_dir = tmp / "build"
    build_dir.mkdir()
    (build_dir / PKG.STANDARD_PACKAGE).write_bytes(b"standard-apk-bytes")
    (build_dir / PKG.ROOTED_PACKAGE).write_bytes(b"rooted-zip-bytes")
    rom = tmp / "synthetic-rom.7z"
    rom_bytes = b"7z\xbc\xaf\x27\x1csynthetic-android15-rom-payload"
    rom.write_bytes(rom_bytes)
    rom_hash = hashlib.sha256(rom_bytes).hexdigest()
    return base_apk, dex, build_dir, rom, rom_hash


def parse_props(raw: bytes) -> dict[str, str]:
    out = {}
    for line in raw.decode("utf-8").splitlines():
        if "=" in line:
            k, v = line.split("=", 1)
            out[k] = v
    return out


class HostPackagerTests(unittest.TestCase):
    def test_edition_normalization(self):
        self.assertEqual(PKG.normalize_edition(None), "dual")
        self.assertEqual(PKG.normalize_edition("  DUAL "), "dual")
        self.assertEqual(PKG.normalize_edition("standard"), "standard")
        self.assertEqual(PKG.normalize_edition("Rooted"), "rooted")
        with self.assertRaises(ValueError):
            PKG.normalize_edition("unknown")

    def test_guest_packages_for_edition(self):
        self.assertEqual(
            PKG.guest_packages_for_edition("dual"),
            (PKG.STANDARD_PACKAGE, PKG.ROOTED_PACKAGE),
        )
        self.assertEqual(PKG.guest_packages_for_edition("standard"), (PKG.STANDARD_PACKAGE,))
        self.assertEqual(PKG.guest_packages_for_edition("rooted"), (PKG.ROOTED_PACKAGE,))

    def test_bundle_properties_format(self):
        embedded = parse_props(PKG.build_bundle_properties("dual", True).encode("utf-8"))
        self.assertEqual(embedded["edition"], "dual")
        self.assertEqual(embedded["rom.embedded"], "true")
        self.assertEqual(embedded["rom.asset"], PKG.ROM_ASSET_REL)
        self.assertEqual(embedded["rom.size"], str(PKG.ROM_SIZE))
        self.assertEqual(embedded["rom.sha256"], PKG.ROM_HASH)

        light = parse_props(PKG.build_bundle_properties("rooted", False).encode("utf-8"))
        self.assertEqual(light["edition"], "rooted")
        self.assertEqual(light["rom.embedded"], "false")
        self.assertEqual(light["rom.asset"], "")

    def test_verify_rom_rejects_mismatches(self):
        with tempfile.TemporaryDirectory() as td:
            tmp = Path(td)
            rom = tmp / "rom.7z"
            data = b"verified-rom-bytes"
            rom.write_bytes(data)
            sha = hashlib.sha256(data).hexdigest()

            PKG.verify_rom(rom, expected_size=len(data), expected_hash=sha)

            with self.assertRaises(ValueError):
                PKG.verify_rom(rom, expected_size=len(data) + 1, expected_hash=sha)
            with self.assertRaises(ValueError):
                PKG.verify_rom(rom, expected_size=len(data), expected_hash="0" * 64)

            link = tmp / "link.7z"
            link.symlink_to(rom)
            with self.assertRaises(ValueError):
                PKG.verify_rom(link, expected_size=len(data), expected_hash=sha)

    def test_package_host_dual_with_embedded_rom(self):
        with tempfile.TemporaryDirectory() as td:
            tmp = Path(td)
            base_apk, dex, build_dir, rom, rom_hash = make_synthetic_inputs(tmp)
            out_apk = tmp / "dual-allinone.apk"

            summary = PKG.package_host(
                source=base_apk,
                dest=out_apk,
                dex_path=dex,
                build_dir=build_dir,
                edition="dual",
                rom_path=rom,
                verify_base=False,
                patch_manifest=False,
                expected_rom_size=rom.stat().st_size,
                expected_rom_hash=rom_hash,
            )
            self.assertEqual(summary["edition"], "dual")
            self.assertTrue(summary["rom_embedded"])

            with ZipFile(out_apk) as zf:
                names = zf.namelist()
                self.assertNotIn("META-INF/CERT.RSA", names)
                self.assertIn(f"assets/dreamos/{PKG.STANDARD_PACKAGE}", names)
                self.assertIn(f"assets/dreamos/{PKG.ROOTED_PACKAGE}", names)
                # Shared single ROM entry even in dual mode, stored uncompressed.
                self.assertEqual(names.count(PKG.ROM_ASSET), 1)
                self.assertEqual(zf.getinfo(PKG.ROM_ASSET).compress_type, ZIP_STORED)
                self.assertEqual(zf.read(PKG.ROM_ASSET), rom.read_bytes())

                props = parse_props(zf.read(PKG.BUNDLE_PROPS_ASSET))
                self.assertEqual(props["edition"], "dual")
                self.assertEqual(props["rom.embedded"], "true")
                self.assertEqual(props["rom.sha256"], rom_hash)

    def test_package_host_single_editions_and_lightweight(self):
        with tempfile.TemporaryDirectory() as td:
            tmp = Path(td)
            base_apk, dex, build_dir, rom, rom_hash = make_synthetic_inputs(tmp)

            std_apk = tmp / "standard-light.apk"
            PKG.package_host(
                source=base_apk,
                dest=std_apk,
                dex_path=dex,
                build_dir=build_dir,
                edition="standard",
                rom_path=None,
                verify_base=False,
                patch_manifest=False,
            )
            with ZipFile(std_apk) as zf:
                names = zf.namelist()
                self.assertIn(f"assets/dreamos/{PKG.STANDARD_PACKAGE}", names)
                self.assertNotIn(f"assets/dreamos/{PKG.ROOTED_PACKAGE}", names)
                self.assertNotIn(PKG.ROM_ASSET, names)
                props = parse_props(zf.read(PKG.BUNDLE_PROPS_ASSET))
                self.assertEqual(props["edition"], "standard")
                self.assertEqual(props["rom.embedded"], "false")

            rooted_apk = tmp / "rooted-allinone.apk"
            PKG.package_host(
                source=base_apk,
                dest=rooted_apk,
                dex_path=dex,
                build_dir=build_dir,
                edition="rooted",
                rom_path=rom,
                verify_base=False,
                patch_manifest=False,
                expected_rom_size=rom.stat().st_size,
                expected_rom_hash=rom_hash,
            )
            with ZipFile(rooted_apk) as zf:
                names = zf.namelist()
                self.assertNotIn(f"assets/dreamos/{PKG.STANDARD_PACKAGE}", names)
                self.assertIn(f"assets/dreamos/{PKG.ROOTED_PACKAGE}", names)
                self.assertIn(PKG.ROM_ASSET, names)
                props = parse_props(zf.read(PKG.BUNDLE_PROPS_ASSET))
                self.assertEqual(props["edition"], "rooted")
                self.assertEqual(props["rom.embedded"], "true")

    def test_package_host_rejects_bad_rom_hash(self):
        with tempfile.TemporaryDirectory() as td:
            tmp = Path(td)
            base_apk, dex, build_dir, rom, _ = make_synthetic_inputs(tmp)
            out_apk = tmp / "bad.apk"
            with self.assertRaises(ValueError):
                PKG.package_host(
                    source=base_apk,
                    dest=out_apk,
                    dex_path=dex,
                    build_dir=build_dir,
                    edition="dual",
                    rom_path=rom,
                    verify_base=False,
                    patch_manifest=False,
                    expected_rom_size=rom.stat().st_size,
                    expected_rom_hash="f" * 64,
                )


if __name__ == "__main__":
    unittest.main()
