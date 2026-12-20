"""Package the DreamOS host dashboard into the verified VMOS+ APK without rewriting vendor bytecode."""
import hashlib
import os
from pathlib import Path
import struct
import sys
from zipfile import ZipFile, ZIP_STORED

BASE_HASH = "48a4ae00d772f7673c77164d7702f46914a54f873272aad3756c0adeae9364ff"
ROM_SIZE = 857353983
ROM_HASH = "1707e3e9bcf9a2441405ec66890f8aa8608b7e83bb4233cd6823a04ad070e4dc"
ROM_FILENAME = "dreamos-android15.7z"
ROM_ASSET_REL = f"dreamos/rom/{ROM_FILENAME}"
ROM_ASSET = f"assets/{ROM_ASSET_REL}"
BUNDLE_PROPS_ASSET = "assets/dreamos/bundle.properties"
DREAMOS_VERSION = "0.5.0"
STANDARD_PACKAGE = "DreamOS-Standard-0.5.0.apk"
ROOTED_PACKAGE = "DreamOS-Rooted-0.5.0-Magisk.zip"
VALID_EDITIONS = ("dual", "standard", "rooted")
MAIN = "com.vmos.plus.MainActivity"
DASH = "dev.victorious.dreamos.host.Dashboard"


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()


def normalize_edition(edition: str | None) -> str:
    value = (edition or "dual").strip().lower()
    if value not in VALID_EDITIONS:
        raise ValueError(f"Unsupported DREAMOS_EDITION {edition!r}; expected one of {', '.join(VALID_EDITIONS)}")
    return value


def guest_packages_for_edition(edition: str) -> tuple[str, ...]:
    mode = normalize_edition(edition)
    if mode == "standard":
        return (STANDARD_PACKAGE,)
    if mode == "rooted":
        return (ROOTED_PACKAGE,)
    return (STANDARD_PACKAGE, ROOTED_PACKAGE)


def verify_rom(rom_path: Path, expected_size: int = ROM_SIZE, expected_hash: str = ROM_HASH) -> None:
    if not rom_path.is_file() or rom_path.is_symlink():
        raise ValueError(f"DREAMOS_ROM must be a regular file: {rom_path}")
    actual_size = rom_path.stat().st_size
    if actual_size != expected_size:
        raise ValueError(f"DREAMOS_ROM size mismatch: got {actual_size} bytes, expected {expected_size} bytes")
    actual_hash = sha256_file(rom_path)
    if actual_hash != expected_hash:
        raise ValueError(f"DREAMOS_ROM SHA-256 mismatch: got {actual_hash}, expected {expected_hash}")


def build_bundle_properties(
    edition: str,
    rom_embedded: bool,
    rom_filename: str = ROM_FILENAME,
    rom_size: int = ROM_SIZE,
    rom_sha256: str = ROM_HASH,
    version: str = DREAMOS_VERSION,
) -> str:
    mode = normalize_edition(edition)
    asset_rel = f"dreamos/rom/{rom_filename}" if rom_embedded else ""
    lines = [
        f"dreamos.version={version}",
        f"edition={mode}",
        f"rom.embedded={'true' if rom_embedded else 'false'}",
        f"rom.asset={asset_rel}",
        f"rom.filename={rom_filename}",
        f"rom.size={rom_size}",
        f"rom.sha256={rom_sha256}",
    ]
    return "\n".join(lines) + "\n"


