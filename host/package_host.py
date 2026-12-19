"""Add a dashboard to the verified VMOS+ APK without rewriting vendor bytecode."""
import hashlib
import os
from pathlib import Path
import struct
import sys
from zipfile import ZipFile, ZIP_STORED

BASE_HASH = "48a4ae00d772f7673c77164d7702f46914a54f873272aad3756c0adeae9364ff"
MAIN = "com.vmos.plus.MainActivity"
DASH = "dev.victorious.dreamos.host.Dashboard"


def patch(data):
    kind, header, size = struct.unpack_from("<HHI", data)
    assert (kind, header, size) == (3, 8, len(data))
    kind, header, size, count, styles, flags, start, end = struct.unpack_from("<HHIIIIII", data, 8)
    assert (kind, header, styles, flags, start, end) == (1, 28, 0, 0, 28 + count*4, 0)
    pool = bytearray(data[8:8+size])
    offsets = struct.unpack_from(f"<{count}I", pool, header)
    strings = []
    for off in offsets:
        pos = start + off
        length = struct.unpack_from("<H", pool, pos)[0]
        strings.append(pool[pos+2:pos+2+length*2].decode('utf-16le'))
    pool[start:start] = struct.pack("<I", size-start)
    pool.extend(struct.pack("<H", len(DASH)) + DASH.encode("utf-16le") + bytes(2))
    pool.extend(bytes(-len(pool) % 4))
    struct.pack_into("<II", pool, 4, len(pool), count+1)
    struct.pack_into("<I", pool, 20, start+4)
    chunks = []
    pos = 8+size
    while pos < len(data):
        typ, _, length = struct.unpack_from("<HHI", data, pos)
        assert length >= 8
        name = strings[struct.unpack_from("<I", data, pos+20)[0]] if typ in (258,259) else ""
        chunks.append((typ, name, data[pos:pos+length]))
        pos += length
    matches = []
    for i, (typ, name, chunk) in enumerate(chunks):
        if (typ, name) != (258, "activity"):
            continue
        offset, stride, number = struct.unpack_from("<HHH", chunk, 24)
        for j in range(number):
            attr = 16+offset+j*stride
            field, raw = struct.unpack_from("<II", chunk, attr+4)
            if strings[field] == "name" and raw < count and strings[raw] == MAIN:
                matches.append((i, attr))
    (i, attr), = matches
    assert [(t,n) for t,n,_ in chunks[i+1:i+8]] == [
        (258,"intent-filter"), (258,"action"), (259,"action"),
        (258,"category"), (259,"category"), (259,"intent-filter"), (259,"activity")]
    launcher = bytearray(chunks[i][2])
    for field in (attr+8, attr+16):
        assert struct.unpack_from("<I", launcher, field)[0] == strings.index(MAIN)
        struct.pack_into("<I", launcher, field, count)
    # Keep the original activity intact, and move only its launcher intent filter.
    original = chunks[i][2]
    closing = chunks[i+7][2]
    chunks[i] = (258, 'activity', original + closing + launcher)
    out = pool + b''.join(c for _, _, c in chunks)
    return struct.pack("<HHI", 3, 8, len(out)+8) + out


if __name__ == '__main__':
    source = Path(os.environ["VMOS_BASE"])
    if hashlib.sha256(source.read_bytes()).hexdigest() != BASE_HASH:
        raise SystemExit("Expected VMOS+ global build 123311")
    with ZipFile(source) as src, ZipFile(sys.argv[1], 'w') as dst:
        for item in src.infolist():
            name = item.filename
            if name.startswith("META-INF/") and name.endswith((".RSA", ".SF", ".DSA", ".EC", "MANIFEST.MF")):
                continue
            content = src.read(item)
            if name == "AndroidManifest.xml":
                content = patch(content)
            dst.writestr(item, content)
        dst.write(sys.argv[2], "classes2.dex", ZIP_STORED)
        for file in ("DreamOS-Standard-0.3.0.apk", "DreamOS-Rooted-0.3.0-Magisk.zip"):
            dst.write(Path("../build")/file, "assets/dreamos/"+file, ZIP_STORED)
