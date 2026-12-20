"""Compare the finished host APK to the reference and inspect its nested packages and optional built-in ROM."""
import hashlib
import io
import os
from pathlib import Path
import sys
from zipfile import ZipFile, ZIP_STORED

from package_host import (
    BASE_HASH,
    BUNDLE_PROPS_ASSET,
    DASH,
    MAIN,
    ROM_ASSET,
    ROM_HASH,
    ROM_SIZE,
    ROOTED_PACKAGE,
    STANDARD_PACKAGE,
    guest_packages_for_edition,
    normalize_edition,
    patch,
    sha256_file,
)


def digest(data):
    return hashlib.sha256(data).hexdigest()


def parse_properties(raw: bytes) -> dict[str, str]:
    props: dict[str, str] = {}
    for line in raw.decode("utf-8").splitlines():
        line = line.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        k, v = line.split("=", 1)
        props[k.strip()] = v.strip()
    return props


def sha256_zip_entry(zf: ZipFile, name: str) -> tuple[int, str]:
    h = hashlib.sha256()
    total = 0
    with zf.open(name, "r") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            total += len(chunk)
            h.update(chunk)
    return total, h.hexdigest()


def validate(apk_path: Path | None = None):
    root = Path(__file__).resolve().parents[1]
    build = root / "build"
    target = apk_path if apk_path is not None else build / "DreamOS-VMOS-0.5.0-test.apk"
    pins = {name: expected for expected, name in
            (line.split() for line in (root / "guest/fleet.sha256").read_text().splitlines())}
    base = Path(os.environ["VMOS_BASE"])
    assert sha256_file(base) == BASE_HASH
    with ZipFile(base) as original, ZipFile(target) as host:
        assert host.testzip() is None
        names = host.namelist()
        assert len(names) == len(set(names))
        for name in original.namelist():
            if name == "AndroidManifest.xml":
                assert patch(original.read(name)) == host.read(name)
            elif not (name.startswith("META-INF/") and name.endswith((".RSA", ".SF", ".DSA", ".EC", "MANIFEST.MF"))):
                assert original.read(name) == host.read(name), name
        assert DASH.replace(".", "/").encode() in host.read("classes2.dex")
        assert MAIN.encode() in host.read("classes2.dex")
        assert MAIN.replace(".", "/").encode() in host.read("classes.dex")

        assert BUNDLE_PROPS_ASSET in names, "Missing assets/dreamos/bundle.properties"
        props = parse_properties(host.read(BUNDLE_PROPS_ASSET))
        edition = normalize_edition(props.get("edition"))
        expected_packages = set(guest_packages_for_edition(edition))
        for rooted, filename in [(False, STANDARD_PACKAGE), (True, ROOTED_PACKAGE)]:
            asset_key = f"assets/dreamos/{filename}"
            if filename not in expected_packages:
                assert asset_key not in names, f"Unexpected package {filename} in {edition} build"
                continue
            data = host.read(asset_key)
            assert data == (build / filename).read_bytes()
            if rooted:
                with ZipFile(io.BytesIO(data)) as module:
                    assert module.testzip() is None
                    data = module.read("system/app/DreamOSHome/DreamOSHome.apk")
            with ZipFile(io.BytesIO(data)) as guest:
                assert guest.testzip() is None
                assert (b"com.topjohnwu.magisk" in guest.read("classes.dex")) == rooted
                for file, sha in pins.items():
                    key = f"assets/dreamos/{file}"
                    if not rooted and file in ("VictorSuite.apk", "VictorRoot.apk"):
                        assert key not in guest.namelist()
                    else:
                        assert digest(guest.read(key)) == sha
            print("Verified", filename)

        rom_embedded = props.get("rom.embedded") == "true"
        if rom_embedded:
            assert ROM_ASSET in names, f"Missing embedded ROM {ROM_ASSET}"
            info = host.getinfo(ROM_ASSET)
            assert info.compress_type == ZIP_STORED, "Embedded ROM must be stored uncompressed (ZIP_STORED)"
            size, sha = sha256_zip_entry(host, ROM_ASSET)
            assert size == ROM_SIZE, f"Embedded ROM size mismatch: {size}"
            assert sha == ROM_HASH, f"Embedded ROM SHA-256 mismatch: {sha}"
            print("Verified embedded ROM", ROM_ASSET, size, "bytes")
        else:
            assert ROM_ASSET not in names, f"Unexpected embedded ROM {ROM_ASSET} in lightweight build"

        print("Verified original payload, bundle.properties, and dashboard", len(original.namelist()), "base entries")


if __name__ == "__main__":
    arg = Path(sys.argv[1]) if len(sys.argv) > 1 else None
    validate(arg)