def patch(data):
    kind, header, size = struct.unpack_from("<HHI", data)
    assert (kind, header, size) == (3, 8, len(data))
    kind, header, size, count, styles, flags, start, end = struct.unpack_from("<HHIIIIII", data, 8)
    assert (kind, header, styles, flags, start, end) == (1, 28, 0, 0, 28 + count * 4, 0)
    pool = bytearray(data[8:8 + size])
    offsets = struct.unpack_from(f"<{count}I", pool, header)
    strings = []
    for off in offsets:
        pos = start + off
        length = struct.unpack_from("<H", pool, pos)[0]
        strings.append(pool[pos + 2:pos + 2 + length * 2].decode("utf-16le"))
    pool[start:start] = struct.pack("<I", size - start)
    pool.extend(struct.pack("<H", len(DASH)) + DASH.encode("utf-16le") + bytes(2))
    pool.extend(bytes(-len(pool) % 4))
    struct.pack_into("<II", pool, 4, len(pool), count + 1)
    struct.pack_into("<I", pool, 20, start + 4)
    chunks = []
    pos = 8 + size
    while pos < len(data):
        typ, _, length = struct.unpack_from("<HHI", data, pos)
        assert length >= 8
        name = strings[struct.unpack_from("<I", data, pos + 20)[0]] if typ in (258, 259) else ""
        chunks.append((typ, name, data[pos:pos + length]))
        pos += length
    matches = []
    for i, (typ, name, chunk) in enumerate(chunks):
        if (typ, name) != (258, "activity"):
            continue
        offset, stride, number = struct.unpack_from("<HHH", chunk, 24)
        for j in range(number):
            attr = 16 + offset + j * stride
            field, raw = struct.unpack_from("<II", chunk, attr + 4)
            if strings[field] == "name" and raw < count and strings[raw] == MAIN:
                matches.append((i, attr))
    (i, attr), = matches
    assert [(t, n) for t, n, _ in chunks[i + 1:i + 8]] == [
        (258, "intent-filter"), (258, "action"), (259, "action"),
        (258, "category"), (259, "category"), (259, "intent-filter"), (259, "activity"),
    ]
    launcher = bytearray(chunks[i][2])
    for field in (attr + 8, attr + 16):
        assert struct.unpack_from("<I", launcher, field)[0] == strings.index(MAIN)
        struct.pack_into("<I", launcher, field, count)
    # Keep the original activity intact, and move only its launcher intent filter.
    original = chunks[i][2]
    closing = chunks[i + 7][2]
    chunks[i] = (258, "activity", original + closing + launcher)
    out = pool + b"".join(c for _, _, c in chunks)
    return struct.pack("<HHI", 3, 8, len(out) + 8) + out


def package_host(
    source: Path,
    dest: Path,
    dex_path: Path,
    build_dir: Path,
    edition: str = "dual",
    rom_path: Path | None = None,
    verify_base: bool = True,
    patch_manifest: bool = True,
    expected_rom_size: int = ROM_SIZE,
    expected_rom_hash: str = ROM_HASH,
) -> dict:
    mode = normalize_edition(edition)
    if verify_base and sha256_file(source) != BASE_HASH:
        raise ValueError("Expected VMOS+ global build 123311")
    rom_embedded = rom_path is not None
    if rom_path is not None:
        verify_rom(rom_path, expected_size=expected_rom_size, expected_hash=expected_rom_hash)
    packages = guest_packages_for_edition(mode)
    for pkg in packages:
        pkg_file = build_dir / pkg
        if not pkg_file.is_file():
            raise FileNotFoundError(f"Missing guest package: {pkg_file}")
    props_text = build_bundle_properties(
        edition=mode,
        rom_embedded=rom_embedded,
        rom_size=expected_rom_size,
        rom_sha256=expected_rom_hash,
    )
    with ZipFile(source) as src, ZipFile(dest, "w", allowZip64=True) as dst:
        for item in src.infolist():
            name = item.filename
            if name.startswith("META-INF/") and name.endswith((".RSA", ".SF", ".DSA", ".EC", "MANIFEST.MF")):
                continue
            content = src.read(item)
            if name == "AndroidManifest.xml" and patch_manifest:
                content = patch(content)
            dst.writestr(item, content)
        dst.write(dex_path, "classes2.dex", ZIP_STORED)
        for pkg in packages:
            dst.write(build_dir / pkg, f"assets/dreamos/{pkg}", ZIP_STORED)
        if rom_path is not None:
            # Store the verified ROM once uncompressed so Standard and Rooted share it.
            dst.write(rom_path, ROM_ASSET, ZIP_STORED)
        dst.writestr(BUNDLE_PROPS_ASSET, props_text.encode("utf-8"), compress_type=ZIP_STORED)
    return {
        "edition": mode,
        "rom_embedded": rom_embedded,
        "packages": list(packages),
        "output": str(dest),
    }


if __name__ == "__main__":
    source = Path(os.environ["VMOS_BASE"])
    edition = os.environ.get("DREAMOS_EDITION", "dual")
    rom_env = os.environ.get("DREAMOS_ROM", "").strip()
    rom_path = Path(rom_env) if rom_env else None
    try:
        package_host(
            source=source,
            dest=Path(sys.argv[1]),
            dex_path=Path(sys.argv[2]),
            build_dir=Path("../build"),
            edition=edition,
            rom_path=rom_path,
        )
    except (ValueError, FileNotFoundError) as exc:
        raise SystemExit(str(exc)) from exc
